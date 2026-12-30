package com.titan.feature.history.plate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateStock
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.plate.component.EquipmentPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The two things on the calculator that are opened. */
@RunWith(RobolectricTestRunner::class)
class PlateEditorsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<PlateCalculatorEvent>()

    private fun setContent(
        sheet: PlateCalculatorSheet,
        target: Long = 100_000_000,
        preferences: UserPreferences = UserPreferences(),
    ) {
        composeTestRule.setContent {
            TitanTheme(theme = ThemePreference.LIGHT, unitSystem = preferences.unitSystem) {
                PlateCalculatorScreen(
                    state = PlateCalculatorUiState(
                        target = target,
                        preferences = preferences,
                        sheet = sheet,
                    ),
                    onEvent = events::add,
                    onBack = {},
                )
            }
        }
    }

    /** The editor's contents, with the sheet around them left out. */
    private fun setEquipmentContent(
        preferences: UserPreferences,
        message: String? = null,
    ) {
        composeTestRule.setContent {
            TitanTheme(theme = ThemePreference.LIGHT, unitSystem = preferences.unitSystem) {
                EquipmentPanel(
                    barWeight = preferences.barWeight,
                    inventory = preferences.plates,
                    onBarWeightChange = { events += PlateCalculatorEvent.BarWeightSelected(it) },
                    onPairsChange = { weight, pairs ->
                        events += PlateCalculatorEvent.PlatePairsSelected(weight, pairs)
                    },
                    onReset = { events += PlateCalculatorEvent.InventoryReset },
                    message = message,
                )
            }
        }
    }

    @Test
    fun `the target field opens on the current weight and commits on Set`() {
        setContent(PlateCalculatorSheet.TARGET)

        composeTestRule.onNodeWithText("100").assertIsDisplayed()

        composeTestRule.onNodeWithText("100").performTextReplacement("142.5")
        composeTestRule.onNodeWithText("Set").performClick()

        assertEquals(listOf(PlateCalculatorEvent.TargetEntered(142_500_000)), events)
    }

    @Test
    fun `a target that is not a weight cannot be committed`() {
        setContent(PlateCalculatorSheet.TARGET)

        composeTestRule.onNodeWithText("100").performTextReplacement("heavy")
        composeTestRule.onNodeWithText("Enter a weight above zero").assertIsDisplayed()

        composeTestRule.onNodeWithText("Set").performClick()

        assertTrue(events.isEmpty())
    }

    @Test
    fun `the field reads in the unit the user lifts in`() {
        setContent(
            sheet = PlateCalculatorSheet.TARGET,
            target = 102_058_283,
            preferences = UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = 20_411_657),
        )

        composeTestRule.onNodeWithText("Weight (lb)").assertIsDisplayed()
        composeTestRule.onNodeWithText("225").assertIsDisplayed()
    }

    @Test
    fun `committing the target untouched in pounds leaves it as it was`() {
        setContent(
            sheet = PlateCalculatorSheet.TARGET,
            target = 100_000_000,
            preferences = UserPreferences(unitSystem = UnitSystem.IMPERIAL),
        )

        composeTestRule.onNodeWithText("Set").performClick()

        assertEquals(listOf(PlateCalculatorEvent.TargetEntered(100_000_000)), events)
    }

    @Test
    fun `the editor lists every size the rack knows, switched on or not`() {
        setEquipmentContent(threeSizeRack())

        composeTestRule.onNodeWithText("BAR").assertIsDisplayed()
        composeTestRule.onNodeWithText("PLATES · PAIRS ON THE RACK").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("One more pair of 25 kg").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("One more pair of 2.5 kg").assertIsDisplayed()
    }

    @Test
    fun `a plate stepper reports the new count, not the change`() {
        setEquipmentContent(threeSizeRack())

        composeTestRule.onNodeWithContentDescription("One fewer pair of 25 kg").performClick()

        assertEquals(
            listOf(PlateCalculatorEvent.PlatePairsSelected(weight = 25_000_000, pairs = 5)),
            events,
        )
    }

    @Test
    fun `a size switched off cannot go below none`() {
        setEquipmentContent(threeSizeRack())

        composeTestRule.onNodeWithContentDescription("One fewer pair of 2.5 kg").performClick()

        assertEquals(
            listOf(PlateCalculatorEvent.PlatePairsSelected(weight = 2_500_000, pairs = 0)),
            events,
        )
    }

    @Test
    fun `a bar preset is one press, and the stepper covers everything between them`() {
        setEquipmentContent(threeSizeRack())

        composeTestRule.onNodeWithText("15 kg").performClick()
        composeTestRule.onNodeWithContentDescription("Heavier bar").performClick()

        assertEquals(
            listOf(
                PlateCalculatorEvent.BarWeightSelected(15_000_000),
                PlateCalculatorEvent.BarWeightSelected(22_500_000),
            ),
            events,
        )
    }

    @Test
    fun `the bar cannot be stepped down to nothing`() {
        setEquipmentContent(threeSizeRack(barWeight = 2_500_000))

        composeTestRule.onNodeWithContentDescription("Lighter bar").performClick()

        assertEquals(listOf(PlateCalculatorEvent.BarWeightSelected(2_500_000)), events)
    }

    @Test
    fun `a bar lighter than one increment is not made heavier by the lighter button`() {
        setEquipmentContent(threeSizeRack(barWeight = 2_000_000))

        composeTestRule.onNodeWithContentDescription("Lighter bar").performClick()

        assertEquals(listOf(PlateCalculatorEvent.BarWeightSelected(2_000_000)), events)
    }

    @Test
    fun `a failed write is said inside the editor`() {
        setEquipmentContent(threeSizeRack(), message = "Could not save your equipment")

        composeTestRule.onNodeWithText("Could not save your equipment").assertIsDisplayed()
    }

    @Test
    fun `the standard set is one press away`() {
        setEquipmentContent(threeSizeRack())

        composeTestRule.onNodeWithText("Use the standard set").performClick()

        assertEquals(listOf(PlateCalculatorEvent.InventoryReset), events)
    }

    /** A rack of three sizes, one of them switched off. */
    private fun threeSizeRack(barWeight: Long = 20_000_000) =
        UserPreferences(
            barWeight = barWeight,
            plateInventory = PlateInventory.of(
                listOf(
                    PlateStock(weight = 25_000_000, pairs = 6),
                    PlateStock(weight = 5_000_000, pairs = 2),
                    PlateStock(weight = 2_500_000, pairs = 0),
                ),
            ),
        )
}
