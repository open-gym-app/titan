package com.titan.core.ui.format

import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.validation.BodyMeasurementValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** The circumference formatter, in a pinned locale. */
@RunWith(RobolectricTestRunner::class)
class LengthFormatTest {

    @Test
    fun `a metric tape reads in centimetres and an imperial one in inches`() =
        withLocale(Locale.UK) {
            assertEquals("102 cm", formatLength(CHEST_MM, UnitSystem.METRIC))
            assertEquals("40.2 in", formatLength(CHEST_MM, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a whole measurement loses its trailing zero`() =
        withLocale(Locale.UK) {
            assertEquals("102", formatLengthValue(1_020, UnitSystem.METRIC))
            assertEquals("0", formatLengthValue(0, UnitSystem.METRIC))
        }

    @Test
    fun `one decimal, and no more`() =
        withLocale(Locale.UK) {
            assertEquals("82.3", formatLengthValue(823, UnitSystem.METRIC))
            assertEquals("32.4", formatLengthValue(823, UnitSystem.IMPERIAL))
        }

    @Test
    fun `it is not the distance formatter`() =
        withLocale(Locale.UK) {
            assertEquals("102 cm", formatLength(CHEST_MM, UnitSystem.METRIC))
            assertEquals("40.2 in", formatLength(CHEST_MM, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a typed measurement comes back as millimetres`() =
        withLocale(Locale.UK) {
            assertEquals(1_020, parseLengthMillimetres("102", UnitSystem.METRIC))
            assertEquals(1_021, parseLengthMillimetres("40.2", UnitSystem.IMPERIAL))
        }

    @Test
    fun `anything that is not a number is null, whatever its magnitude`() =
        withLocale(Locale.UK) {
            assertNull(parseLengthMillimetres("", UnitSystem.METRIC))
            assertNull(parseLengthMillimetres("wide", UnitSystem.METRIC))
            assertEquals(
                BodyMeasurementValidator.CIRCUMFERENCE_MAX_MM * 2,
                parseLengthMillimetres("1000", UnitSystem.METRIC),
            )
        }

    @Test
    fun `everything the formatter renders parses back to the same string`() =
        withLocale(Locale.UK) {
            UnitSystem.entries.forEach { unitSystem ->
                (MIN_BODY_MM..MAX_BODY_MM).forEach { millimetres ->
                    val rendered = formatLengthValue(millimetres, unitSystem)
                    val parsed = requireNotNull(parseLengthMillimetres(rendered, unitSystem))
                    assertEquals(rendered, formatLengthValue(parsed, unitSystem))
                }
            }
        }

    @Test
    fun `a typed measurement renders back to what was typed`() =
        withLocale(Locale.UK) {
            (MIN_BODY_MM..MAX_BODY_MM).forEach { millimetres ->
                val typed = formatLengthValue(millimetres, UnitSystem.METRIC)
                assertEquals(millimetres, parseLengthMillimetres(typed, UnitSystem.METRIC))
            }
        }

    @Test
    fun `the decimal separator follows the locale, in both directions`() {
        withLocale(Locale.FRANCE) {
            assertEquals("40,2", formatLengthValue(1_021, UnitSystem.IMPERIAL))
            assertEquals(1_021, parseLengthMillimetres("40,2", UnitSystem.IMPERIAL))
            assertEquals(1_021, parseLengthMillimetres("40.2", UnitSystem.IMPERIAL))
        }
    }

    private companion object {
        /** A 102 cm chest, in the millimetres the schema stores. */
        const val CHEST_MM = 1_020

        /** A wrist. */
        const val MIN_BODY_MM = 100

        /** A very large thigh, and past any chest. */
        const val MAX_BODY_MM = 1_500
    }
}
