package com.lrds.finner.data.local.entity

import androidx.annotation.StringRes
import com.lrds.finner.R

enum class CurrencyCode(val symbol: String, val code: String) {
    EUR("€", "EUR"),
    BRL("R$", "BRL")
}

enum class TransactionType(
    @StringRes val labelRes: Int,
    @StringRes val shortLabelRes: Int,
) {
    INCOME(R.string.tx_type_income, R.string.tx_type_income_short),
    EXPENSE_LOCAL(R.string.tx_type_expense_local, R.string.tx_type_expense_local_short),
    EXPENSE_BRAZIL(R.string.tx_type_expense_brazil, R.string.tx_type_expense_brazil_short)
}

enum class EnvelopeType(
    val displayName: String,
    @StringRes val labelRes: Int,
    val defaultPercentage: Int,
) {
    BILLS("Bills", R.string.bucket_bills, 50),
    RESERVE("Reserve", R.string.bucket_reserve, 20),
    JOINT("Joint", R.string.bucket_joint, 15),
    PERSONAL("Personal", R.string.bucket_personal, 15);

    companion object {
        val DEFAULT_BUCKET_NAMES: List<String> = entries.map { it.displayName }
    }
}

enum class GoalPriority(@StringRes val labelRes: Int) {
    LONG_TERM(R.string.goal_priority_long_term),
    MEDIUM_TERM(R.string.goal_priority_medium_term),
    SHORT_TERM(R.string.goal_priority_short_term)
}

enum class SyncStatus {
    SYNCED,
    PENDING_UPLOAD,
    PENDING_DELETE
}
