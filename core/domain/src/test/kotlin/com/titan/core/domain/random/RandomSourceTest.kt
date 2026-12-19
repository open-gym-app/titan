package com.titan.core.domain.random

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The production [RandomSource]. */
class RandomSourceTest {

    @Test
    fun `every reading falls inside the bound it was given`() {
        repeat(DRAWS) {
            val reading = RandomSource.SYSTEM.nextInt(BOUND)

            assertTrue("$reading is not in 0 until $BOUND", reading in 0 until BOUND)
        }
    }

    @Test
    fun `a bound of one leaves only one answer`() {
        repeat(DRAWS) {
            assertEquals(0, RandomSource.SYSTEM.nextInt(1))
        }
    }

    @Test
    fun `the readings actually vary`() {
        val seen = List(DRAWS) { RandomSource.SYSTEM.nextInt(BOUND) }.toSet()

        assertTrue("${seen.size} distinct readings over $DRAWS draws", seen.size > 1)
    }

    @Test
    fun `a bound of zero is refused rather than answered`() {
        assertThrows(IllegalArgumentException::class.java) { RandomSource.SYSTEM.nextInt(0) }
    }

    private companion object {
        const val BOUND = 100
        const val DRAWS = 200
    }
}
