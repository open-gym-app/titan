package com.titan.feature.settings.reminder

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** The reminder screen, as a function of its state. */
@RunWith(RobolectricTestRunner::class)
class ReminderScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<ReminderEvent>()
    private var notificationSettingsOpened = 0
    private var exactAlarmSettingsOpened = 0

    @Test
    fun `a live reminder names when the next one is due`() {
        setContent(ReminderUiState(enabled = true, nextOccurrence = NEXT_MONDAY))

        composeTestRule.onNodeWithText("Next:", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a reminder that is off says so rather than naming a date`() {
        setContent(ReminderUiState(enabled = false))

        composeTestRule.onNodeWithText("Reminders are off. Turn them on below.").assertIsDisplayed()
    }

    @Test
    fun `an empty schedule is named before the permission is`() {
        setContent(
            ReminderUiState(
                enabled = true,
                reminders = ReminderPreferences(days = emptySet()),
                permission = NotificationPermissionState.DENIED,
            ),
        )

        composeTestRule.onNodeWithText("Pick at least one day for this to fire.").assertIsDisplayed()
    }

    @Test
    fun `a blocked permission is named once nothing else is in the way`() {
        setContent(ReminderUiState(enabled = true, permission = NotificationPermissionState.DENIED))

        composeTestRule.onNodeWithText("Android is not delivering notifications.").assertIsDisplayed()
    }

    @Test
    fun `the chosen time is drawn whether or not the reminder is on`() {
        setContent(
            ReminderUiState(enabled = false, reminders = ReminderPreferences(timeOfDay = LocalTime.of(6, 30))),
        )

        composeTestRule.onAllNodesWithText("6:30 AM").assertCountEquals(1)
        composeTestRule.onNode(hasStateDescription("6:30 AM")).assertExists()
    }

    @Test
    fun `the switch reports which way it was flipped`() {
        setContent(ReminderUiState(enabled = false))

        composeTestRule.onNodeWithText("Remind me to train").performScrollTo().performClick()

        assertEquals(listOf(ReminderEvent.Toggled(true)), events)
    }

    @Test
    fun `a day cell reports the day and the direction`() {
        setContent(ReminderUiState(enabled = true))

        composeTestRule.onNodeWithContentDescription(saturday()).performScrollTo().performClick()

        assertEquals(listOf(ReminderEvent.DaySelected(DayOfWeek.SATURDAY, selected = true)), events)
    }

    @Test
    fun `the day picker stays live while the reminder is off`() {
        setContent(ReminderUiState(enabled = false))

        composeTestRule.onNodeWithContentDescription(saturday()).performScrollTo().performClick()

        assertEquals(listOf(ReminderEvent.DaySelected(DayOfWeek.SATURDAY, selected = true)), events)
    }

    @Test
    fun `the days already chosen are drawn as chosen`() {
        setContent(ReminderUiState(enabled = true))

        composeTestRule.onNodeWithContentDescription(dayName(DayOfWeek.MONDAY)).assertIsOn()
        composeTestRule.onNodeWithContentDescription(saturday()).assertIsOff()
    }

    @Test
    fun `the time row opens the clock face`() {
        setContent(ReminderUiState(enabled = true))

        composeTestRule.onNodeWithText("Reminder time").performScrollTo().performClick()

        assertEquals(listOf(ReminderEvent.TimeRequested), events)
    }

    @Test
    fun `an empty schedule says so under the picker as well`() {
        setContent(ReminderUiState(enabled = true, reminders = ReminderPreferences(days = emptySet())))

        composeTestRule.onNodeWithText("No days chosen, so nothing is scheduled.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a blocked permission offers the way into system settings`() {
        setContent(ReminderUiState(enabled = true, permission = NotificationPermissionState.DENIED))

        composeTestRule.onNodeWithText("Notifications are blocked").performScrollTo().performClick()

        assertEquals(1, notificationSettingsOpened)
    }

    @Test
    fun `a permission never asked for offers to ask`() {
        setContent(ReminderUiState(enabled = true, permission = NotificationPermissionState.NOT_REQUESTED))

        composeTestRule.onNodeWithText("Allow notifications").performScrollTo().performClick()

        assertEquals(listOf(ReminderEvent.PermissionRequested), events)
    }

    @Test
    fun `neither is drawn while the reminder is switched off`() {
        setContent(ReminderUiState(enabled = false, permission = NotificationPermissionState.DENIED))

        composeTestRule.onNodeWithText("Notifications are blocked").assertDoesNotExist()
    }

    @Test
    fun `a device that cannot fire on the minute says the reminder may be late`() {
        setContent(ReminderUiState(enabled = true, isExact = false))

        composeTestRule.onNodeWithText("May arrive late").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `and that row leads to the exact-alarm page, not to the notification one`() {
        setContent(ReminderUiState(enabled = true, isExact = false))

        composeTestRule.onNodeWithText("May arrive late").performScrollTo().performClick()

        assertEquals(1, exactAlarmSettingsOpened)
        assertEquals(0, notificationSettingsOpened)
    }

    @Test
    fun `and says nothing when it can`() {
        setContent(ReminderUiState(enabled = true, isExact = true))

        composeTestRule.onNodeWithText("May arrive late").assertDoesNotExist()
    }

    private fun setContent(state: ReminderUiState) {
        composeTestRule.setContent {
            TitanTheme {
                ReminderScreen(
                    state = state,
                    onEvent = events::add,
                    onBack = {},
                    onOpenNotificationSettings = { notificationSettingsOpened++ },
                    onOpenExactAlarmSettings = { exactAlarmSettingsOpened++ },
                )
            }
        }
    }

    private fun saturday(): String = dayName(DayOfWeek.SATURDAY)

    /** The day as the picker announces it. */
    private fun dayName(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, Locale.US)

    private companion object {
        /** Monday 27 April 2026, 18:00 UTC. */
        val NEXT_MONDAY: Long = Instant.parse("2026-04-27T18:00:00Z").toEpochMilli()
    }
}
