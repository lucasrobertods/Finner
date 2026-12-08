package com.lrds.finner.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.model.CurrencyCode

val LocalHideBalances = compositionLocalOf { false }

@Composable
fun formatDisplayAmount(
    amountCents: Long,
    currency: CurrencyCode,
    includeSign: Boolean = false,
): String {
    val hideBalances = LocalHideBalances.current
    val locale = currentAppLocale()
    return CurrencyConverter.formatCentsOrMask(
        amountCents = amountCents,
        currency = currency,
        masked = hideBalances,
        includeSign = includeSign,
        locale = locale,
    )
}
