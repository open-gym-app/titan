package com.titan.core.data.notification

import android.content.Context
import android.content.Intent
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.notification.NotificationCommand
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestSkipRequests
import com.titan.core.domain.timer.RestTimerSnapshot
import com.titan.core.domain.usecase.SessionLifecycleLock
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A rest running out, or skipped from its notification. The handling is in [RestTimerBroadcasts], which tests can
 * construct.
 */
class RestTimerReceiver : SuspendingBroadcastReceiver() {

    override suspend fun handle(
        context: Context,
        intent: Intent,
    ) {
        EntryPointAccessors
            .fromApplication(context.applicationContext, RestTimerEntryPoint::class.java)
            .restTimerBroadcasts()
            .handle(intent)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface RestTimerEntryPoint {
    fun restTimerBroadcasts(): RestTimerBroadcasts
}

/**
 * Handles [RestTimerReceiver]'s broadcasts, with or without a screen alive. Acts only for the open workout. Checking
 * and acting run under [SessionLifecycleLock].
 */
@Singleton
class RestTimerBroadcasts @Inject constructor(
    private val backgroundRestTimer: BackgroundRestTimer,
    private val skipRequests: RestSkipRequests,
    private val drafts: InProgressSessionRepository,
    private val sessions: SessionRepository,
) {

    private val sessionLock = SessionLifecycleLock.SHARED

    suspend fun handle(intent: Intent) {
        expiredRestOf(intent)?.let { expired ->
            sessionLock.withTransition {
                backgroundRestTimer.set(expired.takeIf { isOpenWorkout(expired.session) })
            }
            return
        }

        when (val command = NotificationCommands.of(intent)) {
            is NotificationCommand.SkipRest -> skip(command.session)

            is NotificationCommand.FinishSession,
            is NotificationCommand.DiscardSession,
            null,
            -> Unit
        }
    }

    /**
     * Ends the rest: the note and alarm first, then, if [session] is the open workout, the live countdown and the
     * draft.
     */
    private suspend fun skip(session: SessionRef) {
        backgroundRestTimer.set(null)
        sessionLock.withTransition {
            if (isOpenWorkout(session)) {
                skipRequests.skip(session.sessionId)
                forgetRest(session)
            }
        }
    }

    /** Clears the countdown in the draft, if it is the draft of [session]. Best-effort. */
    private suspend fun forgetRest(session: SessionRef) {
        runCatching {
            val draft = drafts.load()
            if (draft != null && draft.isOf(session) && draft.restTimer != RestTimerSnapshot.Idle) {
                drafts.save(draft.copy(restTimer = RestTimerSnapshot.Idle))
            }
        }
    }

    /**
     * Whether [session] is the open workout: the draft's, or the row still in progress. An unreadable row counts as
     * yes.
     */
    private suspend fun isOpenWorkout(session: SessionRef): Boolean {
        val draft = runCatching { drafts.load() }.getOrNull()
        if (draft != null && draft.isOf(session)) return true
        return runCatching { sessions.getActive().first() }
            .fold(onSuccess = { it != null && session.matches(it) }, onFailure = { true })
    }

    /** Whether this draft is of [session]. A draft's `startedAt` is its row's `created_at`. */
    private fun ActiveSession.isOf(session: SessionRef): Boolean =
        sessionId == session.sessionId && (session.createdAt == null || startedAt == session.createdAt)
}
