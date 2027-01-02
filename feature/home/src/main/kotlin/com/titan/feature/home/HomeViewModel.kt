package com.titan.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.model.VolumeTrend
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.stats.TrainingWeek
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.DiscardSessionUseCase
import com.titan.core.domain.usecase.GetTemplateSummariesUseCase
import com.titan.core.domain.usecase.LatestPersonalRecordUseCase
import com.titan.core.domain.usecase.QuestProgressUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import com.titan.core.domain.usecase.VolumeTrendUseCase
import com.titan.core.ui.component.WeekDay
import com.titan.core.ui.format.firstDayOfWeek
import com.titan.core.ui.format.localDateOf
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The dashboard: what the app is still holding open, what the week looks like, and the ways into a workout. */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList")
class HomeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val inProgressSessionRepository: InProgressSessionRepository,
    private val exerciseRepository: ExerciseRepository,
    private val gamificationRepository: GamificationRepository,
    getTemplateSummaries: GetTemplateSummariesUseCase,
    private val latestPersonalRecord: LatestPersonalRecordUseCase,
    private val volumeTrend: VolumeTrendUseCase,
    questProgress: QuestProgressUseCase,
    private val resumeSession: ResumeSessionUseCase,
    private val discardSession: DiscardSessionUseCase,
    private val clock: Clock,
) : ViewModel() {

    /** What the screen owns. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /** The workout the app is holding open, resolved into everything the banner needs, or null when there is none. */
    private val workout: Flow<ActiveWorkout?> =
        sessionRepository.getActive().map { session -> session?.let { readWorkout(it) } }

    /** The day it is, re-emitted when that stops being true. */
    private val today: Flow<LocalDate> = flow {
        while (true) {
            val now = clock.nowMillis()
            emit(localDateOf(now))
            delay(millisUntilTomorrow(now))
        }
    }.distinctUntilChanged()

    /** The current day and the progression read over it. */
    private val progression: Flow<Progression> =
        today.flatMapLatest { day -> readProgression(day).map { Progression(day = day, readings = it) } }

    /** What the session history says about [day]'s week and the templates. */
    private fun readTraining(day: LocalDate): Flow<Training> =
        combine(
            sessionRepository.getStartedSince(
                day.minusDays(DAYS_READ_BACK).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            ),
            sessionRepository.hasClosedSession(),
            sessionRepository.getLastStartByTemplate(),
        ) { recent, hasHistory, lastStarted ->
            Training(recent = recent, hasHistory = hasHistory, lastStarted = lastStarted)
        }

    /** The progression reads and [readTraining], over the window [day] falls at the end of. */
    private fun readProgression(day: LocalDate): Flow<Readings> =
        combine(
            gamificationRepository.observeProgress(),
            latestPersonalRecord(),
            volumeTrend(TrainingWeek.trailing(weeks = VOLUME_WEEKS, endingOn = day)),
            readTraining(day),
        ) { progress, record, volume, training ->
            Readings(progress = progress, record = record, volume = volume, training = training)
        }

    /** This week's board, or null while it is unknown and for a user with nothing to show. */
    private val quests: Flow<QuestSummary?> =
        questProgress()
            .map { board -> board.summarise() }
            .onStart { emit(null) }

    /** Everything the reads decide, with the clock left out of it. */
    private val assembled: StateFlow<Assembled> = combine(
        workout,
        getTemplateSummaries(),
        screenState,
        progression,
    ) { workout, templates, screen, progression ->
        assemble(workout, templates, screen, progression)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = Assembled(),
    )

    /**
     * The assembled state with its clock moved on, once a second, and nothing else redone. A paused workout is the same
     * case: its clock has stopped by definition, and a beat that redraws the same reading is a beat that does nothing.
     */
    val uiState: StateFlow<HomeUiState> = combine(
        assembled.flatMapLatest { assembled -> assembled.ticking() },
        quests,
    ) { state, quests -> state.copy(quests = quests) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = HomeUiState(confirmingDiscard = screenState.value.confirmingDiscard),
        )

    /** One reading, or one a second for as long as this state is the current one. */
    private fun Assembled.ticking(): Flow<HomeUiState> =
        when {
            workout?.isRunning != true -> flowOf(at(clock.nowMillis()))

            else -> flow {
                while (true) {
                    emit(at(clock.nowMillis()))
                    delay(TICK)
                }
            }
        }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.DiscardRequested -> screenState.update { it.copy(confirmingDiscard = true) }

            HomeEvent.DiscardConfirmed -> discard()

            HomeEvent.DiscardDismissed ->
                if (!screenState.value.isDiscarding) {
                    screenState.update { it.copy(confirmingDiscard = false) }
                }

            HomeEvent.MessageShown -> screenState.update { it.copy(message = null) }
        }
    }

    /** Throws the open workout away. */
    private fun discard() {
        if (screenState.value.isDiscarding) return
        screenState.update { it.copy(isDiscarding = true) }

        viewModelScope.launch {
            resumeSession()
            val message = discardSession().exceptionOrNull()?.let { HomeMessage.DISCARD_FAILED }

            screenState.update {
                it.copy(
                    isDiscarding = false,
                    confirmingDiscard = false,
                    message = message ?: it.message,
                )
            }
        }
    }

    /** The open session, and the three things the banner needs that its row does not carry. */
    private suspend fun readWorkout(session: WorkoutSession): ActiveWorkout {
        val draft = inProgressSessionRepository.load()?.takeIf { it.sessionId == session.id }

        return ActiveWorkout(
            sessionId = session.id,
            name = WorkoutSession.normalizeName(session.name),
            startedAt = session.createdAt,
            draft = draft,
            position = draft?.let { position(it) },
            loggedSets = sessionRepository.getSetsForSession(session.id)
                .first()
                .count(WorkoutSet::isCompleted),
        )
    }

    /** Where the user left off, or null when the draft cannot say. */
    private suspend fun position(draft: ActiveSession): SessionPosition? {
        val current = draft.currentExercise ?: return null
        val name = exerciseRepository.getById(current.exerciseId).first()?.name ?: return null

        return SessionPosition(
            exerciseName = name,
            setNumber = current.completedSets.size + 1,
        )
    }

    /** Assemble everything except the clock. */
    private fun assemble(
        workout: ActiveWorkout?,
        templates: List<TemplateSummary>,
        screen: ScreenState,
        progression: Progression,
    ): Assembled =
        Assembled(
            state = HomeUiState(
                level = progression.readings.progress?.standing(),
                week = progression.readings.training.weekOf(
                    today = progression.day,
                    weekStart = firstDayOfWeek(),
                    streak = progression.readings.progress.liveStreak(),
                ),
                templates = templates.quickStart(progression.readings.training.lastStarted),
                recentRecord = progression.readings.record,
                volume = progression.readings.volume.weeks,
                isLoading = false,
                confirmingDiscard = screen.confirmingDiscard,
                isDiscarding = screen.isDiscarding,
                message = screen.message,
            ),
            workout = workout,
        )

    /** The standing as the header draws it: the level, and how far into it. */
    private fun UserProgress.standing(): LevelState =
        LevelState(
            level = level,
            xpIntoLevel = xpIntoLevel.toInt(),
            xpForLevel = xpForNextLevel.toInt(),
        )

    /** The board as the dashboard shows it, or null when there is nothing worth showing. */
    private fun List<QuestProgress>.summarise(): QuestSummary? {
        val period = map { it.quest.period }.minByOrNull { it.ordinal } ?: return null
        if (none { it.isComplete || it.progress > 0 }) return null
        val rows = filter { it.quest.period == period }

        return QuestSummary(
            clearedThisPeriod = rows.count { it.isComplete },
            totalThisPeriod = rows.size,
            period = period,
            next = rows.filterNot { it.isComplete }
                .sortedByDescending { it.fraction }
                .take(QUEST_PREVIEW_COUNT),
        )
    }

    /** The streak, if it is still running, and null if it is not. */
    private fun UserProgress?.liveStreak(): Int? {
        val progress = this ?: return null
        val now = Instant.ofEpochMilli(clock.nowMillis())
        if (!StreakCalculator.isLive(progress.lastCountedAt, progress.weekGoalMet, asOf = now)) return null
        return progress.currentStreak.takeIf { it > 0 }
    }

    /**
     * The templates the quick-start list offers: the ones this user actually trains from, most recently started first.
     */
    private fun List<TemplateSummary>.quickStart(lastStarted: Map<Long, Long>): List<TemplateSummary> =
        sortedWith(
            compareByDescending<TemplateSummary> { lastStarted[it.template.id] ?: NEVER_STARTED }
                .thenBy { it.template.id },
        ).take(QUICK_START_TEMPLATES)

    /** The day the screen is being assembled for, and everything read over it. */
    private data class Progression(
        val day: LocalDate,
        val readings: Readings,
    )

    /** The reads made over a day, as one value. */
    private data class Readings(
        val progress: UserProgress?,
        val record: PersonalRecordEntry?,
        val volume: VolumeTrend,
        val training: Training,
    )

    /** What the screen shows and what the stores do not know about. */
    @Serializable
    private data class ScreenState(
        val confirmingDiscard: Boolean = false,
        @Transient
        val isDiscarding: Boolean = false,
        @Transient
        val message: HomeMessage? = null,
    )

    /** The state, with the open workout kept beside it. */
    private data class Assembled(
        val state: HomeUiState = HomeUiState(),
        val workout: ActiveWorkout? = null,
    ) {

        /** The state as it reads at [nowMillis]. */
        fun at(nowMillis: Long): HomeUiState = state.copy(resume = workout?.at(nowMillis))
    }

    /**
     * The open workout as the reads found it, before a clock is put to it.
     *
     * @param draft carried whole.
     */
    private data class ActiveWorkout(
        val sessionId: Long,
        val name: String?,
        val startedAt: Long,
        val draft: ActiveSession?,
        val position: SessionPosition?,
        val loggedSets: Int,
    ) {

        /** Whether its clock is still moving. */
        val isRunning: Boolean get() = draft?.isPaused != true

        fun at(nowMillis: Long) =
            ResumeState(
                sessionId = sessionId,
                name = name,
                startedAt = startedAt,
                elapsed = draft?.elapsedAt(nowMillis)
                    ?: (nowMillis - startedAt).coerceAtLeast(0).milliseconds,
                isPaused = draft?.isPaused == true,
                loggedSets = loggedSets,
                position = position,
            )
    }

    private companion object {
        /** How long the state stays subscribed after the screen leaves, in milliseconds. */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds

        /** How many open quests the dashboard card lists. */
        const val QUEST_PREVIEW_COUNT = 3

        /** How often the banner's clock is recomputed. */
        val TICK = 1.seconds

        /** How many templates the quick-start list offers. */
        const val QUICK_START_TEMPLATES = 3

        /** Ranks below every real timestamp. */
        const val NEVER_STARTED = Long.MIN_VALUE

        /** How many weeks of volume the card draws. */
        const val VOLUME_WEEKS = 8
    }
}

