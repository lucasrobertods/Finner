package com.lrds.finner.di

import android.content.Context
import android.os.SystemClock
import com.lrds.finner.core.model.HouseholdAuthManager
import com.lrds.finner.core.security.AppLockController
import com.lrds.finner.data.local.FinnerDatabase
import com.lrds.finner.data.remote.FirestoreSyncDataSource
import com.lrds.finner.data.repository.DataStoreUserPreferencesRepository
import com.lrds.finner.data.repository.FinanceRepository
import com.lrds.finner.data.repository.OfflineFirstFinanceRepository
import com.lrds.finner.data.repository.UserPreferencesRepository
import com.lrds.finner.data.repository.userPreferencesDataStore
import com.lrds.finner.domain.usecase.ObserveMonthlyDashboardUseCase

class AppContainer(context: Context) {
    val authManager: HouseholdAuthManager by lazy {
        HouseholdAuthManager(context.applicationContext)
    }

    val database: FinnerDatabase by lazy {
        FinnerDatabase.getInstance(context)
    }

    val firestoreSyncDataSource: FirestoreSyncDataSource by lazy {
        FirestoreSyncDataSource(
            context = context.applicationContext,
            authManager = authManager
        )
    }

    val financeRepository: FinanceRepository by lazy {
        OfflineFirstFinanceRepository(
            database = database,
            remoteSync = firestoreSyncDataSource
        )
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(context.applicationContext.userPreferencesDataStore)
    }

    val observeMonthlyDashboardUseCase: ObserveMonthlyDashboardUseCase by lazy {
        ObserveMonthlyDashboardUseCase(financeRepository)
    }

    val appLockController: AppLockController by lazy {
        AppLockController(elapsedRealtimeProvider = { SystemClock.elapsedRealtime() })
    }
}
