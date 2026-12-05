package com.titan.core.data.repository

import com.titan.core.data.db.InMemoryUserPreferencesRepository
import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.exercise
import com.titan.core.data.db.session
import com.titan.core.data.db.sessionExercise
import com.titan.core.data.db.workoutSet
import com.titan.core.data.mapper.ExerciseMapper
import com.titan.core.data.mapper.MuscleGroupLinkMapper
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.TagMapper
import com.titan.core.data.mapper.WorkoutSetMapper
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
 * The delete of a finished session over the real schema: what the row's foreign keys take with
 * it, what they leave, the record ids an imported session leaves behind, and records derived
 * again by SQL rather than by a fake's rules.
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
                tagMapper = TagMapper(),
                muscleGroupLinkMapper = MuscleGroupLinkMapper(),
            ),
            personalRecordRepository = PersonalRecordRepositoryImpl(db.personalRecordDao(), PersonalRecordMapper()),
            userPreferencesRepository = InMemoryUserPreferencesRepository(),
        )
    }

    private val healthConnectDeletes = mutableListOf<Pair<Long, Long>>()

    private val deleteSession by lazy {
        DeleteSessionUseCase(
            sessionRepository = sessions,
            deletions = deletions,
            detectPersonalRecords = detect,
            healthConnectSync = object : HealthConnectSyncScheduler {
                override fun requestSync(sessionId: Long) = error("a delete never asks for a write")

                override fun requestDelete(
                    sessionId: Long,
                    startedAt: Long,
                ) {
                    healthConnectDeletes += sessionId to startedAt
                }
            },
        )
    }

    private val healthConnectSessions by lazy {
        HealthConnectSessionRepositoryImpl(db.workoutSessionDao(), db.deletedHealthConnectSessionDao(), SessionMapper())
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

            // What a history without the deleted session would hold.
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
            // A restore can bring back a session and the deletion of its record both.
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
            db.workoutSessionDao().insert(session(isInProgress = true, createdAt = 10_000L))

            assertEquals(
                listOf(first, second, sameFinishLaterStart),
                deletions.getFinishedWithExercisesFrom(setOf(bench, squat), finishedAt = 8_000L),
            )
            assertEquals(listOf(first, second), deletions.getFinishedWithExercisesFrom(setOf(bench), 8_000L))
        }

    @Test
    fun `forgetting is bounded by the finish and by the exercises`() =
        runBlocking {
            val before = finishedSession(500L, 600L, bench to 80_000_000L)
            val after = finishedSession(1_000L, 2_000L, bench to 100_000_000L, squat to 140_000_000L)
            detect(before)
            detect(after)
            val squatRecords = countRowsWhere("personal_record", "exercise_id = $squat")

            val forgotten = deletions.forgetRecords(setOf(bench), finishedAt = 2_000L)

            assertTrue(forgotten > 0)
            assertEquals(listOf(80_000_000L), maxWeights(bench))
            assertEquals(squatRecords, countRowsWhere("personal_record", "exercise_id = $squat"))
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
