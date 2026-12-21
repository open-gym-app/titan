package com.titan.core.domain.fake

import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.domain.model.WeeklyTraining
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.stats.TrainingWeek
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate

/** The weekly aggregates, in memory, built to behave the way the SQL ones do. */
class FakeProgressionRepository : ProgressionRepository {

    private val volume = MutableStateFlow<List<WeeklyVolume>>(emptyList())
    private val training = MutableStateFlow<List<WeeklyTraining>>(emptyList())
    private val everTrained = MutableStateFlow(false)
    private val muscleTraining = MutableStateFlow<List<MuscleTraining>>(emptyList())
    private val trainingMillis = MutableStateFlow(0L)
    private val firstTrainingDay = MutableStateFlow<LocalDate?>(null)
    private val attempts = MutableStateFlow<Map<Long, List<ExerciseAttempt>>>(emptyMap())
    private val setCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private val performances = MutableStateFlow<Map<Long, List<PastPerformance>>>(emptyMap())
    private val trainedExercises = MutableStateFlow<List<TrainedExercise>>(emptyList())
    private val sessionsByDay = MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
    private val volumeByDay = MutableStateFlow<Map<LocalDate, Long>>(emptyMap())

    /** Every range this repository has been read over, in call order. */
    val requestedRanges = mutableListOf<ClosedRange<LocalDate>>()

    /** Every exercise [getExerciseAttempts] has been asked for, in call order. */
    val requestedExercises = mutableListOf<Long>()

    /** How long every windowed read takes to answer. */
    var readLatencyMillis: Long = 0

    /** Every exercise [getRecentPerformances] has been asked for, in call order. */
    val requestedPerformances = mutableListOf<Long>()

    /** Every depth [getRecentPerformances] has been asked for, in call order. */
    val requestedLimits = mutableListOf<Int>()

    /** Every session [getRecentPerformances] was told to leave out, in call order, null included. */
    val requestedExclusions = mutableListOf<Long?>()

    /** Seeds one week's volume. */
    fun setVolume(vararg weeks: Pair<LocalDate, Long>) {
        volume.value = weeks
            .map { (day, total) -> WeeklyVolume(TrainingWeek.startOf(day), total) }
            .sortedBy(WeeklyVolume::weekStart)
        if (weeks.isNotEmpty()) everTrained.value = true
    }

    /** Seeds one week's training days and sessions, snapped as [setVolume] snaps. */
    fun setTraining(vararg weeks: Triple<LocalDate, Int, Int>) {
        training.value = weeks
            .map { (day, days, sessions) -> WeeklyTraining(TrainingWeek.startOf(day), days, sessions) }
            .sortedBy(WeeklyTraining::weekStart)
        if (weeks.isNotEmpty()) everTrained.value = true
    }

    /** Seeds the muscle map, in the order the query would return it. */
    fun setMuscleTraining(vararg muscles: MuscleTraining) {
        muscleTraining.value = muscles.toList()
    }

    /** Seeds how long the period's sessions ran for, in milliseconds. */
    fun setTrainingMillis(millis: Long) {
        trainingMillis.value = millis
    }

    /** Seeds the day the user first finished a session, or null for one who never has. */
    fun setFirstTrainingDay(day: LocalDate?) {
        firstTrainingDay.value = day
    }

    /** Sets the all-history predicate on its own. */
    fun setHasTrainingHistory(value: Boolean) {
        everTrained.value = value
    }

    override fun getWeeklyVolume(days: ClosedRange<LocalDate>): Flow<List<WeeklyVolume>> {
        requestedRanges += requireWholeWeeks(days)
        return volume.map { rows -> rows.filter { it.weekStart in days } }.delayed()
    }

    override fun getWeeklyTraining(days: ClosedRange<LocalDate>): Flow<List<WeeklyTraining>> {
        requestedRanges += requireWholeWeeks(days)
        return training.map { rows -> rows.filter { it.weekStart in days } }.delayed()
    }

    override fun hasTrainingHistory(): Flow<Boolean> = everTrained

    override fun countSessionsFinished(days: ClosedRange<LocalDate>): Flow<Int> {
        requestedRanges += days
        return sessionsByDay.map { byDay -> byDay.filterKeys { it in days }.values.sum() }
    }

