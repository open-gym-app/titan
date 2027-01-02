// proof:target core/domain
package com.titan.core.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigInteger
import kotlin.random.Random

/** `stats/saturating-sum-is-clamped` against exact sums, in shuffled orders. */
class SaturatingSumProof {

    @Test
    fun `a sum of figures is the exact one held at the largest Long`() {
        val random = Random(1)
        repeat(50_000) {
            val figures = List(random.nextInt(6)) { random.nextLong() ushr random.nextInt(1, 64) }
            val exact = figures.fold(BigInteger.ZERO) { sum, figure -> sum + BigInteger.valueOf(figure) }
            val expected = exact.min(BigInteger.valueOf(Long.MAX_VALUE)).toLong()
            assertEquals(expected, figures.sumOfSaturating { it })
            assertEquals(expected, figures.shuffled(random).sumOfSaturating { it })
        }
    }
}
