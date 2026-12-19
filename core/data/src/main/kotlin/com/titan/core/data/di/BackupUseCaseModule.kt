package com.titan.core.data.di

import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.time.Clock
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.RollDropsUseCase
import com.titan.core.domain.usecase.SessionLifecycleLock
import com.titan.core.domain.usecase.SetAutoBackupEnabledUseCase
import com.titan.core.domain.usecase.SettlePetEvolutionUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object BackupUseCaseModule {

    @Provides
    fun provideExportUseCase(
        backupRepository: BackupRepository,
        userPreferencesRepository: UserPreferencesRepository,
        clock: Clock,
    ): ExportUseCase =
        ExportUseCase(
            backupRepository = backupRepository,
            userPreferencesRepository = userPreferencesRepository,
            clock = clock,
            lock = BackupLock.SHARED,
        )

    /** Uses the process-wide locks. */
    @Provides
    fun provideImportUseCase(
        backupRepository: BackupRepository,
        userPreferencesRepository: UserPreferencesRepository,
        inProgressSessionRepository: InProgressSessionRepository,
        templateDraftRepository: TemplateDraftRepository,
        sessionStateRepository: SessionStateRepository,
        backgroundRestTimer: BackgroundRestTimer,
        idleSessionMonitor: IdleSessionMonitor,
        reminderScheduler: ReminderScheduler,
        rollDrops: RollDropsUseCase,
        settleEvolution: SettlePetEvolutionUseCase,
    ): ImportUseCase =
        ImportUseCase(
            backupRepository = backupRepository,
            userPreferencesRepository = userPreferencesRepository,
            inProgressSessionRepository = inProgressSessionRepository,
            templateDraftRepository = templateDraftRepository,
            sessionStateRepository = sessionStateRepository,
            backgroundRestTimer = backgroundRestTimer,
            idleSessionMonitor = idleSessionMonitor,
            reminderScheduler = reminderScheduler,
            backupLock = BackupLock.SHARED,
            sessionLock = SessionLifecycleLock.SHARED,
            rollDrops = rollDrops,
            settleEvolution = settleEvolution,
        )

    @Provides
    fun provideSetAutoBackupEnabledUseCase(
        autoBackupRepository: AutoBackupRepository,
        scheduler: AutoBackupScheduler,
    ): SetAutoBackupEnabledUseCase =
        SetAutoBackupEnabledUseCase(
            autoBackupRepository = autoBackupRepository,
            scheduler = scheduler,
        )
}
