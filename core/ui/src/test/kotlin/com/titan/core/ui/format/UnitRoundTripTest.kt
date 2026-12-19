package com.titan.core.ui.format

import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.milligramsPerUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * The property the whole package exists to hold: a value the user entered reads back as the value the user entered, in
 * either unit system and in any locale.
 */
@RunWith(RobolectricTestRunner::class)
class UnitRoundTripTest {

    private val locales = listOf(Locale.UK, Locale.FRANCE, Locale.forLanguageTag("fa-IR"))

    @Test
    fun `a loadable weight survives being displayed and typed back in`() {
        forEachLocaleAndSystem { locale, units ->
            loadableWeights(units).forEach { weight ->
                val milligrams = weightToMilligrams(weight, units)
                val displayed = formatWeightValue(milligrams, units)
                val reparsed = parseWeightMilligrams(displayed, units)

                assertEquals(
                    "$weight ${units.weightSuffix} did not survive the round trip in $locale",
                    displayed,
                    reparsed?.let { formatWeightValue(it, units) },
                )
            }
        }
    }

    @Test
    fun `a loadable weight reaches storage as exactly the same milligrams it left`() {
        forEachLocaleAndSystem { locale, units ->
            loadableWeights(units).forEach { weight ->
                val milligrams = weightToMilligrams(weight, units)
                val stored = parseWeightMilligrams(formatWeightValue(milligrams, units), units)

                assertEquals(
                    "$weight ${units.weightSuffix} drifted in $locale",
                    milligrams,
                    stored,
                )
            }
        }
    }

    @Test
    fun `a trip through the other unit system never costs a plate`() {
        forEachLocaleAndSystem { locale, units ->
            val other = if (units == UnitSystem.METRIC) UnitSystem.IMPERIAL else UnitSystem.METRIC
            loadableWeights(units).forEach { weight ->
                val milligrams = weightToMilligrams(weight, units)
                val viaOther = parseWeightMilligrams(formatWeightValue(milligrams, other), other)!!
                val drift = (viaOther - milligrams).absoluteValue / units.milligramsPerUnit

                assertTrue(
                    "$weight ${units.weightSuffix} drifted $drift via $other in $locale",
                    drift < units.smallestPlateIncrement / TOLERANCE_DIVISOR,
                )
            }
        }
    }

    @Test
    fun `a distance survives being displayed and typed back in`() {
        forEachLocale { locale ->
            DistanceUnit.entries.forEach { unit ->
                distancesIn(unit).forEach { distance ->
                    val centimetres = (distance * unit.centimetres).toLong()
                    val displayed = formatDistanceValue(centimetres, unit)
                    val reparsed = parseDistanceCentimetres(displayed, unit)

                    assertEquals(
                        "$distance ${unit.suffix} did not survive the round trip in $locale",
                        displayed,
                        reparsed?.let { formatDistanceValue(it, unit) },
                    )
                }
            }
        }
    }

    @Test
    fun `a distance reaches storage as the centimetres its own field shows back`() {
        forEachLocale { locale ->
            DistanceUnit.entries.forEach { unit ->
                distancesIn(unit).forEach { distance ->
                    val centimetres = (distance * unit.centimetres).toLong()
                    val stored = parseDistanceCentimetres(formatDistanceValue(centimetres, unit), unit)!!

                    assertEquals(
                        "$distance ${unit.suffix} drifted on the second save in $locale",
                        stored,
                        parseDistanceCentimetres(formatDistanceValue(stored, unit), unit),
                    )
                }
            }
        }
    }

    @Test
    fun `a volume total shows the whole units it holds, in every locale`() {
        forEachLocaleAndSystem { locale, units ->
            listOf(0L, 1L, 999L, 4_820L, 10_626L, 1_234_567L).forEach { displayUnits ->
                val milligrams = weightToMilligrams(displayUnits.toDouble(), units)
                val digits = formatVolumeValue(milligrams, units).filter { it.isDigit() }

                assertEquals(
                    "a volume of $displayUnits ${units.weightSuffix} lost its magnitude in $locale",
                    displayUnits.toString().length,
                    digits.length,
                )
            }
        }
    }

    @Test
    fun `a grouped total is not read back as a fraction of itself`() {
        withLocale(Locale.UK) {
            assertEquals(4_820_000_000L, parseWeightMilligrams("4,820", UnitSystem.METRIC))
            assertEquals(2_500_000L, parseWeightMilligrams("2,5", UnitSystem.METRIC))
            assertEquals(125_000L, parseWeightMilligrams("0,125", UnitSystem.METRIC))
        }
        withLocale(Locale.FRANCE) {
            assertEquals(2_500_000L, parseWeightMilligrams("2,500", UnitSystem.METRIC))
            assertEquals(22_500_000L, parseWeightMilligrams("22.5", UnitSystem.METRIC))
            assertEquals(1_125_000L, parseWeightMilligrams("1.125", UnitSystem.METRIC))
            assertEquals(125_000L, parseWeightMilligrams("0.125", UnitSystem.METRIC))
        }
    }

    /** The distances worth checking in [unit]. */
    private fun distancesIn(unit: DistanceUnit): List<Double> =
        when (unit.fractionDigits) {
            0 -> listOf(0.0, 25.0, 25.5, 100.0, 400.0, 1_609.0)
            else -> listOf(0.0, 0.25, 1.0, 5.25, 21.1, 42.19)
        }

    private fun forEachLocale(block: (Locale) -> Unit) {
        locales.forEach { locale -> withLocale(locale) { block(locale) } }
    }

    private fun forEachLocaleAndSystem(block: (Locale, UnitSystem) -> Unit) {
        forEachLocale { locale -> UnitSystem.entries.forEach { units -> block(locale, units) } }
    }

    private companion object {
        /** Half a step: the widest a value may sit from the grid and still be that value. */
        const val TOLERANCE_DIVISOR = 2.0
    }
}
