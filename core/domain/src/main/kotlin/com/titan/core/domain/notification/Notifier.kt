package com.titan.core.domain.notification

/** The one way anything in this app speaks to a user who is not looking at it. */
interface Notifier {

    /** Posts [notification], unless the user's preferences or the system say otherwise. */
    suspend fun post(notification: AppNotification): NotificationOutcome

    /** Takes back a notification of [kind], if one is showing. [tag] must match the one it was posted with. */
    suspend fun cancel(
        kind: NotificationKind,
        tag: String? = null,
    )
}
