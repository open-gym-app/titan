package com.titan.core.domain.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rule about what a silenced phone is allowed to do at the end of a rest. */
class RestAlertStyleTest {

    @Test
    fun `a silenced phone stays silent`() {
        val style = RestAlertStyle.forRingerMode(RingerMode.SILENT)

        assertFalse(style.tone)
        assertFalse(style.vibration)
        assertFalse(style.isAudible)
    }

    @Test
    fun `vibrate mode buzzes and stays quiet`() {
        val style = RestAlertStyle.forRingerMode(RingerMode.VIBRATE)

        assertFalse(style.tone)
        assertTrue(style.vibration)
        assertTrue(style.isAudible)
    }

    @Test
    fun `an ordinary phone gets both`() {
        val style = RestAlertStyle.forRingerMode(RingerMode.NORMAL)

        assertTrue(style.tone)
        assertTrue(style.vibration)
    }

    @Test
    fun `every ringer position has an answer`() {
        assertEquals(RingerMode.entries.size, RingerMode.entries.map(RestAlertStyle::forRingerMode).size)
    }
}
