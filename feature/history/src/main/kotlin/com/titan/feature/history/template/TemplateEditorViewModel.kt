package com.titan.feature.history.template

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.TemplateDraft
import com.titan.core.domain.model.TemplateDraftExercise
import com.titan.core.domain.model.TemplateDraftSet
import com.titan.core.domain.model.TemplateError
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.template.TemplateDuration
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.UpdateTemplateUseCase
import com.titan.core.domain.validation.SetValidator
import com.titan.core.ui.component.supersetGroupNames
import com.titan.core.ui.component.supersetLabels
import com.titan.core.ui.format.BareClockNumber
import com.titan.core.ui.format.DistanceUnit
import com.titan.core.ui.format.EntryUnits
import com.titan.core.ui.format.bareClockNumber
import com.titan.core.ui.format.distanceEntryUnit
import com.titan.core.ui.format.editedFigure
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatDistanceEntry
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.parseClockSeconds
import com.titan.core.ui.format.parseDistanceCentimetres
import com.titan.core.ui.format.parseWeightMilligrams
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.history.navigation.NEW_TEMPLATE
import com.titan.feature.history.navigation.TemplateEditorDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** One template, opened to be changed — or built from nothing: its name, what it trains, and the plan itself. */
@HiltViewModel
class TemplateEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val templateRepository: TemplateRepository,
    private val exerciseRepository: ExerciseRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val createTemplate: CreateTemplateUseCase,
    private val updateTemplate: UpdateTemplateUseCase,
    private val templateDrafts: TemplateDraftRepository,
) : ViewModel() {

    private val templateId: Long = savedStateHandle.toRoute<TemplateEditorDestination>().templateId

    /** Whether this editor is building a template. */
    private val isNew: Boolean = templateId == NEW_TEMPLATE

    private val editorState = MutableStateFlow(EditorState())

    /**
     * The part of the screen that is not the plan: the naming dialog, the discard confirmation, and the picker request
     * still waiting on an answer.
     */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) {
        ScreenState(naming = TemplateNamingDraft(name = "", category = null).takeIf { isNew })
    }

    /** The unit every weight on this screen is read and typed in, and the rest the estimate prices every exercise at. */
    private var unitSystem: UnitSystem = UnitSystem.METRIC
    private var defaultRest: Duration = Duration.ZERO

    /** The key the next exercise added in this session takes. */
    private var nextKey: Long = NEW_ROW_FIRST_KEY

    /** The key the next planned set takes. */
    private var nextSetKey: Long = 1

    /** Whether the draft in the slot is this editor's. */
    private var ownsStoredDraft: Boolean = false

    /** The picker request this screen is still waiting on, or null when it is not waiting on one. */
    private val pickRequest: PickRequest? get() = screenState.value.pick

    val uiState: StateFlow<TemplateEditorUiState> = combine(editorState, screenState, ::build)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = build(EditorState(), screenState.value),
        )

    init {
        viewModelScope.launch {
            load()
            mirrorDraft()
        }
    }

    /** Read the template, its plan and the catalogue, and seed the draft from them. */
    private suspend fun load() {
        val preferences = userPreferencesRepository.observe().first()
        unitSystem = preferences.unitSystem
        defaultRest = preferences.defaultRestDuration

        val restored = restoredDraft()

        if (isNew) {
            loadNew(restored)
            return
        }

        val template = templateRepository.getById(templateId).first()
        if (template == null) {
            editorState.update { it.copy(isLoading = false, isMissing = true) }
            return
        }

        val exercises = templateRepository.getExercises(templateId).first().sortedBy { it.position }
        val catalogue = exerciseRepository.getAll().first().associateBy(Exercise::id)

        val seed = TemplateDraft(
            templateId = templateId,
            name = template.name,
            category = template.category,
            icon = template.icon,
            unitSystem = unitSystem,
            exercises = exercises.map { exercise ->
                TemplateDraftExercise(
                    key = exercise.id,
                    exerciseId = exercise.exerciseId,
                    sets = exercise.sets.map { planned ->
                        val shownWeight = planned.weight?.let { formatWeightValue(it, unitSystem) }
                        val shownDistance = planned.distance
                            ?.let { formatDistanceEntry(it, unitSystem.distanceEntryUnit) }
                        TemplateDraftSet(
                            key = nextSetKey++,
                            setType = planned.setType,
                            weight = shownWeight.orEmpty(),
                            reps = planned.reps?.toString().orEmpty(),
                            duration = planned.duration?.let(::formatClockValue).orEmpty(),
                            distance = shownDistance.orEmpty(),
                            storedWeight = planned.weight,
                            storedDistance = planned.distance,
                            shownWeight = shownWeight,
                            shownDistance = shownDistance,
                        )
                    },
                    supersetGroup = exercise.supersetGroup,
                    notes = exercise.notes,
                )
            },
        )

        windSetKeysPast(restored)

        editorState.update {
            it.copy(
                draft = restored?.withStoredFiguresOf(seed) ?: seed,
                seed = seed,
                catalogue = catalogue,
                isLoading = false,
            )
        }
    }

    /** The saved draft, when there is one for this template, with [nextKey] wound past it. */
    private suspend fun restoredDraft(): TemplateDraft? {
        val restored = templateDrafts.load()?.takeIf { it.templateId == templateId } ?: return null

        unitSystem = restored.unitSystem
        nextKey = minOf(NEW_ROW_FIRST_KEY, (restored.exercises.minOfOrNull { it.key } ?: 0L) - 1)
        ownsStoredDraft = true

        return restored
    }

    /** Wind [nextSetKey] past every set key in play, once the seed has been numbered. */
    private fun windSetKeysPast(restored: TemplateDraft?) {
        val highest = restored?.exercises?.flatMap(TemplateDraftExercise::sets)?.maxOfOrNull { it.key } ?: 0L
        nextSetKey = maxOf(nextSetKey, highest + 1)
    }

    /** Open on nothing: an empty plan, no name yet, and the naming dialog already up. */
    private suspend fun loadNew(restored: TemplateDraft?) {
        val catalogue = exerciseRepository.getAll().first().associateBy(Exercise::id)
        val seed = TemplateDraft(templateId = templateId, unitSystem = unitSystem)

        windSetKeysPast(restored)

        editorState.update {
            it.copy(
                draft = restored ?: seed,
                seed = seed,
                catalogue = catalogue,
                isLoading = false,
            )
        }

        if (restored != null) {
            screenState.update { state ->
                val naming = state.naming ?: return@update state
                if (naming.name.isEmpty() && naming.category == null) {
                    state.copy(naming = naming.copy(name = restored.name, category = restored.category))
                } else {
                    state
                }
            }
        }
    }

    /** Write the draft down as it changes, and take it away once there is nothing to keep. */
    private suspend fun mirrorDraft() {
        editorState
            .map { state -> state.draft?.takeUnless { state.isSaved || it == state.seed } }
            .distinctUntilChanged()
            .collect { draft ->
                try {
                    when {
                        draft != null -> {
                            templateDrafts.save(draft)
                            ownsStoredDraft = true
                        }

                        ownsStoredDraft -> {
                            templateDrafts.clear()
                            ownsStoredDraft = false
                        }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                }
            }
    }

    fun onEvent(event: TemplateEditorEvent) {
        if (onNameEvent(event)) return
        if (onSetEvent(event)) return
        if (onPlanEvent(event)) return

        when (event) {
            TemplateEditorEvent.SaveRequested -> save()

            TemplateEditorEvent.BackRequested -> {
                val state = build(editorState.value, screenState.value)
                if (state.isDirty && !state.isSaving && !state.isSaved) {
                    screenState.update { it.copy(confirmingDiscard = true) }
                }
            }

            TemplateEditorEvent.DiscardConfirmed -> {
                screenState.update { it.copy(confirmingDiscard = false) }
                editorState.update { it.copy(isSaved = true) }
            }

            TemplateEditorEvent.DiscardDismissed ->
                screenState.update { it.copy(confirmingDiscard = false) }

            TemplateEditorEvent.MessageShown -> screenState.update { it.copy(message = null) }

            else -> Unit
        }
    }

    /**
     * The four events about one exercise's sets.
     *
     * @return whether [event] was one of them.
     */
    private fun onSetEvent(event: TemplateEditorEvent): Boolean {
        when (event) {
            is TemplateEditorEvent.SetFieldChanged -> editDraft { draft ->
                draft.mapSet(event.exerciseKey, event.setKey) { it.withField(event.field, event.text) }
            }

            is TemplateEditorEvent.SetTypeChanged -> editDraft { draft ->
                draft.mapSet(event.exerciseKey, event.setKey) { it.copy(setType = event.setType) }
            }

            is TemplateEditorEvent.SetAdded -> {
                val key = nextSetKey++
                editDraft { draft -> draft.mapRow(event.exerciseKey) { it.withSetAdded(key) } }
            }

            is TemplateEditorEvent.SetRemoved -> editDraft { draft ->
                draft.mapRow(event.exerciseKey) { row ->
                    row.copy(sets = row.sets.filterNot { it.key == event.setKey })
                }
            }

            else -> return false
        }
        return true
    }

    /**
     * The seven events that change which exercises the plan holds, and in what order.
     *
     * @return whether [event] was one of them.
     */
    private fun onPlanEvent(event: TemplateEditorEvent): Boolean {
        when (event) {
            is TemplateEditorEvent.ExerciseRemoved -> editDraft { draft ->
                draft.copy(exercises = draft.exercises.filterNot { it.key == event.key }).normalized()
            }

            is TemplateEditorEvent.ExercisesReordered -> editDraft { draft -> draft.reorder(event.order) }

            is TemplateEditorEvent.SupersetLinked -> editDraft { draft -> draft.regroup(event.key, link = true) }

            is TemplateEditorEvent.SupersetUnlinked -> editDraft { draft -> draft.regroup(event.key, link = false) }

            is TemplateEditorEvent.ExerciseSwapRequested ->
                screenState.update { it.copy(pick = PickRequest.Swap(event.key), isPickingExercises = true) }

            TemplateEditorEvent.ExercisesPickRequested ->
                screenState.update { it.copy(pick = PickRequest.Add, isPickingExercises = true) }

            TemplateEditorEvent.ExercisesPickClosed ->
                screenState.update { it.copy(isPickingExercises = false) }

            is TemplateEditorEvent.ExercisesPicked ->
                when (val request = pickRequest) {
                    null -> screenState.update { it.copy(message = TemplateEditorMessage.EDITOR_RESTARTED) }

                    PickRequest.Add -> {
                        screenState.update { it.copy(pick = null) }
                        addExercises(event.exerciseIds)
                    }

                    is PickRequest.Swap -> {
                        screenState.update { it.copy(pick = null) }
                        swapExercise(request.key, event.exerciseIds.firstOrNull())
                    }
                }

            else -> return false
        }
        return true
    }

    /**
     * The five events that only concern what the template is called, handled together.
     *
     * @return whether [event] was one of them.
     */
    private fun onNameEvent(event: TemplateEditorEvent): Boolean {
        when (event) {
            TemplateEditorEvent.NameEditRequested -> {
                val editor = editorState.value
                val draft = editor.draft
                if (draft != null && !editor.isSaving && !editor.isSaved) {
                    screenState.update {
                        it.copy(naming = TemplateNamingDraft(name = draft.name, category = draft.category))
                    }
                }
            }

            is TemplateEditorEvent.NameChanged -> editNaming {
                it.copy(name = event.text, nameTaken = false)
            }

            is TemplateEditorEvent.CategoryChanged -> editNaming { it.copy(category = event.category) }

            TemplateEditorEvent.NameConfirmed -> {
                val naming = screenState.value.naming ?: return true
                editDraft { it.copy(name = naming.name, category = naming.category) }
                if (!editorState.value.isSaving) screenState.update { it.copy(naming = null) }
            }

            TemplateEditorEvent.NameEditCancelled -> screenState.update { it.copy(naming = null) }

            else -> return false
        }
        return true
    }

    private fun editNaming(change: (TemplateNamingDraft) -> TemplateNamingDraft) {
        screenState.update { state ->
            val naming = state.naming ?: return@update state
            state.copy(naming = change(naming))
        }
    }

    /** Apply an edit to the plan, ignored while a write is out or before the read has landed. */
    private fun editDraft(change: (TemplateDraft) -> TemplateDraft) {
        editorState.update { state ->
            val draft = state.draft ?: return@update state
            if (state.isSaving) return@update state
            state.copy(draft = change(draft))
        }
    }

    /** Append what the picker came back with, in the order it was picked. */
    private fun addExercises(exerciseIds: List<Long>) {
        if (exerciseIds.isEmpty()) return

        viewModelScope.launch {
            val catalogue = exerciseRepository.getAll().first().associateBy(Exercise::id)
            val known = exerciseIds.filter { it in catalogue }
            val added = known.map { exerciseId ->
                TemplateDraftExercise(
                    key = nextKey--,
                    exerciseId = exerciseId,
                    sets = listOf(TemplateDraftSet(key = nextSetKey++)),
                )
            }

            editorState.update { state ->
                val draft = state.draft ?: return@update state
                if (state.isSaving) return@update state

                state.copy(
                    draft = if (added.isEmpty()) draft else draft.copy(exercises = draft.exercises + added),
                    catalogue = catalogue,
                )
            }

            if (known.size < exerciseIds.size) {
                screenState.update { it.copy(message = TemplateEditorMessage.EXERCISES_UNAVAILABLE) }
            }
        }
    }

    /**
     * Put a different movement in one slot of the plan, leaving everything else about it alone.
     *
     * @param key the slot, by [TemplateDraftExercise.key].
     * @param exerciseId what to put in it, or null for a picker that came back with nothing.
     */
    private fun swapExercise(
        key: Long,
        exerciseId: Long?,
    ) {
        if (exerciseId == null) return

        viewModelScope.launch {
            val catalogue = exerciseRepository.getAll().first().associateBy(Exercise::id)
            val known = exerciseId in catalogue

            editorState.update { state ->
                val draft = state.draft ?: return@update state
                if (state.isSaving) return@update state

                state.copy(
                    draft = if (known) {
                        draft.mapRow(key) { row ->
                            row.swappedTo(
                                exerciseId = exerciseId,
                                from = catalogue[row.exerciseId]?.type.bareClockNumber,
                                to = catalogue[exerciseId]?.type.bareClockNumber,
                            )
                        }
                    } else {
                        draft
                    },
                    catalogue = catalogue,
                )
            }

            if (!known) screenState.update { it.copy(message = TemplateEditorMessage.EXERCISE_UNAVAILABLE) }
        }
    }

    /** Writes the whole template, leaving the page up and inert while the write is in flight. */
    private fun save() {
        val state = editorState.value
        val draft = state.draft ?: return
        if (!build(state, screenState.value).canSave) return
        editorState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val outcome = try {
                write(draft)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                editorState.update { it.copy(isSaving = false) }
                screenState.update { it.copy(message = TemplateEditorMessage.SAVE_FAILED) }
                return@launch
            }

            outcome
                .onSuccess { editorState.update { it.copy(isSaving = false, isSaved = true) } }
                .onFailure { failure -> reportSaveFailure(failure, draft) }
        }
    }

    /** The write itself: an insert for a template that does not exist yet, a rewrite otherwise. */
    private suspend fun write(draft: TemplateDraft): Result<WorkoutTemplate> =
        if (isNew) {
            createTemplate(
                name = draft.name,
                exercises = draft.toDrafts(unitSystem, editorState.value.catalogue),
                category = draft.category,
                icon = draft.icon,
            )
        } else {
            updateTemplate(
                templateId = templateId,
                name = draft.name,
                exercises = draft.toDrafts(unitSystem, editorState.value.catalogue),
                category = draft.category,
                icon = draft.icon,
            )
        }

    /** How a refused save is drawn. */
    private fun reportSaveFailure(
        failure: Throwable,
        draft: TemplateDraft,
    ) {
        editorState.update { it.copy(isSaving = false, isMissing = failure is TemplateError.NotFound) }

        when (failure) {
            is TemplateError.DuplicateName -> screenState.update {
                it.copy(
                    naming = TemplateNamingDraft(
                        name = draft.name,
                        category = draft.category,
                        nameTaken = true,
                    ),
                )
            }

            is TemplateError.NotFound -> Unit

            else -> screenState.update { it.copy(message = TemplateEditorMessage.SAVE_FAILED) }
        }
    }

    /** The draft's [TemplateDuration] estimate, priced against the user's default rest. */
    private fun estimate(
        draft: TemplateDraft,
        catalogue: Map<Long, Exercise>,
    ): Duration =
        TemplateDuration.estimate(
            exercises = draft.toDrafts(unitSystem, catalogue),
            defaultRest = defaultRest,
            catalogue = catalogue,
        )

    /** Assemble the screen from the draft, resolving names and re-deriving everything derived. */
    private fun build(
        state: EditorState,
        screen: ScreenState,
    ): TemplateEditorUiState {
        val draft = state.draft
            ?: return TemplateEditorUiState(
                isNew = isNew,
                isLoading = state.isLoading,
                isMissing = state.isMissing,
                naming = screen.naming,
                message = screen.message,
            )

        val grouping = draft.exercises.map(TemplateDraftExercise::supersetGroup)
        val labels = supersetLabels(grouping)
        val groupNames = supersetGroupNames(grouping)

        return TemplateEditorUiState(
            name = draft.name,
            category = draft.category,
            exercises = draft.exercises.mapIndexed { index, row ->
                val exercise = state.catalogue[row.exerciseId]
                val units = EntryUnits.of(exercise, unitSystem)
                TemplateExerciseRow(
                    key = row.key,
                    exerciseId = row.exerciseId,
                    exercise = exercise,
                    sets = row.sets.map { set ->
                        TemplateSetRow(
                            key = set.key,
                            setType = set.setType,
                            weight = set.weight,
                            reps = set.reps,
                            duration = set.duration,
                            distance = set.distance,
                            errors = set.errors(unitSystem, units),
                        )
                    },
                    supersetGroup = row.supersetGroup,
                    supersetLabel = labels[index],
                    supersetGroupName = groupNames[index],
                    isLinkedToNext = row.supersetGroup != null &&
                        grouping.getOrNull(index + 1) == row.supersetGroup,
                )
            },
            estimatedDuration = estimate(draft, state.catalogue),
            unitSystem = unitSystem,
            naming = screen.naming,
            isNew = isNew,
            isLoading = false,
            isMissing = state.isMissing,
            isSaving = state.isSaving,
            isDirty = draft != state.seed,
            isPickingExercises = screen.isPickingExercises,
            confirmingDiscard = screen.confirmingDiscard,
            isSaved = state.isSaved,
            message = screen.message,
        )
    }

    private companion object {

        /** Where the keys of exercises added in this session start, counting down. */
        const val NEW_ROW_FIRST_KEY = -1L

        /** How long the state stays subscribed after the screen leaves, in milliseconds. */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}

