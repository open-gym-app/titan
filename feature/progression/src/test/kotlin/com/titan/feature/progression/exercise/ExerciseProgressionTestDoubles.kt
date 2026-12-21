package com.titan.feature.progression.exercise

import com.titan.core.domain.model.AttemptSet
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import java.time.LocalDate

const val BENCH_ID = 1L
const val SQUAT_ID = 2L

val BENCH = Exercise(
    id = BENCH_ID,
    name = "Bench Press",
    type = ExerciseType.STRENGTH,
    equipmentType = EquipmentType.BARBELL,
)

val SQUAT = Exercise(id = SQUAT_ID, name = "Back Squat", type = ExerciseType.STRENGTH)

/** Kilograms in the canonical storage unit, milligrams. */
fun kg(value: Long): Long = value * 1_000_000L

/** One attempt on [day], closed out at midday UTC. */
fun attemptOn(
    day: LocalDate,
    sessionId: Long,
    sets: Int = 4,
    volume: Long = kg(1_200),
    weight: Long? = kg(80),
    reps: Int? = 5,
): ExerciseAttempt {
    val finishedAt = day.toEpochDay() * MILLIS_PER_DAY + 12 * 3_600_000L
    return ExerciseAttempt(
        sessionId = sessionId,
        finishedAt = finishedAt,
        sets = sets,
        volume = volume,
        topSet = if (weight == null && reps == null) null else AttemptSet(weight = weight, reps = reps),
        firstSetAt = finishedAt - 3_600_000L,
    )
}

/** One record of [type], achieved at [achievedAt]. */
fun recordOf(
    type: PrType,
    achievedAt: Long,
    exerciseId: Long = BENCH_ID,
    weight: Long? = null,
    estimated1Rm: Long? = null,
) = PersonalRecord(
    id = achievedAt,
    exerciseId = exerciseId,
    workoutSetId = achievedAt,
    type = type,
    weight = weight,
    estimated1Rm = estimated1Rm,
    achievedAt = achievedAt,
)

/** What a day is, in the milliseconds a session's close-out is stored in. */
const val MILLIS_PER_DAY = 86_400_000L
