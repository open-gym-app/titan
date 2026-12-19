package com.titan.core.domain.notification

/** Keeps the platform's alarms pointed at the user's [ReminderPreferences]. */
interface ReminderScheduler {

    /** Points the alarms at the stored reminder, replacing whatever was pending. */
    suspend fun sync()

    /** Whether this device will let the app fire an alarm on the minute. */
    fun isExact(): Boolean
}
