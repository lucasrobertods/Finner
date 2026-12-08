package com.lrds.finner

import com.lrds.finner.data.local.entity.CategoryEntity
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.ExchangeRateEntity
import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.data.local.entity.TransactionType
import com.lrds.finner.domain.model.ActiveInstallmentItem
import com.lrds.finner.domain.usecase.ObserveMonthlyDashboardUseCase
import com.lrds.finner.ui.dashboard.InstallmentPaidToggleController
import com.lrds.finner.ui.dashboard.InstallmentToggleFeedback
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

    private fun sampleContract(paidMonths: String = ""): InstallmentContractEntity =
        InstallmentContractEntity(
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
        contract: InstallmentContractEntity,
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
        val saved = mutableListOf<InstallmentContractEntity>()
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
        val saved = mutableListOf<InstallmentContractEntity>()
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
        val saved = mutableListOf<InstallmentContractEntity>()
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
        val saved = mutableListOf<InstallmentContractEntity>()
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
            CategoryEntity(
                id = "cat_br",
                seriesId = "series_br",
                year = 2026,
                month = 6,
                name = "Brazil",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = "Bills",
                plannedAmountCents = 1100_00L,
                currency = CurrencyCode.BRL,
            )
        )
        val rate = ExchangeRateEntity(year = 2026, month = 6, eurToBrlRate = 5.50)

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
        val saved = mutableListOf<InstallmentContractEntity>()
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
}
