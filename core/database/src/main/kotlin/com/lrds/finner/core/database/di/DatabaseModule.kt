package com.lrds.finner.core.database.di

import android.content.Context
import com.lrds.finner.core.database.FinnerDatabase
import com.lrds.finner.core.database.dao.BudgetBucketDao
import com.lrds.finner.core.database.dao.CategoryDao
import com.lrds.finner.core.database.dao.ExchangeRateDao
import com.lrds.finner.core.database.dao.GoalDao
import com.lrds.finner.core.database.dao.InstallmentContractDao
import com.lrds.finner.core.database.dao.PendingTransactionSuggestionDao
import com.lrds.finner.core.database.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideFinnerDatabase(
        @ApplicationContext context: Context,
    ): FinnerDatabase = FinnerDatabase.buildDatabase(context)

    @Provides
    fun provideCategoryDao(database: FinnerDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTransactionDao(database: FinnerDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideInstallmentContractDao(database: FinnerDatabase): InstallmentContractDao =
        database.installmentContractDao()

    @Provides
    fun provideExchangeRateDao(database: FinnerDatabase): ExchangeRateDao = database.exchangeRateDao()

    @Provides
    fun provideBudgetBucketDao(database: FinnerDatabase): BudgetBucketDao = database.budgetBucketDao()

    @Provides
    fun provideGoalDao(database: FinnerDatabase): GoalDao = database.goalDao()

    @Provides
    fun providePendingTransactionSuggestionDao(
        database: FinnerDatabase,
    ): PendingTransactionSuggestionDao = database.pendingTransactionSuggestionDao()
}
