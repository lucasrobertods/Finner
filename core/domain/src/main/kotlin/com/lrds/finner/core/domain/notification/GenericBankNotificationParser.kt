package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.SupportedBankApp

/**
 * Conservative fallback parser for allowlisted banking apps without a dedicated parser
 * (e.g., Wise, Itaú, Inter, or future banks) or when a bank changes its copy format.
 *
 * Requires both a recognized currency amount (EUR/BRL) and a transaction verb or merchant cue
 * to minimize false positives on balance alerts or marketing messages.
 */
class GenericBankNotificationParser : BankNotificationParser {

    override val id: String = "generic_fallback"

    override val supportedPackages: Set<String> = emptySet()

    override fun parse(payload: NotificationPayload): ParsedTransactionCandidate? {
        val combined = payload.combinedBody
        if (combined.isBlank() || NotificationParsingSupport.isNonTransactionNotification(combined)) {
            return null
        }

        if (!TRANSACTION_CUE_REGEX.containsMatchIn(combined)) {
            return null
        }

        val body = payload.bigText?.takeIf { it.isNotBlank() } ?: payload.text.orEmpty()
        val amount = NotificationParsingSupport.extractFirstAmount(body)
            ?: NotificationParsingSupport.extractFirstAmount(combined)
            ?: return null

        val merchant = extractMerchant(title = payload.title, body = body, amount = amount)
            ?: SupportedBankApp.fromPackageName(payload.packageName)?.displayName
            ?: return null

        val type = NotificationParsingSupport.detectTransactionType(combined, amount.currency)

        return ParsedTransactionCandidate(
            amountCents = amount.amountCents,
            currency = amount.currency,
            merchant = merchant,
            timestampEpochMillis = payload.postedAtEpochMillis,
            sourcePackage = payload.packageName,
            transactionType = type,
        )
    }

    private fun extractMerchant(
        title: String?,
        body: String,
        amount: ParsedAmount,
    ): String? {
        val afterAmount = if (amount.endIndex in 0..body.length) body.substring(amount.endIndex) else ""
        MERCHANT_PREPOSITION_REGEX.find(afterAmount)?.groupValues?.getOrNull(1)?.let { candidate ->
            NotificationParsingSupport.cleanMerchant(candidate)?.let { return it }
        }

        if (!NotificationParsingSupport.isGenericTitle(title)) {
            val cleanedTitle = title.orEmpty().replace(amount.matchedText, "")
            NotificationParsingSupport.cleanMerchant(cleanedTitle)?.let { return it }
        }

        return null
    }

    private companion object {
        val TRANSACTION_CUE_REGEX = Regex(
            pattern = """(?i)\b(spent|paid|payment|purchase|charged|sent|transfer|received|debit|credit|pix|""" +
                """compra|pagou|pagamento|gastou|enviou|recebeu|transfer[eê]ncia|d[eé]bito|cr[eé]dito)\b""",
        )
        val MERCHANT_PREPOSITION_REGEX = Regex(
            pattern = """(?i)^\s*(?:aprovada\s+)?(?:at|to|from|in|em|no|na|para|de)\s+((?:[^.\n•|]|\.(?!\s|$))+)""",
        )
    }
}
