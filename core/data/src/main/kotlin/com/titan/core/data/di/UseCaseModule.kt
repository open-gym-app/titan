package com.titan.core.data.di

import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.importer.HistoryParsers
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.HistoryImportRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.ProgressPhotoRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.QuestRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.time.Clock
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.usecase.AchievementTriggerUseCase
import com.titan.core.domain.usecase.AwardXpUseCase
import com.titan.core.domain.usecase.BackfillHealthConnectUseCase
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.ConsistencyUseCase
import com.titan.core.domain.usecase.DecidePetEvolutionUseCase
import com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase
import com.titan.core.domain.usecase.ExerciseProgressionUseCase
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.GrowPetUseCase
import com.titan.core.domain.usecase.HatchEggUseCase
import com.titan.core.domain.usecase.ImportBodyFromHealthConnectUseCase
import com.titan.core.domain.usecase.ImportFromHealthConnectUseCase
import com.titan.core.domain.usecase.ImportHistoryUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.LatestPersonalRecordUseCase
import com.titan.core.domain.usecase.LootRollUseCase
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.QuestCompletionUseCase
import com.titan.core.domain.usecase.QuestProgressUseCase
import com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase
import com.titan.core.domain.usecase.ReadTrainingHistoryUseCase
import com.titan.core.domain.usecase.ReleasePetUseCase
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import com.titan.core.domain.usecase.RollDropsUseCase
import com.titan.core.domain.usecase.SeeItemUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import com.titan.core.domain.usecase.SessionLifecycleLock
import com.titan.core.domain.usecase.SetAutoBackupEnabledUseCase
import com.titan.core.domain.usecase.SettlePetEvolutionUseCase
import com.titan.core.domain.usecase.SuggestWarmupUseCase
import com.titan.core.domain.usecase.SwitchActiveTitanUseCase
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import com.titan.core.domain.usecase.SyncToHealthConnectUseCase
import com.titan.core.domain.usecase.VolumeTrendUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Every other use case: records, progression, gamification, Health Connect, backups, imports. */
@Module
@InstallIn(SingletonComponent::class)
object UseCaseModule {

    @Provides
    fun provideLatestPersonalRecordUseCase(
        personalRecordRepository: PersonalRecordRepository,
    ): LatestPersonalRecordUseCase = LatestPersonalRecordUseCase(personalRecordRepository = personalRecordRepository)

