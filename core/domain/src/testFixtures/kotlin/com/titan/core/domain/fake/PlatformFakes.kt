package com.titan.core.domain.fake

import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.timer.BackgroundRest
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestSkipRequests
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/** The notification permission as the test left it. */
class FakeNotificationPermission(
    var allowed: Boolean = true,
    var runtimePermissionRequired: Boolean = true,
) : NotificationPermission {

    override val isRuntimePermissionRequired: Boolean get() = runtimePermissionRequired

    override fun areNotificationsAllowed(): Boolean = allowed
}

/** The reminder alarms, as a count of the syncs asked for. */
class RecordingReminderScheduler(var exact: Boolean = true) : ReminderScheduler {

    var syncs = 0
        private set

    /** Runs inside every [sync], once it is counted. */
    var onSync: () -> Unit = {}

    /** Thrown by [sync], after it is counted. */
    var failure: Throwable? = null

    override suspend fun sync() {
        syncs++
        onSync()
        failure?.let { throw it }
    }

    override fun isExact(): Boolean = exact
}

/** The rest the operating system holds, as every call it was told, oldest first. */
class RecordingBackgroundRestTimer : BackgroundRestTimer {

    val published = mutableListOf<BackgroundRest?>()

    /** The last thing published: a rest, or null for "there is no rest" and for nothing yet. */
    val current: BackgroundRest? get() = published.lastOrNull()

    override suspend fun set(rest: BackgroundRest?) {
        published += rest
    }
}

class FakeRestSkipRequests : RestSkipRequests {

    private val requests = MutableSharedFlow<Long>()

    override val skipped: Flow<Long> = requests

    override suspend fun skip(sessionId: Long) = requests.emit(sessionId)
}

/** The idle nudge, as every call it was given, oldest first. */
class RecordingIdleSessionMonitor : IdleSessionMonitor {

    val calls = mutableListOf<Call>()

    val isArmed: Boolean get() = calls.lastOrNull() == Call.ARMED

    val disarms: Int get() = calls.count { it == Call.DISARMED }

    override suspend fun arm() {
        calls += Call.ARMED
    }

    override suspend fun disarm() {
        calls += Call.DISARMED
    }

    enum class Call { ARMED, DISARMED }
}

/** The platform half of the auto-backup toggle, counted. */
class RecordingAutoBackupScheduler : AutoBackupScheduler {

    private val schedules = MutableStateFlow(0)
    private val cancels = MutableStateFlow(0)

    val scheduleCount: Int get() = schedules.value

    val cancelCount: Int get() = cancels.value

    /** When true, [schedule] throws the way `WorkManager.getInstance` does on a broken process. */
    var failsToSchedule = false

    override fun schedule() {
        if (failsToSchedule) error("WorkManager is not initialised")
        schedules.update { it + 1 }
    }

    override fun cancel() {
        cancels.update { it + 1 }
    }

    /** Suspends until [schedule] has been called at least once. */
    suspend fun awaitSchedule() {
        schedules.first { it >= 1 }
    }

    /** Suspends until [cancel] has been called at least once. */
    suspend fun awaitCancel() {
        cancels.first { it >= 1 }
    }
}

/** The body sync queue as the `(id, measured at)` pairs it was asked for. */
class RecordingBodySyncScheduler : HealthConnectBodySyncScheduler {

    val requested = mutableListOf<Pair<Long, Long>>()

    /** Thrown instead of queueing. */
    var failure: RuntimeException? = null

    override fun requestSync(
        measurementId: Long,
        measuredAt: Long,
    ) {
        failure?.let { throw it }
        requested += measurementId to measuredAt
    }
}
