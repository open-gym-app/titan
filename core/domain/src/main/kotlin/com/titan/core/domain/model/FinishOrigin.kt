package com.titan.core.domain.model

/** Where a finish was asked for. */
enum class FinishOrigin {

    /** The workout screen's own END button. */
    WORKOUT_SCREEN,

    /** The idle nudge's "Finish now", pressed in the notification shade. */
    NOTIFICATION_ACTION,
}
