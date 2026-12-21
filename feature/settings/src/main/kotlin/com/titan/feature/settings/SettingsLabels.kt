package com.titan.feature.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.notification.NotificationKind

/** What the snackbar says for this message. */
@Composable
internal fun SettingsMessage.text(): String =
    when (this) {
        SettingsMessage.SaveFailed -> stringResource(R.string.settings_save_failed)

        SettingsMessage.DeleteSucceeded -> stringResource(R.string.settings_delete_done)

        SettingsMessage.DeleteFailed -> stringResource(R.string.settings_delete_failed)

        is SettingsMessage.TemplatesRestored -> if (count == 0) {
            stringResource(R.string.settings_restore_templates_none_done)
        } else {
            pluralStringResource(R.plurals.settings_restore_templates_done, count, count)
        }

        SettingsMessage.RestoreFailed -> stringResource(R.string.settings_restore_templates_failed)
    }

/** What a notification switch is called. */
@StringRes
internal fun NotificationKind.labelRes(): Int =
    when (this) {
        NotificationKind.REMINDERS -> R.string.settings_reminders
        NotificationKind.REST_TIMER -> R.string.settings_rest_timer_alerts
        NotificationKind.SESSION -> R.string.settings_unfinished_session
        NotificationKind.PROGRESSION -> R.string.settings_streak_protection
    }

/** The line under the label: what stops arriving when the switch goes off. */
@StringRes
internal fun NotificationKind.detailRes(): Int =
    when (this) {
        NotificationKind.REMINDERS -> R.string.settings_reminders_detail
        NotificationKind.REST_TIMER -> R.string.settings_rest_timer_alerts_detail
        NotificationKind.SESSION -> R.string.settings_unfinished_session_detail
        NotificationKind.PROGRESSION -> R.string.settings_streak_protection_detail
    }
