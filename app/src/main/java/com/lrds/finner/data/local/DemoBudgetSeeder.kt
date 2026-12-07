package com.lrds.finner.data.local

import com.lrds.finner.data.local.entity.BudgetBucketEntity
import com.lrds.finner.data.local.entity.CategoryEntity
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.EnvelopeType
import com.lrds.finner.data.local.entity.ExchangeRateEntity
import com.lrds.finner.data.local.entity.GoalEntity
import com.lrds.finner.data.local.entity.GoalPriority
import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.data.local.entity.SyncStatus
import com.lrds.finner.data.local.entity.TransactionEntity
import com.lrds.finner.data.local.entity.TransactionType
import java.time.LocalDate

data class DemoBudgetSnapshot(
    val buckets: List<BudgetBucketEntity>,
    val exchangeRates: List<ExchangeRateEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val installmentContracts: List<InstallmentContractEntity>,
    val goals: List<GoalEntity>,
)

/**
 * Generates a deterministic, idempotent multi-currency sample budget for portfolio reviewers
 * and local offline exploration. All generated IDs share [DEMO_ID_PREFIX] so they can be
 * cleanly cleared in one tap without touching user-created records.
 */
object DemoBudgetSeeder {
    const val DEMO_ID_PREFIX = "demo_"
    const val DEMO_USER_ID = "demo_user"
    const val DEMO_CUSTOM_BUCKET = "Travel"
    const val DEMO_EUR_TO_BRL_RATE = 5.85

    private data class CategoryBlueprint(
        val key: String,
        val name: String,
        val type: TransactionType,
        val envelopeName: String?,
        val plannedAmountCents: Long,
        val plannedPercentage: Double? = null,
        val currency: CurrencyCode = CurrencyCode.EUR,
        val sortOrder: Int = 0,
    )

