package com.titan.feature.session.newsession

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionPlan
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.toSessionPlan
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.usecase.ApplyTemplateUseCase
import com.titan.core.domain.usecase.DiscardSessionUseCase
import com.titan.core.domain.usecase.GetTemplateSummariesUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import com.titan.core.domain.usecase.StartPlannedSessionUseCase
import com.titan.core.ui.component.supersetLabels
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Assembling a workout: the saved templates to choose from, and the plan being put together. */
@HiltViewModel
@Suppress("LongParameterList")
class NewSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    getTemplateSummaries: GetTemplateSummariesUseCase,
    private val applyTemplate: ApplyTemplateUseCase,
    private val startPlannedSession: StartPlannedSessionUseCase,
    private val resumeSession: ResumeSessionUseCase,
    private val discardSession: DiscardSessionUseCase,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    /** The part of this screen that outlives the process. */
    private val savedPlan = savedStateHandle.savedScreenState(viewModelScope) { SavedPlan() }

    /** What the screen owns. */
    private val screenState = MutableStateFlow(
        ScreenState(
            selectingExercises = savedPlan.value.selectingExercises,
            nameDraft = savedPlan.value.nameDraft,
        ),
    )

    init {
        val restored = savedPlan.value
        viewModelScope.launch {
            restored.session?.let { adopt(it, restored.estimatedDuration) }

            screenState.collect { state ->
                savedPlan.value = SavedPlan(
                    session = state.plan?.session,
                    estimatedDuration = state.plan?.estimatedDuration,
                    selectingExercises = state.selectingExercises,
                    nameDraft = state.nameDraft,
                )
            }
        }
    }

    /** The saved templates, or null until the read comes back. */
    private val templates: StateFlow<List<TemplateSummary>?> = getTemplateSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    val uiState: StateFlow<NewSessionUiState> = combine(
        templates,
        screenState,
    ) { templates, screen ->
        NewSessionUiState(
            templates = templates.orEmpty(),
            isLoading = templates == null,
            step = screen.step(),
            isStarting = screen.isStarting,
            openSessionId = screen.openSessionId,
            runningWorkout = screen.runningWorkout,
            nameDraft = screen.nameDraft,
            message = screen.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = NewSessionUiState(),
    )

    @Suppress("CyclomaticComplexMethod")
    fun onEvent(event: NewSessionEvent) {
        when (event) {
            NewSessionEvent.ExerciseSelectionOpened ->
                screenState.update { it.copy(selectingExercises = true) }

            NewSessionEvent.ExerciseSelectionClosed ->
                screenState.update { it.copy(selectingExercises = false) }

            is NewSessionEvent.TemplateSelected -> planFromTemplate(event.templateId)

            is NewSessionEvent.ExercisesSelected -> planFromExercises(event.exerciseIds)

            is NewSessionEvent.ExerciseRemoved -> removeExercise(event.index)

            NewSessionEvent.PlanDiscarded ->
                screenState.update { it.copy(plan = null, selectingExercises = false) }

            NewSessionEvent.NameEditRequested ->
                screenState.update { it.copy(nameDraft = it.plan?.session?.name.orEmpty()) }

            is NewSessionEvent.NameChanged ->
                screenState.update { it.copy(nameDraft = event.text) }

            NewSessionEvent.NameEditCancelled ->
                screenState.update { it.copy(nameDraft = null) }

            NewSessionEvent.NameConfirmed -> applyName()

            NewSessionEvent.SessionStartRequested -> start()

            NewSessionEvent.ResumeRequested -> screenState.update {
                it.copy(
                    isStarting = it.runningWorkout != null,
                    openSessionId = it.runningWorkout?.sessionId,
                    runningWorkout = null,
                )
            }

            NewSessionEvent.RunningSessionDiscarded -> discardRunning()

            NewSessionEvent.ResumeDismissed -> screenState.update { it.copy(runningWorkout = null) }

            NewSessionEvent.MessageShown -> screenState.update { it.copy(message = null) }
        }
    }

    /** Reads [templateId] out and moves to ready-to-start. */
    private fun planFromTemplate(templateId: Long) =
        viewModelScope.launch {
            val plan = applyTemplate(templateId).getOrElse {
                screenState.update { it.copy(message = NewSessionMessage.TEMPLATE_UNAVAILABLE) }
                return@launch
            }

            adopt(
                session = plan.toSessionPlan(),
                estimatedDuration = templates.value
                    ?.firstOrNull { it.template.id == templateId }
                    ?.estimatedDuration,
            )
        }

    /** Takes the picker's answer. */
    private fun planFromExercises(exerciseIds: List<Long>) {
        if (exerciseIds.isEmpty()) {
            screenState.update { it.copy(selectingExercises = false) }
            return
        }

        viewModelScope.launch {
            adopt(session = SessionPlan.fromExercises(exerciseIds), estimatedDuration = null)
        }
    }

    /** Resolves [session] against the catalogue and puts the screen on the review panel. */
    private suspend fun adopt(
        session: SessionPlan,
        estimatedDuration: Duration?,
    ) {
        val exercises = exerciseRepository.getAll().first().associateBy(Exercise::id)
        val known = session.exercises.filter { it.exerciseId in exercises }

        if (known.isEmpty()) {
            screenState.update {
                it.copy(selectingExercises = false, message = NewSessionMessage.EXERCISES_UNAVAILABLE)
            }
            return
        }

        val plan = Plan(
            session = session.copy(exercises = known),
            estimatedDuration = estimatedDuration,
            exercises = exercises,
            muscleGroups = exerciseRepository.getAllMuscleGroupLinks().first(),
        )
        screenState.update {
            it.copy(
                plan = plan,
                selectingExercises = false,
                message = if (known.size < session.exercises.size) {
                    NewSessionMessage.EXERCISES_UNAVAILABLE
                } else {
                    it.message
                },
            )
        }
    }

    /** Drops the exercise at [index], dissolving whatever it leaves behind. */
    private fun removeExercise(index: Int) =
        screenState.update { state ->
            val plan = state.plan ?: return@update state
            if (index !in plan.session.exercises.indices) return@update state

            val remaining = plan.session.exercises.filterIndexed { position, _ -> position != index }
            if (remaining.isEmpty()) {
                state.copy(plan = null)
            } else {
                state.copy(
                    plan = plan.copy(
                        session = plan.session.copy(exercises = remaining),
                        estimatedDuration = null,
                    ),
                )
            }
        }

    /** Records what the session will be called, on the plan and nowhere else. */
    private fun applyName() =
        screenState.update { state ->
            val plan = state.plan ?: return@update state.copy(nameDraft = null)
            state.copy(
                plan = plan.copy(session = plan.session.copy(name = state.nameDraft)),
                nameDraft = null,
            )
        }

    /** Writes the plan and reports the session it became. */
    private fun start() {
        val plan = screenState.value.plan ?: return
        if (screenState.value.isStarting) return
        screenState.update { it.copy(isStarting = true) }

        viewModelScope.launch {
            startPlannedSession(plan.session)
                .onSuccess { sessionId ->
                    screenState.update { it.copy(openSessionId = sessionId) }
                }
                .onFailure { failure ->
                    val blocking = (failure as? SessionError.SessionAlreadyActive)?.sessionId
                    val running = blocking?.let { runningWorkout(it) }

                    screenState.update {
                        it.copy(
                            isStarting = false,
                            runningWorkout = running,
                            message = NewSessionMessage.START_FAILED.takeIf { running == null },
                        )
                    }
                }
        }
    }

    /** The workout in the way, read once for the offer that is about to be drawn over it. */
    private suspend fun runningWorkout(sessionId: Long): RunningWorkout? {
        val session = sessionRepository.getById(sessionId).first() ?: return null
        return RunningWorkout(
            sessionId = sessionId,
            name = session.name,
            startedAt = session.createdAt,
            loggedSets = sessionRepository.getSetsForSession(sessionId).first().size,
        )
    }

    /** Throws the workout in the way away and starts the planned one in its place. */
    private fun discardRunning() {
        val state = screenState.value
        if (state.runningWorkout == null || state.isStarting) return
        screenState.update { it.copy(isStarting = true) }

        viewModelScope.launch {
            resumeSession()
            discardSession()
                .onSuccess {
                    screenState.update { it.copy(runningWorkout = null, isStarting = false) }
                    start()
                }
                .onFailure {
                    screenState.update {
                        it.copy(isStarting = false, message = NewSessionMessage.DISCARD_FAILED)
                    }
                }
        }
    }

    /** What the screen owns while the flow is open. */
    private data class ScreenState(
        val plan: Plan? = null,
        val selectingExercises: Boolean = false,
        val isStarting: Boolean = false,
        val openSessionId: Long? = null,
        val runningWorkout: RunningWorkout? = null,
        val nameDraft: String? = null,
        val message: NewSessionMessage? = null,
    ) {

        fun step(): NewSessionStep =
            when {
                plan != null -> plan.toStep()
                selectingExercises -> NewSessionStep.ExerciseSelection
                else -> NewSessionStep.TemplateSelection
            }
    }

    /** The plan, plus the catalogue rows needed to draw it. */
    private data class Plan(
        val session: SessionPlan,
        val estimatedDuration: Duration?,
        val exercises: Map<Long, Exercise>,
        val muscleGroups: Map<Long, List<ExerciseMuscleGroupLink>>,
    ) {

        fun toStep(): NewSessionStep.ReadyToStart {
            val grouping = Supersets.normalize(session.exercises.map(SessionExerciseDraft::supersetGroup))
            val labels = supersetLabels(grouping)

            return NewSessionStep.ReadyToStart(
                name = WorkoutSession.normalizeName(session.name),
                estimatedDuration = estimatedDuration,
                exercises = session.exercises.mapIndexed { index, draft ->
                    PlannedExerciseRow(
                        exercise = requireNotNull(exercises[draft.exerciseId]) {
                            "draft ${draft.exerciseId} has no catalogue row; adopt() should have cut it"
                        },
                        muscleGroups = muscleGroups[draft.exerciseId].orEmpty(),
                        supersetLabel = labels[index],
                    )
                },
            )
        }
    }

    /**
     * The plan as saved instance state: the decisions, without the rows used to draw them.
     *
     * @param session the plan itself, or null when the user has not built one.
     * @param estimatedDuration the template's pacing figure, which is not derivable from the plan.
     * @param selectingExercises the picker was open over this screen.
     * @param nameDraft what is in the naming dialog, or null when it is closed.
     */
    @Serializable
    private data class SavedPlan(
        val session: SessionPlan? = null,
        val estimatedDuration: Duration? = null,
        val selectingExercises: Boolean = false,
        val nameDraft: String? = null,
    )

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
