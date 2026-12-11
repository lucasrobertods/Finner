package com.lrds.finner.core.currency

import com.lrds.finner.core.model.CurrencyCode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToLong

object CurrencyConverter {
    const val DEFAULT_EUR_TO_BRL_RATE: Double = 5.50
    const val MASKED_AMOUNT: String = "••••"
    private const val CENTS_PER_UNIT: Double = 100.0

    /**
     * Converts BRL centavos to EUR cents using the monthly EUR->BRL exchange rate.
     * Example: R$ 644,00 (64400L centavos) at rate 6.44 -> € 100.00 (10000L cents).
     */
    fun brlCentsToEurCents(brlCents: Long, eurToBrlRate: Double): Long {
        val safeRate = if (eurToBrlRate > 0.0) eurToBrlRate else DEFAULT_EUR_TO_BRL_RATE
        return (brlCents.toDouble() / safeRate).roundToLong()
    }

    /**
     * Converts EUR cents to BRL centavos using the monthly EUR->BRL exchange rate.
     */
    fun eurCentsToBrlCents(eurCents: Long, eurToBrlRate: Double): Long {
        val safeRate = if (eurToBrlRate > 0.0) eurToBrlRate else DEFAULT_EUR_TO_BRL_RATE
        return (eurCents.toDouble() * safeRate).roundToLong()
    }

    /**
     * Converts an amount in the given [currency] into EUR cents (primary base currency).
     */
    fun toEurCents(amountCents: Long, currency: CurrencyCode, eurToBrlRate: Double): Long {
        return when (currency) {
            CurrencyCode.EUR -> amountCents
            CurrencyCode.BRL -> brlCentsToEurCents(amountCents, eurToBrlRate)
        }
    }

    /**
     * Formats minor units (cents/centavos) into a locale-aware currency string using [locale].
     */
    fun formatCents(
        amountCents: Long,
        currency: CurrencyCode,
        includeSign: Boolean = false,
        locale: Locale = Locale.getDefault(),
    ): String {
        val isNegative = amountCents < 0
        val absValue = kotlin.math.abs(amountCents) / CENTS_PER_UNIT
        val currencyFormat = NumberFormat.getCurrencyInstance(locale).apply {
            this.currency = Currency.getInstance(currency.code)
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return when {
            isNegative -> currencyFormat.format(-absValue)
            includeSign && amountCents > 0 -> "+${currencyFormat.format(absValue)}"
            else -> currencyFormat.format(absValue)
        }
    }

    /**
     * Returns [MASKED_AMOUNT] when [masked] is true (privacy mode), otherwise formats the
     * currency amount normally using [formatCents].
     */
    fun formatCentsOrMask(
        amountCents: Long,
        currency: CurrencyCode,
        masked: Boolean,
        includeSign: Boolean = false,
        locale: Locale = Locale.getDefault(),
    ): String = if (masked) {
        MASKED_AMOUNT
    } else {
        formatCents(
            amountCents = amountCents,
            currency = currency,
            includeSign = includeSign,
            locale = locale,
        )
    }

    /**
     * Parses a user-entered decimal string (e.g., "125,50" or "125.50") into minor units (cents).
     */
    fun parseToCents(input: String): Long? {
        val normalized = input.trim().replace(",", ".")
        val value = normalized.toDoubleOrNull() ?: return null
        return (value * CENTS_PER_UNIT).roundToLong()
    }
}
