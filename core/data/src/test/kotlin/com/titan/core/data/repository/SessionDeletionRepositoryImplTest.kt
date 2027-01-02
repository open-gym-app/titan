package com.titan.core.data.repository

import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.exercise
import com.titan.core.data.db.session
import com.titan.core.data.db.sessionExercise
import com.titan.core.data.db.workoutSet
import com.titan.core.data.mapper.ExerciseMapper
import com.titan.core.data.mapper.MuscleGroupLinkMapper
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.unused
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.PrType
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The delete of a finished session over the real schema: what the row's foreign keys take with it, what they leave, the
 * record ids an imported session leaves behind, and records derived again by SQL.
 */
class SessionDeletionRepositoryImplTest : RoomTestBase() {

    private val deletions by lazy { SessionDeletionRepositoryImpl(db) }

    private val sessions by lazy {
        SessionRepositoryImpl(
            database = db,
            sessionMapper = SessionMapper(),
            sessionExerciseMapper = SessionExerciseMapper(),
            setMapper = WorkoutSetMapper(),
        )
    }

    private val detect by lazy {
        PrDetectionUseCase(
            sessionRepository = sessions,
            exerciseRepository = ExerciseRepositoryImpl(
                exerciseDao = db.exerciseDao(),
                muscleGroupDao = db.muscleGroupDao(),
                exerciseMapper = ExerciseMapper(),
                muscleGroupLinkMapper = MuscleGroupLinkMapper(),
            ),
            personalRecordRepository = PersonalRecordRepositoryImpl(db.personalRecordDao(), PersonalRecordMapper()),
            userPreferencesRepository = FakeUserPreferencesRepository(),
        )
    }

    private val healthConnectDeletes = mutableListOf<Pair<Long, Long>>()

    private val deleteSession by lazy {
        DeleteSessionUseCase(
            sessionRepository = sessions,
            deletions = deletions,
            detectPersonalRecords = detect,
            healthConnectSync = object : HealthConnectSyncScheduler by unused() {

                override fun requestDelete(
                    sessionId: Long,
                    startedAt: Long,
                    finishedAt: Long,
                ) {
                    healthConnectDeletes += sessionId to startedAt
                }
            },
        )
    }

    private val healthConnectSessions by lazy {
        HealthConnectSessionRepositoryImpl(
            db.workoutSessionDao(),
            db.workoutSetDao(),
            db.deletedHealthConnectSessionDao(),
            SessionMapper(),
            WorkoutSetMapper(),
        )
    }

    private val bench by lazy { runBlocking { db.exerciseDao().insert(exercise(name = "Bench Press")) } }
    private val squat by lazy { runBlocking { db.exerciseDao().insert(exercise(name = "Back Squat")) } }

    /** A finished session with one set of five at each `exercise to weight`. */
    private suspend fun finishedSession(
        startedAt: Long,
        finishedAt: Long,
        vararg lifts: Pair<Long, Long>,
    ): Long {
        val id = db.workoutSessionDao().insert(
            session(isInProgress = false, createdAt = startedAt, lastActiveAt = finishedAt, completedAt = finishedAt),
        )
        lifts.forEachIndexed { position, (exerciseId, weight) ->
            val slot = db.sessionExerciseDao().insert(sessionExercise(id, exerciseId, position))
            db.workoutSetDao().insert(
                workoutSet(slot, setNumber = 1, completedAt = finishedAt, reps = 5, weight = weight),
            )
        }
        return id
    }

    private suspend fun maxWeights(exerciseId: Long): List<Long?> =
        db.personalRecordDao().getByExercise(exerciseId).first()
            .filter { it.prType == PrType.MAX_WEIGHT.name }
            .sortedBy { it.achievedAt }
            .map { it.weight }

