package com.titan.core.domain.importer

import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SetType
import com.titan.core.domain.repository.PhotoSource

/** A training history as another app exported it, translated into Titan's units and nothing else. */
data class ImportedHistory(
    /** The source's exercise library, for the exercises it holds that no workout or template names. */
    val exercises: List<ImportedExercise> = emptyList(),
    val workouts: List<ImportedWorkout> = emptyList(),
    val templates: List<ImportedTemplate> = emptyList(),
    /** Body measurements, as rows Titan stores directly. */
    val bodyMeasurements: List<BodyMeasurement> = emptyList(),
    /** Progress photos, for the sources whose export carries the images themselves. */
    val photos: List<ImportedPhoto> = emptyList(),
) {
    /** How many sets the workouts hold in all. */
    val setCount: Int
        get() = workouts.sumOf { workout -> workout.exercises.sumOf { it.sets.size } }

    /** Whether the source held nothing an import could write. */
    val isEmpty: Boolean
        get() = exercises.isEmpty() && workouts.isEmpty() && templates.isEmpty() &&
            bodyMeasurements.isEmpty() && photos.isEmpty()
}

/**
 * One progress photo from the source.
 *
 * @property takenAt when it was taken, as the source declares it.
 * @property source the image's bytes, opened afresh on every read.
 */
data class ImportedPhoto(
    val takenAt: Long,
    val source: PhotoSource,
)

/**
 * An exercise as the source names it, with whatever the source says about how it is performed.
 *
 * @property name what the source calls it, and the name a custom exercise is created under when nothing in the
 *   catalogue matches.
 * @property catalogueName the Titan catalogue exercise this is known to be, when the parser has a mapping table for its
 *   source — Strong's "Bench Press (Barbell)" is the catalogue's "Barbell Bench Press - Medium Grip", and no amount of
 *   string normalising finds that.
 * @property equipment what the source says it is performed with, used to tell apart catalogue rows of the same name and
 *   stored on a custom exercise.
 * @property type how the exercise is logged, when the source says.
 * @property primaryMuscle the muscle group the source files the exercise under, matched without regard to case against
 *   the catalogue's `muscle_group.name` (`CHEST`, `LOWER_BACK`...).
 * @property notes the user's own remarks on the exercise.
 * @property defaultRestSeconds the rest the source's timer ran after this exercise.
 */
data class ImportedExercise(
    val name: String,
    val catalogueName: String? = null,
    val equipment: EquipmentType? = null,
    val type: ExerciseType? = null,
    val primaryMuscle: String? = null,
    val notes: String? = null,
    val defaultRestSeconds: Long? = null,
)

/**
 * One finished workout.
 *
 * @property startedAt when it began, in epoch milliseconds.
 * @property durationSeconds how long it lasted, when the source records it.
 * @property exercises in the order they were performed.
 * @property calories what the workout burned, in kilocalories, when the source records it.
 * @property rating how the workout went, 1 to 5, when the source rates workouts.
 */
data class ImportedWorkout(
    val startedAt: Long,
    val durationSeconds: Long? = null,
    val name: String? = null,
    val notes: String? = null,
    val exercises: List<ImportedWorkoutExercise>,
    val calories: Int? = null,
    val rating: Int? = null,
)

/**
 * One exercise of a workout, and the sets performed of it, in order.
 *
 * @property supersetGroup the source's own superset key, if it has one.
 */
data class ImportedWorkoutExercise(
    val exercise: ImportedExercise,
    val sets: List<ImportedSet>,
    val notes: String? = null,
    val supersetGroup: Int? = null,
)

/**
 * One performed set. [elevationGain] is in centimetres and [steps] a count; both describe a piece of cardio and are
 * kept on endurance sets only.
 */
data class ImportedSet(
    val setType: SetType = SetType.NORMAL,
    val reps: Int? = null,
    val weight: Long? = null,
    val duration: Long? = null,
    val distance: Long? = null,
    val rpe: Int? = null,
    val heartRateAvg: Int? = null,
    val heartRateMax: Int? = null,
    val elevationGain: Long? = null,
    val steps: Int? = null,
    val restAfter: Long? = null,
    val notes: String? = null,
)

/** A saved routine, as the source plans it. */
data class ImportedTemplate(
    val name: String,
    val exercises: List<ImportedTemplateExercise>,
)

/** One line of a routine: which exercise, and the sets it plans. */
data class ImportedTemplateExercise(
    val exercise: ImportedExercise,
    val sets: List<PlannedSet> = emptyList(),
    val notes: String? = null,
    val supersetGroup: Int? = null,
)
