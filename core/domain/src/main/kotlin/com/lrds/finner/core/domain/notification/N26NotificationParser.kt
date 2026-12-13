package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.SupportedBankApp

/**
 * Dedicated on-device parser for N26 notifications (`de.number26.android`).
 *
 * Handles common N26 notification shapes:
 * - "You spent €18.40 at Lidl"
 * - "Card payment of €24.50 at Zara"
 * - "€12,90 spent at Rewe"
 * - "Outgoing transfer of €150.00 to Landlord"
 * - "You received €500.00 from Employer"
 */
class N26NotificationParser : BankNotificationParser {

    override val id: String = "n26"

    override val supportedPackages: Set<String> = setOf(SupportedBankApp.N26.packageName)

    override fun parse(payload: NotificationPayload): ParsedTransactionCandidate? {
        val combined = payload.combinedBody
        if (combined.isBlank() || NotificationParsingSupport.isNonTransactionNotification(combined)) {
            return null
        }

        val body = payload.bigText?.takeIf { it.isNotBlank() } ?: payload.text.orEmpty()
        val amount = NotificationParsingSupport.extractFirstAmount(body)
            ?: NotificationParsingSupport.extractFirstAmount(combined)
            ?: return null

        val merchant = extractMerchant(title = payload.title, body = body, amount = amount)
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
        AFTER_AMOUNT_REGEX.find(afterAmount)?.groupValues?.getOrNull(1)?.let { candidate ->
            NotificationParsingSupport.cleanMerchant(candidate)?.let { return it }
        }

        if (!NotificationParsingSupport.isGenericTitle(title)) {
            val cleanedTitle = title.orEmpty().replace(amount.matchedText, "")
            NotificationParsingSupport.cleanMerchant(cleanedTitle)?.let { return it }
        }

        return null
    }

    private companion object {
        val AFTER_AMOUNT_REGEX = Regex(
            pattern = """(?i)^\s*(?:spent\s+)?(?:at|to|from|bei|an|von|em|para|de)\s+((?:[^.\n•|]|\.(?!\s|$))+)""",
        )
    }
}
