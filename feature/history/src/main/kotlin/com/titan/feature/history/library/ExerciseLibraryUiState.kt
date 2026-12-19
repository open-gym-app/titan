package com.titan.feature.history.library

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.feature.history.exercise.ExerciseDraft

/**
 * Everything the exercise library draws, as one value.
 *
 * @param query what is in the search box.
 * @param muscleGroups the muscle filter's vocabulary — the taxonomy, not just the groups the current results happen to
 *   use.
 * @param selectedMuscleGroupId the muscle filter, or null for "all".
 * @param equipmentTypes the equipment filter's vocabulary: the kinds present in the catalogue, minus
 *   [EquipmentType.OTHER], which has no name to put on a chip.
 * @param selectedEquipment the equipment filter.
 * @param sections the results, grouped by what each exercise primarily trains.
 * @param catalogueSize how many exercises exist, filters or no filters.
 * @param matchCount how many are in [sections].
 * @param isLoading there is no answer for what is on screen yet.
 * @param selection the exercises picked, in the order they were picked.
 * @param draft the new-exercise form, or null when it is closed.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class ExerciseLibraryUiState(
    val query: String = "",
    val muscleGroups: List<MuscleGroup> = emptyList(),
    val selectedMuscleGroupId: Long? = null,
    val equipmentTypes: List<EquipmentType> = emptyList(),
    val selectedEquipment: Set<EquipmentType> = emptySet(),
    val sections: List<ExerciseSection> = emptyList(),
    val catalogueSize: Int = 0,
    val matchCount: Int = 0,
    val isLoading: Boolean = true,
    val selection: List<Long> = emptyList(),
    val draft: ExerciseDraft? = null,
    val message: ExerciseLibraryMessage? = null,
) {

    /** Whether either chip filter is on. */
    val hasChipFilters: Boolean
        get() = selectedMuscleGroupId != null || selectedEquipment.isNotEmpty()

    /** Whether anything is narrowing the list. */
    val hasFilters: Boolean
        get() = query.isNotBlank() || hasChipFilters
}

/**
 * One muscle group's worth of results, and its heading.
 *
 * @param muscleGroup what these exercises primarily train, or null for the ones the catalogue links to no muscle at
 *   all.
 */
@Immutable
data class ExerciseSection(
    val muscleGroup: MuscleGroup?,
    val exercises: List<LibraryExercise>,
)

/**
 * One row: the exercise, what it works, and its record if it has one.
 *
 * @param record the one record worth showing, or null for an exercise nobody has set one on yet.
 */
@Immutable
data class LibraryExercise(
    val exercise: Exercise,
    val muscleGroups: List<ExerciseMuscleGroupLink> = emptyList(),
    val record: PersonalRecord? = null,
)

/** Something that happened and needs saying once. */
enum class ExerciseLibraryMessage {

    /** A custom exercise was created. */
    EXERCISE_CREATED,

    /** The insert failed and the form is no longer up to say so. */
    SAVE_FAILED,
}
