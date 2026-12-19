package com.titan.feature.history.library

import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType

val CHEST = MuscleGroup(id = 1, name = "CHEST")
val LATS = MuscleGroup(id = 2, name = "LATS")
val TRICEPS = MuscleGroup(id = 3, name = "TRICEPS")
val TAXONOMY = listOf(CHEST, LATS, TRICEPS)

val BENCH = Exercise(id = 10, name = "Bench press", equipmentType = EquipmentType.BARBELL)
val FLY = Exercise(id = 11, name = "Cable fly", equipmentType = EquipmentType.CABLE)
val PULL_UP = Exercise(id = 12, name = "Pull-up", equipmentType = EquipmentType.BODYWEIGHT)

val CATALOGUE = listOf(BENCH, FLY, PULL_UP)

val CATALOGUE_LINKS = mapOf(
    BENCH.id to listOf(
        ExerciseMuscleGroupLink(CHEST, isPrimary = true),
        ExerciseMuscleGroupLink(TRICEPS, isPrimary = false),
    ),
    FLY.id to listOf(ExerciseMuscleGroupLink(CHEST, isPrimary = true)),
    PULL_UP.id to listOf(ExerciseMuscleGroupLink(LATS, isPrimary = true)),
)

val BENCH_RECORD = PersonalRecord(
    id = 1,
    exerciseId = BENCH.id,
    workoutSetId = 1,
    type = PrType.MAX_WEIGHT,
    weight = 92_000_000,
    achievedAt = 0,
)

fun catalogueRepository() =
    FakeExerciseRepository(
        exercises = CATALOGUE,
        links = CATALOGUE_LINKS,
        taxonomy = TAXONOMY,
    )
