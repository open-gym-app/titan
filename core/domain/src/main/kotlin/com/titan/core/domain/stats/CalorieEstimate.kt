package com.titan.core.domain.stats

import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PlannedExercise
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.template.TemplateDuration
import com.titan.core.domain.validation.BodyMeasurementValidator
import com.titan.core.domain.validation.SessionEffortValidator
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.DurationUnit

/** About how many kilocalories a finished workout burned, for a user who has no watch to say. */
object CalorieEstimate {

    /** 2024 Compendium 02054: resistance training, multiple exercises, 8–15 reps at varied resistance. */
    const val STRENGTH_MET = 3.5

    /** 2024 Compendium 02024: calisthenics such as curl-ups, crunches and the plank, light effort. */
    const val ISOMETRIC_MET = 2.8

    /** 2024 Compendium 01014: bicycling, general. */
    const val ENDURANCE_MET = 7.0

    /**
     * Standing still between cardio intervals: between the Compendium's 1.3 for standing quietly and 1.8 for standing
     * with light movement.
     */
    const val RECOVERY_MET = 1.5

    /** The body mass assumed for a user who has never logged their weight, in milligrams: 82 kg. */
    const val REFERENCE_BODY_MASS_MG = 82_000_000L

    /** The body weights the estimate accepts, in milligrams. */
    private val PLAUSIBLE_WEIGHT = BodyMeasurementValidator.WEIGHT_MIN_MG..BodyMeasurementValidator.WEIGHT_MAX_MG

    private const val MG_PER_KG = 1_000_000.0
    private const val SECONDS_PER_HOUR = 3_600.0

    /**
     * The estimate for a finished session, in whole kilocalories, or null when there is nothing to price or the figure
     * falls outside [SessionEffortValidator]'s bounds. [bodyMass] is in milligrams.
     */
    fun of(
        exercises: List<SessionExercise>,
        sets: List<WorkoutSet>,
        defaultRest: Duration,
        catalogue: Map<Long, Exercise>,
        bodyMass: Long,
    ): Int? {
        val performed = performed(exercises, sets)
        val breakdown = TemplateDuration.breakdown(performed, defaultRest, catalogue)

        val metHours = breakdown.sumOf { exercise ->
            val (workMet, restMet) = metsOf(exercise.type)
            workMet * exercise.work.hours + restMet * exercise.rest.hours
        }
        val kilocalories = (metHours * bodyMass / MG_PER_KG).roundToInt()

        return kilocalories.takeIf { it in SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX }
    }

    /**
     * The body mass to price a session finished at [at] with, in milligrams: the weight of the most recent of
     * [measurements] taken at or before [at] that records one, or [REFERENCE_BODY_MASS_MG] when none does.
     */
    fun bodyMassAt(
        measurements: List<BodyMeasurement>,
        at: Long,
    ): Long =
        measurements
            .filter { it.createdAt <= at && it.weight in PLAUSIBLE_WEIGHT }
            .maxByOrNull(BodyMeasurement::createdAt)
            ?.weight
            ?: REFERENCE_BODY_MASS_MG

    /** The (work, rest) METs for an exercise of [type]. */
    private fun metsOf(type: ExerciseType?): Pair<Double, Double> =
        when (type) {
            ExerciseType.STRENGTH, null -> STRENGTH_MET to STRENGTH_MET
            ExerciseType.ISOMETRIC -> ISOMETRIC_MET to ISOMETRIC_MET
            ExerciseType.ENDURANCE -> ENDURANCE_MET to RECOVERY_MET
        }

    /**
     * The session as [TemplateDuration] reads a plan: each exercise in position order, with the sets it was performed
     * with.
     */
    private fun performed(
        exercises: List<SessionExercise>,
        sets: List<WorkoutSet>,
    ): List<PlannedExercise> {
        val byExercise = sets.filter(WorkoutSet::isCompleted).groupBy(WorkoutSet::sessionExerciseId)
        return exercises.sortedBy(SessionExercise::position).map { exercise ->
            Performed(
                exerciseId = exercise.exerciseId,
                sets = byExercise[exercise.id].orEmpty()
                    .sortedBy(WorkoutSet::setNumber)
                    .map { set ->
                        PlannedSet(
                            setType = set.setType,
                            reps = set.reps,
                            weight = set.weight,
                            duration = set.duration,
                            distance = set.distance,
                        )
                    },
                supersetGroup = exercise.supersetGroup,
            )
        }
    }

    private val Duration.hours: Double get() = toDouble(DurationUnit.SECONDS) / SECONDS_PER_HOUR

    /** One performed exercise, in the shape [TemplateDuration] prices. */
    private data class Performed(
        override val exerciseId: Long,
        override val sets: List<PlannedSet>,
        override val supersetGroup: Int?,
    ) : PlannedExercise
}
