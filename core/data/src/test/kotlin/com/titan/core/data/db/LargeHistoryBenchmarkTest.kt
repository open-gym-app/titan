package com.titan.core.data.db

import androidx.paging.PagingConfig
import androidx.paging.testing.TestPager
import com.titan.core.data.mapper.ExerciseMapper
import com.titan.core.data.mapper.MuscleGroupLinkMapper
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.TagMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.ExerciseRepositoryImpl
import com.titan.core.data.repository.PersonalRecordRepositoryImpl
import com.titan.core.data.repository.SessionDeletionRepositoryImpl
import com.titan.core.data.repository.SessionRepositoryImpl
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.ImportedWorkout
import com.titan.core.domain.importer.ImportedWorkoutExercise
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.time.measureTime

/**
 * Query-time regression guards at the two scales [HistoryScales] names: the 1,000-session / 50,000-set history the app
 * is designed to stay responsive at, and a multi-year power user well beyond it.
 */
class LargeHistoryBenchmarkTest : RoomTestBase() {

    private companion object {
        /**
         * The two scales, from [HistoryScales] in the shared `src/fixtures` source directory that `:benchmark` also
         * compiles -.
         */
        val TARGET_SCALE = HistoryScales.TARGET
        val STRESS_SCALE = HistoryScales.STRESS

        /** The most a query may take, in milliseconds. */
        const val TARGET_BUDGET_MS = 150L

        /**
         * All-time volume by muscle group is the single heaviest query in the app and gets its own budget: the join
         * fans all 50,000 sets out across `exercise_muscle_group` before aggregating.
         */
        const val FULL_HISTORY_AGGREGATE_BUDGET_MS = 400L

        /** Comparable headroom over the stress fixture, whose slowest is ~100ms. */
        const val STRESS_BUDGET_MS = 500L

        /** Fixed work inside SQLite that reads no table. */
        const val CALIBRATION_SQL =
            "WITH RECURSIVE n(x) AS (SELECT 1 UNION ALL SELECT x + 1 FROM n WHERE x < 200000) SELECT SUM(x) FROM n"

        /** What [CALIBRATION_SQL] measures on the machine the budgets above describe. */
        const val CALIBRATION_REFERENCE_MS = 25.0

        const val DAY_MILLIS = 86_400_000L

        /** How many times a query may try to come in under its budget. */
        const val MAX_ATTEMPTS = 3

        const val PAGE_SIZE = 20

        /** The egg's stored id, mixed into the inventory the egg list reads. */
        val EGG_ID = Collectibles.PET_EGG.id

        /** One drop in this many is an egg. */
        const val EGG_EVERY = 10

        /** A month's volume, which the quest board asks for after every replayed workout of an import. */
        const val PERIOD_VOLUME_BUDGET_MS = 8L

        /** How many workouts the import benchmark replays on top of the stress history. */
        const val IMPORTED_WORKOUTS = 1_000

        /** What replaying one workout costs on the reference machine, with the stress history already on the device. */
        const val IMPORT_BUDGET_MS_PER_WORKOUT = 15L

        /**
         * Deleting the oldest session of [TARGET_SCALE] in the worst case the delete has: it holds a record of every
         * kind for each of its exercises and nothing after it has beaten one.
         */
        const val DELETE_OLDEST_BUDGET_MS = 2_000L

        /**
         * An exclusive end day past the last session [spec] seeds, for the range aggregates: "the whole history" as a
         * bounded window, since those queries no longer take an open-ended one.
         */
        fun wholeHistoryEndDay(spec: HistorySpec): Long = WorkoutHistoryFixture.sessionEpochDay(spec.sessionCount) + 1
    }

