package com.titan.app.ui

import android.content.Intent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.net.toUri
import androidx.navigation.NavHostController
import com.titan.app.HiltTestActivity
import com.titan.app.navigation.TitanAppState
import com.titan.app.navigation.TopLevelDestination
import com.titan.app.navigation.rememberTitanAppState
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.navigation.DeepLinks
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.ui.theme.TitanTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** The app's own address space, end to end: a URI in, a screen out. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class DeepLinkNavigationTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    /** The workout the active-session link points at. */
    @Inject
    lateinit var sessions: SessionRepository

    private lateinit var navController: NavHostController
    private lateinit var appState: TitanAppState

    @Before
    fun setUp() {
        hilt.inject()
    }

    /** A workout in progress, for the two tests that need one. */
    private fun seedSession(): Long =
        runBlocking {
            sessions.insert(
                WorkoutSession(
                    name = SESSION_NAME,
                    isInProgress = true,
                    createdAt = STARTED_AT,
                    lastActiveAt = STARTED_AT,
                    updatedAt = STARTED_AT,
                ),
            )
        }

    @Test
    fun `every link this app posts resolves to this app`() {
        launch()

        listOf(
            DeepLinks.NEW_SESSION,
            DeepLinks.activeSession(SOME_SESSION_ID),
            DeepLinks.QUEST_LOG,
            DeepLinks.HISTORY_IMPORT,
            DeepLinks.TITANS,
        ).forEach { link ->
            val activities = composeTestRule.activity.packageManager
                .queryIntentActivities(viewIntent(link), 0)

            assertTrue("$link resolves to nothing in this app", activities.isNotEmpty())
        }
    }

    @Test
    fun `the reminder's link opens the setup flow`() {
        launch()

        openWhileRunning(DeepLinks.NEW_SESSION)

        assertOnScreen(hasText(NEW_SESSION_MARKER))
    }

    @Test
    fun `the rest timer's link opens the workout it names`() {
        launch()

        openWhileRunning(DeepLinks.activeSession(seedSession()))

        assertOnScreen(hasContentDescription(ACTIVE_SESSION_MARKER))
    }

    @Test
    fun `the import's notification link opens the import screen`() {
        launch()

        openWhileRunning(DeepLinks.HISTORY_IMPORT)

        assertOnScreen(hasText(IMPORT_MARKER))
    }

    @Test
    fun `a link leaves a back stack that reaches Home`() {
        launch()
        openWhileRunning(DeepLinks.NEW_SESSION)

        pressBack()

        assertOnScreen(hasText(HOME_MARKER))
    }

    @Test
    fun `an ordinary launch opens on Home`() {
        launch()

        assertOnScreen(hasText(HOME_MARKER))
    }

    @Test
    fun `the titan link opens the titan tab`() {
        launch()

        openWhileRunning(DeepLinks.TITANS)

        assertOnScreen(hasText(TITAN_MARKER))
    }

    @Test
    fun `after the titan link, Home is one tap away`() {
        launch()
        openWhileRunning(DeepLinks.TITANS)
        assertOnScreen(hasText(TITAN_MARKER))

        composeTestRule.runOnUiThread { appState.navigateToTopLevelDestination(TopLevelDestination.HOME) }

        assertOnScreen(hasText(HOME_MARKER))
    }

    @Test
    fun `a link that arrives while the app is running is handled too`() {
        launch()

        openWhileRunning(DeepLinks.NEW_SESSION)

        assertOnScreen(hasText(NEW_SESSION_MARKER))
    }

    @Test
    fun `and leaves the same stack under it`() {
        launch()
        openWhileRunning(DeepLinks.NEW_SESSION)

        pressBack()

        assertOnScreen(hasText(HOME_MARKER))
    }

    @Test
    fun `a second link replaces the first rather than stacking on it`() {
        launch()
        openWhileRunning(DeepLinks.NEW_SESSION)

        openWhileRunning(DeepLinks.NEW_SESSION)

        pressBack()
        assertOnScreen(hasText(HOME_MARKER))
    }

    @Test
    fun `a link into a host this build does not know changes nothing`() {
        launch()

        openWhileRunning("${DeepLinks.SCHEME}://nowhere/at-all")

        assertOnScreen(hasText(HOME_MARKER))
    }

    @Test
    fun `a link under a known host that names no screen changes nothing either`() {
        launch()

        openWhileRunning("${DeepLinks.SCHEME}://${DeepLinks.SESSION_HOST}/nonsense/42")

        assertOnScreen(hasText(HOME_MARKER))
    }

    /** Starts the shell on Home, the way an ordinary launch does. */
    private fun launch() {
        composeTestRule.setContent {
            val state = rememberTitanAppState()
            appState = state
            navController = state.navController
            TitanTheme(reducedMotion = true) {
                TitanApp(startsOnOnboarding = false, appState = state)
            }
        }
    }

    /** The `onNewIntent` path, through the function its listener calls. */
    private fun openWhileRunning(link: String) {
        composeTestRule.runOnUiThread { appState.openDeepLink(link.toUri()) }
    }

    /** One step back, the way the system delivers it. */
    private fun pressBack() {
        composeTestRule.runOnUiThread { navController.popBackStack() }
    }

    /** Waits for [matcher] to appear, then asserts it is on screen. */
    private fun assertOnScreen(matcher: SemanticsMatcher) {
        composeTestRule.waitUntil(READ_TIMEOUT_MILLIS) {
            composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNode(matcher).assertIsDisplayed()
    }

    private fun viewIntent(link: String): Intent =
        Intent(Intent.ACTION_VIEW, link.toUri()).setPackage(composeTestRule.activity.packageName)

    private companion object {
        const val SESSION_NAME = "Push day"

        /** When the seeded workout started. */
        const val STARTED_AT = 1_777_312_800_000L

        /** Any id at all: resolving a URI to an activity does not read the database. */
        const val SOME_SESSION_ID = 1L

        const val ACTIVE_SESSION_MARKER = "End the session"

        /** Each screen's own eyebrow or title. */
        const val NEW_SESSION_MARKER = "New session"
        const val HOME_MARKER = "QUICK START"
        const val IMPORT_MARKER = "Import from another app"

        /** What the Titan tab says to a user with no titan, as the test database's is. */
        const val TITAN_MARKER = "No titan yet"

        /** How long a wait gives a screen to draw. */
        const val READ_TIMEOUT_MILLIS = 5_000L
    }
}
