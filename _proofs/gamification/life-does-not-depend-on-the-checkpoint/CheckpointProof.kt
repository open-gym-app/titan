// proof:target core/domain
package com.titan.core.domain.gamification

import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanMeal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `gamification/life-does-not-depend-on-the-checkpoint` over random meals, looks and starting fuel. */
class CheckpointProof {

    @Test
    fun `a life read from checkpoint to checkpoint is the one read from the start`() {
        val random = Random(1)
        repeat(1_500) { seed ->
            val origin = TitanCheckpoint(fuel = random.nextInt(-5, 110), at = START + random.nextLong(DAY))
            val meals = List(random.nextInt(12)) { TitanMeal(random.after(origin.at, 9 * DAY), random.nextInt(1, 60)) }
            var checkpoint = origin
            var now = origin.at
            repeat(12) {
                now = random.after(now, if (random.nextBoolean()) TitanSimulation.SLOT_MILLIS * 3 else 2 * DAY)
                val whole = TitanSimulation.live(seed.toLong(), origin, meals, now)
                val resumed = TitanSimulation.live(seed.toLong(), checkpoint, meals, now)
                assertEquals(whole, resumed)
                assertTrue(whole.fuel in 0..TitanFuel.MAX)
                checkpoint = resumed.checkpoint
            }
        }
    }

    /** A moment less than [span] after [from], one in four on a slot boundary or [from] itself. */
    private fun Random.after(from: Long, span: Long): Long {
        val at = from + nextLong(span)
        return if (nextInt(4) == 0) (at - at % TitanSimulation.SLOT_MILLIS).coerceAtLeast(from) else at
    }

    private companion object {
        const val DAY = 86_400_000L
        const val START = 1_750_000_000_000L
    }
}
