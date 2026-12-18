package com.titan.feature.titan.roster

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RosterScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<RosterEvent>()

    private fun show(state: RosterUiState) {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { RosterScreen(state, events::add, onBack = {}) }
        }
    }

    @Test
    fun `each titan is read whole, the active one as active and selected`() {
        show(RosterUiState.Ready(PREVIEW_ROSTER))

        composeTestRule
            .onNodeWithContentDescription("Brick, active titan, level 14, Juvenile, fuel 62 of 100")
            .assertIsSelected()
        composeTestRule
            .onNodeWithContentDescription("Splits treefrog, level 31, Adult · Flow, fuel 18 of 100")
            .assertIsNotSelected()
    }

    @Test
    fun `tapping another titan makes it active, and says so to a screen reader`() {
        show(RosterUiState.Ready(PREVIEW_ROSTER))

        val atlas = composeTestRule.onNodeWithContentDescription("level 1, Hatchling", substring = true)
        atlas.assert(
            SemanticsMatcher("labelled Make active") {
                it.config.getOrNull(SemanticsActions.OnClick)?.label == "Make active"
            },
        )
        atlas.performClick()
        // The active titan is already the one: tapping it does nothing.
        composeTestRule.onNodeWithContentDescription("Brick, active titan", substring = true).performClick()

        assertEquals(listOf<RosterEvent>(RosterEvent.Select(3)), events)
    }

    @Test
    fun `release is named by its titan and asks first`() {
        show(RosterUiState.Ready(PREVIEW_ROSTER, releasing = PREVIEW_ROSTER.first()))

        composeTestRule.onNodeWithContentDescription("Release Brick").performClick()
        composeTestRule.onNodeWithText("Release Brick?").assertExists()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.onNodeWithText("Release").performClick()

        assertEquals(
            listOf(RosterEvent.StartRelease(1), RosterEvent.CancelRelease, RosterEvent.ConfirmRelease),
            events,
        )
    }

    @Test
    fun `the release question tells two titans of one name apart by level`() {
        val old = PREVIEW_ROSTER.first().copy(name = null, worn = emptyList())
        val young = old.copy(petId = 9, level = 12, active = false)
        show(RosterUiState.Ready(listOf(old, young), releasing = young))

        composeTestRule
            .onNode(hasText("Lvl 12 · Juvenile") and hasAnyAncestor(isDialog()))
            .assertExists()
    }

    @Test
    fun `with no titan the roster says how to get one`() {
        show(RosterUiState.Ready(emptyList()))

        composeTestRule.onNodeWithText("No titans yet").assertExists()
    }

    @Test
    fun `with one titan the roster says how to keep a second`() {
        show(RosterUiState.Ready(PREVIEW_ROSTER.take(1)))

        composeTestRule.onNodeWithText("Hatch another egg to keep a second titan", substring = true).assertExists()
    }
}