    override fun getVolume(days: ClosedRange<LocalDate>): Flow<Long> {
        requestedRanges += days
        return volumeByDay.map { byDay -> byDay.filterKeys { it in days }.values.sum() }
    }

    /** Seeds [count] finished sessions on [day]. */
    fun setSessionsOn(
        day: LocalDate,
        count: Int,
    ) {
        sessionsByDay.value = sessionsByDay.value + (day to (sessionsByDay.value[day] ?: 0) + count)
    }

    /** Seeds [milligramReps] of volume on [day]. */
    fun setVolumeOn(
        day: LocalDate,
        milligramReps: Long,
    ) {
        volumeByDay.value = volumeByDay.value + (day to (volumeByDay.value[day] ?: 0L) + milligramReps)
    }

    override fun getMuscleTraining(days: ClosedRange<LocalDate>): Flow<List<MuscleTraining>> {
        requestedRanges += requireWholeWeeks(days)
        return muscleTraining.delayed()
    }

    override fun getTrainingMillis(days: ClosedRange<LocalDate>): Flow<Long> {
        requestedRanges += requireWholeWeeks(days)
        return trainingMillis.delayed()
    }

    override fun getFirstTrainingDay(): Flow<LocalDate?> = firstTrainingDay

    /** Seeds one exercise's attempts. */
    fun setAttempts(
        exerciseId: Long,
        vararg performed: ExerciseAttempt,
    ) {
        attempts.value += exerciseId to performed.toList()
    }

    /** Seeds the all-time working-set count for one exercise. */
    fun setExerciseSetCount(
        exerciseId: Long,
        count: Int,
    ) {
        setCounts.value += exerciseId to count
    }

    /** Seeds the chooser's list, in the order the query would return it. */
    fun setTrainedExercises(vararg exercises: TrainedExercise) {
        trainedExercises.value = exercises.toList()
    }

    /** The attempts in [days], oldest first. */
    override fun getExerciseAttempts(
        exerciseId: Long,
        days: ClosedRange<LocalDate>,
    ): Flow<List<ExerciseAttempt>> {
        requestedRanges += days
        requestedExercises += exerciseId
        return attempts.map { byExercise ->
            byExercise[exerciseId]
                .orEmpty()
                .filter { LocalDate.ofEpochDay(it.finishedAt / MILLIS_PER_DAY) in days }
                .sortedBy(ExerciseAttempt::finishedAt)
        }.delayed()
    }

    override fun countExerciseSets(exerciseId: Long): Flow<Int> = setCounts.map { counts -> counts[exerciseId] ?: 0 }

    /** Seeds one exercise's recent performances, newest first. */
    fun setPerformances(
        exerciseId: Long,
        vararg newestFirst: PastPerformance,
    ) {
        performances.value += exerciseId to newestFirst.toList()
    }

    override fun getRecentPerformances(
        exerciseId: Long,
        excludingSessionId: Long?,
        limit: Int,
    ): Flow<List<PastPerformance>> {
        requestedPerformances += exerciseId
        requestedLimits += limit
        requestedExclusions += excludingSessionId
        return performances.map { byExercise -> byExercise[exerciseId].orEmpty().take(limit) }
    }

    override fun getTrainedExercises(): Flow<List<TrainedExercise>> = trainedExercises

    /** This read, held open for [readLatencyMillis] before its first row. */
    private fun <T> Flow<T>.delayed(): Flow<T> = onStart { if (readLatencyMillis > 0) delay(readLatencyMillis) }

    /** Rejects a range that starts anywhere but a Monday or ends anywhere but a Sunday. */
    private fun requireWholeWeeks(days: ClosedRange<LocalDate>): ClosedRange<LocalDate> {
        require(TrainingWeek.startOf(days.start) == days.start) {
            "range must start on a Monday, was ${days.start}"
        }
        val dayAfter = days.endInclusive.plusDays(1)
        require(TrainingWeek.startOf(dayAfter) == dayAfter) {
            "range must end on a Sunday, was ${days.endInclusive}"
        }
        return days
    }
}

/** What a day is, in the milliseconds a session's `completedAt` is stored in. */
private const val MILLIS_PER_DAY = 86_400_000L
