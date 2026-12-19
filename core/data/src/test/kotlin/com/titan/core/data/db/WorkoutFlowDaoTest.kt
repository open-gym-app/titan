package com.titan.core.data.db

import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.testing.TestPager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers the workout_session -> session_exercise -> workout_set -> personal_record chain: ordering, filtered joins,
 * pagination, and the foreign-key delete rules declared on the entities (CASCADE / RESTRICT / SET_NULL).
 */
class WorkoutFlowDaoTest : RoomTestBase() {

    @Test
    fun `a session keeps its name, and an unnamed one stays null`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            val named = dao.insert(session(name = "Push Day - Upper", createdAt = 200))
            val unnamed = dao.insert(session(createdAt = 100))

            assertEquals("Push Day - Upper", dao.getById(named).first()?.name)
            assertNull(requireNotNull(dao.getById(unnamed).first()).name)
        }

    @Test
    fun `countFinishedBy counts only sessions that were closed out`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            dao.insert(session(isInProgress = false, completedAt = 100))
            dao.insert(session(isInProgress = false, completedAt = 200))
            dao.insert(session(isInProgress = true))
            dao.insert(session(isInProgress = false, completedAt = null))

            assertEquals(2, dao.countFinishedBy(Long.MAX_VALUE))
        }

    @Test
    fun `countFinishedBy leaves out sessions imported from Health Connect`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            dao.insert(session(isInProgress = false, completedAt = 100))
            dao.insert(session(isInProgress = false, completedAt = 200, healthConnectId = "run-1"))

            assertEquals(1, dao.countFinishedBy(Long.MAX_VALUE))
        }

    @Test
    fun `countFinishedBy leaves out what finished after the moment, and keeps what finished at it`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            dao.insert(session(isInProgress = false, completedAt = 100))
            dao.insert(session(isInProgress = false, completedAt = 200))
            dao.insert(session(isInProgress = false, completedAt = 300))

            assertEquals(0, dao.countFinishedBy(99))
            assertEquals(2, dao.countFinishedBy(200))
        }

    @Test
    fun `countFinishedBy is zero on a fresh install`() =
        runBlocking {
            assertEquals(0, db.workoutSessionDao().countFinishedBy(Long.MAX_VALUE))
        }

    @Test
    fun `session pagination pages through newest-first`() =
        runBlocking {
            val dao = db.workoutSessionDao()
            (1..5).forEach { dao.insert(session(createdAt = it.toLong())) }
            val pager = TestPager(
                PagingConfig(pageSize = 2, initialLoadSize = 2),
                dao.getAllPaginated(),
            )

            val first = pager.refresh() as PagingSource.LoadResult.Page
            assertEquals(listOf(5L, 4L), first.data.map { it.createdAt })
            val second = pager.append() as PagingSource.LoadResult.Page
            assertEquals(listOf(3L, 2L), second.data.map { it.createdAt })
        }

    @Test
    fun `duplicate position within a session is rejected`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            val dao = db.sessionExerciseDao()
            dao.insert(sessionExercise(sessionId, exerciseId, position = 0))
            val threw = runCatching {
                dao.insert(sessionExercise(sessionId, exerciseId, position = 0))
            }.isFailure
            assertTrue("unique(session_id, position) should be enforced", threw)
        }

    @Test
    fun `a whole layout can be reversed, groups and all`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            val dao = db.sessionExerciseDao()
            dao.insert(sessionExercise(sessionId, exerciseId, position = 0))
            dao.insert(sessionExercise(sessionId, exerciseId, position = 1, supersetGroup = 0))
            dao.insert(sessionExercise(sessionId, exerciseId, position = 2, supersetGroup = 0))
            val stored = dao.getBySession(sessionId).first()

            dao.rewriteLayout(
                stored.reversed().mapIndexed { index, row ->
                    row.copy(position = index, supersetGroup = if (index < 2) 0 else null)
                },
            )

            val reordered = dao.getBySession(sessionId).first()
            assertEquals(listOf(stored[2].id, stored[1].id, stored[0].id), reordered.map { it.id })
            assertEquals(listOf(0, 0, null), reordered.map { it.supersetGroup })
        }

    @Test
    fun `a row the reorder did not touch keeps the timestamp it had`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            val dao = db.sessionExerciseDao()
            dao.insert(sessionExercise(sessionId, exerciseId, position = 0))
            dao.insert(sessionExercise(sessionId, exerciseId, position = 1))
            dao.insert(sessionExercise(sessionId, exerciseId, position = 2))
            val stored = dao.getBySession(sessionId).first()

            dao.rewriteLayout(
                listOf(
                    stored[0].copy(position = 1, updatedAt = 500),
                    stored[1].copy(position = 0, updatedAt = 500),
                ),
            )

            assertEquals(
                listOf(500L, 500L, 0L),
                dao.getBySession(sessionId).first().map { it.updatedAt },
            )
        }

    @Test
    fun `a superset grouping survives the round trip, and a standalone exercise stays null`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            val dao = db.sessionExerciseDao()
            dao.insert(sessionExercise(sessionId, exerciseId, position = 0))
            dao.insert(sessionExercise(sessionId, exerciseId, position = 1, supersetGroup = 0))
            dao.insert(sessionExercise(sessionId, exerciseId, position = 2, supersetGroup = 0))

            assertEquals(
                listOf(null, 0, 0),
                dao.getBySession(sessionId).first().map { it.supersetGroup },
            )
        }

    @Test
    fun `deleting an exercise referenced by a session is restricted`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            db.sessionExerciseDao().insert(sessionExercise(sessionId, exerciseId, position = 0))
            val threw = runCatching { db.exerciseDao().delete(exerciseId) }.isFailure
            assertTrue("FK RESTRICT should block deleting an in-use exercise", threw)
        }

    @Test
    fun `deleting a template nulls the referencing session's template_id`() =
        runBlocking {
            val templateId = db.workoutTemplateDao().insert(template())
            val sessionId = db.workoutSessionDao().insert(session(templateId = templateId))
            db.workoutTemplateDao().delete(templateId)
            assertNull(requireNotNull(db.workoutSessionDao().getById(sessionId).first()).templateId)
        }

    @Test
    fun `history join returns only completed sets for the exercise newest-first`() =
        runBlocking {
            val (exerciseId, sessionExerciseId) = seedSessionExercise()
            val dao = db.workoutSetDao()
            dao.insert(workoutSet(sessionExerciseId, setNumber = 1, isCompleted = true, completedAt = 100))
            dao.insert(workoutSet(sessionExerciseId, setNumber = 2, isCompleted = false, completedAt = 200))
            dao.insert(workoutSet(sessionExerciseId, setNumber = 3, isCompleted = true, completedAt = 300))

            val history = dao.getHistoryByExercise(exerciseId).first()
            assertEquals(listOf(300L, 100L), history.map { it.completedAt })
        }

    @Test
    fun `history pagination filters and orders like the flow variant`() =
        runBlocking {
            val (exerciseId, sessionExerciseId) = seedSessionExercise()
            val dao = db.workoutSetDao()
            dao.insert(workoutSet(sessionExerciseId, setNumber = 1, isCompleted = true, completedAt = 10))
            dao.insert(workoutSet(sessionExerciseId, setNumber = 2, isCompleted = false, completedAt = 20))
            dao.insert(workoutSet(sessionExerciseId, setNumber = 3, isCompleted = true, completedAt = 30))

            val pager = TestPager(PagingConfig(pageSize = 10), dao.getHistoryByExercisePaginated(exerciseId))
            val page = pager.refresh() as PagingSource.LoadResult.Page
            assertEquals(listOf(30L, 10L), page.data.map { it.completedAt })
        }

    @Test
    fun `record pagination filters and orders like the flow variant`() =
        runBlocking {
            val (exerciseId, sessionExerciseId) = seedSessionExercise()
            val setId = db.workoutSetDao().insert(workoutSet(sessionExerciseId, setNumber = 1))
            val dao = db.personalRecordDao()
            dao.insert(personalRecord(exerciseId, setId, achievedAt = 100))
            dao.insert(personalRecord(exerciseId, setId, achievedAt = 300))
            dao.insert(personalRecord(exerciseId, setId, achievedAt = 200))

            val pager = TestPager(PagingConfig(pageSize = 10), dao.getByExercisePaginated(exerciseId))
            val page = pager.refresh() as PagingSource.LoadResult.Page
            assertEquals(listOf(300L, 200L, 100L), page.data.map { it.achievedAt })
        }

    @Test
    fun `insertIfBetter serializes concurrent calls so only one write survives`() =
        runBlocking {
            val (exerciseId, sessionExerciseId) = seedSessionExercise()
            val setId = db.workoutSetDao().insert(workoutSet(sessionExerciseId, setNumber = 1))
            val dao = db.personalRecordDao()

            coroutineScope {
                repeat(20) { attempt ->
                    launch(Dispatchers.IO) {
                        dao.insertIfBetter(
                            exerciseId = exerciseId,
                            prType = "MAX_WEIGHT",
                            record = weightRecord(exerciseId, setId, achievedAt = attempt.toLong(), weight = 1L),
                        ) { current -> current == null }
                    }
                }
            }

            assertEquals(1, dao.getByExercise(exerciseId).first().size)
        }

    private fun weightRecord(
        exerciseId: Long,
        setId: Long,
        achievedAt: Long,
        weight: Long,
    ) = personalRecord(exerciseId, setId, prType = "MAX_WEIGHT", achievedAt = achievedAt).copy(weight = weight)

    @Test
    fun `deleting the source set cascades to its personal records`() =
        runBlocking {
            val (exerciseId, sessionExerciseId) = seedSessionExercise()
            val setId = db.workoutSetDao().insert(workoutSet(sessionExerciseId, setNumber = 1))
            db.personalRecordDao().insert(personalRecord(exerciseId, setId))
            db.workoutSetDao().delete(setId)
            assertTrue(db.personalRecordDao().getByExercise(exerciseId).first().isEmpty())
        }

    /** Inserts an exercise + session + session_exercise, returning (exerciseId, sessionExerciseId). */
    private fun seedSessionExercise(): Pair<Long, Long> =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            val sessionExerciseId = db.sessionExerciseDao().insert(
                sessionExercise(sessionId, exerciseId, position = 0),
            )
            exerciseId to sessionExerciseId
        }
}
