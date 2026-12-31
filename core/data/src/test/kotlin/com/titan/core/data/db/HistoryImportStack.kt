package com.titan.core.data.db

import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.data.mapper.BodyMeasurementMapper
import com.titan.core.data.mapper.ExerciseMapper
import com.titan.core.data.mapper.MuscleGroupLinkMapper
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.TemplateExerciseMapper
import com.titan.core.data.mapper.TemplateMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.BodyMeasurementRepositoryImpl
import com.titan.core.data.repository.CollectedItemRepositoryImpl
import com.titan.core.data.repository.ExerciseRepositoryImpl
import com.titan.core.data.repository.GamificationRepositoryImpl
import com.titan.core.data.repository.HistoryImportRepositoryImpl
import com.titan.core.data.repository.PersonalRecordRepositoryImpl
import com.titan.core.data.repository.PetRepositoryImpl
import com.titan.core.data.repository.ProgressionRepositoryImpl
import com.titan.core.data.repository.QuestRepositoryImpl
import com.titan.core.data.repository.RoomTransactionRunner
import com.titan.core.data.repository.SessionRepositoryImpl
import com.titan.core.data.repository.TemplateRepositoryImpl
import com.titan.core.data.repository.UnlockRepositoryImpl
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.gamification.DropRates
import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.gamification.FoodDrop
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.ProgressPhoto
import com.titan.core.domain.random.RandomSource
import com.titan.core.domain.repository.PhotoSource
import com.titan.core.domain.repository.ProgressPhotoRepository
import com.titan.core.domain.repository.TransactionRunner
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.AchievementTriggerUseCase
import com.titan.core.domain.usecase.AwardXpUseCase
import com.titan.core.domain.usecase.ImportHistoryUseCase
import com.titan.core.domain.usecase.LootRollUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.QuestCompletionUseCase
import com.titan.core.domain.usecase.QuestProgressUseCase
import com.titan.core.domain.usecase.RollDropsUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import com.titan.core.domain.usecase.SessionLifecycleLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The import engine over a real database, with the completion pipeline it shares with a finished workout — composed as
 * `UseCaseModule` composes it, for the suites that run a real import:
 * `HistoryImportCascadeTest`, `HistoryImportWorkerTest`, `LargeHistoryBenchmarkTest` and `HistoryOperationsBenchmark`.
 */
