package com.titan.feature.titan.tab

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.ui.component.titan.TitanLook
import com.titan.core.ui.component.titan.TitanLookKey
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.dock.AnimatedTitanDock
import com.titan.feature.titan.dock.TitanDockUiState
import com.titan.feature.titan.inventory.InventoryScreen
import com.titan.feature.titan.inventory.PieceSheetContent
import com.titan.feature.titan.inventory.previewInventory
import com.titan.feature.titan.roster.RosterScreen
import com.titan.feature.titan.roster.RosterTitan
import com.titan.feature.titan.roster.RosterUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every titan a screen draws is that titan: its species form and the gear it wears. Each sprite,
 * and each inventory slot (its piece drawn as the form wears it), carries the look it was drawn
 * with ([TitanLookKey]), so a path that falls back to the generic dumbbell, or leaves the gear
 * off, fails here.
 */
@RunWith(RobolectricTestRunner::class)
class TitanLookTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `the tab, a drop's reveal and the evolution dialog all draw the titan's form in its gear`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                TitanTabScreen(
                    previewTitan().copy(
                        speciesId = SPECIES,
                        form = ADULT,
                        worn = WORN,
                        drops = listOf(UnseenDrop("level:30", Gear.JETPACK.key, 0)),
                        evolution = ADULT,
                    ),
                    onEvent = {},
                    onOpenInventory = {},
                )
            }
        }

        val looks = looks()
        // The stage, the reveal and the dialog.
        assertTrue("$looks", looks.size >= DRAWN)
        looks.forEach { look ->
            assertEquals("$look", SPECIES, look.form?.speciesId)
            assertTrue("$look", look.gear.containsAll(WORN))
        }
        // The reveal wears the new piece with the rest.
        assertTrue("$looks", looks.any { Gear.JETPACK.key in it.gear })
    }

    @Test
    fun `an evolved titan with no nickname is named by the form it was and the form it is`() {
        val juvenile = PetForm("plate_tortoise", PetStage.JUVENILE, null)
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                EvolutionDialog(
                    nickname = null,
                    speciesId = "plate_tortoise",
                    from = PetForm("plate_tortoise", PetStage.HATCHLING, null),
                    form = juvenile,
                    look = TitanLook(juvenile, emptyList(), steadfast = false),
                    onSeen = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Plate hatchling is now Plate tortoise.").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h360dp")
    fun `the evolution dialog keeps its button in a short window`() {
        val titan = PetForm(SPECIES, PetStage.TITAN, PetBranch.POWER)
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                EvolutionDialog("Brick", SPECIES, ADULT, titan, TitanLook(titan, emptyList(), steadfast = true)) {}
            }
        }

        composeTestRule.onNodeWithText("Great").assertHeightIsAtLeast(BUTTON_HEIGHT.dp)
    }

    @Test
    fun `the roster draws every titan in its own form and its own gear`() {
        val other = PetForm("atlas", PetStage.HATCHLING, null)
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                RosterScreen(
                    RosterUiState.Ready(
                        listOf(
                            RosterTitan(1, SPECIES, "Brick", 30, PetStage.ADULT, PetBranch.POWER, 60, true, WORN, ADULT),
                            RosterTitan(2, "atlas", null, 1, PetStage.HATCHLING, null, 80, false, emptyList(), other),
                        ),
                    ),
                    onEvent = {},
                    onBack = {},
                )
            }
        }

        assertEquals(
            setOf(TitanLook(ADULT, WORN, steadfast = false), TitanLook(other, emptyList(), steadfast = false)),
            looks().toSet(),
        )
    }

    @Test
    fun `the offer after a hatch draws the newcomer in its own form`() {
        val other = PetForm("atlas", PetStage.HATCHLING, null)
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                TitanTabScreen(
                    previewTitan().copy(
                        speciesId = SPECIES,
                        form = ADULT,
                        worn = WORN,
                        offer = TitanTabUiState.TitanCard(2, "atlas", null, 1, emptyList(), other),
                    ),
                    onEvent = {},
                    onOpenInventory = {},
                )
            }
        }

        val looks = looks()
        assertTrue("$looks", looks.any { it.form == other && it.gear.isEmpty() })
        assertTrue("$looks", looks.filter { it.form == ADULT }.all { it.gear.containsAll(WORN) })
    }

    @Test
    fun `the dock draws the titan's form in its gear`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                AnimatedTitanDock(
                    TitanDockUiState.Shown(
                        petId = 1,
                        speciesId = SPECIES,
                        name = "Brick",
                        level = 30,
                        activity = TitanActivity.WALK,
                        habitat = null,
                        fuel = 60,
                        hungry = false,
                        gear = WORN,
                        form = ADULT,
                    ),
                    onOpen = {},
                )
            }
        }

        assertEquals(listOf(TitanLook(ADULT, WORN, steadfast = false)), looks().distinct())
    }

    @Test
    fun `the inventory's stage and every slot draw the titan's form in its gear`() {
        val inventory = previewInventory().copy(speciesId = SPECIES, form = ADULT)
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                InventoryScreen(inventory, onEvent = {}, onBack = {})
            }
        }

        val looks = looks()
        // The stage, and the five slot buttons, each piece drawn as the form wears it.
        assertEquals("$looks", 1 + GearSlot.entries.size, looks.size)
        assertEquals(setOf(inventory.look), looks.toSet())
        assertEquals(SPECIES, inventory.look.form?.speciesId)
        assertTrue("$looks", inventory.worn.isNotEmpty())
    }

    @Test
    fun `a piece's sheet draws the titan's form wearing the piece`() {
        val inventory = previewInventory(sheet = Gear.HELMET.key).copy(speciesId = SPECIES, form = ADULT)
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                PieceSheetContent(inventory.sheet!!, "Brick", inventory.look) {}
            }
        }

        val look = looks().single()
        assertEquals(ADULT, look.form)
        assertTrue("$look", Gear.HELMET.key in look.gear)
    }

    private fun looks(): List<TitanLook> =
        composeTestRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(TitanLookKey), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.look() }

    private fun SemanticsNode.look(): TitanLook = config[TitanLookKey]

    private companion object {
        /** A text button's least height. */
        const val BUTTON_HEIGHT = 40

        const val SPECIES = "box_frog"
        val ADULT = PetForm(SPECIES, PetStage.ADULT, PetBranch.FLOW)
        val WORN = listOf(Gear.CROWN.key, Gear.SHADES.key, Gear.SCARF.key)

        /** The stage, the reveal and the dialog, at the least. */
        const val DRAWN = 3
    }
}
