package com.titan.feature.titan.tab

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

private val FOUND: Instant = Instant.parse("2026-11-12T18:00:00Z")

@RunWith(RobolectricTestRunner::class)
class TitanTabScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<TitanTabEvent>()
    private val opened = mutableListOf<String?>()

    private fun show(state: TitanTabUiState) {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                TitanTabScreen(state, events::add, onOpenInventory = { opened += it })
            }
        }
    }

    @Test
    fun `the stage reads as the titan and what it is doing`() {
        show(previewTitan())

        composeTestRule.onNodeWithContentDescription("Brick, Out for a walk").assertExists()
    }

    @Test
    fun `fuel is read with its value, and as low when the titan is hungry`() {
        show(previewTitan())

        composeTestRule.onNodeWithContentDescription("Fuel, low, 22 of 100").performScrollTo()
    }

    @Test
    fun `the stage says since when, and an empty titan says it rests until it eats`() {
        val state = previewTitan().copy(activity = TitanActivity.REST, fuel = 0)
        show(state)

        composeTestRule.onNodeWithText("Out of fuel: resting until it eats", substring = true).assertExists()
        composeTestRule.onNodeWithText("since ${formatTimeOfDay(state.since)}", substring = true).assertExists()
    }

    @Test
    fun `what the titan did before is listed, each bout read as one sentence`() {
        val state = previewTitan()
        show(state)

        state.recent.forEach { bout ->
            val name = bout.activity.name.lowercase().replaceFirstChar(Char::uppercase)
            val from = formatTimeOfDay(bout.startedAt)
            val to = formatTimeOfDay(bout.endedAt)
            composeTestRule.onNodeWithContentDescription("$name from $from to $to").performScrollTo()
        }
    }

    @Test
    fun `a food tile feeds`() {
        show(previewTitan())

        composeTestRule.onNodeWithContentDescription("Steak, 1 left, New").performScrollTo().performClick()

        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.Feed("steak")), events)
    }

    @Test
    fun `a worn gear card still says its slot, and the pieces of a slot are listed under it`() {
        show(previewTitan(SuppliesTab.GEAR))

        composeTestRule.onNodeWithContentDescription("Headband, Head, Worn").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithContentDescription("Monocle, Eyes, Worn").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithContentDescription("Beanie, Head").performScrollTo().assertExists()
        listOf("HEAD", "EYES", "NECK", "BACK", "HANDS").forEach {
            composeTestRule.onNodeWithText(it).performScrollTo().assertExists()
        }
    }

    @Test
    fun `the titan stays on screen while gear is worn from the bottom of the page`() {
        show(previewTitan(SuppliesTab.GEAR))

        composeTestRule.onNodeWithContentDescription("Crown, Head").performScrollTo().performClick()

        composeTestRule.onNodeWithContentDescription("Brick, Out for a walk").assertIsDisplayed()
        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.ToggleGear("crown")), events)
    }

    @Test
    fun `dragging the page up shrinks the stage to its pinned height`() {
        show(previewTitan())
        val stage = composeTestRule.onNodeWithContentDescription("Brick, Out for a walk")
        stage.assertHeightIsEqualTo(190.dp)

        composeTestRule.onRoot().performTouchInput { swipeUp(startY = bottom - 1f, endY = top) }

        stage.assertHeightIsEqualTo(96.dp)
    }

    @Test
    fun `a habitat is chosen as the backdrop, the shown one reads as selected, and a locked one does nothing`() {
        show(previewTitan(SuppliesTab.HABITAT))

        composeTestRule.onNodeWithContentDescription("Ring, Shown").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithContentDescription("Pool, Show").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Summit, Epic drop").performScrollTo().performClick()

        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.ToggleBackdrop("pool")), events)
    }

    @Test
    fun `a drop is revealed over the tab, with its name, rarity and slot, and a tap at rest sees it`() {
        show(previewTitan().copy(drops = listOf(UnseenDrop("level:15", "cape", 0))))

        composeTestRule.onNodeWithContentDescription("New drop: Cape, Rare drop · Back").performClick()

        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.DropSeen("level:15")), events)
    }

    @Test
    fun `to a screen reader the reveal and See in inventory are two labelled actions, the second opening the piece`() {
        show(previewTitan().copy(drops = listOf(UnseenDrop("level:15", "cape", 0))))

        val reveal = hasContentDescription("New drop: Cape, Rare drop · Back") and hasClickLabel("Continue")
        composeTestRule.onNode(reveal and hasClickAction()).assertExists()
        // Its own node: not merged into the reveal, whose text it does not carry.
        val seeInInventory = composeTestRule.onNode(hasText("See in inventory") and hasClickAction())
        seeInInventory.assert(hasContentDescription("New drop", substring = true).not())
        seeInInventory.performClick()

        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.DropSeen("level:15")), events)
        assertEquals(listOf<String?>("cape"), opened)
    }

    @Test
    fun `the page under the reveal is out of a screen reader's reach`() {
        show(previewTitan().copy(drops = listOf(UnseenDrop("level:15", "cape", 0))))

        composeTestRule.onNodeWithContentDescription("Steak, 1 left, New").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Rename Brick").assertDoesNotExist()
    }

    @Test
    fun `in a window too short for the reveal, See in inventory is scrolled to`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                Box(Modifier.height(SHORT_WINDOW.dp)) {
                    TitanTabScreen(
                        previewTitan().copy(drops = listOf(UnseenDrop("level:15", "cape", 0))),
                        events::add,
                        opened::add,
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("See in inventory").performScrollTo().assertIsDisplayed().performClick()

        assertEquals(listOf<String?>("cape"), opened)
    }

    @Test
    fun `a tap while the reveal plays skips to its end, and only a tap at rest sees it`() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            TitanTheme(reducedMotion = false) {
                TitanTabScreen(previewTitan().copy(drops = listOf(UnseenDrop("level:15", "cape", 0))), events::add, {})
            }
        }
        composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS * 6)
        val reveal = composeTestRule.onNodeWithContentDescription("New drop", substring = true)
        // Not shown yet, so not offered to a screen reader either.
        composeTestRule.onNode(hasText("See in inventory") and hasClickAction()).assertDoesNotExist()

        reveal.performClick()
        composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS * 2)
        assertEquals(emptyList<TitanTabEvent>(), events)

        reveal.performClick()
        composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS * 2)
        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.DropSeen("level:15")), events)
    }

    @Test
    fun `several waiting drops can be skipped at once, a single one cannot`() {
        val drops = listOf(UnseenDrop("level:15", "cape", 0), UnseenDrop("level:16", "dojo", 1))
        val state = mutableStateOf(previewTitan().copy(drops = drops))
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) { TitanTabScreen(state.value, events::add, opened::add) }
        }

        composeTestRule.onNodeWithText("Skip all (2)").performScrollTo().performClick()
        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.DropsSkipped(listOf("level:15", "level:16"))), events)

        state.value = previewTitan().copy(drops = drops.take(1))
        composeTestRule.onNodeWithText("Skip all", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a drop this build cannot name is seen without a reveal`() {
        show(previewTitan().copy(drops = listOf(UnseenDrop("level:15", "rocket_boots", 0))))

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("New drop", substring = true).assertDoesNotExist()
        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.DropSeen("level:15")), events)
    }

    @Test
    fun `eggs waiting under a titan can be hatched, and release asks first`() {
        show(previewTitan().copy(eggs = listOf(CollectedItem(5, "pet_egg", "session_finished", FOUND))))

        composeTestRule.onNodeWithText("Hatch").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Release Brick").performScrollTo().performClick()

        assertEquals(listOf(TitanTabEvent.Hatch(5), TitanTabEvent.StartRelease), events)
    }

    @Test
    fun `the keep-one choice shows both titans and keeps either`() {
        val choice = TitanTabUiState.KeepChoice(
            current = TitanTabUiState.TitanCard(1, "iron_cub", "Brick", level = 14),
            newcomer = TitanTabUiState.TitanCard(7, "iron_cub", name = null, level = 1),
        )
        show(previewTitan().copy(choice = choice))

        composeTestRule.onNodeWithText("Which titan do you keep?").assertExists()
        composeTestRule.onNodeWithText("Keep Iron cub").performClick()
        composeTestRule.onNodeWithText("Keep Brick").performClick()

        assertEquals(
            listOf<TitanTabEvent>(TitanTabEvent.Keep(keep = 7, release = 1), TitanTabEvent.Keep(keep = 1, release = 7)),
            events,
        )
    }

    @Test
    fun `two titans that read the same are kept by side, not by name`() {
        val choice = TitanTabUiState.KeepChoice(
            current = TitanTabUiState.TitanCard(1, "iron_cub", name = null, level = 14),
            newcomer = TitanTabUiState.TitanCard(7, "iron_cub", name = null, level = 1),
        )
        show(previewTitan().copy(choice = choice))

        composeTestRule.onNodeWithText("Keep the new one").performClick()
        composeTestRule.onNodeWithText("Keep the current one").performClick()

        assertEquals(
            listOf<TitanTabEvent>(TitanTabEvent.Keep(keep = 7, release = 1), TitanTabEvent.Keep(keep = 1, release = 7)),
            events,
        )
    }

    @Test
    fun `the release dialog confirms or cancels`() {
        show(previewTitan().copy(releasing = true))

        composeTestRule.onNodeWithText("Release Brick?").assertExists()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.onNodeWithText("Release").performClick()

        assertEquals(listOf(TitanTabEvent.CancelRelease, TitanTabEvent.ConfirmRelease), events)
    }

    @Test
    fun `the tab leaves its name to the app bar and renames from the stage`() {
        show(previewTitan())

        // The app bar above already reads "Titan"; a second heading here drew the name twice.
        composeTestRule.onNodeWithText("Titan", ignoreCase = true).assertDoesNotExist()
        // The card's eyebrow is the first heading, spoken as a sentence rather than "LVL".
        composeTestRule.onNode(isHeading() and hasContentDescription("Brick, level 14")).assertExists()
        composeTestRule.onNodeWithContentDescription("Rename Brick").performClick()

        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.StartRename), events)
    }

    @Test
    fun `the rename dialog shows why a name is refused`() {
        show(previewTitan().copy(rename = TitanTabUiState.RenameState("x".repeat(25), PetNicknameResult.TooLong)))

        composeTestRule.onNodeWithText("At most 24 characters").assertExists()
    }

    @Test
    fun `with no titan the eggs can be hatched`() {
        show(
            TitanTabUiState.NoTitan(
                listOf(CollectedItem(3, "pet_egg", "session_finished", Instant.parse("2026-11-12T18:00:00Z"))),
            ),
        )

        composeTestRule.onNode(isHeading() and hasText("No titan yet")).assertExists()
        composeTestRule.onNodeWithText("Titan", ignoreCase = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Hatch").performClick()

        assertEquals(listOf<TitanTabEvent>(TitanTabEvent.Hatch(3)), events)
    }

    private companion object {
        const val FRAME_MILLIS = 16L
        const val SHORT_WINDOW = 260
    }
}

/** A node whose click action a screen reader announces as [label]. */
private fun hasClickLabel(label: String) =
    SemanticsMatcher("click labelled $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }
