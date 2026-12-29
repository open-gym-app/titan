package com.titan.core.data.di

import com.titan.core.data.repository.SessionDeletionRepositoryImpl
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.SessionLifecycleLock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SessionDeletionRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSessionDeletionRepository(impl: SessionDeletionRepositoryImpl): SessionDeletionRepository

    companion object {

        /** Runs under the lifecycle lock. */
        @Provides
        fun provideDeleteSessionUseCase(
            sessionRepository: SessionRepository,
            deletions: SessionDeletionRepository,
            detectPersonalRecords: PrDetectionUseCase,
            healthConnectSync: HealthConnectSyncScheduler,
        ): DeleteSessionUseCase =
            DeleteSessionUseCase(
                sessionRepository = sessionRepository,
                deletions = deletions,
                detectPersonalRecords = detectPersonalRecords,
                healthConnectSync = healthConnectSync,
                lock = SessionLifecycleLock.SHARED,
            )
    }
}
