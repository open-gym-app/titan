package com.titan.feature.session.summary

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateError
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.stats.MuscleVolumeCalculator
import com.titan.core.domain.stats.SessionStatsCalculator
import com.titan.core.domain.stats.TimedWorkCalculator
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase
import com.titan.core.domain.usecase.RecordSessionEffortUseCase
import com.titan.core.domain.usecase.RenameSessionUseCase
import com.titan.core.ui.component.muscleContributions
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.session.SessionProgressionHandoff
import com.titan.feature.session.navigation.SessionSummaryDestination
import com.titan.feature.session.summary.component.CaloriesInput
import com.titan.feature.session.summary.component.CaloriesLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** What a session amounted to: the figures, the records, the muscles, the exercises. */
@HiltViewModel
class SessionSummaryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    exerciseRepository: ExerciseRepository,
    personalRecordRepository: PersonalRecordRepository,
    private val createTemplate: CreateTemplateUseCase,
    private val renameSession: RenameSessionUseCase,
    private val recordEffort: RecordSessionEffortUseCase,
    progressionHandoff: SessionProgressionHandoff,
    private val healthConnectSync: HealthConnectSyncScheduler,
    private val deleteSession: DeleteSessionUseCase,
    private val readFromHealthConnect: ReadSessionFromHealthConnectUseCase,
) : ViewModel() {

    private val destination: SessionSummaryDestination = savedStateHandle.toRoute()

    private val mode: SessionSummaryMode = if (destination.historical) {
        SessionSummaryMode.HISTORICAL
    } else {
        SessionSummaryMode.JUST_FINISHED
    }

    /** What this finish moved, collected once. */
    private val progression: SessionProgression? =
        if (mode == SessionSummaryMode.JUST_FINISHED) progressionHandoff.take(destination.sessionId) else null

    /** The points, the level they moved and the milestones they unlocked. */
    private val celebration: SummaryCelebration? = progression?.let(SummaryCelebration::from)

    /** Whether the short week this session revealed was paid for out of the streak-protection allowance. */
    private val streakSave: SummaryStreakSave? = progression?.let(SummaryStreakSave::from)

    /** What the user is in the middle of, which the store has no opinion about. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /**
     * Held by every write of the session row from this screen — the name, the note, the effort figures, the read of
     * Health Connect that can store a watch's calories, and the delete.
     */
    private val rowWrites = Mutex()

    /** The session itself: the row, its exercises, every set logged against it and the records those sets earned. */
    private val loaded: StateFlow<Loaded?> = combine(
        sessionRepository.getById(destination.sessionId),
        sessionRepository.getExercises(destination.sessionId),
        sessionRepository.getSetsForSession(destination.sessionId),
        personalRecordRepository.getRecordsForSession(destination.sessionId),
    ) { session, exercises, sets, records ->
        Loaded(session = session, exercises = exercises, sets = sets, records = records)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    /** The catalogue-wide reads the recap resolves its rows against. */
    private val catalogue: StateFlow<Catalogue?> = combine(
        exerciseRepository.getAll(),
        exerciseRepository.getAllMuscleGroupLinks(),
    ) { exercises, links ->
        Catalogue(
            exercises = exercises.associateBy(Exercise::id),
            muscleLinks = links,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    /** Everything the recap draws that is a function of what was read. */
    private val content: StateFlow<SessionSummaryUiState> = combine(
        loaded,
        catalogue,
    ) { loaded, catalogue ->
        buildContent(loaded, catalogue)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = SessionSummaryUiState(mode = mode),
    )

    /** The read of Health Connect under way. */
    private var healthConnectRead: Job? = null

    /** The read half, with what the user is in the middle of laid over it. */
    val uiState: StateFlow<SessionSummaryUiState> = combine(
        content,
        screenState,
    ) { content, screen -> content.withScreen(screen) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = SessionSummaryUiState(mode = mode).withScreen(screenState.value),
    )

    /** This state with what the user is in the middle of laid over it. */
    private fun SessionSummaryUiState.withScreen(screen: ScreenState): SessionSummaryUiState =
        copy(
            notesDraft = screen.noteDraft,
            isSavingNotes = screen.isSavingNotes,
            templateName = screen.templateName,
            templateCategory = screen.templateCategory,
            isSavingTemplate = screen.isSavingTemplate,
            templateNameTaken = screen.templateNameTaken,
            nameDraft = screen.nameDraft,
            isSavingName = screen.isSavingName,
            caloriesDraft = screen.caloriesDraft,
            isSavingEffort = screen.isSavingEffort,
            isConfirmingDelete = screen.isConfirmingDelete,
            isDeleting = screen.isDeleting,
            isDeleted = screen.isDeleted,
            message = screen.message,
        )

    fun onEvent(event: SessionSummaryEvent) {
        if (onNameEvent(event) || onDeleteEvent(event)) return

        when (event) {
            SessionSummaryEvent.NoteEditRequested -> openNote()

            is SessionSummaryEvent.NoteChanged ->
                screenState.update { it.copy(noteDraft = event.text) }

            SessionSummaryEvent.NoteEditCancelled ->
                screenState.update { it.copy(noteDraft = null, isSavingNotes = false) }

            SessionSummaryEvent.NoteSaved -> saveNote()

            is SessionSummaryEvent.RatingChosen -> rate(event.rating)

            SessionSummaryEvent.CaloriesEditRequested -> openCalories()

            is SessionSummaryEvent.CaloriesChanged ->
                screenState.update { it.copy(caloriesDraft = event.text) }

            SessionSummaryEvent.CaloriesEditCancelled ->
                screenState.update { it.copy(caloriesDraft = null, caloriesOpenedOn = null) }

            SessionSummaryEvent.CaloriesSaved -> saveCalories()

            SessionSummaryEvent.SaveAsTemplateRequested -> openTemplateDialog()

            is SessionSummaryEvent.TemplateNameChanged ->
                screenState.update { it.copy(templateName = event.name, templateNameTaken = false) }

            is SessionSummaryEvent.TemplateCategoryChanged ->
                screenState.update { it.copy(templateCategory = event.category) }

            SessionSummaryEvent.SaveAsTemplateDismissed ->
                if (!screenState.value.isSavingTemplate) {
                    screenState.update { it.closeTemplateDialog() }
                }

            SessionSummaryEvent.SaveAsTemplateConfirmed -> saveTemplate()

            SessionSummaryEvent.MessageShown -> screenState.update { it.copy(message = null) }

            SessionSummaryEvent.ScreenShown -> readHealthConnect()

            else -> Unit
        }
    }

    /** Reads the session's calories and heart rate from Health Connect. */
    private fun readHealthConnect() {
        if (healthConnectRead?.isActive == true) return
        healthConnectRead = viewModelScope.launch {
            rowWrites.withLock { readFromHealthConnect(destination.sessionId) }
        }
    }

    /**
     * The four events that only concern what the session is called, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onNameEvent(event: SessionSummaryEvent): Boolean {
        when (event) {
            SessionSummaryEvent.NameEditRequested -> loaded.value?.session?.let { session ->
                screenState.update { it.copy(nameDraft = session.name.orEmpty()) }
            }

            is SessionSummaryEvent.NameChanged ->
                screenState.update { it.copy(nameDraft = event.text) }

            SessionSummaryEvent.NameEditCancelled ->
                if (!screenState.value.isSavingName) {
                    screenState.update { it.copy(nameDraft = null) }
                }

            SessionSummaryEvent.NameConfirmed -> saveName()

            else -> return false
        }
        return true
    }

    /**
     * The three events of the delete, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onDeleteEvent(event: SessionSummaryEvent): Boolean {
        when (event) {
            SessionSummaryEvent.DeleteRequested -> if (loaded.value?.session != null) {
                screenState.update { it.copy(isConfirmingDelete = true) }
            }

            SessionSummaryEvent.DeleteConfirmed -> confirmDelete()

            SessionSummaryEvent.DeleteDismissed ->
                if (!screenState.value.isDeleting) {
                    screenState.update { it.copy(isConfirmingDelete = false) }
                }

            else -> return false
        }
        return true
    }

    /** Delete the session and leave. */
    private fun confirmDelete() {
        val screen = screenState.value
        if (!screen.isConfirmingDelete || screen.isDeleting) return
        screenState.update { it.copy(isDeleting = true) }

        viewModelScope.launch {
            val outcome = try {
                rowWrites.withLock { deleteSession(destination.sessionId) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                Result.failure(IllegalStateException("the delete could not read the session"))
            }
            val gone = outcome.isSuccess || outcome.exceptionOrNull() is SessionError.SessionNotFound
            screenState.update {
                it.copy(
                    isConfirmingDelete = false,
                    isDeleting = false,
                    isDeleted = gone,
                    message = if (gone) it.message else SessionSummaryMessage.DELETE_FAILED,
                )
            }
        }
    }

    /** Write the name, leaving the dialog up and inert while the write is in flight. */
    private fun saveName() {
        val draft = screenState.value.nameDraft ?: return
        if (screenState.value.isSavingName) return
        screenState.update { it.copy(isSavingName = true) }

        viewModelScope.launch {
            rowWrites.withLock { renameSession(destination.sessionId, draft) }
                .onSuccess { screenState.update { it.copy(nameDraft = null, isSavingName = false) } }
                .onFailure {
                    screenState.update {
                        it.copy(isSavingName = false, message = SessionSummaryMessage.NAME_SAVE_FAILED)
                    }
                }
        }
    }

    /** Seed the field from what is stored. */
    private fun openNote() {
        val session = loaded.value?.session ?: return
        screenState.update { it.copy(noteDraft = session.notes.orEmpty()) }
    }

    /** Write the note, leaving the field up and inert while the write is in flight. */
    private fun saveNote() {
        val session = loaded.value?.session ?: return
        val text = screenState.value.noteDraft ?: return
        if (screenState.value.isSavingNotes) return

        screenState.update { it.copy(isSavingNotes = true) }

        viewModelScope.launch {
            try {
                rowWrites.withLock {
                    sessionRepository.atomically {
                        val current = sessionRepository.getById(session.id).first() ?: session
                        sessionRepository.update(current.copy(notes = text.trim().ifEmpty { null }))
                    }
                    if (session.completedAt != null) runCatching { healthConnectSync.requestSync(session.id) }
                }
                screenState.update { it.copy(noteDraft = null, isSavingNotes = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.copy(isSavingNotes = false, message = SessionSummaryMessage.NOTES_SAVE_FAILED)
                }
            }
        }
    }

    /** Sets the rating to [star], or clears it when [star] already is the rating. */
    private fun rate(star: Int) {
        val session = loaded.value?.session ?: return
        writeEffort(calories = null, rating = star.takeUnless { it == session.rating }, keepCalories = true)
    }

    /** Opens the calories field on the figure already stored, or empty, and remembers that figure. */
    private fun openCalories() {
        val session = loaded.value?.session ?: return
        screenState.update {
            it.copy(caloriesDraft = session.calories?.toString().orEmpty(), caloriesOpenedOn = session.calories)
        }
    }

    /** Writes the typed calories, refusing — silently, the button is dead — a figure that is not one. */
    private fun saveCalories() {
        val session = loaded.value?.session ?: return
        val screen = screenState.value
        val calories = when (val input = CaloriesInput.of(screen.caloriesDraft ?: return)) {
            CaloriesInput.Empty -> null
            is CaloriesInput.Figure -> input.kilocalories
            CaloriesInput.Invalid -> return
        }
        writeEffort(
            calories = calories,
            rating = session.rating,
            closesCalories = true,
            keepCalories = calories == screen.caloriesOpenedOn,
        )
    }

    /** Writes both figures through [RecordSessionEffortUseCase]. */
    private fun writeEffort(
        calories: Int?,
        rating: Int?,
        closesCalories: Boolean = false,
        keepCalories: Boolean = false,
    ) {
        val session = loaded.value?.session ?: return
        if (screenState.value.isSavingEffort) return
        screenState.update { it.copy(isSavingEffort = true) }

        viewModelScope.launch {
            val written = rowWrites.withLock {
                recordEffort(session.id, calories = calories, rating = rating, keepCalories = keepCalories)
            }
            written.onFailure { failure ->
                if (failure is CancellationException) throw failure
                screenState.update {
                    it.copy(
                        isSavingEffort = false,
                        message = SessionSummaryMessage.EFFORT_SAVE_FAILED,
                    )
                }
                return@launch
            }
            loaded.first { read ->
                val stored = read?.session ?: return@first true
                (keepCalories || stored.calories == calories) && stored.rating == rating
            }
            screenState.update {
                it.copy(
                    isSavingEffort = false,
                    caloriesDraft = if (closesCalories) null else it.caloriesDraft,
                    caloriesOpenedOn = if (closesCalories) null else it.caloriesOpenedOn,
                )
            }
        }
    }

    /** Raise the dialog on the session's own name. */
    private fun openTemplateDialog() {
        val session = loaded.value?.session ?: return
        screenState.update {
            it.copy(
                templateName = session.name.orEmpty(),
                templateCategory = null,
                templateNameTaken = false,
            )
        }
    }

    /**
     * Write the session out as a template. The use case returns a refusal — the name, the body, the grouping — and the
     * store throws when it cannot be written at all.
     */
    private fun saveTemplate() {
        val session = loaded.value ?: return
        val name = screenState.value.templateName ?: return
        if (screenState.value.isSavingTemplate) return

        val exercises = session.templateDrafts()
        if (exercises.isEmpty()) return

        screenState.update { it.copy(isSavingTemplate = true) }

        viewModelScope.launch {
            val outcome = try {
                createTemplate(
                    name = name,
                    exercises = exercises,
                    category = screenState.value.templateCategory,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.closeTemplateDialog()
                        .copy(message = SessionSummaryMessage.TEMPLATE_SAVE_FAILED)
                }
                return@launch
            }

            outcome
                .onSuccess {
                    screenState.update {
                        it.closeTemplateDialog()
                            .copy(message = SessionSummaryMessage.TEMPLATE_SAVED)
                    }
                }
                .onFailure { failure ->
                    if (failure is TemplateError.DuplicateName) {
                        screenState.update {
                            it.copy(isSavingTemplate = false, templateNameTaken = true)
                        }
                    } else {
                        screenState.update {
                            it.closeTemplateDialog()
                                .copy(message = SessionSummaryMessage.TEMPLATE_SAVE_FAILED)
                        }
                    }
                }
        }
    }

    /** Assemble the half of the screen the reads decide. */
    private fun buildContent(
        loaded: Loaded?,
        catalogue: Catalogue?,
    ): SessionSummaryUiState {
        if (loaded == null || catalogue == null) return SessionSummaryUiState(mode = mode)

        val session = loaded.session
            ?: return SessionSummaryUiState(mode = mode, isLoading = false)

        val records = loaded.records
        val muscles = loaded.muscleBreakdown(catalogue.muscleLinks)

        return SessionSummaryUiState(
            mode = mode,
            header = SummaryHeader(
                name = session.name,
                startedAt = session.createdAt,
                finishedAt = loaded.finishedAt,
                isImported = session.isImported,
            ),
            stats = SessionStatsCalculator.calculate(
                sets = loaded.sets,
                startedAt = session.createdAt,
                endedAt = loaded.finishedAt,
            ),
            records = records.map { record ->
                SummaryRecord(
                    record = record,
                    exerciseName = catalogue.exercises[record.exerciseId]?.name,
                )
            },
            muscles = muscleContributions(
                volumeByMuscle = muscles.volumeByMuscle,
                primaryMuscleIds = muscles.primaryMuscleIds,
            ),
            primaryMuscles = muscles.primary,
            secondaryMuscles = muscles.secondary,
            exercises = loaded.breakdown(names = catalogue.exercises),
            celebration = celebration,
            streakSave = streakSave,
            notes = session.notes,
            rating = session.rating,
            calories = session.calories,
            caloriesLabel = when {
                session.isCaloriesEstimate -> CaloriesLabel.ESTIMATE
                session.isCaloriesFromHealthConnect -> CaloriesLabel.HEALTH_CONNECT
                else -> null
            },
            heartRateAvg = session.heartRateAvg,
            heartRateMax = session.heartRateMax,
            isLoading = false,
        )
    }

    private companion object {
        /**
         * Long enough to survive a rotation without re-reading the session, short enough that a backgrounded screen is
         * not holding database observers open.
         */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}

/** What the user is in the middle of. */
@Serializable
private data class ScreenState(
    val nameDraft: String? = null,
    /** Not saved across a process death. */
    @Transient
    val isSavingName: Boolean = false,
    val noteDraft: String? = null,
    @Transient
    val isSavingNotes: Boolean = false,
    val caloriesDraft: String? = null,
    /** The figure stored when the calories field was opened. */
    val caloriesOpenedOn: Int? = null,
    @Transient
    val isSavingEffort: Boolean = false,
    val templateName: String? = null,
    val templateCategory: TemplateCategory? = null,
    @Transient
    val isSavingTemplate: Boolean = false,
    val templateNameTaken: Boolean = false,
    val isConfirmingDelete: Boolean = false,
    @Transient
    val isDeleting: Boolean = false,
    /** Not saved across a process death. */
    @Transient
    val isDeleted: Boolean = false,
    /** Not saved. */
    @Transient
    val message: SessionSummaryMessage? = null,
) {

    /** The dialog gone, and everything it was holding with it. */
    fun closeTemplateDialog(): ScreenState =
        copy(
            templateName = null,
            templateCategory = null,
            isSavingTemplate = false,
            templateNameTaken = false,
        )
}

/** The two catalogue-wide reads, as one value. */
private data class Catalogue(
    val exercises: Map<Long, Exercise> = emptyMap(),
    val muscleLinks: Map<Long, List<ExerciseMuscleGroupLink>> = emptyMap(),
)

/**
 * The session as it was read: the row, its exercises, its sets and the records they set.
 *
 * @param session null until the read comes back and for an id that no longer resolves.
 */
private class Loaded(
    val session: WorkoutSession?,
    val exercises: List<SessionExercise>,
    val sets: List<WorkoutSet>,
    val records: List<PersonalRecord>,
) {

    /** When the session ended. */
    val finishedAt: Long = session?.completedAt ?: session?.lastActiveAt ?: 0L

    /** The exercises that actually contributed, in the order they were performed, each with its completed sets. */
    val performed: List<PerformedExercise> = run {
        val byExercise = sets.filter(WorkoutSet::isCompleted).groupBy(WorkoutSet::sessionExerciseId)
        exercises
            .sortedBy(SessionExercise::position)
            .mapNotNull { exercise ->
                byExercise[exercise.id]?.let { PerformedExercise(exercise, it) }
            }
    }

    /** The per-exercise rows, each with the first record its own sets set, if any. */
    fun breakdown(names: Map<Long, Exercise>): List<SummaryExerciseRow> =
        performed.map { (exercise, performedSets) ->
            val reps = performedSets.mapNotNull(WorkoutSet::reps)
            SummaryExerciseRow(
                sessionExerciseId = exercise.id,
                name = names[exercise.exerciseId]?.name,
                setCount = performedSets.size,
                lowestReps = reps.minOrNull(),
                highestReps = reps.maxOrNull(),
                topWeight = performedSets.mapNotNull(WorkoutSet::weight).maxOrNull(),
                timedSeconds = TimedWorkCalculator.totalDuration(performedSets),
                distance = TimedWorkCalculator.totalDistance(performedSets),
                record = records.firstOrNull { record -> performedSets.any { it.id == record.workoutSetId } },
            )
        }

    /** The muscle half of the recap, in one pass. */
    fun muscleBreakdown(links: Map<Long, List<ExerciseMuscleGroupLink>>): MuscleBreakdown {
        val primaryIds = performed
            .flatMap { (exercise, _) -> links[exercise.exerciseId].orEmpty() }
            .filter(ExerciseMuscleGroupLink::isPrimary)
            .mapTo(mutableSetOf()) { it.muscleGroup.id }

        val volumeByMuscle = MuscleVolumeCalculator.volumeByMuscle(
            sets = sets,
            sessionExercises = exercises,
            linksByExerciseId = links,
        )
        val (primary, secondary) = volumeByMuscle.keys.partition { it.id in primaryIds }

        return MuscleBreakdown(
            volumeByMuscle = volumeByMuscle,
            primaryMuscleIds = primaryIds,
            primary = primary,
            secondary = secondary,
        )
    }

    /** The session as the exercises of a template. */
    fun templateDrafts(): List<TemplateExerciseDraft> =
        performed.map { (exercise, performedSets) ->
            TemplateExerciseDraft(
                exerciseId = exercise.exerciseId,
                sets = performedSets.map { set ->
                    PlannedSet(
                        setType = set.setType,
                        reps = set.reps,
                        weight = set.weight,
                        duration = set.duration,
                        distance = set.distance,
                    )
                },
                supersetGroup = exercise.supersetGroup,
            )
        }
}

/** One exercise of the session and the sets it was actually performed with. */
private data class PerformedExercise(
    val exercise: SessionExercise,
    val sets: List<WorkoutSet>,
)

/** The muscle half of the recap: the bars, and the split the diagram is drawn from. */
private class MuscleBreakdown(
    val volumeByMuscle: Map<MuscleGroup, Long>,
    val primaryMuscleIds: Set<Long>,
    val primary: List<MuscleGroup>,
    val secondary: List<MuscleGroup>,
)