/**
 * Everything this ViewModel holds. What that buys is that every edit is one atomic update.
 *
 * @param seed the draft as it was read.
 */
private data class EditorState(
    val draft: TemplateDraft? = null,
    val seed: TemplateDraft? = null,
    val catalogue: Map<Long, Exercise> = emptyMap(),
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
)

/**
 * Where the user is on the screen.
 *
 * @param naming the name-and-category dialog's contents, or null when it is closed.
 * @param isPickingExercises the picker is drawn over this screen.
 * @param pick the picker request still waiting on an answer.
 * @param message a one-shot to show and forget.
 */
@Serializable
private data class ScreenState(
    val naming: TemplateNamingDraft? = null,
    val isPickingExercises: Boolean = false,
    val pick: PickRequest? = null,
    @Transient
    val message: TemplateEditorMessage? = null,
    val confirmingDiscard: Boolean = false,
)

/** What the exercise picker was opened to answer. */
@Serializable
private sealed interface PickRequest {

    /** Append what comes back to the end of the plan. */
    @Serializable
    data object Add : PickRequest

    /** Put the first thing that comes back into the slot [key] names, and change nothing else. */
    @Serializable
    data class Swap(val key: Long) : PickRequest
}

/** The set with one of its figures replaced. */
private fun TemplateDraftSet.withField(
    field: TemplateSetField,
    text: String,
): TemplateDraftSet =
    when (field) {
        TemplateSetField.WEIGHT -> copy(weight = text)
        TemplateSetField.REPS -> copy(reps = text)
        TemplateSetField.DURATION -> copy(duration = text)
        TemplateSetField.DISTANCE -> copy(distance = text)
    }

