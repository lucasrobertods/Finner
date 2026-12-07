package com.lrds.finner

import com.lrds.finner.data.local.DemoBudgetSeeder
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.TransactionType
import com.lrds.finner.domain.usecase.ObserveMonthlyDashboardUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoBudgetSeederTest {

    @Test
    fun `demo seeder is deterministic and prefixes all entity IDs for safe one-tap reset`() {
        val first = DemoBudgetSeeder.build(year = 2026, month = 6, nowMillis = 1_000L)
        val second = DemoBudgetSeeder.build(year = 2026, month = 6, nowMillis = 1_000L)

        assertEquals(first, second)
        assertTrue(first.categories.isNotEmpty())
        assertTrue(first.transactions.isNotEmpty())
        assertTrue(first.installmentContracts.isNotEmpty())
        assertTrue(first.goals.isNotEmpty())
        assertTrue(first.exchangeRates.map { it.month } == (6..12).toList())

        assertTrue(first.categories.all { it.id.startsWith(DemoBudgetSeeder.DEMO_ID_PREFIX) })
        assertTrue(first.transactions.all { it.id.startsWith(DemoBudgetSeeder.DEMO_ID_PREFIX) })
        assertTrue(first.installmentContracts.all { it.id.startsWith(DemoBudgetSeeder.DEMO_ID_PREFIX) })
        assertTrue(first.goals.all { it.id.startsWith(DemoBudgetSeeder.DEMO_ID_PREFIX) })
        assertTrue(first.exchangeRates.all { it.updatedByUserId == DemoBudgetSeeder.DEMO_USER_ID })
    }

    @Test
    fun `demo snapshot reconciles multi-currency inflows, outflows, Brazil categories, installments, and buckets`() {
        val snapshot = DemoBudgetSeeder.build(year = 2026, month = 6)
        val juneCategories = snapshot.categories.filter { it.month == 6 }
        val juneRate = snapshot.exchangeRates.first { it.month == 6 }

        val dashboard = ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(
            year = 2026,
            month = 6,
            selectedUserFilter = null,
            categories = juneCategories,
            allTransactions = snapshot.transactions,
            contracts = snapshot.installmentContracts,
            exchangeRate = juneRate,
            buckets = snapshot.buckets,
        )

        // Inflows: € 4.500,00 (Salary) + € 650,00 (Freelance) = € 5.150,00
        assertEquals(5150_00L, dashboard.plannedIncomeEurCents)
        assertEquals(5150_00L, dashboard.totalIncomeEurCents)

        // Percentage-based Reserve category: 20% of € 5.150,00 = € 1.030,00
        val reserveRow = dashboard.categoryReconciliations.firstOrNull { it.category.name == "Emergency & ETFs" }
        assertNotNull(reserveRow)
        assertEquals(1030_00L, reserveRow?.previstoCents)

        // Brazil categories exist in BRL and reconcile paid entries against EUR
        val brazilCategories = juneCategories.filter { it.type == TransactionType.EXPENSE_BRAZIL }
        assertTrue(brazilCategories.size >= 2)
        assertTrue(brazilCategories.all { it.currency == CurrencyCode.BRL })
        // Wise remittance (€ 180) + paid mortgage installment (€ 485) = € 665 (unpaid € 95 flight excluded)
        assertEquals(665_00L, dashboard.totalBrazilExpenseEurCents)

        // Active 1/N installments include both paid and unpaid items
        assertEquals(3, dashboard.activeInstallments.size)
        assertEquals(2, dashboard.activeInstallments.count { it.isPaid })
        assertEquals(1, dashboard.activeInstallments.count { !it.isPaid })

        // Custom bucket and bucket-linked goals
        assertNotNull(dashboard.envelopeSummaries.firstOrNull { it.bucketName == DemoBudgetSeeder.DEMO_CUSTOM_BUCKET })
        assertTrue(snapshot.goals.all { !it.bucketName.isNullOrBlank() })
    }
}
