package com.titan.core.data.db

import com.titan.core.data.mapper.ExerciseMapper
import com.titan.core.data.mapper.MuscleGroupLinkMapper
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.TagMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.CollectedItemRepositoryImpl
import com.titan.core.data.repository.ExerciseRepositoryImpl
import com.titan.core.data.repository.GamificationRepositoryImpl
import com.titan.core.data.repository.PersonalRecordRepositoryImpl
import com.titan.core.data.repository.PetRepositoryImpl
import com.titan.core.data.repository.ProgressionRepositoryImpl
import com.titan.core.data.repository.QuestRepositoryImpl
import com.titan.core.data.repository.SessionRepositoryImpl
import com.titan.core.data.repository.UnlockRepositoryImpl
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.gamification.DropRates
import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.gamification.Quests
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.random.RandomSource
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.AchievementTriggerUseCase
import com.titan.core.domain.usecase.AwardXpUseCase
import com.titan.core.domain.usecase.LootRollUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.QuestCompletionUseCase
import com.titan.core.domain.usecase.QuestProgressUseCase
import com.titan.core.domain.usecase.RollDropsUseCase
import com.titan.core.domain.usecase.SessionCompletionPipeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.time.Duration

/** The whole post-session cascade, over the database it actually writes to. */
class SessionCompletionCascadeTest : RoomTestBase() {

    private val sessions by lazy {
        SessionRepositoryImpl(
            database = db,
            sessionMapper = SessionMapper(),
            sessionExerciseMapper = SessionExerciseMapper(),
            setMapper = WorkoutSetMapper(),
        )
    }

    private val records by lazy {
        PersonalRecordRepositoryImpl(
            personalRecordDao = db.personalRecordDao(),
            personalRecordMapper = PersonalRecordMapper(),
        )
    }

    private val gamification by lazy {
        GamificationRepositoryImpl(
            userProgressDao = db.userProgressDao(),
            achievementDao = db.achievementDao(),
            sessionXpClaimDao = db.sessionXpClaimDao(),
            sessionLootClaimDao = db.sessionLootClaimDao(),
            sessionPetClaimDao = db.sessionPetClaimDao(),
        )
    }

    private val progression by lazy {
        ProgressionRepositoryImpl(
            setDao = db.workoutSetDao(),
            sessionDao = db.workoutSessionDao(),
            setMapper = WorkoutSetMapper(),
        )
    }

    private val quests by lazy { QuestRepositoryImpl(questCompletionDao = db.questCompletionDao()) }

    private val collectedItems by lazy {
        CollectedItemRepositoryImpl(collectedItemDao = db.collectedItemDao())
    }

    /** The roll, wired to a table that never pays out. */
    private val rollLoot by lazy {
        LootRollUseCase(
            dropTable = DropTableEvaluator(RandomSource { DropRates.TOTAL_WEIGHT - 1 }, emptyList()),
            collectedItemRepository = collectedItems,
            gamificationRepository = gamification,
            petRepository = pets,
            sessionRepository = sessions,
        )
    }

    private val pets by lazy { PetRepositoryImpl(db.petDao()) }

    private val awardXp by lazy { AwardXpUseCase(gamificationRepository = gamification) }

    private val detectPersonalRecords by lazy {
        PrDetectionUseCase(
            sessionRepository = sessions,
            exerciseRepository = ExerciseRepositoryImpl(
                exerciseDao = db.exerciseDao(),
                muscleGroupDao = db.muscleGroupDao(),
                exerciseMapper = ExerciseMapper(),
                tagMapper = TagMapper(),
                muscleGroupLinkMapper = MuscleGroupLinkMapper(),
            ),
            personalRecordRepository = records,
            userPreferencesRepository = CascadePreferences,
        )
    }

    private val pipeline by lazy { pipelineWith(rollLoot) }

