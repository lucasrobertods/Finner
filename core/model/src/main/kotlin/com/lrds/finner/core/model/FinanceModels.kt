package com.lrds.finner.core.model

import java.time.LocalDate
import java.util.Locale
import java.util.UUID

data class Category(
    val id: String = UUID.randomUUID().toString(),
    val seriesId: String = UUID.randomUUID().toString(),
    val year: Int = LocalDate.now().year,
    val month: Int = LocalDate.now().monthValue,
    val name: String,
    val type: TransactionType = TransactionType.EXPENSE_LOCAL,
    val envelopeName: String? = if (type == TransactionType.INCOME) null else EnvelopeType.BILLS.displayName,
    val plannedAmountCents: Long = 0L,
    val plannedPercentage: Double? = null,
    val currency: CurrencyCode = CurrencyCode.EUR,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF2E7D32,
    val sortOrder: Int = 0,
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

data class Transaction(
    val id: String = UUID.randomUUID().toString(),
    val description: String,
    val amountCents: Long,
    val currency: CurrencyCode,
    val date: LocalDate,
    val year: Int = date.year,
    val month: Int = date.monthValue,
    val categoryId: String?,
    val type: TransactionType,
    val userId: String,
    val userDisplayName: String = "",
    val isPaid: Boolean = true,
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

data class InstallmentContract(
    val id: String = UUID.randomUUID().toString(),
    val description: String,
    val monthlyAmountCents: Long,
    val currency: CurrencyCode = CurrencyCode.BRL,
    val startYear: Int,
    val startMonth: Int,
    val initialInstallmentNumber: Int = 1,
    val totalInstallments: Int,
    val dayOfMonth: Int = 10,
    val categoryId: String?,
    val type: TransactionType = TransactionType.EXPENSE_BRAZIL,
    val userId: String = "shared",
    val userDisplayName: String = "",
    val paidMonths: String = "",
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
) {
    val name: String
        get() = description

    fun currentInstallmentForMonth(targetYear: Int, targetMonth: Int): Int? {
        if (isDeleted || totalInstallments <= 0 || initialInstallmentNumber <= 0) return null
        val startMonthAbsolute = startYear * MONTHS_IN_YEAR + (startMonth - 1)
        val targetMonthAbsolute = targetYear * MONTHS_IN_YEAR + (targetMonth - 1)
        val monthsElapsed = targetMonthAbsolute - startMonthAbsolute
        if (monthsElapsed < 0) return null

        val currentInstallment = initialInstallmentNumber + monthsElapsed
        return if (currentInstallment in 1..totalInstallments) currentInstallment else null
    }

    fun projectForMonth(targetYear: Int, targetMonth: Int): InstallmentMonthProjection? {
        val currentInstallment = currentInstallmentForMonth(targetYear, targetMonth) ?: return null
        val remainingInstallments = totalInstallments - currentInstallment
        return InstallmentMonthProjection(
            contract = this,
            targetYear = targetYear,
            targetMonth = targetMonth,
            currentInstallment = currentInstallment,
            totalInstallments = totalInstallments,
            remainingInstallmentsAfterThis = remainingInstallments,
            badgeText = "$currentInstallment/$totalInstallments",
            progressFraction = (currentInstallment.toFloat() / totalInstallments.toFloat()).coerceIn(0f, 1f),
        )
    }

    fun isPaidForMonth(targetYear: Int, targetMonth: Int): Boolean {
        if (paidMonths.isBlank()) return false
        val key = monthKey(targetYear, targetMonth)
        return paidMonths.split(',').any { it.trim() == key }
    }

    fun withPaidForMonth(targetYear: Int, targetMonth: Int, paid: Boolean): InstallmentContract {
        val key = monthKey(targetYear, targetMonth)
        val current = paidMonths
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        if (paid) current.add(key) else current.remove(key)
        return copy(paidMonths = current.sorted().joinToString(","))
    }

    companion object {
        fun monthKey(year: Int, month: Int): String =
            String.format(Locale.US, "%04d-%02d", year, month)
    }
}

data class InstallmentMonthProjection(
    val contract: InstallmentContract,
    val targetYear: Int,
    val targetMonth: Int,
    val currentInstallment: Int,
    val totalInstallments: Int,
    val remainingInstallmentsAfterThis: Int,
    val badgeText: String,
    val progressFraction: Float,
)

data class ExchangeRate(
    val year: Int,
    val month: Int,
    val eurToBrlRate: Double,
    val lastUpdatedDate: LocalDate = LocalDate.now(),
    val updatedByUserId: String = "lucas",
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
) {
    val documentId: String
        get() = String.format(Locale.US, "%04d_%02d", year, month)
}

data class Goal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetAmountCents: Long,
    val currentSavedCents: Long = 0L,
    val currency: CurrencyCode = CurrencyCode.EUR,
    val targetDate: LocalDate? = null,
    val notes: String = "",
    val priority: GoalPriority = GoalPriority.SHORT_TERM,
    val bucketName: String? = null,
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
) {
    val progressFraction: Float
        get() = if (targetAmountCents <= 0L) {
            0f
        } else {
            (currentSavedCents.toFloat() / targetAmountCents.toFloat()).coerceIn(0f, 1f)
        }
}

data class BudgetBucket(
    val bucketName: String,
    val sortOrder: Int = 0,
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

private const val MONTHS_IN_YEAR = 12
