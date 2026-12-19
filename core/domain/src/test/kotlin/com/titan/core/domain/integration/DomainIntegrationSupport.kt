@file:OptIn(ExperimentalCoroutinesApi::class)

package com.titan.core.domain.integration

import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.timer.advanceTimeTo
import com.titan.core.domain.validation.SetValidator
import com.titan.core.domain.validation.ValidationResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlin.time.Duration

/** Virtual time and the wall clock, advanced together. */
class Timeline(
    private val scope: TestScope,
    private val clock: MutableClock,
) {

    private var elapsed: Duration = Duration.ZERO

    /** Moves both clocks forward by [duration], running everything scheduled in between. */
    fun advance(duration: Duration) {
        elapsed += duration
        clock.advance(duration.inWholeMilliseconds)
        scope.advanceTimeTo(elapsed)
    }

    /** Wall-clock milliseconds the timeline has covered so far. */
    val elapsedMillis: Long get() = elapsed.inWholeMilliseconds
}

/**
 * Validates [set] against how [exerciseType] is logged and stores it, failing the test on a set the validator would
 * refuse.
 */
fun FakeSessionRepository.logValidated(
    sessionExerciseId: Long,
    set: WorkoutSet,
    exerciseType: ExerciseType,
): WorkoutSet {
    val result = SetValidator.validate(set, exerciseType)
    if (result is ValidationResult.Invalid) {
        throw AssertionError("the validator refused a set this run expected to log: ${result.reason}")
    }
    return addSet(sessionExerciseId, set)
}

/** A completed set as the log-a-set screen would hand it over, before the store numbers it. */
fun completedSet(
    completedAt: Long,
    reps: Int? = null,
    weight: Long? = null,
    duration: Long? = null,
    distance: Long? = null,
    restAfter: Long? = null,
): WorkoutSet =
    WorkoutSet(
        sessionExerciseId = 0,
        setNumber = 0,
        reps = reps,
        weight = weight,
        duration = duration,
        distance = distance,
        restAfter = restAfter,
        isCompleted = true,
        completedAt = completedAt,
        createdAt = completedAt,
        updatedAt = completedAt,
    )

/** Kilograms in the canonical storage unit. */
fun kg(value: Long): Long = value * 1_000_000L

/** The catalogue the integration runs train against: one loaded lift and one timed hold. */
object Catalogue {

    val benchPress = Exercise(
        id = 1L,
        name = "Bench press",
        type = ExerciseType.STRENGTH,
        equipmentType = EquipmentType.BARBELL,
    )

    val plank = Exercise(
        id = 2L,
        name = "Plank",
        type = ExerciseType.ISOMETRIC,
        equipmentType = EquipmentType.BODYWEIGHT,
    )

    val chest = MuscleGroup(id = 1L, name = "Chest")
    val triceps = MuscleGroup(id = 2L, name = "Triceps")
    val abdominals = MuscleGroup(id = 3L, name = "Abdominals")

    /** A repository holding both exercises with their muscle links wired up. */
    fun repository(): FakeExerciseRepository =
        FakeExerciseRepository(listOf(benchPress, plank)).apply {
            linkMuscles(
                benchPress.id,
                ExerciseMuscleGroupLink(chest, isPrimary = true),
                ExerciseMuscleGroupLink(triceps, isPrimary = false),
            )
            linkMuscles(plank.id, ExerciseMuscleGroupLink(abdominals, isPrimary = true))
        }
}
