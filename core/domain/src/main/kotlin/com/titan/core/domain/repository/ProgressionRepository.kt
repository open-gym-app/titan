package com.titan.core.domain.repository

import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.domain.model.WeeklyTraining
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.stats.TrainingWeek
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The pre-aggregated history the progression screens are built on. Buckets are Monday-to-Sunday UTC, per
 * [TrainingWeek], and each method takes the period as a range of days, both ends inclusive.
 */
interface ProgressionRepository {

    /** Volume per week over [days], ascending by week, in milligram-reps. */
    fun getWeeklyVolume(days: ClosedRange<LocalDate>): Flow<List<WeeklyVolume>>

    /** Training days and session counts per week over [days], ascending by week. */
    fun getWeeklyTraining(days: ClosedRange<LocalDate>): Flow<List<WeeklyTraining>>

    /** Whether the user has ever finished a session, over all of history. */
    fun hasTrainingHistory(): Flow<Boolean>

    /** What each muscle group was trained over [days], ordered highest volume first. */
    fun getMuscleTraining(days: ClosedRange<LocalDate>): Flow<List<MuscleTraining>>

    /** How long the user spent training over [days], in milliseconds. */
    fun getTrainingMillis(days: ClosedRange<LocalDate>): Flow<Long>

    /** How many sessions the user finished over [days]. */
    fun countSessionsFinished(days: ClosedRange<LocalDate>): Flow<Int>

    /** Everything lifted over [days], in milligram-reps. */
    fun getVolume(days: ClosedRange<LocalDate>): Flow<Long>

    /** The day the user's first finished session was closed out on, or null when they have none. */
    fun getFirstTrainingDay(): Flow<LocalDate?>

    /** One entry per session [exerciseId] was performed in over [days], oldest first. */
    fun getExerciseAttempts(
        exerciseId: Long,
        days: ClosedRange<LocalDate>,
    ): Flow<List<ExerciseAttempt>>

    /**
     * The [limit] most recent times [exerciseId] was performed, newest first, each as its working sets in set order —
     * excluding anything logged in [excludingSessionId], or excluding nothing when that is null.
     */
    fun getRecentPerformances(
        exerciseId: Long,
        excludingSessionId: Long?,
        limit: Int,
    ): Flow<List<PastPerformance>>

    /** How many working sets of [exerciseId] the user has ever completed. */
    fun countExerciseSets(exerciseId: Long): Flow<Int>

    /** Every exercise the user has logged, most recently trained first. */
    fun getTrainedExercises(): Flow<List<TrainedExercise>>
}