class HistoryImportStack(
    db: TitanDatabase,
    preferences: UserPreferencesRepository,
    clock: Clock,
    transaction: TransactionRunner? = RoomTransactionRunner(db),
    foodDrop: FoodDrop = FoodDrop(),
) {

    val sessions = SessionRepositoryImpl(
        database = db,
        sessionMapper = SessionMapper(),
        sessionExerciseMapper = SessionExerciseMapper(),
        setMapper = WorkoutSetMapper(),
    )

    val exercises = ExerciseRepositoryImpl(
        exerciseDao = db.exerciseDao(),
        muscleGroupDao = db.muscleGroupDao(),
        exerciseMapper = ExerciseMapper(),
        muscleGroupLinkMapper = MuscleGroupLinkMapper(),
    )

    val records = PersonalRecordRepositoryImpl(
        personalRecordDao = db.personalRecordDao(),
        personalRecordMapper = PersonalRecordMapper(),
    )

    val gamification = GamificationRepositoryImpl(
        userProgressDao = db.userProgressDao(),
        achievementDao = db.achievementDao(),
        sessionXpClaimDao = db.sessionXpClaimDao(),
        sessionLootClaimDao = db.sessionLootClaimDao(),
        sessionPetClaimDao = db.sessionPetClaimDao(),
    )

    private val quests = QuestRepositoryImpl(questCompletionDao = db.questCompletionDao())

    val pipeline: SessionCompletionPipeline = run {
        val awardXp = AwardXpUseCase(gamificationRepository = gamification)
        SessionCompletionPipeline(
            detectPersonalRecords = PrDetectionUseCase(
                sessionRepository = sessions,
                exerciseRepository = exercises,
                personalRecordRepository = records,
                userPreferencesRepository = preferences,
            ),
            awardXp = awardXp,
            triggerAchievements = AchievementTriggerUseCase(gamificationRepository = gamification, awardXp = awardXp),
            completeQuests = QuestCompletionUseCase(
                questProgress = QuestProgressUseCase(
                    progressionRepository = ProgressionRepositoryImpl(
                        setDao = db.workoutSetDao(),
                        sessionDao = db.workoutSessionDao(),
                        setMapper = WorkoutSetMapper(),
                    ),
                    personalRecordRepository = records,
                    questRepository = quests,
                ),
                questRepository = quests,
                awardXp = awardXp,
            ),
            rollLoot = LootRollUseCase(
                dropTable = DropTableEvaluator(RandomSource { DropRates.TOTAL_WEIGHT - 1 }, emptyList()),
                collectedItemRepository = CollectedItemRepositoryImpl(collectedItemDao = db.collectedItemDao()),
                gamificationRepository = gamification,
                petRepository = PetRepositoryImpl(db.petDao()),
                sessionRepository = sessions,
                foodDrop = foodDrop,
            ),
            growPet = growPetUseCase(
                db = db,
                sessionRepository = sessions,
                exerciseRepository = exercises,
                petRepository = PetRepositoryImpl(db.petDao()),
                gamificationRepository = gamification,
            ),
            rollDrops = RollDropsUseCase(
                gamificationRepository = gamification,
                unlockRepository = UnlockRepositoryImpl(db.petUnlockDao()),
            ),
            sessionRepository = sessions,
            personalRecordRepository = records,
            gamificationRepository = gamification,
            userPreferencesRepository = preferences,
            transaction = transaction,
        )
    }

    val importHistory = ImportHistoryUseCase(
        historyImportRepository = HistoryImportRepositoryImpl(db),
        exerciseRepository = exercises,
        sessionRepository = sessions,
        templateRepository = TemplateRepositoryImpl(
            templateDao = db.workoutTemplateDao(),
            templateMapper = TemplateMapper(),
            templateExerciseMapper = TemplateExerciseMapper(),
        ),
        bodyMeasurementRepository = BodyMeasurementRepositoryImpl(
            bodyMeasurementDao = db.bodyMeasurementDao(),
            bodyMeasurementMapper = BodyMeasurementMapper(),
        ),
        progressPhotoRepository = InMemoryPhotos(),
        completeSession = pipeline,
        clock = clock,
        backupLock = BackupLock(),
        sessionLock = SessionLifecycleLock(),
    )
}

/** A photo store holding nothing but what it is given, for a suite that is not about photos. */
private class InMemoryPhotos : ProgressPhotoRepository {

    private val photos = MutableStateFlow<List<ProgressPhoto>>(emptyList())

    override fun getAll(): Flow<List<ProgressPhoto>> = photos

    override suspend fun add(
        source: PhotoSource,
        takenAt: Long,
        preferImageTime: Boolean,
    ): Long {
        val id = photos.value.size + 1L
        photos.value += ProgressPhoto(id = id, takenAt = takenAt, path = "/photos/$id.jpg", createdAt = takenAt)
        return id
    }

    override suspend fun delete(id: Long) {
        photos.value = photos.value.filterNot { it.id == id }
    }
}

/** Makes [db] refuse a first session's awards in one write, and take them one by one. */
internal suspend fun refuseCombinedAwards(db: TitanDatabase) {
    db.userProgressDao().upsert(UserProgressEntity())
    db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER refuse BEFORE UPDATE ON user_progress " +
            "WHEN OLD.total_xp = 0 AND NEW.total_xp > ${XpCalculator.XP_PER_SESSION} " +
            "BEGIN SELECT RAISE(ABORT, 'refused'); END",
    )
}

/** Makes [db] refuse the first record, and roll the whole transaction back with it as a full disk does. */
internal fun rollBackOnFirstRecord(db: TitanDatabase) =
    db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER roll_back BEFORE INSERT ON personal_record " +
            "BEGIN SELECT RAISE(ROLLBACK, 'disk full'); END",
    )
