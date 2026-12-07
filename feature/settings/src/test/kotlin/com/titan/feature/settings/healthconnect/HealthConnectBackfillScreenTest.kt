package com.titan.feature.settings.healthconnect

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The sharing of past workouts on the Health Connect screen, driven stateless with hand-built
 * states: the row in each of its states, and the dialog that comes before a run.
 */
@RunWith(RobolectricTestRunner::class)
class HealthConnectBackfillScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<HealthConnectEvent>()
    private val connected = HealthConnectUiState(granted = HealthConnectAccess.entries.toSet())

    private fun show(state: HealthConnectUiState) {
        composeTestRule.setContent {
            TitanTheme {
                HealthConnectScreen(
                    state = state,
                    onEvent = { events += it },
                    onBack = {},
                    onManageAccess = {},
                    onInstall = {},
                )
            }
        }
    }

    @Test
    fun `the row asks to share, and opens the dialog`() {
        show(connected)

        composeTestRule.onNodeWithText("Share past workouts").performScrollTo().performClick()

        assertEquals(listOf(HealthConnectEvent.BackfillRequested), events)
    }

    @Test
    fun `with nothing writable the row says what to allow and does nothing`() {
        show(HealthConnectUiState(granted = setOf(HealthConnectAccess.READ_EXERCISE)))

        composeTestRule.onNodeWithText("Share past workouts").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `a finished run says how many it shared`() {
        show(connected.copy(backfill = HealthConnectBackfillRun.Completed(shared = 12)))

        composeTestRule.onNodeWithText("12 workouts and weigh-ins shared").performScrollTo()
    }

    @Test
    fun `a run going is spoken with its progress, and can be stopped`() {
        show(connected.copy(backfill = HealthConnectBackfillRun.Running(done = 25, total = 140, waiting = true)))

        composeTestRule.onNodeWithContentDescription("Waiting for Health Connect to accept more. 25 of 140 shared")
            .performScrollTo()
        composeTestRule.onNodeWithText("Stop sharing").performScrollTo().performClick()

        assertEquals(listOf(HealthConnectEvent.BackfillStopRequested), events)
    }

    @Test
    fun `the dialog offers share only once the counts are in`() {
        show(connected.copy(backfillDialog = HealthConnectBackfillDialog()))

        composeTestRule.onNodeWithText("Share").assertIsNotEnabled()
    }

    @Test
    fun `the dialog shows each range's count, and the file imports with their warning, unticked`() {
        show(
            connected.copy(
                backfillDialog = HealthConnectBackfillDialog(
                    range = HealthConnectBackfillRange.LAST_YEAR,
                    counts = mapOf(
                        HealthConnectBackfillRange.LAST_30_DAYS to HealthConnectBackfillCount(0, 0, 0),
                        HealthConnectBackfillRange.LAST_YEAR to HealthConnectBackfillCount(140, 38, 1),
                        HealthConnectBackfillRange.EVERYTHING to HealthConnectBackfillCount(212, 380, 75),
                    ),
                ),
            ),
        )

        composeTestRule.onNodeWithText("Nothing to share").assertExists()
        composeTestRule.onNodeWithText("140 workouts, 1 weigh-in").assertExists()
        composeTestRule.onNodeWithText("Include workouts imported from files").assertIsOff()
        composeTestRule.onNodeWithText("Share").assertIsEnabled().performClick()
        composeTestRule.onNodeWithText("Last 30 days").performClick()
        composeTestRule.onNodeWithText("Include workouts imported from files").performScrollTo().performClick()

        assertEquals(
            listOf(
                HealthConnectEvent.BackfillConfirmed,
                HealthConnectEvent.BackfillRangeSelected(HealthConnectBackfillRange.LAST_30_DAYS),
                HealthConnectEvent.BackfillFileImportsToggled(include = true),
            ),
            events,
        )
    }

    @Test
    fun `ticked file imports count towards the range`() {
        show(
            connected.copy(
                backfillDialog = HealthConnectBackfillDialog(
                    includeFileImports = true,
                    counts = HealthConnectBackfillRange.entries.associateWith { HealthConnectBackfillCount(3, 2, 0) },
                ),
            ),
        )

        composeTestRule.onNodeWithText("Include workouts imported from files").assertIsOn()
        composeTestRule.onNodeWithText("Last 30 days").assertExists()
        assertEquals(3, composeTestRule.onAllNodes(hasTextExactly("5 workouts")).fetchSemanticsNodes().size)
    }

    private fun hasTextExactly(text: String) = androidx.compose.ui.test.hasText(text, substring = false)
}
