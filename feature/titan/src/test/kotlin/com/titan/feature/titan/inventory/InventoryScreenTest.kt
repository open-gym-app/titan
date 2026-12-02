package com.titan.feature.titan.inventory

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.tab.SuppliesTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InventoryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<InventoryEvent>()
    private var backs = 0

    /** Brings [description]'s row into the list's composition: rows off screen are not there yet. */
    private fun row(description: String) =
        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription(description)).let {
            composeTestRule.onNodeWithContentDescription(description)
        }

    private fun show(state: InventoryUiState) {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                InventoryScreen(state, events::add, onBack = { backs++ })
            }
        }
    }

    @Test
    fun `a stocked food feeds, an empty one says so and offers nothing`() {
        show(previewInventory())

        composeTestRule.onNodeWithContentDescription("Steak, Fuel +40, 1 left").assertExists()
        composeTestRule.onNodeWithContentDescription("Feed Steak").performClick()
        row("Rice, None left").assertExists()
        composeTestRule.onNodeWithContentDescription("Feed Rice").assertDoesNotExist()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.Feed("steak")), events)
    }

    @Test
    fun `at full fuel there is nothing to feed`() {
        show(previewInventory().copy(fuel = 100, fuelLow = false))

        composeTestRule.onNodeWithContentDescription("Feed Steak").assertDoesNotExist()
    }

    @Test
    fun `worn gear reads as selected, wearing sends the toggle, and locked gear reads its need`() {
        show(previewInventory(SuppliesTab.GEAR))

        composeTestRule.onNodeWithContentDescription("Wear Headband").assertIsSelected()
        row("Wear Crown").assertIsNotSelected().performClick()
        row("Chalk, Level 20").assertExists()
        composeTestRule.onNodeWithContentDescription("Wear Chalk").assertDoesNotExist()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.ToggleGear("crown")), events)
    }

    @Test
    fun `an owned place reads what it enables and can be made home`() {
        show(previewInventory(SuppliesTab.HABITAT))

        composeTestRule.onNodeWithContentDescription("Track, Walk · Run").assertExists()
        row("Move in to Ring").assertIsSelected()
        row("Move in to Pool").performClick()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.ToggleHome("pool")), events)
    }

    @Test
    fun `back goes back`() {
        show(previewInventory())

        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }
}