/** The line with another set on the end of it, copied from the one it follows. */
private fun TemplateDraftExercise.withSetAdded(key: Long): TemplateDraftExercise {
    if (sets.size >= MAX_SETS_PER_EXERCISE) return this
    val copied = sets.lastOrNull()?.copy(key = key) ?: TemplateDraftSet(key = key)
    return copy(sets = sets + copied)
}

/**
 * The weight box in milligrams: the stored weight while the box is untouched, null when it is blank or not a weight.
 *
 * Proof: `figures/untouched-figure-is-kept`.
 */
private fun TemplateDraftSet.plannedWeight(unitSystem: UnitSystem): Long? =
    editedFigure(weight, storedWeight, { shownWeight ?: formatWeightValue(it, unitSystem) }) {
        parseWeightMilligrams(it, unitSystem)
    }

/**
 * The distance box in centimetres, on the terms of [plannedWeight].
 *
 * Proof: `figures/untouched-figure-is-kept`.
 */
private fun TemplateDraftSet.plannedDistance(unit: DistanceUnit): Long? =
    editedFigure(distance, storedDistance, { shownDistance ?: formatDistanceEntry(it, unit) }) {
        parseDistanceCentimetres(it, unit)
    }

/** Which of this set's figures cannot be stored. */
private fun TemplateDraftSet.errors(
    unitSystem: UnitSystem,
    units: EntryUnits,
): Set<TemplateSetField> =
    buildSet {
        if (!reps.isValidCount(REP_COUNT_RANGE)) add(TemplateSetField.REPS)

        if (weight.isNotBlank()) {
            val milligrams = plannedWeight(unitSystem)
            if (milligrams == null || milligrams !in SetValidator.WEIGHT_MIN_MG..SetValidator.WEIGHT_MAX_MG) {
                add(TemplateSetField.WEIGHT)
            }
        }

        if (duration.isNotBlank()) {
            val seconds = parseClockSeconds(duration, units.bareClockNumber)
            if (seconds == null || seconds !in SetValidator.DURATION_MIN_SECONDS..SetValidator.DURATION_MAX_SECONDS) {
                add(TemplateSetField.DURATION)
            }
        }

        if (distance.isNotBlank()) {
            val centimetres = plannedDistance(units.distanceUnit)
            if (centimetres == null || centimetres !in SetValidator.DISTANCE_MIN_CM..SetValidator.DISTANCE_MAX_CM) {
                add(TemplateSetField.DISTANCE)
            }
        }
    }

