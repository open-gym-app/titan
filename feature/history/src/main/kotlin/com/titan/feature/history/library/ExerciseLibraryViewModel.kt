package com.titan.feature.history.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.history.exercise.ExerciseDraft
import com.titan.feature.history.exercise.isDuplicateIn
import com.titan.feature.history.exercise.resolveMuscleGroups
import com.titan.feature.history.exercise.toExercise
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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

/** The exercise library's state: the catalogue, narrowed three ways and grouped by what each exercise trains. */
@HiltViewModel
class ExerciseLibraryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val exerciseRepository: ExerciseRepository,
    personalRecordRepository: PersonalRecordRepository,
) : ViewModel() {

    /** What the screen owns. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /** The catalogue, or null until the read comes back. */
    private val allExercises: StateFlow<List<Exercise>?> = exerciseRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), null)

    private val muscleGroups: StateFlow<List<MuscleGroup>> = exerciseRepository.getMuscleGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), emptyList())

    /** The rows the search matches. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val matches: Flow<Matches> = screenState
        .map { it.query.trim() }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            val rows = if (query.isEmpty()) {
                allExercises
            } else {
                exerciseRepository.searchByPartialName(query)
            }
            rows.map { Matches(query = query, exercises = it) }
        }

    private val catalogue: Flow<Catalogue> = combine(
        allExercises,
        exerciseRepository.getAllMuscleGroupLinks(),
        muscleGroups,
        personalRecordRepository.getHeadlineRecords(),
    ) { exercises, links, taxonomy, records ->
        Catalogue(exercises = exercises, links = links, taxonomy = taxonomy, records = records)
    }

    val uiState: StateFlow<ExerciseLibraryUiState> = combine(
        catalogue,
        matches,
        screenState,
    ) { catalogue, matches, screen ->
        buildState(catalogue, matches, screen)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = buildState(
            catalogue = Catalogue(exercises = null, links = emptyMap(), taxonomy = emptyList(), records = emptyMap()),
            matches = Matches(query = screenState.value.query.trim(), exercises = null),
            screen = screenState.value,
        ),
    )

    fun onEvent(event: ExerciseLibraryEvent) {
        when (event) {
            is ExerciseLibraryEvent.QueryChanged -> screenState.update { it.copy(query = event.query) }

            is ExerciseLibraryEvent.MuscleFilterSelected ->
                screenState.update { it.copy(muscleGroupId = event.muscleGroupId) }

            is ExerciseLibraryEvent.EquipmentFilterToggled -> toggleEquipment(event.equipment)

            ExerciseLibraryEvent.FiltersReset ->
                screenState.update { it.copy(muscleGroupId = null, equipment = emptySet()) }

            ExerciseLibraryEvent.SearchAndFiltersCleared ->
                screenState.update { it.copy(query = "", muscleGroupId = null, equipment = emptySet()) }

            is ExerciseLibraryEvent.ExerciseToggled ->
                toggleSelection(event.exerciseId, exclusive = event.exclusive)

            is ExerciseLibraryEvent.ExerciseSelected ->
                select(event.exerciseId, exclusive = event.exclusive)

            ExerciseLibraryEvent.NewExerciseRequested ->
                screenState.update { it.copy(draft = ExerciseDraft()) }

            is ExerciseLibraryEvent.NewExerciseChanged ->
                screenState.update { it.copy(draft = event.draft.withDuplicateCheck()) }

            ExerciseLibraryEvent.NewExerciseSubmitted -> saveDraft()

            ExerciseLibraryEvent.NewExerciseDismissed -> screenState.update { it.copy(draft = null) }

            ExerciseLibraryEvent.MessageShown -> screenState.update { it.copy(message = null) }
        }
    }

    private fun toggleEquipment(equipment: EquipmentType) =
        screenState.update { state ->
            val next = if (equipment in state.equipment) {
                state.equipment - equipment
            } else {
                state.equipment + equipment
            }
            state.copy(equipment = next)
        }

    /** Add or remove an exercise from the selection, keeping the order it was picked in. */
    private fun toggleSelection(
        exerciseId: Long,
        exclusive: Boolean,
    ) = screenState.update { state ->
        val next = when {
            exerciseId in state.selection -> state.selection - exerciseId
            exclusive -> listOf(exerciseId)
            else -> state.selection + exerciseId
        }
        state.copy(selection = next)
    }

    /** Add an exercise to the selection if it is not already there, keeping the picked order. */
    private fun select(
        exerciseId: Long,
        exclusive: Boolean,
    ) = screenState.update { state ->
        when {
            exerciseId in state.selection -> state
            exclusive -> state.copy(selection = listOf(exerciseId))
            else -> state.copy(selection = state.selection + exerciseId)
        }
    }

    /** Write the draft, leaving the form up and inert while the write is in flight. */
    private fun saveDraft() {
        val draft = screenState.value.draft ?: return
        if (!draft.canSave) return

        val links = draft.resolveMuscleGroups(muscleGroups.value)
        screenState.update { it.copy(draft = draft.copy(isSaving = true)) }

        viewModelScope.launch {
            try {
                exerciseRepository.insert(draft.toExercise(), links)
                screenState.update {
                    it.copy(draft = null, message = ExerciseLibraryMessage.EXERCISE_CREATED)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update { state ->
                    val open = state.draft
                    if (open == null) {
                        state.copy(message = ExerciseLibraryMessage.SAVE_FAILED)
                    } else {
                        state.copy(draft = open.copy(isSaving = false, saveFailed = true))
                    }
                }
            }
        }
    }

    /** Flag a name the catalogue already holds for the same equipment. */
    private fun ExerciseDraft.withDuplicateCheck(): ExerciseDraft =
        copy(isDuplicateName = isDuplicateIn(allExercises.value.orEmpty()), saveFailed = false)

    /** Narrow, group and count. */
    private fun buildState(
        catalogue: Catalogue,
        matches: Matches,
        screen: ScreenState,
    ): ExerciseLibraryUiState {
        val isLoading = catalogue.exercises == null ||
            matches.exercises == null ||
            matches.query != screen.query.trim()

        val visible = matches.exercises.orEmpty().filterBy(
            muscleGroupId = screen.muscleGroupId,
            equipment = screen.equipment,
            links = catalogue.links,
        )

        return ExerciseLibraryUiState(
            query = screen.query,
            muscleGroups = catalogue.taxonomy,
            selectedMuscleGroupId = screen.muscleGroupId,
            equipmentTypes = catalogue.exercises.orEmpty().equipmentVocabulary(),
            selectedEquipment = screen.equipment,
            sections = visible.groupIntoSections(catalogue.links, catalogue.records),
            catalogueSize = catalogue.exercises?.size ?: 0,
            matchCount = visible.size,
            isLoading = isLoading,
            selection = screen.selection,
            draft = screen.draft,
            message = screen.message,
        )
    }

    /** What the screen shows and what the stores do not know about. */
    @Serializable
    private data class ScreenState(
        val query: String = "",
        val muscleGroupId: Long? = null,
        val equipment: Set<EquipmentType> = emptySet(),
        val selection: List<Long> = emptyList(),
        val draft: ExerciseDraft? = null,
        @Transient
        val message: ExerciseLibraryMessage? = null,
    )

    /**
     * The four observed reads, as one value.
     *
     * @param exercises null until the catalogue read comes back.
     */
    private data class Catalogue(
        val exercises: List<Exercise>?,
        val links: Map<Long, List<ExerciseMuscleGroupLink>>,
        val taxonomy: List<MuscleGroup>,
        val records: Map<Long, PersonalRecord>,
    )

    /**
     * A search result and the query it answers.
     *
     * @param exercises null until the read behind [query] comes back.
     */
    private data class Matches(
        val query: String,
        val exercises: List<Exercise>?,
    )

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
