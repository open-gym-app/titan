package com.titan.feature.history.detail

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.feature.history.exercise.ExerciseDraft

/**
 * Everything one exercise's screen draws, as one value.
 *
 * @param exercise the row, or null while [isLoading] and for an id that no longer exists.
 * @param muscleLinks what it trains, primary movers first, as the repository orders them.
 * @param taxonomy the muscle vocabulary the edit form picks from.
 * @param records this exercise's bests, one per kind.
 * @param nextTarget what the next set should be, from the next-load engine, or null when it has nothing to say.
 * @param notesDraft what is in the note field, or null when the note is not being edited.
 * @param isSavingNotes a note write is in flight.
 * @param editDraft the whole-exercise form, or null when it is closed.
 * @param confirmingDelete the delete confirmation is up.
 * @param isDeleting the delete is in flight.
 * @param isDeleted the exercise was deleted by this screen.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class ExerciseDetailUiState(
    val exercise: Exercise? = null,
    val muscleLinks: List<ExerciseMuscleGroupLink> = emptyList(),
    val taxonomy: List<MuscleGroup> = emptyList(),
    val records: List<PersonalRecord> = emptyList(),
    val nextTarget: LoadSuggestion? = null,
    val notesDraft: String? = null,
    val isSavingNotes: Boolean = false,
    val editDraft: ExerciseDraft? = null,
    val confirmingDelete: Boolean = false,
    val isDeleting: Boolean = false,
    val isDeleted: Boolean = false,
    val isLoading: Boolean = true,
    val message: ExerciseDetailMessage? = null,
) {

    /** The id that no longer resolves to a row. */
    val isMissing: Boolean
        get() = !isLoading && exercise == null && !isDeleted

    /** Whether this exercise can be rewritten or removed. */
    val canEdit: Boolean
        get() = exercise?.isCustom == true

    /** The muscles the movement is for. */
    val primaryMuscles: List<MuscleGroup> =
        muscleLinks.filter { it.isPrimary }.map { it.muscleGroup }

    /** The muscles that assist. */
    val secondaryMuscles: List<MuscleGroup> =
        muscleLinks.filterNot { it.isPrimary }.map { it.muscleGroup }

    /** The how-to, one step per line, or empty for an exercise that has none. */
    val instructionSteps: List<String> = exercise?.instructions
        ?.lines()
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()
}

/** Something that happened and needs saying once. */
enum class ExerciseDetailMessage {

    /** A note could not be written. */
    NOTES_SAVE_FAILED,

    /** The whole-exercise edit was written. */
    EXERCISE_UPDATED,

    /** The edit refused and the form is no longer up to say so. */
    EXERCISE_SAVE_FAILED,

    /** The delete refused. */
    DELETE_FAILED,
}
