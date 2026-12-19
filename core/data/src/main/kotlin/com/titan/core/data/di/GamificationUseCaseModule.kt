package com.titan.core.data.di

import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.QuestRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.AchievementTriggerUseCase
import com.titan.core.domain.usecase.AwardXpUseCase
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.DecidePetEvolutionUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.GrowPetUseCase
import com.titan.core.domain.usecase.HatchEggUseCase
import com.titan.core.domain.usecase.LootRollUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.QuestCompletionUseCase
import com.titan.core.domain.usecase.QuestProgressUseCase
import com.titan.core.domain.usecase.ReadTrainingHistoryUseCase
import com.titan.core.domain.usecase.ReleasePetUseCase
import com.titan.core.domain.usecase.RollDropsUseCase
import com.titan.core.domain.usecase.SeeItemUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import com.titan.core.domain.usecase.SettlePetEvolutionUseCase
import com.titan.core.domain.usecase.SwitchActiveTitanUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object GamificationUseCaseModule {

    @Provides
    fun provideAwardXpUseCase(gamificationRepository: GamificationRepository): AwardXpUseCase =
        AwardXpUseCase(gamificationRepository = gamificationRepository)

    @Provides
    fun provideAchievementTriggerUseCase(
        gamificationRepository: GamificationRepository,
        awardXp: AwardXpUseCase,
    ): AchievementTriggerUseCase =
        AchievementTriggerUseCase(
            gamificationRepository = gamificationRepository,
            awardXp = awardXp,
        )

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
        QuestCompletionUseCase(
            questProgress = questProgress,
            questRepository = questRepository,
            awardXp = awardXp,
        )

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
        HatchEggUseCase(
            collectedItemRepository = collectedItemRepository,
            petRepository = petRepository,
            clock = clock,
        )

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
}
