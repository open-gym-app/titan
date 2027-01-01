// proof:target feature/session
package com.titan.feature.session.active

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** `sessions/paused-time-never-shrinks` over random pauses with a clock that jumps both ways. */
class BankedPauseProof {

    @Test
    fun `a pause adds the time the clock ran forward`() {
        val random = Random(1)
        repeat(20_000) {
            var total = Duration.ZERO
            var back = Duration.ZERO
            repeat(random.nextInt(1, 8)) {
                val pausedAt = random.nextLong(4_102_444_800_000)
                val now = pausedAt + random.nextLong(-86_400_000, 86_400_000)
                val next = bankedPause(total, pausedAt, now)
                assertTrue(next >= total)
                val nextBack = bankedSetBack(back, pausedAt, now)
                assertEquals(pausedAt.milliseconds - total + back, now.milliseconds - next + nextBack)
                if (now >= pausedAt) assertEquals(total + (now - pausedAt).milliseconds, next)
                total = next
                back = nextBack
            }
            assertEquals(total, bankedPause(total, pausedAt = null, now = random.nextLong(4_102_444_800_000)))
        }
    }

    @Test
    fun `a pause leaves the elapsed time where it was`() {
        val random = Random(2)
        repeat(20_000) {
            val startedAt = random.nextLong(4_102_444_800_000)
            val now = startedAt + random.nextLong(-86_400_000, 86_400_000)
            val total = random.nextLong(86_400_000).milliseconds
            val back = random.nextLong(172_800_000).milliseconds
            val elapsed = ((now - startedAt).milliseconds - total + back).coerceAtLeast(Duration.ZERO)
            val next = pausedBeforePause(total, back, elapsed)
            assertTrue(next >= total)
            val pausedAt = maxOf(now, startedAt)
            if (elapsed > Duration.ZERO) assertEquals(elapsed, (pausedAt - startedAt).milliseconds - next + back)
        }
    }
}
