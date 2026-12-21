package com.titan.core.domain.usecase

import com.titan.core.domain.model.ConsistencyTrend
import com.titan.core.domain.model.WeeklyTraining
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.stats.TrainingWeek
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/**
 * How often the user actually trains, week by week over a period, against the period before it — the progression
 * screen's `AVG / WEEK` figure and the `+0.4 vs prev` beside it.
 */
class ConsistencyUseCase(private val progressionRepository: ProgressionRepository) {

    /**
     * The weekly training series for [period], plus the average of the equally long period before it.
     *
     * @param period any range of days, both ends inclusive; widened to whole weeks before anything is read.
     */
    operator fun invoke(period: ClosedRange<LocalDate>): Flow<ConsistencyTrend> {
        val weeks = TrainingWeek.snap(period)
        val previous = TrainingWeek.preceding(weeks)
        return combine(
            progressionRepository.getWeeklyTraining(previous.start..weeks.endInclusive),
            progressionRepository.hasTrainingHistory(),
        ) { rows, hasEverTrained -> trend(weeks, previous, rows, hasEverTrained) }
    }

    private fun trend(
        weeks: ClosedRange<LocalDate>,
        previous: ClosedRange<LocalDate>,
        rows: List<WeeklyTraining>,
        hasEverTrained: Boolean,
    ): ConsistencyTrend {
        val (current, earlier) = rows.partition { it.weekStart >= weeks.start }
        val previousAverage = if (earlier.isEmpty()) {
            null
        } else {
            earlier.sumOf(WeeklyTraining::trainingDays).toDouble() / TrainingWeek.countIn(previous)
        }
        if (current.isEmpty()) {
            return ConsistencyTrend(
                weeks = emptyList(),
                previousAveragePerWeek = previousAverage,
                hasEverTrained = hasEverTrained,
            )
        }

        val byWeek = current.associateBy(WeeklyTraining::weekStart)
        return ConsistencyTrend(
            weeks = TrainingWeek.startsIn(weeks).map { start ->
                byWeek[start] ?: WeeklyTraining(weekStart = start, trainingDays = 0, sessionCount = 0)
            },
            previousAveragePerWeek = previousAverage,
            hasEverTrained = hasEverTrained,
        )
    }
}
