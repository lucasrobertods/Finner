package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.SupportedBankApp
import com.lrds.finner.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BankNotificationParserTest {

    private val registry = BankNotificationParserRegistry()
    private val sampleTimestamp = 1_765_000_000_000L

    // --- Revolut ---

    @Test
    fun `parses Revolut English card spend notification`() {
        val payload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Revolut",
            text = "You spent €12.50 at Starbucks",
            postedAtEpochMillis = sampleTimestamp,
        )

        val candidate = registry.parse(payload)
        assertNotNull(candidate)
        assertEquals(12_50L, candidate!!.amountCents)
        assertEquals(CurrencyCode.EUR, candidate.currency)
        assertEquals("Starbucks", candidate.merchant)
        assertEquals(TransactionType.EXPENSE_LOCAL, candidate.transactionType)
        assertEquals(SupportedBankApp.REVOLUT.packageName, candidate.sourcePackage)
    }

    @Test
    fun `parses Revolut title-as-merchant notification and strips card suffix`() {
        val payload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Pingo Doce",
            text = "Paid €42,90 with card •••• 1234",
            postedAtEpochMillis = sampleTimestamp,
        )

        val candidate = registry.parse(payload)
        assertNotNull(candidate)
        assertEquals(42_90L, candidate!!.amountCents)
        assertEquals(CurrencyCode.EUR, candidate.currency)
        assertEquals("Pingo Doce", candidate.merchant)
        assertEquals(TransactionType.EXPENSE_LOCAL, candidate.transactionType)
    }

    @Test
    fun `parses Revolut Portuguese notification and bigText`() {
        val payload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Revolut",
            text = "Você gastou €12,50",
            bigText = "Você gastou €12,50 em Padaria Central com Apple Pay",
            postedAtEpochMillis = sampleTimestamp,
        )

        val candidate = registry.parse(payload)
        assertNotNull(candidate)
        assertEquals(12_50L, candidate!!.amountCents)
        assertEquals(CurrencyCode.EUR, candidate.currency)
        assertEquals("Padaria Central", candidate.merchant)
        assertEquals(TransactionType.EXPENSE_LOCAL, candidate.transactionType)
    }

    @Test
    fun `parses Revolut incoming transfer as INCOME`() {
        val payload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Revolut",
            text = "You received €150.00 from Alex Silva",
            postedAtEpochMillis = sampleTimestamp,
        )

        val candidate = registry.parse(payload)
        assertNotNull(candidate)
        assertEquals(150_00L, candidate!!.amountCents)
        assertEquals(CurrencyCode.EUR, candidate.currency)
        assertEquals("Alex Silva", candidate.merchant)
        assertEquals(TransactionType.INCOME, candidate.transactionType)
    }

    @Test
    fun `parses European and US thousands separators and suffix currencies accurately`() {
        val euThousands = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.REVOLUT.packageName,
                title = "Revolut",
                text = "You paid 1.250,99 € at Apple Store",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(euThousands)
        assertEquals(1250_99L, euThousands!!.amountCents)
        assertEquals(CurrencyCode.EUR, euThousands.currency)
        assertEquals("Apple Store", euThousands.merchant)

        val usThousands = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.REVOLUT.packageName,
                title = "Revolut",
                text = "You paid 1,250.99 EUR to Airbnb",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(usThousands)
        assertEquals(1250_99L, usThousands!!.amountCents)
        assertEquals(CurrencyCode.EUR, usThousands.currency)
        assertEquals("Airbnb", usThousands.merchant)
    }

    @Test
    fun `parses Revolut BRL spend as EXPENSE_BRAZIL`() {
        val payload = NotificationPayload(
            packageName = SupportedBankApp.REVOLUT.packageName,
            title = "Revolut",
            text = "You spent R$ 89,90 at Uber",
            postedAtEpochMillis = sampleTimestamp,
        )

        val candidate = registry.parse(payload)
        assertNotNull(candidate)
        assertEquals(89_90L, candidate!!.amountCents)
        assertEquals(CurrencyCode.BRL, candidate.currency)
        assertEquals("Uber", candidate.merchant)
        assertEquals(TransactionType.EXPENSE_BRAZIL, candidate.transactionType)
    }

    // --- N26 ---

    @Test
    fun `parses N26 card payment and outgoing transfer notifications`() {
        val cardSpend = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.N26.packageName,
                title = "Card payment",
                text = "You spent €18.40 at Lidl",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(cardSpend)
        assertEquals(18_40L, cardSpend!!.amountCents)
        assertEquals(CurrencyCode.EUR, cardSpend.currency)
        assertEquals("Lidl", cardSpend.merchant)
        assertEquals(TransactionType.EXPENSE_LOCAL, cardSpend.transactionType)

        val suffixSpend = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.N26.packageName,
                title = "N26",
                text = "€12,90 spent at Rewe",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(suffixSpend)
        assertEquals(12_90L, suffixSpend!!.amountCents)
        assertEquals("Rewe", suffixSpend.merchant)
    }

    // --- Nubank ---

    @Test
    fun `parses Nubank credit purchase and Pix transfer notifications in Portuguese`() {
        val creditPurchase = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.NUBANK.packageName,
                title = "Compra no crédito aprovada",
                text = "Compra de R$ 45,90 APROVADA em SUPERMERCADO EXTRA",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(creditPurchase)
        assertEquals(45_90L, creditPurchase!!.amountCents)
        assertEquals(CurrencyCode.BRL, creditPurchase.currency)
        assertEquals("SUPERMERCADO EXTRA", creditPurchase.merchant)
        assertEquals(TransactionType.EXPENSE_BRAZIL, creditPurchase.transactionType)

        val pixSent = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.NUBANK.packageName,
                title = "Transferência enviada",
                text = "Transferência Pix enviada de R$ 1.234,56 para João Silva",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(pixSent)
        assertEquals(1234_56L, pixSent!!.amountCents)
        assertEquals(CurrencyCode.BRL, pixSent.currency)
        assertEquals("João Silva", pixSent.merchant)
        assertEquals(TransactionType.EXPENSE_BRAZIL, pixSent.transactionType)

        val pixReceived = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.NUBANK.packageName,
                title = "Transferência recebida",
                text = "Você recebeu uma transferência de R$ 250,00 de Maria",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(pixReceived)
        assertEquals(250_00L, pixReceived!!.amountCents)
        assertEquals(CurrencyCode.BRL, pixReceived.currency)
        assertEquals("Maria", pixReceived.merchant)
        assertEquals(TransactionType.INCOME, pixReceived.transactionType)
    }

    // --- Generic fallback ---

    @Test
    fun `generic fallback parses other allowlisted banks with transaction cue`() {
        val wise = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.WISE.packageName,
                title = "Wise",
                text = "Payment of €35.00 to Booking.com",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(wise)
        assertEquals(35_00L, wise!!.amountCents)
        assertEquals(CurrencyCode.EUR, wise.currency)
        assertEquals("Booking.com", wise.merchant)

        val itau = registry.parse(
            NotificationPayload(
                packageName = SupportedBankApp.ITAU.packageName,
                title = "Itaú",
                text = "Compra aprovada de R$ 120,00 em Drogasil",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )
        assertNotNull(itau)
        assertEquals(120_00L, itau!!.amountCents)
        assertEquals(CurrencyCode.BRL, itau.currency)
        assertEquals("Drogasil", itau.merchant)
    }

    // --- Edge cases & non-transaction rejection ---

    @Test
    fun `rejects declined, failed, refunded, OTP, and promotional notifications`() {
        val rejectedPayloads = listOf(
            NotificationPayload(
                packageName = SupportedBankApp.REVOLUT.packageName,
                title = "Revolut",
                text = "Payment of €25.00 at Amazon was declined due to insufficient funds",
                postedAtEpochMillis = sampleTimestamp,
            ),
            NotificationPayload(
                packageName = SupportedBankApp.NUBANK.packageName,
                title = "Compra recusada",
                text = "Sua compra de R$ 99,90 em Loja X foi recusada",
                postedAtEpochMillis = sampleTimestamp,
            ),
            NotificationPayload(
                packageName = SupportedBankApp.REVOLUT.packageName,
                title = "Revolut",
                text = "Your verification code is 482910. Never share this OTP.",
                postedAtEpochMillis = sampleTimestamp,
            ),
            NotificationPayload(
                packageName = SupportedBankApp.N26.packageName,
                title = "N26",
                text = "Refunded €19.99 from Zara",
                postedAtEpochMillis = sampleTimestamp,
            ),
            NotificationPayload(
                packageName = SupportedBankApp.WISE.packageName,
                title = "Wise",
                text = "Invite friends and earn €50 cashback offer",
                postedAtEpochMillis = sampleTimestamp,
            ),
            NotificationPayload(
                packageName = SupportedBankApp.REVOLUT.packageName,
                title = "Revolut",
                text = "You spent $15.00 at Coffee Shop",
                postedAtEpochMillis = sampleTimestamp,
            ),
            NotificationPayload(
                packageName = SupportedBankApp.REVOLUT.packageName,
                title = "Revolut",
                text = "You spent €0.00 at Free Trial",
                postedAtEpochMillis = sampleTimestamp,
            ),
        )

        rejectedPayloads.forEach { payload ->
            assertNull("Expected payload to be ignored: ${payload.text}", registry.parse(payload))
        }
    }
}
