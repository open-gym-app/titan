package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.WorkoutActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HealthConnectSessionTest {

    @Test
    fun `a session that ends after it starts is accepted`() {
        val session = HealthConnectSession(startedAt = 1_000L, endedAt = 1_001L, activity = WorkoutActivity.OTHER)

        assertEquals(1L, session.endedAt - session.startedAt)
    }

    @Test
    fun `a session that ends where it starts is refused, because Health Connect refuses it`() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectSession(startedAt = 1_000L, endedAt = 1_000L, activity = WorkoutActivity.OTHER)
        }
    }

    @Test
    fun `a session that ends before it starts is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectSession(startedAt = 1_000L, endedAt = 999L, activity = WorkoutActivity.OTHER)
        }
    }

    @Test
    fun `a session's records end at its finish`() {
        assertEquals(3_600_000L, HealthConnectSession.endOf(startedAt = 1_000L, finishedAt = 3_600_000L))
    }

    @Test
    fun `a session finished at or before its start has records a second long`() {
        assertEquals(2_000L, HealthConnectSession.endOf(startedAt = 1_000L, finishedAt = 1_000L))
        assertEquals(2_000L, HealthConnectSession.endOf(startedAt = 1_000L, finishedAt = 500L))
    }
}
