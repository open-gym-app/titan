// proof:target core/domain
package com.titan.core.domain.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** `timers/rest-survives-a-restart` over random rests and absences, some with the clock set back. */
class RestSnapshotProof {

    @Test
    fun `a rest read back has lost the time that passed`() {
        val random = Random(1)
        repeat(100_000) {
            val total = random.nextLong(1, 3_600_000)
            val remaining = random.nextLong(1, total + 1)
            val now = random.nextLong(4_102_444_800_000)
            val away = if (it % 4 == 0) remaining + random.nextLong(-1, 2) else random.nextLong(-60_000, 3_600_000)
            val running = RestTimerState.Running(remaining.milliseconds, total.milliseconds)

            val back = RestTimerSnapshot.of(running, now).toStateAt(now + away)

            if (away >= remaining) {
                assertEquals(RestTimerState.Finished, back)
            } else {
                back as RestTimerState.Running
                assertTrue(back.remaining <= back.total)
                assertEquals((remaining - away).coerceAtMost(total).milliseconds, back.remaining)
            }
        }
    }
}
