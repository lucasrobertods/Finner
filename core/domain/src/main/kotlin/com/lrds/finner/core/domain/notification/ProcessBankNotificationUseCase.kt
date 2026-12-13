package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.domain.repository.FinanceRepository
import com.lrds.finner.core.domain.repository.PendingTransactionSuggestionRepository
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.SupportedBankApp
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Pure on-device pipeline for processing an incoming bank notification:
 * 1. Verifies opt-in feature flag and explicit package allowlist (fail-closed).
 * 2. Parses amount, currency, merchant, and transaction type via [BankNotificationParserRegistry].
 * 3. Deduplicates using a deterministic fingerprint via [SuggestionDeduplicator].
 * 4. Infers the most likely category from local transaction history via [CategoryInferenceEngine].
 * 5. Persists the suggestion strictly locally (never synced, never auto-inserted into the ledger).
 *
 * Returns the newly created [PendingTransactionSuggestion], or `null` if ignored/unparsed/duplicate.
 */
class ProcessBankNotificationUseCase @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val parserRegistry: BankNotificationParserRegistry,
    private val deduplicator: SuggestionDeduplicator,
    private val categoryInferenceEngine: CategoryInferenceEngine,
    private val financeRepository: FinanceRepository,
    private val suggestionRepository: PendingTransactionSuggestionRepository,
) {
    suspend operator fun invoke(
        payload: NotificationPayload,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PendingTransactionSuggestion? {
        val prefs = userPreferencesRepository.bankNotificationPreferences.first()
        if (!prefs.isPackageAllowed(payload.packageName)) return null

        val candidate = parserRegistry.parse(payload) ?: return null
        val fingerprint = deduplicator.fingerprint(candidate)
        if (suggestionRepository.existsByFingerprint(fingerprint)) return null

        val date = Instant.ofEpochMilli(candidate.timestampEpochMillis)
            .atZone(zoneId)
            .toLocalDate()

        val categories = financeRepository.observeCategories().first()
        val pastTransactions = financeRepository.observeTransactionsForYear(date.year).first()
        val suggestedCategoryId = categoryInferenceEngine.inferCategoryId(
            candidate = candidate,
            pastTransactions = pastTransactions,
            allCategories = categories,
            targetYear = date.year,
            targetMonth = date.monthValue,
        )

        val sourceAppName = SupportedBankApp.fromPackageName(candidate.sourcePackage)?.displayName
            ?: candidate.sourcePackage

        val suggestion = PendingTransactionSuggestion(
            fingerprint = fingerprint,
            amountCents = candidate.amountCents,
            currency = candidate.currency,
            merchant = candidate.merchant,
            sourcePackage = candidate.sourcePackage,
            sourceAppName = sourceAppName,
            transactionType = candidate.transactionType,
            suggestedCategoryId = suggestedCategoryId,
            timestampEpochMillis = candidate.timestampEpochMillis,
        )

        val inserted = suggestionRepository.insertIfNew(suggestion)
        return if (inserted) suggestion else null
    }
}
