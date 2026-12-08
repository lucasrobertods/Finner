package com.lrds.finner.core.security.di

import android.os.SystemClock
import com.lrds.finner.core.security.AppLockController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SecurityModule {

    @Provides
    @Singleton
    fun provideAppLockController(): AppLockController =
        AppLockController(elapsedRealtimeProvider = { SystemClock.elapsedRealtime() })
}
