package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.SessionHeartRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthConnectHeartRateTest {

    @Test
    fun `an aggregate that can be a heart rate is the session's`() {
        assertEquals(
            SessionHeartRate(average = 142, max = 171),
            HealthConnectHeartRate(averageBpm = 142L, maxBpm = 171L).forSession,
        )
    }

    @Test
    fun `another app's figures past the bounds are not`() {
        assertNull(HealthConnectHeartRate(averageBpm = 142L, maxBpm = 1_710L).forSession)
        assertNull(HealthConnectHeartRate(averageBpm = 180L, maxBpm = 171L).forSession)
    }
}
