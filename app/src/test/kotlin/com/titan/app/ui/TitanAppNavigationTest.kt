package com.titan.app.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.titan.app.HiltTestActivity
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.ui.theme.TitanTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** The shell's behaviour, driven through the real graph. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class TitanAppNavigationTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    /** The stores the session flow reads. */
    @Inject
    lateinit var exercises: ExerciseRepository

    @Inject
    lateinit var templates: TemplateRepository

    /** The history the Sessions tab reads. */
    @Inject
    lateinit var sessions: SessionRepository

    @Before
    fun setUp() {
        hilt.inject()
        runBlocking {
            templates.getAll().first().forEach { templates.delete(it.id) }
            val benchPress = exercises.insert(Exercise(name = BENCH_PRESS))
            templates.insert(
                template = WorkoutTemplate(name = TEMPLATE),
                exercises = listOf(TemplateExerciseDraft(exerciseId = benchPress)),
            )
            sessions.insert(
                WorkoutSession(
                    name = LOGGED_SESSION,
                    isInProgress = false,
                    completedAt = LOGGED_AT + LOGGED_DURATION_MILLIS,
                    lastActiveAt = LOGGED_AT + LOGGED_DURATION_MILLIS,
                    createdAt = LOGGED_AT,
                    updatedAt = LOGGED_AT,
                ),
            )
        }
        composeTestRule.setContent {
            TitanTheme {
                TitanApp(startsOnOnboarding = false)
            }
        }
    }

    @Test
    fun `opens on Home with the four tabs and a settings action`() {
        awaitHome()

        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsSelected()
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(TAB_STATS).assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(SETTINGS_ACTION).assertIsDisplayed()
    }

    @Test
    fun `tapping a tab shows it and marks it selected`() {
        composeTestRule.onNodeWithContentDescription(TAB_STATS).performClick()

        composeTestRule.onNodeWithText(PROGRESSION).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_STATS).assertIsSelected()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsNotSelected()
    }

    @Test
    fun `the library is a tab, and keeps the bar rather than a way back`() {
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()

        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(LIBRARY_SEARCH).fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onNodeWithContentDescription(LIBRARY_SEARCH).isDisplayed()
        }
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).assertIsSelected()

        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(BACK).assertDoesNotExist()
    }

    @Test
    fun `pressing the tab you are already on leaves it exactly as it was`() {
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()
        composeTestRule.onNodeWithContentDescription(LIBRARY_SEARCH).performClick()
        composeTestRule.onNodeWithText(LIBRARY_SEARCH_PLACEHOLDER).performTextInput(QUERY)
        composeTestRule.onNodeWithText(QUERY).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()

        composeTestRule.onNodeWithText(QUERY).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).assertIsSelected()
    }

    @Test
    fun `a hammered bar does not tear down the tab it is arriving at`() {
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()
        composeTestRule.onNodeWithContentDescription(LIBRARY_SEARCH).performClick()
        composeTestRule.onNodeWithText(LIBRARY_SEARCH_PLACEHOLDER).performTextInput(QUERY)
        composeTestRule.onNodeWithContentDescription(TAB_STATS).performClick()

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()
        composeTestRule.mainClock.advanceTimeBy(MID_TRANSITION_MILLIS)
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(QUERY).assertIsDisplayed()
    }

    @Test
    fun `opening a logged session leaves the tab scaffold, and back returns to it`() {
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule
                .onAllNodesWithContentDescription(LOGGED_SESSION, substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription(LOGGED_SESSION, substring = true).performClick()

        composeTestRule.onNodeWithContentDescription(SESSION_RECAP).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).assertDoesNotExist()

        composeTestRule.onNodeWithContentDescription(SESSION_RECAP).performClick()

        composeTestRule.onNodeWithText(HISTORY).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).assertIsSelected()
    }

    @Test
    fun `each tab keeps its own state across a switch`() {
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()
        composeTestRule.onNodeWithContentDescription(LIBRARY_SEARCH).performClick()
        composeTestRule.onNodeWithText(LIBRARY_SEARCH_PLACEHOLDER).performTextInput(QUERY)

        composeTestRule.onNodeWithContentDescription(TAB_STATS).performClick()
        composeTestRule.onNodeWithText(PROGRESSION).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()

        composeTestRule.onNodeWithText(QUERY).assertIsDisplayed()
    }

    @Test
    fun `entering the session flow hides the bottom bar`() {
        openSetup()

        composeTestRule.onNodeWithText(NEW_SESSION).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(TAB_STATS).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(SETTINGS_ACTION).assertDoesNotExist()
    }

    @Test
    fun `the bottom bar stays hidden for every step of the session flow`() {
        startAWorkout()

        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()

        logASet()

        finishTheWorkout()
        composeTestRule.onNodeWithText(DONE).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()
    }

    @Test
    fun `backing out of the picker the flow opened on returns to the tab it left`() {
        openThePicker()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(CONFIRM_NONE).fetchSemanticsNodes().isNotEmpty()
        }

        pressBack()

        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsDisplayed()
        composeTestRule.onNodeWithText(NEW_SESSION).assertDoesNotExist()

        openThePicker()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(CONFIRM_NONE).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `backing out of a picker opened from the template list leaves the quick start usable`() {
        openSetup()
        composeTestRule.onNodeWithText(EMPTY_SESSION).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(CONFIRM_NONE).fetchSemanticsNodes().isNotEmpty()
        }

        pressBack()

        composeTestRule.onNodeWithText(NEW_SESSION).assertIsDisplayed()
        composeTestRule.onNodeWithText(EMPTY_SESSION).assertIsEnabled()

        composeTestRule.onNodeWithText(EMPTY_SESSION).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(CONFIRM_NONE).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `a template on Home opens the flow on that template rather than on the list`() {
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodes(templateRow()).fetchSemanticsNodes().isNotEmpty()
        }
        tapOnHome(templateRow())

        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(START_WORKOUT).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(START_WORKOUT).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()
    }

    @Test
    fun `a workout the app was left holding is offered on Home and resumes into itself`() {
        runBlocking {
            sessions.insert(
                WorkoutSession(
                    name = RUNNING_SESSION,
                    isInProgress = true,
                    lastActiveAt = LOGGED_AT,
                    createdAt = LOGGED_AT,
                    updatedAt = LOGGED_AT,
                ),
            )
        }
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(RUNNING_SESSION).fetchSemanticsNodes().isNotEmpty()
        }

        tapOnHome(RESUME)

        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(ACTIVE_SESSION)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()
    }

    @Test
    fun `leaving the session flow restores the bar and the tab that was open`() {
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).performClick()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).performClick()

        openSetup()
        composeTestRule.onNodeWithContentDescription(LEAVE_SETUP).performClick()

        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsSelected()
        awaitHome()

        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).performClick()
        composeTestRule.onNodeWithText(HISTORY).assertIsDisplayed()
    }

    @Test
    fun `finishing the session flow returns to the tab scaffold`() {
        startAWorkout()
        logASet()
        finishTheWorkout()
        composeTestRule.onNodeWithText(DONE).performClick()

        awaitHome()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsSelected()
    }

    @Test
    fun `the templates tab's new action opens the editor inside the tab`() {
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).performClick()
        composeTestRule.onNodeWithText(TAB_TEMPLATES).performClick()

        composeTestRule.onNodeWithContentDescription(NEW_TEMPLATE).performClick()

        composeTestRule.onNodeWithText(NEW_TEMPLATE).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_SESSIONS).assertIsSelected()

        pressBack()
        composeTestRule.onNodeWithText(TAB_TEMPLATES).assertIsDisplayed()
        composeTestRule.onNodeWithText(NEW_TEMPLATE).assertDoesNotExist()
    }

    @Test
    fun `a second tap on a back arrow during the exit does not leave the screen below`() {
        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).performClick()
        composeTestRule.onNodeWithContentDescription(SETTINGS_ACTION).performClick()
        composeTestRule.onNodeWithText(SETTINGS_GROUP_APPEARANCE).assertIsDisplayed()

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        composeTestRule.mainClock.advanceTimeBy(MID_TRANSITION_MILLIS)
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(TAB_LIBRARY).assertIsSelected()
    }

    @Test
    fun `the settings action opens settings outside the tab scaffold`() {
        composeTestRule.onNodeWithContentDescription(SETTINGS_ACTION).performClick()

        composeTestRule.onNodeWithText(SETTINGS_GROUP_APPEARANCE).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()

        composeTestRule.onNodeWithContentDescription(BACK).performClick()

        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsSelected()
    }

    @Test
    fun `the back gesture leaves the session flow before the workout starts`() {
        openSetup()
        composeTestRule.onNodeWithText(NEW_SESSION).assertIsDisplayed()

        pressBack()

        awaitHome()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsSelected()
    }

    @Test
    fun `the back gesture does not abandon an active session`() {
        startAWorkout()
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()

        pressBack()

        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()
        composeTestRule.onNodeWithText(HOME).assertDoesNotExist()
    }

    @Test
    fun `the back gesture on an active session asks which way out is meant`() {
        startAWorkout()
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()

        pressBack()

        composeTestRule.onNodeWithText(DISCARD_TITLE).assertIsDisplayed()
    }

    @Test
    fun `keeping the workout after a back press leaves it running`() {
        startAWorkout()
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()
        pressBack()

        composeTestRule.onNodeWithText(KEEP_TRAINING).performClick()

        composeTestRule.onNodeWithText(DISCARD_TITLE).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()
        composeTestRule.onNodeWithText(HOME).assertDoesNotExist()
    }

    @Test
    fun `discarding a workout drops the flow without opening a recap`() {
        startAWorkout()
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).assertIsDisplayed()
        pressBack()

        composeTestRule.onNodeWithText(DISCARD_CONFIRM).performClick()

        awaitHome()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsSelected()
    }

    /** Home, once it has something on it. */
    private fun awaitHome() {
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(HOME).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Home to a running workout, the way a user gets there. */
    private fun startAWorkout() {
        openSetup()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodes(templateRow()).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNode(templateRow()).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(START_WORKOUT).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(START_WORKOUT).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(ACTIVE_SESSION)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    /** Logs one set against whatever exercise the workout opened on. */
    private fun logASet() {
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(FIRST_SET_WEIGHT)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription(FIRST_SET_WEIGHT).performTextReplacement("60")
        composeTestRule.onNodeWithContentDescription(FIRST_SET_REPS).performTextReplacement("8")
        composeTestRule.onNode(hasText(COMPLETE_FIRST_SET) and hasAnyAncestor(hasScrollToNodeAction()))
            .performScrollTo()
            .performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(COMPLETE_SECOND_SET).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** END, the question it raises, and the recap past it. */
    private fun finishTheWorkout() {
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(CONFIRM_END).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(CONFIRM_END).performClick()
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(DONE).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Home into setup, with the transition that gets there run out. */
    private fun openSetup() = tapOnHome(START_FROM_TEMPLATE)

    /** Taps one of Home's quick-start actions and lands on what it opens. */
    private fun tapOnHome(label: String) = tapOnHome(hasText(label))

    /** The same, for the one control on Home that is found by what it says out loud. */
    private fun tapOnHome(matcher: SemanticsMatcher) {
        awaitHome()
        composeTestRule.onNode(matcher).performScrollTo()
        composeTestRule.mainClock.advanceTimeBy(SCROLL_SETTLE_MILLIS)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(matcher).performClick()
        composeTestRule.mainClock.advanceTimeBy(MODAL_TRANSITION_MILLIS)
        composeTestRule.waitForIdle()
    }

    /** Home to the exercise picker, by the quick-start action. */
    private fun openThePicker() = tapOnHome(START_EMPTY)

    /** The seeded template's row, by the sentence it speaks. */
    private fun templateRow() = hasContentDescription(TEMPLATE, substring = true)

    /** The system back gesture, as the platform delivers it. */
    private fun pressBack() {
        composeTestRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val TAB_HOME = "Home"
        const val TAB_SESSIONS = "Sessions"
        const val TAB_LIBRARY = "Library"
        const val TAB_STATS = "Stats"
        const val SETTINGS_ACTION = "Settings"

        const val HOME = "QUICK START"
        const val HISTORY = "HISTORY"
        const val PROGRESSION = "90D"
        const val NEW_SESSION = "New session"

        const val TAB_TEMPLATES = "TEMPLATES"
        const val NEW_TEMPLATE = "New template"

        const val ACTIVE_SESSION = "End the session"

        const val SESSION_RECAP = "Back to the session list"

        const val SETTINGS_GROUP_APPEARANCE = "APPEARANCE"

        const val LIBRARY_SEARCH = "Search"
        const val LIBRARY_SEARCH_PLACEHOLDER = "Search exercises…"
        const val QUERY = "bench"

        const val MID_TRANSITION_MILLIS = 80L

        const val MODAL_TRANSITION_MILLIS = 400L

        const val SCROLL_SETTLE_MILLIS = 1_000L

        /** How long a wait for a Room read is given, over `waitUntil`'s own second. */
        const val READ_TIMEOUT_MILLIS = 5_000L

        const val RUNNING_SESSION = "Left running"
        const val RESUME = "RESUME"

        const val START_FROM_TEMPLATE = "See all templates"
        const val START_EMPTY = "START EMPTY SESSION"

        const val LOGGED_SESSION = "Logged session"
        const val LOGGED_AT = 1_777_377_600_000L
        const val LOGGED_DURATION_MILLIS = 3_120_000L
        const val CONFIRM_END = "End workout"
        const val DONE = "Done"

        const val TEMPLATE = "Push day"
        const val BENCH_PRESS = "Bench press"
        const val START_WORKOUT = "Start workout"

        const val EMPTY_SESSION = "Empty session"
        const val CONFIRM_NONE = "Select exercises"

        const val BACK = "Back"
        const val LEAVE_SETUP = "Leave without starting"

        const val FIRST_SET_WEIGHT = "Weight, set 1"
        const val FIRST_SET_REPS = "Reps, set 1"
        const val COMPLETE_FIRST_SET = "Complete set 1"
        const val COMPLETE_SECOND_SET = "Complete set 2"

        const val DISCARD_TITLE = "Discard this workout?"
        const val DISCARD_CONFIRM = "Discard"
        const val KEEP_TRAINING = "Keep training"
    }
}