    /** The cascade as `GamificationUseCaseModule` composes it, with the roll left open. */
    private fun pipelineWith(rollLoot: LootRollUseCase) =
        SessionCompletionPipeline(
            detectPersonalRecords = detectPersonalRecords,
            awardXp = awardXp,
            triggerAchievements = AchievementTriggerUseCase(
                gamificationRepository = gamification,
                awardXp = awardXp,
            ),
            completeQuests = QuestCompletionUseCase(
                questProgress = QuestProgressUseCase(
                    progressionRepository = progression,
                    personalRecordRepository = records,
                    questRepository = quests,
                ),
                questRepository = quests,
                awardXp = awardXp,
            ),
            rollLoot = rollLoot,
            growPet = growPetUseCase(
                db = db,
                sessionRepository = sessions,
                exerciseRepository = ExerciseRepositoryImpl(
                    exerciseDao = db.exerciseDao(),
                    muscleGroupDao = db.muscleGroupDao(),
                    exerciseMapper = ExerciseMapper(),
                    tagMapper = TagMapper(),
                    muscleGroupLinkMapper = MuscleGroupLinkMapper(),
                ),
                petRepository = pets,
                gamificationRepository = gamification,
            ),
            rollDrops = RollDropsUseCase(
                gamificationRepository = gamification,
                unlockRepository = UnlockRepositoryImpl(db.petUnlockDao()),
            ),
            sessionRepository = sessions,
            personalRecordRepository = records,
            gamificationRepository = gamification,
            userPreferencesRepository = CascadePreferences,
        )

    /** The same roll, over a table that always pays out — and always the same thing. */
    private val alwaysDrops by lazy {
        LootRollUseCase(
            dropTable = DropTableEvaluator(RandomSource { 0 }, listOf(ONLY_DROP)),
            collectedItemRepository = collectedItems,
            gamificationRepository = gamification,
            petRepository = pets,
            sessionRepository = sessions,
        )
    }

    @Test
    fun `a first session pays for itself, its records, its milestones and its quests`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            pipeline(sessionId, FINISHED_AT)

