package com.titan.feature.session.active

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.titan.core.domain.model.ActiveExercise
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionMovement
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WarmupSuggestion
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.stats.SessionStatsCalculator
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.time.Clock
import com.titan.core.domain.timer.BackgroundRest
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestDurations
import com.titan.core.domain.timer.RestSkipRequests
import com.titan.core.domain.timer.RestTimerController
import com.titan.core.domain.timer.RestTimerSnapshot
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.domain.timer.StopwatchSnapshot
import com.titan.core.domain.usecase.AddPlannedSetsUseCase
import com.titan.core.domain.usecase.AddSessionExercisesUseCase
import com.titan.core.domain.usecase.DeleteSetUseCase
import com.titan.core.domain.usecase.DiscardSessionUseCase
import com.titan.core.domain.usecase.EditSetUseCase
import com.titan.core.domain.usecase.ExercisePlacement
import com.titan.core.domain.usecase.FinishSessionUseCase
import com.titan.core.domain.usecase.LinkSupersetUseCase
import com.titan.core.domain.usecase.LogSetUseCase
import com.titan.core.domain.usecase.MarkSetCompletedUseCase
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.core.domain.usecase.PauseSessionUseCase
import com.titan.core.domain.usecase.RemoveSessionExerciseUseCase
import com.titan.core.domain.usecase.RenameSessionUseCase
import com.titan.core.domain.usecase.ReorderSessionExercisesUseCase
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import com.titan.core.domain.usecase.RestoreSetUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import com.titan.core.domain.usecase.SuggestWarmupUseCase
import com.titan.core.domain.usecase.SwapSessionExerciseUseCase
import com.titan.core.domain.usecase.UnlinkSupersetUseCase
import com.titan.core.domain.validation.SetValidator
import com.titan.core.ui.component.PreviousSet
import com.titan.core.ui.component.SessionProgress
import com.titan.core.ui.component.supersetGroupNames
import com.titan.core.ui.component.supersetLabels
import com.titan.core.ui.format.DistanceUnit
import com.titan.core.ui.format.EntryUnits
import com.titan.core.ui.format.distanceEntryUnit
import com.titan.core.ui.format.editedFigure
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatDistanceEntry
import com.titan.core.ui.format.formatElevationValue
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.parseClockSeconds
import com.titan.core.ui.format.parseDistanceCentimetres
import com.titan.core.ui.format.parseElevationCentimetres
import com.titan.core.ui.format.parseWeightMilligrams
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.session.SessionProgressionHandoff
import com.titan.feature.session.navigation.ActiveSessionDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The workout itself: what has been logged, what is being typed, and the four ways out. */
@HiltViewModel
@Suppress("LargeClass", "LongParameterList", "TooManyFunctions")
class ActiveSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val inProgressSessionRepository: InProgressSessionRepository,
    exerciseRepository: ExerciseRepository,
    userPreferencesRepository: UserPreferencesRepository,
    private val logSet: LogSetUseCase,
    private val editSet: EditSetUseCase,
    private val deleteSet: DeleteSetUseCase,
    private val restoreSet: RestoreSetUseCase,
    private val markSetCompleted: MarkSetCompletedUseCase,
    private val addExercises: AddSessionExercisesUseCase,
    private val addPlannedSets: AddPlannedSetsUseCase,
    private val removeExercise: RemoveSessionExerciseUseCase,
    private val reorderExercises: ReorderSessionExercisesUseCase,
    private val swapExercise: SwapSessionExerciseUseCase,
    private val linkSuperset: LinkSupersetUseCase,
    private val unlinkSuperset: UnlinkSupersetUseCase,
    private val renameSession: RenameSessionUseCase,
    private val pauseSession: PauseSessionUseCase,
    private val resumeSession: ResumeSessionUseCase,
    private val finishSession: FinishSessionUseCase,
    private val discardSession: DiscardSessionUseCase,
    nextLoad: NextLoadUseCase,
    suggestWarmup: SuggestWarmupUseCase,
    private val progressionHandoff: SessionProgressionHandoff,
    personalRecordRepository: PersonalRecordRepository,
    private val backgroundRestTimer: BackgroundRestTimer,
    private val requestNotificationPermission: RequestNotificationPermissionUseCase,
    private val idleSessionMonitor: IdleSessionMonitor,
    restSkipRequests: RestSkipRequests,
    private val clock: Clock,
    private val timeSource: TimeSource,
) : ViewModel() {

    private val sessionId: Long = savedStateHandle.toRoute<ActiveSessionDestination>().sessionId

    /**
     * [sessionId] as the lifecycle use cases take it: the session every transition from this page must act on, or be
     * refused.
     */
    private val thisSession = SessionRef(sessionId)

    /** The rest between two sets, counting down. */
    private val restTimer = RestTimerController(scope = viewModelScope, timeSource = timeSource)

    /** How long a rest lasts when the exercise has no opinion of its own. */
    private var defaultRest: Duration = UserPreferences.DEFAULT_REST_DURATION

    /** Whether the user wants the rest's notification at all, off the same settings document. */
    private var restNotificationsOn: Boolean = true

    /**
     * Whether a rest that starts on its own raises its sheet, off the same settings document — see
     * `UserPreferences.autoOpenRestTimer`.
     */
    private var autoOpenRestTimer: Boolean = true

    /** The typed input this screen holds that the workout draft does not. */
    private val typedInput = savedStateHandle.savedScreenState(viewModelScope) { TypedInput() }

    /** What the user is in the middle of, which no store has an opinion about. */
    private val screenState = MutableStateFlow(
        ScreenState(
            typedUnits = typedInput.value.typedUnits,
            nameDraft = typedInput.value.nameDraft,
            setEdits = typedInput.value.setEdits,
            collapsedMobility = typedInput.value.collapsedMobility,
            dismissedMobility = typedInput.value.dismissedMobility,
        ),
    )

    init {
        viewModelScope.launch {
            screenState.collect {
                typedInput.value = TypedInput(
                    typedUnits = it.typedUnits,
                    nameDraft = it.nameDraft,
                    setEdits = it.setEdits,
                    collapsedMobility = it.collapsedMobility,
                    dismissedMobility = it.dismissedMobility,
                )
            }
        }
    }

    /** Orders [IdleSessionMonitor.arm] and [IdleSessionMonitor.disarm] against each other. */
    private val idleSessionMutex = Mutex()

    /** The correction being written for each row. */
    private val setEditWrites = mutableMapOf<Long, Job>()

    /** What each row said when its correction in [setEditWrites] was committed. */
    private val setEditCommitted = mutableMapOf<Long, SetEntry>()

    /** What the last correction to each row actually wrote, for as long as the read is behind it. */
    private val setEditWritten = mutableMapOf<Long, ActiveSet>()

    /** One renumbering of a set table at a time, deletions and undos together. */
    private val setTableWrites = Mutex()

    /** The session as it stands on disk: the row, its exercises, and every set logged against it. */
    private val loaded: StateFlow<Loaded?> = combine(
        sessionRepository.getById(sessionId),
        sessionStateRepository.observe()
            .map { state -> state.openSessionId.let { it != null && it != sessionId } }
            .distinctUntilChanged(),
        sessionRepository.getExercises(sessionId),
        sessionRepository.getSetsForSession(sessionId),
        sessionRepository.getPreviousSets(sessionId),
    ) { session, anotherIsOpen, exercises, sets, previous ->
        Loaded(
            session = session,
            exercises = exercises,
            sets = sets,
            previous = previous,
            anotherIsOpen = anotherIsOpen,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    /** The catalogue rows the session's exercises are drawn from. */
    private val catalogue: StateFlow<Catalogue?> = combine(
        exerciseRepository.getAll(),
        exerciseRepository.getAllMuscleGroupLinks(),
        personalRecordRepository.getHeadlineRecords(),
    ) { exercises, links, records ->
        Catalogue(
            exercises = exercises.associateBy(Exercise::id),
            muscleLinks = links,
            records = records,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    /** What the next set of each exercise should be, keyed by catalogue exercise id. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val targets: StateFlow<Map<Long, LoadSuggestion?>> = loaded
        .map { loaded -> loaded?.ordered?.mapTo(LinkedHashSet(), SessionExercise::exerciseId).orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { exerciseIds ->
            if (exerciseIds.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(exerciseIds.map { exerciseId -> nextLoad(exerciseId, sessionId) }) { suggestions ->
                    exerciseIds.zip(suggestions.asList()).toMap()
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), emptyMap())

    /**
     * The workout as the warm-up planner reads it — the exercises, what they train, and what each is about to be loaded
     * with.
     */
    private val movements: StateFlow<List<SessionMovement>> = combine(
        loaded,
        catalogue,
        targets,
    ) { loaded, catalogue, targets ->
        loaded?.movements(catalogue, targets).orEmpty()
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), emptyList())

    /** What to warm up with and what to stretch afterwards, or an empty suggestion. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val suggestion: StateFlow<WarmupSuggestion> = movements
        .flatMapLatest { movements ->
            if (movements.isEmpty()) flowOf(WarmupSuggestion()) else suggestWarmup(sessionId, movements)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), WarmupSuggestion())

    /** The unit system every weight on this screen is typed and read in. */
    private val unitSystem = MutableStateFlow(UnitSystem.METRIC)

    /** A heartbeat, once a second. */
    private val tick: StateFlow<Long> = flow {
        var beat = 0L
        while (true) {
            emit(beat++)
            delay(TICK)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), 0L)

    /**
     * The two things this screen works out from outside its own rows, as one value: what the next set of each exercise
     * should be, and what to warm up and stretch with.
     */
    private val advice: StateFlow<Advice> = combine(targets, suggestion) { targets, suggestion ->
        Advice(targets = targets, suggestion = suggestion)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), Advice())

    /** Everything the reads decide, with what the user is in the middle of laid over it. */
    val uiState: StateFlow<ActiveSessionUiState> = combine(
        loaded,
        catalogue,
        screenState,
        unitSystem,
        advice,
    ) { loaded, catalogue, screen, unitSystem, advice ->
        build(loaded, catalogue, screen, unitSystem, advice, clock.nowMillis())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = ActiveSessionUiState(),
    )

    /** The workout clock, the hold stopwatch and the rest countdown, read once a second. */
    val clocks: StateFlow<SessionClocks> = combine(
        uiState.map { it.header?.startedAt }.distinctUntilChanged(),
        screenState,
        restTimer.state,
        tick,
    ) { startedAt, screen, rest, _ ->
        (startedAt?.let { screen.clocksAt(clock.nowMillis(), it) } ?: SessionClocks()).copy(rest = rest)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = SessionClocks(),
    )

    init {
        viewModelScope.launch {
            userPreferencesRepository.observe().collect { preferences ->
                defaultRest = preferences.defaultRestDuration
                restNotificationsOn = NotificationKind.REST_TIMER in preferences.notifications
                autoOpenRestTimer = preferences.autoOpenRestTimer
                val previous = screenState.value.typedUnits
                unitSystem.value = preferences.unitSystem
                if (previous == null) screenState.update { it.copy(typedUnits = preferences.unitSystem) }
                if (previous == null || previous == preferences.unitSystem) return@collect
                setEditCommitted.entries.forEach {
                    it.setValue(it.value.inUnits(from = previous, to = preferences.unitSystem))
                }
                screenState.update { state ->
                    state.copy(
                        typedUnits = preferences.unitSystem,
                        entries = state.entries.mapValues { (exerciseId, entry) ->
                            val converted = entry.inUnits(from = previous, to = preferences.unitSystem)
                            converted.copy(error = validate(converted, unitsOf(exerciseId)))
                        },
                        setEdits = state.setEdits.mapValues { (_, edit) ->
                            edit.inUnits(from = previous, to = preferences.unitSystem)
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            restTimer.state.collect { rest ->
                screenState.update { it.copy(isRestLive = rest.isLive) }
                if (rest is RestTimerState.Finished) captureRest()
            }
        }
        viewModelScope.launch {
            restSkipRequests.skipped.collect { skipped ->
                if (skipped == sessionId) skipRest()
            }
        }
        viewModelScope.launch {
            try {
                val preferences = userPreferencesRepository.observe().first()
                unitSystem.value = preferences.unitSystem
                defaultRest = preferences.defaultRestDuration
                autoOpenRestTimer = preferences.autoOpenRestTimer
                reattach()
                restoreDraft()
                realignPause()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update { it.copy(message = ActiveSessionMessage.RESTORE_FAILED) }
            }
        }
    }

    fun onEvent(event: ActiveSessionEvent) {
        if (handledBySubject(event)) return

        when (event) {
            is ActiveSessionEvent.SetLogged -> {
                screenState.update { it.copy(workingExerciseId = event.sessionExerciseId) }
                log(event.sessionExerciseId)
            }

            ActiveSessionEvent.PauseToggled -> togglePause()

            ActiveSessionEvent.FinishRequested -> requestFinish()

            ActiveSessionEvent.FinishConfirmed -> finish()

            ActiveSessionEvent.FinishDismissed ->
                screenState.update { it.copy(confirmingFinish = false) }

            ActiveSessionEvent.DiscardRequested ->
                if (!uiState.value.isMissing) screenState.update { it.copy(confirmingDiscard = true) }

            ActiveSessionEvent.DiscardDismissed ->
                if (!screenState.value.isDiscarding) {
                    screenState.update { it.copy(confirmingDiscard = false) }
                }

            ActiveSessionEvent.DiscardConfirmed -> discard()

            ActiveSessionEvent.MessageShown -> screenState.update { it.copy(message = null) }

            ActiveSessionEvent.ScreenShown ->
                viewModelScope.launch {
                    idleSessionMutex.withLock {
                        runCatching { if (isTheWorkoutInProgress()) idleSessionMonitor.disarm() }
                    }
                }

            ActiveSessionEvent.ScreenHidden ->
                viewModelScope.launch {
                    idleSessionMutex.withLock {
                        runCatching { if (isTheWorkoutInProgress()) idleSessionMonitor.arm() }
                    }
                }

            else -> Unit
        }
    }

    /** Whether one of the four grouped handlers took [event]. */
    private fun handledBySubject(event: ActiveSessionEvent): Boolean =
        onEntryEvent(event) || onSetEditEvent(event) || onNameEvent(event) ||
            onLayoutEvent(event) || onRestEvent(event)

    /**
     * The events that only change the row being typed, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onEntryEvent(event: ActiveSessionEvent): Boolean {
        when (event) {
            is ActiveSessionEvent.WeightChanged ->
                editEntry(event.sessionExerciseId) { it.copy(weight = event.text) }

            is ActiveSessionEvent.RepsChanged ->
                editEntry(event.sessionExerciseId) { it.copy(reps = event.text) }

            is ActiveSessionEvent.DurationChanged ->
                editEntry(event.sessionExerciseId) { it.copy(duration = event.text) }

            is ActiveSessionEvent.DistanceChanged ->
                editEntry(event.sessionExerciseId) { it.copy(distance = event.text) }

            is ActiveSessionEvent.StopwatchStarted -> startStopwatch(event.sessionExerciseId)

            is ActiveSessionEvent.StopwatchStopped -> stopStopwatch(event.sessionExerciseId)

            is ActiveSessionEvent.RpeChanged ->
                editEntry(event.sessionExerciseId) { it.copy(rpe = event.rpe) }

            is ActiveSessionEvent.SetTypeChanged ->
                editEntry(event.sessionExerciseId) { it.copy(setType = event.setType) }

            is ActiveSessionEvent.NotesChanged ->
                editEntry(event.sessionExerciseId) { it.copy(notes = event.text) }

            is ActiveSessionEvent.TargetFilled -> fillTarget(event.sessionExerciseId)

            else -> return false
        }
        return true
    }

    /** Puts the exercise's target into its entry row, as the text the lifter would have typed. */
    private fun fillTarget(sessionExerciseId: Long) {
        val exercise = exerciseRow(sessionExerciseId) ?: return
        val target = targets.value[exercise.exerciseId] ?: return
        val weight = target.weight?.let { shownWeight(it, unitSystem.value) }
        editEntry(sessionExerciseId) {
            val filled = if (it.weight.isBlank()) it.copy(weight = weight?.text.orEmpty(), shownWeight = weight) else it
            filled.copy(
                reps = it.reps.ifBlank { target.reps.toString() },
            )
        }
    }

    // Entry

    /** Applies [change] to one exercise's entry row and re-validates it. */
    private fun editEntry(
        sessionExerciseId: Long,
        change: (SetEntry) -> SetEntry,
    ) {
        val state = screenState.value
        if (state.isBusy || state.pausedAt != null) return

        screenState.update { current ->
            val edited = change(current.entryFor(sessionExerciseId))
            current.copy(
                workingExerciseId = sessionExerciseId,
                entries = current.entries + (
                    sessionExerciseId to edited.copy(error = validate(edited, unitsOf(sessionExerciseId)))
                    ),
                message = null,
            )
        }
        saveDraftSoon()
    }

    /** Why the entry as typed would be refused, or null. */
    private fun validate(
        entry: SetEntry,
        units: EntryUnits,
    ): SetEntryError? {
        val weight = weightField(entry)
        if (weight.isMalformed) return SetEntryError.WeightNotANumber
        val reps = repsField(entry.reps)
        if (reps.isMalformed) return SetEntryError.RepsNotANumber
        val duration = durationField(entry.duration, units)
        if (duration.isMalformed) return SetEntryError.DurationNotATime
        val distance = distanceField(entry, units)
        if (distance.isMalformed) return SetEntryError.DistanceNotANumber
        val elevation = elevationField(entry)
        if (elevation.isMalformed) return SetEntryError.ElevationNotANumber
        val steps = stepsField(entry.steps)
        if (steps.isMalformed) return SetEntryError.StepsNotANumber

        val candidate = WorkoutSet(
            sessionExerciseId = 0,
            setNumber = 1,
            reps = reps.value,
            weight = weight.value,
            duration = duration.value,
            distance = distance.value,
            elevationGain = elevation.value,
            steps = steps.value,
            rpe = entry.rpe,
            setType = entry.setType,
            completedAt = 0,
            isCompleted = false,
            createdAt = 0,
            updatedAt = 0,
        )
        return SetValidator.validate(candidate).reasonOrNull()?.let(SetEntryError::Refused)
    }

    /** The weight field read as milligrams, in the unit the user types in. */
    private fun weightField(entry: SetEntry): Field<Long> =
        when {
            entry.weight.isBlank() -> Field.absent()
            else -> Field.of(entry.weightIn(unitSystem.value))
        }

    private fun repsField(text: String): Field<Int> =
        when {
            text.isBlank() -> Field.absent()
            else -> Field.of(text.trim().toIntOrNull())
        }

    /** The time field read as seconds, a bare number counted the way the exercise is timed. */
    private fun durationField(
        text: String,
        units: EntryUnits,
    ): Field<Long> =
        when {
            text.isBlank() -> Field.absent()
            else -> Field.of(parseClockSeconds(text, units.bareClockNumber))
        }

    /** The elevation field read as centimetres, in the system's elevation unit. */
    private fun elevationField(entry: SetEntry): Field<Long> =
        when {
            entry.elevation.isBlank() -> Field.absent()
            else -> Field.of(entry.elevationIn(unitSystem.value))
        }

    /** The steps field read as a whole count. */
    private fun stepsField(text: String): Field<Int> =
        when {
            text.isBlank() -> Field.absent()
            else -> Field.of(text.trim().toIntOrNull())
        }

    /** The distance field read as centimetres, in the unit its exercise is typed in. */
    private fun distanceField(
        entry: SetEntry,
        units: EntryUnits,
    ): Field<Long> =
        when {
            entry.distance.isBlank() -> Field.absent()
            else -> Field.of(entry.distanceIn(units.distanceUnit))
        }

    /**
     * The units one exercise's fields are typed in: the distance unit its rows are labelled with, and what a bare
     * number in its time field counts.
     */
    private fun unitsOf(sessionExerciseId: Long): EntryUnits {
        val exercise = exerciseRow(sessionExerciseId)?.let { catalogue.value?.exercises?.get(it.exerciseId) }
        return EntryUnits.of(exercise, unitSystem.value)
    }

    /** Writes one exercise's entry as a set. */
    private fun log(sessionExerciseId: Long) {
        val state = screenState.value
        val exercise = exerciseRow(sessionExerciseId) ?: return
        val entry = state.entryFor(sessionExerciseId)
        val exerciseType = catalogue.value?.exercises?.get(exercise.exerciseId)?.type

        if (!state.canLogNow(sessionExerciseId) || !entry.records(exerciseType)) return

        screenState.update { it.copy(loggingExerciseIds = it.loggingExerciseIds + sessionExerciseId) }

        viewModelScope.launch {
            val units = unitsOf(sessionExerciseId)
            val draft = ActiveSet(
                reps = repsField(entry.reps).value,
                weight = weightField(entry).value,
                duration = durationField(entry.duration, units).value,
                distance = distanceField(entry, units).value,
                rpe = entry.rpe,
                setType = entry.setType,
                notes = entry.notes?.trim()?.ifEmpty { null },
            )

            logSet(exercise.id, draft, exerciseType)
                .onSuccess { logged ->
                    screenState.update { state ->
                        state.copy(
                            loggingExerciseIds = state.loggingExerciseIds - sessionExerciseId,
                            entries = state.entries + (
                                sessionExerciseId to
                                    SetEntry(setType = state.entryFor(sessionExerciseId).setType)
                                ),
                        )
                    }
                    startRest(sessionExerciseId, nextSetNumber = logged.setNumber + 1)
                }
                .onFailure { failure ->
                    val inline = failure.toEntryError()
                    screenState.update { state ->
                        val refused = state.entryFor(sessionExerciseId)
                        state.copy(
                            loggingExerciseIds = state.loggingExerciseIds - sessionExerciseId,
                            entries = state.entries + (
                                sessionExerciseId to refused.copy(error = inline ?: refused.error)
                                ),
                            message = if (inline == null) ActiveSessionMessage.SET_REJECTED else null,
                        )
                    }
                }
        }
    }

    // The hold stopwatch

    /** Where the stopwatch started, on [timeSource], or null when nothing is being timed. */
    private var stopwatchMark: TimeMark? = null

    /** Starts timing a hold on one exercise's next set. */
    private fun startStopwatch(sessionExerciseId: Long) {
        val state = screenState.value
        if (state.isBusy || state.pausedAt != null || state.stopwatch != null) return
        if (exerciseRow(sessionExerciseId) == null) return

        stopwatchMark = timeSource.markNow()
        screenState.update {
            it.copy(stopwatch = StopwatchSnapshot(sessionExerciseId, clock.nowMillis()), message = null)
        }
        saveDraft()
    }

    /**
     * Stops the hold and writes what it read into the exercise's time field, as text. Whole seconds, truncated,
     * matching how the reading is drawn: the field says what the stopwatch showed the moment it was stopped, not a
     * second more.
     */
    private fun stopStopwatch(sessionExerciseId: Long) {
        if (screenState.value.isBusy || screenState.value.pausedAt != null) return
        val running = screenState.value.stopwatch?.takeIf { it.sessionExerciseId == sessionExerciseId } ?: return
        val held = elapsedOf(running, clock.nowMillis())

        stopwatchMark = null
        screenState.update { it.copy(stopwatch = null) }
        editEntry(sessionExerciseId) { it.copy(duration = formatClockValue(held.inWholeSeconds)) }
        saveDraft()
    }

    /**
     * How long [running] has been going, read off the live mark where there is one and off the snapshot's wall clock
     * where there is not.
     */
    private fun elapsedOf(
        running: StopwatchSnapshot,
        now: Long,
    ): Duration = stopwatchMark?.elapsedNow()?.coerceAtLeast(Duration.ZERO) ?: running.elapsedAt(now)

    /**
     * Drops the stopwatch if it is timing [sessionExerciseId], which has just left the workout or been swapped for
     * another movement: the hold it was timing is not one anybody is doing now.
     */
    private fun ScreenState.withoutStopwatchOn(sessionExerciseId: Long): ScreenState =
        if (stopwatch?.sessionExerciseId == sessionExerciseId) copy(stopwatch = null) else this

    /**
     * The events about a set that has already been written, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onSetEditEvent(event: ActiveSessionEvent): Boolean {
        when (event) {
            is ActiveSessionEvent.SetEditWeightChanged ->
                typeIntoSet(event.setId) { it.copy(weight = event.text) }

            is ActiveSessionEvent.SetEditRepsChanged ->
                typeIntoSet(event.setId) { it.copy(reps = event.text) }

            is ActiveSessionEvent.SetEditDurationChanged ->
                typeIntoSet(event.setId) { it.copy(duration = event.text) }

            is ActiveSessionEvent.SetEditDistanceChanged ->
                typeIntoSet(event.setId) { it.copy(distance = event.text) }

            is ActiveSessionEvent.SetEditRpeChanged -> {
                typeIntoSet(event.setId) { it.copy(rpe = event.rpe) }
                commitSet(event.sessionExerciseId, event.setId)
            }

            is ActiveSessionEvent.SetEditTypeChanged -> {
                typeIntoSet(event.setId) { it.copy(setType = event.setType) }
                commitSet(event.sessionExerciseId, event.setId)
            }

            is ActiveSessionEvent.SetEditCommitted ->
                commitSet(event.sessionExerciseId, event.setId)

            is ActiveSessionEvent.CardioDetailsRequested -> openCardioDetails(event.sessionExerciseId, event.setId)

            is ActiveSessionEvent.CardioElevationChanged ->
                screenState.value.cardioSet?.let { (_, setId) ->
                    typeIntoSet(
                        setId,
                    ) { it.copy(elevation = event.text) }
                }

            is ActiveSessionEvent.CardioStepsChanged ->
                screenState.value.cardioSet?.let { (_, setId) -> typeIntoSet(setId) { it.copy(steps = event.text) } }

            ActiveSessionEvent.CardioDetailsSaved -> saveCardioDetails()

            ActiveSessionEvent.CardioDetailsDismissed -> dismissCardioDetails()

            is ActiveSessionEvent.SetDeleted -> delete(event.sessionExerciseId, event.setId)

            is ActiveSessionEvent.SetCompletionToggled ->
                toggleCompletion(event.sessionExerciseId, event.setId, event.isCompleted)

            ActiveSessionEvent.SetDeleteUndone -> restoreDeletedSet()

            ActiveSessionEvent.SetDeleteDismissed ->
                screenState.update { it.copy(deletedSet = null) }

            else -> return false
        }
        return true
    }

    /**
     * Applies [change] to one logged row and re-validates it, against the same rules the entry row is checked against.
     */
    private fun typeIntoSet(
        setId: Long,
        change: (SetEntry) -> SetEntry,
    ) {
        val stored = loaded.value?.setById(setId) ?: return
        val units = unitsOf(stored.sessionExerciseId)

        screenState.update { state ->
            val edited = change(state.setEdits[setId] ?: stored.toEntry(unitSystem.value))
            state.copy(
                setEdits = state.setEdits + (setId to edited.copy(error = validate(edited, units))),
                message = null,
            )
        }
    }

    /** Raises the climb-and-steps sheet over one set, reading the row into a correction first. */
    private fun openCardioDetails(
        sessionExerciseId: Long,
        setId: Long,
    ) {
        typeIntoSet(setId) { it }
        screenState.update { it.copy(cardioSet = sessionExerciseId to setId) }
    }

    /** Writes the set with the sheet's figures and lowers it. */
    private fun saveCardioDetails() {
        val (sessionExerciseId, setId) = screenState.value.cardioSet ?: return
        if (screenState.value.setEdits[setId]?.error != null) return
        screenState.update { it.copy(cardioSet = null) }
        commitSet(sessionExerciseId, setId)
    }

    /**
     * Lowers the sheet with nothing it typed kept: both figures go back to the last correction committed, or to what
     * the set stores, and a correction typed into the row's own fields stays exactly as it was.
     */
    private fun dismissCardioDetails() {
        val (sessionExerciseId, setId) = screenState.value.cardioSet ?: return
        val stored = setEditCommitted[setId]
            ?: setEditWritten[setId]?.toEntry(unitSystem.value)
            ?: loaded.value?.setById(setId)?.toEntry(unitSystem.value)
        screenState.update { it.copy(cardioSet = null) }
        if (stored != null) {
            typeIntoSet(setId) {
                it.copy(
                    elevation = stored.elevation,
                    shownElevation = stored.shownElevation,
                    steps = stored.steps,
                )
            }
        }
        commitSet(sessionExerciseId, setId)
    }

    /** Writes one logged row over the set it was read from, if there is anything to write. */
    private fun commitSet(
        sessionExerciseId: Long,
        setId: Long,
    ) {
        val state = screenState.value
        if (state.isBusy || setId !in state.setEdits) return
        if (state.cardioSet?.second == setId) return
        enqueueSetEdit(sessionExerciseId, setId)
    }

    /** Puts one row's correction behind whatever is already being written for that row. */
    private fun enqueueSetEdit(
        sessionExerciseId: Long,
        setId: Long,
    ) {
        val previous = setEditWrites[setId]
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                previous?.join()
                writeSetEdit(sessionExerciseId, setId)
            } finally {
                if (setEditWrites.remove(setId, coroutineContext.job)) setEditCommitted.remove(setId)
            }
        }
        setEditWrites[setId] = job
        screenState.value.setEdits[setId]?.let { setEditCommitted[setId] = it }
        job.start()
    }

    /**
     * Writes what the row says now over the set it was read from, if there is anything to write. While the
     * climb-and-steps sheet is open over the row, writes what the row said when it was committed.
     */
    private suspend fun writeSetEdit(
        sessionExerciseId: Long,
        setId: Long,
    ) {
        val state = screenState.value
        val typed = state.setEdits[setId] ?: return
        val committed = setEditCommitted[setId].takeIf { state.cardioSet?.second == setId }
        val entry = committed ?: typed
        val target = editTarget(sessionExerciseId, setId, entry) ?: return
        val units = unitsOf(sessionExerciseId)
        val stored = target.stored
        val draft = stored.toActiveSet().copy(
            weight = weightField(entry).value,
            reps = repsField(entry.reps).value,
            duration = durationField(entry.duration, units).value,
            distance = distanceField(entry, units).value,
            elevationGain = elevationField(entry).value,
            steps = stepsField(entry.steps).value,
            rpe = entry.rpe,
            setType = entry.setType,
        )
        val isWritten = setEditWritten[setId]?.let(draft::matches)
        if (draft.matches(stored) && isWritten != false) {
            if (typed == entry) screenState.update { it.copy(setEdits = it.setEdits - setId) }
            setEditWritten.remove(setId)
            return
        }
        if (isWritten == true) return

        screenState.update { it.copy(savingSetIds = it.savingSetIds + setId, message = null) }

        editSet(sessionExerciseId, setId, draft, target.exerciseType)
            .onSuccess {
                setEditWritten[setId] = draft
                screenState.update { it.copy(savingSetIds = it.savingSetIds - setId) }
                saveDraft()
            }
            .onFailure { failure ->
                val inline = failure.toEntryError()
                screenState.update { current ->
                    val refused = current.setEdits[setId] ?: return@update current.copy(
                        savingSetIds = current.savingSetIds - setId,
                        message = ActiveSessionMessage.SET_EDIT_REJECTED,
                    )
                    current.copy(
                        savingSetIds = current.savingSetIds - setId,
                        setEdits = current.setEdits +
                            (setId to refused.copy(error = inline ?: refused.error)),
                        message = if (inline == null) {
                            ActiveSessionMessage.SET_EDIT_REJECTED
                        } else {
                            null
                        },
                    )
                }
            }
    }

    /** Writes every correction still held on screen, and does not come back until they have landed. */
    private suspend fun flushSetEdits() {
        screenState.value.setEdits.keys.forEach { setId ->
            val exerciseId = loaded.value?.setById(setId)?.sessionExerciseId ?: return@forEach
            enqueueSetEdit(exerciseId, setId)
        }
        while (true) {
            val pending = setEditWrites.values.toList()
            if (pending.isEmpty()) return
            pending.forEach { it.join() }
        }
    }

    /** The stored row a correction is about and how its exercise is logged, or null when there is nothing to write. */
    private fun editTarget(
        sessionExerciseId: Long,
        setId: Long,
        entry: SetEntry,
    ): EditTarget? {
        val exercise = exerciseRow(sessionExerciseId) ?: return null
        val exerciseType = catalogue.value?.exercises?.get(exercise.exerciseId)?.type
        if (!entry.canLog || !entry.records(exerciseType)) return null

        return loaded.value?.setsOf(sessionExerciseId)
            ?.firstOrNull { it.id == setId }
            ?.let { EditTarget(stored = it, exerciseType = exerciseType) }
    }

    /** Takes one set out of the workout, and holds it for the undo. */
    private fun delete(
        sessionExerciseId: Long,
        setId: Long,
    ) {
        val state = screenState.value
        if (state.isBusy || state.isDeletingSet) return
        setEditWritten.remove(setId)
        screenState.update {
            it.copy(
                isDeletingSet = true,
                setEdits = it.setEdits - setId,
                message = null,
            )
        }

        viewModelScope.launch {
            setTableWrites.withLock { deleteSet(sessionExerciseId, setId) }
                .recoverCatching { failure ->
                    (failure as? SessionError.SetTableNotRenumbered)?.set ?: throw failure
                }
                .onSuccess { deleted ->
                    screenState.update { it.copy(isDeletingSet = false, deletedSet = deleted) }
                    saveDraft()
                }
                .onFailure {
                    screenState.update {
                        it.copy(
                            isDeletingSet = false,
                            message = ActiveSessionMessage.DELETE_SET_FAILED,
                        )
                    }
                }
        }
    }

    /** Puts the last deleted set back where it was. */
    private fun restoreDeletedSet() {
        val state = screenState.value
        val deleted = state.deletedSet ?: return
        if (state.isBusy) {
            screenState.update { it.copy(deletedSet = null) }
            return
        }
        if (state.isRestoringSet) return
        screenState.update { it.copy(isRestoringSet = true, deletedSet = null, message = null) }

        viewModelScope.launch {
            setTableWrites.withLock { restoreSet(deleted.sessionExerciseId, deleted) }
                .onSuccess {
                    screenState.update { it.copy(isRestoringSet = false) }
                    saveDraft()
                }
                .onFailure { failure ->
                    screenState.update {
                        it.copy(
                            isRestoringSet = false,
                            message = when (failure) {
                                is SessionError.SetTableNotRenumbered ->
                                    ActiveSessionMessage.SET_RESTORED_AT_END

                                else -> ActiveSessionMessage.RESTORE_SET_FAILED
                            },
                        )
                    }
                }
        }
    }

    /** Ticks a logged set off, or takes the tick back off it. */
    private fun toggleCompletion(
        sessionExerciseId: Long,
        setId: Long,
        isCompleted: Boolean,
    ) {
        val state = screenState.value
        if (state.isBusy || setId in state.togglingSetIds) return
        val exerciseType = exerciseTypeOf(sessionExerciseId)

        screenState.update {
            it.copy(togglingSetIds = it.togglingSetIds + setId, message = null)
        }

        viewModelScope.launch {
            markSetCompleted(sessionExerciseId, setId, isCompleted, exerciseType)
                .onSuccess {
                    screenState.update { it.copy(togglingSetIds = it.togglingSetIds - setId) }
                    if (isCompleted) {
                        startRest(
                            sessionExerciseId,
                            nextSetNumber = loaded.value?.setById(setId)?.setNumber?.plus(1),
                        )
                    } else {
                        saveDraft()
                    }
                }
                .onFailure {
                    screenState.update {
                        it.copy(
                            togglingSetIds = it.togglingSetIds - setId,
                            message = ActiveSessionMessage.SET_COMPLETION_FAILED,
                        )
                    }
                }
        }
    }

    /**
     * How one exercise of this session is logged, or null when the catalogue has no row for it. Every use case takes
     * null to mean "check the bounds alone".
     */
    private fun exerciseTypeOf(sessionExerciseId: Long): ExerciseType? {
        val exercise = exerciseRow(sessionExerciseId) ?: return null
        return catalogue.value?.exercises?.get(exercise.exerciseId)?.type
    }

    /** One `session_exercise` row of this session, read from the store. */
    private fun exerciseRow(sessionExerciseId: Long): SessionExercise? =
        loaded.value?.ordered?.firstOrNull { it.id == sessionExerciseId }

    /**
     * The six events about the countdown, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onRestEvent(event: ActiveSessionEvent): Boolean {
        when (event) {
            is ActiveSessionEvent.RestAdjusted -> {
                restTimer.adjust(event.delta)
                captureRest()
            }

            ActiveSessionEvent.RestPauseToggled -> {
                if (restTimer.state.value is RestTimerState.Running) {
                    restTimer.pause()
                } else {
                    restTimer.resume()
                }
                captureRest()
            }

            ActiveSessionEvent.RestSkipped -> skipRest()

            ActiveSessionEvent.RestSheetDismissed ->
                screenState.update { it.copy(isRestSheetOpen = false) }

            ActiveSessionEvent.RestWindowRequested -> openRestWindow()

            ActiveSessionEvent.NotificationPermissionRequestShown ->
                screenState.update { it.copy(notificationPermissionRequest = false) }

            ActiveSessionEvent.NotificationPermissionAnswered -> publishRest(screenState.value.restSnapshot)

            else -> return false
        }
        return true
    }

    /**
     * Raises the rest sheet from the dock or the session clock, starting a rest at the user's default length where none
     * is going.
     */
    private fun openRestWindow() {
        if (screenState.value.isBusy) return
        if (!restTimer.state.value.isLive) {
            restTimer.start(defaultRest)
            screenState.update { it.copy(restExerciseId = null, restNextSetNumber = null) }
            captureRest()
            askForRestNotifications()
        }
        screenState.update { it.copy(isRestSheetOpen = true) }
    }

    /**
     * Starts the rest that follows a set on [sessionExerciseId], and raises the sheet over it unless the user has asked
     * for it to stay down.
     */
    private fun startRest(
        sessionExerciseId: Long,
        nextSetNumber: Int?,
    ) {
        val duration = restAfter(sessionExerciseId)
        if (duration == null) {
            saveDraft()
            return
        }

        val sheetUp = screenState.value.isRestSheetOpen && restTimer.state.value.isLive
        restTimer.start(duration)
        screenState.update {
            it.copy(
                isRestSheetOpen = sheetUp || autoOpenRestTimer,
                restExerciseId = sessionExerciseId,
                restNextSetNumber = nextSetNumber,
            )
        }
        captureRest()
        askForRestNotifications()
    }

    /** Raises the notification permission prompt over the first rest that would need it. */
    private fun askForRestNotifications() {
        if (askedForNotifications) return
        askedForNotifications = true
        viewModelScope.launch {
            runCatching {
                if (restNotificationsOn && requestNotificationPermission()) {
                    screenState.update { it.copy(notificationPermissionRequest = true) }
                }
            }
        }
    }

    /** Whether this screen has already considered the prompt. */
    private var askedForNotifications = false

    /** How long the rest after a set on [sessionExerciseId] should be, or null where there is no rest to start. */
    private fun restAfter(sessionExerciseId: Long): Duration? {
        val ordered = loaded.value?.ordered ?: return null
        val index = ordered.indexOfFirst { it.id == sessionExerciseId }
        if (index < 0) return null
        if (!Supersets.isRestDueAfter(ordered.map(SessionExercise::supersetGroup), index)) return null

        return RestDurations.of(catalogue.value?.exercises?.get(ordered[index].exerciseId), defaultRest)
    }

    /** Ends the rest early. */
    private fun skipRest() {
        restTimer.cancel()
        screenState.update {
            it.copy(isRestSheetOpen = false, restExerciseId = null, restNextSetNumber = null)
        }
        captureRest()
    }

    /** Writes down where the rest is now, as the deadline the draft carries. */
    private fun captureRest() {
        val snapshot = RestTimerSnapshot.of(restTimer.state.value, clock.nowMillis())
        screenState.update { it.copy(restSnapshot = snapshot) }
        saveDraft()
        publishRest(snapshot)
    }

    /** Publishes the rest to the operating system: the note in the shade, and the alarm. */
    private fun publishRest(snapshot: RestTimerSnapshot) {
        val rest = backgroundRest(snapshot)
        backgroundRestJob?.cancel()
        backgroundRestJob = viewModelScope.launch {
            runCatching {
                if (rest != null && sessionStateRepository.observe().first().openSessionId != sessionId) {
                    return@runCatching
                }
                backgroundRestTimer.set(rest)
            }
        }
    }

    /** The rest publication in flight. */
    private var backgroundRestJob: Job? = null

    /** The rest as something outside this app can hold, or null when there is nothing to hold. */
    private fun backgroundRest(snapshot: RestTimerSnapshot): BackgroundRest? {
        if (snapshot == RestTimerSnapshot.Idle) return null
        val createdAt = loaded.value?.session?.createdAt
        val exerciseId = screenState.value.restExerciseId
            ?: return BackgroundRest(
                sessionId = sessionId,
                exerciseName = null,
                setNumber = null,
                rest = snapshot,
                sessionCreatedAt = createdAt,
            )
        val loaded = loaded.value ?: return null
        val exercise = loaded.ordered.firstOrNull { it.id == exerciseId } ?: return null

        return BackgroundRest(
            sessionId = sessionId,
            sessionCreatedAt = createdAt,
            exerciseName = catalogue.value?.exercises?.get(exercise.exerciseId)?.name,
            setNumber = screenState.value.restNextSetNumber
                ?: ((loaded.setsOf(exerciseId).maxOfOrNull(WorkoutSet::setNumber) ?: 0) + 1),
            rest = snapshot,
        )
    }

    /** Takes the note and the alarm down, without writing a draft. */
    private fun clearBackgroundRest() {
        backgroundRestJob?.cancel()
        backgroundRestJob = viewModelScope.launch { runCatching { backgroundRestTimer.set(null) } }
    }

    /**
     * The eight events that change the workout's list of exercises, its order, or how it is paced.
     *
     * @return whether [event] was one of them.
     */
    private fun onLayoutEvent(event: ActiveSessionEvent): Boolean {
        when (event) {
            is ActiveSessionEvent.ExercisesPicked -> addPicked(event.exerciseIds)

            is ActiveSessionEvent.ExerciseRemoved -> remove(event.sessionExerciseId)

            is ActiveSessionEvent.ExercisesReordered -> reorder(event.orderedSessionExerciseIds)

            is ActiveSessionEvent.ExerciseSwapped -> swap(event.sessionExerciseId, event.exerciseId)

            is ActiveSessionEvent.SupersetLinked -> regroup(event.sessionExerciseId, linked = true)

            is ActiveSessionEvent.SupersetUnlinked -> regroup(event.sessionExerciseId, linked = false)

            ActiveSessionEvent.AddExercisesRequested -> Unit

            is ActiveSessionEvent.ExerciseSwapRequested -> Unit

            is ActiveSessionEvent.MobilityExpanded -> screenState.update {
                it.copy(
                    collapsedMobility = if (event.expanded) {
                        it.collapsedMobility - event.kind
                    } else {
                        it.collapsedMobility + event.kind
                    },
                )
            }

            is ActiveSessionEvent.MobilityAccepted -> acceptMobility(event.kind)

            is ActiveSessionEvent.MobilityDismissed -> screenState.update {
                it.copy(dismissedMobility = it.dismissedMobility + event.kind)
            }

            else -> return false
        }
        return true
    }

    /** Puts a suggestion card's movements into the workout, at the end the card belongs to. */
    private fun acceptMobility(kind: MobilityKind) {
        val state = screenState.value
        if (state.isBusy || state.pausedAt != null || kind in state.addingMobility) return
        val suggestion = suggestion.value
        val movements = when (kind) {
            MobilityKind.WARMUP -> suggestion.warmup
            MobilityKind.COOLDOWN -> suggestion.cooldown
        }
        val inSession = sessionExerciseIds()
        val missing = movements.filterNot { it.exercise.id in inSession }
        if (missing.isEmpty()) return

        screenState.update { it.copy(addingMobility = it.addingMobility + kind, message = null) }

        viewModelScope.launch {
            val added = addExercises(
                exercises = missing.map { SessionExerciseDraft(exerciseId = it.exercise.id) },
                placement = if (kind == MobilityKind.WARMUP) ExercisePlacement.START else ExercisePlacement.END,
            )
            if (added.isSuccess && kind == MobilityKind.WARMUP) {
                addRampUp(suggestion)
            }

            screenState.update { state ->
                state.copy(
                    addingMobility = state.addingMobility - kind,
                    collapsedMobility = if (added.isSuccess) state.collapsedMobility + kind else state.collapsedMobility,
                    message = if (added.isSuccess) state.message else ActiveSessionMessage.ADD_EXERCISES_FAILED,
                )
            }
            saveDraft()
        }
    }

    /** The catalogue exercises the workout currently holds. */
    private fun sessionExerciseIds(): Set<Long> =
        loaded.value?.ordered?.mapTo(mutableSetOf(), SessionExercise::exerciseId).orEmpty()

    /** Writes the ramp-up sets into the table of the lift they were computed for. */
    private suspend fun addRampUp(suggestion: WarmupSuggestion) {
        val sessionExerciseId = suggestion.rampUpSessionExerciseId ?: return
        val loaded = loaded.value ?: return
        val slot = loaded.ordered.firstOrNull { it.id == sessionExerciseId } ?: return
        if (loaded.setsOf(slot.id).any { it.setType == SetType.WARMUP }) return
        addPlannedSets(sessionExerciseId = slot.id, sets = suggestion.rampUp)
    }

    /** Appends what the picker came back with. */
    private fun addPicked(exerciseIds: List<Long>) {
        val state = screenState.value
        if (exerciseIds.isEmpty() || state.isBusy || state.isAddingExercises) return
        screenState.update { it.copy(isAddingExercises = true, message = null) }

        viewModelScope.launch {
            addExercises(exerciseIds.map { SessionExerciseDraft(exerciseId = it) })
                .onSuccess { screenState.update { state -> state.copy(isAddingExercises = false) } }
                .onFailure {
                    screenState.update { state ->
                        state.copy(
                            isAddingExercises = false,
                            message = ActiveSessionMessage.ADD_EXERCISES_FAILED,
                        )
                    }
                }
            saveDraft()
        }
    }

    /** Cuts an exercise out, or reports why it can't go. */
    private fun remove(sessionExerciseId: Long) {
        val state = screenState.value
        if (state.isBusy || sessionExerciseId in state.removingExerciseIds) return
        screenState.update { it.copy(removingExerciseIds = it.removingExerciseIds + sessionExerciseId) }

        viewModelScope.launch {
            removeExercise(sessionExerciseId)
                .onSuccess {
                    screenState.update {
                        it.withoutStopwatchOn(sessionExerciseId).copy(
                            entries = it.entries - sessionExerciseId,
                            removingExerciseIds = it.removingExerciseIds - sessionExerciseId,
                        )
                    }
                    saveDraft()
                }
                .onFailure { failure ->
                    screenState.update {
                        it.copy(
                            removingExerciseIds = it.removingExerciseIds - sessionExerciseId,
                            message = when (failure) {
                                is SessionError.ExerciseHasLoggedSets ->
                                    ActiveSessionMessage.EXERCISE_HAS_SETS

                                else -> ActiveSessionMessage.REMOVE_EXERCISE_FAILED
                            },
                        )
                    }
                }
        }
    }

    /** Writes the order the exercises will be performed in from now on. */
    private fun reorder(orderedSessionExerciseIds: List<Long>) {
        val state = screenState.value
        if (state.isBusy || state.isReordering) return
        screenState.update { it.copy(isReordering = true, message = null) }

        viewModelScope.launch {
            reorderExercises(orderedSessionExerciseIds)
                .onSuccess { screenState.update { it.copy(isReordering = false) } }
                .onFailure {
                    screenState.update {
                        it.copy(
                            isReordering = false,
                            refusedReorders = it.refusedReorders + 1,
                            message = ActiveSessionMessage.REORDER_FAILED,
                        )
                    }
                }
            saveDraft()
        }
    }

    /** Puts a different exercise in one slot of the workout. */
    private fun swap(
        sessionExerciseId: Long,
        exerciseId: Long,
    ) {
        val state = screenState.value
        if (state.isBusy || state.swappingExerciseId != null) return
        screenState.update { it.copy(swappingExerciseId = sessionExerciseId, message = null) }

        viewModelScope.launch {
            swapExercise(sessionExerciseId, exerciseId)
                .onSuccess {
                    screenState.update {
                        it.withoutStopwatchOn(sessionExerciseId).copy(
                            swappingExerciseId = null,
                            entries = it.entries - sessionExerciseId,
                        )
                    }
                    saveDraft()
                }
                .onFailure { failure ->
                    screenState.update {
                        it.copy(
                            swappingExerciseId = null,
                            message = when (failure) {
                                is SessionError.ExerciseHasLoggedSets ->
                                    ActiveSessionMessage.SWAP_HAS_SETS

                                else -> ActiveSessionMessage.SWAP_FAILED
                            },
                        )
                    }
                }
        }
    }

    /** Pairs an exercise with the one after it, or stops pairing them. */
    private fun regroup(
        sessionExerciseId: Long,
        linked: Boolean,
    ) {
        val state = screenState.value
        if (state.isBusy || state.isRegrouping) return
        screenState.update { it.copy(isRegrouping = true, message = null) }

        viewModelScope.launch {
            val outcome =
                if (linked) linkSuperset(sessionExerciseId) else unlinkSuperset(sessionExerciseId)

            outcome
                .onSuccess { screenState.update { it.copy(isRegrouping = false) } }
                .onFailure {
                    screenState.update {
                        it.copy(
                            isRegrouping = false,
                            message = ActiveSessionMessage.SUPERSET_FAILED,
                        )
                    }
                }
            saveDraft()
        }
    }

    /**
     * The four events that only concern what the session is called, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onNameEvent(event: ActiveSessionEvent): Boolean {
        when (event) {
            ActiveSessionEvent.NameEditRequested -> {
                val session = loaded.value?.session
                if (session != null && !screenState.value.isBusy) {
                    screenState.update { it.copy(nameDraft = session.name.orEmpty()) }
                }
            }

            is ActiveSessionEvent.NameChanged ->
                screenState.update { it.copy(nameDraft = event.text) }

            ActiveSessionEvent.NameEditCancelled ->
                if (!screenState.value.isRenaming) {
                    screenState.update { it.copy(nameDraft = null) }
                }

            ActiveSessionEvent.NameConfirmed -> rename()

            else -> return false
        }
        return true
    }

    /** Writes the name, leaving the dialog up and inert while the write is in flight. */
    private fun rename() {
        val draft = screenState.value.nameDraft ?: return
        if (screenState.value.isRenaming || screenState.value.isBusy) return
        screenState.update { it.copy(isRenaming = true) }

        viewModelScope.launch {
            renameSession(sessionId, draft)
                .onSuccess { screenState.update { it.copy(nameDraft = null, isRenaming = false) } }
                .onFailure {
                    screenState.update {
                        it.copy(isRenaming = false, message = ActiveSessionMessage.RENAME_FAILED)
                    }
                }
        }
    }

    // Lifecycle

    /** Suspends the workout, or picks it back up. */
    private fun togglePause() {
        if (screenState.value.isBusy || screenState.value.isPausing) return
        val paused = screenState.value.pausedAt != null
        screenState.update { it.copy(isPausing = true) }

        viewModelScope.launch {
            val outcome = try {
                if (paused) resumeSession(thisSession) else pauseSession(thisSession)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.copy(isPausing = false, message = ActiveSessionMessage.PAUSE_FAILED)
                }
                return@launch
            }

            outcome
                .onSuccess {
                    val now = clock.nowMillis()
                    screenState.update { state ->
                        if (paused) {
                            state.bankPause(now).copy(isPausing = false)
                        } else {
                            state.pauseFrom(now).copy(isPausing = false)
                        }
                    }
                    saveDraft()
                }
                .onFailure {
                    screenState.update {
                        it.copy(isPausing = false, message = ActiveSessionMessage.PAUSE_FAILED)
                    }
                }
        }
    }

    /** The running workout paused at [now]. */
    private fun ScreenState.pauseFrom(now: Long): ScreenState =
        pause(now, startedAt = loaded.value?.session?.createdAt ?: now)

    /** Puts the question up in front of END — or, over a workout with nothing ticked, skips it. */
    private fun requestFinish() {
        if (!screenState.value.canFinish) return
        val loggedSets = uiState.value.stats?.totalSets ?: return
        if (loggedSets == 0) {
            screenState.update { it.copy(message = ActiveSessionMessage.NO_SETS_LOGGED) }
        } else {
            screenState.update {
                it.copy(
                    confirmingFinish = true,
                    message = it.message.takeUnless { message -> message == ActiveSessionMessage.NO_SETS_LOGGED },
                )
            }
        }
    }

    /** Closes the workout out and reports the session to recap. */
    private fun finish() {
        if (!screenState.value.canFinish) return
        screenState.update { it.copy(isFinishing = true, confirmingFinish = false, message = null) }

        viewModelScope.launch {
            flushSetEdits()

            val outcome = try {
                finishSession(expected = thisSession)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.copy(isFinishing = false, message = ActiveSessionMessage.FINISH_FAILED)
                }
                return@launch
            }

            outcome
                .onSuccess { finished ->
                    finished.progression?.let(progressionHandoff::offer)

                    restTimer.cancel()
                    clearBackgroundRest()
                    // Completes before the state update below ends this scope.
                    runCatching { idleSessionMonitor.disarm() }
                    screenState.update {
                        it.copy(finishedSessionId = finished.summary.sessionId, isRestSheetOpen = false)
                    }
                }
                .onFailure { failure ->
                    screenState.update {
                        it.copy(
                            isFinishing = false,
                            message = when (failure) {
                                SessionError.NoSetsLogged -> ActiveSessionMessage.NO_SETS_LOGGED
                                else -> ActiveSessionMessage.FINISH_FAILED
                            },
                        )
                    }
                }
        }
    }

    private fun discard() {
        if (screenState.value.isBusy) return
        screenState.update { it.copy(isDiscarding = true, message = null) }

        viewModelScope.launch {
            val outcome = try {
                discardSession(thisSession)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.copy(
                        isDiscarding = false,
                        confirmingDiscard = false,
                        message = ActiveSessionMessage.DISCARD_FAILED,
                    )
                }
                return@launch
            }

            outcome
                .onSuccess {
                    restTimer.cancel()
                    clearBackgroundRest()
                    // Completes before the state update below ends this scope.
                    runCatching { idleSessionMonitor.disarm() }
                    screenState.update {
                        it.copy(isDiscarded = true, confirmingDiscard = false, isRestSheetOpen = false)
                    }
                }
                .onFailure {
                    screenState.update { state ->
                        state.copy(
                            isDiscarding = false,
                            confirmingDiscard = false,
                            message = ActiveSessionMessage.DISCARD_FAILED,
                        )
                    }
                }
        }
    }

    // The draft

    /**
     * Puts the state machine back over a session that is still running on disk. A no-op in the ordinary case, where the
     * user has just walked in from the new-session flow and the state is already `Active` on this session.
     */
    private suspend fun reattach() {
        if (sessionStateRepository.observe().first().openSessionId != sessionId) {
            resumeSession(thisSession)
        }
    }

    /** Whether this page's session is the one in progress on disk. */
    private suspend fun isTheWorkoutInProgress(): Boolean = sessionRepository.getActive().first()?.id == sessionId

    /** Reads the stored draft back, if it describes this session. */
    private suspend fun restoreDraft() {
        val draft = inProgressSessionRepository.load()?.takeIf { it.sessionId == sessionId }
            ?: return
        loaded.filterNotNull().first()

        val entries = draft.exercises.mapNotNull { exercise ->
            val typed = exercise.sets.lastOrNull()
                ?.takeIf { !it.isCompleted && it.id == null }
                ?: return@mapNotNull null
            val id = exercise.sessionExerciseId ?: return@mapNotNull null
            id to typed.toEntry(unitSystem.value)
        }.toMap()

        val restoredStopwatch = draft.stopwatch
            ?.takeIf { screenState.value.stopwatch == null }
            ?.takeIf { exerciseRow(it.sessionExerciseId) != null }
        if (restoredStopwatch != null) {
            stopwatchMark = timeSource.markNow() - restoredStopwatch.elapsedAt(clock.nowMillis())
        }

        val live = restTimer.state.value !is RestTimerState.Idle

        val rest = draft.restTimerStateAt(clock.nowMillis())
        if (!live) restTimer.restore(rest)
        val resting = rest is RestTimerState.Running || rest is RestTimerState.Paused
        val restedExerciseId = draft.currentExercise
            ?.sessionExerciseId
            ?.takeIf { resting }

        screenState.update { state ->
            state.copy(
                pausedDuration = draft.pausedDuration,
                clockSetBack = draft.clockSetBack,
                pausedAt = draft.pausedAt,
                entries = entries + state.entries,
                isRestSheetOpen = if (live) state.isRestSheetOpen else resting && autoOpenRestTimer,
                restExerciseId = if (live) state.restExerciseId else restedExerciseId,
                stopwatch = state.stopwatch ?: restoredStopwatch,
            )
        }
        captureRest()
    }

    /** Puts the state machine on the same side of the pause as the restored draft. */
    private suspend fun realignPause() {
        val current = sessionStateRepository.observe().first()
        if (current.openSessionId != sessionId) return

        val pausedOnScreen = screenState.value.pausedAt != null
        val inDomain = current as? SessionState.Paused
        if (pausedOnScreen == (inDomain != null)) return

        val refused = when {
            pausedOnScreen -> pauseSession(thisSession).isFailure
            else -> resumeSession(thisSession).isFailure
        }
        if (!refused) return

        screenState.update { state ->
            when (inDomain) {
                null -> state.bankPause(clock.nowMillis())
                else -> state.pauseFrom(inDomain.pausedAt)
            }
        }
        saveDraft()
    }

    /** The save in flight or waiting. */
    private var draftSave: Job? = null

    /** Writes the draft once the keystrokes stop. */
    private fun saveDraftSoon() {
        draftSave?.cancel()
        draftSave = viewModelScope.launch {
            delay(DRAFT_QUIET)
            writeDraft()
        }
    }

    /** Writes the draft now, superseding a debounced save that has not fired. */
    private fun saveDraft() {
        draftSave?.cancel()
        draftSave = viewModelScope.launch { writeDraft() }
    }

    /** The draft, whole. */
    private suspend fun writeDraft() {
        val session = loaded.value?.session?.takeIf(WorkoutSession::isInProgress) ?: return
        if (sessionStateRepository.observe().first().openSessionId != sessionId) return
        val state = screenState.value
        if (state.isBusy) return

        val draft = ActiveSession(
            sessionId = sessionId,
            startedAt = session.createdAt,
            pausedDuration = state.pausedDuration,
            clockSetBack = state.clockSetBack,
            pausedAt = state.pausedAt?.coerceAtLeast(session.createdAt),
            exercises = loaded.value?.draftExercises(
                entries = state.entries,
                unitSystem = unitSystem.value,
                catalogue = catalogue.value,
            ).orEmpty(),
            currentExerciseIndex = state.restExerciseId
                ?.let { id -> loaded.value?.ordered?.indexOfFirst { it.id == id } }
                ?.takeIf { it >= 0 },
            restTimer = state.restSnapshot,
            stopwatch = state.stopwatch,
        )

        runCatching { inProgressSessionRepository.save(draft) }
    }

    // Assembling the state

    @Suppress("LongParameterList")
    private fun build(
        loaded: Loaded?,
        catalogue: Catalogue?,
        screen: ScreenState,
        unitSystem: UnitSystem,
        advice: Advice,
        now: Long,
    ): ActiveSessionUiState {
        val base = screen.toBaseUiState()

        if (loaded == null || catalogue == null) return base
        val session = loaded.session
            ?.takeIf { screen.isBusy || loaded.isThisWorkout }
            ?: return base.copy(isLoading = false, confirmingFinish = false, confirmingDiscard = false)

        val rows = loaded.rows(
            catalogue = catalogue,
            entries = screen.entries,
            setEdits = screen.setEdits,
            savingSetIds = screen.savingSetIds,
            unitSystem = unitSystem,
            targets = advice.targets,
        )

        return base.copy(
            header = ActiveSessionHeader(
                name = session.name,
                startedAt = session.createdAt,
                progress = SessionProgress(
                    exercises = rows.map { it.completedSetCount > 0 },
                ),
            ),
            stats = SessionStatsCalculator.calculate(
                sets = loaded.sets,
                startedAt = session.createdAt,
                endedAt = now,
            ),
            exercises = rows,
            restTarget = screen.restExerciseId
                ?.takeIf { screen.isRestLive }
                ?.let { loaded.setsOf(it).lastOrNull() }
                ?.toRestTarget(),
            warmup = advice.suggestion.warmupCard(catalogue, loaded, screen),
            cooldown = advice.suggestion.cooldownCard(loaded, screen),
            isLoading = false,
        )
    }

    /** The warm-up card, or null where there is nothing to draw. */
    private fun WarmupSuggestion.warmupCard(
        catalogue: Catalogue,
        loaded: Loaded,
        screen: ScreenState,
    ): MobilityCard? {
        if (!hasWarmup) return null
        return card(
            kind = MobilityKind.WARMUP,
            movements = warmup,
            loaded = loaded,
            screen = screen,
        )?.copy(
            rampUp = rampUp,
            rampUpExerciseName = rampUpExerciseId?.let { catalogue.exercises[it]?.name },
            includeGeneralNote = includeGeneralNote,
        )
    }

    /** The cool-down card, on the same rules. */
    private fun WarmupSuggestion.cooldownCard(
        loaded: Loaded,
        screen: ScreenState,
    ): MobilityCard? {
        if (!hasCooldown) return null
        return card(kind = MobilityKind.COOLDOWN, movements = cooldown, loaded = loaded, screen = screen)
    }

    /** One card's common half: the movements as rows, and the three states it can be in. */
    private fun card(
        kind: MobilityKind,
        movements: List<MobilityExercise>,
        loaded: Loaded,
        screen: ScreenState,
    ): MobilityCard? {
        if (kind in screen.dismissedMobility) return null
        val inSession = loaded.ordered.mapTo(mutableSetOf(), SessionExercise::exerciseId)
        return MobilityCard(
            movements = movements.map {
                MobilityMovement(exerciseId = it.exercise.id, name = it.exercise.name)
            },
            isExpanded = kind !in screen.collapsedMobility,
            isAdded = movements.isNotEmpty() && movements.all { it.exercise.id in inSession },
            isAdding = kind in screen.addingMobility,
        )
    }

    /** The two clocks read at [now], for a session that began at [startedAt]. */
    private fun ScreenState.clocksAt(
        now: Long,
        startedAt: Long,
    ): SessionClocks =
        SessionClocks(
            elapsed = elapsedAt(now, startedAt),
            stopwatch = stopwatch?.let { elapsedOf(it, now) },
        )

    private companion object {
        /** How long the state stays subscribed after the screen leaves. */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds

        /** How often the elapsed clock is recomputed. */
        val TICK = 1.seconds

        /** How long the typing has to stop before the draft is written. */
        val DRAFT_QUIET = 300.milliseconds
    }
}

/**
 * The part of the state that is a reading of [ScreenState] alone — the flags, the drafts and the sheets — before
 * anything read from the store is laid over it.
 */
private fun ScreenState.toBaseUiState(): ActiveSessionUiState =
    ActiveSessionUiState(
        nameDraft = nameDraft,
        isRenaming = isRenaming,
        isAddingExercises = isAddingExercises,
        isRegrouping = isRegrouping,
        refusedReorders = refusedReorders,
        isReordering = isReordering,
        swappingExerciseId = swappingExerciseId,
        isPaused = pausedAt != null,
        loggingExerciseIds = loggingExerciseIds,
        togglingSetIds = togglingSetIds,
        isFinishing = isFinishing,
        confirmingFinish = confirmingFinish,
        isDiscarding = isDiscarding,
        confirmingDiscard = confirmingDiscard,
        finishedSessionId = finishedSessionId,
        isDiscarded = isDiscarded,
        deletedSet = deletedSet,
        isRestSheetOpen = isRestSheetOpen && isRestLive,
        timedExerciseId = stopwatch?.sessionExerciseId,
        notificationPermissionRequest = notificationPermissionRequest,
        workingExerciseId = workingExerciseId,
        cardioDetails = cardioDetails(),
        message = message,
    )

/** The part of [ScreenState] that outlives the process in saved instance state. */
@Serializable
private data class TypedInput(
    /** The unit system [setEdits] is typed in. */
    val typedUnits: UnitSystem? = null,
    val nameDraft: String? = null,
    val setEdits: Map<Long, SetEntry> = emptyMap(),
    /** Which suggestion cards are folded shut and which have been sent away. */
    val collapsedMobility: Set<MobilityKind> = emptySet(),
    val dismissedMobility: Set<MobilityKind> = emptySet(),
)

/**
 * What the user is in the middle of.
 *
 * @param entries the half-typed set of each exercise, keyed by `session_exercise` id.
 * @param typedUnits the unit system [entries] and [setEdits] are typed in, or null before the settings are read.
 * @param setEdits what has been typed over a set that is already logged, keyed by `workout_set` id.
 * @param savingSetIds the sets whose correction is being written.
 * @param deletedSet the set behind the offer to undo, held until the offer is taken or lapses.
 * @param isRestLive whether the controller has a rest counting down or held.
 * @param restSnapshot the same rest as the deadline the draft carries.
 * @param restExerciseId the exercise the current rest follows, or null when nothing is resting.
 * @param isRestSheetOpen whether the sheet has been raised and not since swiped away.
 */
private data class ScreenState(
    val typedUnits: UnitSystem? = null,
    val entries: Map<Long, SetEntry> = emptyMap(),
    val setEdits: Map<Long, SetEntry> = emptyMap(),
    val savingSetIds: Set<Long> = emptySet(),
    val isDeletingSet: Boolean = false,
    val deletedSet: WorkoutSet? = null,
    val isRestLive: Boolean = false,
    val restSnapshot: RestTimerSnapshot = RestTimerSnapshot.Idle,
    val restExerciseId: Long? = null,
    /** The number of the set the current rest leads back to, or null where nothing recorded it. */
    val restNextSetNumber: Int? = null,
    val isRestSheetOpen: Boolean = false,
    val isRestoringSet: Boolean = false,
    val nameDraft: String? = null,
    val isRenaming: Boolean = false,
    val isAddingExercises: Boolean = false,
    val isRegrouping: Boolean = false,
    val isReordering: Boolean = false,
    val refusedReorders: Int = 0,
    val swappingExerciseId: Long? = null,
    val removingExerciseIds: Set<Long> = emptySet(),
    val pausedDuration: Duration = Duration.ZERO,
    /** How far the clock was set back during the finished pauses. */
    val clockSetBack: Duration = Duration.ZERO,
    val pausedAt: Long? = null,
    val loggingExerciseIds: Set<Long> = emptySet(),
    val togglingSetIds: Set<Long> = emptySet(),
    val isPausing: Boolean = false,
    val isFinishing: Boolean = false,
    val confirmingFinish: Boolean = false,
    val isDiscarding: Boolean = false,
    val confirmingDiscard: Boolean = false,
    val finishedSessionId: Long? = null,
    val isDiscarded: Boolean = false,
    /** The suggestion cards the user has folded shut, and the ones they have sent away. */
    val collapsedMobility: Set<MobilityKind> = emptySet(),
    val dismissedMobility: Set<MobilityKind> = emptySet(),
    /** The cards whose movements are being written. */
    val addingMobility: Set<MobilityKind> = emptySet(),
    /** The hold being timed, as the start instant the draft carries, or null. */
    val stopwatch: StopwatchSnapshot? = null,
    /** The exercise last typed into or validated. */
    val workingExerciseId: Long? = null,
    /** The prompt should go up. */
    val notificationPermissionRequest: Boolean = false,
    /** The set whose climb and steps sheet is up, as (session exercise, set), or null. */
    val cardioSet: Pair<Long, Long>? = null,
    val message: ActiveSessionMessage? = null,
) {

    /** The climb-and-steps sheet's contents, read off the correction it types into, or null. */
    fun cardioDetails(): CardioDetailsEdit? {
        val (sessionExerciseId, setId) = cardioSet ?: return null
        val entry = setEdits[setId] ?: return null
        return CardioDetailsEdit(
            sessionExerciseId = sessionExerciseId,
            setId = setId,
            elevation = entry.elevation,
            steps = entry.steps,
            error = entry.error,
        )
    }

    /** What is typed against one exercise, which for an untouched one is an empty row. */
    fun entryFor(sessionExerciseId: Long): SetEntry = entries[sessionExerciseId] ?: SetEntry()

    /** The running workout paused at [now], or at [startedAt] when the clock is behind it. */
    fun pause(
        now: Long,
        startedAt: Long,
    ): ScreenState =
        copy(
            pausedDuration = pausedBeforePause(pausedDuration, clockSetBack, elapsedAt(now, startedAt)),
            pausedAt = now.coerceAtLeast(startedAt),
        )

    /** The workout running again at [now], with the stretch just served added to the total. */
    fun bankPause(now: Long): ScreenState =
        copy(
            pausedDuration = bankedPause(pausedDuration, pausedAt, now),
            clockSetBack = bankedSetBack(clockSetBack, pausedAt, now),
            pausedAt = null,
        )

    /**
     * Whether one exercise's row as it stands can be written: something typed, nothing refused, and no write already in
     * flight against that exercise.
     */
    fun canLogNow(sessionExerciseId: Long): Boolean =
        sessionExerciseId !in loggingExerciseIds && !isBusy && entryFor(sessionExerciseId).canLog

    /** Whether a write is already in flight or the workout is over. */
    val isBusy: Boolean
        get() = isFinishing || isDiscarding || finishedSessionId != null || isDiscarded

    /** Whether the workout can be closed out right now. */
    val canFinish: Boolean
        get() = !isBusy && loggingExerciseIds.isEmpty()

    /** Time actually spent working out, at [now]. */
    fun elapsedAt(
        now: Long,
        startedAt: Long,
    ): Duration {
        val until = pausedAt ?: now
        return ((until - startedAt).milliseconds - pausedDuration + clockSetBack).coerceAtLeast(Duration.ZERO)
    }
}

/** What a correction is written from: the row as stored, and how its exercise is logged. */
private class EditTarget(
    val stored: WorkoutSet,
    val exerciseType: ExerciseType?,
)

/** What this screen is advised to do. */
private data class Advice(
    val targets: Map<Long, LoadSuggestion?> = emptyMap(),
    val suggestion: WarmupSuggestion = WarmupSuggestion(),
)

/** The two catalogue-wide reads, as one value. */
private data class Catalogue(
    val exercises: Map<Long, Exercise> = emptyMap(),
    val muscleLinks: Map<Long, List<ExerciseMuscleGroupLink>> = emptyMap(),
    /** The headline record per exercise. */
    val records: Map<Long, PersonalRecord> = emptyMap(),
)

/**
 * The session as it was read: the row, its exercises and its sets.
 *
 * @param session null until the read comes back and for an id that no longer resolves.
 * @param previous what each of the session's exercises did last time, keyed by catalogue exercise id.
 */
private class Loaded(
    val session: WorkoutSession?,
    exercises: List<SessionExercise>,
    val sets: List<WorkoutSet>,
    private val previous: Map<Long, List<WorkoutSet>>,
    private val anotherIsOpen: Boolean,
) {

    /** Whether [session] is the workout running. */
    val isThisWorkout: Boolean
        get() = session?.isInProgress == true && !anotherIsOpen

    /** The session's exercises in the order they are performed. */
    val ordered: List<SessionExercise> = exercises.sortedBy(SessionExercise::position)

    private val setsByExercise: Map<Long, List<WorkoutSet>> =
        sets.groupBy(WorkoutSet::sessionExerciseId)
            .mapValues { (_, logged) -> logged.sortedBy(WorkoutSet::setNumber) }

    fun setsOf(sessionExerciseId: Long): List<WorkoutSet> = setsByExercise[sessionExerciseId].orEmpty()

    /** One set by its own id, wherever in the workout it is. */
    fun setById(setId: Long): WorkoutSet? = sets.firstOrNull { it.id == setId }

    /**
     * One row per exercise, resolved against the catalogue, labelled with its superset and carrying whatever is typed
     * against it.
     */
    @Suppress("LongParameterList")
    fun rows(
        catalogue: Catalogue,
        entries: Map<Long, SetEntry>,
        setEdits: Map<Long, SetEntry>,
        savingSetIds: Set<Long>,
        unitSystem: UnitSystem,
        targets: Map<Long, LoadSuggestion?>,
    ): List<SessionExerciseRow> {
        val grouping = Supersets.normalize(ordered.map(SessionExercise::supersetGroup))
        val labels = supersetLabels(grouping)
        val groupNames = supersetGroupNames(grouping)

        return ordered.mapIndexed { index, exercise ->
            val history = previous[exercise.exerciseId]
            val catalogued = catalogue.exercises[exercise.exerciseId]
            var working = 0
            val entry = entries[exercise.id] ?: SetEntry()

            val sets = setsOf(exercise.id).map { set ->
                val typed = setEdits[set.id]
                val shown = typed ?: set.toEntry(unitSystem)
                val isWarmUp = shown.setType == SetType.WARMUP
                val reference = if (isWarmUp) null else history?.getOrNull(working)
                if (!isWarmUp) working++

                LoggedSet(
                    id = set.id,
                    entry = shown,
                    isCompleted = set.isCompleted,
                    isEdited = typed != null,
                    isSaving = set.id in savingSetIds,
                    previous = reference?.toPreviousSet(),
                    canComplete = set.isCompleted || shown.records(catalogued?.type),
                )
            }

            SessionExerciseRow(
                sessionExerciseId = exercise.id,
                position = index,
                exercise = catalogued,
                muscleGroups = catalogue.muscleLinks[exercise.exerciseId].orEmpty(),
                record = catalogue.records[exercise.exerciseId],
                supersetLabel = labels[index],
                supersetGroupName = groupNames[index],
                isLinkedToNext = grouping[index] != null &&
                    grouping[index] == grouping.getOrNull(index + 1),
                sets = sets,
                entry = entry,
                entryPrevious = history
                    ?.takeIf { entry.setType != SetType.WARMUP }
                    ?.getOrNull(working)
                    ?.toPreviousSet(),
                hasHistory = history != null,
                target = targets[exercise.exerciseId],
            )
        }
    }

    /**
     * The session as the warm-up planner reads it — see [com.titan.core.domain.model.SessionMovement] and
     * `ActiveSessionViewModel.movements`.
     */
    fun movements(
        catalogue: Catalogue?,
        targets: Map<Long, LoadSuggestion?>,
    ): List<SessionMovement> {
        catalogue ?: return emptyList()
        return ordered.mapNotNull { exercise ->
            val row = catalogue.exercises[exercise.exerciseId] ?: return@mapNotNull null
            SessionMovement(
                exercise = row,
                muscleGroups = catalogue.muscleLinks[exercise.exerciseId].orEmpty(),
                sessionExerciseId = exercise.id,
                workingWeight = setsOf(exercise.id)
                    .filterNot { it.setType == SetType.WARMUP }
                    .mapNotNull(WorkoutSet::weight)
                    .maxOrNull()
                    ?.takeIf { it > 0 }
                    ?: targets[exercise.exerciseId]?.weight,
            )
        }
    }

    /** The session as the draft's own list of exercises, each with its own row being typed appended to it. */
    fun draftExercises(
        entries: Map<Long, SetEntry>,
        unitSystem: UnitSystem,
        catalogue: Catalogue?,
    ): List<ActiveExercise> =
        ordered.map { exercise ->
            val logged = setsOf(exercise.id).map(WorkoutSet::toActiveSet)
            val units = EntryUnits.of(catalogue?.exercises?.get(exercise.exerciseId), unitSystem)
            val typed = entries[exercise.id]?.toActiveSets(unitSystem, units).orEmpty()
            ActiveExercise(
                exerciseId = exercise.exerciseId,
                sessionExerciseId = exercise.id,
                supersetGroup = exercise.supersetGroup,
                notes = exercise.notes,
                sets = logged + typed,
            )
        }
}

/** A field's contents read as a number. */
private class Field<T> private constructor(
    val value: T?,
    val isMalformed: Boolean,
) {
    companion object {
        /** The field is empty: no value, and nothing wrong with it. */
        fun <T> absent(): Field<T> = Field(value = null, isMalformed = false)

        /** [parsed] as the parsers return it: null means the text was not a number. */
        fun <T> of(parsed: T?): Field<T> = Field(value = parsed, isMalformed = parsed == null)
    }
}

/** Whether there is a rest to look at: one counting down, or one held part way through. */
private val RestTimerState.isLive: Boolean
    get() = this is RestTimerState.Running || this is RestTimerState.Paused

private fun Throwable.toEntryError(): SetEntryError? =
    (this as? SessionError.SetRejected)?.let { SetEntryError.Refused(it.reason) }

/** The entry as the draft's set, or nothing at all when nothing has been typed. */
private fun SetEntry.toActiveSets(
    unitSystem: UnitSystem,
    units: EntryUnits,
): List<ActiveSet> {
    val weightValue = weightIn(unitSystem)
    val repsValue = reps.takeIf { it.isNotBlank() }?.trim()?.toIntOrNull()
    val durationValue = duration.takeIf { it.isNotBlank() }?.let { parseClockSeconds(it, units.bareClockNumber) }
    val distanceValue = distanceIn(units.distanceUnit)
    val note = notes?.trim()?.ifEmpty { null }

    if (listOfNotNull(weightValue, repsValue, durationValue, distanceValue, rpe, note).isEmpty()) return emptyList()

    return listOf(
        ActiveSet(
            reps = repsValue,
            weight = weightValue,
            duration = durationValue,
            distance = distanceValue,
            rpe = rpe,
            setType = setType,
            isCompleted = false,
            notes = note,
        ),
    )
}

/**
 * A stored set as the fields it is drawn in. The weight goes back into the unit it will be typed in — what is on disk
 * is milligrams, and a lifter on pounds must not find `79.4` where they logged 175 lb.
 */
private fun WorkoutSet.toEntry(unitSystem: UnitSystem): SetEntry =
    SetEntry(
        reps = reps?.toString().orEmpty(),
        duration = duration?.let(::formatClockValue).orEmpty(),
        rpe = rpe,
        setType = setType,
        steps = steps?.toString().orEmpty(),
    ).showing(weight, distance, elevationGain, unitSystem)

/** Whether this correction says the same thing as the set it was read from. */
private fun ActiveSet.matches(stored: WorkoutSet): Boolean =
    weight == stored.weight &&
        reps == stored.reps &&
        duration == stored.duration &&
        distance == stored.distance &&
        elevationGain == stored.elevationGain &&
        steps == stored.steps &&
        rpe == stored.rpe &&
        setType == stored.setType

/** The same eight dimensions, against a correction. */
private fun ActiveSet.matches(other: ActiveSet): Boolean =
    weight == other.weight &&
        reps == other.reps &&
        duration == other.duration &&
        distance == other.distance &&
        elevationGain == other.elevationGain &&
        steps == other.steps &&
        rpe == other.rpe &&
        setType == other.setType

/** [milligrams] as a weight field in [unitSystem] shows it. */
private fun shownWeight(
    milligrams: Long,
    unitSystem: UnitSystem,
): ShownFigure = ShownFigure(milligrams, formatWeightValue(milligrams, unitSystem))

/** [centimetres] as a distance field in [unit] shows it. */
private fun shownDistance(
    centimetres: Long,
    unit: DistanceUnit,
): ShownFigure = ShownFigure(centimetres, formatDistanceEntry(centimetres, unit))

/** [centimetres] as a climb field in [unitSystem] shows it. */
private fun shownElevation(
    centimetres: Long,
    unitSystem: UnitSystem,
): ShownFigure = ShownFigure(centimetres, formatElevationValue(centimetres, unitSystem))

/** The figure [text] says: the shown one while the text is untouched, and what [parse] reads otherwise. */
private inline fun ShownFigure?.readFrom(
    text: String,
    parse: (String) -> Long?,
): Long? = editedFigure(text, this, ShownFigure::text) { parse(it)?.let { value -> ShownFigure(value, it) } }?.value

/** The weight field in milligrams, typed in [unitSystem]. */
internal fun SetEntry.weightIn(unitSystem: UnitSystem): Long? =
    shownWeight.readFrom(weight) { parseWeightMilligrams(it, unitSystem) }

/** The distance field in centimetres, typed in [unit]. */
internal fun SetEntry.distanceIn(unit: DistanceUnit): Long? =
    shownDistance.readFrom(distance) { parseDistanceCentimetres(it, unit) }

/** The climb field in centimetres, typed in [unitSystem]. */
internal fun SetEntry.elevationIn(unitSystem: UnitSystem): Long? =
    shownElevation.readFrom(elevation) { parseElevationCentimetres(it, unitSystem) }

/**
 * The entry with its weight, distance and climb read in [from] and written in [to]. Text that is no figure is kept.
 *
 * Proof: `figures/unit-switch-keeps-the-figure`.
 */
internal fun SetEntry.inUnits(
    from: UnitSystem,
    to: UnitSystem,
): SetEntry {
    val newWeight = weightIn(from)?.let { shownWeight(it, to) }
    val newDistance = distanceIn(from.distanceEntryUnit)?.let { shownDistance(it, to.distanceEntryUnit) }
    val newElevation = elevationIn(from)?.let { shownElevation(it, to) }
    return copy(
        weight = newWeight?.text ?: weight,
        distance = newDistance?.text ?: distance,
        elevation = newElevation?.text ?: elevation,
        shownWeight = newWeight,
        shownDistance = newDistance,
        shownElevation = newElevation,
    )
}

/** A restored half-typed set as the fields it was typed into. */
private fun ActiveSet.toEntry(unitSystem: UnitSystem): SetEntry =
    SetEntry(
        reps = reps?.toString().orEmpty(),
        duration = duration?.let(::formatClockValue).orEmpty(),
        rpe = rpe,
        setType = setType,
        notes = notes,
        steps = steps?.toString().orEmpty(),
    ).showing(weight, distance, elevationGain, unitSystem)

/** The entry with its weight, distance and climb filled in, in [unitSystem]. A null figure leaves a blank field. */
private fun SetEntry.showing(
    milligrams: Long?,
    centimetres: Long?,
    climb: Long?,
    unitSystem: UnitSystem,
): SetEntry {
    val newWeight = milligrams?.let { shownWeight(it, unitSystem) }
    val newDistance = centimetres?.let { shownDistance(it, unitSystem.distanceEntryUnit) }
    val newElevation = climb?.let { shownElevation(it, unitSystem) }
    return copy(
        weight = newWeight?.text.orEmpty(),
        distance = newDistance?.text.orEmpty(),
        elevation = newElevation?.text.orEmpty(),
        shownWeight = newWeight,
        shownDistance = newDistance,
        shownElevation = newElevation,
    )
}

/** A set from an earlier session as the reference the `PREV` column draws. */
private fun WorkoutSet.toPreviousSet(): PreviousSet =
    PreviousSet(weight = weight, reps = reps, duration = duration, distance = distance)

/** The set a rest follows, as what the next one is expected to be. */
private fun WorkoutSet.toRestTarget(): RestTarget =
    RestTarget(weight = weight, reps = reps, duration = duration, distance = distance)

/** A stored set as the draft's own. */
private fun WorkoutSet.toActiveSet(): ActiveSet =
    ActiveSet(
        id = id,
        reps = reps,
        weight = weight,
        duration = duration,
        distance = distance,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        elevationGain = elevationGain,
        steps = steps,
        restAfter = restAfter,
        rpe = rpe,
        setType = setType,
        isCompleted = isCompleted,
        completedAt = completedAt.takeIf { isCompleted },
        notes = notes,
    )
