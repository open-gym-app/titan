package com.titan.core.ui.component

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.titan.core.domain.timer.RestAlertStyle
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.domain.timer.RingerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Says the rest is over, to somebody who is not looking at the phone.
 *
 * @param state the rest timer, as the screen already has it.
 * @param enabled false silences it.
 */
@Composable
fun RestExpiryAlert(
    state: RestTimerState,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val tone = rememberNotificationTone(enabled)

    var wasRunning by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { wasRunning = false }

    LaunchedEffect(state) {
        if (enabled && wasRunning && state is RestTimerState.Finished) {
            val style = RestAlertStyle.forRingerMode(context.ringerMode())
            if (style.vibration) context.vibrateRestOver()
            if (style.tone) tone?.playSafely()
        }
        wasRunning = state is RestTimerState.Running
    }
}

/** The device's notification sound, looked up once off the main thread and held for as long as the alert is on screen. */
@Composable
private fun rememberNotificationTone(enabled: Boolean): Ringtone? {
    val context = LocalContext.current
    var tone by remember { mutableStateOf<Ringtone?>(null) }

    LaunchedEffect(context, enabled) {
        if (!enabled) return@LaunchedEffect
        tone = withContext(Dispatchers.IO) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                uri?.let { RingtoneManager.getRingtone(context, it) }
            }.getOrNull()
        }
    }

    DisposableEffect(tone) { onDispose { runCatching { tone?.stop() } } }

    return tone
}

/** The device's ringer switch, as the domain names it. */
private fun Context.ringerMode(): RingerMode =
    when ((getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
        else -> RingerMode.NORMAL
    }

/** Plays the notification sound once, off the main thread. */
private suspend fun Ringtone.playSafely() {
    withContext(Dispatchers.IO) { runCatching { play() } }
}

/** Buzzes the phone twice, or not at all. */
private fun Context.vibrateRestOver() {
    val vibrator = defaultVibrator() ?: return
    if (!vibrator.hasVibrator()) return

    val effect = VibrationEffect.createWaveform(REST_OVER_PATTERN, NO_REPEAT)
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, notificationVibrationAttributes())
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, NOTIFICATION_AUDIO_ATTRIBUTES)
        }
    }
}

/** The device's vibrator, by whichever service the platform level exposes it through. */
private fun Context.defaultVibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

/** Wait, buzz, wait, buzz — in milliseconds, starting from off. */
private val REST_OVER_PATTERN = longArrayOf(0, 180, 120, 180)

/** [VibrationEffect.createWaveform]'s "play it once and stop". */
private const val NO_REPEAT = -1

/** Announced as a notification. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun notificationVibrationAttributes(): VibrationAttributes =
    VibrationAttributes.Builder()
        .setUsage(VibrationAttributes.USAGE_NOTIFICATION)
        .build()

/** [notificationVibrationAttributes] for API 26 to 32. */
private val NOTIFICATION_AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()