            val stored = db.userProgressDao().observe().first()
            assertEquals(CLEAN_RUN_XP, stored?.totalXp)
            assertEquals(XpCalculator.levelForTotalXp(CLEAN_RUN_XP), stored?.currentLevel)
        }

    @Test
    fun `the level the stored total buys is a level the user actually crossed`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            pipeline(sessionId, FINISHED_AT)

            val stored = db.userProgressDao().observe().first()
            assertTrue(
                "the fixture no longer crosses a level boundary, so it stopped testing the crossing",
                (stored?.currentLevel ?: 0) > XpCalculator.FIRST_LEVEL,
            )
            assertEquals(EXPECTED_LEVEL, stored?.currentLevel)
        }

    @Test
    fun `every record the session broke is on file, one per type it has the columns for`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(RECORDS_BROKEN, db.personalRecordDao().count())
            assertEquals(
                setOf(PrType.MAX_WEIGHT, PrType.MAX_REPS, PrType.MAX_VOLUME, PrType.ESTIMATED_1RM),
                progression.recordsBroken.map { it.type }.toSet(),
            )
        }

    @Test
    fun `the milestones the session earned are unlocked, and reported in catalogue order`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(Achievements.FIRST_SESSION.id, Achievements.FIRST_RECORD.id),
                progression.achievementsUnlocked.map { it.achievement.id },
            )
            assertEquals(UNLOCKED_AS_STORED, storedAchievementIds())
        }

    @Test
    fun `an unlock is stamped with the day the workout happened, not the day it was processed`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(FINISHED_AT.toEpochMilli(), FINISHED_AT.toEpochMilli()),
                db.achievementDao().getAll().first().map { it.unlockedAt },
            )
        }

    @Test
    fun `the streak opens at one, in the week the session finished`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            pipeline(sessionId, FINISHED_AT)

            val stored = db.userProgressDao().observe().first()
            assertEquals(1, stored?.currentStreak)
            assertEquals(1, stored?.longestStreak)
            assertEquals(FINISHED_AT.toEpochMilli(), stored?.lastCountedAt)
        }

    @Test
    fun `the quests completed are the ones the week and the month actually met`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(Quests.WEEKLY_RECORD.id, Quests.MONTHLY_RECORDS.id),
                progression.questsCompleted.map { it.quest.id },
            )
        }

    @Test
    fun `a quest is banked into the period the session was trained in`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            pipeline(sessionId, FINISHED_AT)

            assertEquals(setOf(Quests.WEEKLY_RECORD.id), quests.observeCompletedIds(WEEK_START).first())
            assertEquals(setOf(Quests.MONTHLY_RECORDS.id), quests.observeCompletedIds(MONTH_START).first())
        }

    @Test
    fun `a drop the cascade rolled is on file, dated to the workout`() =
        runBlocking {
            val sessionId = seedFinishedSession()

            val progression = pipelineWith(alwaysDrops)(sessionId, FINISHED_AT)

            assertEquals(ONLY_DROP, progression.lootDropped)
            val stored = collectedItems.observeRecent(limit = 1).first().single()
            assertEquals(ONLY_DROP.id, stored.collectibleId)
            assertEquals(DropSource.SESSION_FINISHED.key, stored.source)
            assertEquals(FINISHED_AT, stored.acquiredAt)
        }

    @Test
    fun `finishing the same session twice pays for it once`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertEquals(0, second.xpAwarded)
            assertEquals(CLEAN_RUN_XP, db.userProgressDao().observe().first()?.totalXp)
        }

    @Test
    fun `finishing the same session twice breaks no second record`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertTrue("a re-entry beat a record it had already written", second.recordsBroken.isEmpty())
            assertEquals(RECORDS_BROKEN, db.personalRecordDao().count())
        }

    @Test
    fun `finishing the same session twice does not advance the streak`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            pipeline(sessionId, FINISHED_AT)

            pipeline(sessionId, FINISHED_AT)

            val stored = db.userProgressDao().observe().first()
            assertEquals(1, stored?.currentStreak)
            assertEquals(1, stored?.longestStreak)
        }

    @Test
    fun `finishing the same session twice duplicates no unlock and no completion`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertTrue("a milestone unlocked twice", second.achievementsUnlocked.isEmpty())
            assertTrue("a quest completed twice", second.questsCompleted.isEmpty())
            assertEquals(UNLOCKED_AS_STORED, storedAchievementIds())
            assertEquals(setOf(Quests.WEEKLY_RECORD.id), quests.observeCompletedIds(WEEK_START).first())
        }

    @Test
    fun `finishing the same session twice rolls no second collectible`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            pipelineWith(alwaysDrops)(sessionId, FINISHED_AT)

            val second = pipelineWith(alwaysDrops)(sessionId, FINISHED_AT)

            assertNull("a second collectible was rolled for one session", second.lootDropped)
            assertEquals(1, collectedItems.observeRecent(limit = 2).first().size)
        }

    @Test
    fun `a cascade torn between detection and the awards finishes what had not run`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            detectPersonalRecords(sessionId)

            pipeline(sessionId, FINISHED_AT)

            assertEquals(RECORDS_BROKEN, db.personalRecordDao().count())
            assertEquals(1, db.userProgressDao().observe().first()?.currentStreak)
            assertEquals(UNLOCKED_AS_STORED, storedAchievementIds())
            assertEquals(
                setOf(Quests.WEEKLY_RECORD.id, Quests.MONTHLY_RECORDS.id),
                quests.observeCompletedIds(WEEK_START).first() + quests.observeCompletedIds(MONTH_START).first(),
            )
        }

    @Test
    fun `a torn cascade over a first session loses nothing, its records being unpaid baselines`() =
        runBlocking {
            val sessionId = seedFinishedSession()
            detectPersonalRecords(sessionId)

            pipeline(sessionId, FINISHED_AT)

            val stored = db.userProgressDao().observe().first()
            assertEquals(CLEAN_RUN_XP, stored?.totalXp)
            assertEquals(XpCalculator.levelForTotalXp(stored!!.totalXp), stored.currentLevel)
        }

    /** The unlocks as the screens read them back. */
    private suspend fun storedAchievementIds(): List<String> =
        db.achievementDao().getAll().first().map { it.achievementId }

    /** One finished session: two exercises, three completed sets each, weights and reps that peak on different sets. */
    private suspend fun seedFinishedSession(): Long {
        val sessionId = db.workoutSessionDao().insert(
            session(
                isInProgress = false,
                lastActiveAt = FINISHED_AT.toEpochMilli(),
                createdAt = FINISHED_AT.toEpochMilli() - HOUR_MILLIS,
                completedAt = FINISHED_AT.toEpochMilli(),
            ),
        )

        listOf("Bench Press", "Back Squat").forEachIndexed { position, name ->
            val exerciseId = db.exerciseDao().insert(exercise(name = name))
            val sessionExerciseId = db.sessionExerciseDao().insert(
                sessionExercise(sessionId = sessionId, exerciseId = exerciseId, position = position),
            )
            SETS.forEachIndexed { index, set ->
                db.workoutSetDao().insert(
                    workoutSet(
                        sessionExerciseId = sessionExerciseId,
                        setNumber = index + 1,
                        isCompleted = true,
                        completedAt = FINISHED_AT.toEpochMilli() - (SETS.size - index) * SET_INTERVAL_MILLIS,
                        reps = set.reps,
                        weight = set.weight,
                    ),
                )
            }
        }
        return sessionId
    }

    /** One set of the fixture: the two columns that decide every record type it can break. */
    private data class SetSpec(
        val reps: Int,
        val weight: Long,
    )

    private companion object {

        /** The one entry [alwaysDrops] can hand out. */
        val ONLY_DROP = Collectible(
            id = "cascade_test_drop",
            rarity = Rarity.COMMON,
            source = DropSource.SESSION_FINISHED,
        )

        /** A Wednesday evening. */
        val FINISHED_AT: Instant = Instant.parse("2026-03-04T19:00:00Z")

        /** The Monday that opens [FINISHED_AT]'s week. */
        val WEEK_START: LocalDate = LocalDate.parse("2026-03-02")

        /** The first of [FINISHED_AT]'s month. */
        val MONTH_START: LocalDate = LocalDate.parse("2026-03-01")

        const val HOUR_MILLIS = 3_600_000L

        /** Ninety seconds between sets. */
        const val SET_INTERVAL_MILLIS = 90_000L

        const val MILLIGRAMS_PER_KILOGRAM = 1_000_000L

        /**
         * Three working sets, peaking on different columns: the heaviest is the middle one and the longest is the last.
         */
        val SETS = listOf(
            SetSpec(reps = 8, weight = 60 * MILLIGRAMS_PER_KILOGRAM),
            SetSpec(reps = 6, weight = 80 * MILLIGRAMS_PER_KILOGRAM),
            SetSpec(reps = 10, weight = 50 * MILLIGRAMS_PER_KILOGRAM),
        )

        const val EXERCISES = 2

        /** Weight, reps, volume and estimated 1RM. */
        const val RECORD_TYPES_PER_EXERCISE = 4

        /** Six, and every one of them a working set that pays. */
        val COMPLETED_SETS = EXERCISES * SETS.size

        /** Four types per exercise: weight, reps, volume and estimated 1RM. */
        const val RECORDS_BROKEN = EXERCISES * RECORD_TYPES_PER_EXERCISE

        /** `first_session` and `first_record`; no streak milestone is reachable on day one. */
        const val MILESTONES = 2

        /** The level [CLEAN_RUN_XP] buys, written out. */
        const val EXPECTED_LEVEL = 5

        /** Those two as the database returns them. */
        val UNLOCKED_AS_STORED = listOf(Achievements.FIRST_RECORD.id, Achievements.FIRST_SESSION.id)

        /** What a clean single run leaves on the progress row. */
        val CLEAN_RUN_XP: Long =
            XpCalculator.XP_PER_SESSION.toLong() +
                XpCalculator.XP_PER_SET * COMPLETED_SETS +
                XpCalculator.XP_PER_ACHIEVEMENT * MILESTONES +
                Quests.WEEKLY_RECORD.xpReward +
                Quests.MONTHLY_RECORDS.xpReward
    }
}

