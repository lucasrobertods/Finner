package com.lrds.finner.core.sync.di

import com.lrds.finner.core.domain.repository.HouseholdSessionRepository
import com.lrds.finner.core.sync.HouseholdAuthManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {

    @Binds
    @Singleton
    abstract fun bindHouseholdSessionRepository(
        impl: HouseholdAuthManager,
    ): HouseholdSessionRepository
}
