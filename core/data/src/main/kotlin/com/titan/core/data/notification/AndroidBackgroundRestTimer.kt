package com.titan.core.data.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import com.titan.core.data.R
import com.titan.core.domain.navigation.DeepLinks
import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationAction
import com.titan.core.domain.notification.NotificationCommand
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationOutcome
import com.titan.core.domain.notification.NotificationTarget
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.timer.BackgroundRest
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestAlertStyle
import com.titan.core.domain.timer.RestTimerSnapshot
import com.titan.core.domain.timer.RingerMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The rest timer as the system keeps it: one notification the platform ticks, and an exact alarm at the deadline, which
 * fires through Doze. Both the alarm and the in-process timer call [expire]; [announced] drops the second.
 */
@Singleton
class AndroidBackgroundRestTimer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val notifier: Notifier,
    private val foreground: AppForegroundState,
) : BackgroundRestTimer {

    /** The expiry already announced. Cleared whenever a rest starts, is held or goes away. */
    @Volatile
    private var announced: BackgroundRest? = null

    override suspend fun set(rest: BackgroundRest?) {
        if (rest == null) return clear()

        when (val snapshot = rest.rest) {
            is RestTimerSnapshot.Running -> countDown(rest, snapshot.deadline)
            is RestTimerSnapshot.Paused -> hold(rest)
            RestTimerSnapshot.Finished -> expire(rest)
            RestTimerSnapshot.Idle -> clear()
        }
    }

    /** A rest in flight: the ticking note and the alarm that ends it. No alarm if the note was not posted. */
    private suspend fun countDown(
        rest: BackgroundRest,
        deadline: Long,
    ) {
        announced = null
        val posted = notifier.post(
            AppNotification(
                kind = NotificationKind.REST_TIMER,
                title = context.getString(R.string.rest_notification_resting),
                body = rest.nextUp(),
                ongoing = true,
                silent = true,
                deepLink = DeepLinks.activeSession(rest.sessionId),
                countdownTo = deadline,
                actions = listOf(
                    NotificationAction(
                        label = context.getString(R.string.rest_notification_skip),
                        target = NotificationTarget.Command(NotificationCommand.SkipRest(rest.session)),
                    ),
                ),
            ),
        )

        if (posted == NotificationOutcome.POSTED) {
            schedule(rest, deadline)
        } else {
            cancelAlarm()
        }
    }

    /** A paused rest: the note stays, and the alarm is cancelled. */
    private suspend fun hold(rest: BackgroundRest) {
        announced = null
        cancelAlarm()
        notifier.post(
            AppNotification(
                kind = NotificationKind.REST_TIMER,
                title = context.getString(R.string.rest_notification_paused),
                body = rest.nextUp(),
                ongoing = true,
                silent = true,
                deepLink = DeepLinks.activeSession(rest.sessionId),
                actions = listOf(
                    NotificationAction(
                        label = context.getString(R.string.rest_notification_skip),
                        target = NotificationTarget.Command(NotificationCommand.SkipRest(rest.session)),
                    ),
                ),
            ),
        )
    }

    /**
     * The rest is over. Announced unless the app is in the foreground, where the in-app alert says it, and silent when
     * the phone is. Cancels the alarm, which a rest shortened past zero leaves pending.
     */
    private suspend fun expire(rest: BackgroundRest) {
        cancelAlarm()

        if (foreground.isInForeground()) {
            announced = null
            notifier.cancel(NotificationKind.REST_TIMER)
            return
        }

        if (announced == rest) return
        announced = rest

        notifier.post(
            AppNotification(
                kind = NotificationKind.REST_TIMER,
                title = context.getString(R.string.rest_notification_over),
                body = rest.nextUp(),
                silent = !RestAlertStyle.forRingerMode(context.ringerMode()).isAudible,
                deepLink = DeepLinks.activeSession(rest.sessionId),
            ),
        )
    }

    /** No rest at all: the note and the alarm both come down. */
    private suspend fun clear() {
        announced = null
        cancelAlarm()
        notifier.cancel(NotificationKind.REST_TIMER)
    }

    /** Sets the alarm for [deadline] on the wall clock, inexact if the exact-alarm permission was revoked. */
    private fun schedule(
        rest: BackgroundRest,
        deadline: Long,
    ) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = expiryIntent(context, rest)

        runCatching {
            if (manager.canScheduleExactAlarmsCompat()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pending)
            }
        }
    }

    /** Takes the alarm back, whichever rest it was for. */
    private fun cancelAlarm() {
        val pending = expiryIntent(context, rest = null)
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }

    /** "Bench press · set 3", or just the part that is known. */
    private fun BackgroundRest.nextUp(): String =
        when {
            setNumber == null -> context.getString(R.string.rest_notification_untied)
            exerciseName == null -> context.getString(R.string.rest_notification_next_set, setNumber)
            else -> context.getString(R.string.rest_notification_next_up, exerciseName, setNumber)
        }
}

/** Whether this device will let the app set an exact alarm. */
private fun AlarmManager.canScheduleExactAlarmsCompat(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()

/** The device's ringer switch; an unreadable one reads as [RingerMode.NORMAL]. */
private fun Context.ringerMode(): RingerMode =
    when ((getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
        else -> RingerMode.NORMAL
    }

/** The broadcast the alarm delivers, carrying the whole rest. A null [rest] builds the intent that cancels. */
internal fun expiryIntent(
    context: Context,
    rest: BackgroundRest?,
): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        REST_EXPIRY_REQUEST_CODE,
        restExpiredBroadcast(context, rest),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

internal fun restExpiredBroadcast(
    context: Context,
    rest: BackgroundRest?,
): Intent =
    Intent(context, RestTimerReceiver::class.java)
        .setAction(ACTION_REST_EXPIRED)
        .apply {
            if (rest != null) {
                putExtra(EXTRA_SESSION_ID, rest.sessionId)
                rest.sessionCreatedAt?.let { putExtra(EXTRA_SESSION_CREATED_AT, it) }
                putExtra(EXTRA_EXERCISE_NAME, rest.exerciseName)
                rest.setNumber?.let { putExtra(EXTRA_SET_NUMBER, it) }
            }
        }

/** The rest [intent] describes, already [RestTimerSnapshot.Finished], or null if it describes none. */
internal fun expiredRestOf(intent: Intent): BackgroundRest? {
    if (intent.action != ACTION_REST_EXPIRED) return null
    val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0L).takeIf { it > 0 } ?: return null
    val setNumber = intent.getIntExtra(EXTRA_SET_NUMBER, 0).takeIf { it > 0 }

    return BackgroundRest(
        sessionId = sessionId,
        exerciseName = intent.getStringExtra(EXTRA_EXERCISE_NAME)?.takeIf { setNumber != null },
        setNumber = setNumber,
        rest = RestTimerSnapshot.Finished,
        sessionCreatedAt = intent.takeIf { it.hasExtra(EXTRA_SESSION_CREATED_AT) }
            ?.getLongExtra(EXTRA_SESSION_CREATED_AT, 0L),
    )
}

private const val ACTION_REST_EXPIRED = "com.titan.core.data.notification.REST_EXPIRED"
private const val EXTRA_SESSION_ID = "session_id"
private const val EXTRA_SESSION_CREATED_AT = "session_created_at"
private const val EXTRA_EXERCISE_NAME = "exercise_name"
private const val EXTRA_SET_NUMBER = "set_number"

/** The request code of the rest expiry alarm. */
private const val REST_EXPIRY_REQUEST_CODE = 1
