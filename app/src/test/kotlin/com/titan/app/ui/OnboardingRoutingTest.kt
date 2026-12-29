package com.titan.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.titan.app.HiltTestActivity
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.ui.theme.TitanTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** Where the app opens on a fresh install, and what it leaves behind on the way out. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class OnboardingRoutingTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject
    lateinit var preferences: UserPreferencesRepository

    @Before
    fun setUp() {
        hilt.inject()
        composeTestRule.setContent {
            TitanTheme {
                TitanApp(startsOnOnboarding = true)
            }
        }
    }

    @Test
    fun `a first launch opens on onboarding, with neither bar`() {
        composeTestRule.onNodeWithText(STEP_ONE).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(SETTINGS_ACTION).assertDoesNotExist()
    }

    @Test
    fun `finishing lands on Home and takes onboarding off the back stack`() {
        answerEveryStep()
        awaitHome()

        composeTestRule.onNodeWithText(HOME).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(TAB_HOME).assertIsDisplayed()

        pressBack()

        composeTestRule.onNodeWithText(STEP_ONE).assertDoesNotExist()
        composeTestRule.onNodeWithText(HOME).assertIsDisplayed()
    }

    @Test
    fun `the answers are on disk before Home is drawn`() {
        answerEveryStep()

        awaitHome()

        val stored = runBlocking { preferences.observe().first() }
        assertEquals(TrainingGoal.HYPERTROPHY, stored.trainingGoal)
        assertEquals(FitnessLevel.INTERMEDIATE, stored.fitnessLevel)
        assertEquals(UnitSystem.IMPERIAL, stored.unitSystem)
        assertTrue(stored.onboardingCompleted)
    }

    @Test
    fun `back inside the flow walks the steps rather than leaving it`() {
        composeTestRule.onNodeWithText(CONTINUE).performClick()
        awaitDisplayed(GOAL_TITLE)

        pressBack()

        composeTestRule.onNodeWithText(STEP_ONE).assertIsDisplayed()
        assertFalse(runBlocking { preferences.observe().first() }.onboardingCompleted)
    }

    /** Walk the five steps, choosing a non-default answer on each of the three questions. */
    private fun answerEveryStep() {
        composeTestRule.onNodeWithText(CONTINUE).performClick()

        awaitDisplayed(HYPERTROPHY)
        composeTestRule.onNodeWithText(HYPERTROPHY).performClick()
        composeTestRule.onNodeWithText(CONTINUE).performClick()

        awaitDisplayed(INTERMEDIATE)
        composeTestRule.onNodeWithText(INTERMEDIATE).performClick()
        composeTestRule.onNodeWithText(CONTINUE).performClick()

        awaitDisplayed(IMPERIAL)
        composeTestRule.onNodeWithText(IMPERIAL).performClick()
        composeTestRule.onNodeWithText(CONTINUE).performClick()

        awaitDisplayed(START)
        composeTestRule.onNodeWithText(START).performClick()
        composeTestRule.waitForIdle()
    }

    /** Wait for Home to have drawn. */
    private fun awaitHome() {
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(HOME).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Wait for [text] to be on the screen, not merely in the tree. */
    private fun awaitDisplayed(text: String) {
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onNodeWithText(text).isDisplayed()
        }
    }

    /** The system back gesture, as the platform delivers it. */
    private fun pressBack() {
        composeTestRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val STEP_ONE = "STEP 1 OF 5"
        const val CONTINUE = "Continue"
        const val START = "Start training"

        const val GOAL_TITLE = "What are you training for?"
        const val HYPERTROPHY = "Hypertrophy"
        const val INTERMEDIATE = "Intermediate"
        const val IMPERIAL = "Imperial"

        const val HOME = "QUICK START"
        const val TAB_HOME = "Home"
        const val SETTINGS_ACTION = "Settings"

        /**
         * How long a wait for Home is given, over `waitUntil`'s own second — and, being a bound on a hang, the same
         * bound for [awaitDisplayed]'s wait on the store's first read.
         */
        const val READ_TIMEOUT_MILLIS = 30_000L
    }
}