    @Test
    fun `the row takes its sets, records and claims with it, and leaves its drops owned`() =
        runBlocking {
            val id = finishedSession(1_000L, 2_000L, bench to 100_000_000L)
            detect(id)
            db.sessionXpClaimDao().claim(id)
            db.sessionLootClaimDao().claim(id)
            db.sessionPetClaimDao().claim(id)
            val drop = db.collectedItemDao().insert(
                CollectedItemEntity(
                    collectibleId = "steel_shaker",
                    source = "session_finished",
                    acquiredAt = 2_000L,
                    sessionId = id,
                ),
            )

            deleteSession(id).getOrThrow()

            listOf(
                "workout_session",
                "session_exercise",
                "workout_set",
                "personal_record",
                "session_xp_claim",
                "session_loot_claim",
                "session_pet_claim",
            ).forEach { table -> assertEquals(table, 0, countRows(table)) }
            assertEquals(1, countRowsWhere("collected_item", "id = $drop AND session_id IS NULL"))
            assertEquals(listOf(id to 1_000L), healthConnectDeletes)
            assertEquals(0, countRows("deleted_health_connect_session"))
        }

    @Test
    fun `records are derived again over the sessions that finished after it`() =
        runBlocking {
            val earlier = finishedSession(500L, 600L, bench to 80_000_000L)
            val deleted = finishedSession(1_000L, 2_000L, bench to 100_000_000L, squat to 140_000_000L)
            val shortOfIt = finishedSession(3_000L, 4_000L, bench to 90_000_000L, squat to 150_000_000L)
            val unrelated = finishedSession(5_000L, 6_000L, squat to 160_000_000L)
            listOf(earlier, deleted, shortOfIt, unrelated).forEach { detect(it) }

            deleteSession(deleted).getOrThrow()

            assertEquals(listOf(80_000_000L, 90_000_000L), maxWeights(bench))
            assertEquals(listOf(150_000_000L, 160_000_000L), maxWeights(squat))
        }

    @Test
    fun `a failure part way leaves the session and its records as they were`() =
        runBlocking {
            val id = finishedSession(1_000L, 2_000L, bench to 100_000_000L)
            detect(id)

            val thrown = runCatching {
                deletions.atomically {
                    deletions.delete(sessions.getById(id).first()!!)
                    error("detection failed")
                }
            }.exceptionOrNull()

            assertEquals("detection failed", thrown?.message)
            assertEquals(1, countRows("workout_session"))
            assertEquals(listOf(100_000_000L), maxWeights(bench))
        }

    @Test
    fun `an imported session leaves its record id behind, which the import reads by start`() =
        runBlocking {
            val id = db.workoutSessionDao().insert(
                session(
                    isInProgress = false,
                    createdAt = 5_000L,
                    lastActiveAt = 6_000L,
                    completedAt = 6_000L,
                    healthConnectId = "run-1",
                    healthConnectActivity = "RUNNING",
                ),
            )

            deleteSession(id).getOrThrow()

            assertEquals(0, countRows("workout_session"))
            assertTrue("another app's record is not Titan's to delete", healthConnectDeletes.isEmpty())
            assertEquals(setOf("run-1"), healthConnectSessions.getDeletedImportIds(5_000L, 5_001L))
            assertEquals(emptySet<String>(), healthConnectSessions.getDeletedImportIds(0L, 5_000L))
            assertEquals(emptySet<String>(), healthConnectSessions.getDeletedImportIds(5_001L, Long.MAX_VALUE))
        }

    @Test
    fun `a record id already kept is kept once`() =
        runBlocking {
            repeat(2) {
                val id = db.workoutSessionDao().insert(
                    session(
                        isInProgress = false,
                        createdAt = 5_000L,
                        completedAt = 6_000L,
                        healthConnectId = "run-1",
                        healthConnectActivity = "RUNNING",
                    ),
                )
                deletions.delete(sessions.getById(id).first()!!)
            }

            assertEquals(1, countRows("deleted_health_connect_session"))
        }

