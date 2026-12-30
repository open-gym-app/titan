package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** `WorkoutSetDao.getTotalsBySession` — the one grouped query behind the history list. */
class SessionTotalsDaoTest : RoomTestBase() {

    private companion object {
        /** Kilograms in the canonical storage unit, milligrams. */
        fun kg(value: Long): Long = value * 1_000_000L
    }

    @Test
    fun `totals are summed per session across all of its exercises`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise(name = "Bench press"))
            val otherExerciseId = db.exerciseDao().insert(exercise(name = "Squat"))

            val sessionId = db.workoutSessionDao().insert(session(name = "Push", isInProgress = false))
            val benchId = db.sessionExerciseDao()
                .insert(sessionExercise(sessionId, exerciseId, position = 0))
            val squatId = db.sessionExerciseDao()
                .insert(sessionExercise(sessionId, otherExerciseId, position = 1))

            logSet(benchId, 1, reps = 10, weight = kg(100))
            logSet(benchId, 2, reps = 5, weight = kg(80))
            logSet(squatId, 1, reps = 8, weight = kg(60))

            val totals = db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first()

            assertEquals(1, totals.size)
            assertEquals(sessionId, totals.single().sessionId)
            assertEquals(3, totals.single().totalSets)
            assertEquals(1_880_000_000L, totals.single().totalVolume)
        }

    @Test
    fun `two sessions get a row each and do not bleed into one another`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise(name = "Bench press"))

            val first = db.workoutSessionDao().insert(session(name = "Monday", isInProgress = false))
            val second = db.workoutSessionDao().insert(session(name = "Thursday", isInProgress = false))
            val firstExercise = db.sessionExerciseDao()
                .insert(sessionExercise(first, exerciseId, position = 0))
            val secondExercise = db.sessionExerciseDao()
                .insert(sessionExercise(second, exerciseId, position = 0))

            logSet(firstExercise, 1, reps = 10, weight = kg(100))
            logSet(secondExercise, 1, reps = 5, weight = kg(100))
            logSet(secondExercise, 2, reps = 5, weight = kg(100))

            val totals = db.workoutSetDao().getTotalsBySession(listOf(first, second)).first().associateBy {
                it.sessionId
            }

            assertEquals(1, totals.getValue(first).totalSets)
            assertEquals(1_000_000_000L, totals.getValue(first).totalVolume)
            assertEquals(2, totals.getValue(second).totalSets)
            assertEquals(1_000_000_000L, totals.getValue(second).totalVolume)
        }

    @Test
    fun `sets that were never completed count for nothing`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise(name = "Bench press"))
            val sessionId = db.workoutSessionDao().insert(session(isInProgress = false))
            val sessionExerciseId = db.sessionExerciseDao()
                .insert(sessionExercise(sessionId, exerciseId, position = 0))

            logSet(sessionExerciseId, 1, reps = 10, weight = kg(100))
            logSet(sessionExerciseId, 2, reps = 10, weight = kg(100), isCompleted = false)

            val totals = db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first().single()

            assertEquals(1, totals.totalSets)
            assertEquals(1_000_000_000L, totals.totalVolume)
        }

    @Test
    fun `a set with no weight or reps counts as a set and no volume`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise(name = "Treadmill"))
            val sessionId = db.workoutSessionDao().insert(session(name = "Run", isInProgress = false))
            val sessionExerciseId = db.sessionExerciseDao()
                .insert(sessionExercise(sessionId, exerciseId, position = 0))

            logSet(sessionExerciseId, 1, reps = null, weight = null)

            val totals = db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first().single()

            assertEquals(1, totals.totalSets)
            assertEquals(0L, totals.totalVolume)
        }

    @Test
    fun `a session with no completed set has no row at all`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise(name = "Bench press"))
            val sessionId = db.workoutSessionDao().insert(session(isInProgress = false))
            val sessionExerciseId = db.sessionExerciseDao()
                .insert(sessionExercise(sessionId, exerciseId, position = 0))

            logSet(sessionExerciseId, 1, reps = 10, weight = kg(100), isCompleted = false)

            val totals = db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first()

            assertNull(totals.firstOrNull { it.sessionId == sessionId })
        }

    @Test
    fun `the query re-emits when a set is logged`() =
        runBlocking {
            val exerciseId = db.exerciseDao().insert(exercise(name = "Bench press"))
            val sessionId = db.workoutSessionDao().insert(session(isInProgress = false))
            val sessionExerciseId = db.sessionExerciseDao()
                .insert(sessionExercise(sessionId, exerciseId, position = 0))

            assertEquals(emptyList<Long>(), db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first())

            logSet(sessionExerciseId, 1, reps = 10, weight = kg(100))

            assertEquals(1, db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first().single().totalSets)
        }

    @Test
    fun `a session of timed sets sums its time and distance, and moves no volume`() =
        runBlocking {
            val runId = db.exerciseDao().insert(exercise(name = "Running, Outdoor"))
            val plankId = db.exerciseDao().insert(exercise(name = "Plank"))
            val sessionId = db.workoutSessionDao().insert(session(name = "Cardio", isInProgress = false))
            val run = db.sessionExerciseDao().insert(sessionExercise(sessionId, runId, position = 0))
            val plank = db.sessionExerciseDao().insert(sessionExercise(sessionId, plankId, position = 1))

            logSet(run, 1, duration = 1_634, distance = 500_000)
            logSet(plank, 1, duration = 90)
            logSet(plank, 2, duration = 75)
            logSet(plank, 3, duration = 60, isCompleted = false)

            val totals = db.workoutSetDao().getTotalsBySession(listOf(sessionId)).first().single()
            assertEquals(3, totals.totalSets)
            assertEquals(0L, totals.totalVolume)
            assertEquals(1_799L, totals.timedSeconds)
            assertEquals(500_000L, totals.totalDistance)
        }

    private suspend fun logSet(
        sessionExerciseId: Long,
        setNumber: Int,
        reps: Int? = null,
        weight: Long? = null,
        isCompleted: Boolean = true,
        duration: Long? = null,
        distance: Long? = null,
    ) = db.workoutSetDao().insert(
        workoutSet(
            sessionExerciseId = sessionExerciseId,
            setNumber = setNumber,
            isCompleted = isCompleted,
            reps = reps,
            weight = weight,
        ).copy(duration = duration, distance = distance),
    )
}
