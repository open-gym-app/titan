package com.titan.core.ui.format

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.theme.TitanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** Changing the unit setting updates every displayed value. */
@RunWith(RobolectricTestRunner::class)
class AmbientUnitSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val unitSystem = mutableStateOf(UnitSystem.METRIC)

    @Test
    fun `every formatter repaints when the unit system changes under it`() {
        withLocale(Locale.UK) {
            composeTestRule.setContent {
                val units by unitSystem
                TitanTheme(unitSystem = units) {
                    Column {
                        Text(formatWeight(102_500_000))
                        Text(formatVolume(4_820_000_000))
                        Text(formatDistance(520_000))
                    }
                }
            }

            assertDisplayed("102.5 kg", "4,820 kg", "5.2 km")

            unitSystem.value = UnitSystem.IMPERIAL
            composeTestRule.waitForIdle()

            assertDisplayed("225.97 lb", "10,626 lb", "3.23 mi")
        }
    }

    @Test
    fun `a value shown in the short distance unit follows the switch too`() {
        withLocale(Locale.UK) {
            composeTestRule.setContent {
                val units by unitSystem
                TitanTheme(unitSystem = units) { Text(formatDistance(40_000)) }
            }

            assertDisplayed("400 m")

            unitSystem.value = UnitSystem.IMPERIAL
            composeTestRule.waitForIdle()

            assertDisplayed("437 yd")
        }
    }

    private fun assertDisplayed(vararg texts: String) {
        texts.forEach { composeTestRule.onNodeWithText(it).assertIsDisplayed() }
    }
}
