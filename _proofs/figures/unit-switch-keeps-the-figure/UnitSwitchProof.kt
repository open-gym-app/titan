// proof:target feature/session
package com.titan.feature.session.active

import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.format.distanceEntryUnit
import com.titan.core.ui.format.parseDistanceCentimetres
import com.titan.core.ui.format.parseElevationCentimetres
import com.titan.core.ui.format.parseWeightMilligrams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.random.Random

/** `figures/unit-switch-keeps-the-figure` for typed figures, both ways. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class UnitSwitchProof {

    @Test
    fun `a switched entry reads within half its last digit of what was typed, and is logged as typed`() {
        val random = Random(1)
        for (from in UnitSystem.entries) {
            for (to in UnitSystem.entries - from) {
                repeat(20_000) {
                    val typed = SetEntry(
                        weight = "${random.nextInt(2_000)}.${random.nextInt(10)}",
                        distance = "${random.nextInt(200)}.${random.nextInt(10)}",
                        elevation = "${random.nextInt(9_000)}",
                    )
                    val shown = typed.inUnits(from, to)
                    near(HALF_WEIGHT_DIGIT, parseWeightMilligrams(typed.weight, from), parseWeightMilligrams(shown.weight, to))
                    near(
                        HALF_DISTANCE_DIGIT,
                        parseDistanceCentimetres(typed.distance, from.distanceEntryUnit),
                        parseDistanceCentimetres(shown.distance, to.distanceEntryUnit),
                    )
                    assertEquals(typed.weightIn(from), shown.weightIn(to))
                    assertEquals(typed.distanceIn(from.distanceEntryUnit), shown.distanceIn(to.distanceEntryUnit))
                    assertEquals(typed.elevationIn(from), shown.elevationIn(to))
                    near(HALF_CLIMB_DIGIT, parseElevationCentimetres(typed.elevation, from), parseElevationCentimetres(shown.elevation, to))
                }
            }
        }
    }

    @Test
    fun `text that is no figure is kept`() {
        for (text in listOf("", "-", "ten")) {
            val typed = SetEntry(weight = text, distance = text, elevation = text, reps = "5")
            assertEquals(typed, typed.inUnits(UnitSystem.METRIC, UnitSystem.IMPERIAL))
        }
    }

    private fun near(bound: Double, typed: Long?, logged: Long?) =
        assertTrue("$typed became $logged", abs(typed!! - logged!!) <= bound + 1)

    private companion object {
        /** Half of 0.01 kg, in milligrams, the coarser of the two digits. */
        const val HALF_WEIGHT_DIGIT = 5_000.0

        /** Half of 0.001 mi, in centimetres. */
        const val HALF_DISTANCE_DIGIT = 80.4672

        /** Half a metre, in centimetres. */
        const val HALF_CLIMB_DIGIT = 50.0
    }
}
