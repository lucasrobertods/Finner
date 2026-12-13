package com.lrds.finner.core.model

import java.util.UUID

/**
 * Curated banking/payment apps supported for opt-in, on-device notification parsing.
 * Only packages explicitly enabled by the user are ever inspected by the listener service.
 */
enum class SupportedBankApp(
    val packageName: String,
    val displayName: String,
    val defaultCurrency: CurrencyCode,
) {
    REVOLUT(
        packageName = "com.revolut.revolut",
        displayName = "Revolut",
        defaultCurrency = CurrencyCode.EUR,
    ),
    N26(
        packageName = "de.number26.android",
        displayName = "N26",
        defaultCurrency = CurrencyCode.EUR,
    ),
    NUBANK(
        packageName = "com.nu.production",
        displayName = "Nubank",
        defaultCurrency = CurrencyCode.BRL,
    ),
    WISE(
        packageName = "com.transferwise.android",
        displayName = "Wise",
        defaultCurrency = CurrencyCode.EUR,
    ),
    ITAU(
        packageName = "com.itau",
        displayName = "Itaú",
        defaultCurrency = CurrencyCode.BRL,
    ),
    INTER(
        packageName = "br.com.intermedium",
        displayName = "Inter",
        defaultCurrency = CurrencyCode.BRL,
    );

    companion object {
        val ALL_PACKAGES: Set<String> = entries.mapTo(linkedSetOf()) { it.packageName }

        fun fromPackageName(packageName: String): SupportedBankApp? =
            entries.firstOrNull { it.packageName == packageName }
    }
}

/**
 * Opt-in user preferences for on-device bank notification tracking.
 * Disabled by default with an empty allowlist (fail-closed).
 */
data class BankNotificationPreferences(
    val enabled: Boolean = false,
    val allowedPackages: Set<String> = emptySet(),
    val showActionableNotification: Boolean = true,
) {
    fun isPackageAllowed(packageName: String): Boolean =
        enabled && packageName in allowedPackages
}

/**
 * Ephemeral, in-memory representation of a status-bar notification from an allowlisted banking app.
 * Never persisted verbatim, never synced, and never logged in release builds.
 */
data class NotificationPayload(
    val packageName: String,
    val title: String?,
    val text: String?,
    val bigText: String? = null,
    val postedAtEpochMillis: Long,
) {
    val combinedBody: String
        get() = listOfNotNull(
            title?.trim()?.takeIf { it.isNotEmpty() },
            bigText?.trim()?.takeIf { it.isNotEmpty() } ?: text?.trim()?.takeIf { it.isNotEmpty() },
        ).distinct().joinToString(" — ")
}

/**
 * Structured transaction candidate extracted purely on-device from a bank notification.
 */
data class ParsedTransactionCandidate(
    val amountCents: Long,
    val currency: CurrencyCode,
    val merchant: String,
    val timestampEpochMillis: Long,
    val sourcePackage: String,
    val transactionType: TransactionType = defaultTransactionTypeFor(currency),
) {
    companion object {
        fun defaultTransactionTypeFor(currency: CurrencyCode): TransactionType = when (currency) {
            CurrencyCode.EUR -> TransactionType.EXPENSE_LOCAL
            CurrencyCode.BRL -> TransactionType.EXPENSE_BRAZIL
        }
    }
}

/**
 * Locally persisted, unreviewed transaction suggestion awaiting explicit user confirmation.
 * Strictly local-only: never uploaded to Firestore or auto-inserted into the ledger.
 */
data class PendingTransactionSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val fingerprint: String,
    val amountCents: Long,
    val currency: CurrencyCode,
    val merchant: String,
    val sourcePackage: String,
    val sourceAppName: String,
    val transactionType: TransactionType,
    val suggestedCategoryId: String? = null,
    val timestampEpochMillis: Long,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
)
