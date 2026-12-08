package com.lrds.finner.di

import com.lrds.finner.BuildConfig
import com.lrds.finner.core.sync.FirebaseConfigured
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @FirebaseConfigured
    fun provideFirebaseConfigured(): Boolean = BuildConfig.FIREBASE_CONFIGURED
}
