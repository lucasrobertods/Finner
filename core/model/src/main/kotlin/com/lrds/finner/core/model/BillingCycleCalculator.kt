package com.lrds.finner.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Concrete date bounds for a logical budget month under the user's [BillingCyclePreferences].
 */
data class BillingCyclePeriod(
    val year: Int,
    val month: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val nominalStartDate: LocalDate,
    val wasShiftedForWeekend: Boolean,
    val isCustomRange: Boolean = false,
) {
    val durationDays: Long
        get() = ChronoUnit.DAYS.between(startDate, endDate) + 1L
}

/**
 * Resolves billing-cycle date boundaries, active budget months, and installment payment
 * eligibility from either:
 * - A recurring monthly start day (`1..28`) with optional weekend shift, or
 * - An explicit custom start/end date range (e.g., Dec 17 – Jan 24 for early holiday payroll).
 *
 * In recurring monthly mode, days `1..15` start inside the same calendar month (e.g., day 5 ->
 * Jan 5..Feb 4 for January), while days `16..28` start in the previous calendar month (e.g.,
 * day 25 -> Dec 25..Jan 24 for January).
 */
object BillingCycleCalculator {
    const val PREVIOUS_MONTH_START_THRESHOLD_DAY = 16
    private const val MIN_UPCOMING_MONTH_END_DAY = 10
    private const val MONTHS_IN_YEAR = 12

    fun cycleForMonth(
        year: Int,
        month: Int,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
    ): BillingCyclePeriod {
        customCyclePeriodOrNull(preferences)?.let { customPeriod ->
            if (customPeriod.year == year && customPeriod.month == month) {
                return customPeriod
            }
        }
        return recurringCycleForMonth(year, month, preferences)
    }

    fun resolveActiveCycle(
        today: LocalDate,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
    ): BillingCyclePeriod {
        customCyclePeriodOrNull(preferences)?.let { customPeriod ->
            if (!today.isBefore(customPeriod.startDate) && !today.isAfter(customPeriod.endDate)) {
                return customPeriod
            }
        }
        val baseYm = YearMonth.from(today)
        val candidates = listOf(
            baseYm.minusMonths(1),
            baseYm,
            baseYm.plusMonths(1),
        )
        for (candidate in candidates) {
            val period = recurringCycleForMonth(candidate.year, candidate.monthValue, preferences)
            if (!today.isBefore(period.startDate) && !today.isAfter(period.endDate)) {
                return period
            }
        }
        return recurringCycleForMonth(baseYm.year, baseYm.monthValue, preferences)
    }

    fun customCyclePeriodOrNull(preferences: BillingCyclePreferences): BillingCyclePeriod? {
        if (!preferences.hasValidCustomRange) return null
        val start = preferences.customStartDate ?: return null
        val end = preferences.customEndDate ?: return null
        val targetYm = resolveTargetYearMonthForRange(start, end)
        return BillingCyclePeriod(
            year = targetYm.year,
            month = targetYm.monthValue,
            startDate = start,
            endDate = end,
            nominalStartDate = start,
            wasShiftedForWeekend = false,
            isCustomRange = true,
        )
    }

    fun resolveTargetYearMonthForRange(startDate: LocalDate, endDate: LocalDate): YearMonth {
        val safeEnd = if (endDate.isBefore(startDate)) startDate else endDate
        val startYm = YearMonth.from(startDate)
        val endYm = YearMonth.from(safeEnd)
        if (startYm == endYm) return startYm
        if (startDate.dayOfMonth >= PREVIOUS_MONTH_START_THRESHOLD_DAY &&
            endYm == startYm.plusMonths(1) &&
            safeEnd.dayOfMonth >= MIN_UPCOMING_MONTH_END_DAY
        ) {
            return endYm
        }

        var bestYm = endYm
        var bestDays = -1L
        var cursor = startYm
        while (!cursor.isAfter(endYm)) {
            val monthStart = maxOf(startDate, cursor.atDay(1))
            val monthEnd = minOf(safeEnd, cursor.atEndOfMonth())
            val days = ChronoUnit.DAYS.between(monthStart, monthEnd) + 1L
            if (days >= bestDays) {
                bestDays = days
                bestYm = cursor
            }
            cursor = cursor.plusMonths(1)
        }
        return bestYm
    }

    fun isActiveBillingMonth(
        targetYear: Int,
        targetMonth: Int,
        today: LocalDate,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
    ): Boolean {
        val active = resolveActiveCycle(today, preferences)
        return active.year == targetYear && active.month == targetMonth
    }

    fun isInstallmentPaymentEligible(
        targetYear: Int,
        targetMonth: Int,
        today: LocalDate,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
        hasInflowForTargetMonth: Boolean = false,
    ): Boolean {
        if (hasInflowForTargetMonth) return true
        return isActiveBillingMonth(targetYear, targetMonth, today, preferences)
    }

    fun isBeforeActiveBillingMonth(
        targetYear: Int,
        targetMonth: Int,
        today: LocalDate,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
    ): Boolean {
        val active = resolveActiveCycle(today, preferences)
        val targetYm = targetYear * MONTHS_IN_YEAR + (targetMonth - 1)
        val activeYm = active.year * MONTHS_IN_YEAR + (active.month - 1)
        return targetYm < activeYm
    }

    fun isCustomCycle(preferences: BillingCyclePreferences): Boolean =
        preferences.hasValidCustomRange ||
            preferences.safeMonthStartDay != BillingCyclePreferences.DEFAULT_MONTH_START_DAY ||
            preferences.shiftEarlierOnWeekends

    private fun recurringCycleForMonth(
        year: Int,
        month: Int,
        preferences: BillingCyclePreferences,
    ): BillingCyclePeriod {
        val targetYm = YearMonth.of(year, month)
        val nominalStart = nominalStartDateFor(targetYm, preferences)
        val effectiveStart = applyWeekendShift(nominalStart, preferences.shiftEarlierOnWeekends)
        val nextMonthStart = applyWeekendShift(
            nominalStartDateFor(targetYm.plusMonths(1), preferences),
            preferences.shiftEarlierOnWeekends,
        )
        return BillingCyclePeriod(
            year = year,
            month = month,
            startDate = effectiveStart,
            endDate = nextMonthStart.minusDays(1),
            nominalStartDate = nominalStart,
            wasShiftedForWeekend = effectiveStart != nominalStart,
            isCustomRange = false,
        )
    }

    private fun nominalStartDateFor(
        targetYm: YearMonth,
        preferences: BillingCyclePreferences,
    ): LocalDate {
        val day = preferences.safeMonthStartDay
        val startYm = if (day >= PREVIOUS_MONTH_START_THRESHOLD_DAY) {
            targetYm.minusMonths(1)
        } else {
            targetYm
        }
        return startYm.atDay(day)
    }

    private fun applyWeekendShift(
        date: LocalDate,
        shiftEarlierOnWeekends: Boolean,
    ): LocalDate {
        if (!shiftEarlierOnWeekends) return date
        return when (date.dayOfWeek) {
            DayOfWeek.SATURDAY -> date.minusDays(1)
            DayOfWeek.SUNDAY -> date.minusDays(2)
            else -> date
        }
    }
}
