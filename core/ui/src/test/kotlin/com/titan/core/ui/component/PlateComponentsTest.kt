package com.titan.core.ui.component

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.plate.PlateCount
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.ui.theme.TitanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The barbell and its legend, from hand-built loadings. */
@RunWith(RobolectricTestRunner::class)
class PlateComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val metricRack = PlateInventory.METRIC.stock.map { it.weight }

    private val benchLoading = listOf(
        PlateCount(weight = 20_000_000, count = 2),
        PlateCount(weight = 1_250_000, count = 1),
    )

    @Test
    fun `the diagram announces the whole loading as one phrase`() {
        composeTestRule.setContent {
            TitanTheme {
                BarbellDiagram(perSide = benchLoading, denominations = metricRack)
            }
        }

        composeTestRule
            .onNodeWithContentDescription("Barbell loaded with 2 plates of 20 kg, 1 plate of 1.25 kg per side")
            .assertIsDisplayed()
    }

    @Test
    fun `a bar with nothing on it says so rather than saying nothing`() {
        composeTestRule.setContent {
            TitanTheme { BarbellDiagram(perSide = emptyList(), denominations = metricRack) }
        }

        composeTestRule.onNodeWithContentDescription("Barbell with no plates on it").assertIsDisplayed()
    }

    @Test
    fun `the diagram renders in the ambient unit system`() {
        composeTestRule.setContent {
            TitanTheme(unitSystem = UnitSystem.IMPERIAL) {
                BarbellDiagram(
                    perSide = listOf(PlateCount(weight = PlateInventory.IMPERIAL.stock.first().weight, count = 1)),
                    denominations = PlateInventory.IMPERIAL.stock.map { it.weight },
                )
            }
        }

        composeTestRule
            .onNodeWithContentDescription("Barbell loaded with 1 plate of 45 lb per side")
            .assertIsDisplayed()
    }

    @Test
    fun `the legend lists a row per size, with its count`() {
        composeTestRule.setContent {
            TitanTheme { PlateLegend(perSide = benchLoading, denominations = metricRack) }
        }

        composeTestRule.onNodeWithText("PER SIDE").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("2 plates of 20 kg").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("1 plate of 1.25 kg").assertIsDisplayed()
    }

    @Test
    fun `the legend draws nothing for a bare bar`() {
        composeTestRule.setContent {
            TitanTheme { PlateLegend(perSide = emptyList(), denominations = metricRack) }
        }

        composeTestRule.onNodeWithText("PER SIDE").assertDoesNotExist()
    }
}