    @Test
    fun `the later sessions come back in the order they finished, and only those holding the exercises`() =
        runBlocking {
            val second = finishedSession(1_000L, 9_000L, bench to 1L)
            val first = finishedSession(2_000L, 8_000L, bench to 1L, squat to 1L)
            val sameFinishLaterStart = finishedSession(3_000L, 9_000L, squat to 1L)
            finishedSession(4_000L, 7_999L, bench to 1L)
            finishedSession(5_000L, 9_500L)
            finishedSession(6_000L, 9_001L, bench to 1L)
            db.workoutSessionDao().insert(session(isInProgress = true, createdAt = 10_000L))

            assertEquals(
                listOf(first to bench, first to squat, second to bench, sameFinishLaterStart to squat),
                performedBetween(setOf(bench, squat)),
            )
            assertEquals(listOf(first to bench, second to bench), performedBetween(setOf(bench)))
        }

    @Test
    fun `the later sessions read the same whatever the slice, ties and repeated exercises included`() =
        runBlocking {
            listOf(8_000L, 8_100L, 8_100L, 8_100L, 8_200L, 9_000L).forEachIndexed { index, finishedAt ->
                finishedSession(1_000L + index, finishedAt, bench to 1L, squat to 2L, bench to 3L)
            }
            val whole = deletions.getPerformedBetween(setOf(bench, squat), 8_000L, 9_000L)

            assertEquals(
                List(6) { listOf(bench to 2, squat to 1) }.flatten(),
                whole.map { it.exerciseId to it.sets.size },
            )
            (1..7).forEach { sessionsPerRead ->
                val sliced = SessionDeletionRepositoryImpl(db, sessionsPerRead)
                    .getPerformedBetween(setOf(bench, squat), 8_000L, 9_000L)
                assertEquals("$sessionsPerRead sessions a read", whole, sliced)
            }
        }

    @Test
    fun `a replay forgets the stretch by finish and exercise, and holds the records after it aside`() =
        runBlocking {
            val before = finishedSession(500L, 600L, bench to 80_000_000L)
            val inRange = finishedSession(1_000L, 2_000L, bench to 100_000_000L, squat to 140_000_000L)
            val atTheEnd = finishedSession(3_000L, 4_000L, bench to 110_000_000L)
            val past = finishedSession(5_000L, 6_000L, bench to 120_000_000L)
            listOf(before, inRange, atTheEnd, past).forEach { detect(it) }
            val squatRecords = countRowsWhere("personal_record", "exercise_id = $squat")
            val pastRecords = db.sessionDeletionDao().getBySessionOnce(past)
            val seenByReplay = mutableListOf<List<Long?>>()

            deletions.replayRecords(setOf(bench), finishedFrom = 2_000L, finishedUntil = 4_000L) {
                seenByReplay += maxWeights(bench)
            }

            assertEquals(listOf(listOf(80_000_000L)), seenByReplay)
            assertEquals(listOf(80_000_000L, 120_000_000L), maxWeights(bench))
            assertEquals(pastRecords, db.sessionDeletionDao().getBySessionOnce(past))
            assertEquals(squatRecords, countRowsWhere("personal_record", "exercise_id = $squat"))
        }

    @Test
    fun `a session's kinds of record are read by exercise, and the next record of a kind by finish`() =
        runBlocking {
            val first = finishedSession(500L, 600L, bench to 80_000_000L)
            val heavier = finishedSession(1_000L, 2_000L, bench to 100_000_000L, squat to 140_000_000L)
            val heavierStill = finishedSession(3_000L, 4_000L, bench to 110_000_000L)
            listOf(first, heavier, heavierStill).forEach { detect(it) }

            val strength = setOf(PrType.MAX_WEIGHT, PrType.MAX_VOLUME, PrType.ESTIMATED_1RM)
            assertEquals(
                mapOf(bench to strength, squat to strength + PrType.MAX_REPS),
                deletions.getRecordTypes(heavier),
            )
            assertEquals(4_000L, deletions.getNextRecordFinish(bench, PrType.MAX_WEIGHT, after = 2_000L))
            assertEquals(2_000L, deletions.getNextRecordFinish(bench, PrType.MAX_WEIGHT, after = 600L))
            assertEquals(null, deletions.getNextRecordFinish(bench, PrType.MAX_REPS, after = 600L))
            assertEquals(null, deletions.getNextRecordFinish(squat, PrType.MAX_WEIGHT, after = 2_000L))
        }

