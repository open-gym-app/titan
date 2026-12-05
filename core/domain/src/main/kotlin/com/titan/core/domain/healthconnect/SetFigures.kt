package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.validation.SetValidator

/**
 * The distance, elevation and steps records one finished session's cardio sets make in Health
 * Connect: one [HealthConnectSetFigure] per set and figure, over the time that set took.
 *
 * ### The set's own span, held inside the session
 *
 * A set is logged when it is done, so its completion time is the end of its span and its duration
 * reaches back from there: a 30-minute run ticked at 7:30 ran from 7:00. The span is then held
 * inside the session's, because the session record is what the figures belong to, and a set ticked
 * a moment before the session's recorded start — a clock adjusted mid-workout — or a duration
 * longer than the workout would otherwise put distance on minutes the workout never covered. A span
 * that holding it there leaves empty writes nothing, for [HealthConnectSession]'s reason: Health
 * Connect refuses an interval that ends where it starts.
 *
 * ### What has no record
 *
 * - A set with no duration, or none above zero. It has no span to spread the figure over, and a
 *   record that claimed the whole session would put a 5 km run on the warm-up too.
 * - A set not completed: planned and not done.
 * - A figure that is not there, or that Health Connect would refuse
 *   ([HealthConnectSetMetric.writable]): a zero distance says nothing, and a step count past a
 *   million is one the client will not build. The set keeps it in the history either way.
 *
 * Only the figures in `metrics` are made — the ones whose permission is granted.
 */
object SetFigures {

    /**
     * @param sets the session's sets, in any order; the figures come out by set id, then in
     *   [HealthConnectSetMetric] order, so the same sets always make the same list.
     * @param sessionStartedAt the session record's start.
     * @param sessionEndedAt the session record's end ([HealthConnectSession.endOf]).
     * @param metrics the figures to make.
     */
    fun of(
        sets: List<WorkoutSet>,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
        metrics: Set<HealthConnectSetMetric>,
    ): List<HealthConnectSetFigure> =
        sets
            .sortedBy(WorkoutSet::id)
            .filter(WorkoutSet::isCompleted)
            .flatMap { set ->
                val span = spanOf(set, sessionStartedAt, sessionEndedAt) ?: return@flatMap emptyList()
                HealthConnectSetMetric.entries
                    .filter { it in metrics }
                    .mapNotNull { metric ->
                        set.valueOf(metric)
                            ?.takeIf { it in metric.writable }
                            ?.let { HealthConnectSetFigure(set.id, metric, span.first, span.last, it) }
                    }
            }

    /**
     * [set]'s span as `start..end`, held inside the session, or null when it has none: no duration,
     * or nothing left once held there.
     *
     * The duration is held to [SetValidator.DURATION_MAX_SECONDS] first, which only a restored file
     * can exceed, so a corrupt one cannot overflow on its way to milliseconds; the session's span
     * cuts it far shorter anyway.
     */
    private fun spanOf(
        set: WorkoutSet,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): LongRange? {
        val seconds = set.duration?.takeIf { it > 0 } ?: return null
        val millis = seconds.coerceAtMost(SetValidator.DURATION_MAX_SECONDS) * MILLIS_PER_SECOND
        val end = set.completedAt.coerceIn(sessionStartedAt, sessionEndedAt)
        val start = (set.completedAt - millis).coerceIn(sessionStartedAt, sessionEndedAt)
        return if (end > start) start..end else null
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
 * Removes every [metric] record this app wrote for the session [sessionId] that started at
 * [sessionStartedAt], except the sets in [keep] — the ones a write has just made, or none for a
 * session that is gone.
 *
 * Asks Health Connect which records there are ([HealthConnect.readSetFigureIds]) rather than
 * deleting by every key the session's sets could have, because the sets that wrote them may not
 * be there to name them: a set deleted, or the whole session. What is read is Titan's own and
 * nothing else, so nothing here can reach another app's record.
 */
suspend fun HealthConnect.removeSetFiguresExcept(
    metric: HealthConnectSetMetric,
    sessionId: Long,
    sessionStartedAt: Long,
    sessionEndedAt: Long,
    keep: Set<Long>,
) {
    val stale = readSetFigureIds(metric, sessionId, sessionStartedAt, sessionEndedAt) - keep
    if (stale.isNotEmpty()) deleteSetFigures(metric, sessionId, sessionStartedAt, stale)
}