/** The seven days of the week [today] falls in, and what was logged in each. */
private fun Training.weekOf(
    today: LocalDate,
    weekStart: DayOfWeek,
    streak: Int?,
): WeekState? {
    if (!hasHistory) return null

    val start = today.with(TemporalAdjusters.previousOrSame(weekStart))
    val counts = recent.filterNot(WorkoutSession::isInProgress).groupingBy { localDateOf(it.createdAt) }.eachCount()
    val days = List(DAYS_PER_WEEK) { offset ->
        val date = start.plusDays(offset.toLong())
        WeekDay(
            date = date,
            sessionCount = counts[date] ?: 0,
            isToday = date == today,
            isFuture = date.isAfter(today),
        )
    }

    return WeekState(
        days = days,
        sessionCount = days.sumOf(WeekDay::sessionCount),
        streak = streak,
    )
}

/**
 * What Home reads of the session history.
 *
 * @property recent the sessions started since [DAYS_READ_BACK] days before today.
 * @property hasHistory whether any session was ever closed.
 * @property lastStarted when each template was last started from, by id.
 */
private data class Training(
    val recent: List<WorkoutSession>,
    val hasHistory: Boolean,
    val lastStarted: Map<Long, Long>,
)

private const val DAYS_PER_WEEK = 7

/** At least the six days a week can have begun before today, whatever day it begins on. */
private const val DAYS_READ_BACK = 7L

/** How long from [nowMillis] until the next local midnight, in milliseconds. */
private fun millisUntilTomorrow(
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long {
    val tomorrow = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().plusDays(1)
    return (tomorrow.atStartOfDay(zone).toInstant().toEpochMilli() - nowMillis).coerceAtLeast(1L)
}
