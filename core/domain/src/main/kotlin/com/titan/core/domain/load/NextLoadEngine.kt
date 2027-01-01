package com.titan.core.domain.load

import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.SuggestionReason
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.plate.PlateSolution
import com.titan.core.domain.plate.Rack
import com.titan.core.domain.validation.SetValidator

/**
 * What the next set should be, from what the last ones were. [ExerciseType.ENDURANCE] and [ExerciseType.ISOMETRIC] get
 * null.
 */
object NextLoadEngine {

    /**
     * The suggestion for the next set of [exercise], or null when there is nothing to say. Null for: no history; a
     * history whose latest performance has no rep-counted set at its heaviest weight; an exercise measured by time.
     * [SetValidator] admits every suggestion as a set.
     *
     * Proof: `load/suggestion-is-loggable`.
     *
     * @param history the exercise's recent performances, newest first, working sets only.
     */
    fun suggest(
        history: List<PastPerformance>,
        preferences: UserPreferences,
        exercise: Exercise,
    ): LoadSuggestion? {
        if (exercise.type != ExerciseType.STRENGTH) return null

        val range = preferences.repRange
        val basis = history.firstOrNull() ?: return null
        val latest = basis.judge(range) ?: return null
        val rack = Rack.of(preferences, exercise)

        return when (latest.verdict) {
            Verdict.BELOW -> deload(latest, range, rack)

            Verdict.WITHIN -> addRep(latest)

            Verdict.TOP -> {
                val heavier = latest.weight
                    ?.let(rack::increase)
                    ?.takeIf { it <= SetValidator.WEIGHT_MAX_MG }
                when {
                    heavier == null -> addRep(latest)

                    increaseEarned(preferences.fitnessLevel, latest, history.getOrNull(1)?.judge(range)) ->
                        latest.suggest(heavier, range.min, SuggestionReason.INCREASE)

                    else -> latest.suggest(latest.weight, range.max, SuggestionReason.REPEAT)
                }
            }
        }
    }

    /** One rep more, or the same again at the most reps a set can have. */
    private fun addRep(latest: Judged): LoadSuggestion =
        if (latest.lowestReps < SetValidator.REPS_MAX) {
            latest.suggest(latest.weight, latest.lowestReps + 1, SuggestionReason.ADD_REP)
        } else {
            latest.suggest(latest.weight, latest.lowestReps, SuggestionReason.REPEAT)
        }

    private fun deload(
        latest: Judged,
        range: RepRange,
        rack: Rack,
    ): LoadSuggestion =
        latest.suggest(
            weight = latest.weight?.let { rack.scale(it, DELOAD_NUMERATOR, DELOAD_DENOMINATOR) },
            reps = range.min,
            reason = SuggestionReason.DELOAD,
        )

    /** A suggestion off this judged performance, carrying what it was read from. */
    private fun Judged.suggest(
        weight: Long?,
        reps: Int,
        reason: SuggestionReason,
    ): LoadSuggestion =
        LoadSuggestion(
            weight = weight,
            reps = reps,
            reason = reason,
            previousWeight = this.weight,
            basis = performance,
        )

    /** Whether a top-of-range [latest] has earned the increase at [level]. */
    private fun increaseEarned(
        level: FitnessLevel,
        latest: Judged,
        previous: Judged?,
    ): Boolean {
        if (level == FitnessLevel.BEGINNER) return true
        previous ?: return false
        val previousWeight = previous.weight ?: return false
        val latestWeight = latest.weight ?: return false
        return previous.verdict == Verdict.TOP && previousWeight >= latestWeight - PlateSolution.WEIGHT_TOLERANCE
    }

    /**
     * A performance read against [range]: its heaviest weight, and how the sets at that weight did. Null when no set at
     * that weight has a rep count to judge.
     */
    private fun PastPerformance.judge(range: RepRange): Judged? {
        val counted = sets.filter { set ->
            set.reps != null && set.reps in SetValidator.REPS_MIN..SetValidator.REPS_MAX &&
                (set.weight == null || set.weight in SetValidator.WEIGHT_MIN_MG..SetValidator.WEIGHT_MAX_MG)
        }
        val heaviest = counted.maxOfOrNull { set -> set.weight ?: 0L }?.takeIf { it > 0L }
        val reps = counted
            .filter { set -> heaviest == null || (set.weight ?: 0L) >= heaviest - PlateSolution.WEIGHT_TOLERANCE }
            .map { set -> checkNotNull(set.reps) }
        if (reps.isEmpty()) return null

        val verdict = when {
            reps.any { it < range.min } -> Verdict.BELOW
            reps.all { it >= range.max } -> Verdict.TOP
            else -> Verdict.WITHIN
        }
        return Judged(performance = this, weight = heaviest, lowestReps = reps.min(), verdict = verdict)
    }

    /** What the sets at a performance's heaviest weight said about the range. */
    private enum class Verdict { BELOW, WITHIN, TOP }

    /**
     * @property performance what was judged, handed on as the suggestion's basis.
     * @property weight the heaviest weight lifted, or null for a bodyweight performance.
     * @property lowestReps the fewest reps any judged set got.
     */
    private class Judged(
        val performance: PastPerformance,
        val weight: Long?,
        val lowestReps: Int,
        val verdict: Verdict,
    )

    /** A deload is ten percent off: `× 9 / 10`, in integer milligrams. */
    private const val DELOAD_NUMERATOR = 9L
    private const val DELOAD_DENOMINATOR = 10L
}
