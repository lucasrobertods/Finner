package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.SupportedBankApp

/**
 * Dedicated on-device parser for Revolut notifications (`com.revolut.revolut`).
 *
 * Handles common English and Portuguese Revolut notification shapes:
 * - Title: "Revolut" | Text: "You spent €12.50 at Starbucks"
 * - Title: "Starbucks" | Text: "Paid €12.50 with card •••• 1234"
 * - Title: "Payment" | Text: "You paid €42,90 at Continente"
 * - Title: "Revolut" | Text: "Você gastou €12,50 em Padaria Central"
 * - Title: "Revolut" | Text: "You received €50.00 from Alex"
 * - Title: "Spotify" | Text: "€9.99"
 */
class RevolutNotificationParser : BankNotificationParser {

    override val id: String = "revolut"

    override val supportedPackages: Set<String> = setOf(SupportedBankApp.REVOLUT.packageName)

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
        // 1. Check explicit preposition after the amount in body: "at Starbucks", "to Netflix", "from Alex", "em Padaria", "para Amazon"
        val afterAmount = if (amount.endIndex in 0..body.length) body.substring(amount.endIndex) else ""
        MERCHANT_AFTER_AMOUNT_REGEX.find(afterAmount)?.groupValues?.getOrNull(1)?.let { candidate ->
            NotificationParsingSupport.cleanMerchant(candidate)?.let { return it }
        }

        // 2. Check full body patterns (e.g. "Paid at Starbucks €12.50")
        MERCHANT_IN_BODY_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { candidate ->
            NotificationParsingSupport.cleanMerchant(candidate)?.let { return it }
        }

        // 3. Revolut frequently puts the merchant directly in EXTRA_TITLE (e.g. title="Starbucks", text="Paid €4.50")
        if (!NotificationParsingSupport.isGenericTitle(title)) {
            val titleWithoutAmount = title.orEmpty().replace(amount.matchedText, "")
            NotificationParsingSupport.cleanMerchant(titleWithoutAmount)?.let { return it }
        }

        return null
    }

    private companion object {
        val MERCHANT_AFTER_AMOUNT_REGEX = Regex(
            pattern = """(?i)^\s*(?:at|to|from|in|em|no|na|para|de)\s+((?:[^.\n•|]|\.(?!\s|$))+)""",
        )
        val MERCHANT_IN_BODY_REGEX = Regex(
            pattern = """(?i)\b(?:spent|paid|payment|sent|received|gastou|pagou|pagamento|enviou|recebeu)\b""" +
                """.*?\b(?:at|to|from|em|para|de)\s+((?:[^.\n•|]|\.(?!\s|$))+)""",
        )
    }
}
