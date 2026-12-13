package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.SupportedBankApp

/**
 * Dedicated on-device parser for Nubank notifications (`com.nu.production`).
 *
 * Handles common Brazilian Portuguese Nubank notification shapes:
 * - "Compra no crédito aprovada" / "Compra de R$ 45,90 APROVADA em SUPERMERCADO EXTRA"
 * - "Compra no débito de R$ 23,50 em Padaria Real"
 * - "Você pagou R$ 89,90 em iFood"
 * - "Transferência Pix enviada de R$ 100,00 para João Silva"
 * - "Você recebeu uma transferência de R$ 250,00 de Maria"
 */
class NubankNotificationParser : BankNotificationParser {

    override val id: String = "nubank"

    override val supportedPackages: Set<String> = setOf(SupportedBankApp.NUBANK.packageName)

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
        AFTER_AMOUNT_PT_REGEX.find(afterAmount)?.groupValues?.getOrNull(1)?.let { candidate ->
            NotificationParsingSupport.cleanMerchant(candidate)?.let { return it }
        }

        if (!NotificationParsingSupport.isGenericTitle(title)) {
            val cleanedTitle = title.orEmpty().replace(amount.matchedText, "")
            NotificationParsingSupport.cleanMerchant(cleanedTitle)?.let { return it }
        }

        return null
    }

    private companion object {
        val AFTER_AMOUNT_PT_REGEX = Regex(
            pattern = """(?i)^\s*(?:aprovada\s+)?(?:em|no|na|para|de|at|to|from)\s+((?:[^.\n•|]|\.(?!\s|$))+)""",
        )
    }
}
