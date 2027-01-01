package com.titan.feature.session.active

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The time paused so far, with the stretch from [pausedAt] to [now] added to [banked]. A stretch the clock was set back
 * over counts as nothing here, and in full in [bankedSetBack].
 *
 * Proof: `sessions/paused-time-never-shrinks`.
 */
internal fun bankedPause(
    banked: Duration,
    pausedAt: Long?,
    now: Long,
): Duration = banked + (now - (pausedAt ?: now)).coerceAtLeast(0).milliseconds

/**
 * How far pauses have ended before they began so far, with the one from [pausedAt] to [now] added to [banked].
 *
 * Proof: `sessions/paused-time-never-shrinks`.
 */
internal fun bankedSetBack(
    banked: Duration,
    pausedAt: Long?,
    now: Long,
): Duration = banked + ((pausedAt ?: now) - now).coerceAtLeast(0).milliseconds

/**
 * The time paused so far as a new pause begins, raised from [banked] when the pause is dated later than the clock reads,
 * so that the workout still shows [elapsed]. [setBack] is the total of [bankedSetBack].
 *
 * Proof: `sessions/paused-time-never-shrinks`.
 */
internal fun pausedBeforePause(
    banked: Duration,
    setBack: Duration,
    elapsed: Duration,
): Duration = maxOf(banked, setBack - elapsed)