    fun build(
        year: Int,
        month: Int,
        userId: String = DEMO_USER_ID,
        userDisplayName: String = "Demo Member",
        nowMillis: Long = System.currentTimeMillis(),
    ): DemoBudgetSnapshot {
        val safeMonth = month.coerceIn(1, 12)
        val seedMonths = (safeMonth..12).toList()

        val buckets = listOf(
            BudgetBucketEntity(
                bucketName = DEMO_CUSTOM_BUCKET,
                sortOrder = 10,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            )
        )

        val exchangeRates = seedMonths.map { m ->
            ExchangeRateEntity(
                year = year,
                month = m,
                eurToBrlRate = DEMO_EUR_TO_BRL_RATE,
                lastUpdatedDate = LocalDate.of(year, m, 1),
                updatedByUserId = DEMO_USER_ID,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            )
        }

        val blueprints = listOf(
            // Inflows (€)
            CategoryBlueprint(
                key = "cat_salary",
                name = "Salary",
                type = TransactionType.INCOME,
                envelopeName = null,
                plannedAmountCents = 4500_00L,
                sortOrder = 1,
            ),
            CategoryBlueprint(
                key = "cat_freelance",
                name = "Freelance & Advisory",
                type = TransactionType.INCOME,
                envelopeName = null,
                plannedAmountCents = 650_00L,
                sortOrder = 2,
            ),
            // Outflows (€)
            CategoryBlueprint(
                key = "cat_rent",
                name = "Rent & Utilities",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = EnvelopeType.BILLS.displayName,
                plannedAmountCents = 1450_00L,
                sortOrder = 10,
            ),
            CategoryBlueprint(
                key = "cat_groceries",
                name = "Groceries",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = EnvelopeType.BILLS.displayName,
                plannedAmountCents = 550_00L,
                sortOrder = 11,
            ),
            CategoryBlueprint(
                key = "cat_reserve",
                name = "Emergency & ETFs",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = EnvelopeType.RESERVE.displayName,
                plannedAmountCents = 0L,
                plannedPercentage = 20.0,
                sortOrder = 20,
            ),
            CategoryBlueprint(
                key = "cat_dining",
                name = "Dining & Weekend",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = EnvelopeType.JOINT.displayName,
                plannedAmountCents = 350_00L,
                sortOrder = 30,
            ),
            CategoryBlueprint(
                key = "cat_personal",
                name = "Personal & Tech",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = EnvelopeType.PERSONAL.displayName,
                plannedAmountCents = 250_00L,
                sortOrder = 40,
            ),
            CategoryBlueprint(
                key = "cat_travel",
                name = "European Getaways",
                type = TransactionType.EXPENSE_LOCAL,
                envelopeName = DEMO_CUSTOM_BUCKET,
                plannedAmountCents = 300_00L,
                sortOrder = 50,
            ),
            // Brazil (R$)
            CategoryBlueprint(
                key = "cat_br_apartment",
                name = "Apartamento SP",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = EnvelopeType.BILLS.displayName,
                plannedAmountCents = 2925_00L, // R$ 2.925,00 -> € 500,00 at 5.85
                currency = CurrencyCode.BRL,
                sortOrder = 60,
            ),
            CategoryBlueprint(
                key = "cat_br_family",
                name = "Família & Cartão BR",
                type = TransactionType.EXPENSE_BRAZIL,
                envelopeName = EnvelopeType.JOINT.displayName,
                plannedAmountCents = 1755_00L, // R$ 1.755,00 -> € 300,00 at 5.85
                currency = CurrencyCode.BRL,
                sortOrder = 61,
            ),
        )

        fun categoryId(key: String, targetMonth: Int): String =
            "${DEMO_ID_PREFIX}${key}_${year}_${targetMonth}"

        val categories = buildList {
            for (m in seedMonths) {
                for (bp in blueprints) {
                    add(
                        CategoryEntity(
                            id = categoryId(bp.key, m),
                            seriesId = "${DEMO_ID_PREFIX}series_${bp.key}",
                            year = year,
                            month = m,
                            name = bp.name,
                            type = bp.type,
                            envelopeName = bp.envelopeName,
                            plannedAmountCents = bp.plannedAmountCents,
                            plannedPercentage = bp.plannedPercentage,
                            currency = bp.currency,
                            sortOrder = bp.sortOrder,
                            updatedAtEpochMillis = nowMillis,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    )
                }
            }
        }

        val transactions = listOf(
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_salary_${year}_${safeMonth}",
                description = "Monthly Salary",
                amountCents = 4500_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 1),
                categoryId = categoryId("cat_salary", safeMonth),
                type = TransactionType.INCOME,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_freelance_${year}_${safeMonth}",
                description = "Product Design Workshop",
                amountCents = 650_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 6),
                categoryId = categoryId("cat_freelance", safeMonth),
                type = TransactionType.INCOME,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_rent_${year}_${safeMonth}",
                description = "Apartment Rent",
                amountCents = 1250_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 2),
                categoryId = categoryId("cat_rent", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_utilities_${year}_${safeMonth}",
                description = "Electricity & Fiber Internet",
                amountCents = 142_50L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 5),
                categoryId = categoryId("cat_rent", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_groceries_1_${year}_${safeMonth}",
                description = "Weekly Supermarket",
                amountCents = 168_40L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 4),
                categoryId = categoryId("cat_groceries", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_groceries_2_${year}_${safeMonth}",
                description = "Organic Market",
                amountCents = 94_20L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 11),
                categoryId = categoryId("cat_groceries", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_etf_${year}_${safeMonth}",
                description = "VWCE Monthly Transfer",
                amountCents = 800_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 3),
                categoryId = categoryId("cat_reserve", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_dining_${year}_${safeMonth}",
                description = "Bistro Dinner",
                amountCents = 86_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 8),
                categoryId = categoryId("cat_dining", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_gym_${year}_${safeMonth}",
                description = "Gym Membership",
                amountCents = 49_90L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 3),
                categoryId = categoryId("cat_personal", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            TransactionEntity(
                id = "${DEMO_ID_PREFIX}tx_br_remittance_${year}_${safeMonth}",
                description = "Wise Remittance (Family)",
                amountCents = 180_00L,
                currency = CurrencyCode.EUR,
                date = LocalDate.of(year, safeMonth, 7),
                categoryId = categoryId("cat_br_family", safeMonth),
                type = TransactionType.EXPENSE_BRAZIL,
                userId = userId,
                userDisplayName = userDisplayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
        )

        val currentMonthKey = InstallmentContractEntity.monthKey(year, safeMonth)
        val installmentContracts = listOf(
            InstallmentContractEntity(
                id = "${DEMO_ID_PREFIX}inst_macbook",
                description = "MacBook Pro M4",
                monthlyAmountCents = 145_00L,
                currency = CurrencyCode.EUR,
                startYear = year,
                startMonth = safeMonth,
                initialInstallmentNumber = 4,
                totalInstallments = 12,
                dayOfMonth = 10,
                categoryId = categoryId("cat_personal", safeMonth),
                type = TransactionType.EXPENSE_LOCAL,
                userId = userId,
                userDisplayName = userDisplayName,
                paidMonths = currentMonthKey,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            InstallmentContractEntity(
                id = "${DEMO_ID_PREFIX}inst_br_mortgage",
                description = "Financiamento Apartamento",
                monthlyAmountCents = 485_00L,
                currency = CurrencyCode.EUR,
                startYear = year,
                startMonth = safeMonth,
                initialInstallmentNumber = 54,
                totalInstallments = 360,
                dayOfMonth = 15,
                categoryId = categoryId("cat_br_apartment", safeMonth),
                type = TransactionType.EXPENSE_BRAZIL,
                userId = userId,
                userDisplayName = userDisplayName,
                paidMonths = currentMonthKey,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            InstallmentContractEntity(
                id = "${DEMO_ID_PREFIX}inst_br_flight",
                description = "Passagem Aérea São Paulo",
                monthlyAmountCents = 95_00L,
                currency = CurrencyCode.EUR,
                startYear = year,
                startMonth = safeMonth,
                initialInstallmentNumber = 2,
                totalInstallments = 6,
                dayOfMonth = 20,
                categoryId = categoryId("cat_br_family", safeMonth),
                type = TransactionType.EXPENSE_BRAZIL,
                userId = userId,
                userDisplayName = userDisplayName,
                paidMonths = "", // Intentionally unpaid so reviewers can tap to toggle paid
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
        )

        val goals = listOf(
            GoalEntity(
                id = "${DEMO_ID_PREFIX}goal_emergency",
                title = "Emergency Fund (6 Months)",
                targetAmountCents = 15000_00L,
                currentSavedCents = 9200_00L,
                currency = CurrencyCode.EUR,
                targetDate = LocalDate.of(year + 1, 6, 30),
                notes = "Liquid high-yield reserve linked to the Reserve bucket.",
                priority = GoalPriority.LONG_TERM,
                bucketName = EnvelopeType.RESERVE.displayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            GoalEntity(
                id = "${DEMO_ID_PREFIX}goal_italy",
                title = "Summer Trip to Italy",
                targetAmountCents = 3200_00L,
                currentSavedCents = 1450_00L,
                currency = CurrencyCode.EUR,
                targetDate = LocalDate.of(year + 1, 7, 15),
                notes = "Flights, trains, and boutique stays across Tuscany.",
                priority = GoalPriority.MEDIUM_TERM,
                bucketName = DEMO_CUSTOM_BUCKET,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
            GoalEntity(
                id = "${DEMO_ID_PREFIX}goal_espresso",
                title = "Espresso Machine",
                targetAmountCents = 850_00L,
                currentSavedCents = 350_00L,
                currency = CurrencyCode.EUR,
                targetDate = LocalDate.of(year, 12, 20),
                notes = "Home coffee corner upgrade.",
                priority = GoalPriority.SHORT_TERM,
                bucketName = EnvelopeType.PERSONAL.displayName,
                updatedAtEpochMillis = nowMillis,
                syncStatus = SyncStatus.SYNCED,
            ),
        )

        return DemoBudgetSnapshot(
            buckets = buckets,
            exchangeRates = exchangeRates,
            categories = categories,
            transactions = transactions,
            installmentContracts = installmentContracts,
            goals = goals,
        )
    }
}
