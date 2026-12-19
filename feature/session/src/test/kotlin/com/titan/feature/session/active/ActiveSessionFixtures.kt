package com.titan.feature.session.active

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.map

const val ACTIVE_SESSION_ID = 7L
const val STARTED_AT = 1_700_000_000_000L

val BENCH = Exercise(id = 1L, name = "Bench press")
val INCLINE = Exercise(id = 2L, name = "Incline dumbbell press")
val FLY = Exercise(id = 3L, name = "Cable fly")
val PUSHDOWN = Exercise(id = 4L, name = "Tricep pushdown")

/** The session row as it stands mid-workout: in progress, with no `completedAt`. */
fun runningSession(name: String? = "Push day · Upper") =
    WorkoutSession(
        id = ACTIVE_SESSION_ID,
        name = name,
        completedAt = null,
        isInProgress = true,
        lastActiveAt = STARTED_AT,
        createdAt = STARTED_AT,
        updatedAt = STARTED_AT,
    )

fun activeExercise(
    id: Long,
    exerciseId: Long,
    position: Int,
    supersetGroup: Int? = null,
) = SessionExercise(
    id = id,
    sessionId = ACTIVE_SESSION_ID,
    exerciseId = exerciseId,
    position = position,
    supersetGroup = supersetGroup,
    createdAt = STARTED_AT,
    updatedAt = STARTED_AT,
)

/** One logged set as the screen draws it: the values already in the fields. */
fun loggedRow(
    id: Long,
    weight: String = "60",
    reps: String = "8",
    rpe: Int? = null,
    setType: SetType = SetType.NORMAL,
    isCompleted: Boolean = true,
) = LoggedSet(
    id = id,
    entry = SetEntry(weight = weight, reps = reps, rpe = rpe, setType = setType),
    isCompleted = isCompleted,
)

/** One row of `workout_set`, completed unless a test says otherwise. */
fun loggedSet(
    id: Long,
    sessionExerciseId: Long,
    setNumber: Int,
    reps: Int? = 8,
    weight: Long? = 60_000_000L,
    isCompleted: Boolean = true,
) = WorkoutSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    setNumber = setNumber,
    reps = reps,
    weight = weight,
    isCompleted = isCompleted,
    completedAt = STARTED_AT.takeIf { isCompleted } ?: 0L,
    createdAt = STARTED_AT,
    updatedAt = STARTED_AT,
)

val CHEST = MuscleGroup(id = 1L, name = "CHEST")
val SHOULDERS = MuscleGroup(id = 2L, name = "SHOULDERS")
val TRICEPS = MuscleGroup(id = 3L, name = "TRICEPS")

/** One exercise's muscle links: a prime mover, and whatever it assists with. */
fun links(
    primary: MuscleGroup,
    secondary: List<MuscleGroup> = emptyList(),
): List<ExerciseMuscleGroupLink> =
    listOf(ExerciseMuscleGroupLink(muscleGroup = primary, isPrimary = true)) +
        secondary.map { ExerciseMuscleGroupLink(muscleGroup = it, isPrimary = false) }

/** A mobility catalogue with two of everything. */
val MOBILITY_CATALOGUE: List<MobilityExercise> = buildList {
    var id = 100L
    listOf(CHEST, SHOULDERS, TRICEPS).forEach { muscle ->
        val name = muscle.name.lowercase()
        add(mobility(id++, "$name swing", muscle, isDynamic = true))
        add(mobility(id++, "$name circle", muscle, isDynamic = true))
        add(mobility(id++, "$name stretch", muscle, isDynamic = false))
        add(mobility(id++, "$name hold", muscle, isDynamic = false))
    }
}

private fun mobility(
    id: Long,
    name: String,
    primary: MuscleGroup,
    isDynamic: Boolean,
) = MobilityExercise(
    exercise = Exercise(
        id = id,
        name = name,
        type = ExerciseType.ISOMETRIC,
        discipline = Discipline.STRETCHING,
    ),
    primaryMuscleGroupIds = setOf(primary.id),
    isDynamic = isDynamic,
)
