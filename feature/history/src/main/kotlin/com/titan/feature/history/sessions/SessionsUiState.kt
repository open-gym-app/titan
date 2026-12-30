package com.titan.feature.history.sessions

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.ui.component.TrainingDay
import com.titan.core.ui.state.LocalDateSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration

/**
 * Everything the sessions screen draws, as one value.
 *
 * @param tab which of the three is showing.
 * @param query what is in the search box.
 * @param dateFilter which window of time the history is narrowed to.
 * @param months the history, newest first, grouped by the month each session started in.
 * @param hasMore whether older sessions match than [months] holds.
 * @param sessionCount how many sessions exist, filters or no filters.
 * @param matchCount how many match, shown or not.
 * @param templates the saved templates, as their own tab lists them.
 * @param calendar the month the calendar tab is showing, and what was trained in it.
 * @param isLoading there is no answer for the history yet.
 * @param isLoadingTemplates the same, for the templates tab.
 * @param templateAction what a template row's overflow menu has opened, or null for none.
 * @param sessionDeletion the session a history row's long press asked to delete, pending the confirmation, or null for
 *   none.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class SessionsUiState(
    val tab: SessionsTab = SessionsTab.HISTORY,
    val query: String = "",
    val dateFilter: DateFilter = DateFilter.All,
    val months: List<SessionMonth> = emptyList(),
    val hasMore: Boolean = false,
    val sessionCount: Int = 0,
    val matchCount: Int = 0,
    val templates: List<TemplateSummary> = emptyList(),
    val calendar: CalendarPage = CalendarPage(),
    val isLoading: Boolean = true,
    val isLoadingTemplates: Boolean = true,
    val templateAction: TemplateAction? = null,
    val sessionDeletion: SessionDeletion? = null,
    val message: SessionsMessage? = null,
) {

    /** Whether anything is narrowing the history. */
    val hasFilters: Boolean
        get() = query.isNotBlank() || dateFilter != DateFilter.All
}

/** What a template row's overflow menu opened, and what it is holding. */
@Serializable
sealed interface TemplateAction {

    /** The template being acted on. */
    val templateId: Long

    /**
     * Naming a template — either the one being renamed, or the copy about to be made.
     *
     * @param name what is in the field.
     * @param nameTaken the last attempt collided with another template's name.
     */
    @Immutable
    @Serializable
    data class Naming(
        override val templateId: Long,
        val kind: TemplateNaming,
        val name: String,
        val category: TemplateCategory? = null,
        /** Not saved across a process death. */
        @Transient
        val isSaving: Boolean = false,
        val nameTaken: Boolean = false,
    ) : TemplateAction

    /**
     * Deleting a template, pending the confirmation.
     *
     * @param name what is being deleted, for the question to say.
     */
    @Immutable
    @Serializable
    data class Deleting(
        override val templateId: Long,
        val name: String,
        /** Not saved across a process death. */
        @Transient
        val isDeleting: Boolean = false,
    ) : TemplateAction
}

/** A finished session the user asked to delete from the history, pending the confirmation. */
@Immutable
@Serializable
data class SessionDeletion(
    val sessionId: Long,
    val name: String?,
    val startedAt: Long,
    val isImported: Boolean,
    /** Not saved across a process death. */
    @Transient
    val isDeleting: Boolean = false,
)

/** Which of the two things a [TemplateAction.Naming] is about to do. */
enum class TemplateNaming {

    /** Retitle the template in place, keeping its exercises and everything started from it. */
    RENAME,

    /** Write a second template with the same body, under a name of its own. */
    DUPLICATE,
}

/** Something that happened on this screen and needs saying once. */
enum class SessionsMessage {

    /** A copy was written. */
    TEMPLATE_DUPLICATED,

    /** A template was deleted. */
    TEMPLATE_DELETED,

    /** The template is not there any more. */
    TEMPLATE_GONE,

    /** The write could not be made at all. */
    TEMPLATE_ACTION_FAILED,

    /** A session was deleted. */
    SESSION_DELETED,

    /** The session is not there any more. */
    SESSION_GONE,

    /** The delete could not be made. */
    SESSION_DELETE_FAILED,
}

/** The three surfaces the Sessions tab holds. */
enum class SessionsTab {
    HISTORY,
    TEMPLATES,
    CALENDAR,
}

/** The window of time the history is narrowed to. */
@Serializable
sealed interface DateFilter {

    /** No window. */
    @Serializable
    data object All : DateFilter

    /** The last [days] days, today included. */
    @Serializable
    data class LastDays(val days: Int) : DateFilter

    /** An explicit window, both ends included. */
    @Serializable
    data class Between(
        @Serializable(with = LocalDateSerializer::class)
        val start: LocalDate,
        @Serializable(with = LocalDateSerializer::class)
        val end: LocalDate,
    ) : DateFilter
}

/** One month of history, and the sessions in it. */
@Immutable
data class SessionMonth(
    val month: YearMonth,
    val sessions: List<HistorySession>,
)

/**
 * One row of the history list.
 *
 * @param duration wall-clock time the session ran, paused stretches included.
 * @param totalSets completed sets.
 * @param timedSeconds how long its timed sets lasted, summed.
 * @param totalDistance the ground those sets covered, in centimetres.
 * @param hasRecord whether a personal record was set here.
 * @param isToday whether the session started today, which draws its date rail in the accent.
 * @param isImported whether it came from Health Connect, which changes what deleting it says.
 */
@Immutable
data class HistorySession(
    val id: Long,
    val name: String?,
    val startedAt: Long,
    val duration: Duration,
    val totalSets: Int,
    val totalVolume: Long,
    val timedSeconds: Long = 0,
    val totalDistance: Long = 0,
    val hasRecord: Boolean = false,
    val isToday: Boolean = false,
    val isImported: Boolean = false,
)

/**
 * The calendar tab's page: one month, what was trained in it, and what it added up to.
 *
 * @param month the page being shown.
 * @param days what was trained, keyed by day of month, for [com.titan.core.ui.component.TrainingCalendar].
 * @param today the day to ring, or null when the month on screen is not the one today is in.
 * @param isLoading there is no answer for [month] yet.
 */
@Immutable
data class CalendarPage(
    val month: YearMonth = YearMonth.now(),
    val days: Map<Int, TrainingDay> = emptyMap(),
    val sessionCount: Int = 0,
    val totalVolume: Long = 0,
    val totalDuration: Duration = Duration.ZERO,
    val today: LocalDate? = null,
    val isLoading: Boolean = false,
)
