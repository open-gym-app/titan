package com.titan.core.domain.model

/**
 * What the next set should be, and why.
 *
 * @property weight the load to put on, in milligrams, or null for a bodyweight movement.
 * @property reps how many reps to aim for.
 * @property reason which rule produced this, for the one line the screen says under it.
 * @property previousWeight the heaviest weight the judged sets were lifted at, in milligrams — what [weight] moves from
 *   — or null when the performance carried no load.
 * @property basis the performance this was read from: the latest one, working sets in set order.
 */
data class LoadSuggestion(
    val weight: Long?,
    val reps: Int,
    val reason: SuggestionReason,
    val previousWeight: Long?,
    val basis: PastPerformance,
) {
    init {
        require(weight == null || weight > 0) { "a suggested weight must be positive or absent, was $weight mg" }
        require(reps >= 1) { "a suggestion must prescribe at least one rep, was $reps" }
        require(previousWeight == null || previousWeight > 0) {
            "the weight a suggestion moves from must be positive or absent, was $previousWeight mg"
        }
        val heavier = weight != null && previousWeight != null && weight > previousWeight
        require(reason != SuggestionReason.INCREASE || heavier) {
            "an increase must move from a weight to a heavier one, was $previousWeight mg to $weight mg"
        }
    }

    /**
     * How far [weight] moves from [previousWeight], in milligrams: positive for an increase, negative for a deload,
     * zero for the same weight — and null when either side has no load.
     */
    val weightChange: Long?
        get() = if (weight != null && previousWeight != null) weight - previousWeight else null
}

/** Which branch of the progression rule a [LoadSuggestion] came out of. */
enum class SuggestionReason {

    /** Every working set last time reached the top of the range. */
    INCREASE,

    /** Last time's sets reached the range, and there is no heavier weight to move to yet. */
    ADD_REP,

    /**
     * The same again: the top of the range was hit, but the user's level asks for it twice in a row before the weight
     * moves, or last time's sets already had the most reps a set can have.
     */
    REPEAT,

    /** A working set fell under the bottom of the range last time. */
    DELOAD,
}
