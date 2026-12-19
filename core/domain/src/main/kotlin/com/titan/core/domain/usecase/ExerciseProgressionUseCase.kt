package com.titan.core.domain.usecase

import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.ExerciseEstimate
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.bestByType
import com.titan.core.domain.pr.OneRepMaxCalculator
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.roundToLong

/** One exercise's progression: what it has been doing over a window, and what its bests are. */
class ExerciseProgressionUseCase(
    private val progressionRepository: ProgressionRepository,
    private val personalRecordRepository: PersonalRecordRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {

    /**
     * [exerciseId]'s progression over [period].
     *
     * @param period any range of days, both ends inclusive.
     */
    operator fun invoke(
        exerciseId: Long,
        period: ClosedRange<LocalDate>,
    ): Flow<ExerciseProgression> =
        combine(
            progressionRepository.getExerciseAttempts(exerciseId, period),
            progressionRepository.countExerciseSets(exerciseId),
            personalRecordRepository.getRecordsForExercise(exerciseId),
            userPreferencesRepository.observe()
                .map { preferences -> preferences.oneRepMaxFormula }
                .distinctUntilChanged(),
        ) { attempts, totalSets, records, formula ->
            val best = records.bestByType()
            ExerciseProgression(
                attempts = attempts,
                estimates = estimates(attempts, formula),
                records = best,
                newRecords = newRecords(best, attempts.lastOrNull()),
                totalSets = totalSets,
            )
        }

    /** The kinds that were broken in [latest]. */
    private fun newRecords(
        best: Map<PrType, PersonalRecord>,
        latest: ExerciseAttempt?,
    ): Set<PrType> {
        latest ?: return emptySet()
        return best.filterValues { record -> record.achievedAt in latest.firstSetAt..latest.finishedAt }.keys
    }

    /** One projection per attempt whose top set carries both a weight and a rep count. */
    private fun estimates(
        attempts: List<ExerciseAttempt>,
        formula: OneRepMaxFormula,
    ): List<ExerciseEstimate> =
        attempts.mapNotNull { attempt ->
            val top = attempt.topSet ?: return@mapNotNull null
            val weight = top.weight?.takeIf { it > 0L } ?: return@mapNotNull null
            val reps = top.reps?.takeIf { it > 0 } ?: return@mapNotNull null
            ExerciseEstimate(
                finishedAt = attempt.finishedAt,
                estimate = OneRepMaxCalculator.calculate(weight, reps, formula).roundToLong(),
            )
        }
}
