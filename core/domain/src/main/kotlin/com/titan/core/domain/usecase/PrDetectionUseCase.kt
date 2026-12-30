package com.titan.core.domain.usecase

import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.PerformedExercise
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.model.paceOf
import com.titan.core.domain.model.rankedFigure
import com.titan.core.domain.pr.OneRepMaxCalculator
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.stats.VolumeCalculator
import kotlinx.coroutines.flow.first
import kotlin.math.roundToLong

/** Detects the personal records a finished session actually broke, and writes them. */
class PrDetectionUseCase(
    private val sessionRepository: SessionRepository,
    private val exerciseRepository: ExerciseRepository,
    private val personalRecordRepository: PersonalRecordRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {

    /**
     * Detects and writes every record [sessionId]'s completed sets broke, and returns them.
     *
     * @param into where each record lands as it is written, and what is returned.
     * @param beaten where each record that improved on one already on file lands, as it is written.
     */
    suspend operator fun invoke(
        sessionId: Long,
        into: MutableList<PersonalRecord> = mutableListOf(),
        beaten: MutableList<PersonalRecord> = mutableListOf(),
    ): List<PersonalRecord> {
        val performed = sessionRepository.getSetsForSession(sessionId).first()
            .filter { it.isCompleted && it.setType != SetType.WARMUP }
        if (performed.isEmpty()) return into

        val exerciseIdBySessionExercise = sessionRepository.getExercises(sessionId).first()
            .associate { it.id to it.exerciseId }
        val formula = userPreferencesRepository.observe().first().oneRepMaxFormula

        val setsByExercise = performed
            .groupBy { exerciseIdBySessionExercise.getValue(it.sessionExerciseId) }
        val typeByExercise = exerciseRepository.getByIds(setsByExercise.keys).associate { it.id to it.type }
        setsByExercise.forEach { (exerciseId, sets) ->
            val type = typeByExercise[exerciseId] ?: ExerciseType.STRENGTH
            detect(exerciseId, type, sets, formula, into, beaten)
        }
        return into
    }

    /**
     * Writes the records [performed] breaks, as detecting them session by session would.
     *
     * Proof: `records/replay-in-one-pass`.
     */
    suspend fun replay(performed: List<PerformedExercise>) {
        if (performed.isEmpty()) return
        val formula = userPreferencesRepository.observe().first().oneRepMaxFormula
        val typeByExercise = exerciseRepository.getByIds(performed.mapTo(HashSet()) { it.exerciseId })
            .associate { it.id to it.type }
        val candidates = performed.flatMap { (exerciseId, sets) ->
            eligibleCandidates(exerciseId, typeByExercise[exerciseId] ?: ExerciseType.STRENGTH, sets, formula)
        }
        personalRecordRepository.insertEachIfBetter(candidates, ::isBetter)
    }

    private suspend fun detect(
        exerciseId: Long,
        type: ExerciseType,
        sets: List<WorkoutSet>,
        formula: OneRepMaxFormula,
        into: MutableList<PersonalRecord>,
        beaten: MutableList<PersonalRecord>,
    ) {
        eligibleCandidates(exerciseId, type, sets, formula).forEach { candidate ->
            var hadRecord = false
            val written = personalRecordRepository.insertIfBetter(exerciseId, candidate.type, candidate) { current ->
                hadRecord = current != null
                isBetter(candidate, current)
            }
            if (written != null) {
                into += written
                if (hadRecord) beaten += written
            }
        }
    }

    /** [candidates], of the kinds an exercise of [type] keeps. */
    private fun eligibleCandidates(
        exerciseId: Long,
        type: ExerciseType,
        sets: List<WorkoutSet>,
        formula: OneRepMaxFormula,
    ): List<PersonalRecord> {
        val eligible = PrType.eligibleFor(type)
        return candidates(exerciseId, sets, formula).filter { it.type in eligible }
    }

    /** Every [PrType] [sets] has a candidate for, one each at most, before the exercise's type has had its say. */
    private fun candidates(
        exerciseId: Long,
        sets: List<WorkoutSet>,
        formula: OneRepMaxFormula,
    ): List<PersonalRecord> =
        listOfNotNull(
            bestByWeight(sets)?.let { it.recordOf(exerciseId, PrType.MAX_WEIGHT).copy(weight = it.weight) },
            bestByReps(sets)?.let { it.recordOf(exerciseId, PrType.MAX_REPS).copy(reps = it.reps) },
            bestByDistance(sets)?.let { it.recordOf(exerciseId, PrType.MAX_DISTANCE).copy(distance = it.distance) },
            bestByPace(sets)?.let {
                it.recordOf(exerciseId, PrType.BEST_PACE).copy(distance = it.distance, duration = it.duration)
            },
            bestByDuration(sets)?.let { it.recordOf(exerciseId, PrType.MAX_DURATION).copy(duration = it.duration) },
            bestWeightedHold(sets)?.let { (set, loadSeconds) ->
                set.recordOf(exerciseId, PrType.MAX_WEIGHTED_HOLD).copy(weight = loadSeconds, duration = set.duration)
            },
            bestVolume(sets)?.let { (anchor, volume) ->
                anchor.recordOf(exerciseId, PrType.MAX_VOLUME).copy(weight = volume)
            },
            bestEstimated1Rm(sets, formula)?.let { (set, estimate) ->
                set.recordOf(exerciseId, PrType.ESTIMATED_1RM).copy(estimated1Rm = estimate)
            },
        )

    /**
     * A [type] record of [exerciseId] read off this set, with none of its figures filled in yet — each candidate above
     * copies in the ones its kind is about, and leaves the rest null.
     */
    private fun WorkoutSet.recordOf(
        exerciseId: Long,
        type: PrType,
    ): PersonalRecord =
        PersonalRecord(exerciseId = exerciseId, workoutSetId = id, type = type, achievedAt = completedAt)

    private fun bestByWeight(sets: List<WorkoutSet>): WorkoutSet? =
        sets.highest { set -> set.weight?.takeIf { it > 0L } }

    private fun bestByReps(sets: List<WorkoutSet>): WorkoutSet? = sets.highest { set -> set.reps?.takeIf { it > 0 } }

    private fun bestByDistance(sets: List<WorkoutSet>): WorkoutSet? =
        sets.highest { set -> set.distance?.takeIf { it > 0L } }

    /** The fewest nanoseconds per centimetre: the lower the pace figure, the faster the set. */
    private fun bestByPace(sets: List<WorkoutSet>): WorkoutSet? =
        sets.lowest { set -> paceOf(set.duration, set.distance) }

    private fun bestByDuration(sets: List<WorkoutSet>): WorkoutSet? =
        sets.highest { set -> set.duration?.takeIf { it > 0L } }

    /** The hold with the most load-seconds, and that product — milligrams added times seconds held. */
    private fun bestWeightedHold(sets: List<WorkoutSet>): Pair<WorkoutSet, Long>? =
        sets
            .mapNotNull { set ->
                val load = set.weight?.takeIf { it > 0L } ?: return@mapNotNull null
                val seconds = set.duration?.takeIf { it > 0L } ?: return@mapNotNull null
                set to load * seconds
            }
            .maxByOrNull { it.second }

    /** The set with the greatest [measure], among the sets that have one; ties go to the first. */
    private inline fun <T : Comparable<T>> List<WorkoutSet>.highest(measure: (WorkoutSet) -> T?): WorkoutSet? =
        measured(measure).maxByOrNull { (_, value) -> value }?.first

    /** The set with the least [measure], among the sets that have one; ties go to the first. */
    private inline fun <T : Comparable<T>> List<WorkoutSet>.lowest(measure: (WorkoutSet) -> T?): WorkoutSet? =
        measured(measure).minByOrNull { (_, value) -> value }?.first

    private inline fun <T> List<WorkoutSet>.measured(measure: (WorkoutSet) -> T?): List<Pair<WorkoutSet, T>> =
        mapNotNull { set -> measure(set)?.let { set to it } }

    /** The session's total volume for this exercise's sets, anchored to the last of them. */
    private fun bestVolume(sets: List<WorkoutSet>): Pair<WorkoutSet, Long>? {
        val volume = VolumeCalculator.totalVolume(sets)
        if (volume <= 0L) return null
        val anchor = sets.maxByOrNull(WorkoutSet::completedAt) ?: return null
        return anchor to volume
    }

    private fun bestEstimated1Rm(
        sets: List<WorkoutSet>,
        formula: OneRepMaxFormula,
    ): Pair<WorkoutSet, Long>? =
        sets
            .mapNotNull { set ->
                val weight = set.weight?.takeIf { it > 0L } ?: return@mapNotNull null
                val reps = set.reps?.takeIf { it > 0 } ?: return@mapNotNull null
                set to OneRepMaxCalculator.calculate(weight, reps, formula).roundToLong()
            }
            .maxByOrNull { it.second }

    /** `true` for `null` — nothing on file yet is beaten by anything. */
    private fun isBetter(
        candidate: PersonalRecord,
        current: PersonalRecord?,
    ): Boolean {
        current ?: return true
        val candidateFigure = candidate.rankedFigure
            ?: error("a ${candidate.type} candidate must carry the figure it is compared on")
        val currentFigure = current.rankedFigure ?: return true
        return if (candidate.type.higherIsBetter) candidateFigure > currentFigure else candidateFigure < currentFigure
    }
}
