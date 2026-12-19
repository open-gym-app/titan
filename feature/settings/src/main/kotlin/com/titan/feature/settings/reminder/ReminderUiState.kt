package com.titan.feature.settings.reminder

import androidx.compose.runtime.Immutable
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.ReminderPreferences

/**
 * Everything the reminder screen draws, as one value.
 *
 * @param enabled whether the user wants workout reminders at all.
 * @param reminders which days and what time.
 * @param nextOccurrence when the next reminder is due, as epoch millis UTC, or null when there is none.
 * @param permission whether the system will carry what the switch asks for.
 * @param isExact whether this device lets the app fire the alarm on the minute.
 * @param permissionRequest a one-shot: raise the system permission prompt.
 * @param timePickerOpen whether the clock face is up.
 * @param saveFailed a write was refused and the controls have snapped back to what is stored.
 */
@Immutable
data class ReminderUiState(
    val enabled: Boolean = false,
    val reminders: ReminderPreferences = ReminderPreferences(),
    val nextOccurrence: Long? = null,
    val permission: NotificationPermissionState = NotificationPermissionState.GRANTED,
    val isExact: Boolean = true,
    val permissionRequest: Boolean = false,
    val timePickerOpen: Boolean = false,
    val saveFailed: Boolean = false,
) {

    /** Whether the screen has a next reminder to name. */
    val hasNextOccurrence: Boolean get() = nextOccurrence != null && permission.isGranted
}
