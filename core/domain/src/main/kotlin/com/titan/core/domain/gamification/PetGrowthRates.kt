package com.titan.core.domain.gamification

import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.WorkoutSet

/** What a finished session pays the active pet. */
object PetGrowthRates {

    /** Paid once for a session of at least [SessionXp.MIN_SETS_FOR_SESSION_XP] paid sets. */
    const val XP_PER_SESSION = 50

    /** Paid per paid set, up to [SessionXp.MAX_PAID_SETS]. */
    const val XP_PER_SET = 5

    /** How much one paid set grows the stat of its exercise's type. */
    const val STAT_PER_SET = 1

    /**
     * What a session of [sets] pays.
     *
     * @param sets every set of the session in the order the session lists them (exercise slot, then set number, so a
     *   superset's rounds are not interleaved), each with the type of the exercise it belongs to.
     */
    fun gainFor(sets: List<Pair<WorkoutSet, ExerciseType>>): PetGain {
        val paid = sets.filter { (set, _) -> SessionXp.isPaidSet(set) }
        val counted = paid.take(SessionXp.MAX_PAID_SETS)

        val sessionXp = if (paid.size >= SessionXp.MIN_SETS_FOR_SESSION_XP) XP_PER_SESSION else 0
        val stats = counted.fold(PetStats.ZERO) { stats, (_, type) ->
            stats.plus(PetTraining.statFor(type), STAT_PER_SET)
        }
        return PetGain(xp = sessionXp + counted.size * XP_PER_SET, stats = stats)
    }
}
