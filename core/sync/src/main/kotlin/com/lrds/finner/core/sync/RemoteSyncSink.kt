package com.lrds.finner.core.sync

import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.Transaction

/**
 * Callback interface decouples `:core:sync` from `:core:database` so incoming Firestore
 * snapshots are mapped to pure domain models and persisted by `:core:data`.
 */
interface RemoteSyncSink {
    suspend fun onRemoteCategories(categories: List<Category>)
    suspend fun onRemoteBuckets(buckets: List<BudgetBucket>)
    suspend fun onRemoteTransactions(transactions: List<Transaction>)
    suspend fun onRemoteInstallmentContracts(contracts: List<InstallmentContract>)
    suspend fun onRemoteExchangeRates(rates: List<ExchangeRate>)
    suspend fun onRemoteGoals(goals: List<Goal>)
}
