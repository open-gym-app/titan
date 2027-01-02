// proof:target core/domain
package com.titan.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigInteger
import kotlin.random.Random

/** `figures/lean-mass-is-exact` for every body fat, up to the largest `Long`. */
class LeanMassProof {

    @Test
    fun `lean mass is the exact share, truncated`() {
        val random = Random(1)
        for (bodyFat in 0..1_000) {
            for (weight in listOf(0L, 1L, 999L, Long.MAX_VALUE) + List(50) { random.nextLong(Long.MAX_VALUE) }) {
                val expected = (weight.toBigInteger() * (1_000 - bodyFat).toBigInteger() / BigInteger.valueOf(1_000)).toLong()
                val entry = BodyMeasurement(weight = weight, bodyFat = bodyFat, createdAt = 0, updatedAt = 0)
                assertEquals(expected, entry.leanMass)
            }
        }
    }
}
