package com.titan.core.data.db

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

/**
 * Shape of the history [WorkoutHistoryFixture] seeds: [sessionCount] sessions, each with [exercisesPerSession]
 * exercises drawn from a catalogue of [exerciseCount], each with [setsPerExercise] completed sets -.
 */
data class HistorySpec(
    val sessionCount: Int,
    val exercisesPerSession: Int,
    val setsPerExercise: Int,
    val exerciseCount: Int = DEFAULT_EXERCISE_COUNT,
    val muscleGroupsPerExercise: Int = DEFAULT_MUSCLE_GROUPS_PER_EXERCISE,
    /** One record per session. */
    val withPersonalRecords: Boolean = true,
    /** An extra, most-recently-active in-progress session for `getActive`. */
    val withActiveSession: Boolean = true,
) {
    init {
        require(exerciseCount >= exercisesPerSession) {
            "exerciseCount ($exerciseCount) must cover exercisesPerSession ($exercisesPerSession)"
        }
    }

    val sessionExerciseCount: Int get() = sessionCount * exercisesPerSession

    val setCount: Int get() = sessionExerciseCount * setsPerExercise

    companion object {
        const val DEFAULT_EXERCISE_COUNT = 20
        const val DEFAULT_MUSCLE_GROUPS_PER_EXERCISE = 3
    }
}

/** Ids written by [WorkoutHistoryFixture.seed], in insertion order. */
data class SeededHistory(
    val spec: HistorySpec,
    val muscleGroupIds: List<Long>,
    val exerciseIds: List<Long>,
    /** Completed sessions only, oldest first; the in-progress one is [activeSessionId]. */
    val sessionIds: List<Long>,
    val activeSessionId: Long?,
)

/** Builds a workout history through the DAO layer - the same insert path the app uses. */
class WorkoutHistoryFixture(private val db: TitanDatabase) {

    suspend fun seed(spec: HistorySpec): SeededHistory =
        db.withTransaction {
            val muscleGroupIds = seedMuscleGroups()
            val exerciseIds = seedExercises(spec, muscleGroupIds)
            val sessionIds = (0 until spec.sessionCount).map { sessionIndex ->
                seedSession(spec, sessionIndex, exerciseIds)
            }
            SeededHistory(
                spec = spec,
                muscleGroupIds = muscleGroupIds,
                exerciseIds = exerciseIds,
                sessionIds = sessionIds,
                activeSessionId = if (spec.withActiveSession) seedActiveSession(spec) else null,
            )
        }

    private suspend fun seedMuscleGroups(): List<Long> {
        db.muscleGroupDao().insertAll(MUSCLE_GROUPS.map { muscleGroup(it) })
        return db.muscleGroupDao().getAll().first().map { it.id }
    }

    /** Links every exercise to one primary and [HistorySpec.muscleGroupsPerExercise] - 1 secondary muscle groups. */
    private suspend fun seedExercises(
        spec: HistorySpec,
        muscleGroupIds: List<Long>,
    ): List<Long> =
        (0 until spec.exerciseCount).map { exerciseIndex ->
            val exerciseId = db.exerciseDao().insert(exercise(name = "Exercise $exerciseIndex"))
            repeat(spec.muscleGroupsPerExercise) { slot ->
                db.exerciseDao().addMuscleGroup(
                    exerciseMuscleGroup(
                        exerciseId = exerciseId,
                        muscleGroupId = muscleGroupIds[(exerciseIndex + slot) % muscleGroupIds.size],
                        isPrimary = slot == 0,
                    ),
                )
            }
            exerciseId
        }

    private suspend fun seedSession(
        spec: HistorySpec,
        sessionIndex: Int,
        exerciseIds: List<Long>,
    ): Long {
        val createdAt = sessionCreatedAt(sessionIndex)
        val finishedAt = sessionFinishedAt(spec, sessionIndex)
        val sessionId = db.workoutSessionDao().insert(
            session(
                isInProgress = false,
                lastActiveAt = finishedAt,
                createdAt = createdAt,
                completedAt = finishedAt,
            ),
        )
        for (exerciseSlot in 0 until spec.exercisesPerSession) {
            val exerciseId = exerciseIds[exerciseSlotOf(sessionIndex, exerciseSlot, exerciseIds.size)]
            val sessionExerciseId = db.sessionExerciseDao().insert(
                sessionExercise(sessionId, exerciseId, position = exerciseSlot),
            )
            seedSets(spec, sessionIndex, exerciseSlot, exerciseId, sessionExerciseId)
        }
        return sessionId
    }

