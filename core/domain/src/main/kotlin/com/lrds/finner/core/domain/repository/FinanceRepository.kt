package com.lrds.finner.core.domain.repository

import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.Transaction
import kotlinx.coroutines.flow.Flow

@Suppress("TooManyFunctions")
interface FinanceRepository {
    val cloudSyncState: CloudSyncState

    fun startRealtimeSync(householdId: String)
    fun observeCategories(): Flow<List<Category>>
    fun observeCategoriesForMonth(year: Int, month: Int): Flow<List<Category>>
    fun observeTransactionsForMonth(year: Int, month: Int): Flow<List<Transaction>>
    fun observeTransactionsForYear(year: Int): Flow<List<Transaction>>
    fun observeInstallmentContracts(): Flow<List<InstallmentContract>>
    fun observeExchangeRateForMonth(year: Int, month: Int): Flow<ExchangeRate?>
    fun observeExchangeRatesForYear(year: Int): Flow<List<ExchangeRate>>
    fun observeBudgetBuckets(): Flow<List<BudgetBucket>>
    fun observeGoals(): Flow<List<Goal>>

    suspend fun saveTransaction(
        transaction: Transaction,
        applyToSubsequentMonths: Boolean = false,
        originalTransactionForSeriesMatch: Transaction? = null,
    )
    suspend fun deleteTransaction(id: String, applyToSubsequentMonths: Boolean = false)
    suspend fun saveInstallmentContract(contract: InstallmentContract)
    suspend fun deleteInstallmentContract(id: String)
    suspend fun updateExchangeRate(year: Int, month: Int, eurToBrlRate: Double, userId: String)
    suspend fun saveCategory(category: Category, applyToSubsequentMonths: Boolean = false)
    suspend fun deleteCategory(id: String, applyToSubsequentMonths: Boolean = false)
    suspend fun saveBudgetBucket(bucketName: String)
    suspend fun saveGoal(goal: Goal)
    suspend fun deleteGoal(id: String)
    suspend fun initializeYearFromPreviousDecember(sourceYear: Int, targetYear: Int)
    suspend fun deleteYear(year: Int)
    suspend fun seedDemoBudget(year: Int, month: Int, userId: String, userDisplayName: String)
    suspend fun clearDemoBudget()
}
