package com.titan.feature.settings.healthconnect

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Health Connect screen, driven stateless with hand-built states. Rows are found by the label
 * a user reads, as in `SettingsScreenTest`.
 */
@RunWith(RobolectricTestRunner::class)
class HealthConnectScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<HealthConnectEvent>()
    private var manageAccessOpened = 0
    private var installOpened = 0

    @Test
    fun `a refusal adds the way to Health Connect's settings and keeps Connect`() {
        // Backing out of the dialog answers as a refusal does, and the dialog still shows then.
        setContent(HealthConnectUiState(granted = emptySet(), refused = true))

        composeTestRule.onNodeWithText("Access not granted").performClick()
        composeTestRule.onNodeWithText("Connect").performClick()

        assertEquals(1, manageAccessOpened)
        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `a refused body request adds the way to Health Connect's settings and keeps Connect`() {
        // Connected for workouts alone: the body group is where the figures are asked for, and a
        // dialog the user only backed out of answers as a refusal does there too.
        setContent(
            HealthConnectUiState(
                granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_EXERCISE),
                bodyRefused = true,
            ),
        )

        composeTestRule.onNodeWithText("Weight and body fat are not shared").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Connect").performScrollTo().performClick()

        assertEquals(1, manageAccessOpened)
        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `connected for the body figures alone, the workouts group asks for exercise`() {
        setContent(
            HealthConnectUiState(granted = setOf(HealthConnectAccess.READ_WEIGHT, HealthConnectAccess.WRITE_WEIGHT)),
        )

        composeTestRule.onNodeWithText("Finished workouts are not shared").performScrollTo().performClick()

        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `a refused calories request adds the way to Health Connect's settings and keeps Connect`() {
        // Connected before the calories: their row is where they are asked for, and a dialog the
        // user only backed out of answers as a refusal does there too.
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED,
                caloriesRefused = true,
            ),
        )

        composeTestRule.onNodeWithText("Calories are not shared").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Connect").performScrollTo().performClick()

        assertEquals(1, manageAccessOpened)
        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `a refused calories read with sharing granted adds the way to Health Connect's settings and keeps Connect`() {
        // Sharing the calories is allowed, so the reading row is the only one left to ask again.
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
                caloriesRefused = true,
            ),
        )

        composeTestRule.onNodeWithText("Calories from other apps are not read").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Connect").performScrollTo().performClick()

        assertEquals(1, manageAccessOpened)
        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `both calories refused draw one Connect for the two rows`() {
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() -
                    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED -
                    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
                caloriesRefused = true,
            ),
        )

        composeTestRule.onAllNodesWithText("Connect").assertCountEquals(1)
    }

    @Test
    fun `a refused heart rate read adds the way to Health Connect's settings and keeps Connect`() {
        // Everything else is allowed, so the heart rate row is the only one left to ask again, and
        // a dialog the user only backed out of answers as a refusal does.
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE,
                heartRateRefused = true,
            ),
        )

        composeTestRule.onNodeWithText("Heart rate from other apps is not read").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Connect").performScrollTo().performClick()

        assertEquals(1, manageAccessOpened)
        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `heart rate refused with the calories draws one Connect for every row`() {
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() -
                    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED -
                    HealthConnectAccess.READ_HEART_RATE,
                caloriesRefused = true,
                heartRateRefused = true,
            ),
        )

        composeTestRule.onAllNodesWithText("Connect").assertCountEquals(1)
    }

    @Test
    fun `a refused steps write adds the way to Health Connect's settings and keeps Connect`() {
        // Everything else is allowed, so the cardio figures are the only thing left to ask again,
        // and a dialog the user only backed out of answers as a refusal does.
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_STEPS,
                setFiguresRefused = true,
            ),
        )

        composeTestRule.onNodeWithText("Steps are not shared").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Connect").performScrollTo().performClick()

        assertEquals(1, manageAccessOpened)
        assertEquals(listOf<HealthConnectEvent>(HealthConnectEvent.ConnectRequested), events)
    }

    @Test
    fun `every cardio figure refused draws one Connect for the three rows`() {
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() -
                    HealthConnectAccess.WRITE_DISTANCE -
                    HealthConnectAccess.WRITE_ELEVATION_GAINED -
                    HealthConnectAccess.WRITE_STEPS,
                setFiguresRefused = true,
            ),
        )

        composeTestRule.onAllNodesWithText("Connect").assertCountEquals(1)
    }

    @Test
    fun `cardio figures refused with the calories shared draw one Connect for every row`() {
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() -
                    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED -
                    HealthConnectAccess.WRITE_STEPS,
                caloriesRefused = true,
                setFiguresRefused = true,
            ),
        )

        composeTestRule.onAllNodesWithText("Connect").assertCountEquals(1)
    }

    @Test
    fun `cardio figures refused with the calories read and the heart rate draw one Connect for every row`() {
        setContent(
            HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() -
                    HealthConnectAccess.WRITE_STEPS -
                    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED -
                    HealthConnectAccess.READ_HEART_RATE,
                caloriesRefused = true,
                setFiguresRefused = true,
                heartRateRefused = true,
            ),
        )

        composeTestRule.onAllNodesWithText("Connect").assertCountEquals(1)
    }

    @Test
    fun `Health Connect missing or out of date is offered to install`() {
        setContent(HealthConnectUiState(availability = HealthConnectAvailability.NOT_INSTALLED))

        composeTestRule.onNodeWithText("Get Health Connect").performClick()

        assertEquals(1, installOpened)
        composeTestRule.onNodeWithText("Health Connect is not available on this phone.").assertDoesNotExist()
    }

    @Test
    fun `Health Connect that can never run is said, with nothing to install`() {
        setContent(HealthConnectUiState(availability = HealthConnectAvailability.UNSUPPORTED))

        composeTestRule.onNodeWithText("Health Connect is not available on this phone.").assertExists()
        composeTestRule.onNodeWithText("Get Health Connect").assertDoesNotExist()
    }

    private fun setContent(state: HealthConnectUiState) {
        composeTestRule.setContent {
            TitanTheme {
                HealthConnectScreen(
                    state = state,
                    onEvent = events::add,
                    onBack = {},
                    onManageAccess = { manageAccessOpened++ },
                    onInstall = { installOpened++ },
                )
            }
        }
    }
}