    private suspend fun seedSets(
        spec: HistorySpec,
        sessionIndex: Int,
        exerciseSlot: Int,
        exerciseId: Long,
        sessionExerciseId: Long,
    ) {
        for (setNumber in 1..spec.setsPerExercise) {
            val setId = db.workoutSetDao().insert(
                workoutSet(
                    sessionExerciseId = sessionExerciseId,
                    setNumber = setNumber,
                    isCompleted = true,
                    completedAt = setCompletedAt(spec, sessionIndex, exerciseSlot, setNumber),
                    reps = repsFor(setNumber),
                    weight = weightFor(exerciseSlot, setNumber),
                ),
            )
            if (spec.withPersonalRecords && exerciseSlot == 0 && setNumber == 1) {
                db.personalRecordDao().insert(
                    personalRecord(
                        exerciseId = exerciseId,
                        workoutSetId = setId,
                        achievedAt = sessionCreatedAt(sessionIndex),
                    ),
                )
            }
        }
    }

    /** An in-progress session more recent than all the seeded history. */
    private suspend fun seedActiveSession(spec: HistorySpec): Long {
        val startedAt = sessionCreatedAt(spec.sessionCount)
        return db.workoutSessionDao().insert(
            session(isInProgress = true, lastActiveAt = startedAt, createdAt = startedAt),
        )
    }

    companion object {
        /** A representative slice of the seeded taxonomy -. */
        val MUSCLE_GROUPS =
            listOf("CHEST", "LATS", "SHOULDERS", "BICEPS", "TRICEPS", "QUADRICEPS", "ABDOMINALS")

        private const val MILLIS_PER_DAY = 86_400_000L

        /** One session per day. */
        private const val SESSION_INTERVAL_MILLIS = MILLIS_PER_DAY

        /** Ninety seconds between sets, i.e. a session is a contiguous block of work. */
        private const val SET_INTERVAL_MILLIS = 90_000L

        /** Sessions start mid-morning. */
        private const val SESSION_START_MILLIS = 10 * 3_600_000L

        private const val MILLIGRAMS_PER_KILOGRAM = 1_000_000L

        /** Epoch millis at which session [sessionIndex] (0-based, oldest first) started. */
        fun sessionCreatedAt(sessionIndex: Int): Long = sessionIndex * SESSION_INTERVAL_MILLIS + SESSION_START_MILLIS

        /** Epoch day of session [sessionIndex], for the day-range analytics queries. */
        fun sessionEpochDay(sessionIndex: Int): Long = sessionCreatedAt(sessionIndex) / MILLIS_PER_DAY

        /** Index into the exercise catalogue used at [exerciseSlot] of a session. */
        fun exerciseSlotOf(
            sessionIndex: Int,
            exerciseSlot: Int,
            exerciseCount: Int,
        ): Int = (sessionIndex + exerciseSlot) % exerciseCount

        /** Epoch millis at which session [sessionIndex] was closed out: one rest interval after its last set. */
        fun sessionFinishedAt(
            spec: HistorySpec,
            sessionIndex: Int,
        ): Long =
            setCompletedAt(
                spec = spec,
                sessionIndex = sessionIndex,
                exerciseSlot = spec.exercisesPerSession - 1,
                setNumber = spec.setsPerExercise,
            ) + SET_INTERVAL_MILLIS

        fun setCompletedAt(
            spec: HistorySpec,
            sessionIndex: Int,
            exerciseSlot: Int,
            setNumber: Int,
        ): Long =
            sessionCreatedAt(sessionIndex) +
                (exerciseSlot * spec.setsPerExercise + setNumber - 1) * SET_INTERVAL_MILLIS

        /** Reps taper as a set gets heavier, and never drop below one. */
        fun repsFor(setNumber: Int): Int = maxOf(1, REPS_ON_FIRST_SET - setNumber + 1)

        /** Weight in milligrams - the canonical storage unit. */
        fun weightFor(
            exerciseSlot: Int,
            setNumber: Int,
        ): Long =
            (BASE_WEIGHT_KG + exerciseSlot * WEIGHT_STEP_PER_SLOT_KG + setNumber * WEIGHT_STEP_PER_SET_KG) *
                MILLIGRAMS_PER_KILOGRAM

        private const val REPS_ON_FIRST_SET = 12
        private const val BASE_WEIGHT_KG = 40L
        private const val WEIGHT_STEP_PER_SLOT_KG = 5L
        private const val WEIGHT_STEP_PER_SET_KG = 2L
    }
}
