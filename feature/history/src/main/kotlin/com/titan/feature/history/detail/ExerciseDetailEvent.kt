package com.titan.feature.history.detail

import com.titan.feature.history.exercise.ExerciseDraft

/** Everything one exercise's screen can report. */
sealed interface ExerciseDetailEvent {

    /** Open the note for editing, seeded with whatever is stored. */
    data object NoteEditRequested : ExerciseDetailEvent

    /** The note field changed. */
    data class NoteChanged(val text: String) : ExerciseDetailEvent

    /** Close the note field, discarding what was typed. */
    data object NoteEditCancelled : ExerciseDetailEvent

    /** Write the note. */
    data object NoteSaved : ExerciseDetailEvent

    /** The Edit action. */
    data object EditRequested : ExerciseDetailEvent

    /** A field in the edit form changed. */
    data class EditChanged(val draft: ExerciseDraft) : ExerciseDetailEvent

    /** Save the edit. */
    data object EditSubmitted : ExerciseDetailEvent

    /** The form was dismissed. */
    data object EditDismissed : ExerciseDetailEvent

    /** The Delete action. */
    data object DeleteRequested : ExerciseDetailEvent

    /** The confirmation was accepted. */
    data object DeleteConfirmed : ExerciseDetailEvent

    /** The confirmation was dismissed. */
    data object DeleteDismissed : ExerciseDetailEvent

    /** The snackbar has been shown. */
    data object MessageShown : ExerciseDetailEvent
}