/** Whether this field holds nothing at all, or a whole number inside [range]. */
private fun String.isValidCount(range: LongRange): Boolean = isBlank() || toLongOrNull()?.let { it in range } == true

/** [SetValidator]'s own bounds on a logged set's reps, as the range this field is held to. */
private val REP_COUNT_RANGE = SetValidator.REPS_MIN.toLong()..SetValidator.REPS_MAX.toLong()

/** The plan as the drafts a write takes, with every figure parsed and the blanks left null. */
private fun TemplateDraft.toDrafts(
    unitSystem: UnitSystem,
    catalogue: Map<Long, Exercise>,
): List<TemplateExerciseDraft> =
    exercises.map { row ->
        val units = EntryUnits.of(catalogue[row.exerciseId], unitSystem)
        TemplateExerciseDraft(
            exerciseId = row.exerciseId,
            sets = row.sets.map { set ->
                PlannedSet(
                    setType = set.setType,
                    reps = set.reps.toIntOrNull(),
                    weight = set.plannedWeight(unitSystem),
                    duration = set.duration.takeIf { it.isNotBlank() }
                        ?.let { parseClockSeconds(it, units.bareClockNumber) },
                    distance = set.plannedDistance(units.distanceUnit),
                )
            },
            notes = row.notes,
            supersetGroup = row.supersetGroup,
        )
    }

