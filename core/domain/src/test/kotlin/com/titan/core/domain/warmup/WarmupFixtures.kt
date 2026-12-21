package com.titan.core.domain.warmup

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MechanicType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.SessionMovement

val CHEST = MuscleGroup(id = 1, name = "CHEST")
val TRICEPS = MuscleGroup(id = 2, name = "TRICEPS")
val SHOULDERS = MuscleGroup(id = 3, name = "SHOULDERS")
val QUADRICEPS = MuscleGroup(id = 4, name = "QUADRICEPS")
val HAMSTRINGS = MuscleGroup(id = 5, name = "HAMSTRINGS")

/** A weighted compound lift: what the ramp-up is built for. */
fun lift(
    id: Long,
    name: String,
    primary: MuscleGroup,
    secondary: List<MuscleGroup> = emptyList(),
    mechanic: MechanicType? = MechanicType.COMPOUND,
    equipment: EquipmentType = EquipmentType.BARBELL,
    workingWeight: Long? = null,
    type: ExerciseType = ExerciseType.STRENGTH,
    discipline: Discipline = Discipline.STRENGTH,
    sessionExerciseId: Long = id,
): SessionMovement =
    SessionMovement(
        exercise = Exercise(
            id = id,
            name = name,
            type = type,
            discipline = discipline,
            equipmentType = equipment,
            mechanicType = mechanic,
        ),
        muscleGroups = links(primary, secondary),
        workingWeight = workingWeight,
        sessionExerciseId = sessionExerciseId,
    )

/** One mobility movement of the catalogue, dynamic or static. */
fun mobility(
    id: Long,
    name: String,
    primary: MuscleGroup,
    isDynamic: Boolean,
    discipline: Discipline = Discipline.STRETCHING,
): MobilityExercise =
    MobilityExercise(
        exercise = Exercise(id = id, name = name, type = ExerciseType.ISOMETRIC, discipline = discipline),
        primaryMuscleGroupIds = setOf(primary.id),
        isDynamic = isDynamic,
    )

fun links(
    primary: MuscleGroup,
    secondary: List<MuscleGroup> = emptyList(),
): List<ExerciseMuscleGroupLink> =
    listOf(ExerciseMuscleGroupLink(muscleGroup = primary, isPrimary = true)) +
        secondary.map { ExerciseMuscleGroupLink(muscleGroup = it, isPrimary = false) }

/** Two dynamic movements and two static stretches per muscle. */
val CATALOGUE: List<MobilityExercise> = buildList {
    var id = 100L
    listOf(CHEST, TRICEPS, SHOULDERS, QUADRICEPS, HAMSTRINGS).forEach { muscle ->
        val name = muscle.name.lowercase()
        add(mobility(id++, "$name swing", muscle, isDynamic = true))
        add(mobility(id++, "$name circle", muscle, isDynamic = true))
        add(mobility(id++, "$name stretch", muscle, isDynamic = false))
        add(mobility(id++, "$name hold", muscle, isDynamic = false))
    }
    add(mobility(id, "depth drop", QUADRICEPS, isDynamic = false, discipline = Discipline.PLYOMETRICS))
}

/** The muscle a suggested movement moves, for asserting on a pick without naming rows. */
fun MobilityExercise.muscleId(): Long = primaryMuscleGroupIds.single()
