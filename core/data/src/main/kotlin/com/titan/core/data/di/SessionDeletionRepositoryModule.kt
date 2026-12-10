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

/**
 * Deleting a finished session: what it needs of the store, and the use case over it.
 *
 * Its own module rather than a line in [SessionUseCaseModule], which holds the session's
 * lifecycle in progress; this is what happens to one that is over.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SessionDeletionRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSessionDeletionRepository(impl: SessionDeletionRepositoryImpl): SessionDeletionRepository

    companion object {

        /**
         * The finished session's delete, under the lifecycle lock: it derives records again,
         * which a finish landing in the middle would be deriving too.
         */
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
