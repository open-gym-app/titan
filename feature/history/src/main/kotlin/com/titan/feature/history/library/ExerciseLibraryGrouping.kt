package com.titan.feature.history.library

import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.PersonalRecord

/** The intersection of the muscle and equipment filters. */
internal fun List<Exercise>.filterBy(
    muscleGroupId: Long?,
    equipment: Set<EquipmentType>,
    links: Map<Long, List<ExerciseMuscleGroupLink>>,
): List<Exercise> =
    filter { exercise ->
        val muscleMatches = muscleGroupId == null ||
            links[exercise.id].orEmpty().any { it.muscleGroup.id == muscleGroupId }
        val equipmentMatches = equipment.isEmpty() || exercise.equipmentType in equipment
        muscleMatches && equipmentMatches
    }

/** Group into sections by prime mover, ordered by muscle group name, unlinked exercises last. */
internal fun List<Exercise>.groupIntoSections(
    links: Map<Long, List<ExerciseMuscleGroupLink>>,
    records: Map<Long, PersonalRecord>,
): List<ExerciseSection> =
    groupBy { exercise -> links[exercise.id]?.firstOrNull()?.muscleGroup }
        .entries
        .sortedWith(compareBy(nullsLast()) { (group, _) -> group?.name })
        .map { (group, exercises) ->
            ExerciseSection(
                muscleGroup = group,
                exercises = exercises.map { exercise ->
                    LibraryExercise(
                        exercise = exercise,
                        muscleGroups = links[exercise.id].orEmpty(),
                        record = records[exercise.id],
                    )
                },
            )
        }

/** The equipment kinds worth offering as chips: the ones the catalogue actually contains, in the enum's own order. */
internal fun List<Exercise>.equipmentVocabulary(): List<EquipmentType> {
    val present = mapNotNullTo(mutableSetOf()) { it.equipmentType }
    return EquipmentType.entries.filter { it != EquipmentType.OTHER && it in present }
}
