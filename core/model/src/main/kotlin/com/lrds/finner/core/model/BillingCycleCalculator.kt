package com.lrds.finner.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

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
)

/**
 * Resolves billing-cycle date boundaries, active budget months, and installment payment
 * eligibility from a configurable month start day (`1..28`) with optional weekend shift.
 *
 * Days `1..15` start inside the same calendar month (e.g., day 5 -> Jan 5..Feb 4 for January).
 * Days `16..28` start in the previous calendar month (e.g., day 25 -> Dec 25..Jan 24 for January),
 * matching salary cycles paid near the end of the preceding month for the upcoming budget month.
 */
object BillingCycleCalculator {
    const val PREVIOUS_MONTH_START_THRESHOLD_DAY = 16
    private const val MONTHS_IN_YEAR = 12

    fun cycleForMonth(
        year: Int,
        month: Int,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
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
        )
    }

    fun resolveActiveCycle(
        today: LocalDate,
        preferences: BillingCyclePreferences = BillingCyclePreferences(),
    ): BillingCyclePeriod {
        val baseYm = YearMonth.from(today)
        val candidates = listOf(
            baseYm.minusMonths(1),
            baseYm,
            baseYm.plusMonths(1),
        )
        for (candidate in candidates) {
            val period = cycleForMonth(candidate.year, candidate.monthValue, preferences)
            if (!today.isBefore(period.startDate) && !today.isAfter(period.endDate)) {
                return period
            }
        }
        return cycleForMonth(baseYm.year, baseYm.monthValue, preferences)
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
        preferences.safeMonthStartDay != BillingCyclePreferences.DEFAULT_MONTH_START_DAY ||
            preferences.shiftEarlierOnWeekends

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