    @Provides
    fun providePrDetectionUseCase(
        sessionRepository: SessionRepository,
        exerciseRepository: ExerciseRepository,
        personalRecordRepository: PersonalRecordRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): PrDetectionUseCase =
        PrDetectionUseCase(
            sessionRepository = sessionRepository,
            exerciseRepository = exerciseRepository,
            personalRecordRepository = personalRecordRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideVolumeTrendUseCase(progressionRepository: ProgressionRepository): VolumeTrendUseCase =
        VolumeTrendUseCase(progressionRepository = progressionRepository)

    @Provides
    fun provideConsistencyUseCase(progressionRepository: ProgressionRepository): ConsistencyUseCase =
        ConsistencyUseCase(progressionRepository = progressionRepository)

    @Provides
    fun provideExerciseProgressionUseCase(
        progressionRepository: ProgressionRepository,
        personalRecordRepository: PersonalRecordRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): ExerciseProgressionUseCase =
        ExerciseProgressionUseCase(
            progressionRepository = progressionRepository,
            personalRecordRepository = personalRecordRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideNextLoadUseCase(
        progressionRepository: ProgressionRepository,
        exerciseRepository: ExerciseRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): NextLoadUseCase =
        NextLoadUseCase(
            progressionRepository = progressionRepository,
            exerciseRepository = exerciseRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideSuggestWarmupUseCase(
        exerciseRepository: ExerciseRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): SuggestWarmupUseCase =
        SuggestWarmupUseCase(
            exerciseRepository = exerciseRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideAwardXpUseCase(gamificationRepository: GamificationRepository): AwardXpUseCase =
        AwardXpUseCase(gamificationRepository = gamificationRepository)

    @Provides
    fun provideAchievementTriggerUseCase(
        gamificationRepository: GamificationRepository,
        awardXp: AwardXpUseCase,
    ): AchievementTriggerUseCase =
        AchievementTriggerUseCase(gamificationRepository = gamificationRepository, awardXp = awardXp)

    @Provides
    fun provideQuestProgressUseCase(
        progressionRepository: ProgressionRepository,
        personalRecordRepository: PersonalRecordRepository,
        questRepository: QuestRepository,
        clock: Clock,
    ): QuestProgressUseCase =
        QuestProgressUseCase(
            progressionRepository = progressionRepository,
            personalRecordRepository = personalRecordRepository,
            questRepository = questRepository,
            clock = clock,
        )

    @Provides
    fun provideQuestCompletionUseCase(
        questProgress: QuestProgressUseCase,
        questRepository: QuestRepository,
        awardXp: AwardXpUseCase,
    ): QuestCompletionUseCase =
        QuestCompletionUseCase(questProgress = questProgress, questRepository = questRepository, awardXp = awardXp)

    @Provides
    fun provideDropTableEvaluator(): DropTableEvaluator = DropTableEvaluator()

    @Provides
    fun provideLootRollUseCase(
        dropTable: DropTableEvaluator,
        collectedItemRepository: CollectedItemRepository,
        gamificationRepository: GamificationRepository,
        petRepository: PetRepository,
        sessionRepository: SessionRepository,
    ): LootRollUseCase =
        LootRollUseCase(
            dropTable = dropTable,
            collectedItemRepository = collectedItemRepository,
            gamificationRepository = gamificationRepository,
            petRepository = petRepository,
            sessionRepository = sessionRepository,
        )

    @Provides
    fun provideSessionCompletionPipeline(
        detectPersonalRecords: PrDetectionUseCase,
        awardXp: AwardXpUseCase,
        triggerAchievements: AchievementTriggerUseCase,
        completeQuests: QuestCompletionUseCase,
        rollLoot: LootRollUseCase,
        growPet: GrowPetUseCase,
        rollDrops: RollDropsUseCase,
        sessionRepository: SessionRepository,
        personalRecordRepository: PersonalRecordRepository,
        gamificationRepository: GamificationRepository,
        userPreferencesRepository: UserPreferencesRepository,
    ): SessionCompletionPipeline =
        SessionCompletionPipeline(
            detectPersonalRecords = detectPersonalRecords,
            awardXp = awardXp,
            triggerAchievements = triggerAchievements,
            completeQuests = completeQuests,
            rollLoot = rollLoot,
            growPet = growPet,
            rollDrops = rollDrops,
            sessionRepository = sessionRepository,
            personalRecordRepository = personalRecordRepository,
            gamificationRepository = gamificationRepository,
            userPreferencesRepository = userPreferencesRepository,
        )

    @Provides
    fun provideReadTrainingHistoryUseCase(
        sessionRepository: SessionRepository,
        exerciseRepository: ExerciseRepository,
        healthConnectSessionRepository: HealthConnectSessionRepository,
    ): ReadTrainingHistoryUseCase =
        ReadTrainingHistoryUseCase(
            sessionRepository = sessionRepository,
            exerciseRepository = exerciseRepository,
            healthConnectSessionRepository = healthConnectSessionRepository,
        )

    @Provides
    fun provideDecidePetEvolutionUseCase(history: ReadTrainingHistoryUseCase): DecidePetEvolutionUseCase =
        DecidePetEvolutionUseCase(history)

    @Provides
    fun provideGrowPetUseCase(
        petRepository: PetRepository,
        gamificationRepository: GamificationRepository,
        history: ReadTrainingHistoryUseCase,
        decideEvolution: DecidePetEvolutionUseCase,
    ): GrowPetUseCase =
        GrowPetUseCase(
            petRepository = petRepository,
            gamificationRepository = gamificationRepository,
            history = history,
            decideEvolution = decideEvolution,
        )

    @Provides
    fun provideSettlePetEvolutionUseCase(
        petRepository: PetRepository,
        history: ReadTrainingHistoryUseCase,
        decideEvolution: DecidePetEvolutionUseCase,
        clock: Clock,
    ): SettlePetEvolutionUseCase =
        SettlePetEvolutionUseCase(
            petRepository = petRepository,
            history = history,
            decideEvolution = decideEvolution,
            clock = clock,
        )

    @Provides
    fun provideHatchEggUseCase(
        collectedItemRepository: CollectedItemRepository,
        petRepository: PetRepository,
        clock: Clock,
    ): HatchEggUseCase =
        HatchEggUseCase(collectedItemRepository = collectedItemRepository, petRepository = petRepository, clock = clock)

    @Provides
    fun provideFeedUseCase(
        pantryRepository: PantryRepository,
        titanLifeRepository: TitanLifeRepository,
    ): FeedUseCase = FeedUseCase(pantryRepository, titanLifeRepository)

    @Provides
    fun provideRollDropsUseCase(
        gamificationRepository: GamificationRepository,
        unlockRepository: UnlockRepository,
        clock: Clock,
    ): RollDropsUseCase = RollDropsUseCase(gamificationRepository, unlockRepository, clock)

    @Provides
    fun provideChooseBackdropUseCase(
        petRepository: PetRepository,
        unlockRepository: UnlockRepository,
        loadoutRepository: LoadoutRepository,
    ): ChooseBackdropUseCase = ChooseBackdropUseCase(petRepository, unlockRepository, loadoutRepository)

    @Provides
    fun provideWearGearUseCase(
        petRepository: PetRepository,
        unlockRepository: UnlockRepository,
        loadoutRepository: LoadoutRepository,
    ): WearGearUseCase = WearGearUseCase(petRepository, unlockRepository, loadoutRepository)

    @Provides
    fun provideSeeItemUseCase(
        unlockRepository: UnlockRepository,
        clock: Clock,
    ): SeeItemUseCase = SeeItemUseCase(unlockRepository, clock)

    @Provides
    fun provideReleasePetUseCase(
        petRepository: PetRepository,
        clock: Clock,
    ): ReleasePetUseCase = ReleasePetUseCase(petRepository, clock)

    @Provides
    fun provideSwitchActiveTitanUseCase(
        petRepository: PetRepository,
        titanLifeRepository: TitanLifeRepository,
    ): SwitchActiveTitanUseCase = SwitchActiveTitanUseCase(petRepository, titanLifeRepository)

    @Provides
    fun provideSyncToHealthConnectUseCase(
        healthConnect: HealthConnect,
        sessions: HealthConnectSessionRepository,
        versions: HealthConnectVersions,
        setsConsent: HealthConnectSetsConsent,
        clock: Clock,
        removals: HealthConnectSyncScheduler,
    ): SyncToHealthConnectUseCase =
        SyncToHealthConnectUseCase(healthConnect, sessions, versions, setsConsent, clock, removals)

    @Provides
    fun provideDeleteSessionFromHealthConnectUseCase(
        healthConnect: HealthConnect,
    ): DeleteSessionFromHealthConnectUseCase = DeleteSessionFromHealthConnectUseCase(healthConnect)

    @Provides
    fun provideImportFromHealthConnectUseCase(
        healthConnect: HealthConnect,
        sessions: HealthConnectSessionRepository,
        clock: Clock,
    ): ImportFromHealthConnectUseCase = ImportFromHealthConnectUseCase(healthConnect, sessions, clock)

    @Provides
    fun provideReadSessionFromHealthConnectUseCase(
        healthConnect: HealthConnect,
        sessions: HealthConnectSessionRepository,
        healthConnectSync: HealthConnectSyncScheduler,
    ): ReadSessionFromHealthConnectUseCase =
        ReadSessionFromHealthConnectUseCase(healthConnect, sessions, healthConnectSync)

    @Provides
    fun provideSyncBodyToHealthConnectUseCase(
        healthConnect: HealthConnect,
        measurements: BodyMeasurementRepository,
        versions: HealthConnectVersions,
    ): SyncBodyToHealthConnectUseCase = SyncBodyToHealthConnectUseCase(healthConnect, measurements, versions)

    @Provides
    fun provideBackfillHealthConnectUseCase(
        healthConnect: HealthConnect,
        sessions: HealthConnectSessionRepository,
        measurements: BodyMeasurementRepository,
        syncSession: SyncToHealthConnectUseCase,
        syncBody: SyncBodyToHealthConnectUseCase,
    ): BackfillHealthConnectUseCase =
        BackfillHealthConnectUseCase(healthConnect, sessions, measurements, syncSession, syncBody)

    @Provides
    fun provideImportBodyFromHealthConnectUseCase(
        healthConnect: HealthConnect,
        measurements: BodyMeasurementRepository,
        clock: Clock,
    ): ImportBodyFromHealthConnectUseCase = ImportBodyFromHealthConnectUseCase(healthConnect, measurements, clock)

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
        SetAutoBackupEnabledUseCase(autoBackupRepository = autoBackupRepository, scheduler = scheduler)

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

    @Provides
    fun provideHistoryParsers(): HistoryParsers = HistoryParsers.SUPPORTED

    @Provides
    fun provideRequestNotificationPermissionUseCase(
        userPreferencesRepository: UserPreferencesRepository,
        permission: NotificationPermission,
    ): RequestNotificationPermissionUseCase =
        RequestNotificationPermissionUseCase(userPreferencesRepository, permission)
}