    @Test
    fun `session history and volume queries stay fast at the target scale`(): Unit =
        runBlocking {
            val history = seedHistory(TARGET_SCALE)
            assertSeeded(TARGET_SCALE)
            warmUp()

            assertUnder("getAllPaginated first page", TARGET_BUDGET_MS) {
                TestPager(PagingConfig(pageSize = PAGE_SIZE), db.workoutSessionDao().getAllPaginated())
                    .refresh()
            }

            assertUnder("getVolumeByWeek over the whole history", TARGET_BUDGET_MS) {
                db.workoutSetDao().getVolumeByWeek(0, wholeHistoryEndDay(TARGET_SCALE)).first()
            }
            assertUnder("getTrainingByWeek over the whole history", TARGET_BUDGET_MS) {
                db.workoutSessionDao().getTrainingByWeek(0, wholeHistoryEndDay(TARGET_SCALE)).first()
            }
            assertUnder("getDistanceFinishedBy over the whole history", TARGET_BUDGET_MS) {
                db.workoutSetDao().getDistanceFinishedBy(Long.MAX_VALUE)
            }
            assertUnder("getVolumeByMuscleGroup over the whole history", FULL_HISTORY_AGGREGATE_BUDGET_MS) {
                db.workoutSetDao()
                    .getVolumeByMuscleGroup(0, WorkoutHistoryFixture.sessionEpochDay(TARGET_SCALE.sessionCount))
                    .first()
            }
            assertUnder("getVolumeByMuscleGroup over a one-month range", TARGET_BUDGET_MS) {
                db.workoutSetDao()
                    .getVolumeByMuscleGroup(0, WorkoutHistoryFixture.sessionEpochDay(30))
                    .first()
            }

            val targetExerciseId = history.exerciseIds.first()
            assertUnder("getHistoryByExercisePaginated first page", TARGET_BUDGET_MS) {
                TestPager(
                    PagingConfig(pageSize = PAGE_SIZE),
                    db.workoutSetDao().getHistoryByExercisePaginated(targetExerciseId),
                ).refresh()
            }
        }

    @Test
    fun `hot-path queries stay fast against a large seeded history`(): Unit =
        runBlocking {
            val history = seedHistory(STRESS_SCALE)
            assertSeeded(STRESS_SCALE)
            warmUp()

            assertUnder("getActive", STRESS_BUDGET_MS) {
                db.workoutSessionDao().getActive().first()
            }

            val targetExerciseId = history.exerciseIds.first()
            assertUnder("getHistoryByExercise", STRESS_BUDGET_MS) {
                db.workoutSetDao().getHistoryByExercise(targetExerciseId).first()
            }

            assertUnder("getHistoryByExercisePaginated first page", STRESS_BUDGET_MS) {
                TestPager(
                    PagingConfig(pageSize = PAGE_SIZE),
                    db.workoutSetDao().getHistoryByExercisePaginated(targetExerciseId),
                ).refresh()
            }

            assertUnder("getAllPaginated first page", STRESS_BUDGET_MS) {
                TestPager(PagingConfig(pageSize = PAGE_SIZE), db.workoutSessionDao().getAllPaginated())
                    .refresh()
            }

            assertUnder("getVolumeByWeek over the whole history", STRESS_BUDGET_MS) {
                db.workoutSetDao().getVolumeByWeek(0, wholeHistoryEndDay(STRESS_SCALE)).first()
            }

            assertUnder("getTrainingByWeek over the whole history", STRESS_BUDGET_MS) {
                db.workoutSessionDao().getTrainingByWeek(0, wholeHistoryEndDay(STRESS_SCALE)).first()
            }

            assertUnder("getVolumeByMuscleGroup over a one-month range", STRESS_BUDGET_MS) {
                db.workoutSetDao()
                    .getVolumeByMuscleGroup(0, WorkoutHistoryFixture.sessionEpochDay(30))
                    .first()
            }

            assertUnder("getRecentRecords", STRESS_BUDGET_MS) {
                db.personalRecordDao().getRecentRecords(limit = 10).first()
            }

            assertUnder("getRecordsPage first page", STRESS_BUDGET_MS) {
                db.personalRecordDao().getRecordsPage(type = null, limit = PAGE_SIZE, offset = 0)
            }

            assertUnder("getRecordsPage at offset 9,900", STRESS_BUDGET_MS) {
                db.personalRecordDao().getRecordsPage(type = null, limit = PAGE_SIZE, offset = 9_900)
            }

            assertUnder("getRecordsPage filtered first page", STRESS_BUDGET_MS) {
                db.personalRecordDao().getRecordsPage(type = "MAX_WEIGHT", limit = PAGE_SIZE, offset = 0)
            }

            assertUnder("getHeadlineRecords", STRESS_BUDGET_MS) {
                db.personalRecordDao().getHeadlineRecords().first()
            }

            assertUnder("getAllMuscleGroupLinks", STRESS_BUDGET_MS) {
                db.exerciseDao().getAllMuscleGroupLinks().first()
            }

            assertUnder("getVolumeIn over a one-month range", PERIOD_VOLUME_BUDGET_MS) {
                db.workoutSetDao().getVolumeIn(0, WorkoutHistoryFixture.sessionEpochDay(30)).first()
            }

            assertSessionRecordQueriesFast(history.sessionIds.last())
            assertHealthConnectSyncQueriesFast(history.sessionIds.first())
            assertHealthConnectImportQueriesFast()
            assertHealthConnectBackfillQueriesFast()
        }

