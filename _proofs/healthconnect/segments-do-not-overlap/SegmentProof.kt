// proof:target core/domain
package com.titan.core.domain.healthconnect

import com.titan.core.domain.fake.aSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `healthconnect/segments-do-not-overlap` for sets with times in and out of the session, and sessions too short for them. */
class SegmentProof {

    @Test
    fun `segments follow one another inside the session`() {
        val random = Random(1)
        repeat(40_000) {
            val start = 1_750_000_000_000L
            val end = start + if (it % 3 == 0) random.nextLong(1, 12) else random.nextLong(1, 7_200_000)
            val sets = List(random.nextInt(0, 9)) { index ->
                val completedAt = random.nextLong(start - 100_000, end + 100_000)
                val duration = if (random.nextBoolean()) null else random.nextLong(-1, 5_000)
                val set = aSet(id = index + 1L, setNumber = index + 1, reps = 5, duration = duration, isCompleted = true, completedAt = completedAt)
                PerformedSet(set, exerciseName = "Squat", discipline = null, activity = null)
            }

            val segments = SetSegments.of(sets, start, end)

            assertEquals(minOf(sets.size.toLong(), end - start), segments.size.toLong())
            assertTrue(segments.all { segment -> segment.startedAt >= start && segment.endedAt in segment.startedAt + 1..end })
            assertTrue(segments.zipWithNext().all { (first, second) -> first.endedAt <= second.startedAt })
        }
    }
}
