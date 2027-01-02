// proof:target core/domain
package com.titan.core.domain.timer

import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

/** `timers/adjusted-rest-fits-its-total` over random runs of every command. */
class AdjustProof {

    @Test
    fun `the time left stays positive and within the total`() {
        val random = Random(1)
        repeat(3_000) {
            val clock = TestTimeSource()
            val scope = TestScope()
            val timer = RestTimerController(scope.backgroundScope, clock)
            timer.start(random.nextLong(1, 300_000).milliseconds)
            repeat(12) {
                clock += random.nextLong(20_000).milliseconds
                when (random.nextInt(4)) {
                    0 -> timer.pause()
                    1 -> timer.resume()
                    else -> {
                        val before = timer.state.value
                        val all = (before as? RestTimerState.Paused)?.remaining?.takeIf { random.nextInt(4) == 0 }
                        val delta = all?.unaryMinus() ?: random.nextLong(-60_000, 60_000).milliseconds
                        timer.adjust(delta)
                        if (before is RestTimerState.Paused) assertPausedMovedBy(before, delta, timer.state.value)
                    }
                }
                when (val state = timer.state.value) {
                    is RestTimerState.Running -> assertTrue(state.remaining > Duration.ZERO && state.remaining <= state.total)
                    is RestTimerState.Paused -> assertTrue(state.remaining >= Duration.ZERO && state.remaining <= state.total)
                    RestTimerState.Idle, RestTimerState.Finished -> Unit
                }
            }
            timer.cancel()
        }
    }

    private fun assertPausedMovedBy(before: RestTimerState.Paused, delta: Duration, after: RestTimerState) {
        val left = before.remaining + delta
        assertEquals(if (left <= Duration.ZERO) RestTimerState.Finished else RestTimerState.Paused(left, before.total + delta), after)
    }
}
