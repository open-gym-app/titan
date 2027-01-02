package com.titan.core.data.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The workout reminder, as one wall-clock alarm per weekday. Each alarm re-arms the week through [ReminderBroadcasts].
 * Without the exact-alarm permission the alarms are inexact. A reminder that fell due earlier today and was never
 * delivered, as on a phone that was off, is posted by the next [sync].
 */
@Singleton
class AndroidReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: Clock,
    private val armed: ArmedReminder,
    private val notice: ReminderNotice,
) : ReminderScheduler {

    override suspend fun sync() = armed.exclusively { rearm() }

    private suspend fun rearm() {
        val preferences = userPreferencesRepository.observe().first()
        val now = clock.nowMillis()
        val zone = ZoneId.systemDefault()
        val isOn = NotificationKind.REMINDERS in preferences.notifications
        val wanted = if (isOn) preferences.reminders.nextOccurrences(now, zone) else emptyMap()
        val isMissed = isOn && armed.get()?.let { preferences.reminders.isStillDue(it, now, zone) } == true

        val exact = isExact()

        DayOfWeek.entries.forEach { day ->
            when (val at = wanted[day]) {
                null -> cancel(day)
                else -> schedule(day, at, exact)
            }
        }

        withContext(NonCancellable) {
            remember(wanted.values.minOrNull())
            if (isMissed) runCatching { notice.post() }
        }
    }

    /** Stores [at] as the next reminder due, or nothing when it can't be written. */
    private suspend fun remember(at: Long?) {
        runCatching { armed.set(at) }.onFailure { runCatching { armed.set(null) } }
    }

    override fun isExact(): Boolean {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
    }

    /**
     * Sets [day]'s alarm for [at]. Best-effort.
     *
     * @param exact what [isExact] answered for this pass.
     */
    private fun schedule(
        day: DayOfWeek,
        at: Long,
        exact: Boolean,
    ) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = reminderIntent(context, day)

        runCatching {
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        }
    }

    /** Cancels [day]'s alarm and its [PendingIntent]. */
    private fun cancel(day: DayOfWeek) {
        val pending = reminderIntent(context, day)
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }
}

/** The broadcast [day]'s alarm delivers. The request code keeps the seven alarms apart. */
internal fun reminderIntent(
    context: Context,
    day: DayOfWeek,
): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        REMINDER_REQUEST_CODE_BASE + day.value,
        reminderBroadcast(context, day),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

internal fun reminderBroadcast(
    context: Context,
    day: DayOfWeek,
): Intent =
    Intent(context, ReminderReceiver::class.java)
        .setAction(ACTION_REMINDER_DUE)
        .putExtra(EXTRA_DAY, day.value)

/** The day [intent] is a reminder for, or null. */
internal fun reminderDayOf(intent: Intent): DayOfWeek? {
    if (intent.action != ACTION_REMINDER_DUE) return null
    return intent.getIntExtra(EXTRA_DAY, 0)
        .takeIf { it in DayOfWeek.MONDAY.value..DayOfWeek.SUNDAY.value }
        ?.let(DayOfWeek::of)
}

private const val ACTION_REMINDER_DUE = "com.titan.core.data.notification.REMINDER_DUE"
private const val EXTRA_DAY = "iso_day_of_week"

/** `DayOfWeek.value` is 1–7. */
private const val REMINDER_REQUEST_CODE_BASE = 10
