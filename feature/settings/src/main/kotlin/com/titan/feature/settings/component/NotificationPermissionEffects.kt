package com.titan.feature.settings.component

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.titan.core.ui.component.NotificationPermissionPrompt

/**
 * The permission prompt, and the two things that can change the answer.
 *
 * @param request the ViewModel wants the prompt raised.
 * @param onRequestShown the prompt has been raised.
 * @param onRecheck something happened that could have changed what the system allows.
 */
@Composable
internal fun NotificationPermissionEffects(
    request: Boolean,
    onRequestShown: () -> Unit,
    onRecheck: () -> Unit,
) {
    NotificationPermissionPrompt(request = request, onRequestShown = onRequestShown, onAnswered = onRecheck)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onRecheck() }
}

/** Opens Android's own notification settings for this app. */
internal fun Context.startAppNotificationSettings() {
    val channels = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (startActivityOrNothing(channels)) return

    startActivityOrNothing(appDetailsSettings())
}

/** Opens the system page that carries this app's exact-alarm switch. */
internal fun Context.startExactAlarmSettings() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val exactAlarms = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (startActivityOrNothing(exactAlarms)) return
    }

    startActivityOrNothing(appDetailsSettings())
}

/** The app's own page in system settings. */
private fun Context.appDetailsSettings(): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** @return whether something opened. */
private fun Context.startActivityOrNothing(intent: Intent): Boolean =
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
