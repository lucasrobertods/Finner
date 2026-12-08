package com.lrds.finner.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.lrds.finner.core.model.EnvelopeType
import com.lrds.finner.core.model.GoalPriority
import com.lrds.finner.core.model.TransactionType
import java.util.Locale

@get:StringRes
val TransactionType.labelRes: Int
    get() = when (this) {
        TransactionType.INCOME -> R.string.tx_type_income
        TransactionType.EXPENSE_LOCAL -> R.string.tx_type_expense_local
        TransactionType.EXPENSE_BRAZIL -> R.string.tx_type_expense_brazil
    }

@get:StringRes
val TransactionType.shortLabelRes: Int
    get() = when (this) {
        TransactionType.INCOME -> R.string.tx_type_income_short
        TransactionType.EXPENSE_LOCAL -> R.string.tx_type_expense_local_short
        TransactionType.EXPENSE_BRAZIL -> R.string.tx_type_expense_brazil_short
    }

@get:StringRes
val EnvelopeType.labelRes: Int
    get() = when (this) {
        EnvelopeType.BILLS -> R.string.bucket_bills
        EnvelopeType.RESERVE -> R.string.bucket_reserve
        EnvelopeType.JOINT -> R.string.bucket_joint
        EnvelopeType.PERSONAL -> R.string.bucket_personal
    }

@get:StringRes
val GoalPriority.labelRes: Int
    get() = when (this) {
        GoalPriority.LONG_TERM -> R.string.goal_priority_long_term
        GoalPriority.MEDIUM_TERM -> R.string.goal_priority_medium_term
        GoalPriority.SHORT_TERM -> R.string.goal_priority_short_term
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

@Composable
fun currentAppLocale(): Locale {
    val configuration = LocalConfiguration.current
    return configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
}

@Composable
fun localizedBucketName(bucketName: String): String {
    val resId = defaultBucketNameResOrNull(bucketName)
    return if (resId != null) stringResource(resId) else bucketName
}