    @Test
    fun `the unhatched egg list stays fast over a large inventory`(): Unit =
        runBlocking {
            seedInventory(STRESS_SCALE.sessionCount)

            assertUnder("observeUnhatched", STRESS_BUDGET_MS) {
                db.collectedItemDao().observeUnhatched(EGG_ID).first()
            }
        }

    @Test
    fun `the pantry stays fast over a large inventory`(): Unit =
        runBlocking {
            seedInventory(STRESS_SCALE.sessionCount)
            seedFood(STRESS_SCALE.sessionCount)

            assertUnder("observeInStock", STRESS_BUDGET_MS) {
                db.pantryDao().observeInStock(Collectibles.FOOD.map { it.id }).first()
            }
        }

    @Test
    fun `importing onto a large history stays within its per-workout budget`(): Unit =
        runBlocking {
            seedHistory(STRESS_SCALE)
            val firstDay = WorkoutHistoryFixture.sessionEpochDay(STRESS_SCALE.sessionCount) + 1
            val bench = ImportedExercise(name = "bench press")
            val history = ImportedHistory(
                workouts = List(IMPORTED_WORKOUTS) { index ->
                    ImportedWorkout(
                        startedAt = (firstDay + index) * DAY_MILLIS,
                        durationSeconds = 3_600,
                        exercises = listOf(
                            ImportedWorkoutExercise(
                                bench,
                                List(10) { set -> ImportedSet(reps = 5, weight = 100_000_000L + set) },
                            ),
                        ),
                    )
                },
            )
            val stack = HistoryImportStack(
                db,
                FakeUserPreferencesRepository(),
                Clock { (firstDay + 2 * IMPORTED_WORKOUTS) * DAY_MILLIS },
            )
            warmUp()

            val slowdownBefore = machineSlowdown()
            val progress: List<HistoryImportProgress>
            val elapsedMs = measureTime { progress = stack.importHistory(history).toList() }.inWholeMilliseconds
            val slowdown = maxOf(slowdownBefore, machineSlowdown())
            val allowedMs = (IMPORT_BUDGET_MS_PER_WORKOUT * IMPORTED_WORKOUTS * slowdown).toLong()
            println(
                "[benchmark] import of $IMPORTED_WORKOUTS workouts: ${elapsedMs}ms (budget ${allowedMs}ms on this machine now)",
            )

            val complete = checkNotNull(progress.last() as? HistoryImportProgress.Complete) {
                "the import did not complete: ${progress.last()}"
            }
            assertEquals(IMPORTED_WORKOUTS, complete.report.workoutsImported)
            assertTrue("the import took ${elapsedMs}ms against ${allowedMs}ms", elapsedMs < allowedMs)
        }

    @Test
    fun `deleting the oldest session stays within its budget at the target scale`(): Unit =
        runBlocking {
            val history = seedHistory(TARGET_SCALE)
            assertSeeded(TARGET_SCALE)
            val sessions = SessionRepositoryImpl(db, SessionMapper(), SessionExerciseMapper(), WorkoutSetMapper())
            val detect = PrDetectionUseCase(
                sessionRepository = sessions,
                exerciseRepository = ExerciseRepositoryImpl(
                    exerciseDao = db.exerciseDao(),
                    muscleGroupDao = db.muscleGroupDao(),
                    exerciseMapper = ExerciseMapper(),
                    tagMapper = TagMapper(),
                    muscleGroupLinkMapper = MuscleGroupLinkMapper(),
                ),
                personalRecordRepository = PersonalRecordRepositoryImpl(
                    db.personalRecordDao(),
                    PersonalRecordMapper(),
                ),
                userPreferencesRepository = FakeUserPreferencesRepository(),
            )
            val deleteSession = DeleteSessionUseCase(
                sessionRepository = sessions,
                deletions = SessionDeletionRepositoryImpl(db),
                detectPersonalRecords = detect,
                healthConnectSync = null,
            )
            db.openHelper.writableDatabase.execSQL("DELETE FROM personal_record")
            detect(history.sessionIds.first())
            warmUp()

            val slowdownBefore = machineSlowdown()
            val elapsedMs = measureTime { deleteSession(history.sessionIds.first()).getOrThrow() }.inWholeMilliseconds
            val allowedMs = (DELETE_OLDEST_BUDGET_MS * maxOf(slowdownBefore, machineSlowdown())).toLong()
            println(
                "[benchmark] delete of the oldest session: ${elapsedMs}ms (budget ${allowedMs}ms on this machine now)",
            )

            assertEquals(
                TARGET_SCALE.sessionCount - 1,
                history.sessionIds.count { sessions.getById(it).first() != null },
            )
            assertTrue(db.personalRecordDao().count() > 0)
            assertTrue("the delete took ${elapsedMs}ms against ${allowedMs}ms", elapsedMs < allowedMs)
        }

