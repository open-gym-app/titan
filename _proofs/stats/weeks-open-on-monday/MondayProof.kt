// proof:target core/data
package com.titan.core.data.db

import com.titan.core.domain.stats.TrainingWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** `stats/weeks-open-on-monday`: the queries and `TrainingWeek` agree on every day of three years, to the millisecond. */
class MondayProof : RoomTestBase() {

    @Test
    fun `every day falls in the week the domain puts it in`() =
        runBlocking {
            val bench = db.exerciseDao().insert(exercise())
            for (first in listOf(0L, 11_000L, 20_400L)) {
                for (day in first until first + 400) {
                    val at = day * DAY + if (day % 2 == 0L) 0 else DAY - 1
                    val sessionId = db.workoutSessionDao().insert(session(isInProgress = false, completedAt = at))
                    val row = db.sessionExerciseDao().insert(sessionExercise(sessionId, bench, position = 0))
                    db.workoutSetDao().insert(workoutSet(row, setNumber = 1, reps = 1, weight = 1))
                }
                val weeks = db.workoutSessionDao().getTrainingByWeek(first, first + 400).first()
                val expected = (first until first + 400).groupingBy { TrainingWeek.startOf(LocalDate.ofEpochDay(it)).toEpochDay() }.eachCount()
                assertEquals(expected, weeks.associate { it.weekStartEpochDay to it.sessionCount })
                val volumes = db.workoutSetDao().getVolumeByWeek(first, first + 400).first()
                assertEquals(expected, volumes.associate { it.weekStartEpochDay to it.totalVolume.toInt() })
            }
        }

    private companion object {
        const val DAY = 86_400_000L
    }
}
