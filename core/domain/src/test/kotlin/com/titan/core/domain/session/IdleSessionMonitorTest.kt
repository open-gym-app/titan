package com.titan.core.domain.session

import com.titan.core.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

/** The one number this interface decides, and the two things it has to sit between. */
class IdleSessionMonitorTest {

    @Test
    fun `a session may log nothing for half an hour before the app says anything`() {
        assertEquals(30.minutes, IdleSessionMonitor.IDLE_THRESHOLD)
    }

    @Test
    fun `the threshold is comfortably past the longest rest anybody takes`() {
        assertTrue(IdleSessionMonitor.IDLE_THRESHOLD > 5.minutes)
        assertTrue(IdleSessionMonitor.IDLE_THRESHOLD > UserPreferences.DEFAULT_REST_DURATION)
    }
}
