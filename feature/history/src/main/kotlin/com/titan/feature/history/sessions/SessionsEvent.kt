package com.titan.feature.history.sessions

import com.titan.core.domain.model.TemplateCategory
import java.time.LocalDate

/** Everything the sessions screen can report. */
sealed interface SessionsEvent {

    /** A tab was chosen. */
    data class TabSelected(val tab: SessionsTab) : SessionsEvent

    /** The search box changed. */
    data class QueryChanged(val query: String) : SessionsEvent

    /** A window of time was chosen in the date sheet, or cleared to [DateFilter.All]. */
    data class DateFilterSelected(val filter: DateFilter) : SessionsEvent

    /** The list was scrolled past the middle of the [shown] sessions it has, and older ones match. */
    data class MoreSessionsNeeded(val shown: Int) : SessionsEvent

    /** The way out of a no-results state: drops the search and the date window together. */
    data object SearchAndFiltersCleared : SessionsEvent

    /** A trained day was tapped on the calendar. */
    data class CalendarDaySelected(val date: LocalDate) : SessionsEvent

    /** The calendar's ‹ and ›. */
    data class CalendarMonthChanged(val forward: Boolean) : SessionsEvent

    /** A template row's "Rename". */
    data class TemplateRenameRequested(val templateId: Long) : SessionsEvent

    /** A template row's "Duplicate". */
    data class TemplateDuplicateRequested(
        val templateId: Long,
        val proposedName: String,
    ) : SessionsEvent

    /** The name field of whichever of the two is up changed. */
    data class TemplateNameChanged(val name: String) : SessionsEvent

    /** A category chip was chosen in that dialog, or `null` for the `None` chip. */
    data class TemplateCategoryChanged(val category: TemplateCategory?) : SessionsEvent

    /** The name dialog was confirmed. */
    data object TemplateNameConfirmed : SessionsEvent

    /** A template row's "Delete". */
    data class TemplateDeleteRequested(val templateId: Long) : SessionsEvent

    /** The delete was confirmed. */
    data object TemplateDeleteConfirmed : SessionsEvent

    /** Whichever dialog is up was dismissed. */
    data object TemplateActionDismissed : SessionsEvent

    /** A history row was long-pressed. */
    data class SessionDeleteRequested(val sessionId: Long) : SessionsEvent

    /** The delete was confirmed. */
    data object SessionDeleteConfirmed : SessionsEvent

    /** The delete confirmation was dismissed. */
    data object SessionDeleteDismissed : SessionsEvent

    /** The snackbar has been shown. */
    data object MessageShown : SessionsEvent
}
