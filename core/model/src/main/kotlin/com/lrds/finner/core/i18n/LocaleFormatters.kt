package com.lrds.finner.core.i18n

import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

object LocaleFormatters {
    private const val MONTHS_IN_YEAR = 12
    private const val WHOLE_NUMBER_EPSILON = 0.05

    fun monthFullName(month: Int, locale: Locale = Locale.getDefault()): String {
        val raw = Month.of(month.coerceIn(1, MONTHS_IN_YEAR))
            .getDisplayName(TextStyle.FULL_STANDALONE, locale)
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }

    fun monthShortLabel(month: Int, locale: Locale = Locale.getDefault()): String {
        val raw = Month.of(month.coerceIn(1, MONTHS_IN_YEAR))
            .getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            .trimEnd('.')
        return raw.uppercase(locale)
    }

    fun formatLocalDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return formatter.format(date)
    }

    fun formatShortDayMonth(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val monthShort = date.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            .trimEnd('.')
            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
        return if (locale.language.equals("pt", ignoreCase = true)) {
            "${date.dayOfMonth} $monthShort"
        } else {
            "$monthShort ${date.dayOfMonth}"
        }
    }

    fun formatWeekdayShortDayMonth(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            .trimEnd('.')
            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
        return "$dayShort, ${formatShortDayMonth(date, locale)}"
    }

    fun formatDecimal(
        value: Double,
        minFractionDigits: Int = 2,
        maxFractionDigits: Int = 2,
        locale: Locale = Locale.getDefault(),
    ): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = minFractionDigits
            maximumFractionDigits = maxFractionDigits
        }
        return nf.format(value)
    }

    fun formatPercentage(value: Double, locale: Locale = Locale.getDefault()): String {
        val roundedInt = round(value).toInt()
        val isNearWholeNumber = abs(value - roundedInt) < WHOLE_NUMBER_EPSILON
        val nf = NumberFormat.getNumberInstance(locale).apply {
            if (isNearWholeNumber) {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            } else {
                minimumFractionDigits = 1
                maximumFractionDigits = 1
            }
        }
        return "${nf.format(if (isNearWholeNumber) roundedInt else value)}%"
    }
}
