package com.titan.core.domain.notification

/** A kind of thing the app says to somebody who is not looking at it. */
enum class NotificationKind {

    /** "Train today.". */
    REMINDERS,

    /** "The rest is over.". */
    REST_TIMER,

    /** "You left a workout open.". */
    SESSION,

    /** "New level, quest complete, loot dropped.". */
    PROGRESSION,
}
