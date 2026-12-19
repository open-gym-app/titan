package com.titan.feature.settings.reminder

import java.time.DayOfWeek
import java.time.LocalTime

/** Everything the reminder screen can report. */
sealed interface ReminderEvent {

    /** The master switch was flipped. */
    data class Toggled(val enabled: Boolean) : ReminderEvent

    /** One day's cell was tapped, with what it should become. */
    data class DaySelected(
        val day: DayOfWeek,
        val selected: Boolean,
    ) : ReminderEvent

    /** The time row was tapped. */
    data object TimeRequested : ReminderEvent

    /** The clock face was dismissed without a choice. */
    data object TimeDismissed : ReminderEvent

    /** A time was confirmed on the clock face. */
    data class TimeSelected(val time: LocalTime) : ReminderEvent

    /** The user asked to be prompted for the permission, from the row that offers it. */
    data object PermissionRequested : ReminderEvent

    /** The prompt has been raised; drop [ReminderUiState.permissionRequest]. */
    data object PermissionRequestShown : ReminderEvent

    /**
     * Something happened that could have changed what the system allows: the prompt was answered, or the screen came
     * back from the system settings the blocked row leads to.
     */
    data object PermissionRechecked : ReminderEvent

    /** The snackbar has been shown; drop [ReminderUiState.saveFailed]. */
    data object MessageShown : ReminderEvent
}
