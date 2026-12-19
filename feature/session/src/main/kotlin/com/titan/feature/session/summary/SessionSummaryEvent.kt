package com.titan.feature.session.summary

import com.titan.core.domain.model.TemplateCategory

/** Everything the session recap can report. */
sealed interface SessionSummaryEvent {

    /** Open the note field, seeded with whatever is stored. */
    data object NoteEditRequested : SessionSummaryEvent

    /** The note field changed. */
    data class NoteChanged(val text: String) : SessionSummaryEvent

    /** Close the note field, discarding what was typed. */
    data object NoteEditCancelled : SessionSummaryEvent

    /** Write the note. */
    data object NoteSaved : SessionSummaryEvent

    /** A star was tapped: [rating] becomes the rating, or clears it if it already was. */
    data class RatingChosen(val rating: Int) : SessionSummaryEvent

    data object CaloriesEditRequested : SessionSummaryEvent

    data class CaloriesChanged(val text: String) : SessionSummaryEvent

    data object CaloriesEditCancelled : SessionSummaryEvent

    data object CaloriesSaved : SessionSummaryEvent

    /** "Save as template". */
    data object SaveAsTemplateRequested : SessionSummaryEvent

    /** The template name field changed. */
    data class TemplateNameChanged(val name: String) : SessionSummaryEvent

    /** A category chip was chosen, or `null` for the `None` chip. */
    data class TemplateCategoryChanged(val category: TemplateCategory?) : SessionSummaryEvent

    /** The dialog was dismissed. */
    data object SaveAsTemplateDismissed : SessionSummaryEvent

    /** The dialog was confirmed. */
    data object SaveAsTemplateConfirmed : SessionSummaryEvent

    /** Open the rename dialog on whatever the session is called now. */
    data object NameEditRequested : SessionSummaryEvent

    /** The rename field changed. */
    data class NameChanged(val text: String) : SessionSummaryEvent

    /** Close the rename dialog without writing. */
    data object NameEditCancelled : SessionSummaryEvent

    /** Write the name as typed. */
    data object NameConfirmed : SessionSummaryEvent

    /** The top bar's delete. */
    data object DeleteRequested : SessionSummaryEvent

    /** The delete was confirmed. */
    data object DeleteConfirmed : SessionSummaryEvent

    /** The confirmation was dismissed. */
    data object DeleteDismissed : SessionSummaryEvent

    /** The snackbar has been shown. */
    data object MessageShown : SessionSummaryEvent

    /** The screen started: opened, or come back to from another app or the lock screen. */
    data object ScreenShown : SessionSummaryEvent
}
