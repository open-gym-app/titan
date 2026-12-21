package com.titan.core.domain.notification

import com.titan.core.domain.model.SessionRef

/**
 * One notification and its kind.
 *
 * @param kind what this is, which decides the channel it goes to, the preference that gates it and the id it takes.
 * @param title the first line, and the only one a lock screen that hides sensitive content shows.
 * @param body the second.
 * @param tag distinguishes two live notifications of the same [kind].
 * @param ongoing the user cannot swipe it away, and it stays until the app cancels it.
 * @param silent posted without a sound, a buzz or a heads-up, however loud its channel is.
 * @param deepLink where a tap lands, as an `titan://` URI from [com.titan.core.domain.navigation.DeepLinks].
 * @param countdownTo epoch millis UTC the platform counts down to, drawn in place of the timestamp and ticked by the
 *   system itself.
 * @param actions buttons along the bottom, in order.
 */
data class AppNotification(
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val tag: String? = null,
    val ongoing: Boolean = false,
    val silent: Boolean = false,
    val deepLink: String? = null,
    val countdownTo: Long? = null,
    val actions: List<NotificationAction> = emptyList(),
)

/**
 * A button on a notification: what it says, and what it does.
 *
 * @param label the word on the button.
 * @param target what pressing it means.
 */
data class NotificationAction(
    val label: String,
    val target: NotificationTarget,
)

/** Where a notification's button leads. */
sealed interface NotificationTarget {

    /** Opens a screen, by an `titan://` URI from [com.titan.core.domain.navigation.DeepLinks]. */
    data class Screen(val deepLink: String) : NotificationTarget

    /** Carries out [command] with no screen at all. */
    data class Command(val command: NotificationCommand) : NotificationTarget
}

/** Something a notification's button asks the app to do, with nothing of it on screen. */
sealed interface NotificationCommand {

    /** End the rest running in [session] now. */
    data class SkipRest(val session: SessionRef) : NotificationCommand

    /** Close [session] out with what it has logged, from the idle nudge. */
    data class FinishSession(val session: SessionRef) : NotificationCommand

    /** Throw [session] away, from the idle nudge. */
    data class DiscardSession(val session: SessionRef) : NotificationCommand
}

/** What became of a [AppNotification] handed to a [Notifier]. */
enum class NotificationOutcome {

    /** Handed to the system. */
    POSTED,

    /** The user turned this kind off. */
    SUPPRESSED_BY_PREFERENCE,

    /** The permission is missing. */
    SUPPRESSED_BY_PERMISSION,
}
