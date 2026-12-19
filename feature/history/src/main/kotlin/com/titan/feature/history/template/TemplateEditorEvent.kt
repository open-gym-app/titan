package com.titan.feature.history.template

import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory

/** Everything the template editor can report. */
sealed interface TemplateEditorEvent {

    /** Open the name-and-category dialog on what the draft says now. */
    data object NameEditRequested : TemplateEditorEvent

    /** The name field changed. */
    data class NameChanged(val text: String) : TemplateEditorEvent

    /** A category chip was chosen in that dialog, or `null` for the `None` chip. */
    data class CategoryChanged(val category: TemplateCategory?) : TemplateEditorEvent

    /** Apply the name and category to the draft. */
    data object NameConfirmed : TemplateEditorEvent

    /** Close the dialog without applying it. */
    data object NameEditCancelled : TemplateEditorEvent

    /** A planned set's weight or reps was typed into. */
    data class SetFieldChanged(
        val exerciseKey: Long,
        val setKey: Long,
        val field: TemplateSetField,
        val text: String,
    ) : TemplateEditorEvent

    /** A planned set was made a warm-up, a drop set, or a standard set again. */
    data class SetTypeChanged(
        val exerciseKey: Long,
        val setKey: Long,
        val setType: SetType,
    ) : TemplateEditorEvent

    /** ADD SET on one exercise: another set on the end of its plan. */
    data class SetAdded(val exerciseKey: Long) : TemplateEditorEvent

    /** A planned set was swiped away. */
    data class SetRemoved(
        val exerciseKey: Long,
        val setKey: Long,
    ) : TemplateEditorEvent

    /** An exercise was dropped from the plan. */
    data class ExerciseRemoved(val key: Long) : TemplateEditorEvent

    /** The plan was reordered, given as the new order of [TemplateExerciseRow.key]. */
    data class ExercisesReordered(val order: List<Long>) : TemplateEditorEvent

    /** The join below the exercise identified by [key] was tapped, making the two one superset. */
    data class SupersetLinked(val key: Long) : TemplateEditorEvent

    /** The same join, tapped again: the two are no longer performed back to back. */
    data class SupersetUnlinked(val key: Long) : TemplateEditorEvent

    /** The ⇄ on one exercise: plan a different movement in this slot. */
    data class ExerciseSwapRequested(val key: Long) : TemplateEditorEvent

    /** "Add exercises". */
    data object ExercisesPickRequested : TemplateEditorEvent

    /** The picker's answer: the exercises chosen, in the order they were picked, appended to the end of the plan. */
    data class ExercisesPicked(val exerciseIds: List<Long>) : TemplateEditorEvent

    /** The picker is no longer up, however it went away. */
    data object ExercisesPickClosed : TemplateEditorEvent

    /** SAVE. */
    data object SaveRequested : TemplateEditorEvent

    /** The user asked to leave. */
    data object BackRequested : TemplateEditorEvent

    /** Throw the edits away and leave. */
    data object DiscardConfirmed : TemplateEditorEvent

    /** Stay and keep editing. */
    data object DiscardDismissed : TemplateEditorEvent

    /** The snackbar has been shown. */
    data object MessageShown : TemplateEditorEvent
}
