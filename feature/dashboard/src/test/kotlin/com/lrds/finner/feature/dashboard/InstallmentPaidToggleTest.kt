package com.lrds.finner.feature.dashboard

import com.lrds.finner.core.domain.usecase.ObserveMonthlyDashboardUseCase
import com.lrds.finner.core.model.ActiveInstallmentItem
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.TransactionType
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentPaidToggleTest {

    private val currentMonthDate = LocalDate.of(2026, 6, 15)

    private fun sampleContract(paidMonths: String = ""): InstallmentContract =
        InstallmentContract(
            id = "inst_car",
            description = "Car Loan",
            monthlyAmountCents = 1100_00L, // R$ 1.100,00 -> € 200,00 at 5.50
            currency = CurrencyCode.BRL,
            startYear = 2026,
            startMonth = 1,
            initialInstallmentNumber = 1,
            totalInstallments = 12,
            categoryId = "cat_br",
            type = TransactionType.EXPENSE_BRAZIL,
            userId = "lucas",
            paidMonths = paidMonths,
        )

    private fun installmentItemFor(
        contract: InstallmentContract,
        year: Int,
        month: Int,
    ): ActiveInstallmentItem {
        val projection = contract.projectForMonth(year, month)!!
        return ActiveInstallmentItem(
            projection = projection,
            amountOriginalCents = contract.monthlyAmountCents,
            currency = contract.currency,
            amountEurCents = 200_00L,
            categoryName = "Brazil",
            isPaid = contract.isPaidForMonth(year, month),
        )
    }

    @Test
    fun `requestToggle on past month emits past date-restricted feedback without mutating state`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val pastItem = installmentItemFor(sampleContract(), year = 2026, month = 5)

        val eligible = controller.requestToggle(pastItem, today = currentMonthDate)

        assertFalse(eligible)
        assertNull(controller.pendingConfirmation.value)
        assertTrue(saved.isEmpty())

        val feedback = controller.feedbackEvents.first()
        assertEquals(
            InstallmentToggleFeedback.DateRestricted(
                targetYear = 2026,
                targetMonth = 5,
                isPastMonth = true,
            ),
            feedback,
        )
    }

    @Test
    fun `requestToggle on future month emits future date-restricted feedback without mutating state`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val futureItem = installmentItemFor(sampleContract(), year = 2026, month = 8)

        val eligible = controller.requestToggle(futureItem, today = currentMonthDate)

        assertFalse(eligible)
        assertNull(controller.pendingConfirmation.value)
        assertTrue(saved.isEmpty())

        val feedback = controller.feedbackEvents.first()
        assertEquals(
            InstallmentToggleFeedback.DateRestricted(
                targetYear = 2026,
                targetMonth = 8,
                isPastMonth = false,
            ),
            feedback,
        )
    }

    @Test
    fun `requestToggle on current month requires confirmation and canceling leaves state unchanged`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val currentItem = installmentItemFor(sampleContract(), year = 2026, month = 6)

        val eligible = controller.requestToggle(currentItem, today = currentMonthDate)

        assertTrue(eligible)
        assertEquals(currentItem, controller.pendingConfirmation.value)
        assertTrue(saved.isEmpty())

        controller.dismissConfirmation()

        assertNull(controller.pendingConfirmation.value)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `confirmToggle marks unpaid current-month installment paid and updates actual totals`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val initialContract = sampleContract(paidMonths = "")
        val currentItem = installmentItemFor(initialContract, year = 2026, month = 6)

        assertTrue(controller.requestToggle(currentItem, today = currentMonthDate))
        assertNotNull(controller.pendingConfirmation.value)

        val confirmed = controller.confirmToggle(today = currentMonthDate)

        assertTrue(confirmed)
        assertNull(controller.pendingConfirmation.value)
        assertEquals(1, saved.size)
        val updatedContract = saved.single()
        assertTrue(updatedContract.isPaidForMonth(2026, 6))
        assertEquals("6/12", currentItem.projection.badgeText)

        val categories = listOf(
            Category(
                id = "cat_br",
                seriesId = "series_br",
                year = 2026,
                month = 6,
                name = "Brazil",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = "Bills",
                plannedAmountCents = 1100_00L,
                currency = CurrencyCode.BRL,
            ),
        )
        val rate = ExchangeRate(year = 2026, month = 6, eurToBrlRate = 5.50)

        val beforeData = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 6,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = emptyList(),
            contracts = listOf(initialContract),
            exchangeRate = rate,
            buckets = emptyList(),
        )
        val afterData = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 6,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = emptyList(),
            contracts = listOf(updatedContract),
            exchangeRate = rate,
            buckets = emptyList(),
        )

        assertEquals(0L, beforeData.totalBrazilExpenseEurCents)
        assertEquals(200_00L, afterData.totalBrazilExpenseEurCents)
        assertEquals(200_00L, afterData.categoryReconciliations.first().realizadoEurCents)
    }

    @Test
    fun `confirmToggle unmarks already paid current-month installment`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val paidContract = sampleContract(paidMonths = "2026-06")
        val paidItem = installmentItemFor(paidContract, year = 2026, month = 6)

        assertTrue(paidItem.isPaid)
        assertTrue(controller.requestToggle(paidItem, today = currentMonthDate))

        val confirmed = controller.confirmToggle(today = currentMonthDate)

        assertTrue(confirmed)
        assertNull(controller.pendingConfirmation.value)
        assertEquals(1, saved.size)
        assertFalse(saved.single().isPaidForMonth(2026, 6))
    }

    @Test
    fun `future month with existing inflow entry is eligible to mark and unmark as paid`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val futureContract = sampleContract(paidMonths = "")
        val futureItem = installmentItemFor(futureContract, year = 2026, month = 7)

        val eligible = controller.requestToggle(
            item = futureItem,
            today = currentMonthDate, // June 15, 2026
            hasInflowForTargetMonth = true,
        )

        assertTrue(eligible)
        assertEquals(futureItem, controller.pendingConfirmation.value)

        val confirmed = controller.confirmToggle(today = currentMonthDate)
        assertTrue(confirmed)
        assertEquals(1, saved.size)
        assertTrue(saved.single().isPaidForMonth(2026, 7))
    }

    @Test
    fun `billing cycle start day 25 with weekend shift unlocks upcoming month on Friday`() = runTest {
        val saved = mutableListOf<InstallmentContract>()
        val controller = InstallmentPaidToggleController(onSaveContract = { saved.add(it) })
        val prefs = BillingCyclePreferences(monthStartDay = 25, shiftEarlierOnWeekends = true)
        val fridayJan23 = LocalDate.of(2026, 1, 23) // Jan 25 is Sunday -> Feb cycle active

        val febItem = installmentItemFor(sampleContract(), year = 2026, month = 2)
        assertTrue(
            controller.requestToggle(
                item = febItem,
                today = fridayJan23,
                billingCyclePreferences = prefs,
                hasInflowForTargetMonth = false,
            ),
        )
        assertTrue(controller.confirmToggle(today = fridayJan23))
        assertTrue(saved.single().isPaidForMonth(2026, 2))

        // January is now a past billing month when no inflow exists
        val janItem = installmentItemFor(sampleContract(), year = 2026, month = 1)
        assertFalse(
            controller.requestToggle(
                item = janItem,
                today = fridayJan23,
                billingCyclePreferences = prefs,
                hasInflowForTargetMonth = false,
            ),
        )
        val feedback = controller.feedbackEvents.first()
        assertEquals(
            InstallmentToggleFeedback.DateRestricted(
                targetYear = 2026,
                targetMonth = 1,
                isPastMonth = true,
            ),
            feedback,
        )
    }
}
