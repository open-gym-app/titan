package com.titan.core.ui.format

import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.paceOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** A best pace, read three ways, in a pinned locale. */
@RunWith(RobolectricTestRunner::class)
class PaceFormatTest {

    @Test
    fun `a run reads as a pace per kilometre, or per mile`() =
        withLocale(Locale.UK) {
            val fiveK = paceFor(centimetres = 500_000, seconds = 1_634)

            assertEquals("5:27", formatPaceFigure(fiveK, PaceStyle.PACE, UnitSystem.METRIC))
            assertEquals("/km", paceUnit(PaceStyle.PACE, UnitSystem.METRIC))
            assertEquals("8:46", formatPaceFigure(fiveK, PaceStyle.PACE, UnitSystem.IMPERIAL))
            assertEquals("/mi", paceUnit(PaceStyle.PACE, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a ride reads as a speed, to one decimal even when it is round`() =
        withLocale(Locale.UK) {
            val ride = paceFor(centimetres = 4_000_000, seconds = 4_800)

            assertEquals("30.0", formatPaceFigure(ride, PaceStyle.SPEED, UnitSystem.METRIC))
            assertEquals("km/h", paceUnit(PaceStyle.SPEED, UnitSystem.METRIC))
            assertEquals("18.6", formatPaceFigure(ride, PaceStyle.SPEED, UnitSystem.IMPERIAL))
            assertEquals("mph", paceUnit(PaceStyle.SPEED, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a swim reads as a pace per hundred metres, or per hundred yards`() =
        withLocale(Locale.UK) {
            val swim = paceFor(centimetres = 40_000, seconds = 420)

            assertEquals("1:45", formatPaceFigure(swim, PaceStyle.SWIM_PACE, UnitSystem.METRIC))
            assertEquals("/100 m", paceUnit(PaceStyle.SWIM_PACE, UnitSystem.METRIC))
            assertEquals("1:36", formatPaceFigure(swim, PaceStyle.SWIM_PACE, UnitSystem.IMPERIAL))
            assertEquals("/100 yd", paceUnit(PaceStyle.SWIM_PACE, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a pace improvement is the difference of the two paces as shown`() =
        withLocale(Locale.UK) {
            val fiveK = paceFor(centimetres = 500_000, seconds = 1_634)
            val tenK = paceFor(centimetres = 1_000_000, seconds = 3_100)

            assertEquals("0:17", formatPaceChange(fiveK, tenK, PaceStyle.PACE, UnitSystem.METRIC))
        }

    @Test
    fun `a speed improvement is the difference of the two speeds as shown`() =
        withLocale(Locale.UK) {
            val slower = paceFor(centimetres = 2_850_000, seconds = 3_600)
            val faster = paceFor(centimetres = 4_000_000, seconds = 4_800)

            assertEquals("1.5", formatPaceChange(slower, faster, PaceStyle.SPEED, UnitSystem.METRIC))
        }

    @Test
    fun `a change too small to show is no change at all`() =
        withLocale(Locale.UK) {
            val previous = paceFor(centimetres = 500_000, seconds = 1_500)
            val current = paceFor(centimetres = 1_000_000, seconds = 2_999)

            assertEquals(null, formatPaceChange(previous, current, PaceStyle.PACE, UnitSystem.METRIC))
            assertEquals(null, formatPaceChange(previous, current, PaceStyle.SPEED, UnitSystem.METRIC))
        }

    @Test
    fun `a speed follows the locale's decimal separator`() =
        withLocale(Locale.FRANCE) {
            val ride = paceFor(centimetres = 4_000_000, seconds = 4_800)

            assertEquals("30,0", formatPaceFigure(ride, PaceStyle.SPEED, UnitSystem.METRIC))
        }

    /** The pace the record would be ranked on. */
    private fun paceFor(
        centimetres: Long,
        seconds: Long,
    ): Long = checkNotNull(paceOf(durationSeconds = seconds, distanceCentimetres = centimetres))
}
