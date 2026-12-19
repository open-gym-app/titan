package com.titan.core.data.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.time.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** The idle nudge, as an inexact alarm. [arm] reads the deadline from the store. */
@Singleton
class AndroidIdleSessionMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionRepository: SessionRepository,
    private val notifier: Notifier,
    private val clock: Clock,
) : IdleSessionMonitor {

    /** Points the alarm at the session as it stands, and clears anything already said. */
    override suspend fun arm() {
        notifier.cancel(NotificationKind.SESSION)

        val session = sessionRepository.getActive().first()
        if (session == null) {
            cancelAlarm()
            return
        }

        val deadline = idleDeadline(session)
        if (deadline <= clock.nowMillis()) {
            cancelAlarm()
            return
        }

        schedule(SessionRef.of(session), deadline)
    }

    override suspend fun disarm() {
        cancelAlarm()
        notifier.cancel(NotificationKind.SESSION)
    }

    /** When [session] counts as idle: its last completed set, or its start if it has none, plus the threshold. */
    private suspend fun idleDeadline(session: WorkoutSession): Long {
        val lastSetAt = sessionRepository.getSetsForSession(session.id).first()
            .filter(WorkoutSet::isCompleted)
            .maxOfOrNull(WorkoutSet::completedAt)

        return (lastSetAt ?: session.createdAt) + IdleSessionMonitor.IDLE_THRESHOLD.inWholeMilliseconds
    }

    /** Replaces whatever was pending with one wake-up at [deadline]. Best-effort. */
    private fun schedule(
        session: SessionRef,
        deadline: Long,
    ) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, idleIntent(context, session))
        }
    }

    /** Takes the alarm back, whichever session it was for. */
    private fun cancelAlarm() {
        val pending = idleIntent(context, session = null)
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }
}

/**
 * The broadcast the idle alarm delivers. Carries only the session's id and creation time; the rest is read when it
 * fires. A null [session] builds the intent that cancels.
 */
internal fun idleIntent(
    context: Context,
    session: SessionRef?,
): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        IDLE_SESSION_REQUEST_CODE,
        idleSessionBroadcast(context, session),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

internal fun idleSessionBroadcast(
    context: Context,
    session: SessionRef?,
): Intent =
    Intent(context, IdleSessionReceiver::class.java)
        .setAction(ACTION_SESSION_IDLE)
        .apply {
            if (session != null) putExtra(EXTRA_SESSION_ID, session.sessionId)
            session?.createdAt?.let { putExtra(EXTRA_SESSION_CREATED_AT, it) }
        }

/** The session [intent] says has gone idle, or null without both an id and a creation time. */
internal fun idleSessionOf(intent: Intent): SessionRef? {
    if (intent.action != ACTION_SESSION_IDLE || !intent.hasExtra(EXTRA_SESSION_CREATED_AT)) return null
    val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0L).takeIf { it > 0 } ?: return null
    return SessionRef(sessionId = sessionId, createdAt = intent.getLongExtra(EXTRA_SESSION_CREATED_AT, 0L))
}

private const val ACTION_SESSION_IDLE = "com.titan.core.data.notification.SESSION_IDLE"
private const val EXTRA_SESSION_ID = "session_id"
private const val EXTRA_SESSION_CREATED_AT = "session_created_at"

/** The request code of the idle session alarm. */
private const val IDLE_SESSION_REQUEST_CODE = 2
