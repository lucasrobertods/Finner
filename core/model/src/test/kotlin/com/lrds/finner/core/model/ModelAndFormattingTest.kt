package com.lrds.finner.core.model

import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.i18n.LocaleFormatters
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelAndFormattingTest {

    private val enUs = Locale.US
    private val ptBr = Locale.forLanguageTag("pt-BR")

    @Test
    fun `month full names and short labels adapt to active locale`() {
        assertEquals("December", LocaleFormatters.monthFullName(12, enUs))
        assertEquals("Dezembro", LocaleFormatters.monthFullName(12, ptBr))

        assertEquals("DEC", LocaleFormatters.monthShortLabel(12, enUs))
        assertEquals("DEZ", LocaleFormatters.monthShortLabel(12, ptBr))
        assertEquals("FEV", LocaleFormatters.monthShortLabel(2, ptBr))
        assertEquals("FEB", LocaleFormatters.monthShortLabel(2, enUs))
    }

    @Test
    fun `currency formatting respects locale decimal and grouping conventions`() {
        val enEur = CurrencyConverter.formatCents(1250_50L, CurrencyCode.EUR, locale = enUs)
        val ptEur = CurrencyConverter.formatCents(1250_50L, CurrencyCode.EUR, locale = ptBr)
        assertEquals("€1,250.50", enEur)
        assertTrue("Expected pt-BR decimal comma in $ptEur", ptEur.contains("1.250,50"))

        val signedPositive = CurrencyConverter.formatCents(50_00L, CurrencyCode.EUR, includeSign = true, locale = enUs)
        assertTrue(signedPositive.startsWith("+"))

        val negative = CurrencyConverter.formatCents(-50_00L, CurrencyCode.EUR, locale = enUs)
        assertTrue(negative.contains("-"))
    }

    @Test
    fun `formatCentsOrMask hides balances when masked is true`() {
        assertEquals(
            CurrencyConverter.MASKED_AMOUNT,
            CurrencyConverter.formatCentsOrMask(
                amountCents = 250_000L,
                currency = CurrencyCode.EUR,
                masked = true,
                locale = enUs,
            ),
        )

        val unmasked = CurrencyConverter.formatCentsOrMask(
            amountCents = 250_000L,
            currency = CurrencyCode.EUR,
            masked = false,
            locale = enUs,
        )
        assertTrue(unmasked.contains("2,500.00"))
    }

    @Test
    fun `dates and percentages respect active locale`() {
        val date = LocalDate.of(2026, 12, 8)
        val enDate = LocaleFormatters.formatLocalDate(date, enUs)
        val ptDate = LocaleFormatters.formatLocalDate(date, ptBr)
        assertNotEquals(enDate, ptDate)

        assertEquals("12.5%", LocaleFormatters.formatPercentage(12.5, enUs))
        assertEquals("12,5%", LocaleFormatters.formatPercentage(12.5, ptBr))
        assertEquals("20%", LocaleFormatters.formatPercentage(20.0, ptBr))
    }

    @Test
    fun `app language option maps language tags accurately`() {
        assertEquals(AppLanguageOption.SYSTEM, AppLanguageOption.fromLanguageTag(null))
        assertEquals(AppLanguageOption.SYSTEM, AppLanguageOption.fromLanguageTag(""))
        assertEquals(AppLanguageOption.ENGLISH, AppLanguageOption.fromLanguageTag("en"))
        assertEquals(AppLanguageOption.ENGLISH, AppLanguageOption.fromLanguageTag("en-US"))
        assertEquals(AppLanguageOption.PORTUGUESE_BRAZIL, AppLanguageOption.fromLanguageTag("pt-BR"))
        assertEquals(AppLanguageOption.PORTUGUESE_BRAZIL, AppLanguageOption.fromLanguageTag("pt_BR"))
    }
}
