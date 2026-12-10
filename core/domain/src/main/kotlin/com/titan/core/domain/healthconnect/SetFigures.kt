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
 * ### Never two sets over the same minutes
 *
 * Health Connect's aggregate counts one record for each stretch of time, even when the records
 * open over it are all one app's (see [com.titan.core.domain.usecase.SyncToHealthConnectUseCase],
 * "Steps"). Sets ticked together — three 1 km intervals logged in a row at the end of a workout —
 * would each reach back over the same minutes, and the day's total would hold one kilometre rather
 * than three. So the spans are laid end to end, from the last set back: a set that would run into
 * the span of a set ticked after it ends where that one starts instead, and reaches back its own
 * duration from there. A set pushed back past the session's start loses what falls outside it, as
 * any other.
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

    /**
     * Each completed set's span by its id, laid end to end from the last set ticked back — see
     * "Never two sets over the same minutes". A set with no span is left out, and leaves the room
     * it would have taken to the sets before it.
     *
     * Every completed set with a duration takes its room, whichever figures are asked for, so the
     * spans do not move when a permission is granted or revoked.
     */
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
     * [set]'s span as `start..end`, ending at [end] and held inside the session, or null when it
     * has none: no duration, or nothing left once held there.
     *
     * The duration is held to [SetValidator.DURATION_MAX_SECONDS] first, which only a restored file
     * can exceed, so a corrupt one cannot overflow on its way to milliseconds; the session's span
     * cuts it far shorter anyway.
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
 * Removes every [metric] record this app wrote for the session [sessionId] that started at
 * [sessionStartedAt], except the sets in [keep] — the ones a write has just made, or none for a
 * session that is gone.
 *
 * Asks Health Connect which records there are ([HealthConnect.readSetFigureIds]) rather than
 * deleting by every key the session's sets could have, because the sets that wrote them may not
 * be there to name them: a set deleted, or the whole session. What is read is Titan's own and
 * nothing else, so nothing here can reach another app's record.
 *
 * ### A provider that refuses the read
 *
 * The read runs in the background on the write permission alone, which Health Connect allows for
 * an app's own records (AOSP's `DataPermissionEnforcer` and `HealthConnectServiceImpl.readRecords`
 * on Android 14 and later). A provider that refuses it anyway — the Health Connect app on Android
 * 13 is not open source, so its rule cannot be checked — throws a `SecurityException`, and then
 * nothing is removed and the call returns as if there had been nothing to remove. Thrown on, it
 * would fail the write whose records have already landed, and stop a delete before the calories
 * and the session go, leaving the workout itself in Health Connect for good: a retry is refused
 * the same way, so the job gives up rather than retrying. Left behind instead are only the
 * records of sets that are gone, which no rewrite of a present set duplicates, since a set's
 * record is replaced under its own key.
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
