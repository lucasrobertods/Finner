package com.lrds.finner.core.i18n

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.lrds.finner.R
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

    fun monthFullName(month: Int, locale: Locale = Locale.getDefault()): String {
        val raw = Month.of(month.coerceIn(1, 12))
            .getDisplayName(TextStyle.FULL_STANDALONE, locale)
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }

    fun monthShortLabel(month: Int, locale: Locale = Locale.getDefault()): String {
        val raw = Month.of(month.coerceIn(1, 12))
            .getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            .trimEnd('.')
        return raw.uppercase(locale)
    }

    fun formatLocalDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return formatter.format(date)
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
        val nf = NumberFormat.getNumberInstance(locale).apply {
            if (abs(value - roundedInt) < 0.05) {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            } else {
                minimumFractionDigits = 1
                maximumFractionDigits = 1
            }
        }
        return "${nf.format(if (abs(value - roundedInt) < 0.05) roundedInt else value)}%"
    }

    @StringRes
    fun defaultBucketNameResOrNull(bucketName: String?): Int? {
        if (bucketName.isNullOrBlank()) return null
        return when (bucketName.trim().lowercase(Locale.ROOT)) {
            "bills" -> R.string.bucket_bills
            "reserve" -> R.string.bucket_reserve
            "joint" -> R.string.bucket_joint
            "personal" -> R.string.bucket_personal
            else -> null
        }
    }
}

@Composable
fun currentAppLocale(): Locale {
    val configuration = LocalConfiguration.current
    return configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
}

@Composable
fun localizedBucketName(bucketName: String): String {
    val resId = LocaleFormatters.defaultBucketNameResOrNull(bucketName)
    return if (resId != null) stringResource(resId) else bucketName
}
