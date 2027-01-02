package com.titan.feature.history.detail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The exercise detail screen, driven from hand-built states. */
@RunWith(RobolectricTestRunner::class)
class ExerciseDetailScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<ExerciseDetailEvent>()
    private var backs = 0
    private var addsToSession = 0
    private var plateCalculators = 0

    @Test
    fun `lists this exercise's bests, one row per kind`() {
        setContent(benchState().copy(records = detailRecords()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("Heaviest", substring = true))

        composeTestRule.onNodeWithText("PERSONAL RECORDS").assertExists()
        composeTestRule.onNodeWithContentDescription("Heaviest, 92 kg, Apr 21").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Most reps, 12 reps, Apr 21").assertExists()
    }

    @Test
    fun `an exercise with no records draws no section at all`() {
        setContent(benchState())

        composeTestRule.onAllNodesWithText("PERSONAL RECORDS").assertCountEquals(0)
    }

    @Test
    fun `an exercise with history shows the next target, why, and the sets it came from`() {
        setContent(benchState().copy(nextTarget = benchTarget(), records = detailRecords()))

        composeTestRule.onNodeWithText("NEXT TARGET").assertExists()
        composeTestRule.onNodeWithContentDescription(
            "Next target 82.5 kg × 3. Hit the top of the range last time — add 2.5 kg. " +
                "From last time: 80 kg × 6 · 80 kg × 6 · 80 kg × 6",
        ).performScrollTo().assertIsDisplayed()
        val muscles = composeTestRule.onNodeWithText("MUSCLES WORKED").fetchSemanticsNode().positionInRoot.y
        val target = composeTestRule.onNodeWithText("NEXT TARGET").fetchSemanticsNode().positionInRoot.y
        val records = composeTestRule.onNodeWithText("PERSONAL RECORDS").fetchSemanticsNode().positionInRoot.y
        assertTrue(muscles < target && target < records)
    }

    @Test
    fun `negative - an exercise the engine has nothing to say about draws no target section`() {
        setContent(benchState())

        composeTestRule.onAllNodesWithText("NEXT TARGET").assertCountEquals(0)
        composeTestRule.onAllNodes(hasContentDescription("Next target", substring = true)).assertCountEquals(0)
    }

    private fun setContent(
        state: ExerciseDetailUiState = benchState(),
        addToSession: Boolean = false,
        plateCalculator: Boolean = false,
    ) {
        composeTestRule.setContent {
            TitanTheme {
                ExerciseDetailScreen(
                    state = state,
                    onEvent = events::add,
                    onBack = { backs++ },
                    onAddToSession = if (addToSession) {
                        { addsToSession++ }
                    } else {
                        null
                    },
                    onOpenPlateCalculator = if (plateCalculator) {
                        { plateCalculators++ }
                    } else {
                        null
                    },
                )
            }
        }
    }

    /** The screen is one long scroll. */
    private fun scrollTo(matcher: SemanticsMatcher) {
        composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(matcher)
    }

    private fun scrollTo(text: String) = scrollTo(hasText(text))

    @Test
    fun `a barbell exercise offers the plate calculator`() {
        setContent(plateCalculator = true)

        scrollTo("Plate calculator")
        composeTestRule.onNodeWithText("Plate calculator").performClick()

        assertEquals(1, plateCalculators)
    }

    @Test
    fun `an exercise with no bar to load does not offer the plate calculator`() {
        setContent(state = customState(), plateCalculator = true)

        composeTestRule.onNodeWithText("Plate calculator").assertDoesNotExist()
    }

    @Test
    fun `a seeded exercise shows its name, muscles, metadata and how-to`() {
        setContent()

        composeTestRule.onNodeWithText("Bench press").assertIsDisplayed()

        scrollTo(hasContentDescription("Primary, Chest"))
        composeTestRule.onNodeWithContentDescription("Primary, Chest").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Secondary, Triceps").assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Body diagram. Worked directly: Chest. Also worked: Triceps.")
            .assertIsDisplayed()

        scrollTo(hasContentDescription("Equipment, Barbell"))
        composeTestRule.onNodeWithContentDescription("Equipment, Barbell").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Type, Powerlifting").assertIsDisplayed()
        scrollTo(hasContentDescription("Tracked, Weight, reps, RPE"))
        composeTestRule.onNodeWithContentDescription("Tracked, Weight, reps, RPE").assertIsDisplayed()

        scrollTo("Unrack the bar.")
        composeTestRule.onNodeWithText("Unrack the bar.").assertIsDisplayed()
        scrollTo("Press back to lockout.")
        composeTestRule.onNodeWithText("Press back to lockout.").assertIsDisplayed()
    }

    @Test
    fun `the how-to is numbered, one step per line of the stored instructions`() {
        setContent()

        scrollTo("Unrack the bar.")
        composeTestRule.onNodeWithText("1").assertIsDisplayed()
        scrollTo("Press back to lockout.")
        composeTestRule.onNodeWithText("3").assertIsDisplayed()
    }

    @Test
    fun `a seeded exercise offers no way to edit or delete it`() {
        setContent()

        composeTestRule.onNodeWithContentDescription("Edit exercise").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Delete exercise").assertDoesNotExist()
    }

    @Test
    fun `negative - a custom exercise draws no empty how-to section`() {
        setContent(customState())

        composeTestRule.onNodeWithText("HOW TO").assertDoesNotExist()
    }

    @Test
    fun `a custom exercise still shows what it is and what it records`() {
        setContent(customState())

        composeTestRule.onNodeWithText("Hammer press").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Equipment, Machine").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Tracked, Weight, reps, RPE").assertIsDisplayed()
        composeTestRule.onNodeWithText("YOUR NOTES").assertIsDisplayed()
    }

    @Test
    fun `a custom exercise offers edit and delete`() {
        setContent(customState())

        composeTestRule.onNodeWithContentDescription("Edit exercise").performClick()
        composeTestRule.onNodeWithContentDescription("Delete exercise").performClick()

        assertEquals(
            listOf(ExerciseDetailEvent.EditRequested, ExerciseDetailEvent.DeleteRequested),
            events,
        )
    }

    @Test
    fun `negative - an exercise with no muscle links draws no muscle section`() {
        setContent(customState().copy(muscleLinks = emptyList()))

        composeTestRule.onNodeWithText("MUSCLES WORKED").assertDoesNotExist()
    }

    @Test
    fun `an id that no longer resolves says so rather than drawing an empty exercise`() {
        setContent(ExerciseDetailUiState(isLoading = false))

        composeTestRule.onNodeWithText("Exercise not found").assertIsDisplayed()
    }

    @Test
    fun `negative - nothing is drawn while the read is still in flight`() {
        setContent(ExerciseDetailUiState())

        composeTestRule.onNodeWithText("Exercise not found").assertDoesNotExist()
    }

    @Test
    fun `tapping the note opens it for editing`() {
        setContent()

        scrollTo("Seat on 3.")
        composeTestRule.onNodeWithText("Seat on 3.").performClick()

        assertEquals(listOf(ExerciseDetailEvent.NoteEditRequested), events)
    }

    @Test
    fun `typing in the note reports the whole field back, not a diff`() {
        setContent(benchState().copy(notesDraft = "Seat on 3."))

        scrollTo("Seat on 3.")
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("Elbows in.")

        assertEquals(
            listOf<ExerciseDetailEvent>(ExerciseDetailEvent.NoteChanged("Elbows in.")),
            events,
        )
    }

    @Test
    fun `saving the note reports it, cancelling discards it`() {
        setContent(benchState().copy(notesDraft = "Seat on 3."))

        scrollTo("Save")
        composeTestRule.onNodeWithText("Save").performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()

        assertEquals(
            listOf(ExerciseDetailEvent.NoteSaved, ExerciseDetailEvent.NoteEditCancelled),
            events,
        )
    }

    @Test
    fun `an empty note can still be saved, because that is how one is deleted`() {
        setContent(benchState().copy(notesDraft = "Seat on 3."))

        scrollTo("Seat on 3.")
        composeTestRule.onNode(hasSetTextAction()).performTextClearance()
        scrollTo("Save")
        composeTestRule.onNodeWithText("Save").performClick()

        assertTrue(ExerciseDetailEvent.NoteSaved in events)
    }

    @Test
    fun `an exercise with no note invites one rather than showing an empty card`() {
        setContent(customState())

        scrollTo(hasContentDescription("Add a note"))
        composeTestRule.onNodeWithContentDescription("Add a note").assertIsDisplayed()
    }

    @Test
    fun `the picker's caller gets an add button, and pressing it reports the exercise`() {
        setContent(addToSession = true)

        composeTestRule.onNodeWithText("Add to session").performClick()

        assertEquals(1, addsToSession)
    }

    @Test
    fun `negative - the library's caller gets no add button, having no session to add to`() {
        setContent()

        composeTestRule.onNodeWithText("Add to session").assertDoesNotExist()
    }

    @Test
    fun `a deleted exercise leaves the screen rather than drawing the not-found page`() {
        setContent(customState().copy(isDeleted = true))

        assertEquals(1, backs)
    }

    @Test
    fun `negative - the row going with the delete draws nothing, not the not-found page`() {
        setContent(customState().copy(exercise = null, isLoading = false, isDeleted = true))

        composeTestRule.onNodeWithText("Exercise not found").assertDoesNotExist()
        assertEquals(1, backs)
    }

    @Test
    fun `an exercise deleted while the screen is paused leaves once it resumes`() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        screen.lifecycle.currentState = Lifecycle.State.STARTED
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                TitanTheme {
                    ExerciseDetailScreen(
                        state = customState().copy(isDeleted = true),
                        onEvent = events::add,
                        onBack = { backs++ },
                    )
                }
            }
        }
        composeTestRule.runOnIdle { assertEquals(0, backs) }

        composeTestRule.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.RESUMED }

        composeTestRule.runOnIdle { assertEquals(1, backs) }
    }

    @Test
    fun `the back arrow leaves`() {
        setContent()

        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }
}
