package com.titan.core.data.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import com.titan.core.domain.notification.ReminderScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Re-arms the reminders after a reboot, an update, a clock or time zone change, or the exact-alarm permission being
 * granted. Rest and idle alarms are not restored.
 */
class BootReceiver : SuspendingBroadcastReceiver() {

    override suspend fun handle(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action !in HANDLED_ACTIONS) return

        val scheduler = EntryPointAccessors
            .fromApplication(context.applicationContext, ReminderSchedulerEntryPoint::class.java)
            .reminderScheduler()

        runCatching { scheduler.sync() }
    }

    private companion object {

        /** The broadcasts this receiver acts on. */
        @SuppressLint("InlinedApi")
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ReminderSchedulerEntryPoint {
    fun reminderScheduler(): ReminderScheduler
}
