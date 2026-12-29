package com.titan.core.data.di

import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.HistoryImportRepository
import com.titan.core.domain.repository.ProgressPhotoRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ImportHistoryUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import com.titan.core.domain.usecase.SessionLifecycleLock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object HistoryImportUseCaseModule {

    /** Takes the same completion pipeline a finished workout is paid through, and the process-wide locks. */
    @Provides
    fun provideImportHistoryUseCase(
        historyImportRepository: HistoryImportRepository,
        exerciseRepository: ExerciseRepository,
        sessionRepository: SessionRepository,
        templateRepository: TemplateRepository,
        bodyMeasurementRepository: BodyMeasurementRepository,
        progressPhotoRepository: ProgressPhotoRepository,
        completeSession: SessionCompletionPipeline,
        clock: Clock,
        healthConnectBodySync: HealthConnectBodySyncScheduler,
    ): ImportHistoryUseCase =
        ImportHistoryUseCase(
            historyImportRepository = historyImportRepository,
            exerciseRepository = exerciseRepository,
            sessionRepository = sessionRepository,
            templateRepository = templateRepository,
            bodyMeasurementRepository = bodyMeasurementRepository,
            progressPhotoRepository = progressPhotoRepository,
            completeSession = completeSession,
            clock = clock,
            backupLock = BackupLock.SHARED,
            sessionLock = SessionLifecycleLock.SHARED,
            healthConnectBodySync = healthConnectBodySync,
        )
}
