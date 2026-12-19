package com.titan.feature.history.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.bestByType
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.history.exercise.ExerciseDraft
import com.titan.feature.history.exercise.applyTo
import com.titan.feature.history.exercise.exerciseDraftOf
import com.titan.feature.history.exercise.isDuplicateIn
import com.titan.feature.history.exercise.resolveMuscleGroups
import com.titan.feature.history.navigation.ExerciseDetailDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** One exercise's state: the row, what it trains, and the three things a user may write to it. */
@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val exerciseRepository: ExerciseRepository,
    personalRecordRepository: PersonalRecordRepository,
    sessionRepository: SessionRepository,
    nextLoad: NextLoadUseCase,
) : ViewModel() {

    private val exerciseId = savedStateHandle.toRoute<ExerciseDetailDestination>().exerciseId

    /** What the screen owns. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /** The row, boxed, or null until the read comes back. A box holding null is an exercise that does not exist. */
    private val loaded: StateFlow<Loaded?> = exerciseRepository.getById(exerciseId)
        .map(::Loaded)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    /** The two lists the edit form needs: the muscle vocabulary, and the catalogue it must not collide with. */
    private val vocabulary: StateFlow<Vocabulary> = combine(
        exerciseRepository.getMuscleGroups(),
        exerciseRepository.getAll(),
    ) { taxonomy, catalogue -> Vocabulary(taxonomy = taxonomy, catalogue = catalogue) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = Vocabulary(),
        )

    /** This exercise's bests, one per kind. */
    private val records: StateFlow<List<PersonalRecord>> =
        personalRecordRepository.getRecordsForExercise(exerciseId)
            .map { records -> records.bestByType().values.sortedBy { it.type.ordinal } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
                initialValue = emptyList(),
            )

    /** What the next set should be, or null when the engine has nothing to say. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val nextTarget: StateFlow<LoadSuggestion?> = sessionRepository.getActive()
        .map { active -> active?.id }
        .distinctUntilChanged()
        .flatMapLatest { activeSessionId -> nextLoad(exerciseId, activeSessionId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    /** The two reads about what the user has done and should do next, as one value. */
    private val performance: StateFlow<Performance> = combine(records, nextTarget) { records, target ->
        Performance(records = records, nextTarget = target)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), Performance())

    val uiState: StateFlow<ExerciseDetailUiState> = combine(
        loaded,
        exerciseRepository.getMuscleGroupLinks(exerciseId),
        vocabulary,
        performance,
        screenState,
    ) { loaded, links, vocabulary, performance, screen ->
        buildState(loaded, links, vocabulary, performance, screen)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = buildState(
            loaded = null,
            links = emptyList(),
            vocabulary = Vocabulary(),
            performance = Performance(),
            screen = screenState.value,
        ),
    )

    fun onEvent(event: ExerciseDetailEvent) {
        when (event) {
            ExerciseDetailEvent.NoteEditRequested -> openNote()

            is ExerciseDetailEvent.NoteChanged ->
                screenState.update { it.copy(noteDraft = event.text) }

            ExerciseDetailEvent.NoteEditCancelled ->
                screenState.update { it.copy(noteDraft = null, isSavingNotes = false) }

            ExerciseDetailEvent.NoteSaved -> saveNote()

            ExerciseDetailEvent.EditRequested -> openEdit()

            is ExerciseDetailEvent.EditChanged ->
                screenState.update { it.copy(editDraft = event.draft.copy(saveFailed = false)) }

            ExerciseDetailEvent.EditSubmitted -> saveEdit()

            ExerciseDetailEvent.EditDismissed -> screenState.update { it.copy(editDraft = null) }

            ExerciseDetailEvent.DeleteRequested -> screenState.update { it.copy(confirmingDelete = true) }

            ExerciseDetailEvent.DeleteConfirmed -> delete()

            ExerciseDetailEvent.DeleteDismissed ->
                screenState.update { it.copy(confirmingDelete = false) }

            ExerciseDetailEvent.MessageShown -> screenState.update { it.copy(message = null) }
        }
    }

    /** Seed the field from what is stored. */
    private fun openNote() {
        val exercise = loaded.value?.exercise ?: return
        screenState.update { it.copy(noteDraft = exercise.notes.orEmpty()) }
    }

    /** Write the note, leaving the field up and inert while the write is in flight. */
    private fun saveNote() {
        val exercise = loaded.value?.exercise ?: return
        val text = screenState.value.noteDraft ?: return
        if (screenState.value.isSavingNotes) return

        screenState.update { it.copy(isSavingNotes = true) }

        viewModelScope.launch {
            try {
                exerciseRepository.update(exercise.copy(notes = text.trim().ifEmpty { null }))
                screenState.update { it.copy(noteDraft = null, isSavingNotes = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.copy(isSavingNotes = false, message = ExerciseDetailMessage.NOTES_SAVE_FAILED)
                }
            }
        }
    }

    /** Open the form on this exercise. */
    private fun openEdit() {
        val exercise = loaded.value?.exercise?.takeIf { it.isCustom } ?: return
        val draft = exerciseDraftOf(exercise, uiState.value.muscleLinks)
        screenState.update { it.copy(editDraft = draft) }
    }

    /** Rewrite the exercise and its muscle links together. */
    private fun saveEdit() {
        val exercise = loaded.value?.exercise ?: return
        val draft = screenState.value.editDraft
            ?.let { it.copy(isDuplicateName = it.isDuplicateIn(vocabulary.value.catalogue)) }
            ?: return
        if (!draft.canSave) return

        val links = draft.resolveMuscleGroups(uiState.value.taxonomy)
        screenState.update { it.copy(editDraft = draft.copy(isSaving = true)) }

        viewModelScope.launch {
            try {
                exerciseRepository.update(draft.applyTo(exercise), links)
                screenState.update {
                    it.copy(editDraft = null, message = ExerciseDetailMessage.EXERCISE_UPDATED)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update { state ->
                    val open = state.editDraft
                    if (open == null) {
                        state.copy(message = ExerciseDetailMessage.EXERCISE_SAVE_FAILED)
                    } else {
                        state.copy(editDraft = open.copy(isSaving = false, saveFailed = true))
                    }
                }
            }
        }
    }

    /** Delete the exercise, and say so. */
    private fun delete() {
        val exercise = loaded.value?.exercise?.takeIf { it.isCustom } ?: return
        if (screenState.value.isDeleting) return

        screenState.update { it.copy(isDeleting = true) }

        viewModelScope.launch {
            try {
                exerciseRepository.delete(exercise.id)
                screenState.update { it.copy(confirmingDelete = false, isDeleted = true) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update {
                    it.copy(
                        confirmingDelete = false,
                        isDeleting = false,
                        message = ExerciseDetailMessage.DELETE_FAILED,
                    )
                }
            }
        }
    }

    /** Assemble what the screen draws. */
    private fun buildState(
        loaded: Loaded?,
        links: List<ExerciseMuscleGroupLink>,
        vocabulary: Vocabulary,
        performance: Performance,
        screen: ScreenState,
    ): ExerciseDetailUiState =
        ExerciseDetailUiState(
            exercise = loaded?.exercise,
            muscleLinks = links,
            taxonomy = vocabulary.taxonomy,
            records = performance.records,
            nextTarget = performance.nextTarget,
            notesDraft = screen.noteDraft,
            isSavingNotes = screen.isSavingNotes,
            editDraft = screen.editDraft?.let { it.copy(isDuplicateName = it.isDuplicateIn(vocabulary.catalogue)) },
            confirmingDelete = screen.confirmingDelete,
            isDeleting = screen.isDeleting,
            isDeleted = screen.isDeleted,
            isLoading = loaded == null,
            message = screen.message,
        )

    /** What the screen shows and what the store does not know about. */
    @Serializable
    private data class ScreenState(
        val noteDraft: String? = null,
        @Transient
        val isSavingNotes: Boolean = false,
        val editDraft: ExerciseDraft? = null,
        val confirmingDelete: Boolean = false,
        @Transient
        val isDeleting: Boolean = false,
        /** Saved, unlike the two flags above. */
        val isDeleted: Boolean = false,
        @Transient
        val message: ExerciseDetailMessage? = null,
    )

    /** The read, boxed so "not yet" and "no such row" are different values. */
    private data class Loaded(val exercise: Exercise?)

    /** The two catalogue-wide reads the edit form needs, as one value. */
    private data class Vocabulary(
        val taxonomy: List<MuscleGroup> = emptyList(),
        val catalogue: List<Exercise> = emptyList(),
    )

    /** What the user has done on this exercise and what they should do next, as one value. */
    private data class Performance(
        val records: List<PersonalRecord> = emptyList(),
        val nextTarget: LoadSuggestion? = null,
    )

    private companion object {
        /**
         * Long enough to survive a rotation without re-reading, short enough that a backgrounded screen is not holding
         * database observers open.
         */
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
