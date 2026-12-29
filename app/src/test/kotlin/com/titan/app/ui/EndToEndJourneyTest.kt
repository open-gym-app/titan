package com.titan.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.titan.app.HiltTestActivity
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.TemplateExerciseDraft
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** The five journeys a user actually takes, each spanning several screens in several modules. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class EndToEndJourneyTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject
    lateinit var exercises: ExerciseRepository

    @Inject
    lateinit var templates: TemplateRepository

    @Inject
    lateinit var sessions: SessionRepository

    /** Whether the app is composed at all. */
    private var appIsComposed by mutableStateOf(true)

    @Before
    fun setUp() {
        hilt.inject()
        runBlocking {
            journeyPressId = exercises.insert(Exercise(name = JOURNEY_PRESS))
            exercises.insert(Exercise(name = JOURNEY_ROW))
        }
        composeTestRule.setContent {
            val window = LocalWindowInfo.current
            val unfocused = remember(window) {
                object : WindowInfo by window {
                    override val isWindowFocused: Boolean get() = false
                }
            }
            CompositionLocalProvider(LocalWindowInfo provides unfocused) {
                TitanTheme(reducedMotion = true) {
                    if (appIsComposed) {
                        TitanApp(startsOnOnboarding = false)
                    }
                }
            }
        }
    }

    @Test
    fun `a workout logged from a template is the workout the recap reports`() {
        seedTemplate()

        startTheWorkoutFromTheTemplate()
        logSet(number = 1, weight = "60", reps = "8")
        logSet(number = 2, weight = "62.5", reps = "6")

        finishTheWorkout()

        awaitContentDescription(TWO_SETS_LOGGED)
        composeTestRule.onNodeWithContentDescription(ONE_EXERCISE_DONE)
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithText(TEMPLATE).assertIsDisplayed()

        leaveTheRecap()

        runBlocking {
            val finished = sessions.getAll().first().single { !it.isInProgress }
            assertEquals(2, sessions.getSetsForSession(finished.id).first().count { it.isCompleted })
        }
    }

    @Test
    fun `a workout survives the ViewModel layer being rebuilt and resumes with its set`() {
        seedTemplate()

        startTheWorkoutFromTheTemplate()
        logSet(number = 1, weight = "60", reps = "8")

        restartTheViewModelLayer()

        awaitHome()
        awaitText(RESUME)
        tapOnHome(hasText(RESUME))
        awaitActiveSession()

        composeTestRule.onNodeWithContentDescription(FIRST_SET_WEIGHT).assertIsDisplayed()
        awaitText(COMPLETE_SECOND_SET)
    }

    @Test
    fun `a session saved as a template starts the next session with the same exercise`() {
        seedTemplate()

        startTheWorkoutFromTheTemplate()
        logSet(number = 1, weight = "60", reps = "8")
        finishTheWorkout()

        awaitText(SAVE_AS_TEMPLATE)
        composeTestRule.onNodeWithText(SAVE_AS_TEMPLATE).assertIsDisplayed()

        composeTestRule.onNodeWithText(SAVE_AS_TEMPLATE).performClick()
        awaitContentDescription(TEMPLATE_NAME_FIELD)
        composeTestRule.onNodeWithContentDescription(TEMPLATE_NAME_FIELD)
            .performTextReplacement(SAVED_TEMPLATE)
        composeTestRule.onNodeWithText(SAVE_TEMPLATE_CONFIRM).performClick()
        awaitText(SAVED_AS_TEMPLATE_MESSAGE)

        leaveTheRecap()

        openTheTemplateList()
        scrollToTemplate(SAVED_TEMPLATE)
        composeTestRule.onNode(templateRow(SAVED_TEMPLATE)).performClick()
        awaitText(START_WORKOUT)

        composeTestRule.onNodeWithText(JOURNEY_PRESS).assertIsDisplayed()

        runBlocking {
            val saved = templates.getAll().first().single { it.name == SAVED_TEMPLATE }
            val exerciseIds = templates.getExercises(saved.id).first().map { it.exerciseId }
            assertEquals(listOf(journeyPressId), exerciseIds)
        }
    }

    @Test
    fun `a default template starts a workout with its plan and logs`() {
        startTheWorkoutFromTheTemplate(DEFAULT_TEMPLATE)

        runBlocking {
            val active = checkNotNull(sessions.getActive().first())
            assertEquals(
                listOf(0, 0, 1, 1, 2, 2),
                sessions.getExercises(active.id).first().map { it.supersetGroup },
            )
            val planned = sessions.getSetsForSession(active.id).first()
            assertEquals(DEFAULT_TEMPLATE_SETS, planned.size)
            assertEquals(listOf(10, 10, 10), planned.take(3).map { it.reps })
        }

        awaitNode(plannedSetTick(1, completed = false))
        composeTestRule.onAllNodes(plannedSetTick(1, completed = false)).onFirst().performScrollTo().performClick()
        awaitNode(plannedSetTick(1, completed = true))

        finishTheWorkout()

        awaitContentDescription(ONE_SET_LOGGED)
        composeTestRule.onNodeWithText(DEFAULT_TEMPLATE).assertIsDisplayed()
    }

    @Test
    fun `an exercise added from its detail screen reaches the picker that opened it`() {
        openThePicker()
        awaitText(CONFIRM_NONE)

        composeTestRule.onNodeWithContentDescription(LIBRARY_SEARCH).performClick()
        composeTestRule.onNodeWithText(LIBRARY_SEARCH_PLACEHOLDER).performTextInput(QUERY)
        awaitContentDescription(detailsOf(JOURNEY_PRESS))

        composeTestRule.onNodeWithContentDescription(detailsOf(JOURNEY_PRESS)).performClick()
        awaitText(ADD_TO_SESSION)
        composeTestRule.onNodeWithText(ADD_TO_SESSION).performClick()

        awaitText(CONFIRM_ONE)
        composeTestRule.onNodeWithText(CONFIRM_NONE).assertDoesNotExist()
    }

    /** The template the first three journeys start from. */
    private fun seedTemplate() {
        runBlocking {
            templates.insert(
                template = WorkoutTemplate(name = TEMPLATE),
                exercises = listOf(TemplateExerciseDraft(exerciseId = journeyPressId)),
            )
        }
    }

    /** Home → template list → [name] → a running workout. */
    private fun startTheWorkoutFromTheTemplate(name: String = TEMPLATE) {
        openTheTemplateList()
        scrollToTemplate(name)
        composeTestRule.onNode(templateRow(name)).performClick()
        awaitText(START_WORKOUT)
        composeTestRule.onNodeWithText(START_WORKOUT).performClick()
        awaitActiveSession()
    }

    /** Brings [name]'s row on screen in the template list. */
    private fun scrollToTemplate(name: String) =
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            runCatching {
                composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(templateRow(name))
            }.isSuccess
        }

    /** Logs one set and waits for it to come back from the database. */
    private fun logSet(
        number: Int,
        weight: String,
        reps: String,
    ) {
        awaitContentDescription(setWeightLabel(number))
        composeTestRule.onNodeWithContentDescription(setWeightLabel(number))
            .performTextReplacement(weight)
        composeTestRule.onNodeWithContentDescription(setRepsLabel(number))
            .performTextReplacement(reps)
        composeTestRule.onNode(onTheCard(completeSetLabel(number))).performScrollTo().performClick()
        awaitText(completeSetLabel(number + 1))
    }

    /** [text] on the exercise card. */
    private fun onTheCard(text: String) = hasText(text) and hasAnyAncestor(hasScrollToNodeAction())

    /** The workout's finish action, the question in front of it, and the recap it lands on. */
    private fun finishTheWorkout() {
        composeTestRule.onNodeWithContentDescription(ACTIVE_SESSION).performClick()
        awaitText(CONFIRM_END)
        composeTestRule.onNodeWithText(CONFIRM_END).performClick()
        awaitText(DONE)
    }

    /** Leaves the recap for Home. */
    private fun leaveTheRecap() {
        composeTestRule.onNodeWithText(DONE).performClick()
        awaitHome()
    }

    /** Disposes the whole app and composes it again. */
    private fun restartTheViewModelLayer() {
        appIsComposed = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()

        appIsComposed = true
        composeTestRule.waitForIdle()
    }

    private fun openTheTemplateList() = tapOnHome(hasText(START_FROM_TEMPLATE))

    private fun openThePicker() = tapOnHome(hasText(START_EMPTY))

    /** Taps one of Home's quick-start actions and lands on what it opens. */
    private fun tapOnHome(matcher: SemanticsMatcher) {
        awaitHome()
        composeTestRule.onNode(matcher).performScrollTo()
        composeTestRule.mainClock.advanceTimeBy(SCROLL_SETTLE_MILLIS)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(matcher).performClick()
        composeTestRule.mainClock.advanceTimeBy(MODAL_TRANSITION_MILLIS)
        composeTestRule.waitForIdle()
    }

    /** A template's row, by the sentence it speaks; the rest of it is derived and not ours. */
    private fun templateRow(name: String) = hasContentDescription(name, substring = true)

    private fun detailsOf(exercise: String) = DETAILS_OF.format(exercise)

    /** The tick on a set the workout was laid out with, by what it says and the state it is in. */
    private fun plannedSetTick(
        number: Int,
        completed: Boolean,
    ) = hasContentDescription(SET_TICK.format(number)) and
        hasStateDescription(if (completed) COMPLETED else NOT_COMPLETED)

    private fun setWeightLabel(number: Int) = SET_WEIGHT.format(number)

    private fun setRepsLabel(number: Int) = SET_REPS.format(number)

    private fun completeSetLabel(number: Int) = COMPLETE_SET.format(number)

    private fun awaitHome() = awaitText(HOME)

    private fun awaitActiveSession() = awaitContentDescription(ACTIVE_SESSION)

    private fun awaitText(text: String) =
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private fun awaitContentDescription(description: String) =
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

    private fun awaitNode(matcher: SemanticsMatcher) =
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    private var journeyPressId: Long = 0

    private companion object {
        const val HOME = "QUICK START"
        const val TAB_HOME = "Home"
        const val TAB_SESSIONS = "Sessions"
        const val ACTIVE_SESSION = "End the session"
        const val CONFIRM_END = "End workout"
        const val DONE = "Done"

        const val START_FROM_TEMPLATE = "See all templates"
        const val START_EMPTY = "START EMPTY SESSION"
        const val RESUME = "RESUME"
        const val START_WORKOUT = "Start workout"

        const val JOURNEY_PRESS = "Journey press"
        const val JOURNEY_ROW = "Journey row"
        const val TEMPLATE = "Push day"

        /** A template the database is created with, and how many sets it plans: 6 × 3. */
        const val DEFAULT_TEMPLATE = "Arms"
        const val DEFAULT_TEMPLATE_SETS = 18

        const val SAVE_AS_TEMPLATE = "Save as template"
        const val SAVED_TEMPLATE = "Bench day"
        const val TEMPLATE_NAME_FIELD = "Template name"
        const val SAVE_TEMPLATE_CONFIRM = "Save"
        const val SAVED_AS_TEMPLATE_MESSAGE = "Saved as a template"

        const val SET_WEIGHT = "Weight, set %d"
        const val SET_REPS = "Reps, set %d"
        const val COMPLETE_SET = "Complete set %d"
        const val SET_TICK = "Set %d"
        const val COMPLETED = "Completed"
        const val NOT_COMPLETED = "Not completed"
        const val COMPLETE_SECOND_SET = "Complete set 2"
        const val FIRST_SET_WEIGHT = "Weight, set 1"

        const val TWO_SETS_LOGGED = "Sets, 2 total"
        const val ONE_SET_LOGGED = "Sets, 1 total"
        const val ONE_EXERCISE_DONE = "Exercises, 1 done"

        const val LIBRARY_SEARCH = "Search"
        const val LIBRARY_SEARCH_PLACEHOLDER = "Search exercises…"
        const val QUERY = "journey"
        const val DETAILS_OF = "Details of %s"
        const val ADD_TO_SESSION = "Add to session"
        const val CONFIRM_NONE = "Select exercises"
        const val CONFIRM_ONE = "Add 1 exercise"

        const val SCROLL_SETTLE_MILLIS = 1_000L

        const val MODAL_TRANSITION_MILLIS = 400L

        /** How long a wait for a Room read is given, over `waitUntil`'s own second. */
        const val READ_TIMEOUT_MILLIS = 5_000L
    }
}
