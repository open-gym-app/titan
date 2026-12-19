package com.titan.core.domain.model

/**
 * One exercise, read over a window: what it has been doing, and what its bests are.
 *
 * @property attempts one entry per session the exercise was performed in, oldest first.
 * @property estimates the projected one-rep max of each attempt's top set, oldest first.
 * @property records the best of each kind on file, all-time, as the PR engine wrote them.
 * @property newRecords the kinds among [records] that were set in the most recent attempt — what the `NEW` badge marks.
 * @property totalSets completed working sets of this exercise, all-time.
 */
data class ExerciseProgression(
    val attempts: List<ExerciseAttempt>,
    val estimates: List<ExerciseEstimate>,
    val records: Map<PrType, PersonalRecord>,
    val newRecords: Set<PrType>,
    val totalSets: Int,
) {

    /** Whether the window holds at least two attempts. */
    val hasTrend: Boolean
        get() = attempts.size >= MIN_TREND_ATTEMPTS

    /** Nothing logged for this exercise in the window at all. */
    val isEmpty: Boolean
        get() = attempts.isEmpty()

    private companion object {
        /** Two, matching `MIN_PLOTTABLE_ENTRIES` in `:core:ui`. */
        const val MIN_TREND_ATTEMPTS = 2
    }
}

/**
 * What one attempt's top set projects to as a single rep.
 *
 * @property finishedAt when the attempt's session was closed out, epoch millis.
 * @property estimate the projection in milligrams, rounded to the stored unit as
 *   [com.titan.core.domain.usecase.PrDetectionUseCase] rounds it, and by the formula the user chose.
 */
data class ExerciseEstimate(
    val finishedAt: Long,
    val estimate: Long,
)
