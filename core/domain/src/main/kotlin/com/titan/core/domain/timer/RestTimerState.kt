package com.titan.core.domain.timer

import kotlin.time.Duration

/** What the rest timer between two sets is doing right now. */
sealed interface RestTimerState {

    /** No rest is being timed. */
    data object Idle : RestTimerState

    /** A rest is counting down. */
    data class Running(
        val remaining: Duration,
        val total: Duration,
    ) : RestTimerState {
        init {
            require(remaining > Duration.ZERO) { "a running timer has time left, was $remaining" }
            require(total >= remaining) { "remaining ($remaining) cannot exceed the total ($total)" }
        }
    }

    /** The countdown is frozen at [remaining] and consumes no time until resumed. */
    data class Paused(
        val remaining: Duration,
        val total: Duration,
    ) : RestTimerState {
        init {
            require(remaining >= Duration.ZERO) { "a paused timer cannot owe time, was $remaining" }
            require(total >= remaining) { "remaining ($remaining) cannot exceed the total ($total)" }
        }
    }

    /** The countdown reached zero. */
    data object Finished : RestTimerState
}