    /** The session recap's records and the session list's badges. */
    private suspend fun assertSessionRecordQueriesFast(sessionId: Long) {
        assertUnder("getBySession", STRESS_BUDGET_MS) {
            db.personalRecordDao().getBySession(sessionId).first()
        }
        assertUnder("observeSessionIdsWithRecords", STRESS_BUDGET_MS) {
            db.personalRecordDao().observeSessionIdsWithRecords().first()
        }
    }

    /**
     * The Health Connect sync's reads of one session's sets: its completed sets with their exercises, for the segments,
     * when sets are shared, and its cardio sets, once per write of a finished session.
     */
    private suspend fun assertHealthConnectSyncQueriesFast(sessionId: Long) {
        assertUnder("getPerformedSetsOfSession", STRESS_BUDGET_MS) {
            db.workoutSetDao().getPerformedSetsOfSession(sessionId)
        }
        assertUnder("getCardioSetsOfSession", STRESS_BUDGET_MS) {
            db.workoutSetDao().getCardioSetsOfSession(sessionId)
        }
    }

    /**
     * The Health Connect queries: the import's comparison set, a month of sessions by start; the discipline and
     * activity of what was done in a session, which the sync reads one session at a time; and the body import's
     * comparison set, a month of body measurements by when they were taken.
     */
    private suspend fun assertHealthConnectImportQueriesFast() {
        val month = WorkoutHistoryFixture.sessionCreatedAt(30)
        val monthOfSessions = db.workoutSessionDao().getFinishedStartedBetween(0, month).map { it.id }
        assertUnder("getFinishedStartedBetween over a one-month range", STRESS_BUDGET_MS) {
            db.workoutSessionDao().getFinishedStartedBetween(0, month)
        }
        assertUnder("getPerformedExercises over a month of sessions", STRESS_BUDGET_MS) {
            db.workoutSessionDao().getPerformedExercises(monthOfSessions)
        }

        seedBodyMeasurements(STRESS_SCALE.sessionCount)
        assertUnder("getMeasuredBetween over a one-month range", STRESS_BUDGET_MS) {
            db.bodyMeasurementDao().getMeasuredBetween(0, 30 * DAY_MILLIS)
        }
    }

    /**
     * Sharing past data with Health Connect: the counts the screen shows for its three ranges when the user opens the
     * dialog — "everything" reads the whole history — and a page of the newest sessions and weigh-ins, the first and
     * the one deepest into the history, which the job reads once a batch.
     */
    private suspend fun assertHealthConnectBackfillQueriesFast() {
        val sessions = db.workoutSessionDao()
        assertUnder("countToShare over the whole history", STRESS_BUDGET_MS) { sessions.countToShare(0L) }
        assertUnder("countToShare over a one-month range", STRESS_BUDGET_MS) {
            sessions.countToShare(WorkoutHistoryFixture.sessionCreatedAt(STRESS_SCALE.sessionCount - 30))
        }
        assertUnder("getToShare first page", STRESS_BUDGET_MS) {
            sessions.getToShare(0L, includeFromFiles = true, Long.MAX_VALUE, Long.MAX_VALUE, limit = 25)
        }
        val oldest = WorkoutHistoryFixture.sessionCreatedAt(25)
        assertUnder("getToShare last page", STRESS_BUDGET_MS) {
            sessions.getToShare(0L, includeFromFiles = false, oldest, Long.MAX_VALUE, limit = 25)
        }
        val measurements = db.bodyMeasurementDao()
        assertUnder("body countToShare over the whole history", STRESS_BUDGET_MS) { measurements.countToShare(0L) }
        assertUnder("body getToShare first page", STRESS_BUDGET_MS) {
            measurements.getToShare(
                0L,
                withWeight = true,
                withBodyFat = true,
                Long.MAX_VALUE,
                Long.MAX_VALUE,
                limit = 25,
            )
        }
    }

