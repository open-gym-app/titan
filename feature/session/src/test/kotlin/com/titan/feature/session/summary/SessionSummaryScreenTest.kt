package com.titan.feature.session.summary

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.summary.component.CaloriesLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The session recap, driven by hand-built state. */
@RunWith(RobolectricTestRunner::class)
class SessionSummaryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<SessionSummaryEvent>()
    private var exits = 0

    @Test
    fun `heads the recap with the session, the day and the window it took`() {
        setContent(previewState())

        composeTestRule.onNodeWithText("SESSION COMPLETE").assertIsDisplayed()
        composeTestRule.onNodeWithText("Push Day · Upper").assertIsDisplayed()
        composeTestRule.onNode(hasText("52:24", substring = true)).assertIsDisplayed()
    }

    @Test
    fun `the stat grid carries the muscle count in place of the duration`() {
        setContent(previewState())

        composeTestRule.onNodeWithContentDescription("Muscles, 4 worked").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Sets, 17 total").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Duration, 52:24").assertDoesNotExist()
    }

    @Test
    fun `a timed session celebrates each record once, in its exercise's own terms`() {
        setContent(previewState(records = timedRecords()))

        scrollTo("5:27 /km")
        composeTestRule.onNodeWithText("5:27 /km").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("PR Best pace, personal record").assertIsDisplayed()

        scrollTo("30.0 km/h")
        composeTestRule.onAllNodesWithText("30.0 km/h").assertCountEquals(1)
        composeTestRule.onNodeWithContentDescription("PR Top speed, personal record").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("2:00 /km").assertCountEquals(0)

        scrollTo("2:30")
        composeTestRule.onNodeWithContentDescription("PR Longest, personal record").assertIsDisplayed()
    }

    @Test
    fun `a session that beat nothing draws no records section at all`() {
        setContent(previewState(records = emptyList()))

        composeTestRule.onNodeWithText("NEW PERSONAL RECORDS").assertDoesNotExist()
        composeTestRule.onNodeWithText("PERSONAL RECORDS").assertDoesNotExist()
    }

    @Test
    fun `the muscle breakdown names each muscle with the volume attributed to it`() {
        setContent(previewState())

        val chest = hasContentDescription("Chest, 2,480 kg, worked directly")
        scrollTo(chest)
        composeTestRule.onNode(chest).assertIsDisplayed()

        val triceps = hasContentDescription("Triceps, 1,240 kg, also worked")
        scrollTo(triceps)
        composeTestRule.onNode(triceps).assertIsDisplayed()
    }

    @Test
    fun `the breakdown lists every exercise with its sets, rep range and top weight`() {
        setContent(previewState())

        val bench = hasContentDescription(BENCH_ROW)
        scrollTo(bench)
        composeTestRule.onNode(bench).assertIsDisplayed()

        val incline = hasContentDescription("2. Incline dumbbell press, 4 sets, 10 reps, 22 kg max")
        scrollTo(incline)
        composeTestRule.onNode(incline).assertIsDisplayed()
    }

    @Test
    fun `an exercise logging neither reps nor weight draws no figure line`() {
        setContent(previewState())

        val plank = hasContentDescription("5. Plank, 3 sets")
        scrollTo(plank)
        composeTestRule.onNode(plank).assertIsDisplayed()
    }

    @Test
    fun `the note is read as prose until the pencil is pressed`() {
        setContent(previewState())

        val pencil = hasContentDescription("Edit the note")
        scrollTo(pencil)
        composeTestRule.onNode(pencil).performClick()

        assertEquals(listOf(SessionSummaryEvent.NoteEditRequested), events)
    }

    @Test
    fun `a session with no note prompts for one rather than drawing an empty card`() {
        setContent(previewState(notes = null))

        val prompt = hasContentDescription("Add a note")
        scrollTo(prompt)
        composeTestRule.onNode(prompt).assertIsDisplayed()
    }

    @Test
    fun `editing the note reports what was typed and saves it`() {
        setContent(previewState(notesDraft = "Felt strong"))

        scrollTo("Felt strong")
        composeTestRule.onNodeWithText("Felt strong").performTextReplacement("Felt strong today")
        scrollTo("Save")
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(
            listOf(
                SessionSummaryEvent.NoteChanged("Felt strong today"),
                SessionSummaryEvent.NoteSaved,
            ),
            events,
        )
    }

    @Test
    fun `an emptied note field still saves, because that is how a note is deleted`() {
        setContent(previewState(notesDraft = "Felt strong"))

        scrollTo("Felt strong")
        composeTestRule.onNodeWithText("Felt strong").performTextClearance()
        scrollTo("Save")
        composeTestRule.onNodeWithText("Save").performClick()

        assertTrue(events.contains(SessionSummaryEvent.NoteSaved))
    }

    @Test
    fun `an estimate is read out as one, in the order it is drawn`() {
        setContent(previewState().copy(calories = 480, caloriesLabel = CaloriesLabel.ESTIMATE))

        val estimate = hasContentDescription("Calories, estimate, 480 kcal")
        scrollTo(estimate)
        composeTestRule.onNode(estimate).assertIsDisplayed()
    }

    @Test
    fun `a figure the user typed is not called an estimate`() {
        setContent(previewState().copy(calories = 610, caloriesLabel = null))

        val typed = hasContentDescription("Calories, 610 kcal")
        scrollTo(typed)
        composeTestRule.onNode(typed).assertIsDisplayed()
        composeTestRule.onAllNodes(hasContentDescription("estimate", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `a figure read from Health Connect says so, in the order it is drawn`() {
        setContent(previewState().copy(calories = 512, caloriesLabel = CaloriesLabel.HEALTH_CONNECT))

        val measured = hasContentDescription("Calories, from Health Connect, 512 kcal")
        scrollTo(measured)
        composeTestRule.onNode(measured).assertIsDisplayed()
        composeTestRule.onAllNodes(hasContentDescription("estimate", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `no figure is not recorded, whatever the label says`() {
        setContent(previewState().copy(calories = null, caloriesLabel = CaloriesLabel.ESTIMATE))

        val empty = hasContentDescription("Calories, Not recorded")
        scrollTo(empty)
        composeTestRule.onNode(empty).assertIsDisplayed()
    }

    @Test
    fun `a heart rate read from a watch is drawn as its average and its highest`() {
        setContent(previewState().copy(heartRateAvg = 142, heartRateMax = 171))

        val average = hasContentDescription("Average heart rate, 142 bpm")
        scrollTo(average)
        composeTestRule.onNode(average).assertIsDisplayed()
        val highest = hasContentDescription("Highest heart rate, 171 bpm")
        scrollTo(highest)
        composeTestRule.onNode(highest).assertIsDisplayed()
    }

    @Test
    fun `a session with no heart rate draws no row for it, not an empty one`() {
        setContent(previewState().copy(heartRateAvg = null, heartRateMax = null))

        scrollTo(hasContentDescription("Calories", substring = true))
        composeTestRule.onAllNodes(hasContentDescription("heart rate", substring = true)).assertCountEquals(0)
        composeTestRule.onAllNodes(hasText("heart rate", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `save as template asks before it writes`() {
        setContent(previewState())

        composeTestRule.onNodeWithText("Save as template").performClick()

        assertEquals(listOf(SessionSummaryEvent.SaveAsTemplateRequested), events)
    }

    @Test
    fun `the dialog confirms with the name that is in it`() {
        setContent(previewState(templateName = "Push day"))

        composeTestRule.onNodeWithText("Push day").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SessionSummaryEvent.SaveAsTemplateConfirmed), events)
    }

    @Test
    fun `a template cannot be saved without a name`() {
        setContent(previewState(templateName = ""))

        composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `the dialog offers a category, and picking one reports it`() {
        setContent(previewState(templateName = "Push day"))

        composeTestRule.onNodeWithText("HYPERTROPHY").performClick()

        assertEquals(
            listOf(SessionSummaryEvent.TemplateCategoryChanged(TemplateCategory.HYPERTROPHY)),
            events,
        )
    }

    @Test
    fun `a name already in use is drawn under the field rather than in a snackbar`() {
        setContent(previewState(templateName = "Push day").copy(templateNameTaken = true))

        composeTestRule.onNodeWithText("You already have a template with that name")
            .assertIsDisplayed()
    }

    @Test
    fun `a session with nothing performed offers no template to save`() {
        setContent(previewState().copy(exercises = emptyList()))

        composeTestRule.onNodeWithText("Save as template").assertDoesNotExist()
    }

    @Test
    fun `the historical view renders the same recap without the celebration`() {
        setContent(previewState(mode = SessionSummaryMode.HISTORICAL))

        composeTestRule.onNodeWithContentDescription("Muscles, 4 worked").assertIsDisplayed()
        scrollTo("PERSONAL RECORDS")
        composeTestRule.onNodeWithText("PERSONAL RECORDS").assertIsDisplayed()

        val bench = hasContentDescription(BENCH_ROW)
        scrollTo(bench)
        composeTestRule.onNode(bench).assertIsDisplayed()

        composeTestRule.onNodeWithText("SESSION COMPLETE").assertDoesNotExist()
        composeTestRule.onNodeWithText("Done").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Back to the session list").assertIsDisplayed()
    }

    @Test
    fun `the just-finished view has no back arrow, because there is nothing behind it`() {
        setContent(previewState())

        composeTestRule.onNodeWithContentDescription("Back to the session list").assertDoesNotExist()
        composeTestRule.onNodeWithText("Done").assertIsDisplayed()
    }

    @Test
    fun `done is the flow's exit`() {
        setContent(previewState())

        composeTestRule.onNodeWithText("Done").performClick()

        assertEquals(1, exits)
    }

    @Test
    fun `the back arrow is the historical view's exit`() {
        setContent(previewState(mode = SessionSummaryMode.HISTORICAL))

        composeTestRule.onNodeWithContentDescription("Back to the session list").performClick()

        assertEquals(1, exits)
    }

    @Test
    fun `a session that no longer exists says so and still offers the way out`() {
        setContent(SessionSummaryUiState(isLoading = false))

        composeTestRule.onNodeWithText("Session not found").assertIsDisplayed()
        composeTestRule.onNodeWithText("Done").assertIsDisplayed()
    }

    @Test
    fun `a session emptied by its own delete does not flash the missing page before leaving`() {
        setContent(SessionSummaryUiState(isLoading = false, isConfirmingDelete = true, isDeleting = true))

        composeTestRule.onNodeWithText("Session not found").assertDoesNotExist()
    }

    @Test
    fun `no recap is drawn while the reads are in flight, but the way out is`() {
        setContent(SessionSummaryUiState())

        composeTestRule.onNodeWithText("Session not found").assertDoesNotExist()
        composeTestRule.onNodeWithText("Save as template").assertDoesNotExist()
        composeTestRule.onNodeWithText("Done").assertIsDisplayed()
    }

    @Test
    fun `draws the xp earned with its breakdown rather than one opaque figure`() {
        setContent(previewState(celebration = previewCelebration()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("180 experience points earned"))

        composeTestRule.onNodeWithContentDescription("180 experience points earned").assertIsDisplayed()
        composeTestRule.onNodeWithText("12 sets").assertIsDisplayed()
        composeTestRule.onNodeWithText("Finishing the session").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 personal record").assertIsDisplayed()
    }

    @Test
    fun `a session that crossed a boundary is announced as a level up`() {
        setContent(previewState(celebration = previewLevelUpCelebration()))

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText("LEVEL UP"))

        composeTestRule.onNodeWithText("LEVEL UP").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Level 22").onFirst().assertIsDisplayed()
    }

    @Test
    fun `a session that earned points without crossing one is not`() {
        setContent(previewState(celebration = previewCelebration()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("180 experience points earned"))

        composeTestRule.onNodeWithContentDescription("180 experience points earned").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("LEVEL UP").assertCountEquals(0)
    }

    @Test
    fun `names the milestones the session unlocked`() {
        setContent(previewState(celebration = previewLevelUpCelebration()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("A month-long streak"))

        composeTestRule.onNodeWithText("A month-long streak").assertIsDisplayed()
    }

    @Test
    fun `names the quests the session cleared, and which deadline they met`() {
        setContent(previewState(celebration = previewCelebration()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("This week"))

        composeTestRule.onNodeWithText("Train three times").assertIsDisplayed()
        composeTestRule.onNodeWithText("This week").assertIsDisplayed()
    }

    @Test
    fun `the breakdown still carries what the quests paid`() {
        setContent(previewState(celebration = previewCelebration()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("180 experience points earned"))

        composeTestRule.onNodeWithText("1 quest").assertIsDisplayed()
    }

    @Test
    fun `a session that cleared nothing draws no quest section`() {
        setContent(previewState(celebration = previewLevelUpCelebration()))

        composeTestRule.onAllNodesWithText("QUESTS CLEARED").assertCountEquals(0)
    }

    @Test
    fun `a session that earned nothing draws no payoff at all`() {
        setContent(previewState(celebration = null))

        composeTestRule.onAllNodesWithText("XP EARNED").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("LEVEL UP").assertCountEquals(0)
    }

    @Test
    fun `a saved streak says what survived and what it cost`() {
        setContent(previewState(celebration = previewCelebration(), streakSave = previewStreakSave()))

        val headline = "A protection covered your short week. Your streak stands at 13 weeks."
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText(headline))

        composeTestRule.onNodeWithText(headline).assertIsDisplayed()

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText("NONE LEFT THIS MONTH"))
        composeTestRule.onNodeWithText("NONE LEFT THIS MONTH").assertIsDisplayed()
    }

    @Test
    fun `the allowance line speaks the counts the silent marks are drawing`() {
        setContent(previewState(streakSave = SummaryStreakSave(streakWeeks = 13, protectionsRemaining = 1)))

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText("1 LEFT THIS MONTH"))

        composeTestRule.onNodeWithContentDescription("1 of 1 streak protection left this month")
            .assertIsDisplayed()
    }

    @Test
    fun `an exhausted allowance is said in words rather than as a zero`() {
        setContent(previewState(streakSave = previewStreakSave()))

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText("NONE LEFT THIS MONTH"))

        composeTestRule.onNodeWithText("NONE LEFT THIS MONTH").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("0 LEFT THIS MONTH").assertCountEquals(0)
        composeTestRule.onNodeWithContentDescription("Your 1 streak protection is gone for this month")
            .assertIsDisplayed()
    }

    @Test
    fun `a session that spent no protection draws no streak card`() {
        setContent(previewState(celebration = previewCelebration()))

        composeTestRule.onAllNodesWithText("STREAK SAVED").assertCountEquals(0)
    }

    @Test
    fun `the historical recap celebrates nothing`() {
        setContent(previewState(mode = SessionSummaryMode.HISTORICAL, celebration = null))

        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText("PERSONAL RECORDS"))
        composeTestRule.onNodeWithText("PERSONAL RECORDS").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("XP EARNED").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("LEVEL UP").assertCountEquals(0)
    }

    @Test
    fun `reduced motion draws the finished figures and no confetti`() {
        composeTestRule.setContent {
            TitanTheme(reducedMotion = true) {
                SessionSummaryScreen(
                    state = previewState(celebration = previewLevelUpCelebration()),
                    onEvent = events::add,
                    onExit = { exits++ },
                )
            }
        }

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("240 experience points earned"))
        composeTestRule.onNodeWithContentDescription("240 experience points earned").assertIsDisplayed()
        composeTestRule.onNodeWithText("LEVEL UP").assertIsDisplayed()

        composeTestRule.onAllNodesWithText("Level 22").onFirst().assertIsDisplayed()
    }

    @Test
    fun `a round level is named a milestone rather than drawn louder in silence`() {
        setContent(previewState(celebration = previewMilestoneCelebration()))

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("MILESTONE REACHED"))

        composeTestRule.onNodeWithText("MILESTONE REACHED").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("LEVEL UP").assertCountEquals(0)
    }

    /** A 5 km run in 27:14, a 40 km ride in 1:20:00 and a 2:30 plank. */
    private fun timedRecords(): List<SummaryRecord> {
        val record = aRecord(exerciseId = 0, workoutSetId = 0, type = PrType.BEST_PACE)
        return listOf(
            SummaryRecord(
                record = record.copy(id = 21, exerciseId = 21, distance = 500_000, duration = 1_634),
                exerciseName = "Running, Outdoor",
            ),
            SummaryRecord(
                record = record.copy(
                    id = 22,
                    exerciseId = 22,
                    distance = 4_000_000,
                    duration = 4_800,
                    paceStyle = PaceStyle.SPEED,
                ),
                exerciseName = "Bicycling",
            ),
            SummaryRecord(
                record = record.copy(id = 23, exerciseId = 23, type = PrType.MAX_DURATION, duration = 150),
                exerciseName = "Plank",
            ),
        )
    }

    @Test
    fun `the top bar offers the delete, which asks rather than deleting`() {
        setContent(previewState())

        composeTestRule.onNodeWithContentDescription("Delete session").performClick()

        assertEquals(listOf<SessionSummaryEvent>(SessionSummaryEvent.DeleteRequested), events)
    }

    @Test
    fun `there is no delete over a session that is not there`() {
        setContent(SessionSummaryUiState(isLoading = false))

        composeTestRule.onAllNodes(hasContentDescription("Delete session")).assertCountEquals(0)
    }

    @Test
    fun `the delete dialog names the session and reports the answer`() {
        setContent(previewState().copy(isConfirmingDelete = true))

        composeTestRule.onNodeWithText("Delete “Push Day · Upper”?").assertIsDisplayed()
        composeTestRule.onNodeWithText("If Titan wrote it to Health Connect, it is deleted there too.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()

        assertEquals(listOf(SessionSummaryEvent.DeleteConfirmed, SessionSummaryEvent.DeleteDismissed), events)
    }

    @Test
    fun `a deleted session leaves the screen once`() {
        setContent(previewState().copy(isDeleted = true))

        composeTestRule.waitForIdle()
        assertEquals(1, exits)
    }

    @Test
    fun `a session deleted while the screen is paused leaves once it resumes`() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        screen.lifecycle.currentState = Lifecycle.State.STARTED
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                TitanTheme {
                    SessionSummaryScreen(
                        state = previewState().copy(isDeleted = true),
                        onEvent = events::add,
                        onExit = { exits++ },
                    )
                }
            }
        }
        composeTestRule.runOnIdle { assertEquals(0, exits) }

        composeTestRule.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.RESUMED }

        composeTestRule.runOnIdle { assertEquals(1, exits) }
    }

    private fun setContent(state: SessionSummaryUiState) {
        composeTestRule.setContent {
            TitanTheme {
                SessionSummaryScreen(
                    state = state,
                    onEvent = events::add,
                    onExit = { exits++ },
                )
            }
        }
    }

    private companion object {

        /** The first breakdown row, as a screen reader hears it. */
        const val BENCH_ROW =
            "1. Barbell bench press, 4 sets, 5 to 10 reps, 80 kg max, PR 1RM, personal record"
    }

    /** The recap is one long scroll. */
    private fun scrollTo(matcher: SemanticsMatcher) {
        composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(matcher)
    }

    private fun scrollTo(text: String) = scrollTo(hasText(text))
}
