package com.lrds.finner.ui.security

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.i18n.currentAppLocale
import com.lrds.finner.data.local.entity.CurrencyCode

/**
 * CompositionLocal controlling whether monetary balances across Finner should be masked
 * for public viewing (e.g. toggled from the Dashboard header eye button or Profile settings).
 */
val LocalHideBalances = compositionLocalOf { false }

/**
 * Formats minor currency units or masks them with [CurrencyConverter.MASKED_AMOUNT] when
 * [LocalHideBalances] is enabled.
 */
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