    /** One weigh-in a day for as many days as the history has sessions. */
    private fun seedBodyMeasurements(count: Int) {
        val sql = db.openHelper.writableDatabase
        sql.beginTransaction()
        try {
            for (i in 1..count) {
                sql.execSQL(
                    "INSERT INTO body_measurement (id, weight, created_at, updated_at) VALUES (?, ?, ?, ?)",
                    arrayOf<Any>(i, 80_000_000L, i * DAY_MILLIS, i * DAY_MILLIS),
                )
            }
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
        assertEquals(count, countRows("body_measurement"))
    }

    /** One untimed query and one untimed page first. */
    private suspend fun warmUp() {
        db.workoutSessionDao().getActive().first()
        TestPager(PagingConfig(pageSize = PAGE_SIZE), db.workoutSessionDao().getAllPaginated()).refresh()
    }

    /**
     * One drop per session, the most the roll can hand out, every [EGG_EVERY]th of them an egg and every other egg
     * hatched.
     */
    private fun seedInventory(sessionCount: Int) {
        val sql = db.openHelper.writableDatabase
        sql.beginTransaction()
        try {
            for (i in 1..sessionCount) {
                val isEgg = i % EGG_EVERY == 0
                sql.execSQL(
                    "INSERT INTO collected_item (id, collectible_id, source, acquired_at) VALUES (?, ?, ?, ?)",
                    arrayOf<Any>(i, if (isEgg) EGG_ID else "chalk_block", "session_finished", i * DAY_MILLIS),
                )
                if (isEgg && i % (2 * EGG_EVERY) == 0) {
                    sql.execSQL(
                        "INSERT INTO pet (species_id, hatched_from_item_id, hatched_at, xp, strength, endurance, " +
                            "mobility, is_active) VALUES ('iron_cub', ?, ?, 0, 0, 0, 0, 0)",
                        arrayOf<Any>(i, i * DAY_MILLIS),
                    )
                }
            }
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
        assertEquals(sessionCount, countRows("collected_item"))
    }

    /** Two food drops per session on top of [seedInventory]'s, cycling through every food, and every other one eaten. */
    private fun seedFood(sessionCount: Int) {
        val sql = db.openHelper.writableDatabase
        val foods = Collectibles.FOOD.map { it.id }
        sql.beginTransaction()
        try {
            for (i in 1..2 * sessionCount) {
                val id = sessionCount + i
                sql.execSQL(
                    "INSERT INTO collected_item (id, collectible_id, source, acquired_at) VALUES (?, ?, ?, ?)",
                    arrayOf<Any>(id, foods[i % foods.size], "session_finished", (i / 2) * DAY_MILLIS),
                )
                if (i % 2 == 0) {
                    sql.execSQL(
                        "INSERT INTO pet_feed (collected_item_id, pet_id, fed_at) VALUES (?, NULL, ?)",
                        arrayOf<Any>(id, (i / 2) * DAY_MILLIS),
                    )
                }
            }
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
        assertEquals(3 * sessionCount, countRows("collected_item"))
    }

    /** Guards the guard: a fixture that silently seeded less would pass anything. */
    private fun assertSeeded(spec: HistorySpec) {
        assertEquals(spec.sessionExerciseCount, countRows("session_exercise"))
        assertEquals(spec.setCount, countRows("workout_set"))
    }

    private suspend fun assertUnder(
        label: String,
        budgetMs: Long,
        block: suspend () -> Unit,
    ) {
        val misses = mutableListOf<String>()
        repeat(MAX_ATTEMPTS) {
            val allowedMs = (budgetMs * machineSlowdown()).toLong()
            val elapsedMs = measureTime { block() }.inWholeMilliseconds
            println("[benchmark] $label: ${elapsedMs}ms (budget ${budgetMs}ms, ${allowedMs}ms on this machine now)")
            if (elapsedMs < allowedMs) return
            misses += "${elapsedMs}ms against ${allowedMs}ms"
        }
        fail("$label stayed over its ${budgetMs}ms budget at this scale, scaled to this machine: $misses")
    }

    /** How many times slower than the budgets' reference this machine is running right now. */
    private fun machineSlowdown(): Double {
        val calibrationMs = measureTime {
            db.query(CALIBRATION_SQL, emptyArray()).use { it.moveToFirst() }
        }.inWholeMilliseconds
        return maxOf(1.0, calibrationMs / CALIBRATION_REFERENCE_MS)
    }
}
