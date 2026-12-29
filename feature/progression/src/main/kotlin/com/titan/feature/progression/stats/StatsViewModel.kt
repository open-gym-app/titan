package com.titan.feature.progression.stats

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.ConsistencyTrend
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.model.VolumeTrend
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.stats.TrainingWeek
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ConsistencyUseCase
import com.titan.core.domain.usecase.VolumeTrendUseCase
import com.titan.core.ui.format.localDateOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** The stats hub: what the selected window added up to, and what it was spent on. */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timeframe: ProgressionTimeframe,
    private val volumeTrend: VolumeTrendUseCase,
    private val consistency: ConsistencyUseCase,
    private val progressionRepository: ProgressionRepository,
    private val personalRecordRepository: PersonalRecordRepository,
    private val clock: Clock,
) : ViewModel() {

    init {
        timeframe.restoreThrough(savedStateHandle, viewModelScope)
    }

    /** The window every read below is taken over, and the timeframe it came from. */
    private val window: Flow<Window> = combine(
        timeframe.selected,
        progressionRepository.getFirstTrainingDay(),
    ) { selected, firstTrainingDay ->
        Window(
            timeframe = selected,
            days = TrainingWeek.snap(selected.period(today(), firstTrainingDay)),
        )
    }.distinctUntilChanged()

    /** The screen: the readings, under the timeframe the user has actually chosen. */
    val uiState: StateFlow<StatsUiState> = combine(
        timeframe.selected,
        window.flatMapLatest(::readings),
    ) { selected, readings ->
        if (readings.timeframe == selected) readings else StatsUiState(timeframe = selected)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = StatsUiState(timeframe = timeframe.selected.value),
    )

    fun onEvent(event: StatsEvent) {
        when (event) {
            is StatsEvent.TimeframeSelected -> timeframe.select(event.timeframe)
        }
    }

    /** The five reads over one window, assembled. */
    private fun readings(window: Window): Flow<StatsUiState> =
        combine(
            volumeTrend(window.days),
            consistency(window.days),
            progressionRepository.getMuscleTraining(window.days),
            personalRecordRepository.getRecordTally(window.days),
            progressionRepository.getTrainingMillis(window.days),
        ) { volume, consistency, muscles, records, trainingMillis ->
            assemble(
                timeframe = window.timeframe,
                volume = volume,
                consistency = consistency,
                muscles = muscles,
                records = records,
                trainingMillis = trainingMillis,
            )
        }

    /** The state, with the empty cases resolved first. */
    @Suppress("LongParameterList")
    private fun assemble(
        timeframe: StatsTimeframe,
        volume: VolumeTrend,
        consistency: ConsistencyTrend,
        muscles: List<MuscleTraining>,
        records: RecordTally,
        trainingMillis: Long,
    ): StatsUiState {
        val emptiness = when {
            consistency.isFirstRun -> StatsEmptiness.FIRST_RUN
            consistency.isQuietPeriod -> StatsEmptiness.QUIET_PERIOD
            else -> null
        }

        return StatsUiState(
            timeframe = timeframe,
            isLoading = false,
            emptiness = emptiness,
            volume = if (emptiness != null) {
                null
            } else {
                VolumeState(
                    total = volume.totalVolume,
                    weeks = volume.weeks,
                    changeRatio = volume.volumeChangeRatio,
                )
            },
            summary = if (emptiness != null) {
                null
            } else {
                SummaryState(
                    sessions = consistency.totalSessions,
                    averagePerWeek = consistency.averagePerWeek,
                    averageChange = consistency.changePerWeek,
                    records = records,
                    trainingMillis = trainingMillis,
                )
            },
            muscles = muscles,
        )
    }

    /** The day it is, in the zone the user is training in. */
    private fun today(): LocalDate = localDateOf(clock.nowMillis())

    /** A timeframe and the whole weeks it resolved to. */
    private data class Window(
        val timeframe: StatsTimeframe,
        val days: ClosedRange<LocalDate>,
    )

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
