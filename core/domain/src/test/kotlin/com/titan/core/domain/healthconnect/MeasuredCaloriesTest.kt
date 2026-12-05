package com.titan.core.domain.healthconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MeasuredCaloriesTest {

    private val minute = 60_000L

    // An hour-long workout, from 18:00 to 19:00 on some day.
    private val start = 1_000 * 60 * minute
    private val end = start + 60 * minute

    private fun record(
        from: Long = start,
        until: Long = end,
        kilocalories: Double = 400.0,
        origin: String = "com.watch",
        writtenByThisApp: Boolean = false,
    ) = HealthConnectCaloriesRecord(
        startedAt = from,
        endedAt = until,
        kilocalories = kilocalories,
        origin = origin,
        writtenByThisApp = writtenByThisApp,
    )

    private fun of(
        vararg records: HealthConnectCaloriesRecord,
        recordedBy: String? = null,
    ): Int? = MeasuredCalories.of(records.toList(), startedAt = start, endedAt = end, recordedBy = recordedBy)

    @Test
    fun `a watch's figure over the workout is the workout's`() {
        assertEquals(400, of(record()))
    }

    @Test
    fun `nothing recorded is no figure`() {
        assertNull(of())
    }

    @Test
    fun `Titan's own record is never read back as a measurement`() {
        assertNull(of(record(origin = "app.titan.gym", writtenByThisApp = true)))
    }

    @Test
    fun `Titan's own record beside a watch's leaves the watch's figure`() {
        assertEquals(
            400,
            of(
                record(kilocalories = 650.0, origin = "app.titan.gym", writtenByThisApp = true),
                record(kilocalories = 400.0),
            ),
        )
    }

    @Test
    fun `two apps recording one workout are not added together`() {
        val figure = of(
            record(kilocalories = 400.0, origin = "com.watch"),
            record(kilocalories = 420.0, origin = "com.phone"),
        )

        // Equally good fits, so the package name decides, the same way every time.
        assertEquals(420, figure)
    }

    @Test
    fun `the app whose records fit the workout best wins`() {
        // A watch started two minutes late, and an app that writes the day in hour-long slices,
        // two of which the workout straddles: a fit of a half, which would do on its own.
        val watch = record(from = start + 2 * minute, kilocalories = 380.0, origin = "com.watch")
        val slices = arrayOf(
            record(
                from = start - 30 * minute,
                until = start + 30 * minute,
                kilocalories = 300.0,
                origin = "com.all.day",
            ),
            record(from = start + 30 * minute, until = end + 30 * minute, kilocalories = 300.0, origin = "com.all.day"),
        )

        assertEquals(300, of(*slices))
        assertEquals(380, of(watch, *slices))
    }

    @Test
    fun `the app that recorded an imported session wins over one that fits it better`() {
        // The watch's figure includes its two-minute warm-up; the phone writes one-minute slices
        // that match the session exactly. Logged here, the phone would win on fit.
        val watch = record(from = start - 2 * minute, kilocalories = 430.0, origin = "com.watch")
        val phone = (0 until 60).map { slice ->
            record(
                from = start + slice * minute,
                until = start + (slice + 1) * minute,
                kilocalories = 2.0,
                origin = "com.phone",
            )
        }.toTypedArray()

        assertEquals(120, of(watch, *phone))
        assertEquals(416, of(watch, *phone, recordedBy = "com.watch"))
    }

    @Test
    fun `the app that recorded an imported session still needs a fit`() {
        // A day-long record from the app that recorded the session does not stand for it.
        val allDay = record(from = start - 12 * 60 * minute, until = end + 11 * 60 * minute, origin = "com.watch")

        assertEquals(380, of(allDay, record(kilocalories = 380.0, origin = "com.phone"), recordedBy = "com.watch"))
    }

    @Test
    fun `records an app wrote in slices add up, each counted for its share inside the workout`() {
        val figure = of(
            // Half of this one is before the workout: 100 of its 200 count.
            record(from = start - 30 * minute, until = start + 30 * minute, kilocalories = 200.0, origin = "com.band"),
            record(from = start + 30 * minute, until = end, kilocalories = 250.0, origin = "com.band"),
        )

        // Covering 90 minutes for a 60-minute workout: a fit of two thirds, enough.
        assertEquals(350, figure)
    }

    @Test
    fun `a figure for a much longer stretch does not stand for the workout`() {
        // The day's total, as one record: the workout is a twenty-fourth of it.
        assertNull(of(record(from = start - 18 * 60 * minute, until = start + 6 * 60 * minute, kilocalories = 2_400.0)))
    }

    @Test
    fun `a figure for a small part of the workout does not stand for it either`() {
        assertNull(of(record(from = start, until = start + 20 * minute, kilocalories = 150.0)))
    }

    @Test
    fun `a fit of exactly one half is enough`() {
        assertEquals(200, of(record(from = start, until = start + 30 * minute, kilocalories = 200.0)))
    }

    @Test
    fun `an app whose records overlap each other is not added up, but scored by its best record`() {
        val overlapping = arrayOf(
            record(kilocalories = 400.0, origin = "com.overlapping"),
            record(
                from = start + 10 * minute,
                until = start + 50 * minute,
                kilocalories = 300.0,
                origin = "com.overlapping",
            ),
        )

        // Its record of the whole workout, alone: neither 700 nor a share of the shorter one.
        assertEquals(400, of(*overlapping))
        // And scored as that record, a perfect fit, against a watch that started a minute late.
        assertEquals(400, of(*overlapping, record(from = start + minute, kilocalories = 390.0, origin = "com.watch")))
    }

    @Test
    fun `an app that writes a workout's total beside the day's gives the workout's`() {
        val figure = of(
            record(from = start + 5 * minute, until = start + 50 * minute, kilocalories = 380.0, origin = "com.band"),
            record(
                from = start - 18 * 60 * minute,
                until = end + 5 * 60 * minute,
                kilocalories = 2_600.0,
                origin = "com.band",
            ),
        )

        assertEquals(380, figure)
    }

    @Test
    fun `records outside the workout are not counted`() {
        val figure = of(
            record(kilocalories = 400.0),
            record(from = end, until = end + 30 * minute, kilocalories = 200.0),
            record(from = start - 30 * minute, until = start, kilocalories = 200.0),
        )

        assertEquals(400, figure)
    }

    @Test
    fun `the figure is rounded to whole kilocalories`() {
        assertEquals(413, of(record(kilocalories = 412.6)))
    }

    @Test
    fun `a figure that rounds to nothing, or past what the app accepts, is no figure`() {
        assertNull(of(record(kilocalories = 0.4)))
        assertNull(of(record(kilocalories = 60_000.0)))
    }

    @Test
    fun `a span that ends where it starts is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            MeasuredCalories.of(emptyList(), startedAt = start, endedAt = start, recordedBy = null)
        }
    }

    @Test
    fun `a record read back must end after it starts`() {
        assertThrows(IllegalArgumentException::class.java) { record(until = start) }
    }
}
