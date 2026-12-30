// proof:target core/domain
package com.titan.core.domain.plate

import com.titan.core.domain.load.BENCH_PRESS
import com.titan.core.domain.load.DUMBBELL_PRESS
import com.titan.core.domain.load.IMPERIAL
import com.titan.core.domain.load.METRIC
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `load/scaled-weight-is-lighter` on both racks, on and off the bar. */
class RackProof {

    @Test
    fun `a weight scaled down is positive and no heavier`() {
        val random = Random(1)
        for (preferences in listOf(METRIC, IMPERIAL)) {
            for (exercise in listOf(BENCH_PRESS, DUMBBELL_PRESS)) {
                val rack = Rack.of(preferences, exercise)
                repeat(3_000) {
                    val weight = random.nextLong(1, if (it % 2 == 0) 400_000_000 else 10_000_000_001)
                    val denominator = random.nextLong(1, 11)
                    val numerator = random.nextLong(1, denominator + 1)
                    val scaled = rack.scale(weight, numerator, denominator)
                    assertTrue("$weight to $scaled", scaled in 1..weight)
                    if (exercise == DUMBBELL_PRESS) {
                        val target = weight * numerator / denominator
                        if (target >= rack.step) assertTrue(scaled in target + 1_001 - rack.step..target + 1_000)
                    }
                }
            }
        }
    }
}
