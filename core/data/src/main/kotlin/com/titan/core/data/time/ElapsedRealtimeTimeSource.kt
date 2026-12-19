package com.titan.core.data.time

import android.os.SystemClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Elapsed time including deep sleep, for rest countdowns. The wall clock can be stepped, and [TimeSource.Monotonic]
 * stops while the device sleeps. Resets on reboot.
 */
object ElapsedRealtimeTimeSource : TimeSource {

    override fun markNow(): TimeMark = Mark(SystemClock.elapsedRealtime())

    private class Mark(private val readingMillis: Long) : TimeMark {

        override fun elapsedNow(): Duration = (SystemClock.elapsedRealtime() - readingMillis).milliseconds
    }
}
