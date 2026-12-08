package com.lrds.finner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.data.local.entity.TransactionType
import com.lrds.finner.domain.model.ActiveInstallmentItem
import com.lrds.finner.domain.model.MonthlyDashboardData
import com.lrds.finner.ui.dashboard.MonthlyDashboardScreen
import com.lrds.finner.ui.theme.FinnerTheme
import com.lrds.finner.ui.transaction.ConfirmInstallmentPaidSheetContent
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InstallmentPaidToggleUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItem(
        year: Int,
        month: Int,
        isPaid: Boolean,
    ): ActiveInstallmentItem {
        val contract = InstallmentContractEntity(
            id = "inst_ui",
            description = "Car Loan",
            monthlyAmountCents = 1450_00L,
            currency = CurrencyCode.BRL,
            startYear = year,
            startMonth = 1,
            initialInstallmentNumber = 1,
            totalInstallments = 12,
            categoryId = "cat_br",
            type = TransactionType.EXPENSE_BRAZIL,
            paidMonths = if (isPaid) InstallmentContractEntity.monthKey(year, month) else "",
        )
        return ActiveInstallmentItem(
            projection = contract.projectForMonth(year, month)!!,
            amountOriginalCents = 1450_00L,
            currency = CurrencyCode.BRL,
            amountEurCents = 263_64L,
            categoryName = "Brazil",
            isPaid = isPaid,
        )
    }

    @Test
    fun confirmSheet_showsDetailsAndTriggersMarkAsPaid() {
        var confirmed = 0
        var dismissed = 0
        val item = sampleItem(year = 2026, month = 6, isPaid = false)

        composeRule.setContent {
            FinnerTheme {
                ConfirmInstallmentPaidSheetContent(
                    item = item,
                    onDismiss = { dismissed++ },
                    onConfirm = { confirmed++ },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText("Car Loan").assertIsDisplayed()
        composeRule.onNodeWithText("6/12").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.installment_confirm_mark_paid_action)).assertIsDisplayed()

        composeRule.onNodeWithTag("installment_confirm_action").performClick()
        assertEquals(1, confirmed)
        assertEquals(0, dismissed)
    }

    @Test
    fun confirmSheet_forPaidItem_showsUnmarkAndCancelDoesNotConfirm() {
        var confirmed = 0
        var dismissed = 0
        val item = sampleItem(year = 2026, month = 6, isPaid = true)

        composeRule.setContent {
            FinnerTheme {
                ConfirmInstallmentPaidSheetContent(
                    item = item,
                    onDismiss = { dismissed++ },
                    onConfirm = { confirmed++ },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.installment_confirm_unmark_paid_action)).assertIsDisplayed()

        composeRule.onNodeWithTag("installment_cancel_action").performClick()
        assertEquals(0, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun dashboardInstallmentToggle_outsideCurrentMonth_remainsTappableForFeedback() {
        val futureDate = LocalDate.now().plusMonths(2)
        val futureItem = sampleItem(
            year = futureDate.year,
            month = futureDate.monthValue,
            isPaid = false,
        )
        val monthData = MonthlyDashboardData(
            year = futureDate.year,
            month = futureDate.monthValue,
            eurToBrlRate = 5.50,
            lastUpdatedDate = futureDate,
            totalIncomeEurCents = 5000_00L,
            totalLocalExpenseEurCents = 1000_00L,
            totalBrazilExpenseBrlCents = 0L,
            totalBrazilExpenseEurCents = 0L,
            totalOutflowsEurCents = 1000_00L,
            faltaSobraEurCents = 4000_00L,
            faltaSobraBrlCents = 22000_00L,
            activeInstallments = listOf(futureItem),
            categoryReconciliations = emptyList(),
            envelopeSummaries = emptyList(),
            transactions = emptyList(),
        )

        var tappedItem: ActiveInstallmentItem? = null
        composeRule.setContent {
            FinnerTheme {
                MonthlyDashboardScreen(
                    selectedYear = futureDate.year,
                    availableMonths = listOf(futureDate.monthValue),
                    selectedMonth = futureDate.monthValue,
                    monthlyDataByMonth = mapOf(futureDate.monthValue to monthData),
                    onSelectMonth = {},
                    onAddTransaction = {},
                    onEditExchangeRate = {},
                    onAddBucket = {},
                    onOpenDetails = { _, _, _ -> },
                    onToggleInstallmentPaid = { tappedItem = it },
                    onEditInstallment = {},
                )
            }
        }

        composeRule.onNodeWithTag("installment_paid_toggle_inst_ui")
            .assertIsEnabled()
            .performClick()

        assertEquals(futureItem, tappedItem)
    }
}
