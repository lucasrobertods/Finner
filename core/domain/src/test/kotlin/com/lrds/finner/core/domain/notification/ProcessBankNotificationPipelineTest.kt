package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.domain.repository.FinanceRepository
import com.lrds.finner.core.domain.repository.PendingTransactionSuggestionRepository
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.PeriodPreferences
import com.lrds.finner.core.model.SecurityPreferences
import com.lrds.finner.core.model.SupportedBankApp
import com.lrds.finner.core.model.Transaction
import com.lrds.finner.core.model.TransactionType
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessBankNotificationPipelineTest {

    private val deduplicator = SuggestionDeduplicator()
    private val categoryInferenceEngine = CategoryInferenceEngine()

    @Test
    fun `deduplicator produces identical fingerprint within window and normalizes merchant casing`() {
        val baseTime = 1_765_000_200_000L // aligned within a 5-min bucket
        val first = ParsedTransactionCandidate(
            amountCents = 12_50L,
            currency = CurrencyCode.EUR,
            merchant = "Starbucks Coffee!",
            timestampEpochMillis = baseTime,
            sourcePackage = SupportedBankApp.REVOLUT.packageName,
        )
        val reposted = first.copy(
            merchant = "  starbucks   coffee  ",
            timestampEpochMillis = baseTime + 30_000L,
        )
        val differentWindow = first.copy(
            timestampEpochMillis = baseTime + SuggestionDeduplicator.DEFAULT_DEDUPE_WINDOW_MILLIS + 1_000L,
        )
        val differentAmount = first.copy(amountCents = 12_51L)

        assertEquals(deduplicator.fingerprint(first), deduplicator.fingerprint(reposted))
        assertNotEquals(deduplicator.fingerprint(first), deduplicator.fingerprint(differentWindow))
        assertNotEquals(deduplicator.fingerprint(first), deduplicator.fingerprint(differentAmount))
    }

    @Test
    fun `category inference maps past merchant history across months via seriesId and falls back to keywords`() {
        val janGroceries = Category(
            id = "cat-groceries-jan",
            seriesId = "series-groceries",
            year = 2026,
            month = 1,
            name = "Groceries",
            type = TransactionType.EXPENSE_LOCAL,
        )
        val decGroceries = Category(
            id = "cat-groceries-dec",
            seriesId = "series-groceries",
            year = 2026,
            month = 12,
            name = "Groceries",
            type = TransactionType.EXPENSE_LOCAL,
        )
        val decSubscriptions = Category(
            id = "cat-subs-dec",
            seriesId = "series-subs",
            year = 2026,
            month = 12,
            name = "Subscriptions",
            type = TransactionType.EXPENSE_LOCAL,
        )

        val pastTransactions = listOf(
            Transaction(
                id = "tx-1",
                description = "Continente Bom Dia",
                amountCents = 48_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(2026, 1, 15),
                categoryId = janGroceries.id,
                type = TransactionType.EXPENSE_LOCAL,
                userId = "u1",
            ),
        )

        val historyCandidate = ParsedTransactionCandidate(
            amountCents = 31_20L,
            currency = CurrencyCode.EUR,
            merchant = "Continente",
            timestampEpochMillis = 1_765_000_000_000L,
            sourcePackage = SupportedBankApp.REVOLUT.packageName,
        )
        assertEquals(
            decGroceries.id,
            categoryInferenceEngine.inferCategoryId(
                candidate = historyCandidate,
                pastTransactions = pastTransactions,
                allCategories = listOf(janGroceries, decGroceries, decSubscriptions),
                targetYear = 2026,
                targetMonth = 12,
            ),
        )

        val keywordCandidate = ParsedTransactionCandidate(
            amountCents = 9_99L,
            currency = CurrencyCode.EUR,
            merchant = "Spotify",
            timestampEpochMillis = 1_765_000_000_000L,
            sourcePackage = SupportedBankApp.REVOLUT.packageName,
        )
        assertEquals(
            decSubscriptions.id,
            categoryInferenceEngine.inferCategoryId(
                candidate = keywordCandidate,
                pastTransactions = emptyList(),
                allCategories = listOf(decGroceries, decSubscriptions),
                targetYear = 2026,
                targetMonth = 12,
            ),
        )
    }

    @Test
    fun `use case ignores notifications when feature is disabled or package is not allowlisted`() = runTest {
        val prefsRepo = InMemoryUserPrefsRepo(
            BankNotificationPreferences(
                enabled = false,
                allowedPackages = setOf(SupportedBankApp.REVOLUT.packageName),
            ),
        )
        val suggestionRepo = InMemorySuggestionRepo()
        val useCase = ProcessBankNotificationUseCase(
            userPreferencesRepository = prefsRepo,
            parserRegistry = BankNotificationParserRegistry(),
            deduplicator = deduplicator,
            categoryInferenceEngine = categoryInferenceEngine,
            financeRepository = StubFinanceRepository(),
            suggestionRepository = suggestionRepo,
        )

        val revolutPayload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Revolut",
            text = "You spent €12.50 at Starbucks",
            postedAtEpochMillis = 1_765_000_000_000L,
        )
        assertNull(useCase(revolutPayload, ZoneOffset.UTC))
        assertTrue(suggestionRepo.observePendingSuggestions().first().isEmpty())

        // Enable feature, but send a non-allowlisted messaging app notification
        prefsRepo.setBankNotificationsEnabled(true)
        val whatsappPayload = NotificationPayload(
            packageName = "com.whatsapp",
            title = "Mom",
            text = "You spent €12.50 at Starbucks",
            postedAtEpochMillis = 1_765_000_000_000L,
        )
        assertNull(useCase(whatsappPayload, ZoneOffset.UTC))
        assertTrue(suggestionRepo.observePendingSuggestions().first().isEmpty())
    }

    @Test
    fun `use case persists allowlisted suggestion once and deduplicates reposted notifications`() = runTest {
        val decTimestamp = LocalDate.of(2026, 12, 10)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val diningCategory = Category(
            id = "cat-dining-dec",
            seriesId = "series-dining",
            year = 2026,
            month = 12,
            name = "Dining & Coffee",
            type = TransactionType.EXPENSE_LOCAL,
        )

        val prefsRepo = InMemoryUserPrefsRepo(
            BankNotificationPreferences(
                enabled = true,
                allowedPackages = setOf(SupportedBankApp.REVOLUT.packageName),
            ),
        )
        val suggestionRepo = InMemorySuggestionRepo()
        val useCase = ProcessBankNotificationUseCase(
            userPreferencesRepository = prefsRepo,
            parserRegistry = BankNotificationParserRegistry(),
            deduplicator = deduplicator,
            categoryInferenceEngine = categoryInferenceEngine,
            financeRepository = StubFinanceRepository(categories = listOf(diningCategory)),
            suggestionRepository = suggestionRepo,
        )

        val payload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Revolut",
            text = "You spent €5.40 at Starbucks",
            postedAtEpochMillis = decTimestamp,
        )

        val first = useCase(payload, ZoneOffset.UTC)
        assertNotNull(first)
        assertEquals(5_40L, first!!.amountCents)
        assertEquals("Starbucks", first.merchant)
        assertEquals("Revolut", first.sourceAppName)
        assertEquals(diningCategory.id, first.suggestedCategoryId)

        // Duplicate repost within 30 seconds is cleanly deduplicated
        val duplicate = useCase(payload.copy(postedAtEpochMillis = decTimestamp + 30_000L), ZoneOffset.UTC)
        assertNull(duplicate)
        assertEquals(1, suggestionRepo.observePendingSuggestions().first().size)
    }

    private class InMemorySuggestionRepo : PendingTransactionSuggestionRepository {
        private val items = MutableStateFlow<List<PendingTransactionSuggestion>>(emptyList())

        override fun observePendingSuggestions(): Flow<List<PendingTransactionSuggestion>> = items

        override suspend fun getById(id: String): PendingTransactionSuggestion? =
            items.value.firstOrNull { it.id == id }

        override suspend fun existsByFingerprint(fingerprint: String): Boolean =
            items.value.any { it.fingerprint == fingerprint }

        override suspend fun insertIfNew(suggestion: PendingTransactionSuggestion): Boolean {
            if (existsByFingerprint(suggestion.fingerprint)) return false
            items.value = listOf(suggestion) + items.value
            return true
        }

        override suspend fun dismiss(id: String) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }

    private class InMemoryUserPrefsRepo(
        initialBankPrefs: BankNotificationPreferences,
    ) : UserPreferencesRepository {
        private val bankPrefsFlow = MutableStateFlow(initialBankPrefs)
        override val periodPreferences: Flow<PeriodPreferences> = flowOf(PeriodPreferences())
        override val billingCyclePreferences: Flow<BillingCyclePreferences> = flowOf(BillingCyclePreferences())
        override val securityPreferences: Flow<SecurityPreferences> = flowOf(SecurityPreferences())
        override val bankNotificationPreferences: Flow<BankNotificationPreferences> = bankPrefsFlow

        override suspend fun saveSelectedPeriod(year: Int, month: Int) = Unit
        override suspend fun clearVisitedMonthForYear(year: Int) = Unit
        override suspend fun setBillingCycleMode(mode: BillingCycleMode) = Unit
        override suspend fun setMonthStartDay(day: Int) = Unit
        override suspend fun setShiftEarlierOnWeekends(enabled: Boolean) = Unit
        override suspend fun setCustomBillingCycleRange(startDate: java.time.LocalDate, endDate: java.time.LocalDate) = Unit
        override suspend fun setBiometricLockEnabled(enabled: Boolean) = Unit
        override suspend fun setHideBalancesInRecents(enabled: Boolean) = Unit
        override suspend fun setHideBalancesOnDashboard(enabled: Boolean) = Unit
        override suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) = Unit
        override suspend fun setBankNotificationsEnabled(enabled: Boolean) {
            bankPrefsFlow.value = bankPrefsFlow.value.copy(enabled = enabled)
        }
        override suspend fun setBankAppAllowed(packageName: String, allowed: Boolean) {
            val next = bankPrefsFlow.value.allowedPackages.toMutableSet()
            if (allowed) next.add(packageName) else next.remove(packageName)
            bankPrefsFlow.value = bankPrefsFlow.value.copy(allowedPackages = next)
        }
        override suspend fun setShowActionableSuggestionNotification(enabled: Boolean) {
            bankPrefsFlow.value = bankPrefsFlow.value.copy(showActionableNotification = enabled)
        }
    }

    private class StubFinanceRepository(
        private val categories: List<Category> = emptyList(),
        private val transactions: List<Transaction> = emptyList(),
    ) : FinanceRepository {
        override val cloudSyncState: CloudSyncState = CloudSyncState.LOCAL_ONLY_UNCONFIGURED
        override fun startRealtimeSync(householdId: String) = Unit
        override fun observeCategories(): Flow<List<Category>> = flowOf(categories)
        override fun observeCategoriesForMonth(year: Int, month: Int): Flow<List<Category>> = flowOf(categories)
        override fun observeTransactionsForMonth(year: Int, month: Int): Flow<List<Transaction>> = flowOf(transactions)
        override fun observeTransactionsForYear(year: Int): Flow<List<Transaction>> = flowOf(transactions)
        override fun observeInstallmentContracts(): Flow<List<InstallmentContract>> = flowOf(emptyList())
        override fun observeExchangeRateForMonth(year: Int, month: Int): Flow<ExchangeRate?> = flowOf(null)
        override fun observeExchangeRatesForYear(year: Int): Flow<List<ExchangeRate>> = flowOf(emptyList())
        override fun observeBudgetBuckets(): Flow<List<BudgetBucket>> = flowOf(emptyList())
        override fun observeGoals(): Flow<List<Goal>> = flowOf(emptyList())
        override suspend fun saveTransaction(
            transaction: Transaction,
            applyToSubsequentMonths: Boolean,
            originalTransactionForSeriesMatch: Transaction?,
        ) = Unit
        override suspend fun deleteTransaction(id: String, applyToSubsequentMonths: Boolean) = Unit
        override suspend fun saveInstallmentContract(contract: InstallmentContract) = Unit
        override suspend fun deleteInstallmentContract(id: String) = Unit
        override suspend fun updateExchangeRate(year: Int, month: Int, eurToBrlRate: Double, userId: String) = Unit
        override suspend fun saveCategory(category: Category, applyToSubsequentMonths: Boolean) = Unit
        override suspend fun deleteCategory(id: String, applyToSubsequentMonths: Boolean) = Unit
        override suspend fun saveBudgetBucket(bucketName: String) = Unit
        override suspend fun saveGoal(goal: Goal) = Unit
        override suspend fun deleteGoal(id: String) = Unit
        override suspend fun initializeYearFromPreviousDecember(sourceYear: Int, targetYear: Int) = Unit
        override suspend fun deleteYear(year: Int) = Unit
        override suspend fun seedDemoBudget(year: Int, month: Int, userId: String, userDisplayName: String) = Unit
        override suspend fun clearDemoBudget() = Unit
    }
}