/**
 * The row with its movement replaced by [exerciseId], each set's time re-expressed from what a bare number counted on
 * the old movement ([from]) to the full clock form.
 */
private fun TemplateDraftExercise.swappedTo(
    exerciseId: Long,
    from: BareClockNumber,
    to: BareClockNumber,
): TemplateDraftExercise =
    copy(
        exerciseId = exerciseId,
        sets = if (from == to) {
            sets
        } else {
            sets.map { set ->
                set.copy(
                    duration = parseClockSeconds(set.duration, from)
                        ?.let(::formatClockValue)
                        ?: set.duration,
                )
            }
        },
    )

/** The draft with one row replaced. A key the plan no longer holds is a no-op. */
private fun TemplateDraft.mapRow(
    key: Long,
    change: (TemplateDraftExercise) -> TemplateDraftExercise,
): TemplateDraft = copy(exercises = exercises.map { if (it.key == key) change(it) else it })

/** The draft with one set of one row replaced. A key either list no longer holds is a no-op. */
private fun TemplateDraft.mapSet(
    exerciseKey: Long,
    setKey: Long,
    change: (TemplateDraftSet) -> TemplateDraftSet,
): TemplateDraft =
    mapRow(exerciseKey) { row ->
        row.copy(sets = row.sets.map { if (it.key == setKey) change(it) else it })
    }

