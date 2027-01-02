package com.titan.core.domain.warmup

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MechanicType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SessionMovement
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WarmupSuggestion
import com.titan.core.domain.model.isMobility
import com.titan.core.domain.plate.PlateSolution
import com.titan.core.domain.plate.Rack

/** What to do before a workout and what to do after it, from the muscles the workout trains. */
object WarmupPlanner {

    /**
     * The suggestion for one session, or an empty one where there is nothing worth saying.
     *
     * @param sessionId the running session, used only as the seed the pick is stable on.
     * @param movements the session's exercises in the order they will be performed.
     * @param catalogue every mobility movement to choose from.
     */
    fun plan(
        sessionId: Long,
        movements: List<SessionMovement>,
        catalogue: List<MobilityExercise>,
        preferences: UserPreferences,
    ): WarmupSuggestion {
        val work = movements.filterNot { it.exercise.discipline.isMobility }
        if (work.isEmpty()) return WarmupSuggestion()

        val primaryMuscles = work.muscleIds { it.isPrimary }
        val trainedMuscles = work.muscleIds { true }
        if (trainedMuscles.isEmpty()) return WarmupSuggestion()

        val wanted = primaryMuscles.size.coerceIn(MIN_MOVEMENTS, MAX_MOVEMENTS)
        val rampUp = work.rampUp(preferences)

        return WarmupSuggestion(
            warmup = catalogue
                .filter { it.isDynamic && it.matches(trainedMuscles) }
                .pick(wanted, sessionId, primaryMuscles),
            rampUp = rampUp?.sets.orEmpty(),
            rampUpExerciseId = rampUp?.exerciseId,
            rampUpSessionExerciseId = rampUp?.sessionExerciseId,
            cooldown = catalogue
                .filter { it.isStaticStretch && it.matches(trainedMuscles) }
                .pick(wanted, sessionId, primaryMuscles),
            includeGeneralNote = primaryMuscles.size > WarmupSuggestion.GENERAL_NOTE_MUSCLE_GROUPS,
        )
    }

    /** The muscle ids these movements link to through the links [selector] admits. */
    private fun List<SessionMovement>.muscleIds(selector: (ExerciseMuscleGroupLink) -> Boolean): Set<Long> =
        flatMapTo(mutableSetOf()) { movement ->
            movement.muscleGroups.filter(selector).map { it.muscleGroup.id }
        }

    /** Whether this is a stretch to be held. */
    private val MobilityExercise.isStaticStretch: Boolean
        get() = !isDynamic && exercise.discipline == Discipline.STRETCHING

    /** Whether this movement's prime mover is one of the muscles the session touches. */
    private fun MobilityExercise.matches(trainedMuscles: Set<Long>): Boolean =
        primaryMuscleGroupIds.any(trainedMuscles::contains)

    /**
     * Up to [wanted] of these candidates: the ones that cover the most muscles first, in an order fixed by [sessionId].
     */
    private fun List<MobilityExercise>.pick(
        wanted: Int,
        sessionId: Long,
        primaryMuscles: Set<Long>,
    ): List<MobilityExercise> {
        val ordered = sortedWith(
            compareBy<MobilityExercise> { if (it.primaryMuscleGroupIds.any(primaryMuscles::contains)) 0 else 1 }
                .thenBy { shuffleKey(sessionId, it.exercise.id) }
                .thenBy { it.exercise.id },
        )

        val covered = mutableSetOf<Long>()
        val covering = buildList {
            for (candidate in ordered) {
                if (candidate.primaryMuscleGroupIds.all { it in covered }) continue
                add(candidate)
                covered += candidate.primaryMuscleGroupIds
            }
        }
        return (covering + ordered).distinct().take(wanted)
    }

    /** The ramp-up for the first compound lift that has a weight to ramp into, or null. */
    private fun List<SessionMovement>.rampUp(preferences: UserPreferences): RampUp? =
        asSequence()
            .filter { it.exercise.type == ExerciseType.STRENGTH }
            .filter { it.exercise.mechanicType == MechanicType.COMPOUND }
            .mapNotNull { movement ->
                val working = movement.workingWeight?.takeIf { it > 0 } ?: return@mapNotNull null
                val sets = rampUpSets(working, Rack.of(preferences, movement.exercise))
                sets.takeIf { it.isNotEmpty() }?.let {
                    RampUp(exerciseId = movement.exercise.id, sessionExerciseId = movement.sessionExerciseId, sets = it)
                }
            }
            .firstOrNull()

    /**
     * [working]'s ramp as [rack] can load it: the fractions in [RAMP_UP_STEPS], lightest first, with everything that is
     * not a lighter set than the one before it left out.
     *
     * Proof: `load/ramp-is-ascending`.
     */
    private fun rampUpSets(
        working: Long,
        rack: Rack,
    ): List<PlannedSet> {
        var previous = 0L
        return RAMP_UP_STEPS.mapNotNull { step ->
            val weight = rack.scale(working, step.numerator, step.denominator)
            if (weight <= previous + PlateSolution.WEIGHT_TOLERANCE) return@mapNotNull null
            if (weight >= working - PlateSolution.WEIGHT_TOLERANCE) return@mapNotNull null
            previous = weight
            PlannedSet(setType = SetType.WARMUP, reps = step.reps, weight = weight)
        }
    }

    /** A number fixed by the session and the candidate, and spread evenly enough to order by. */
    private fun shuffleKey(
        sessionId: Long,
        exerciseId: Long,
    ): Long {
        var key = sessionId * SHUFFLE_MULTIPLIER + exerciseId
        key = (key xor (key ushr SHUFFLE_SHIFT_HIGH)) * SHUFFLE_MULTIPLIER
        return key xor (key ushr SHUFFLE_SHIFT_LOW)
    }

    /** One ramp-up set as a fraction of the working weight, and how many reps of it to do. */
    private class Step(
        val numerator: Long,
        val denominator: Long,
        val reps: Int,
    )

    /** The ramp-up, and the row it hangs off. */
    private class RampUp(
        val exerciseId: Long,
        val sessionExerciseId: Long,
        val sets: List<PlannedSet>,
    )

    /** Half the working weight for five, then three quarters of it for three. */
    private val RAMP_UP_STEPS = listOf(
        Step(numerator = 1, denominator = 2, reps = 5),
        Step(numerator = 3, denominator = 4, reps = 3),
    )

    /** Never fewer than two movements: one stretch is not a warm-up. */
    private const val MIN_MOVEMENTS = 2

    /** Never more than three: a card longer than that is a workout in front of the workout. */
    private const val MAX_MOVEMENTS = 3

    /** An odd 64-bit constant with a well-spread bit pattern — splitmix64's. */
    private const val SHUFFLE_MULTIPLIER = -0x61c8_8646_80b5_83ebL

    private const val SHUFFLE_SHIFT_HIGH = 33
    private const val SHUFFLE_SHIFT_LOW = 29
}
