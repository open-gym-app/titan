package com.titan.core.domain.healthconnect

import com.titan.core.domain.usecase.FakeHealthConnect
import org.junit.Assert.assertEquals
import org.junit.Test

class AvailabilityOrUnsupportedTest {

    @Test
    fun `an answer from the status check is passed through as it is`() {
        HealthConnectAvailability.entries.forEach { availability ->
            assertEquals(availability, FakeHealthConnect(availability = availability).availabilityOrUnsupported())
        }
    }

    @Test
    fun `a status check that throws reads as Health Connect not being on this phone`() {
        val throwing = object : HealthConnect by FakeHealthConnect() {
            override fun availability(): HealthConnectAvailability = throw SecurityException("package manager refused")
        }

        assertEquals(HealthConnectAvailability.UNSUPPORTED, throwing.availabilityOrUnsupported())
    }
}
