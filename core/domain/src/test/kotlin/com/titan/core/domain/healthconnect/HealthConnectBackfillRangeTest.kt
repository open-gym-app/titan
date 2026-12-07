package com.titan.core.domain.healthconnect

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthConnectBackfillRangeTest {

    @Test
    fun `each range starts that far before now, and everything from the epoch`() {
        val now = 1_000L * DAY

        assertEquals(now - 30 * DAY, HealthConnectBackfillRange.LAST_30_DAYS.startedFrom(now))
        assertEquals(now - 365 * DAY, HealthConnectBackfillRange.LAST_YEAR.startedFrom(now))
        assertEquals(0L, HealthConnectBackfillRange.EVERYTHING.startedFrom(now))
    }

    /** A clock set before 1971 would otherwise ask for sessions from before the epoch. */
    @Test
    fun `a range never starts before the epoch`() {
        assertEquals(0L, HealthConnectBackfillRange.LAST_30_DAYS.startedFrom(DAY))
        assertEquals(0L, HealthConnectBackfillRange.LAST_YEAR.startedFrom(DAY))
    }

    @Test
    fun `a position starts at the top with nothing done`() {
        val position = HealthConnectBackfillPosition(phase = HealthConnectBackfillPhase.WORKOUTS)

        assertEquals(Long.MAX_VALUE, position.beforeAt)
        assertEquals(Long.MAX_VALUE, position.beforeId)
        assertEquals(0, position.done)
        assertEquals(0, position.total)
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
