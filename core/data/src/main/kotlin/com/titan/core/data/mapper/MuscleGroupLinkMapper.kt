package com.titan.core.data.mapper

import com.titan.core.data.db.entity.MuscleGroupEntity
import com.titan.core.data.db.projection.ExerciseMuscleGroupLinkRow
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import javax.inject.Inject

class MuscleGroupLinkMapper @Inject constructor() {

    fun toDomain(entity: MuscleGroupEntity): MuscleGroup =
        MuscleGroup(
            id = entity.id,
            name = entity.name,
            icon = entity.icon,
        )

    fun toDomain(row: ExerciseMuscleGroupLinkRow): ExerciseMuscleGroupLink =
        ExerciseMuscleGroupLink(
            muscleGroup = MuscleGroup(
                id = row.muscleGroupId,
                name = row.muscleGroupName,
                icon = row.muscleGroupIcon,
            ),
            isPrimary = row.isPrimary,
        )
}
