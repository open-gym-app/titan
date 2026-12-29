package com.titan.core.data.di

import com.titan.core.data.time.ElapsedRealtimeTimeSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlin.time.TimeSource

/** Binds the elapsed-time source rest timers use. */
@Module
@InstallIn(SingletonComponent::class)
object TimeSourceModule {

    @Provides
    fun provideTimeSource(): TimeSource = ElapsedRealtimeTimeSource
}
