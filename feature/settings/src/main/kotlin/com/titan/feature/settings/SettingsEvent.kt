package com.titan.feature.settings

import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.notification.NotificationKind
import kotlin.time.Duration

/** Everything the settings screen can report. */
sealed interface SettingsEvent {

    /** A row that opens a picker was tapped. */
    data class DialogRequested(val dialog: SettingsDialog) : SettingsEvent

    /** The open picker was dismissed without a choice. */
    data object DialogDismissed : SettingsEvent

    data class ThemeSelected(val theme: ThemePreference) : SettingsEvent

    data class UnitSystemSelected(val unitSystem: UnitSystem) : SettingsEvent

    data class RestDurationSelected(val duration: Duration) : SettingsEvent

    /** A bar weight, already converted to the milligrams everything is stored in. */
    data class BarWeightSelected(val milligrams: Long) : SettingsEvent

    /** A training goal, and under CUSTOM the range and step it runs on. */
    data class TrainingGoalSelected(
        val goal: TrainingGoal,
        val customRepRange: RepRange? = null,
        val customIncrement: Long? = null,
    ) : SettingsEvent

    data class FitnessLevelSelected(val level: FitnessLevel) : SettingsEvent

    data class OneRepMaxFormulaSelected(val formula: OneRepMaxFormula) : SettingsEvent

    /** A weekly workout goal was picked. */
    data class WeeklyGoalSelected(val goal: Int) : SettingsEvent

    /** The warm-up suggestions switch was flipped. */
    data class WarmupSuggestionsToggled(val enabled: Boolean) : SettingsEvent

    /** The switch that says whether the rest timer's sheet comes up on its own was flipped. */
    data class AutoOpenRestTimerToggled(val enabled: Boolean) : SettingsEvent

    /** The user confirmed putting back the default templates they deleted. */
    data object RestoreDefaultTemplatesConfirmed : SettingsEvent

    /** The user typed the confirmation word and pressed the destructive button. */
    data object DeleteAllConfirmed : SettingsEvent

    /** The notifications group's events, gathered under one name. */
    sealed interface Notification : SettingsEvent {

        /** A notification switch was flipped. */
        data class Toggled(
            val kind: NotificationKind,
            val enabled: Boolean,
        ) : Notification

        /** The user asked to be prompted for the permission, from the row that offers it. */
        data object PermissionRequested : Notification

        /** The prompt has been raised; drop [SettingsUiState.notificationPermissionRequest]. */
        data object PermissionRequestShown : Notification

        /**
         * Something happened that could have changed the permission: the prompt was answered, or the screen came back
         * from the system settings the blocked row leads to.
         */
        data object PermissionRechecked : Notification
    }

    /** The screen came back to the foreground: ask again whether Health Connect is there. */
    data object HealthConnectRechecked : SettingsEvent

    /** The snackbar has been shown; drop [SettingsUiState.message]. */
    data object MessageShown : SettingsEvent
}
