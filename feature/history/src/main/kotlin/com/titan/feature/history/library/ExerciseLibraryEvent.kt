package com.titan.feature.history.library

import com.titan.core.domain.model.EquipmentType
import com.titan.feature.history.exercise.ExerciseDraft

/** Everything the exercise library screen can report. */
sealed interface ExerciseLibraryEvent {

    /** The search box changed. */
    data class QueryChanged(val query: String) : ExerciseLibraryEvent

    /** A muscle chip was tapped. Null is the ALL chip, which clears the filter. */
    data class MuscleFilterSelected(val muscleGroupId: Long?) : ExerciseLibraryEvent

    /** An equipment chip was tapped. */
    data class EquipmentFilterToggled(val equipment: EquipmentType) : ExerciseLibraryEvent

    /** The filter sheet's clear: both chip filters off, the search box left alone. */
    data object FiltersReset : ExerciseLibraryEvent

    /** The way out of a no-results state: drops the query and both filters together. */
    data object SearchAndFiltersCleared : ExerciseLibraryEvent

    /**
     * A row was tapped in selection mode.
     *
     * @param exclusive whether picking this one unpicks everything else.
     */
    data class ExerciseToggled(
        val exerciseId: Long,
        val exclusive: Boolean = false,
    ) : ExerciseLibraryEvent

    /**
     * Add an exercise to the selection, whether or not it is already in it. A lifter who ticked an exercise, opened it
     * to check the form notes and pressed the button that says "add" must not find it removed on the way back.
     *
     * @param exclusive as on [ExerciseToggled].
     */
    data class ExerciseSelected(
        val exerciseId: Long,
        val exclusive: Boolean = false,
    ) : ExerciseLibraryEvent

    /** The `+ NEW` action. */
    data object NewExerciseRequested : ExerciseLibraryEvent

    /** A field in the custom-exercise form changed. */
    data class NewExerciseChanged(val draft: ExerciseDraft) : ExerciseLibraryEvent

    /** Save the draft. */
    data object NewExerciseSubmitted : ExerciseLibraryEvent

    /** The form was dismissed. */
    data object NewExerciseDismissed : ExerciseLibraryEvent

    /** The snackbar has been shown. */
    data object MessageShown : ExerciseLibraryEvent
}
