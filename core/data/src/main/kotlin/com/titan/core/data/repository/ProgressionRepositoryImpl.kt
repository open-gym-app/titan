package com.titan.core.data.repository

import com.titan.core.data.db.dao.WorkoutSessionDao
import com.titan.core.data.db.dao.WorkoutSetDao
import com.titan.core.data.db.entity.WorkoutSetEntity
import com.titan.core.data.db.projection.ExerciseAttemptRow
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.domain.model.AttemptSet
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.domain.model.WeeklyTraining
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.repository.ProgressionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/** The progression aggregates. Callers pass inclusive day ranges and the DAOs take half-open ones. */
class ProgressionRepositoryImpl @Inject constructor(
    private val setDao: WorkoutSetDao,
    private val sessionDao: WorkoutSessionDao,
    private val setMapper: WorkoutSetMapper,
) : ProgressionRepository {

    override fun getWeeklyVolume(days: ClosedRange<LocalDate>): Flow<List<WeeklyVolume>> =
        setDao.getVolumeByWeek(days.start.toEpochDay(), days.endInclusive.toEpochDay() + 1)
            .map { rows ->
                rows.map { row ->
                    WeeklyVolume(
                        weekStart = LocalDate.ofEpochDay(row.weekStartEpochDay),
                        totalVolume = row.totalVolume,
                    )
                }
            }

    override fun getWeeklyTraining(days: ClosedRange<LocalDate>): Flow<List<WeeklyTraining>> =
        sessionDao.getTrainingByWeek(days.start.toEpochDay(), days.endInclusive.toEpochDay() + 1)
            .map { rows ->
                rows.map { row ->
                    WeeklyTraining(
                        weekStart = LocalDate.ofEpochDay(row.weekStartEpochDay),
                        trainingDays = row.trainingDays,
                        sessionCount = row.sessionCount,
                    )
                }
            }

    override fun hasTrainingHistory(): Flow<Boolean> = sessionDao.hasFinishedSession()

    /** Muscles ranked by sets, then volume, then name. The query orders by volume for its other callers. */
    override fun getMuscleTraining(days: ClosedRange<LocalDate>): Flow<List<MuscleTraining>> =
        setDao.getVolumeByMuscleGroup(days.start.toEpochDay(), days.endInclusive.toEpochDay() + 1)
            .map { rows ->
                rows.map { row ->
                    MuscleTraining(
                        muscle = MuscleGroup(id = row.muscleGroupId, name = row.muscleGroupName),
                        sets = row.setCount,
                        volume = row.weightedVolume,
                        isPrimary = row.workedDirectly,
                    )
                }.sortedWith(
                    compareByDescending(MuscleTraining::sets)
                        .thenByDescending(MuscleTraining::volume),
                )
            }

    override fun getTrainingMillis(days: ClosedRange<LocalDate>): Flow<Long> =
        sessionDao.getTrainingMillis(days.start.toEpochDay(), days.endInclusive.toEpochDay() + 1)

    override fun countSessionsFinished(days: ClosedRange<LocalDate>): Flow<Int> =
        sessionDao.countFinishedIn(days.start.toEpochDay(), days.endInclusive.toEpochDay() + 1)

    override fun getVolume(days: ClosedRange<LocalDate>): Flow<Long> =
        setDao.getVolumeIn(days.start.toEpochDay(), days.endInclusive.toEpochDay() + 1)

    override fun getFirstTrainingDay(): Flow<LocalDate?> =
        sessionDao.getFirstTrainingDay().map { epochDay -> epochDay?.let(LocalDate::ofEpochDay) }

    /** The attempts; a row with no figure to quote has a null top set. */
    override fun getExerciseAttempts(
        exerciseId: Long,
        days: ClosedRange<LocalDate>,
    ): Flow<List<ExerciseAttempt>> =
        setDao.getAttemptsByExercise(
            exerciseId = exerciseId,
            startEpochDay = days.start.toEpochDay(),
            endEpochDayExclusive = days.endInclusive.toEpochDay() + 1,
        ).map { rows ->
            rows.map { row ->
                ExerciseAttempt(
                    sessionId = row.sessionId,
                    finishedAt = row.finishedAt,
                    sets = row.setCount,
                    volume = row.totalVolume,
                    timedSeconds = row.timedSeconds,
                    distance = row.totalDistance,
                    topSet = row.topSet(),
                    firstSetAt = row.firstSetAt,
                )
            }
        }

    /** The rows grouped into performances, one per slot, in the query's order. */
    override fun getRecentPerformances(
        exerciseId: Long,
        excludingSessionId: Long?,
        limit: Int,
    ): Flow<List<PastPerformance>> =
        setDao.getRecentSetsByExercise(exerciseId = exerciseId, sessionId = excludingSessionId, limit = limit)
            .map { rows ->
                rows.groupBy(WorkoutSetEntity::sessionExerciseId)
                    .values
                    .map { slot -> PastPerformance(sets = slot.map(setMapper::toDomain)) }
            }

    override fun countExerciseSets(exerciseId: Long): Flow<Int> = setDao.countSetsByExercise(exerciseId)

    override fun getTrainedExercises(): Flow<List<TrainedExercise>> =
        setDao.getTrainedExercises().map { rows ->
            rows.map { row ->
                TrainedExercise(
                    exerciseId = row.exerciseId,
                    name = row.name,
                    sets = row.setCount,
                    lastPerformedAt = row.lastPerformedAt,
                )
            }
        }

    private fun ExerciseAttemptRow.topSet(): AttemptSet? =
        AttemptSet(weight = topSetWeight, reps = topSetReps, duration = topSetDuration, distance = topSetDistance)
            .takeIf { it != NOTHING_TO_QUOTE }
}

private val NOTHING_TO_QUOTE = AttemptSet(weight = null, reps = null, duration = null, distance = null)