    @Test
    fun `records are derived again only up to the record that beat the deleted one`() =
        runBlocking {
            val first = finishedSession(500L, 600L, bench to 50_000_000L)
            val deleted = finishedSession(1_000L, 2_000L, bench to 100_000_000L)
            val shortOfIt = finishedSession(3_000L, 4_000L, bench to 90_000_000L)
            val beatIt = finishedSession(5_000L, 6_000L, bench to 110_000_000L)
            val afterThat = finishedSession(7_000L, 8_000L, bench to 120_000_000L)
            listOf(first, deleted, shortOfIt, beatIt, afterThat).forEach { detect(it) }
            val untouched = db.sessionDeletionDao().getBySessionOnce(afterThat)

            deleteSession(deleted).getOrThrow()

            assertEquals(listOf(50_000_000L, 90_000_000L, 110_000_000L, 120_000_000L), maxWeights(bench))
            assertEquals(untouched, db.sessionDeletionDao().getBySessionOnce(afterThat))
        }

    @Test
    fun `a later record below the deleted one does not end what is derived again`() =
        runBlocking {
            val first = finishedSession(500L, 600L, bench to 50_000_000L)
            val deleted = finishedSession(1_000L, 2_000L, bench to 110_000_000L)
            val below = finishedSession(3_000L, 4_000L, bench to 100_000_000L)
            val rejected = finishedSession(5_000L, 6_000L, bench to 108_000_000L)
            listOf(first, deleted, below, rejected).forEach { detect(it) }
            val belowSet = db.query(
                "SELECT ws.id FROM workout_set ws JOIN session_exercise se ON se.id = ws.session_exercise_id " +
                    "WHERE se.session_id = $below",
                emptyArray(),
            ).use {
                it.moveToFirst()
                it.getLong(0)
            }
            val row = PersonalRecordEntity(
                exerciseId = bench,
                workoutSetId = belowSet,
                prType = "",
                achievedAt = 4_000L,
            )
            listOf(
                row.copy(prType = PrType.MAX_WEIGHT.name, weight = 100_000_000L),
                row.copy(prType = PrType.MAX_VOLUME.name, weight = 500_000_000L),
                row.copy(prType = PrType.ESTIMATED_1RM.name, estimated1Rm = 112_000_000L),
            ).forEach { db.personalRecordDao().insert(it) }

            deleteSession(deleted).getOrThrow()

            assertEquals(listOf(50_000_000L, 100_000_000L, 108_000_000L), maxWeights(bench))
        }

    @Test
    fun `a session derived again is compared with the records derived just before it`() =
        runBlocking {
            val deleted = finishedSession(1_000L, 2_000L, bench to 100_000_000L)
            val next = finishedSession(3_000L, 4_000L, bench to 90_000_000L)
            val lighter = finishedSession(5_000L, 6_000L, bench to 80_000_000L)
            val equal = finishedSession(7_000L, 8_000L, bench to 90_000_000L)
            val heavier = finishedSession(9_000L, 10_000L, bench to 95_000_000L)
            listOf(deleted, next, lighter, equal, heavier).forEach { detect(it) }

            deleteSession(deleted).getOrThrow()

            assertEquals(listOf(90_000_000L, 95_000_000L), maxWeights(bench))
        }

    /** The session and exercise of each entry read for sessions finished in `[8000, 9000]`. */
    private suspend fun performedBetween(exerciseIds: Set<Long>): List<Pair<Long, Long>> =
        deletions.getPerformedBetween(exerciseIds, 8_000L, 9_000L).map { performed ->
            val sessionId = db.query(
                "SELECT se.session_id FROM workout_set ws JOIN session_exercise se ON se.id = ws.session_exercise_id " +
                    "WHERE ws.id = ${performed.sets.first().id}",
                emptyArray(),
            ).use {
                it.moveToFirst()
                it.getLong(0)
            }
            sessionId to performed.exerciseId
        }

    private fun countRowsWhere(
        table: String,
        where: String,
    ): Int =
        db.query("SELECT COUNT(*) FROM $table WHERE $where", emptyArray()).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }
}
