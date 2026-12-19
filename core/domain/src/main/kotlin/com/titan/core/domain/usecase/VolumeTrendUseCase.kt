package com.titan.core.domain.usecase

import com.titan.core.domain.model.VolumeTrend
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.stats.TrainingWeek
import com.titan.core.domain.stats.sumOfSaturating
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** Training volume over a period, one figure per week, with the period before it to compare against. */
class VolumeTrendUseCase(private val progressionRepository: ProgressionRepository) {

    /**
     * The weekly volume series for [period], plus the total of the equally long period before it.
     *
     * @param period any range of days, both ends inclusive; it is widened to whole weeks before anything is read.
     */
    operator fun invoke(period: ClosedRange<LocalDate>): Flow<VolumeTrend> {
        val weeks = TrainingWeek.snap(period)
        val previous = TrainingWeek.preceding(weeks)
        return combine(
            progressionRepository.getWeeklyVolume(previous.start..weeks.endInclusive),
            progressionRepository.hasTrainingHistory(),
        ) { rows, hasEverTrained -> trend(weeks, rows, hasEverTrained) }
    }

    private fun trend(
        weeks: ClosedRange<LocalDate>,
        rows: List<WeeklyVolume>,
        hasEverTrained: Boolean,
    ): VolumeTrend {
        val (current, earlier) = rows.partition { it.weekStart >= weeks.start }
        val previousTotal = if (earlier.isEmpty()) null else earlier.sumOfSaturating(WeeklyVolume::totalVolume)
        if (current.isEmpty()) {
            return VolumeTrend(
                weeks = emptyList(),
                previousTotalVolume = previousTotal,
                hasEverTrained = hasEverTrained,
            )
        }

        val byWeek = current.associateBy(WeeklyVolume::weekStart)
        return VolumeTrend(
            weeks = TrainingWeek.startsIn(weeks).map { start ->
                byWeek[start] ?: WeeklyVolume(weekStart = start, totalVolume = 0L)
            },
            previousTotalVolume = previousTotal,
            hasEverTrained = hasEverTrained,
        )
    }
}