/** The shipped defaults with a weekly goal of one, read-only. */
private object CascadePreferences : UserPreferencesRepository {

    override fun observe(): Flow<UserPreferences> = flowOf(UserPreferences(weeklyWorkoutGoal = 1))

    override suspend fun setUnitSystem(unitSystem: UnitSystem) = readOnly()

    override suspend fun setTheme(theme: ThemePreference) = readOnly()

    override suspend fun setDefaultRestDuration(duration: Duration) = readOnly()

    override suspend fun setBarWeight(barWeight: Long) = readOnly()

    override suspend fun setPlateInventory(inventory: PlateInventory?) = readOnly()

    override suspend fun setPlatePairs(
        weight: Long,
        pairs: Int,
    ) = readOnly()

    override suspend fun setTrainingGoal(trainingGoal: TrainingGoal) = readOnly()

    override suspend fun setFitnessLevel(fitnessLevel: FitnessLevel) = readOnly()

    override suspend fun setCustomRepRange(range: RepRange) = readOnly()

    override suspend fun setCustomIncrement(milligrams: Long?) = readOnly()

    override suspend fun setOneRepMaxFormula(formula: OneRepMaxFormula) = readOnly()

    override suspend fun setWarmupSuggestions(enabled: Boolean) = readOnly()

    override suspend fun setAutoOpenRestTimer(enabled: Boolean) = readOnly()

    override suspend fun setWeeklyWorkoutGoal(goal: Int) = readOnly()

    override suspend fun clear() = readOnly()

    override suspend fun setOnboardingCompleted(completed: Boolean) = readOnly()

    override suspend fun setNotificationEnabled(
        kind: NotificationKind,
        enabled: Boolean,
    ) = readOnly()

    override suspend fun setNotificationPermissionRequested() = readOnly()

    override suspend fun setReminderDay(
        day: DayOfWeek,
        enabled: Boolean,
    ) = readOnly()

    override suspend fun setReminderTime(time: LocalTime) = readOnly()

    private fun readOnly(): Nothing = throw UnsupportedOperationException("the cascade writes no preferences")
}
