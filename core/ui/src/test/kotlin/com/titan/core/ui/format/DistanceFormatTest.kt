package com.titan.core.ui.format

import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.validation.SetValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** The distance formatter, in a pinned locale. */
@RunWith(RobolectricTestRunner::class)
class DistanceFormatTest {

    @Test
    fun `a run is kilometres, or miles`() =
        withLocale(Locale.UK) {
            assertEquals("5.2 km", formatDistance(520_000, UnitSystem.METRIC))
            assertEquals("3.23 mi", formatDistance(520_000, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a short distance reads in the short unit rather than as a fraction of a long one`() =
        withLocale(Locale.UK) {
            assertEquals("100 m", formatDistance(10_000, UnitSystem.METRIC))
            assertEquals("400 m", formatDistance(40_000, UnitSystem.METRIC))
            assertEquals("109 yd", formatDistance(10_000, UnitSystem.IMPERIAL))
        }

    @Test
    fun `the unit switches at a kilometre, and at half a mile`() =
        withLocale(Locale.UK) {
            assertEquals(DistanceUnit.METRE, UnitSystem.METRIC.distanceUnitFor(99_000))
            assertEquals(DistanceUnit.KILOMETRE, UnitSystem.METRIC.distanceUnitFor(100_000))
            assertEquals(DistanceUnit.YARD, UnitSystem.IMPERIAL.distanceUnitFor(80_000))
            assertEquals(DistanceUnit.MILE, UnitSystem.IMPERIAL.distanceUnitFor(80_467 + 1))
        }

    @Test
    fun `a distance that would round up to the next unit is already shown in it`() =
        withLocale(Locale.UK) {
            assertEquals("1 km", formatDistance(99_990, UnitSystem.METRIC))
            assertEquals("999 m", formatDistance(99_949, UnitSystem.METRIC))
            assertEquals("0.5 mi", formatDistance(80_422, UnitSystem.IMPERIAL))
            assertEquals("879 yd", formatDistance(80_421, UnitSystem.IMPERIAL))
        }

    @Test
    fun `the short units carry no decimals`() =
        withLocale(Locale.UK) {
            assertEquals("437 yd", formatDistance(40_000, UnitSystem.IMPERIAL))
            assertEquals("25 m", formatDistance(2_500, UnitSystem.METRIC))
        }

    @Test
    fun `a marathon is the distance it is meant to be`() =
        withLocale(Locale.UK) {
            assertEquals("42.2 km", formatDistance(4_219_500, UnitSystem.METRIC))
            assertEquals("26.22 mi", formatDistance(4_219_500, UnitSystem.IMPERIAL))
        }

    @Test
    fun `every conversion factor is exact by definition`() {
        assertEquals(91.44, DistanceUnit.YARD.centimetres, 0.0)
        assertEquals(160_934.4, DistanceUnit.MILE.centimetres, 0.0)
        assertEquals(DistanceUnit.MILE.centimetres, DistanceUnit.YARD.centimetres * 1_760, 1e-9)
        assertEquals(100_000.0, DistanceUnit.KILOMETRE.centimetres, 0.0)
    }

    @Test
    fun `the suffix and the value can be drawn separately`() =
        withLocale(Locale.UK) {
            assertEquals("5.2", formatDistanceValue(520_000, UnitSystem.METRIC))
            assertEquals("km", distanceSuffix(520_000, UnitSystem.METRIC))
            assertEquals("m", distanceSuffix(40_000, UnitSystem.METRIC))
        }

    @Test
    fun `the decimal separator follows the device locale`() =
        withLocale(Locale.FRANCE) {
            assertEquals("5,2\u202Fkm", formatDistance(520_000, UnitSystem.METRIC))
        }

    @Test
    fun `a typed distance becomes the centimetres it names`() =
        withLocale(Locale.UK) {
            assertEquals(520_000L, parseDistanceCentimetres("5.2", DistanceUnit.KILOMETRE))
            assertEquals(40_000L, parseDistanceCentimetres("400", DistanceUnit.METRE))
            assertEquals(160_934L, parseDistanceCentimetres("1", DistanceUnit.MILE))
        }

    @Test
    fun `a typed distance is stored as the value its own field will show back`() =
        withLocale(Locale.UK) {
            assertEquals(2_600L, parseDistanceCentimetres("25.5", DistanceUnit.METRE))
            assertEquals("26", formatDistanceValue(2_600L, DistanceUnit.METRE))
            assertEquals(2_600L, parseDistanceCentimetres("26", DistanceUnit.METRE))
        }

    @Test
    fun `malformed input is refused rather than half-read`() =
        withLocale(Locale.UK) {
            listOf("", "abc", "5 km", "5..2", "-").forEach { input ->
                assertNull(
                    "`$input` should not parse as a distance",
                    parseDistanceCentimetres(input, DistanceUnit.KILOMETRE),
                )
            }
        }

    @Test
    fun `an out-of-range distance parses, and is refused by SetValidator instead`() =
        withLocale(Locale.UK) {
            val absurd = parseDistanceCentimetres("100000", DistanceUnit.KILOMETRE)

            assertEquals(10_000_000_000L, absurd)
            assertFalse(SetValidator.validate(strengthSet(distance = absurd)).isValid)
        }
}
