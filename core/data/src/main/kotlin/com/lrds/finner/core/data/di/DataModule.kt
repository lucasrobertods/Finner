package com.lrds.finner.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.lrds.finner.core.data.repository.DataStoreUserPreferencesRepository
import com.lrds.finner.core.data.repository.LocalPendingTransactionSuggestionRepository
import com.lrds.finner.core.data.repository.OfflineFirstFinanceRepository
import com.lrds.finner.core.data.repository.userPreferencesDataStore
import com.lrds.finner.core.domain.repository.FinanceRepository
import com.lrds.finner.core.domain.repository.PendingTransactionSuggestionRepository
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindFinanceRepository(
        impl: OfflineFirstFinanceRepository,
    ): FinanceRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: DataStoreUserPreferencesRepository,
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindPendingTransactionSuggestionRepository(
        impl: LocalPendingTransactionSuggestionRepository,
    ): PendingTransactionSuggestionRepository

    companion object {
        @Provides
        @Singleton
        fun provideUserPreferencesDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> = context.applicationContext.userPreferencesDataStore
    }
}
