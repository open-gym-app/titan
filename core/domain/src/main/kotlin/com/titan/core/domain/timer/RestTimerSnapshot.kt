package com.titan.core.domain.timer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A rest timer in the form that can be written down.
 *
 * @see toStateAt for the deadline-to-state conversion and what an expired one becomes.
 * @see of for the state-to-deadline conversion.
 */
@Serializable
sealed interface RestTimerSnapshot {

    /** No rest was being timed. */
    @Serializable
    @SerialName("idle")
    data object Idle : RestTimerSnapshot

    /** A rest was counting down towards [deadline], epoch millis UTC, out of [total]. */
    @Serializable
    @SerialName("running")
    data class Running(
        val deadline: Long,
        val total: Duration,
    ) : RestTimerSnapshot {
        init {
            require(total > Duration.ZERO) { "a rest has a positive total, was $total" }
        }
    }

    /** A rest was frozen with [remaining] left, out of [total]. */
    @Serializable
    @SerialName("paused")
    data class Paused(
        val remaining: Duration,
        val total: Duration,
    ) : RestTimerSnapshot {
        init {
            require(remaining >= Duration.ZERO) { "a paused timer cannot owe time, was $remaining" }
            require(total >= remaining) { "remaining ($remaining) cannot exceed the total ($total)" }
        }
    }

    /** The rest had already run out when the draft was written. */
    @Serializable
    @SerialName("finished")
    data object Finished : RestTimerSnapshot

    /**
     * The state to hand [RestTimerController.restore] when the draft is read back at [nowMillis], epoch millis UTC.
     *
     * Proof: `timers/rest-survives-a-restart`.
     */
    fun toStateAt(nowMillis: Long): RestTimerState =
        when (this) {
            Idle -> RestTimerState.Idle

            Finished -> RestTimerState.Finished

            is Paused -> RestTimerState.Paused(remaining, total)

            is Running -> {
                val remaining = (deadline - nowMillis).milliseconds
                if (remaining <= Duration.ZERO) {
                    RestTimerState.Finished
                } else {
                    RestTimerState.Running(remaining.coerceAtMost(total), total)
                }
            }
        }

    companion object {

        /**
         * The persistable form of [state], with its remainder resolved against [nowMillis] (epoch millis UTC) into an
         * absolute deadline.
         */
        fun of(
            state: RestTimerState,
            nowMillis: Long,
        ): RestTimerSnapshot =
            when (state) {
                RestTimerState.Idle -> Idle

                RestTimerState.Finished -> Finished

                is RestTimerState.Paused -> Paused(state.remaining, state.total)

                is RestTimerState.Running -> Running(
                    deadline = deadlineAfter(nowMillis, state.remaining.inWholeMilliseconds),
                    total = state.total,
                )
            }

        /** [nowMillis] plus [remainingMillis], held at `Long.MAX_VALUE` where the sum would pass it. */
        private fun deadlineAfter(
            nowMillis: Long,
            remainingMillis: Long,
        ): Long =
            if (remainingMillis > Long.MAX_VALUE - nowMillis.coerceAtLeast(0)) {
                Long.MAX_VALUE
            } else {
                nowMillis + remainingMillis
            }
    }
}
