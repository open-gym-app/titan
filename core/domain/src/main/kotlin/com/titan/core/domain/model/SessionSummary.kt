package com.titan.core.domain.model

/**
 * What a finished session amounted to, computed once when the session is closed out.
 *
 * @property startedAt session creation time, epoch millis UTC.
 * @property finishedAt when the session was closed out, epoch millis UTC.
 * @property durationMillis wall-clock time from [startedAt] to [finishedAt].
 * @property exerciseCount exercises that contributed at least one completed set, not every exercise the session was
 *   planned with.
 * @property totalVolume sum of `weight x reps` over the completed sets, in milligram-reps, since weights are stored in
 *   milligrams.
 */
data class SessionSummary(
    val sessionId: Long,
    val startedAt: Long,
    val finishedAt: Long,
    val durationMillis: Long,
    val exerciseCount: Int,
    val totalSets: Int,
    val totalVolume: Long,
)