/** The draft with the stored figures and shown texts its sets lack taken from the same sets of [seed]. */
private fun TemplateDraft.withStoredFiguresOf(seed: TemplateDraft): TemplateDraft {
    val seeded = seed.exercises.associate { row -> row.key to row.sets.associateBy(TemplateDraftSet::key) }
    return copy(
        exercises = exercises.map { row ->
            row.copy(
                sets = row.sets.map { set ->
                    val source = seeded[row.key]?.get(set.key)
                    set.copy(
                        storedWeight = set.storedWeight ?: source?.storedWeight,
                        storedDistance = set.storedDistance ?: source?.storedDistance,
                        shownWeight = set.shownWeight ?: source?.shownWeight,
                        shownDistance = set.shownDistance ?: source?.shownDistance,
                    )
                },
            )
        },
    )
}

/** The draft with its grouping in canonical form. */
private fun TemplateDraft.normalized(): TemplateDraft =
    withGrouping(Supersets.normalize(exercises.map(TemplateDraftExercise::supersetGroup)))

/** The draft rearranged into [order], with the grouping torn at whatever the move pulled apart. */
private fun TemplateDraft.reorder(order: List<Long>): TemplateDraft {
    val byKey = exercises.associateBy(TemplateDraftExercise::key)
    val moved = order.mapNotNull(byKey::get)
    val untouched = exercises.filterNot { it.key in order }
    val rearranged = copy(exercises = moved + untouched)
    return rearranged.withGrouping(Supersets.tear(rearranged.exercises.map(TemplateDraftExercise::supersetGroup)))
}

/** The draft with the join below the row identified by [key] made or broken. */
private fun TemplateDraft.regroup(
    key: Long,
    link: Boolean,
): TemplateDraft {
    val index = exercises.indexOfFirst { it.key == key }
    if (index < 0 || index == exercises.lastIndex) return this

    val grouping = exercises.map(TemplateDraftExercise::supersetGroup)
    val regrouped = if (link) {
        Supersets.join(grouping, index).getOrNull() ?: return this
    } else {
        Supersets.split(grouping, index)
    }
    return withGrouping(regrouped)
}

/** The draft carrying [grouping], which must be one entry per row and in the same order. */
private fun TemplateDraft.withGrouping(grouping: List<Int?>): TemplateDraft =
    copy(exercises = exercises.mapIndexed { index, row -> row.copy(supersetGroup = grouping[index]) })
