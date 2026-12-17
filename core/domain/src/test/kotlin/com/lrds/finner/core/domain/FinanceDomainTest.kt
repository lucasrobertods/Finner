package com.lrds.finner.core.domain

import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.domain.usecase.ObserveMonthlyDashboardUseCase
import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.Transaction
import com.lrds.finner.core.model.TransactionType
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceDomainTest {

    @Test
    fun `installment contract starting in Jan with 3 installments maps 1_3 Jan, 2_3 Feb, 3_3 Mar, null Apr`() {
        val contract = InstallmentContract(
            id = "test_3m",
            description = "Compra Parcelada 3x",
            monthlyAmountCents = 300_00L,
            currency = CurrencyCode.BRL,
            startYear = 2026,
            startMonth = 1,
            initialInstallmentNumber = 1,
            totalInstallments = 3,
            categoryId = "cat_br",
            userId = "lucas",
        )

        val jan = contract.projectForMonth(2026, 1)
        assertNotNull(jan)
        assertEquals("1/3", jan?.badgeText)
        assertEquals(2, jan?.remainingInstallmentsAfterThis)

        val feb = contract.projectForMonth(2026, 2)
        assertNotNull(feb)
        assertEquals("2/3", feb?.badgeText)
        assertEquals(1, feb?.remainingInstallmentsAfterThis)

        val mar = contract.projectForMonth(2026, 3)
        assertNotNull(mar)
        assertEquals("3/3", mar?.badgeText)
        assertEquals(0, mar?.remainingInstallmentsAfterThis)

        val apr = contract.projectForMonth(2026, 4)
        assertNull(apr)
    }

    @Test
    fun `ongoing Brazil loan at 34_48 in Jan 2026 projects accurately until 48_48`() {
        val carLoan = InstallmentContract(
            id = "car_loan",
            description = "Car Loan",
            monthlyAmountCents = 1450_00L,
            currency = CurrencyCode.BRL,
            startYear = 2026,
            startMonth = 1,
            initialInstallmentNumber = 34,
            totalInstallments = 48,
            categoryId = "cat_br",
            userId = "joint",
        )

        assertEquals("34/48", carLoan.projectForMonth(2026, 1)?.badgeText)
        assertEquals("35/48", carLoan.projectForMonth(2026, 2)?.badgeText)
        assertEquals("45/48", carLoan.projectForMonth(2026, 12)?.badgeText)
        assertEquals("48/48", carLoan.projectForMonth(2027, 3)?.badgeText)
        assertNull(carLoan.projectForMonth(2027, 4))
    }

    @Test
    fun `unpaid installment is excluded from actuals until marked paid for that month`() {
        val categories = listOf(
            Category(
                id = "cat_br",
                seriesId = "series_br",
                year = 2026,
                month = 11,
                name = "Apartamento",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = "Bills",
                plannedAmountCents = 2200_00L,
                currency = CurrencyCode.BRL,
            ),
        )
        val contract = InstallmentContract(
            id = "inst_apt",
            description = "Apartamento",
            monthlyAmountCents = 400_00L,
            currency = CurrencyCode.EUR,
            startYear = 2026,
            startMonth = 11,
            initialInstallmentNumber = 53,
            totalInstallments = 360,
            categoryId = "cat_br",
            type = TransactionType.EXPENSE_BRAZIL,
            userId = "lucas",
        )
        val rateNov = ExchangeRate(year = 2026, month = 11, eurToBrlRate = 5.50)

        val unpaidSummary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 11,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = emptyList(),
            contracts = listOf(contract),
            exchangeRate = rateNov,
            buckets = emptyList(),
        )
        assertEquals(0L, unpaidSummary.totalBrazilExpenseEurCents)
        assertEquals(0L, unpaidSummary.categoryReconciliations.first().realizadoEurCents)
        assertEquals(false, unpaidSummary.activeInstallments.first().isPaid)

        val paidContract = contract.withPaidForMonth(2026, 11, true)
        val paidSummary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 11,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = emptyList(),
            contracts = listOf(paidContract),
            exchangeRate = rateNov,
            buckets = emptyList(),
        )
        assertEquals(400_00L, paidSummary.totalBrazilExpenseEurCents)
        assertEquals(400_00L, paidSummary.categoryReconciliations.first().realizadoEurCents)
        assertEquals(true, paidSummary.activeInstallments.first().isPaid)
        assertEquals(false, paidContract.isPaidForMonth(2026, 12))
    }

    @Test
    fun `monthly dashboard calculation computes EUR base Falta Sobra and bucket percentage of total income`() {
        val categories = listOf(
            Category(
                id = "cat_sal",
                seriesId = "series_sal",
                year = 2026,
                month = 1,
                name = "Salário",
                type = TransactionType.INCOME,
                envelopeName = null,
                plannedAmountCents = 5000_00L,
                currency = CurrencyCode.EUR,
            ),
            Category(
                id = "cat_leisure",
                seriesId = "series_leisure",
                year = 2026,
                month = 1,
                name = "Zelda Game",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = "Personal",
                plannedAmountCents = 70_00L,
                currency = CurrencyCode.EUR,
            ),
            Category(
                id = "cat_rent",
                seriesId = "series_rent",
                year = 2026,
                month = 1,
                name = "Rent",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = "Bills",
                plannedAmountCents = 1500_00L,
                currency = CurrencyCode.EUR,
            ),
            Category(
                id = "cat_groceries",
                seriesId = "series_groceries",
                year = 2026,
                month = 1,
                name = "Alimentos",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = "Bills",
                plannedAmountCents = 400_00L,
                currency = CurrencyCode.EUR,
            ),
            Category(
                id = "cat_br",
                seriesId = "series_br",
                year = 2026,
                month = 1,
                name = "Brasil",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = "Bills",
                plannedAmountCents = 1288_00L,
                currency = CurrencyCode.BRL,
            ),
        )

        val transactions = listOf(
            Transaction(
                description = "Salário Lucas",
                amountCents = 5000_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(2026, 1, 1),
                categoryId = "cat_sal",
                type = TransactionType.INCOME,
                userId = "lucas",
            ),
            Transaction(
                description = "Aluguel",
                amountCents = 1350_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(2026, 1, 3),
                categoryId = "cat_rent",
                type = TransactionType.EXPENSE_LOCAL,
                userId = "joint",
            ),
        )

        val contracts = listOf(
            InstallmentContract(
                description = "Parcela Brasil",
                monthlyAmountCents = 644_00L,
                currency = CurrencyCode.BRL,
                startYear = 2026,
                startMonth = 1,
                initialInstallmentNumber = 1,
                totalInstallments = 3,
                categoryId = "cat_br",
                type = TransactionType.EXPENSE_BRAZIL,
                userId = "lucas",
                paidMonths = "2026-01",
            ),
        )

        val rateJan = ExchangeRate(
            year = 2026,
            month = 1,
            eurToBrlRate = 6.44,
        )

        val summary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 1,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = transactions,
            contracts = contracts,
            exchangeRate = rateJan,
            buckets = listOf(BudgetBucket(bucketName = "Investimentos")),
        )

        assertEquals(5000_00L, summary.totalIncomeEurCents)
        assertEquals(1350_00L, summary.totalLocalExpenseEurCents)
        assertEquals(644_00L, summary.totalBrazilExpenseBrlCents)
        assertEquals(100_00L, summary.totalBrazilExpenseEurCents)
        assertEquals(1450_00L, summary.totalOutflowsEurCents)
        assertEquals(3550_00L, summary.faltaSobraEurCents)

        val localExpenseNames = summary.categoryReconciliations
            .filter { it.category.type == TransactionType.EXPENSE_LOCAL }
            .map { "${it.category.envelopeName}:${it.category.name}" }
        assertEquals(
            listOf("Bills:Alimentos", "Bills:Rent", "Personal:Zelda Game"),
            localExpenseNames,
        )

        val rentRow = summary.categoryReconciliations.first { it.category.id == "cat_rent" }
        assertEquals(1500_00L, rentRow.previstoCents)
        assertEquals(1350_00L, rentRow.realizadoCents)
        assertEquals(150_00L, rentRow.disponivelCents)

        val brazilRow = summary.categoryReconciliations.first { it.category.id == "cat_br" }
        assertEquals(1288_00L, brazilRow.previstoCents)
        assertEquals(200_00L, brazilRow.previstoEurCents)
        assertEquals(100_00L, brazilRow.realizadoCents)
        assertEquals(100_00L, brazilRow.disponivelCents)

        val billsEnvelope = summary.envelopeSummaries.first { it.bucketName == "Bills" }
        assertEquals(1450_00L, billsEnvelope.actualEurCents)
        assertEquals(2100_00L, billsEnvelope.plannedEurCents)
        assertEquals(2100_00L, billsEnvelope.referenceBudgetEurCents)
        assertEquals(1450f / 2100f, billsEnvelope.usageFraction, 0.001f)
        assertEquals("42%", billsEnvelope.formattedPercentage)

        assertEquals(5000_00L, summary.plannedIncomeEurCents)
        assertEquals(2170_00L, summary.plannedOutflowsEurCents)
        assertEquals(2830_00L, summary.plannedSpareCashEurCents)
        val personalEnvelope = summary.envelopeSummaries.first { it.bucketName == "Personal" }
        assertEquals(2830_00L, personalEnvelope.plannedEurCents)
        assertEquals(3550_00L, personalEnvelope.actualEurCents)
        val ptBr = Locale.forLanguageTag("pt-BR")
        assertEquals("56,6%", personalEnvelope.formattedPercentage(ptBr))
        assertEquals("56.6%", personalEnvelope.formattedPercentage(Locale.US))

        val customEnvelope = summary.envelopeSummaries.firstOrNull { it.bucketName == "Investimentos" }
        assertNotNull(customEnvelope)
        assertEquals("0%", customEnvelope?.formattedPercentage(Locale.US))

        assertEquals("€100.00", CurrencyConverter.formatCents(100_00L, CurrencyCode.EUR, locale = Locale.US))
        assertEquals("€\u00A0100,00", CurrencyConverter.formatCents(100_00L, CurrencyCode.EUR, locale = ptBr))
    }

    @Test
    fun `percentage-based category dynamically recalculates planned amount when planned inflows change`() {
        val rate = ExchangeRate(year = 2026, month = 1, eurToBrlRate = 5.50)
        val initialCategories = listOf(
            Category(
                id = "cat_sal",
                year = 2026,
                month = 1,
                name = "Salary",
                type = TransactionType.INCOME,
                envelopeName = null,
                plannedAmountCents = 4000_00L,
                currency = CurrencyCode.EUR,
            ),
            Category(
                id = "cat_savings",
                year = 2026,
                month = 1,
                name = "Emergency Fund",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = "Reserve",
                plannedAmountCents = 0L,
                plannedPercentage = 20.0,
                currency = CurrencyCode.EUR,
            ),
        )

        val initialSummary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 1,
            selectedUserFilter = null,
            categories = initialCategories,
            allTransactions = emptyList(),
            contracts = emptyList(),
            exchangeRate = rate,
            buckets = emptyList(),
        )

        val initialRow = initialSummary.categoryReconciliations.first { it.category.id == "cat_savings" }
        assertEquals(800_00L, initialRow.previstoCents)
        assertEquals(800_00L, initialRow.previstoEurCents)

        val updatedCategories = initialCategories.map {
            if (it.id == "cat_sal") it.copy(plannedAmountCents = 6000_00L) else it
        }
        val updatedSummary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 1,
            selectedUserFilter = null,
            categories = updatedCategories,
            allTransactions = emptyList(),
            contracts = emptyList(),
            exchangeRate = rate,
            buckets = emptyList(),
        )
        val updatedRow = updatedSummary.categoryReconciliations.first { it.category.id == "cat_savings" }
        assertEquals(1200_00L, updatedRow.previstoCents)
        assertEquals(1200_00L, updatedRow.previstoEurCents)
    }

    @Test
    fun `brazil category with EUR entry computes remaining and full progress accurately`() {
        val rate = ExchangeRate(year = 2026, month = 12, eurToBrlRate = 6.11)
        val categories = listOf(
            Category(
                id = "cat_condo",
                year = 2026,
                month = 12,
                name = "Condomínio",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = "Bills",
                plannedAmountCents = 450_00L,
                currency = CurrencyCode.BRL,
            ),
        )

        val beforeSummary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 12,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = emptyList(),
            contracts = emptyList(),
            exchangeRate = rate,
            buckets = emptyList(),
        )

        val beforeRow = beforeSummary.categoryReconciliations.first()
        assertEquals(450_00L, beforeRow.previstoCents)
        assertEquals(73_65L, beforeRow.previstoEurCents)
        assertEquals(0L, beforeRow.realizadoCents)
        assertEquals(73_65L, beforeRow.disponivelCents)
        assertEquals(0f, beforeRow.progressFraction, 0.0001f)

        val eurEntry = Transaction(
            id = "tx_condo_eur",
            description = "Condomínio",
            amountCents = 73_65L,
            currency = CurrencyCode.EUR,
            date = LocalDate.of(2026, 12, 17),
            categoryId = "cat_condo",
            type = TransactionType.EXPENSE_BRAZIL,
            userId = "lucas",
        )

        val afterSummary = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 12,
            selectedUserFilter = null,
            categories = categories,
            allTransactions = listOf(eurEntry),
            contracts = emptyList(),
            exchangeRate = rate,
            buckets = emptyList(),
        )

        val afterRow = afterSummary.categoryReconciliations.first()
        assertEquals(450_00L, afterRow.previstoCents)
        assertEquals(73_65L, afterRow.previstoEurCents)
        assertEquals(73_65L, afterRow.realizadoCents)
        assertEquals(73_65L, afterRow.realizadoEurCents)
        assertEquals(0L, afterRow.disponivelCents)
        assertEquals(1f, afterRow.progressFraction, 0.0001f)
    }
}
