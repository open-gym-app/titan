// proof:target core/domain
package com.titan.core.domain.model

import com.titan.core.domain.validation.SetValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random

/** `figures/pace-rounds-to-nearest` at the bounds and over random sets. */
class PaceProof {

    @Test
    fun `a pace is the exact quotient rounded half up`() {
        val random = Random(1)
        val seconds = listOf(1L, 2L, SetValidator.DURATION_MAX_SECONDS) + List(600) { random.nextLong(1, SetValidator.DURATION_MAX_SECONDS) }
        val distances = listOf(1L, 2L, 3L, 1_024L, SetValidator.DISTANCE_MAX_CM) + List(600) { random.nextLong(1, SetValidator.DISTANCE_MAX_CM) }
        for (duration in seconds) {
            for (distance in distances) {
                val exact = BigDecimal(duration * NANOS_PER_SECOND).divide(BigDecimal(distance), 0, RoundingMode.HALF_UP).toLong()
                assertEquals(exact, paceOf(duration, distance))
                assertTrue(exact >= 1)
            }
        }
    }
}
