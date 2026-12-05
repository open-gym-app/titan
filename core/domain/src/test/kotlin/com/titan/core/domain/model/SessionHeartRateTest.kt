package com.titan.core.domain.model

import com.titan.core.domain.validation.SetValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionHeartRateTest {

    @Test
    fun `a read inside the bounds is a heart rate`() {
        assertEquals(SessionHeartRate(average = 142, max = 171), SessionHeartRate.of(averageBpm = 142L, maxBpm = 171L))
    }

    @Test
    fun `the edges of the bounds are heart rates, and an average equal to the highest is one`() {
        assertEquals(SessionHeartRate(average = 1, max = 300), SessionHeartRate.of(averageBpm = 1L, maxBpm = 300L))
        assertEquals(SessionHeartRate(average = 90, max = 90), SessionHeartRate.of(averageBpm = 90L, maxBpm = 90L))
    }

    @Test
    fun `a read outside the bounds is dropped whole`() {
        assertNull(SessionHeartRate.of(averageBpm = 0L, maxBpm = 171L))
        assertNull(SessionHeartRate.of(averageBpm = 142L, maxBpm = 301L))
        assertNull(SessionHeartRate.of(averageBpm = -1L, maxBpm = 171L))
        assertNull(SessionHeartRate.of(averageBpm = 142L, maxBpm = Long.MAX_VALUE))
    }

    @Test
    fun `an average above the highest is dropped`() {
        assertNull(SessionHeartRate.of(averageBpm = 172L, maxBpm = 171L))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a heart rate cannot be built outside the bounds`() {
        SessionHeartRate(average = 0, max = 171)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a heart rate cannot be built with an average above the highest`() {
        SessionHeartRate(average = 172, max = 171)
    }

    @Test
    fun `the bounds are a set's, so the two never disagree on what a heart rate can be`() {
        assertEquals(SetValidator.HEART_RATE_MIN_BPM, SessionHeartRate.MIN_BPM)
        assertEquals(SetValidator.HEART_RATE_MAX_BPM, SessionHeartRate.MAX_BPM)
    }
}
