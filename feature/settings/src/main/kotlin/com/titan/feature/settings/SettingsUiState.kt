package com.titan.feature.settings

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationPermissionState

/**
 * Everything the settings screen draws, as one value.
 *
 * @param preferences the stored settings.
 * @param footprint how much of the user's own work is on the device, for the delete-all dialog.
 * @param dialog which picker is open, if any.
 * @param isDeleting a wipe is running.
 * @param message a one-shot outcome to show and forget.
 * @param notificationPermission whether the system will carry what the notification switches ask for.
 * @param missingDefaultTemplates the names of the default templates the user has deleted, in the order the app defines
 *   them.
 * @param notificationPermissionRequest a one-shot: raise the system permission prompt.
 * @param healthConnectOffered whether Health Connect can be used on this phone, or can be once it is installed or
 *   updated, which is whether its row is drawn at all.
 */
@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val footprint: DataFootprint = DataFootprint(),
    val dialog: SettingsDialog? = null,
    val isDeleting: Boolean = false,
    val message: SettingsMessage? = null,
    val missingDefaultTemplates: List<String> = emptyList(),
    val notificationPermission: NotificationPermissionState = NotificationPermissionState.GRANTED,
    val notificationPermissionRequest: Boolean = false,
    val healthConnectOffered: Boolean = false,
)

/** The picker a row opens. */
enum class SettingsDialog {
    THEME,
    UNITS,
    REST_DURATION,
    BAR_WEIGHT,
    TRAINING_GOAL,
    FITNESS_LEVEL,
    ONE_REP_MAX_FORMULA,
    WEEKLY_GOAL,

    /** Putting back the default templates the user deleted. */
    RESTORE_TEMPLATES,

    /** The destructive one. */
    DELETE_ALL,
}

/** Something that happened and needs saying once. */
sealed interface SettingsMessage {

    /** A preference write failed. */
    data object SaveFailed : SettingsMessage

    /** The wipe finished. */
    data object DeleteSucceeded : SettingsMessage

    /** The wipe threw. */
    data object DeleteFailed : SettingsMessage

    /** [count] default templates are back in the template list. */
    data class TemplatesRestored(val count: Int) : SettingsMessage

    /** Restoring threw, a default was refused, or one names an exercise the catalogue lacks. */
    data object RestoreFailed : SettingsMessage
}
