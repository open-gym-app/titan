package com.titan.core.data.notification

import android.content.Context
import android.content.Intent
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.notification.NotificationCommand

/** Writes a [NotificationCommand] into an [Intent] and reads it back. [intent] also picks the receiver. */
internal object NotificationCommands {

    /** Persisted in intents already posted. */
    private const val ACTION_SKIP_REST = "com.titan.core.data.notification.SKIP_REST"
    private const val ACTION_FINISH_SESSION = "com.titan.core.data.notification.FINISH_SESSION"
    private const val ACTION_DISCARD_SESSION = "com.titan.core.data.notification.DISCARD_SESSION"

    private const val EXTRA_SESSION_ID = "session_id"
    private const val EXTRA_SESSION_CREATED_AT = "session_created_at"

    fun intent(
        context: Context,
        command: NotificationCommand,
    ): Intent =
        when (command) {
            is NotificationCommand.SkipRest ->
                broadcast<RestTimerReceiver>(context, ACTION_SKIP_REST, command.session.sessionId)
                    .putSessionToken(command.session)

            is NotificationCommand.FinishSession ->
                broadcast<IdleSessionReceiver>(context, ACTION_FINISH_SESSION, command.session.sessionId)
                    .putSessionToken(command.session)

            is NotificationCommand.DiscardSession ->
                broadcast<IdleSessionReceiver>(context, ACTION_DISCARD_SESSION, command.session.sessionId)
                    .putSessionToken(command.session)
        }

    /**
     * The command [intent] carries, or null. The two that end a workout also need the session's creation time; "Skip
     * rest" is accepted without it.
     */
    fun of(intent: Intent): NotificationCommand? {
        val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, NO_SESSION).takeIf { it != NO_SESSION }
            ?: return null

        return when (intent.action) {
            ACTION_SKIP_REST -> NotificationCommand.SkipRest(sessionRefOf(intent, sessionId) ?: SessionRef(sessionId))
            ACTION_FINISH_SESSION -> sessionRefOf(intent, sessionId)?.let(NotificationCommand::FinishSession)
            ACTION_DISCARD_SESSION -> sessionRefOf(intent, sessionId)?.let(NotificationCommand::DiscardSession)
            else -> null
        }
    }

    /** Writes [session]'s creation time beside the id [broadcast] already put on this intent, when it has one. */
    private fun Intent.putSessionToken(session: SessionRef): Intent =
        apply { session.createdAt?.let { putExtra(EXTRA_SESSION_CREATED_AT, it) } }

    /** The session [intent] names, with its creation time, or null when the time is missing. */
    private fun sessionRefOf(
        intent: Intent,
        sessionId: Long,
    ): SessionRef? {
        if (!intent.hasExtra(EXTRA_SESSION_CREATED_AT)) return null
        return SessionRef(sessionId = sessionId, createdAt = intent.getLongExtra(EXTRA_SESSION_CREATED_AT, 0L))
    }

    /** Derived from the command. */
    fun requestCode(command: NotificationCommand): Int = command.hashCode()

    private inline fun <reified T> broadcast(
        context: Context,
        action: String,
        sessionId: Long,
    ): Intent =
        Intent(context, T::class.java)
            .setAction(action)
            .putExtra(EXTRA_SESSION_ID, sessionId)

    /** No session row has this id. */
    private const val NO_SESSION = -1L
}
