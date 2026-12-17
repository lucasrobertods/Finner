package com.lrds.finner.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingCycleCalculatorTest {

    @Test
    fun `default preferences match strict calendar month`() {
        val prefs = BillingCyclePreferences()
        val feb = BillingCycleCalculator.cycleForMonth(2026, 2, prefs)

        assertEquals(LocalDate.of(2026, 2, 1), feb.startDate)
        assertEquals(LocalDate.of(2026, 2, 28), feb.endDate)
        assertFalse(feb.wasShiftedForWeekend)
        assertFalse(BillingCycleCalculator.isCustomCycle(prefs))

        val active = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 6, 15), prefs)
        assertEquals(2026, active.year)
        assertEquals(6, active.month)
    }

    @Test
    fun `day 25 without weekend shift starts upcoming month on 25th of previous month`() {
        val prefs = BillingCyclePreferences(monthStartDay = 25, shiftEarlierOnWeekends = false)
        val feb = BillingCycleCalculator.cycleForMonth(2026, 2, prefs)

        assertEquals(LocalDate.of(2026, 1, 25), feb.startDate)
        assertEquals(LocalDate.of(2026, 2, 24), feb.endDate)
        assertFalse(feb.wasShiftedForWeekend)

        val beforeStart = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 1, 24), prefs)
        assertEquals(2026, beforeStart.year)
        assertEquals(1, beforeStart.month)

        val onStart = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 1, 25), prefs)
        assertEquals(2026, onStart.year)
        assertEquals(2, onStart.month)
    }

    @Test
    fun `day 25 with weekend shift moves Sunday and Saturday start dates to preceding Friday`() {
        val prefs = BillingCyclePreferences(monthStartDay = 25, shiftEarlierOnWeekends = true)

        // Jan 25, 2026 is Sunday -> shifts to Friday Jan 23, 2026 for February 2026 cycle
        val feb = BillingCycleCalculator.cycleForMonth(2026, 2, prefs)
        assertEquals(LocalDate.of(2026, 1, 23), feb.startDate)
        assertEquals(LocalDate.of(2026, 1, 25), feb.nominalStartDate)
        assertTrue(feb.wasShiftedForWeekend)
        assertEquals(LocalDate.of(2026, 2, 24), feb.endDate)

        val activeOnThursday = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 1, 22), prefs)
        assertEquals(1, activeOnThursday.month)
        val activeOnFriday = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 1, 23), prefs)
        assertEquals(2, activeOnFriday.month)

        // Apr 25, 2026 is Saturday -> shifts to Friday Apr 24, 2026 for May 2026 cycle
        val may = BillingCycleCalculator.cycleForMonth(2026, 5, prefs)
        assertEquals(LocalDate.of(2026, 4, 24), may.startDate)
        assertEquals(LocalDate.of(2026, 4, 25), may.nominalStartDate)
        assertTrue(may.wasShiftedForWeekend)

        val activeOnApr24 = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 4, 24), prefs)
        assertEquals(5, activeOnApr24.month)
    }

    @Test
    fun `year boundary rolls December 25 into January of next year`() {
        val prefs = BillingCyclePreferences(monthStartDay = 25, shiftEarlierOnWeekends = false)
        val jan2027 = BillingCycleCalculator.cycleForMonth(2027, 1, prefs)

        assertEquals(LocalDate.of(2026, 12, 25), jan2027.startDate)
        assertEquals(LocalDate.of(2027, 1, 24), jan2027.endDate)

        val active = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 12, 25), prefs)
        assertEquals(2027, active.year)
        assertEquals(1, active.month)
    }

    @Test
    fun `same-month start day 5 starts on 5th of the same calendar month`() {
        val prefs = BillingCyclePreferences(monthStartDay = 5, shiftEarlierOnWeekends = false)
        val june = BillingCycleCalculator.cycleForMonth(2026, 6, prefs)

        assertEquals(LocalDate.of(2026, 6, 5), june.startDate)
        assertEquals(LocalDate.of(2026, 7, 4), june.endDate)

        assertEquals(5, BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 6, 4), prefs).month)
        assertEquals(6, BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 6, 5), prefs).month)
    }

    @Test
    fun `every calendar day of 2026 resolves to a contiguous cycle with no gaps or overlaps`() {
        val prefs = BillingCyclePreferences(monthStartDay = 25, shiftEarlierOnWeekends = true)
        var date = LocalDate.of(2026, 1, 1)
        val end = LocalDate.of(2026, 12, 31)
        while (!date.isAfter(end)) {
            val resolved = BillingCycleCalculator.resolveActiveCycle(date, prefs)
            assertFalse("Date $date before cycle start ${resolved.startDate}", date.isBefore(resolved.startDate))
            assertFalse("Date $date after cycle end ${resolved.endDate}", date.isAfter(resolved.endDate))
            date = date.plusDays(1)
        }
    }

    @Test
    fun `installment payment eligibility allows active billing month or any month with inflow`() {
        val prefs = BillingCyclePreferences(monthStartDay = 25, shiftEarlierOnWeekends = true)
        val today = LocalDate.of(2026, 1, 23) // Active billing month is Feb 2026

        // Active billing month without inflow -> eligible
        assertTrue(
            BillingCycleCalculator.isInstallmentPaymentEligible(
                targetYear = 2026,
                targetMonth = 2,
                today = today,
                preferences = prefs,
                hasInflowForTargetMonth = false,
            ),
        )
        // Future month without inflow -> not eligible
        assertFalse(
            BillingCycleCalculator.isInstallmentPaymentEligible(
                targetYear = 2026,
                targetMonth = 3,
                today = today,
                preferences = prefs,
                hasInflowForTargetMonth = false,
            ),
        )
        // Future month with inflow -> eligible
        assertTrue(
            BillingCycleCalculator.isInstallmentPaymentEligible(
                targetYear = 2026,
                targetMonth = 3,
                today = today,
                preferences = prefs,
                hasInflowForTargetMonth = true,
            ),
        )
        // Past month without inflow -> not eligible
        assertFalse(
            BillingCycleCalculator.isInstallmentPaymentEligible(
                targetYear = 2026,
                targetMonth = 1,
                today = today,
                preferences = prefs,
                hasInflowForTargetMonth = false,
            ),
        )
        // Past month with inflow -> eligible
        assertTrue(
            BillingCycleCalculator.isInstallmentPaymentEligible(
                targetYear = 2026,
                targetMonth = 1,
                today = today,
                preferences = prefs,
                hasInflowForTargetMonth = true,
            ),
        )
    }

    @Test
    fun `custom start and end date range supports early holiday payroll and resumes monthly cycle afterwards`() {
        val prefs = BillingCyclePreferences(
            mode = BillingCycleMode.CUSTOM_RANGE,
            monthStartDay = 25,
            shiftEarlierOnWeekends = true,
            customStartDateEpochDay = LocalDate.of(2026, 12, 17).toEpochDay(),
            customEndDateEpochDay = LocalDate.of(2027, 1, 24).toEpochDay(),
        )

        // On Dec 17, 2026 -> active cycle is Jan 2027 (Dec 17 - Jan 24, 39 days)
        val activeOnDec17 = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2026, 12, 17), prefs)
        assertEquals(2027, activeOnDec17.year)
        assertEquals(1, activeOnDec17.month)
        assertEquals(LocalDate.of(2026, 12, 17), activeOnDec17.startDate)
        assertEquals(LocalDate.of(2027, 1, 24), activeOnDec17.endDate)
        assertEquals(39L, activeOnDec17.durationDays)
        assertTrue(activeOnDec17.isCustomRange)

        // cycleForMonth(2027, 1) returns the custom range
        val jan2027 = BillingCycleCalculator.cycleForMonth(2027, 1, prefs)
        assertEquals(LocalDate.of(2026, 12, 17), jan2027.startDate)
        assertEquals(LocalDate.of(2027, 1, 24), jan2027.endDate)
        assertTrue(jan2027.isCustomRange)

        // Installments for Jan 2027 are eligible on Dec 17, 2026
        assertTrue(
            BillingCycleCalculator.isInstallmentPaymentEligible(
                targetYear = 2027,
                targetMonth = 1,
                today = LocalDate.of(2026, 12, 17),
                preferences = prefs,
                hasInflowForTargetMonth = false,
            ),
        )

        // On Jan 25, 2027 (after custom end date) -> resumes recurring monthly cycle for Feb 2027
        val activeOnJan25 = BillingCycleCalculator.resolveActiveCycle(LocalDate.of(2027, 1, 25), prefs)
        assertEquals(2027, activeOnJan25.year)
        assertEquals(2, activeOnJan25.month)
        assertEquals(LocalDate.of(2027, 1, 25), activeOnJan25.startDate)
        assertEquals(LocalDate.of(2027, 2, 24), activeOnJan25.endDate)
        assertFalse(activeOnJan25.isCustomRange)
    }
}
