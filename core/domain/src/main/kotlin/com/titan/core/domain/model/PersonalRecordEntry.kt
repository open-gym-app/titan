package com.titan.core.domain.model

import kotlin.math.abs

/**
 * One row of the records list: a record, what it is called, and what it beat.
 *
 * @property record the record itself.
 * @property exerciseName what it was set on, or null when the exercise has since been removed from the catalogue.
 * @property previousValue the figure this record beat, as [rankedFigure] reads it — the kind's own unit, or nanoseconds
 *   per centimetre for [PrType.BEST_PACE].
 * @property isRecent whether this was set in the most recently finished session — what the `NEW` badge marks.
 */
data class PersonalRecordEntry(
    val record: PersonalRecord,
    val exerciseName: String?,
    val previousValue: Long?,
    val isRecent: Boolean,
) {

    /**
     * How much better this record is than the one it replaced, in the record's own unit, or null when there was none —
     * and null for a kind whose difference is not a figure of that kind.
     */
    val improvement: Long?
        get() {
            val previous = previousValue ?: return null
            val current = record.rankedFigure ?: return null
            val difference = runCatching { Math.subtractExact(current, previous) }.getOrNull() ?: return null
            return abs(difference).takeIf { it >= 0 && record.withValue(it) != null }
        }

    /** The pace this [PrType.BEST_PACE] record beat, in nanoseconds per centimetre. */
    val previousPace: Long?
        get() = previousValue.takeIf { record.type == PrType.BEST_PACE }
}

/**
 * The figure this record is ranked on, or null for a row whose `pr_type` and populated column disagree.
 * [PrType.BEST_PACE] is the one figure no column holds: nanoseconds per centimetre, from its distance and duration.
 */
val PersonalRecord.rankedFigure: Long?
    get() = when (type) {
        PrType.MAX_WEIGHT, PrType.MAX_VOLUME, PrType.MAX_WEIGHTED_HOLD -> weight
        PrType.MAX_REPS -> reps?.toLong()
        PrType.ESTIMATED_1RM -> estimated1Rm
        PrType.MAX_DISTANCE -> distance
        PrType.MAX_DURATION -> duration
        PrType.BEST_PACE -> pace
    }

/** A copy of this record carrying [value] in place of its own figure. */
fun PersonalRecord.withValue(value: Long): PersonalRecord? =
    when (type) {
        PrType.MAX_WEIGHT, PrType.MAX_VOLUME -> copy(weight = value)
        PrType.MAX_REPS -> copy(reps = value.toInt())
        PrType.ESTIMATED_1RM -> copy(estimated1Rm = value)
        PrType.MAX_DISTANCE -> copy(distance = value)
        PrType.MAX_DURATION -> copy(duration = value)
        PrType.BEST_PACE, PrType.MAX_WEIGHTED_HOLD -> null
    }

/**
 * The best record of each kind held in this list, keyed by kind. Every caller reads `getRecordsForExercise`, whose
 * contract is newest first.
 */
fun List<PersonalRecord>.bestByType(): Map<PrType, PersonalRecord> =
    groupBy(PersonalRecord::type).mapValues { (_, ofType) -> ofType.first() }
