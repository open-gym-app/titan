package com.titan.core.data.time

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import java.time.Duration as JavaDuration

/** That the rest timer's clock is the one that counts while the device is asleep. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ElapsedRealtimeTimeSourceTest {

    @Test
    fun `a mark measures the time that passes after it`() {
        val mark = ElapsedRealtimeTimeSource.markNow()

        ShadowSystemClock.advanceBy(JavaDuration.ofMillis(1_500))

        assertEquals(1_500.milliseconds, mark.elapsedNow())
    }

    @Test
    fun `a fresh mark has measured nothing`() {
        ShadowSystemClock.advanceBy(JavaDuration.ofSeconds(30))

        assertEquals(0.milliseconds, ElapsedRealtimeTimeSource.markNow().elapsedNow())
    }

    @Test
    fun `two marks measure independently`() {
        val first = ElapsedRealtimeTimeSource.markNow()
        ShadowSystemClock.advanceBy(JavaDuration.ofSeconds(30))
        val second = ElapsedRealtimeTimeSource.markNow()
        ShadowSystemClock.advanceBy(JavaDuration.ofSeconds(60))

        assertEquals(90.seconds, first.elapsedNow())
        assertEquals(60.seconds, second.elapsedNow())
    }
}
