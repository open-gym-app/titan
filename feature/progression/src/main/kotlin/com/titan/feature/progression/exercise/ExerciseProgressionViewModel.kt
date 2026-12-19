package com.titan.feature.progression.exercise

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ExerciseProgressionUseCase
import com.titan.core.ui.format.localDateOf
import com.titan.feature.progression.navigation.ExerciseProgressionDestination
import com.titan.feature.progression.navigation.NO_EXERCISE
import com.titan.feature.progression.stats.ProgressionTimeframe
import com.titan.feature.progression.stats.StatsTimeframe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * One lift, over the window the progression screens share: its bests, its trend, and what it has been doing session by
 * session.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseProgressionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timeframe: ProgressionTimeframe,
    private val progression: ExerciseProgressionUseCase,
    private val progressionRepository: ProgressionRepository,
    private val exerciseRepository: ExerciseRepository,
    private val clock: Clock,
) : ViewModel() {

    /** The lift on screen, or null for the chooser. */
    private val selected: MutableStateFlow<Long?> = savedStateHandle.getMutableStateFlow(
        SELECTED_EXERCISE_KEY,
        savedStateHandle.toRoute<ExerciseProgressionDestination>()
            .exerciseId
            .takeIf { it != NO_EXERCISE },
    )

    init {
        timeframe.restoreThrough(savedStateHandle, viewModelScope)
    }

    /** The window every series is read over, and the timeframe it came from. */
    private val window: Flow<Window> = combine(
        timeframe.selected,
        progressionRepository.getFirstTrainingDay(),
    ) { selectedTimeframe, firstTrainingDay ->
        Window(
            timeframe = selectedTimeframe,
            days = selectedTimeframe.period(today(), firstTrainingDay),
        )
    }.distinctUntilChanged()

    /** The screen, under the lift and the window the user has actually chosen. */
    val uiState: StateFlow<ExerciseProgressionUiState> = combine(
        timeframe.selected,
        selected,
        progressionRepository.getTrainedExercises(),
        combine(selected, window, ::Selection).flatMapLatest(::readings),
    ) { selectedTimeframe, selectedExercise, choices, readings ->
        val isStale = readings.timeframe != selectedTimeframe || readings.exerciseId != selectedExercise
        if (isStale) {
            ExerciseProgressionUiState(
                timeframe = selectedTimeframe,
                choices = choices,
                isExerciseSelected = selectedExercise != null,
            )
        } else {
            ExerciseProgressionUiState(
                timeframe = selectedTimeframe,
                isLoading = false,
                exercise = readings.exercise,
                choices = choices,
                progression = readings.progression,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = ExerciseProgressionUiState(timeframe = timeframe.selected.value),
    )

    fun onEvent(event: ExerciseProgressionEvent) {
        when (event) {
            is ExerciseProgressionEvent.TimeframeSelected -> timeframe.select(event.timeframe)
            is ExerciseProgressionEvent.ExerciseSelected -> selected.value = event.exerciseId
            ExerciseProgressionEvent.ExerciseCleared -> selected.value = null
        }
    }

    /** The reads for one lift over one window, stamped with both. */
    private fun readings(selection: Selection): Flow<Readings> {
        val exerciseId = selection.exerciseId
            ?: return flowOf(Readings(timeframe = selection.window.timeframe, exerciseId = null))

        return combine(
            exerciseRepository.getById(exerciseId),
            progression(exerciseId, selection.window.days),
        ) { exercise, readings ->
            Readings(
                timeframe = selection.window.timeframe,
                exerciseId = exerciseId,
                exercise = exercise,
                progression = readings.takeIf { exercise != null },
            )
        }
    }

    /** The day it is, in the zone the user is training in. */
    private fun today(): LocalDate = localDateOf(clock.nowMillis())

    /** A timeframe and the days it resolved to. */
    private data class Window(
        val timeframe: StatsTimeframe,
        val days: ClosedRange<LocalDate>,
    )

    /** What the reads are taken for: a lift, and a window. */
    private data class Selection(
        val exerciseId: Long?,
        val window: Window,
    )

    /** What the reads came back with, stamped with what they were taken for. */
    private data class Readings(
        val timeframe: StatsTimeframe,
        val exerciseId: Long?,
        val exercise: Exercise? = null,
        val progression: ExerciseProgression? = null,
    )

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds

        /** Where the chosen lift is saved. */
        const val SELECTED_EXERCISE_KEY = "com.titan.selectedExercise"
    }
}
