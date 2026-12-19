package com.titan.feature.history.sessions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.TemplateError
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.stats.sumOfSaturating
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.DeleteTemplateUseCase
import com.titan.core.domain.usecase.GetTemplateSummariesUseCase
import com.titan.core.domain.usecase.UpdateTemplateUseCase
import com.titan.core.ui.component.TrainingDay
import com.titan.core.ui.component.TrainingLoad
import com.titan.core.ui.format.localDateOf
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.history.template.toDrafts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The sessions browser: everything logged, the templates saved, and the month as a heatmap. */
@HiltViewModel
@Suppress("LongParameterList")
class SessionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    sessionRepository: SessionRepository,
    personalRecordRepository: PersonalRecordRepository,
    getTemplateSummaries: GetTemplateSummariesUseCase,
    private val templateRepository: TemplateRepository,
    private val createTemplate: CreateTemplateUseCase,
    private val updateTemplate: UpdateTemplateUseCase,
    private val deleteTemplate: DeleteTemplateUseCase,
    private val deleteSession: DeleteSessionUseCase,
    private val clock: Clock,
) : ViewModel() {

    /** What the screen owns. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /** The three session reads, as one value. */
    private val history: StateFlow<History> = combine(
        sessionRepository.getAll(),
        sessionRepository.getTotals(),
        personalRecordRepository.observeSessionsWithRecords(),
    ) { sessions, totals, recordSessionIds ->
        History(sessions = sessions, totals = totals, recordSessionIds = recordSessionIds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), History())

    /** The saved templates, or null until the read comes back. */
    private val templates: StateFlow<List<TemplateSummary>?> = getTemplateSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    val uiState: StateFlow<SessionsUiState> = combine(
        history,
        templates,
        screenState,
    ) { history, templates, screen ->
        buildState(history, templates, screen)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = buildState(history = History(), templates = null, screen = screenState.value),
    )

    fun onEvent(event: SessionsEvent) {
        if (onTemplateEvent(event) || onSessionDeletionEvent(event)) return

        when (event) {
            is SessionsEvent.TabSelected -> screenState.update { it.copy(tab = event.tab) }

            is SessionsEvent.QueryChanged -> screenState.update { it.copy(query = event.query) }

            is SessionsEvent.DateFilterSelected ->
                screenState.update { it.copy(dateFilter = event.filter) }

            SessionsEvent.SearchAndFiltersCleared ->
                screenState.update { it.copy(query = "", dateFilter = DateFilter.All) }

            is SessionsEvent.CalendarDaySelected -> selectDay(event.date)

            is SessionsEvent.CalendarMonthChanged -> changeMonth(event.forward)

            else -> Unit
        }
    }

    /**
     * The nine events that only concern the templates tab's row actions, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onTemplateEvent(event: SessionsEvent): Boolean {
        when (event) {
            is SessionsEvent.TemplateRenameRequested -> openNaming(
                templateId = event.templateId,
                kind = TemplateNaming.RENAME,
                name = { summary -> summary.template.name },
            )

            is SessionsEvent.TemplateDuplicateRequested -> openNaming(
                templateId = event.templateId,
                kind = TemplateNaming.DUPLICATE,
                name = { event.proposedName },
            )

            is SessionsEvent.TemplateNameChanged -> editNaming {
                it.copy(name = event.name, nameTaken = false)
            }

            is SessionsEvent.TemplateCategoryChanged -> editNaming {
                it.copy(category = event.category)
            }

            SessionsEvent.TemplateNameConfirmed -> confirmNaming()

            is SessionsEvent.TemplateDeleteRequested -> {
                val summary = templateSummary(event.templateId) ?: return true
                screenState.update {
                    it.copy(
                        templateAction = TemplateAction.Deleting(
                            templateId = event.templateId,
                            name = summary.template.name,
                        ),
                    )
                }
            }

            SessionsEvent.TemplateDeleteConfirmed -> confirmDelete()

            SessionsEvent.TemplateActionDismissed ->
                if (!screenState.value.templateAction.isBusy()) {
                    screenState.update { it.copy(templateAction = null) }
                }

            SessionsEvent.MessageShown -> screenState.update { it.copy(message = null) }

            else -> return false
        }
        return true
    }

    /**
     * The three events of a history row's delete, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onSessionDeletionEvent(event: SessionsEvent): Boolean {
        when (event) {
            is SessionsEvent.SessionDeleteRequested -> {
                val session = history.value.sessions?.firstOrNull { it.id == event.sessionId } ?: return true
                screenState.update {
                    it.copy(
                        sessionDeletion = SessionDeletion(
                            sessionId = session.id,
                            name = session.name,
                            startedAt = session.createdAt,
                            isImported = session.isImported,
                        ),
                    )
                }
            }

            SessionsEvent.SessionDeleteConfirmed -> confirmSessionDelete()

            SessionsEvent.SessionDeleteDismissed ->
                if (screenState.value.sessionDeletion?.isDeleting != true) {
                    screenState.update { it.copy(sessionDeletion = null) }
                }

            else -> return false
        }
        return true
    }

    /** Delete the session, its records with it. */
    private fun confirmSessionDelete() {
        val deletion = screenState.value.sessionDeletion ?: return
        if (deletion.isDeleting) return
        screenState.update { it.copy(sessionDeletion = deletion.copy(isDeleting = true)) }

        viewModelScope.launch {
            val outcome = try {
                deleteSession(deletion.sessionId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                Result.failure(IllegalStateException("the delete could not read the session"))
            }
            screenState.update {
                it.copy(
                    sessionDeletion = null,
                    message = when {
                        outcome.isSuccess -> SessionsMessage.SESSION_DELETED
                        outcome.exceptionOrNull() is SessionError.SessionNotFound -> SessionsMessage.SESSION_GONE
                        else -> SessionsMessage.SESSION_DELETE_FAILED
                    },
                )
            }
        }
    }

    /** Raise the name dialog on a template that is still in the list. */
    private fun openNaming(
        templateId: Long,
        kind: TemplateNaming,
        name: (TemplateSummary) -> String,
    ) {
        val summary = templateSummary(templateId) ?: return
        screenState.update {
            it.copy(
                templateAction = TemplateAction.Naming(
                    templateId = templateId,
                    kind = kind,
                    name = name(summary),
                    category = summary.template.category,
                ),
            )
        }
    }

    /** Change what the name dialog is holding, if that is what is up. */
    private fun updateNaming(change: (TemplateAction.Naming) -> TemplateAction.Naming) {
        screenState.update { state ->
            val naming = state.templateAction as? TemplateAction.Naming ?: return@update state
            state.copy(templateAction = change(naming))
        }
    }

    /** The user's own edit to the dialog, ignored while a write is in flight. */
    private fun editNaming(change: (TemplateAction.Naming) -> TemplateAction.Naming) {
        if ((screenState.value.templateAction as? TemplateAction.Naming)?.isSaving == true) return
        updateNaming(change)
    }

    /**
     * Write the rename or the copy, leaving the dialog up and inert while the write is in flight. A rename therefore
     * replaces the template's exercise rows, which `SET NULL`s `session_exercise.template_exercise_id` for sessions
     * that were started from them.
     */
    private fun confirmNaming() {
        val naming = screenState.value.templateAction as? TemplateAction.Naming ?: return
        if (naming.isSaving) return
        updateNaming { it.copy(isSaving = true) }

        val icon = templateSummary(naming.templateId)?.template?.icon

        viewModelScope.launch {
            val outcome = runTemplateWrite {
                val exercises = templateRepository.getExercises(naming.templateId).first().toDrafts()
                when (naming.kind) {
                    TemplateNaming.RENAME -> updateTemplate(
                        templateId = naming.templateId,
                        name = naming.name,
                        exercises = exercises,
                        category = naming.category,
                        icon = icon,
                    )

                    TemplateNaming.DUPLICATE -> createTemplate(
                        name = naming.name,
                        exercises = exercises,
                        category = naming.category,
                        icon = icon,
                    )
                }.map { }
            } ?: return@launch

            outcome
                .onSuccess {
                    screenState.update {
                        it.copy(
                            templateAction = null,
                            message = when (naming.kind) {
                                TemplateNaming.RENAME -> it.message
                                TemplateNaming.DUPLICATE -> SessionsMessage.TEMPLATE_DUPLICATED
                            },
                        )
                    }
                }
                .onFailure { failure -> reportNamingFailure(failure) }
        }
    }

    /** How a refused name or copy is drawn. */
    private fun reportNamingFailure(failure: Throwable) {
        if (failure is TemplateError.DuplicateName) {
            updateNaming { it.copy(isSaving = false, nameTaken = true) }
            return
        }
        screenState.update {
            it.copy(
                templateAction = null,
                message = if (failure is TemplateError.NotFound) {
                    SessionsMessage.TEMPLATE_GONE
                } else {
                    SessionsMessage.TEMPLATE_ACTION_FAILED
                },
            )
        }
    }

    /** Delete the template, leaving the sessions started from it exactly where they are. */
    private fun confirmDelete() {
        val deleting = screenState.value.templateAction as? TemplateAction.Deleting ?: return
        if (deleting.isDeleting) return
        screenState.update { it.copy(templateAction = deleting.copy(isDeleting = true)) }

        viewModelScope.launch {
            val outcome = runTemplateWrite { deleteTemplate(deleting.templateId) }
                ?: return@launch

            screenState.update {
                it.copy(
                    templateAction = null,
                    message = when {
                        outcome.isSuccess -> SessionsMessage.TEMPLATE_DELETED

                        outcome.exceptionOrNull() is TemplateError.NotFound ->
                            SessionsMessage.TEMPLATE_GONE

                        else -> SessionsMessage.TEMPLATE_ACTION_FAILED
                    },
                )
            }
        }
    }

    /**
     * Runs a template write, and reports a refusal or a storage failure as a message.
     *
     * @return the use case's own result, or null when the store threw.
     */
    private suspend fun runTemplateWrite(write: suspend () -> Result<Unit>): Result<Unit>? =
        try {
            write()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            screenState.update {
                it.copy(
                    templateAction = null,
                    message = SessionsMessage.TEMPLATE_ACTION_FAILED,
                )
            }
            null
        }

    /** The row the action is about, or null once the list no longer holds it. */
    private fun templateSummary(templateId: Long): TemplateSummary? =
        templates.value?.firstOrNull { it.template.id == templateId }

    /** Narrow the history to one day and show it. */
    private fun selectDay(date: LocalDate) =
        screenState.update {
            it.copy(
                tab = SessionsTab.HISTORY,
                dateFilter = DateFilter.Between(start = date, end = date),
            )
        }

    /** Page the calendar one month either way. */
    private fun changeMonth(forward: Boolean) =
        screenState.update {
            it.copy(monthOffset = it.monthOffset + if (forward) 1 else -1)
        }

    /** Assemble the whole screen. */
    private fun buildState(
        history: History,
        templates: List<TemplateSummary>?,
        screen: ScreenState,
    ): SessionsUiState {
        val now = clock.nowMillis()
        val today = localDateOf(now)
        val logged = history.sessions.orEmpty()
            .filterNot(WorkoutSession::isInProgress)
            .sortedByDescending(WorkoutSession::createdAt)

        val rows = logged.map { session ->
            session.toRow(
                totals = history.totals[session.id],
                hasRecord = session.id in history.recordSessionIds,
                today = today,
            )
        }
        val window = screen.dateFilter.resolve(today)
        val matches = rows.filter { row ->
            row.matches(screen.query.trim()) && row.startedOn in window
        }

        return SessionsUiState(
            tab = screen.tab,
            query = screen.query,
            dateFilter = screen.dateFilter,
            months = matches.groupIntoMonths(),
            sessionCount = rows.size,
            matchCount = matches.size,
            templates = templates.orEmpty(),
            templateAction = screen.templateAction,
            sessionDeletion = screen.sessionDeletion,
            message = screen.message,
            calendar = rows.calendarPage(
                month = YearMonth.from(today).plusMonths(screen.monthOffset),
                today = today,
            ),
            isLoading = history.sessions == null,
            isLoadingTemplates = templates == null,
        )
    }

    /** What the screen shows and what the stores do not know about. */
    @Serializable
    private data class ScreenState(
        val tab: SessionsTab = SessionsTab.HISTORY,
        val query: String = "",
        val dateFilter: DateFilter = DateFilter.All,
        /** Months from the current one. */
        val monthOffset: Long = 0,
        val templateAction: TemplateAction? = null,
        val sessionDeletion: SessionDeletion? = null,
        /** Not saved. */
        @Transient
        val message: SessionsMessage? = null,
    )

    /**
     * The three observed reads, as one value.
     *
     * @param sessions null until the read comes back.
     */
    private data class History(
        val sessions: List<WorkoutSession>? = null,
        val totals: Map<Long, SessionTotals> = emptyMap(),
        val recordSessionIds: Set<Long> = emptySet(),
    )

    private companion object {
        /** How long the state stays subscribed after the screen leaves, in milliseconds. */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}

/**
 * One session as a row.
 *
 * @param totals null for a session with no completed sets, which reads as zeroes.
 */
private fun WorkoutSession.toRow(
    totals: SessionTotals?,
    hasRecord: Boolean,
    today: LocalDate,
): HistoryRow {
    val finishedAt = completedAt ?: lastActiveAt
    val startedOn = localDateOf(createdAt)

    return HistoryRow(
        startedOn = startedOn,
        notes = notes,
        session = HistorySession(
            id = id,
            name = name,
            startedAt = createdAt,
            duration = (finishedAt - createdAt).coerceAtLeast(0).milliseconds,
            totalSets = totals?.totalSets ?: 0,
            totalVolume = totals?.totalVolume ?: 0,
            timedSeconds = totals?.timedSeconds ?: 0,
            totalDistance = totals?.totalDistance ?: 0,
            hasRecord = hasRecord,
            isToday = startedOn == today,
            isImported = isImported,
        ),
    )
}

/** A row, plus the two things the filters need and the row does not draw. */
private data class HistoryRow(
    val startedOn: LocalDate,
    val notes: String?,
    val session: HistorySession,
)

/** Whether this row survives the search box. */
private fun HistoryRow.matches(query: String): Boolean {
    if (query.isEmpty()) return true
    return session.name?.contains(query, ignoreCase = true) == true ||
        notes?.contains(query, ignoreCase = true) == true
}

/** The window this filter means, resolved against [today]. */
private fun DateFilter.resolve(today: LocalDate): ClosedRange<LocalDate> =
    when (this) {
        DateFilter.All -> LocalDate.MIN..LocalDate.MAX
        is DateFilter.LastDays -> today.minusDays(days - 1L)..today
        is DateFilter.Between -> minOf(start, end)..maxOf(start, end)
    }

/** The rows grouped under the month each fell in, newest month first. */
private fun List<HistoryRow>.groupIntoMonths(): List<SessionMonth> =
    groupBy { YearMonth.from(it.startedOn) }
        .map { (month, rows) -> SessionMonth(month = month, sessions = rows.map(HistoryRow::session)) }

/** The heatmap for one month, built from every logged session. */
private fun List<HistoryRow>.calendarPage(
    month: YearMonth,
    today: LocalDate,
): CalendarPage {
    val inMonth = filter { YearMonth.from(it.startedOn) == month }
    val byDay = inMonth.groupBy { it.startedOn.dayOfMonth }
    val volumeByDay = byDay.mapValues { (_, rows) -> rows.sumOfSaturating { it.session.totalVolume } }
    val heaviest = volumeByDay.values.maxOrNull() ?: 0

    return CalendarPage(
        month = month,
        days = byDay.mapValues { (day, rows) ->
            TrainingDay(
                sessionCount = rows.size,
                load = loadOf(volume = volumeByDay.getValue(day), heaviest = heaviest),
            )
        },
        sessionCount = inMonth.size,
        totalVolume = volumeByDay.values.sumOfSaturating { it },
        totalDuration = inMonth.fold(Duration.ZERO) { total, row -> total + row.session.duration },
        today = today.takeIf { YearMonth.from(it) == month },
    )
}

/** Where a day falls on the month's two-step ramp. */
private fun loadOf(
    volume: Long,
    heaviest: Long,
): TrainingLoad = if (heaviest > 0 && volume * 2 >= heaviest) TrainingLoad.HEAVY else TrainingLoad.LIGHT

/** Whether a write is already out for this action. */
private fun TemplateAction?.isBusy(): Boolean =
    when (this) {
        is TemplateAction.Naming -> isSaving
        is TemplateAction.Deleting -> isDeleting
        null -> false
    }
