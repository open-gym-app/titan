package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.validation.SetValidator

/**
 * The distance, elevation and steps records one finished session's cardio sets make in Health Connect: one
 * [HealthConnectSetFigure] per set and figure, over the time that set took.
 */
object SetFigures {

    /**
     * @param sets the session's sets, in any order; the figures come out by set id, then in [HealthConnectSetMetric]
     *   order.
     * @param sessionStartedAt the session record's start.
     * @param sessionEndedAt the session record's end ([HealthConnectSession.endOf]).
     * @param metrics the figures to make.
     */
    fun of(
        sets: List<WorkoutSet>,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
        metrics: Set<HealthConnectSetMetric>,
    ): List<HealthConnectSetFigure> {
        val spans = spansOf(sets, sessionStartedAt, sessionEndedAt)
        return sets
            .sortedBy(WorkoutSet::id)
            .flatMap { set ->
                val span = spans[set.id] ?: return@flatMap emptyList()
                HealthConnectSetMetric.entries
                    .filter { it in metrics }
                    .mapNotNull { metric ->
                        set.valueOf(metric)
                            ?.takeIf { it in metric.writable }
                            ?.let { HealthConnectSetFigure(set.id, metric, span.first, span.last, it) }
                    }
            }
    }

    /** Each completed set's span by its id, laid end to end from the last set ticked back. */
    private fun spansOf(
        sets: List<WorkoutSet>,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): Map<Long, LongRange> {
        val spans = mutableMapOf<Long, LongRange>()
        var laterStart = Long.MAX_VALUE
        sets
            .filter(WorkoutSet::isCompleted)
            .sortedWith(compareByDescending(WorkoutSet::completedAt).thenByDescending(WorkoutSet::id))
            .forEach { set ->
                val end = minOf(set.completedAt, laterStart)
                val span = spanOf(set, end, sessionStartedAt, sessionEndedAt) ?: return@forEach
                spans[set.id] = span
                laterStart = span.first
            }
        return spans
    }

    /**
     * [set]'s span as `start..end`, ending at [end] and held inside the session, or null when it has none: no duration,
     * or nothing left once held there.
     */
    private fun spanOf(
        set: WorkoutSet,
        end: Long,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): LongRange? {
        val seconds = set.duration?.takeIf { it > 0 } ?: return null
        val millis = seconds.coerceAtMost(SetValidator.DURATION_MAX_SECONDS) * MILLIS_PER_SECOND
        val heldEnd = end.coerceIn(sessionStartedAt, sessionEndedAt)
        val heldStart = (end - millis).coerceIn(sessionStartedAt, sessionEndedAt)
        return if (heldEnd > heldStart) heldStart..heldEnd else null
    }

    private fun WorkoutSet.valueOf(metric: HealthConnectSetMetric): Long? =
        when (metric) {
            HealthConnectSetMetric.DISTANCE -> distance
            HealthConnectSetMetric.ELEVATION_GAINED -> elevationGain
            HealthConnectSetMetric.STEPS -> steps?.toLong()
        }

    private const val MILLIS_PER_SECOND = 1_000L
}

/**
 * Removes every [metric] record this app wrote for the session [sessionId] that started at [sessionStartedAt], except
 * the sets in [keep].
 */
suspend fun HealthConnect.removeSetFiguresExcept(
    metric: HealthConnectSetMetric,
    sessionId: Long,
    sessionStartedAt: Long,
    sessionEndedAt: Long,
    keep: Set<Long>,
) {
    val written = runCatching { readSetFigureIds(metric, sessionId, sessionStartedAt, sessionEndedAt) }
        .getOrElse { failure -> if (failure is SecurityException) return else throw failure }
    val stale = written - keep
    if (stale.isNotEmpty()) deleteSetFigures(metric, sessionId, sessionStartedAt, stale)
}
