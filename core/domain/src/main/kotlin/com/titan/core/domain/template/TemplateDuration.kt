package com.titan.core.domain.template

import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PlannedExercise
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.timer.RestDurations
import com.titan.core.domain.validation.SetDimension
import com.titan.core.domain.validation.SetValidator
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long a template is likely to take, computed from the exercises it holds. */
object TemplateDuration {

    /**
     * The time one working set is assumed to occupy, rest excluded. 30 seconds: eight to twelve reps at a controlled
     * tempo.
     */
    val WORK_PER_SET: Duration = 30.seconds

    /**
     * The time one rep is assumed to take, for a set whose reps are known. Three seconds: a controlled lift and lower.
     */
    val SECONDS_PER_REP: Duration = 3.seconds

    /**
     * One exercise's share of the estimate: the [work] of its sets, and the [rest] the workout spends after them.
     *
     * @property type the catalogue's type for [exerciseId], or null for an exercise the caller had no entry for.
     */
    data class ExerciseTime(
        val exerciseId: Long,
        val type: ExerciseType?,
        val work: Duration,
        val rest: Duration,
    )

    /** The estimate for [exercises], which must be in position order. */
    fun estimate(
        exercises: List<PlannedExercise>,
        defaultRest: Duration,
        catalogue: Map<Long, Exercise>,
    ): Duration =
        breakdown(exercises, defaultRest, catalogue)
            .fold(Duration.ZERO) { total, exercise -> total + exercise.work + exercise.rest }

    /**
     * [estimate], exercise by exercise: one [ExerciseTime] per exercise that plans at least one set, in position order.
     *
     * Proof: `templates/estimate-is-not-negative`.
     */
    fun breakdown(
        exercises: List<PlannedExercise>,
        defaultRest: Duration,
        catalogue: Map<Long, Exercise>,
    ): List<ExerciseTime> {
        val performed = exercises.filter { it.sets.isNotEmpty() }
        val grouping = performed.map(PlannedExercise::supersetGroup)
        val fallbackRest = defaultRest.coerceIn(Duration.ZERO, UserPreferences.MAX_REST_DURATION)

        var trailingRest = Duration.ZERO
        var trailingIndex = -1

        val slices = performed.mapIndexedTo(mutableListOf()) { index, exercise ->
            val entry = catalogue[exercise.exerciseId]
            val type = entry?.type
            val dimension = type?.let(SetValidator::requiredDimension)
            val work = exercise.sets.fold(Duration.ZERO) { work, set -> work + workOf(set, dimension) }
            val rest = if (Supersets.isRestDueAfter(grouping, index)) {
                val each = RestDurations.of(entry, fallbackRest)
                trailingRest = each
                trailingIndex = index
                each * rounds(performed, grouping, index)
            } else {
                Duration.ZERO
            }
            ExerciseTime(exerciseId = exercise.exerciseId, type = type, work = work, rest = rest)
        }

        if (trailingIndex >= 0) {
            val last = slices[trailingIndex]
            slices[trailingIndex] = last.copy(rest = last.rest - trailingRest)
        }
        return slices
    }

    /**
     * How long one planned set occupies, rest excluded — its duration where [dimension] draws one, its reps at
     * [SECONDS_PER_REP] where it draws those, each only when `SetValidator` would accept the figure, and the allowance
     * otherwise. A null [dimension] is an exercise of unknown type, which reads both.
     */
    private fun workOf(
        set: PlannedSet,
        dimension: SetDimension?,
    ): Duration {
        val timed = set.duration
            ?.takeIf { dimension != SetDimension.REPS }
            ?.takeIf { it in SetValidator.DURATION_MIN_SECONDS..SetValidator.DURATION_MAX_SECONDS }
        if (timed != null) return timed.seconds

        val reps = set.reps
            ?.takeIf { dimension != SetDimension.DURATION }
            ?.takeIf { it in SetValidator.REPS_MIN..SetValidator.REPS_MAX }
        return reps?.let { SECONDS_PER_REP * it } ?: WORK_PER_SET
    }

    /**
     * How many times a rest is taken after the exercise at [last], which is a standalone exercise or the last member of
     * a superset.
     */
    private fun rounds(
        performed: List<PlannedExercise>,
        grouping: List<Int?>,
        last: Int,
    ): Int {
        val group = grouping[last] ?: return performed[last].sets.size

        var rounds = 0
        var index = last
        while (index >= 0 && grouping[index] == group) {
            rounds = maxOf(rounds, performed[index].sets.size)
            index--
        }
        return rounds
    }
}
