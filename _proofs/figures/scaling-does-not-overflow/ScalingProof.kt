// proof:target core/ui
package com.titan.core.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigInteger
import kotlin.random.Random

/** `figures/scaling-does-not-overflow` for the lengths a pace is shown over, up to the largest `Long`. */
class ScalingProof {

    private val scaled = Class.forName("com.titan.core.ui.format.PaceFormatKt")
        .getDeclaredMethod("multiplyDivideRounded", Long::class.java, Long::class.java, Long::class.java)
        .apply { isAccessible = true }

    @Test
    fun `scaling is the exact product divided and rounded half up`() {
        val random = Random(1)
        val divisor = 100_000_000_000L
        for (multiplier in listOf(1_000_000L, 914_400L, 10_000_000L, 16_093_440L)) {
            for (value in listOf(0L, 1L, divisor, Long.MAX_VALUE) + List(20_000) { random.nextLong() ushr random.nextInt(1, 60) }) {
                val exact = (BigInteger.valueOf(value) * BigInteger.valueOf(multiplier) + BigInteger.valueOf(divisor / 2)) / BigInteger.valueOf(divisor)
                assertEquals(exact.toLong(), scaled.invoke(null, value, multiplier, divisor))
            }
        }
    }
}
