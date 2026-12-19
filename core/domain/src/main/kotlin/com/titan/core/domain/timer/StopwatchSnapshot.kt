package com.titan.core.domain.timer

import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The hold stopwatch, in the form that can be written down: which exercise it is timing, and when it started.
 *
 * @property sessionExerciseId the `session_exercise` row whose next set is being timed.
 * @property startedAt when the hold began, epoch millis UTC.
 */
@Serializable
data class StopwatchSnapshot(
    val sessionExerciseId: Long,
    val startedAt: Long,
) {

    /** How long the hold has lasted as of [nowMillis], epoch millis UTC. */
    fun elapsedAt(nowMillis: Long): Duration = (nowMillis - startedAt).milliseconds.coerceAtLeast(Duration.ZERO)
}
