package com.titan.core.data.notification

import android.content.Context
import android.content.Intent
import com.titan.core.domain.notification.ReminderScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/** A scheduled reminder falling due. The handling is in [ReminderBroadcasts], which tests can construct. */
class ReminderReceiver : SuspendingBroadcastReceiver() {

    override suspend fun handle(
        context: Context,
        intent: Intent,
    ) {
        EntryPointAccessors
            .fromApplication(context.applicationContext, ReminderEntryPoint::class.java)
            .reminderBroadcasts()
            .handle(intent)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ReminderEntryPoint {
    fun reminderBroadcasts(): ReminderBroadcasts
}

/** Posts the reminder and re-arms the week: [ReminderScheduler.sync] re-arms every day. */
@Singleton
class ReminderBroadcasts @Inject constructor(
    private val notice: ReminderNotice,
    private val armed: ArmedReminder,
    private val scheduler: ReminderScheduler,
) {

    suspend fun handle(intent: Intent) {
        reminderDayOf(intent) ?: return

        runCatching { armed.set(null) }
        runCatching { notice.post() }

        runCatching { scheduler.sync() }
    }
}
