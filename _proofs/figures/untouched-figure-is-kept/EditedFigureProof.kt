// proof:target core/ui
package com.titan.core.ui.format

import com.titan.core.domain.model.UnitSystem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.random.Random

/** `figures/untouched-figure-is-kept` with the app's own formats, in the app's locales and one with other digits. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class EditedFigureProof {

    private val device = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(device)

    @Test
    fun `an untouched field gives back what is stored`() {
        val random = Random(1)
        for (language in listOf("en", "es", "fr", "pt-BR", "ar-EG")) {
            Locale.setDefault(Locale.forLanguageTag(language))
            for (units in UnitSystem.entries) {
                repeat(3_000) {
                    kept(random.nextLong(10_000_000_001), { formatWeightValue(it, units) }, { parseWeightMilligrams(it, units) })
                    kept(random.nextLong(100_000_001), { formatDistanceEntry(it, units.distanceEntryUnit) }) {
                        parseDistanceCentimetres(it, units.distanceEntryUnit)
                    }
                    kept(random.nextLong(1_000_001), { formatElevationValue(it, units) }, { parseElevationCentimetres(it, units) })
                    kept(random.nextInt(3_001), { formatLengthValue(it, units) }, { parseLengthMillimetres(it, units) })
                }
            }
        }
    }

    private fun <T : Any> kept(stored: T, show: (T) -> String, parse: (String) -> T?) {
        assertEquals(stored, editedFigure(show(stored), stored, show, parse))
        assertEquals(stored, editedFigure(" ${show(stored)} ", stored, show, parse))
        assertEquals(parse("7"), editedFigure("7", stored.takeIf { show(it) != "7" }, show, parse))
        assertEquals(null, editedFigure("", stored, show, parse))
    }
}
