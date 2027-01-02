package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The aggregates against [ReferenceQueries], over random histories and ranges. */
class ReferenceQueryTest : RoomTestBase() {

    @Test
    fun `the attempts are the reference's`() =
        runBlocking {
            val random = Random(7)
            val history = RandomHistory(db, random)
            history.seed(sessions = 150)
            var compared = 0

            repeat(200) {
                val exercise = history.exerciseIds.random(random)
                val start = random.nextLong(RandomHistory.FIRST_DAY - 1, RandomHistory.LAST_DAY)
                val end = random.nextLong(start, RandomHistory.LAST_DAY + 1)

                val expected = db.rowsOf(ReferenceQueries.ATTEMPTS, exercise, start, end)
                val actual = db.workoutSetDao().getAttemptsByExercise(exercise, start, end).first().map { row ->
                    listOf(
                        row.sessionId,
                        row.finishedAt,
                        row.setCount,
                        row.totalVolume,
                        row.timedSeconds,
                        row.totalDistance,
                        row.firstSetAt,
                        row.topSetWeight,
                        row.topSetReps,
                        row.topSetDuration,
                        row.topSetDistance,
                    ).map { it?.toString() }
                }

                assertEquals("exercise $exercise over [$start, $end)", expected, actual)
                compared += expected.size
            }
            assertTrue("the ranges held no attempts", compared > 0)
        }
}
