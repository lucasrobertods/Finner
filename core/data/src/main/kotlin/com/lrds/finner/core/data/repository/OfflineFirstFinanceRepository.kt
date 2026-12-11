package com.lrds.finner.core.data.repository

import androidx.room.withTransaction
import com.lrds.finner.core.database.FinnerDatabase
import com.lrds.finner.core.database.entity.BudgetBucketEntity
import com.lrds.finner.core.database.entity.CategoryEntity
import com.lrds.finner.core.database.entity.ExchangeRateEntity
import com.lrds.finner.core.database.entity.TransactionEntity
import com.lrds.finner.core.database.mapper.toEntity
import com.lrds.finner.core.database.mapper.toModel
import com.lrds.finner.core.domain.repository.FinanceRepository
import com.lrds.finner.core.domain.usecase.DemoBudgetSeeder
import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.SyncStatus
import com.lrds.finner.core.model.Transaction
import com.lrds.finner.core.model.TransactionType
import com.lrds.finner.core.sync.FirestoreSyncDataSource
import com.lrds.finner.core.sync.RemoteSyncSink
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
@Suppress("TooManyFunctions")
class OfflineFirstFinanceRepository @Inject constructor(
    private val database: FinnerDatabase,
    private val remoteSync: FirestoreSyncDataSource,
) : FinanceRepository {

    private val syncSink = object : RemoteSyncSink {
        override suspend fun onRemoteCategories(categories: List<Category>) {
            database.categoryDao().upsertAll(categories.map { it.toEntity() })
        }

        override suspend fun onRemoteBuckets(buckets: List<BudgetBucket>) {
            database.budgetBucketDao().upsertAll(buckets.map { it.toEntity() })
        }

        override suspend fun onRemoteTransactions(transactions: List<Transaction>) {
            database.transactionDao().upsertAll(transactions.map { it.toEntity() })
        }

        override suspend fun onRemoteInstallmentContracts(contracts: List<InstallmentContract>) {
            database.installmentContractDao().upsertAll(contracts.map { it.toEntity() })
        }

        override suspend fun onRemoteExchangeRates(rates: List<ExchangeRate>) {
            database.exchangeRateDao().upsertAll(rates.map { it.toEntity() })
        }

        override suspend fun onRemoteGoals(goals: List<Goal>) {
            database.goalDao().upsertAll(goals.map { it.toEntity() })
        }
    }

    override val cloudSyncState: CloudSyncState
        get() = remoteSync.syncState

    override fun startRealtimeSync(householdId: String) {
        remoteSync.attachRealtimeListeners(syncSink, householdId)
    }

    override fun observeCategories(): Flow<List<Category>> =
        database.categoryDao().observeActiveCategories().map { list -> list.map { it.toModel() } }

    override fun observeCategoriesForMonth(year: Int, month: Int): Flow<List<Category>> =
        database.categoryDao().observeCategoriesForMonth(year, month).map { list -> list.map { it.toModel() } }

    override fun observeTransactionsForMonth(year: Int, month: Int): Flow<List<Transaction>> =
        database.transactionDao().observeTransactionsForMonth(year, month).map { list -> list.map { it.toModel() } }

    override fun observeTransactionsForYear(year: Int): Flow<List<Transaction>> =
        database.transactionDao().observeTransactionsForYear(year).map { list -> list.map { it.toModel() } }

    override fun observeInstallmentContracts(): Flow<List<InstallmentContract>> =
        database.installmentContractDao().observeActiveContracts().map { list -> list.map { it.toModel() } }

    override fun observeExchangeRateForMonth(year: Int, month: Int): Flow<ExchangeRate?> =
        database.exchangeRateDao().observeRateForMonth(year, month).map { it?.toModel() }

    override fun observeExchangeRatesForYear(year: Int): Flow<List<ExchangeRate>> =
        database.exchangeRateDao().observeRatesForYear(year).map { list -> list.map { it.toModel() } }

    override fun observeBudgetBuckets(): Flow<List<BudgetBucket>> =
        database.budgetBucketDao().observeActiveBuckets().map { list -> list.map { it.toModel() } }

    override fun observeGoals(): Flow<List<Goal>> =
        database.goalDao().observeActiveGoals().map { list -> list.map { it.toModel() } }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    override suspend fun saveTransaction(
        transaction: Transaction,
        applyToSubsequentMonths: Boolean,
        originalTransactionForSeriesMatch: Transaction?,
    ) {
        val nowMillis = System.currentTimeMillis()
        val startMonth = transaction.date.monthValue
        val year = transaction.date.year
        val safeDay = transaction.date.dayOfMonth.coerceAtMost(MAX_SAFE_DAY_OF_MONTH)

        val currentPending = transaction.copy(
            year = year,
            month = startMonth,
            updatedAtEpochMillis = nowMillis,
            syncStatus = SyncStatus.PENDING_UPLOAD,
        ).toEntity()

        val transactionsToSave = mutableListOf(currentPending)

        if (applyToSubsequentMonths) {
            val allCategories = database.categoryDao().getAllActiveCategories()
            val originCategory = transaction.categoryId?.let { catId ->
                allCategories.firstOrNull { it.id == catId }
            }
            val futureYears = allCategories
                .map { it.year }
                .filter { it > year }
                .distinct()
                .sorted()

            val targetYearMonths = buildList {
                for (m in (startMonth + 1)..12) {
                    add(year to m)
                }
                for (y in futureYears) {
                    for (m in 1..12) {
                        add(y to m)
                    }
                }
            }

            val allActiveTransactions = database.transactionDao().getAllActiveTransactions()
            val referenceDescription = originalTransactionForSeriesMatch?.description ?: transaction.description
            val referenceType = originalTransactionForSeriesMatch?.type ?: transaction.type

            for ((targetYear, targetMonth) in targetYearMonths) {
                val targetCategoryId = if (originCategory != null) {
                    allCategories.firstOrNull {
                        it.year == targetYear &&
                            it.month == targetMonth &&
                            (it.seriesId == originCategory.seriesId ||
                                (it.name.equals(originCategory.name, ignoreCase = true) &&
                                    it.type == originCategory.type))
                    }?.id ?: transaction.categoryId
                } else {
                    transaction.categoryId
                }

                val existingInTargetMonth = if (originalTransactionForSeriesMatch != null) {
                    allActiveTransactions.firstOrNull {
                        it.year == targetYear &&
                            it.month == targetMonth &&
                            it.type == referenceType &&
                            it.description.equals(referenceDescription, ignoreCase = true) &&
                            (it.categoryId == targetCategoryId || targetCategoryId == null)
                    }
                } else {
                    null
                }

                if (existingInTargetMonth != null) {
                    transactionsToSave.add(
                        existingInTargetMonth.copy(
                            description = transaction.description,
                            amountCents = transaction.amountCents,
                            currency = transaction.currency,
                            categoryId = targetCategoryId,
                            type = transaction.type,
                            userId = transaction.userId,
                            userDisplayName = transaction.userDisplayName,
                            isPaid = transaction.isPaid,
                            updatedAtEpochMillis = nowMillis,
                            syncStatus = SyncStatus.PENDING_UPLOAD,
                        ),
                    )
                } else {
                    transactionsToSave.add(
                        TransactionEntity(
                            id = UUID.randomUUID().toString(),
                            description = transaction.description,
                            amountCents = transaction.amountCents,
                            currency = transaction.currency,
                            date = LocalDate.of(targetYear, targetMonth, safeDay),
                            year = targetYear,
                            month = targetMonth,
                            categoryId = targetCategoryId,
                            type = transaction.type,
                            userId = transaction.userId,
                            userDisplayName = transaction.userDisplayName,
                            isPaid = transaction.isPaid,
                            updatedAtEpochMillis = nowMillis,
                            syncStatus = SyncStatus.PENDING_UPLOAD,
                        ),
                    )
                }
            }
        }

        database.transactionDao().upsertAll(transactionsToSave)
        transactionsToSave.forEach { pending ->
            if (remoteSync.pushTransaction(pending.toModel())) {
                database.transactionDao().upsert(pending.copy(syncStatus = SyncStatus.SYNCED))
            }
        }
    }

    @Suppress("CyclomaticComplexMethod")
    override suspend fun deleteTransaction(id: String, applyToSubsequentMonths: Boolean) {
        val nowMillis = System.currentTimeMillis()
        val target = database.transactionDao().getTransactionById(id)
        if (target == null) {
            database.transactionDao().softDeleteById(id, nowMillis)
            return
        }

        if (!applyToSubsequentMonths) {
            val deleted = target.copy(
                isDeleted = true,
                syncStatus = SyncStatus.PENDING_DELETE,
                updatedAtEpochMillis = nowMillis,
            )
            database.transactionDao().upsert(deleted)
            remoteSync.pushTransaction(deleted.toModel())
            return
        }

        val allCategories = database.categoryDao().getAllCategories()
        val targetCat = target.categoryId?.let { cid -> allCategories.firstOrNull { it.id == cid } }
        val matchingCategoryIds = if (targetCat != null) {
            allCategories
                .filter {
                    it.id == targetCat.id ||
                        it.seriesId == targetCat.seriesId ||
                        (it.name.equals(targetCat.name, ignoreCase = true) && it.type == targetCat.type)
                }
                .map { it.id }
                .toSet()
        } else {
            emptySet()
        }

        val matchingTransactions = database.transactionDao()
            .getAllActiveTransactions()
            .filter { tx ->
                tx.id == target.id ||
                    (tx.type == target.type &&
                        tx.description.equals(target.description, ignoreCase = true) &&
                        (target.categoryId == null || tx.categoryId == target.categoryId || tx.categoryId in matchingCategoryIds))
            }
            .map { tx ->
                tx.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAtEpochMillis = nowMillis,
                )
            }

        if (matchingTransactions.isNotEmpty()) {
            database.transactionDao().upsertAll(matchingTransactions)
            matchingTransactions.forEach { tx ->
                remoteSync.pushTransaction(tx.toModel())
            }
        } else {
            database.transactionDao().softDeleteById(id, nowMillis)
        }
    }

    override suspend fun saveInstallmentContract(contract: InstallmentContract) {
        val pending = contract.copy(
            updatedAtEpochMillis = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD,
        ).toEntity()
        database.installmentContractDao().upsert(pending)
        if (remoteSync.pushInstallmentContract(pending.toModel())) {
            database.installmentContractDao().upsert(pending.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun deleteInstallmentContract(id: String) {
        database.installmentContractDao().softDeleteById(id)
    }

    override suspend fun updateExchangeRate(
        year: Int,
        month: Int,
        eurToBrlRate: Double,
        userId: String,
    ) {
        val rateEntity = ExchangeRateEntity(
            year = year,
            month = month,
            eurToBrlRate = eurToBrlRate,
            lastUpdatedDate = LocalDate.now(),
            updatedByUserId = userId,
            updatedAtEpochMillis = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD,
        )
        database.exchangeRateDao().upsert(rateEntity)
        if (remoteSync.pushExchangeRate(rateEntity.toModel())) {
            database.exchangeRateDao().upsert(rateEntity.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun saveCategory(category: Category, applyToSubsequentMonths: Boolean) {
        val nowMillis = System.currentTimeMillis()
        val normalizedEnvelope = if (category.type == TransactionType.INCOME) null else category.envelopeName
        val currentMonthEntity = category.copy(
            envelopeName = normalizedEnvelope,
            updatedAtEpochMillis = nowMillis,
            syncStatus = SyncStatus.PENDING_UPLOAD,
        ).toEntity()

        val entitiesToSave = mutableListOf(currentMonthEntity)

        if (applyToSubsequentMonths) {
            val allActiveCategories = database.categoryDao().getAllActiveCategories()
            val futureYears = allActiveCategories
                .map { it.year }
                .filter { it > category.year }
                .distinct()
                .sorted()

            val targetYearMonths = buildList {
                for (m in (category.month + 1)..12) {
                    add(category.year to m)
                }
                for (y in futureYears) {
                    for (m in 1..12) {
                        add(y to m)
                    }
                }
            }

            for ((targetYear, targetMonth) in targetYearMonths) {
                val existingInTargetMonth = allActiveCategories.firstOrNull {
                    it.year == targetYear &&
                        it.month == targetMonth &&
                        (it.seriesId == category.seriesId ||
                            (it.name.equals(category.name, ignoreCase = true) && it.type == category.type))
                }
                val targetEntity = if (existingInTargetMonth != null) {
                    existingInTargetMonth.copy(
                        seriesId = category.seriesId,
                        name = category.name,
                        type = category.type,
                        envelopeName = normalizedEnvelope,
                        plannedAmountCents = category.plannedAmountCents,
                        plannedPercentage = category.plannedPercentage,
                        currency = category.currency,
                        updatedAtEpochMillis = nowMillis,
                        syncStatus = SyncStatus.PENDING_UPLOAD,
                    )
                } else {
                    CategoryEntity(
                        id = UUID.randomUUID().toString(),
                        seriesId = category.seriesId,
                        year = targetYear,
                        month = targetMonth,
                        name = category.name,
                        type = category.type,
                        envelopeName = normalizedEnvelope,
                        plannedAmountCents = category.plannedAmountCents,
                        plannedPercentage = category.plannedPercentage,
                        currency = category.currency,
                        iconKey = category.iconKey,
                        colorHex = category.colorHex,
                        sortOrder = category.sortOrder,
                        updatedAtEpochMillis = nowMillis,
                        syncStatus = SyncStatus.PENDING_UPLOAD,
                    )
                }
                entitiesToSave.add(targetEntity)
            }
        }

        database.categoryDao().upsertAll(entitiesToSave)
        entitiesToSave.forEach { entity ->
            if (remoteSync.pushCategory(entity.toModel())) {
                database.categoryDao().upsert(entity.copy(syncStatus = SyncStatus.SYNCED))
            }
        }
    }

    @Suppress("CyclomaticComplexMethod")
    override suspend fun deleteCategory(id: String, applyToSubsequentMonths: Boolean) {
        val nowMillis = System.currentTimeMillis()
        val target = database.categoryDao().getCategoryById(id)
        if (target == null) {
            database.categoryDao().softDeleteById(id, nowMillis)
            return
        }

        val allCategories = database.categoryDao().getAllCategories()
        val seriesCategoryIds = allCategories
            .filter {
                it.id == target.id ||
                    it.seriesId == target.seriesId ||
                    (it.name.equals(target.name, ignoreCase = true) && it.type == target.type)
            }
            .map { it.id }
            .toSet()

        if (!applyToSubsequentMonths) {
            val deletedCategory = target.copy(
                isDeleted = true,
                syncStatus = SyncStatus.PENDING_DELETE,
                updatedAtEpochMillis = nowMillis,
            )
            database.categoryDao().upsert(deletedCategory)
            remoteSync.pushCategory(deletedCategory.toModel())

            val monthTransactionsToDelete = database.transactionDao()
                .getActiveTransactionsForMonth(target.year, target.month)
                .filter { tx -> tx.categoryId != null && tx.categoryId in seriesCategoryIds }
                .map { tx ->
                    tx.copy(
                        isDeleted = true,
                        syncStatus = SyncStatus.PENDING_DELETE,
                        updatedAtEpochMillis = nowMillis,
                    )
                }

            if (monthTransactionsToDelete.isNotEmpty()) {
                database.transactionDao().upsertAll(monthTransactionsToDelete)
                monthTransactionsToDelete.forEach { tx ->
                    remoteSync.pushTransaction(tx.toModel())
                }
            }
            return
        }

        val allMatchingCategories = database.categoryDao()
            .getAllActiveCategories()
            .filter { it.id in seriesCategoryIds }
            .map {
                it.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAtEpochMillis = nowMillis,
                )
            }

        if (allMatchingCategories.isNotEmpty()) {
            database.categoryDao().upsertAll(allMatchingCategories)
            allMatchingCategories.forEach { entity ->
                remoteSync.pushCategory(entity.toModel())
            }
        } else {
            database.categoryDao().softDeleteById(id, nowMillis)
        }

        val allTransactionsToDelete = database.transactionDao()
            .getAllActiveTransactions()
            .filter { tx -> tx.categoryId != null && tx.categoryId in seriesCategoryIds }
            .map { tx ->
                tx.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAtEpochMillis = nowMillis,
                )
            }

        if (allTransactionsToDelete.isNotEmpty()) {
            database.transactionDao().upsertAll(allTransactionsToDelete)
            allTransactionsToDelete.forEach { tx ->
                remoteSync.pushTransaction(tx.toModel())
            }
        }

        val allContractsToDelete = database.installmentContractDao()
            .getAllActiveContracts()
            .filter { contract -> contract.categoryId != null && contract.categoryId in seriesCategoryIds }
            .map { contract ->
                contract.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAtEpochMillis = nowMillis,
                )
            }

        if (allContractsToDelete.isNotEmpty()) {
            database.installmentContractDao().upsertAll(allContractsToDelete)
            allContractsToDelete.forEach { contract ->
                remoteSync.pushInstallmentContract(contract.toModel())
            }
        }
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth")
    override suspend fun initializeYearFromPreviousDecember(sourceYear: Int, targetYear: Int) {
        val nowMillis = System.currentTimeMillis()

        database.categoryDao().softDeleteByYear(targetYear, nowMillis)
        database.transactionDao().softDeleteByYear(targetYear, nowMillis)
        database.exchangeRateDao().deleteByYear(targetYear)

        val sourceYearCategories = database.categoryDao().getActiveCategoriesForYear(sourceYear)
        val referenceCatMonth = if (sourceYearCategories.any { it.month == DECEMBER_MONTH }) {
            DECEMBER_MONTH
        } else {
            sourceYearCategories.maxOfOrNull { it.month } ?: DECEMBER_MONTH
        }
        val decCategories = sourceYearCategories.filter { it.month == referenceCatMonth }
        val decCategoryIdToTargetMonthIds = mutableMapOf<String, MutableMap<Int, String>>()
        val decSeriesIdToTargetMonthIds = mutableMapOf<String, MutableMap<Int, String>>()
        val newCategories = mutableListOf<CategoryEntity>()

        for (decCat in decCategories) {
            val monthMap = mutableMapOf<Int, String>()
            for (month in 1..12) {
                val newCatId = UUID.randomUUID().toString()
                monthMap[month] = newCatId
                newCategories.add(
                    decCat.copy(
                        id = newCatId,
                        seriesId = decCat.seriesId,
                        year = targetYear,
                        month = month,
                        updatedAtEpochMillis = nowMillis,
                        isDeleted = false,
                        syncStatus = SyncStatus.PENDING_UPLOAD,
                    ),
                )
            }
            decCategoryIdToTargetMonthIds[decCat.id] = monthMap
            decSeriesIdToTargetMonthIds[decCat.seriesId] = monthMap
        }

        if (newCategories.isNotEmpty()) {
            database.categoryDao().upsertAll(newCategories)
            newCategories.forEach { cat ->
                if (remoteSync.pushCategory(cat.toModel())) {
                    database.categoryDao().upsert(cat.copy(syncStatus = SyncStatus.SYNCED))
                }
            }
        }

        val decRate = database.exchangeRateDao().getRateForMonth(sourceYear, DECEMBER_MONTH)
            ?: database.exchangeRateDao().getRatesForYear(sourceYear).maxByOrNull { it.month }
        if (decRate != null) {
            val newRates = (1..12).map { month ->
                ExchangeRateEntity(
                    year = targetYear,
                    month = month,
                    eurToBrlRate = decRate.eurToBrlRate,
                    lastUpdatedDate = LocalDate.now(),
                    updatedByUserId = decRate.updatedByUserId,
                    updatedAtEpochMillis = nowMillis,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                )
            }
            database.exchangeRateDao().upsertAll(newRates)
            newRates.forEach { rate ->
                if (remoteSync.pushExchangeRate(rate.toModel())) {
                    database.exchangeRateDao().upsert(rate.copy(syncStatus = SyncStatus.SYNCED))
                }
            }
        }

        val sourceYearTransactions = database.transactionDao().getActiveTransactionsForYear(sourceYear)
        val referenceTxMonth = if (sourceYearTransactions.any { it.month == DECEMBER_MONTH }) {
            DECEMBER_MONTH
        } else {
            sourceYearTransactions.maxOfOrNull { it.month } ?: DECEMBER_MONTH
        }
        val decTransactions = sourceYearTransactions.filter { it.month == referenceTxMonth }
        val sourceCatById = sourceYearCategories.associateBy { it.id }

        if (decTransactions.isNotEmpty()) {
            val newTransactions = mutableListOf<TransactionEntity>()
            for (tx in decTransactions) {
                val safeDay = tx.date.dayOfMonth.coerceAtMost(MAX_SAFE_DAY_OF_MONTH)
                val sourceCategory = tx.categoryId?.let { sourceCatById[it] }
                for (month in 1..12) {
                    val mappedCatId = tx.categoryId?.let { origCatId ->
                        decCategoryIdToTargetMonthIds[origCatId]?.get(month)
                            ?: sourceCategory?.let { sc -> decSeriesIdToTargetMonthIds[sc.seriesId]?.get(month) }
                    }
                    newTransactions.add(
                        tx.copy(
                            id = UUID.randomUUID().toString(),
                            date = LocalDate.of(targetYear, month, safeDay),
                            year = targetYear,
                            month = month,
                            categoryId = mappedCatId,
                            updatedAtEpochMillis = nowMillis,
                            isDeleted = false,
                            syncStatus = SyncStatus.PENDING_UPLOAD,
                        ),
                    )
                }
            }
            database.transactionDao().upsertAll(newTransactions)
            newTransactions.forEach { tx ->
                if (remoteSync.pushTransaction(tx.toModel())) {
                    database.transactionDao().upsert(tx.copy(syncStatus = SyncStatus.SYNCED))
                }
            }
        }
    }

    override suspend fun deleteYear(year: Int) {
        val nowMillis = System.currentTimeMillis()
        val yearCategories = database.categoryDao().getActiveCategoriesForYear(year)
        val yearTransactions = database.transactionDao().getActiveTransactionsForYear(year)

        database.categoryDao().softDeleteByYear(year, nowMillis)
        database.transactionDao().softDeleteByYear(year, nowMillis)
        database.exchangeRateDao().deleteByYear(year)

        yearCategories.forEach { cat ->
            remoteSync.pushCategory(
                cat.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAtEpochMillis = nowMillis,
                ).toModel(),
            )
        }
        yearTransactions.forEach { tx ->
            remoteSync.pushTransaction(
                tx.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAtEpochMillis = nowMillis,
                ).toModel(),
            )
        }
    }

    override suspend fun saveBudgetBucket(bucketName: String) {
        val cleanName = bucketName.trim()
        if (cleanName.isEmpty()) return
        val entity = BudgetBucketEntity(
            bucketName = cleanName,
            updatedAtEpochMillis = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD,
        )
        database.budgetBucketDao().upsert(entity)
        if (remoteSync.pushBudgetBucket(entity.toModel())) {
            database.budgetBucketDao().upsert(entity.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun saveGoal(goal: Goal) {
        val pending = goal.copy(
            updatedAtEpochMillis = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD,
        ).toEntity()
        database.goalDao().upsert(pending)
        if (remoteSync.pushGoal(pending.toModel())) {
            database.goalDao().upsert(pending.copy(syncStatus = SyncStatus.SYNCED))
        }
    }

    override suspend fun deleteGoal(id: String) {
        database.goalDao().softDeleteById(id)
    }

    override suspend fun seedDemoBudget(
        year: Int,
        month: Int,
        userId: String,
        userDisplayName: String,
    ) {
        val snapshot = DemoBudgetSeeder.build(
            year = year,
            month = month,
            userId = userId,
            userDisplayName = userDisplayName,
        )
        database.withTransaction {
            database.budgetBucketDao().upsertAll(snapshot.buckets.map { it.toEntity() })
            database.exchangeRateDao().upsertAll(snapshot.exchangeRates.map { it.toEntity() })
            database.categoryDao().upsertAll(snapshot.categories.map { it.toEntity() })
            database.transactionDao().upsertAll(snapshot.transactions.map { it.toEntity() })
            database.installmentContractDao().upsertAll(snapshot.installmentContracts.map { it.toEntity() })
            database.goalDao().upsertAll(snapshot.goals.map { it.toEntity() })
        }
    }

    override suspend fun clearDemoBudget() {
        database.withTransaction {
            database.transactionDao().deleteByIdPrefix(DemoBudgetSeeder.DEMO_ID_PREFIX)
            database.installmentContractDao().deleteByIdPrefix(DemoBudgetSeeder.DEMO_ID_PREFIX)
            database.goalDao().deleteByIdPrefix(DemoBudgetSeeder.DEMO_ID_PREFIX)
            database.exchangeRateDao().deleteByUpdatedByUserId(DemoBudgetSeeder.DEMO_USER_ID)
            database.categoryDao().deleteByIdPrefix(DemoBudgetSeeder.DEMO_ID_PREFIX)
            database.budgetBucketDao().deleteByName(DemoBudgetSeeder.DEMO_CUSTOM_BUCKET)
        }
    }

    private companion object {
        const val DECEMBER_MONTH = 12
        const val MAX_SAFE_DAY_OF_MONTH = 28
    }
}
