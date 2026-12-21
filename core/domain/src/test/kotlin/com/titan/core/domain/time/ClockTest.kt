package com.titan.core.domain.time

import org.junit.Assert.assertTrue
import org.junit.Test

/** The production [Clock]. */
class ClockTest {

    @Test
    fun `the system clock reads epoch milliseconds`() {
        val before = System.currentTimeMillis()
        val reading = Clock.SYSTEM.nowMillis()
        val after = System.currentTimeMillis()

        assertTrue("$reading is not a wall-clock reading taken between $before and $after", reading in before..after)
    }

    @Test
    fun `the system clock does not run backwards between two readings`() {
        val first = Clock.SYSTEM.nowMillis()
        val second = Clock.SYSTEM.nowMillis()

        assertTrue("$second precedes $first", second >= first)
    }
}
