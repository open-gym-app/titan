package com.titan.core.data.db

import com.titan.core.domain.stats.TrainingWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * Pins the claim `TrainingWeek` documents: the Monday it rounds a date back to is the same Monday `day - ((day + 3) %
 * 7)` picks in SQL.
 */
class TrainingWeekParityTest : RoomTestBase() {

    private companion object {
        /** 2024-10-07, a Monday. */
        val ANCHOR: LocalDate = LocalDate.of(2024, 10, 7)

        const val MILLIS_PER_DAY = 86_400_000L

        /** Late enough in the day that a bucket ignoring the time would land a day out. */
        fun at(date: LocalDate): Long = date.toEpochDay() * MILLIS_PER_DAY + 23 * 3_600_000L
    }

    @Test
    fun `every day of a week buckets to the Monday the domain names`() =
        runBlocking {
            val days = (0L until 14L).map { ANCHOR.minusDays(3).plusDays(it) }
            days.forEach { workoutOn(it) }

            val expected = days.map { TrainingWeek.startOf(it) }.distinct().sorted()
            val range = days.first().toEpochDay() to days.last().toEpochDay() + 1

            val volumeWeeks = db.workoutSetDao().getVolumeByWeek(range.first, range.second).first()
                .map { LocalDate.ofEpochDay(it.weekStartEpochDay) }
            val trainingWeeks = db.workoutSessionDao().getTrainingByWeek(range.first, range.second).first()
                .map { LocalDate.ofEpochDay(it.weekStartEpochDay) }

            assertEquals(expected, volumeWeeks)
            assertEquals(expected, trainingWeeks)
        }

    @Test
    fun `the week's own days all land in it and none of its neighbours do`() =
        runBlocking {
            (-1L..7L).forEach { offset -> workoutOn(ANCHOR.plusDays(offset)) }

            val byWeek = db.workoutSetDao()
                .getVolumeByWeek(ANCHOR.minusDays(7).toEpochDay(), ANCHOR.plusDays(14).toEpochDay())
                .first()
                .associate { LocalDate.ofEpochDay(it.weekStartEpochDay) to it.totalVolume }

            assertEquals(7_000_000L, byWeek.getValue(ANCHOR))
            assertEquals(1_000_000L, byWeek.getValue(TrainingWeek.startOf(ANCHOR.minusDays(1))))
            assertEquals(1_000_000L, byWeek.getValue(TrainingWeek.startOf(ANCHOR.plusDays(7))))
        }

    private var sharedExercise: Long? = null

    /** One finished workout on [day] holding a single 1kg x 1 set. */
    private suspend fun workoutOn(day: LocalDate): Long {
        val exerciseId = sharedExercise
            ?: db.exerciseDao().insert(exercise()).also { sharedExercise = it }
        val sessionId = db.workoutSessionDao().insert(
            session(
                isInProgress = false,
                lastActiveAt = at(day),
                createdAt = at(day),
                completedAt = at(day),
            ),
        )
        val slot = db.sessionExerciseDao()
            .insert(sessionExercise(sessionId, exerciseId, position = 0))
        return db.workoutSetDao().insert(
            workoutSet(
                sessionExerciseId = slot,
                setNumber = 1,
                isCompleted = true,
                completedAt = at(day),
                reps = 1,
                weight = 1_000_000L,
            ),
        )
    }
}
