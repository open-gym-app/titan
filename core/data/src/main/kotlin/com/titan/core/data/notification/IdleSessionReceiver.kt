package com.titan.core.data.notification

import android.content.Context
import android.content.Intent
import com.titan.core.data.R
import com.titan.core.domain.model.FinishOrigin
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.navigation.DeepLinks
import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationAction
import com.titan.core.domain.notification.NotificationCommand
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationTarget
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.usecase.DiscardSessionUseCase
import com.titan.core.domain.usecase.FinishSessionUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The idle nudge going off, or one of its buttons pressed. The handling is in [IdleSessionBroadcasts], which tests can
 * construct.
 */
class IdleSessionReceiver : SuspendingBroadcastReceiver() {

    override suspend fun handle(
        context: Context,
        intent: Intent,
    ) {
        EntryPointAccessors
            .fromApplication(context.applicationContext, IdleSessionEntryPoint::class.java)
            .idleSessionBroadcasts()
            .handle(intent)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface IdleSessionEntryPoint {
    fun idleSessionBroadcasts(): IdleSessionBroadcasts
}

/**
 * Handles [IdleSessionReceiver]'s broadcasts, with no screen alive: [attach] puts the state machine back over the
 * session first. Every press names its session by id and creation time.
 */
@Singleton
class IdleSessionBroadcasts @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val idleSessionMonitor: IdleSessionMonitor,
    private val notifier: Notifier,
    private val resumeSession: ResumeSessionUseCase,
    private val finishSession: FinishSessionUseCase,
    private val discardSession: DiscardSessionUseCase,
) {

    suspend fun handle(intent: Intent) {
        idleSessionOf(intent)?.let { session ->
            nudge(session)
            return
        }

        when (val command = NotificationCommands.of(intent)) {
            is NotificationCommand.FinishSession ->
                close(command.session) { finishSession(FinishOrigin.NOTIFICATION_ACTION, expected = command.session) }

            is NotificationCommand.DiscardSession ->
                close(command.session) { discardSession(command.session, onlyIfNothingLogged = true) }

            is NotificationCommand.SkipRest, null -> Unit
        }
    }

    /** Says the session has gone quiet, unless it has finished, changed or gone. */
    private suspend fun nudge(expected: SessionRef) {
        val session = sessionRepository.getActive().first()?.takeIf(expected::matches)
        if (session == null) {
            notifier.cancel(NotificationKind.SESSION)
            return
        }

        val sessionId = session.id
        val logged = sessionRepository.getSetsForSession(sessionId).first().count { it.isCompleted }
        val deepLink = DeepLinks.activeSession(sessionId)

        notifier.post(
            AppNotification(
                kind = NotificationKind.SESSION,
                title = context.getString(R.string.idle_session_title),
                body = idleBody(session.name, logged),
                deepLink = deepLink,
                actions = listOf(
                    NotificationAction(
                        label = context.getString(R.string.idle_session_resume),
                        target = NotificationTarget.Screen(deepLink),
                    ),
                    when {
                        logged > 0 -> NotificationAction(
                            label = context.getString(R.string.idle_session_finish),
                            target = NotificationTarget.Command(
                                NotificationCommand.FinishSession(SessionRef.of(session)),
                            ),
                        )

                        else -> NotificationAction(
                            label = context.getString(R.string.idle_session_discard),
                            target = NotificationTarget.Command(
                                NotificationCommand.DiscardSession(SessionRef.of(session)),
                            ),
                        )
                    },
                ),
            ),
        )
    }

    /**
     * Closes out a session after re-attaching to it. The nudge is cleared first, whether or not the transition
     * succeeds.
     */
    private suspend fun close(
        session: SessionRef,
        transition: suspend () -> Result<*>,
    ) {
        idleSessionMonitor.disarm()

        val applied = runCatching { attach(session) && transition().isSuccess }.getOrDefault(false)

        if (!applied) runCatching { idleSessionMonitor.arm() }
    }

    /**
     * Puts the state machine over [session], adopting its row if nothing is open. Returns false if another session is
     * open.
     */
    private suspend fun attach(session: SessionRef): Boolean {
        val open = sessionStateRepository.observe().first().openSessionId
        if (open != null) return open == session.sessionId
        return resumeSession(expected = session).isSuccess
    }

    /** "Push day · 12 sets logged, nothing since", with the name left out where there is none. */
    private fun idleBody(
        name: String?,
        logged: Int,
    ): String {
        val activity = when (logged) {
            0 -> context.getString(R.string.idle_session_nothing_logged)
            else -> context.resources.getQuantityString(R.plurals.idle_session_sets, logged, logged)
        }

        return when (name) {
            null -> activity
            else -> context.getString(R.string.idle_session_body, name, activity)
        }
    }
}
