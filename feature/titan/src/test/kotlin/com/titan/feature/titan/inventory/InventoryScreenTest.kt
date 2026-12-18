package com.titan.feature.titan.inventory

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.InventorySort
import com.titan.core.ui.theme.TitanTheme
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

    /** Brings [description]'s cell into the grid's composition: cells off screen are not there yet. */
    private fun cell(description: String) =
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
    fun `each slot button says what it wears, or that it is empty, and filters the bag`() {
        show(previewInventory())

        composeTestRule.onNodeWithContentDescription("Head: Beanie").assertIsNotSelected().performClick()
        composeTestRule.onNodeWithContentDescription("Neck: nothing worn").performClick()

        assertEquals(
            listOf<InventoryEvent>(InventoryEvent.SelectSlot(GearSlot.HEAD), InventoryEvent.SelectSlot(GearSlot.NECK)),
            events,
        )
    }

    @Test
    fun `the selected slot reads as selected, and a second tap shows every slot again`() {
        show(previewInventory(slot = GearSlot.HEAD))

        composeTestRule.onNodeWithContentDescription("Head: Beanie").assertIsSelected().performClick()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.SelectSlot(null)), events)
    }

    @Test
    fun `from another tab a slot button filters to its slot, even the one last filtered to`() {
        show(previewInventory(InventoryTab.BACKDROPS, slot = GearSlot.HEAD))

        composeTestRule.onNodeWithContentDescription("Head: Beanie").assertIsNotSelected().performClick()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.SelectSlot(GearSlot.HEAD)), events)
    }

    @Test
    fun `the chips count the collection per slot and filter it`() {
        show(previewInventory())

        cell("All, 7 of 29 found").assertIsSelected()
        cell("Head, 4 of 6 found").performClick()
        cell("Sort by Recent").performClick()

        assertEquals(
            listOf(InventoryEvent.SelectSlot(GearSlot.HEAD), InventoryEvent.SelectSort(InventorySort.RECENT)),
            events,
        )
    }

    @Test
    fun `a cell says its slot, rarity, worn and new, and a piece not found says only its slot`() {
        show(previewInventory())

        cell("Beanie, Head, Common, Worn").assertIsSelected()
        cell("Horned helmet, Head, Rare, New").assertIsNotSelected().performClick()
        // The cape is found: the backpack, the yoga mat, the wings and the jetpack are not, all alike.
        composeTestRule.onNode(
            hasScrollToIndexAction(),
        ).performScrollToNode(hasContentDescription("Back, Not found yet"))
        composeTestRule.onAllNodesWithContentDescription("Back, Not found yet")[0].assertExists()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.Open("helmet")), events)
    }

    @Test
    fun `the sheet previews the piece, says where it came from, and equips it`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                val inventory = previewInventory(sheet = Gear.MONOCLE.key)
                PieceSheetContent(inventory.sheet!!, "Brick", inventory.look, events::add)
            }
        }

        composeTestRule.onNodeWithContentDescription("Brick with Monocle").assertExists()
        composeTestRule.onNodeWithText("RARE · EYES").assertExists()
        composeTestRule.onNodeWithText("Achievement: Ten workouts in", substring = true).assertExists()
        composeTestRule.onNodeWithText("Remove").performClick()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.Remove("monocle")), events)
    }

    @Test
    fun `a piece not worn is equipped from its sheet, its level said`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                val inventory = previewInventory(sheet = Gear.HELMET.key)
                PieceSheetContent(inventory.sheet!!, "Brick", inventory.look, events::add)
            }
        }

        composeTestRule.onNodeWithText("Dropped at level 12", substring = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Equip Horned helmet").performClick()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.Equip("helmet")), events)
    }

    @Test
    fun `a piece not found yet keeps its name and its way in to itself`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                val inventory = previewInventory(sheet = Gear.JETPACK.key)
                PieceSheetContent(inventory.sheet!!, "Brick", inventory.look, events::add)
            }
        }

        composeTestRule.onNodeWithText("Not found yet").assertExists()
        composeTestRule.onNodeWithText("Jetpack").assertDoesNotExist()
        composeTestRule.onNodeWithText("Epic", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Equip").assertDoesNotExist()
    }

    @Test
    fun `a stocked food feeds, an empty one says so and offers nothing`() {
        show(previewInventory(InventoryTab.FOOD))

        cell("Steak, Fuel +40, 1 left").assertExists()
        cell("Feed Steak").performClick()
        cell("Rice, None left").assertExists()
        composeTestRule.onNodeWithContentDescription("Feed Rice").assertDoesNotExist()

        assertEquals(listOf<InventoryEvent>(InventoryEvent.Feed("steak")), events)
    }

    @Test
    fun `back goes back`() {
        show(previewInventory())

        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }
}
