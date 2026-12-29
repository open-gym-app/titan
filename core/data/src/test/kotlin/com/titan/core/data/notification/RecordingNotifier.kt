package com.titan.core.data.notification

import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationOutcome
import com.titan.core.domain.notification.Notifier

/** A [Notifier] that writes down what it was asked to do. */
class RecordingNotifier(
    /** What [post] returns. */
    var outcome: NotificationOutcome = NotificationOutcome.POSTED,
) : Notifier {

    /** Every post and every cancellation, oldest first. */
    val log = mutableListOf<Event>()

    /** Everything actually posted, oldest first. */
    val posted: List<AppNotification> get() = log.filterIsInstance<Event.Posted>().map { it.notification }

    /** Everything handed to [post], oldest first, including what [outcome] then suppressed. */
    val attempted = mutableListOf<AppNotification>()

    /** The notification on screen: the last post, unless a cancellation came after it. */
    val showing: AppNotification? get() = (log.lastOrNull() as? Event.Posted)?.notification

    override suspend fun post(notification: AppNotification): NotificationOutcome {
        attempted += notification
        if (outcome == NotificationOutcome.POSTED) log += Event.Posted(notification)
        return outcome
    }

    override suspend fun cancel(
        kind: NotificationKind,
        tag: String?,
    ) {
        log += Event.Cancelled(kind)
    }

    /** One thing the notifier was asked to do. */
    sealed interface Event {
        data class Posted(val notification: AppNotification) : Event

        data class Cancelled(val kind: NotificationKind) : Event
    }
}
