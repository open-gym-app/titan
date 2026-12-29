package com.titan.feature.history.exercise

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MuscleGroup
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A user-authored exercise being written, whether it exists yet or not.
 *
 * @param id the row being rewritten, or null for one that does not exist yet.
 * @param primaryMuscleGroupId the prime mover.
 * @param isDuplicateName the catalogue already holds this name for this equipment, on another row.
 * @param saveFailed the last write refused.
 */
@Immutable
@Serializable
data class ExerciseDraft(
    val id: Long? = null,
    val name: String = "",
    val type: ExerciseType = ExerciseType.STRENGTH,
    val equipment: EquipmentType = EquipmentType.BARBELL,
    val primaryMuscleGroupId: Long? = null,
    val secondaryMuscleGroupIds: Set<Long> = emptySet(),
    val notes: String = "",
    /** Not saved across a process death, unlike the rest of the draft. */
    @Transient
    val isSaving: Boolean = false,
    val isDuplicateName: Boolean = false,
    val saveFailed: Boolean = false,
) {

    /** Whether this describes an exercise that does not exist yet. */
    val isNew: Boolean
        get() = id == null

    /** Whether the form is complete, unique and not already being written. */
    val canSave: Boolean
        get() = name.isNotBlank() && primaryMuscleGroupId != null && !isDuplicateName && !isSaving
}

/** The draft that edits [exercise], with [links] as its muscle selections. */
internal fun exerciseDraftOf(
    exercise: Exercise,
    links: List<ExerciseMuscleGroupLink>,
): ExerciseDraft =
    ExerciseDraft(
        id = exercise.id,
        name = exercise.name,
        type = exercise.type,
        equipment = exercise.equipmentType?.takeIf { it != EquipmentType.OTHER }
            ?: EquipmentType.BODYWEIGHT,
        primaryMuscleGroupId = links.firstOrNull { it.isPrimary }?.muscleGroup?.id,
        secondaryMuscleGroupIds = links.filterNot { it.isPrimary }.mapTo(mutableSetOf()) { it.muscleGroup.id },
        notes = exercise.notes.orEmpty(),
    )

/** The exercise a completed new draft describes. */
internal fun ExerciseDraft.toExercise(): Exercise =
    Exercise(
        name = name.trim(),
        type = type,
        equipmentType = equipment,
        notes = notes.trim().ifEmpty { null },
        isCustom = true,
        icon = null,
    )

/** [exercise] with the four fields this form edits taken from the draft. */
internal fun ExerciseDraft.applyTo(exercise: Exercise): Exercise =
    exercise.copy(
        name = name.trim(),
        type = type,
        equipmentType = equipment,
        notes = notes.trim().ifEmpty { null },
    )

/** The draft's muscle selections as domain links, primary first. */
internal fun ExerciseDraft.resolveMuscleGroups(taxonomy: List<MuscleGroup>): List<ExerciseMuscleGroupLink> {
    val byId = taxonomy.associateBy { it.id }
    val primary = primaryMuscleGroupId?.let(byId::get)
    val secondaries = (secondaryMuscleGroupIds - setOfNotNull(primaryMuscleGroupId))
        .mapNotNull(byId::get)

    return listOfNotNull(primary?.let { ExerciseMuscleGroupLink(it, isPrimary = true) }) +
        secondaries.map { ExerciseMuscleGroupLink(it, isPrimary = false) }
}

/** Whether another exercise already holds this draft's name for this equipment. */
internal fun ExerciseDraft.isDuplicateIn(catalogue: List<Exercise>): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return false

    return catalogue.any { existing ->
        existing.id != id &&
            existing.name.equals(trimmed, ignoreCase = true) &&
            existing.equipmentType == equipment
    }
}
