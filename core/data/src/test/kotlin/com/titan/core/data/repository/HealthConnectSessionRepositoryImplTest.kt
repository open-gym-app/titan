package com.titan.core.data.repository

import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.exercise
import com.titan.core.data.db.session
import com.titan.core.data.db.sessionExercise
import com.titan.core.data.db.workoutSet
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionsToShare
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthConnectSessionRepositoryImplTest : RoomTestBase() {

    private val repository by lazy {
        HealthConnectSessionRepositoryImpl(
            db.workoutSessionDao(),
            db.workoutSetDao(),
            db.deletedHealthConnectSessionDao(),
            SessionMapper(),
            WorkoutSetMapper(),
        )
    }

    private val sessionDao by lazy { db.workoutSessionDao() }

    /** A finished session with one exercise per discipline, each with a set [completed] or not. */
    private suspend fun finishedSession(
        createdAt: Long = 1_000L,
        vararg exercises: Pair<String?, Boolean>,
    ): Long =
        finishedSessionOf(
            createdAt,
            exercises.map { (discipline, completed) -> Triple(discipline, null, completed) },
        )

    /** A finished session with one exercise per (discipline, activity, completed) triple. */
    private suspend fun finishedSessionOf(
        createdAt: Long,
        exercises: List<Triple<String?, String?, Boolean>>,
    ): Long {
        val sessionId = sessionDao.insert(
            session(
                isInProgress = false,
                createdAt = createdAt,
                lastActiveAt = createdAt + 10,
                completedAt = createdAt + 10,
            ),
        )
        exercises.forEachIndexed { position, (discipline, activity, completed) ->
            val exerciseId = db.exerciseDao().insert(
                exercise(name = "Exercise $sessionId-$position", discipline = discipline, workoutActivity = activity),
            )
            val slot = db.sessionExerciseDao().insert(sessionExercise(sessionId, exerciseId, position))
            db.workoutSetDao().insert(workoutSet(slot, setNumber = 1, isCompleted = completed))
        }
        return sessionId
    }

    private fun imported(
        id: String,
        startedAt: Long = 5_000L,
        activity: WorkoutActivity = WorkoutActivity.RUNNING,
    ) = WorkoutSession(
        name = "Morning run",
        createdAt = startedAt,
        completedAt = startedAt + 1_800_000L,
        lastActiveAt = startedAt + 1_800_000L,
        isInProgress = false,
        updatedAt = startedAt + 1_800_000L,
        healthConnectId = id,
        healthConnectActivity = activity,
    )

    @Test
    fun `a session's cardio sets are its completed ones holding a distance, a climb or steps`() =
        runBlocking {
            val sessionId = finishedSession(1_000L)
            val other = finishedSession(2_000L)
            val run = db.exerciseDao().insert(exercise(name = "Treadmill run", discipline = "CARDIO"))
            val slot = db.sessionExerciseDao().insert(sessionExercise(sessionId, run, 0))
            val otherSlot = db.sessionExerciseDao().insert(sessionExercise(other, run, 0))
            val cardio = workoutSet(slot, setNumber = 1, completedAt = 1_500L)
            val ids = listOf(
                cardio.copy(duration = 1_500L, distance = 500_000L),
                cardio.copy(setNumber = 2, elevationGain = 4_200L),
                cardio.copy(setNumber = 3, steps = 6_100),
                // Neither a set with no figure, nor one left unticked, nor another session's.
                cardio.copy(setNumber = 4, duration = 600L),
                cardio.copy(setNumber = 5, distance = 100_000L, isCompleted = false),
                workoutSet(otherSlot, setNumber = 1).copy(distance = 100_000L),
            ).map { db.workoutSetDao().insert(it) }

            val sets = repository.getCardioSets(sessionId)

            assertEquals(ids.take(3), sets.map { it.id })
            assertEquals(1_500L, sets.first().duration)
            assertEquals(500_000L, sets.first().distance)
            assertTrue(repository.getCardioSets(sessionId = 999L).isEmpty())

            // Every completed set of the session, with its exercise, for its segment.
            val performed = repository.getPerformedSets(sessionId)
            assertEquals(ids.take(4), performed.map { it.set.id })
            assertEquals("Treadmill run", performed.first().exerciseName)
            assertEquals(Discipline.CARDIO, performed.first().discipline)
            assertEquals(slot, performed.first().set.sessionExerciseId)
        }

    @Test
    fun `a finished session comes back with the disciplines of what was done in it`() =
        runBlocking {
            val id = finishedSession(1_000L, "POWERLIFTING" to true, "OLYMPIC_WEIGHTLIFTING" to true)

            val finished = repository.getFinished(id)!!

            assertEquals(
                listOf(Discipline.POWERLIFTING, Discipline.OLYMPIC_WEIGHTLIFTING),
                finished.exercises.map(ExerciseActivity::discipline),
            )
            assertEquals(WorkoutActivity.WEIGHTLIFTING, finished.activity)
        }

    @Test
    fun `a session of treadmill runs comes back as a run, from the activity on the exercise row`() =
        runBlocking {
            val id = finishedSessionOf(
                1_000L,
                listOf(Triple("CARDIO", "RUNNING", true), Triple("CARDIO", "RUNNING", true)),
            )

            val finished = repository.getFinished(id)!!

            assertEquals(List(2) { ExerciseActivity(Discipline.CARDIO, WorkoutActivity.RUNNING) }, finished.exercises)
            assertEquals(WorkoutActivity.RUNNING, finished.activity)
        }

    @Test
    fun `an activity this build does not know reads back as none`() =
        runBlocking {
            val id = finishedSessionOf(1_000L, listOf(Triple("CARDIO", "PADDLEBOARDING", true)))

            assertEquals(listOf(ExerciseActivity(Discipline.CARDIO, null)), repository.getFinished(id)!!.exercises)
        }

    @Test
    fun `an exercise with no completed set is not part of what the session was`() =
        runBlocking {
            // Planned and skipped: the stretch at the end nobody did does not make this a mixed
            // session.
            val id = finishedSession(1_000L, "STRETCHING" to true, "CARDIO" to false)

            assertEquals(listOf(ExerciseActivity(Discipline.STRETCHING, null)), repository.getFinished(id)!!.exercises)
        }

    @Test
    fun `an exercise with no discipline reads back as null`() =
        runBlocking {
            val id = finishedSession(1_000L, null to true)

            assertEquals(listOf(ExerciseActivity(null, null)), repository.getFinished(id)!!.exercises)
        }

    @Test
    fun `a session still in progress is not finished`() =
        runBlocking {
            val id = sessionDao.insert(session(isInProgress = true, createdAt = 1_000L))

            assertNull(repository.getFinished(id))
        }

    @Test
    fun `an imported session keeps the activity Health Connect gave it`() =
        runBlocking {
            repository.insertImported(listOf(imported("run-1", activity = WorkoutActivity.HIKING)))

            val stored = repository.getFinishedStartedBetween(0, Long.MAX_VALUE).single()
            val finished = repository.getFinished(stored.id)!!

            assertEquals("run-1", stored.healthConnectId)
            assertEquals(WorkoutActivity.HIKING, stored.healthConnectActivity)
            assertEquals(WorkoutActivity.HIKING, finished.activity)
            assertEquals(emptyList<ExerciseActivity>(), finished.exercises)
        }

    @Test
    fun `the window is by start, half open, oldest first`() =
        runBlocking {
            val before = finishedSession(999L, "STRENGTH" to true)
            val first = finishedSession(1_000L, "STRENGTH" to true)
            val last = finishedSession(1_999L, "STRENGTH" to true)
            val after = finishedSession(2_000L, "STRENGTH" to true)
            sessionDao.insert(session(isInProgress = true, createdAt = 1_500L))

            val window = repository.getFinishedStartedBetween(1_000L, 2_000L).map { it.id }

            assertEquals(listOf(first, last), window)
            assertEquals(false, before in window || after in window)
        }

    @Test
    fun `importing a record that is already stored adds nothing`() =
        runBlocking {
            assertEquals(
                2,
                repository.insertImported(listOf(imported("run-1"), imported("ride-1", startedAt = 9_000L))),
            )

            // The same record again, beside a new one: only the new one is counted.
            val inserted = repository.insertImported(listOf(imported("run-1"), imported("swim-1", startedAt = 20_000L)))

            assertEquals(1, inserted)
            assertEquals(3, countRows("workout_session"))
        }

    /** A finished session holding [calories] from [source], as `calories_source` stores it. */
    private suspend fun withCalories(
        calories: Int?,
        source: String?,
        isInProgress: Boolean = false,
    ): Long =
        sessionDao.insert(
            session(
                isInProgress = isInProgress,
                createdAt = 1_000L,
                lastActiveAt = 1_010L,
                completedAt = 1_010L.takeUnless { isInProgress },
            ).copy(calories = calories, caloriesSource = source),
        )

    @Test
    fun `a measurement replaces an estimate, an earlier measurement and no figure`() =
        runBlocking {
            val ids = listOf(
                withCalories(480, "ESTIMATE"),
                withCalories(260, "HEALTH_CONNECT"),
                withCalories(null, null),
            )

            ids.forEach { id ->
                assertTrue(repository.storeMeasuredCalories(id, 512))
                val stored = repository.getFinished(id)!!.session
                assertEquals(512, stored.calories)
                assertEquals(CalorieSource.HEALTH_CONNECT, stored.caloriesSource)
                // A change to how the workout is described, not to what was performed.
                assertEquals(1_000L, stored.updatedAt)
            }
        }

    @Test
    fun `a measurement never replaces what the user gave, a file's figure or an unknown one`() =
        runBlocking {
            val kept = listOf(
                withCalories(450, "USER") to 450,
                withCalories(null, "USER") to null,
                withCalories(450, "IMPORT") to 450,
                withCalories(450, null) to 450,
            )

            kept.forEach { (id, calories) ->
                assertFalse(repository.storeMeasuredCalories(id, 512))
                assertEquals(calories, repository.getFinished(id)!!.session.calories)
            }
        }

    @Test
    fun `a measurement is stored on a finished session only`() =
        runBlocking {
            val running = withCalories(null, null, isInProgress = true)

            assertFalse(repository.storeMeasuredCalories(running, 512))
            assertFalse(repository.storeMeasuredCalories(9_999L, 512))
        }

    @Test
    fun `a heart rate replaces an earlier one on a finished session, leaving the calories alone`() =
        runBlocking {
            val id = withCalories(450, "USER")

            assertTrue(repository.storeHeartRate(id, SessionHeartRate(average = 120, max = 150)))
            assertTrue(repository.storeHeartRate(id, SessionHeartRate(average = 142, max = 171)))

            val stored = repository.getFinished(id)!!.session
            assertEquals(142, stored.heartRateAvg)
            assertEquals(171, stored.heartRateMax)
            assertEquals(450, stored.calories)
            assertEquals(CalorieSource.USER, stored.caloriesSource)
            assertEquals(1_000L, stored.updatedAt)
        }

    @Test
    fun `a heart rate is stored on a finished session only`() =
        runBlocking {
            val running = withCalories(null, null, isInProgress = true)

            assertFalse(repository.storeHeartRate(running, SessionHeartRate(average = 142, max = 171)))
            assertFalse(repository.storeHeartRate(9_999L, SessionHeartRate(average = 142, max = 171)))
            db.query("SELECT heart_rate_avg FROM workout_session WHERE id = ?", arrayOf<Any>(running)).use { cursor ->
                cursor.moveToFirst()
                assertTrue(cursor.isNull(0))
            }
        }

    @Test
    fun `an imported session keeps the heart rate it came in with`() =
        runBlocking {
            repository.insertImported(listOf(imported("run-1").copy(heartRateAvg = 148, heartRateMax = 176)))

            val stored = repository.getFinishedStartedBetween(0, Long.MAX_VALUE).single()

            assertEquals(148, stored.heartRateAvg)
            assertEquals(176, stored.heartRateMax)
        }

    @Test
    fun `a session logged here is refused as an import`() =
        runBlocking {
            val logged = imported("x").copy(healthConnectId = null)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.insertImported(listOf(logged)) }
            }
            Unit
        }

    // ------------------------------------------------------------------ sharing past workouts

    /** A finished session started at [createdAt], logged here or from a file. */
    private suspend fun shareable(
        createdAt: Long,
        importedFromFile: Boolean = false,
    ): Long =
        sessionDao.insert(
            session(
                isInProgress = false,
                createdAt = createdAt,
                lastActiveAt = createdAt + 10,
                completedAt = createdAt + 10,
            )
                .copy(importedFromFile = importedFromFile),
        )

    @Test
    fun `the count splits logged sessions from file imports, from a start on`() =
        runBlocking {
            shareable(createdAt = 1_000L)
            shareable(createdAt = 2_000L, importedFromFile = true)
            shareable(createdAt = 3_000L)
            repository.insertImported(listOf(imported("run-1", startedAt = 4_000L)))
            sessionDao.insert(session(isInProgress = true, createdAt = 5_000L))

            assertEquals(SessionsToShare(logged = 2, fromFiles = 1), repository.countToShare(0L))
            assertEquals(SessionsToShare(logged = 1, fromFiles = 1), repository.countToShare(2_000L))
            assertEquals(SessionsToShare(logged = 0, fromFiles = 0), repository.countToShare(10_000L))
        }

    @Test
    fun `sessions to share come newest first, a page at a time, ties broken by id`() =
        runBlocking {
            val a = shareable(createdAt = 1_000L)
            val b = shareable(createdAt = 2_000L)
            val c = shareable(createdAt = 2_000L)
            val d = shareable(createdAt = 3_000L)
            repository.insertImported(listOf(imported("run-1", startedAt = 2_500L)))

            val first = repository.getToShare(0L, includeFromFiles = false, Long.MAX_VALUE, Long.MAX_VALUE, limit = 2)
            val last = first.last()
            val second = repository.getToShare(0L, includeFromFiles = false, last.createdAt, last.id, limit = 2)
            val end = second.last()
            val third = repository.getToShare(0L, includeFromFiles = false, end.createdAt, end.id, limit = 2)

            assertEquals(listOf(d, c), first.map(WorkoutSession::id))
            assertEquals(listOf(b, a), second.map(WorkoutSession::id))
            assertTrue(third.isEmpty())
        }

    @Test
    fun `sessions to share start from the range, and take file imports only when asked`() =
        runBlocking {
            shareable(createdAt = 1_000L)
            val recent = shareable(createdAt = 3_000L)
            val fromFile = shareable(createdAt = 4_000L, importedFromFile = true)

            assertEquals(
                listOf(recent),
                repository.getToShare(2_000L, includeFromFiles = false, Long.MAX_VALUE, Long.MAX_VALUE, 10)
                    .map(WorkoutSession::id),
            )
            val withFiles = repository.getToShare(2_000L, includeFromFiles = true, Long.MAX_VALUE, Long.MAX_VALUE, 10)
            assertEquals(listOf(fromFile, recent), withFiles.map(WorkoutSession::id))
            assertTrue(withFiles.first().importedFromFile)
        }
}
