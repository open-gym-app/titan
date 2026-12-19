package com.titan.core.data.di

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.notification.ProgressionAnnouncer
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.AddPlannedSetsUseCase
import com.titan.core.domain.usecase.AddSessionExercisesUseCase
import com.titan.core.domain.usecase.DeleteSetUseCase
import com.titan.core.domain.usecase.DiscardSessionUseCase
import com.titan.core.domain.usecase.EditSetUseCase
import com.titan.core.domain.usecase.EstimateSessionCaloriesUseCase
import com.titan.core.domain.usecase.FinishSessionUseCase
import com.titan.core.domain.usecase.LinkSupersetUseCase
import com.titan.core.domain.usecase.LogSetUseCase
import com.titan.core.domain.usecase.MarkSetCompletedUseCase
import com.titan.core.domain.usecase.PauseSessionUseCase
import com.titan.core.domain.usecase.RecordSessionEffortUseCase
import com.titan.core.domain.usecase.RemoveSessionExerciseUseCase
import com.titan.core.domain.usecase.RenameSessionUseCase
import com.titan.core.domain.usecase.ReorderSessionExercisesUseCase
import com.titan.core.domain.usecase.RestoreSetUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import com.titan.core.domain.usecase.SessionLifecycleLock
import com.titan.core.domain.usecase.StartPlannedSessionUseCase
import com.titan.core.domain.usecase.StartSessionUseCase
import com.titan.core.domain.usecase.SwapSessionExerciseUseCase
import com.titan.core.domain.usecase.UnlinkSupersetUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The session lifecycle use cases. */
@Module
@InstallIn(SingletonComponent::class)
object SessionUseCaseModule {

    @Provides
    fun provideStartSessionUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): StartSessionUseCase =
        StartSessionUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideStartPlannedSessionUseCase(
        startSession: StartSessionUseCase,
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
    ): StartPlannedSessionUseCase =
        StartPlannedSessionUseCase(
            startSession = startSession,
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
        )

    @Provides
    fun providePauseSessionUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): PauseSessionUseCase =
        PauseSessionUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideResumeSessionUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): ResumeSessionUseCase =
        ResumeSessionUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideFinishSessionUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        inProgressSessionRepository: InProgressSessionRepository,
        completeSession: SessionCompletionPipeline,
        announceProgression: ProgressionAnnouncer,
        exerciseRepository: ExerciseRepository,
        userPreferencesRepository: UserPreferencesRepository,
        bodyMeasurementRepository: BodyMeasurementRepository,
        healthConnectSync: HealthConnectSyncScheduler,
        clock: Clock,
    ): FinishSessionUseCase =
        FinishSessionUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            inProgressSessionRepository = inProgressSessionRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
            completeSession = completeSession,
            announce = announceProgression,
            estimateCalories = EstimateSessionCaloriesUseCase(
                sessionRepository = sessionRepository,
                exerciseRepository = exerciseRepository,
                userPreferencesRepository = userPreferencesRepository,
                bodyMeasurementRepository = bodyMeasurementRepository,
            ),
            healthConnectSync = healthConnectSync,
        )

    @Provides
    fun provideDiscardSessionUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        inProgressSessionRepository: InProgressSessionRepository,
    ): DiscardSessionUseCase =
        DiscardSessionUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            inProgressSessionRepository = inProgressSessionRepository,
            lock = SessionLifecycleLock.SHARED,
        )

    /* The use cases below that rewrite the session's layout take the lifecycle lock. */

    @Provides
    fun provideAddSessionExercisesUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): AddSessionExercisesUseCase =
        AddSessionExercisesUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideAddPlannedSetsUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): AddPlannedSetsUseCase =
        AddPlannedSetsUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideRemoveSessionExerciseUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): RemoveSessionExerciseUseCase =
        RemoveSessionExerciseUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideReorderSessionExercisesUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): ReorderSessionExercisesUseCase =
        ReorderSessionExercisesUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideSwapSessionExerciseUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): SwapSessionExerciseUseCase =
        SwapSessionExerciseUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideLinkSupersetUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): LinkSupersetUseCase =
        LinkSupersetUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideUnlinkSupersetUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): UnlinkSupersetUseCase =
        UnlinkSupersetUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
            lock = SessionLifecycleLock.SHARED,
        )

    @Provides
    fun provideRenameSessionUseCase(
        sessionRepository: SessionRepository,
        healthConnectSync: HealthConnectSyncScheduler,
    ): RenameSessionUseCase = RenameSessionUseCase(sessionRepository, healthConnectSync)

    @Provides
    fun provideRecordSessionEffortUseCase(
        sessionRepository: SessionRepository,
        healthConnectSync: HealthConnectSyncScheduler,
    ): RecordSessionEffortUseCase = RecordSessionEffortUseCase(sessionRepository, healthConnectSync)

    @Provides
    fun provideLogSetUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): LogSetUseCase =
        LogSetUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
        )

    @Provides
    fun provideEditSetUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): EditSetUseCase =
        EditSetUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
        )

    @Provides
    fun provideMarkSetCompletedUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): MarkSetCompletedUseCase =
        MarkSetCompletedUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
        )

    @Provides
    fun provideDeleteSetUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): DeleteSetUseCase =
        DeleteSetUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
        )

    @Provides
    fun provideRestoreSetUseCase(
        sessionRepository: SessionRepository,
        sessionStateRepository: SessionStateRepository,
        clock: Clock,
    ): RestoreSetUseCase =
        RestoreSetUseCase(
            sessionRepository = sessionRepository,
            sessionStateRepository = sessionStateRepository,
            clock = clock,
        )
}
