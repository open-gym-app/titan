package com.titan.core.data.mapper

import com.titan.core.data.db.entity.WorkoutTemplateEntity
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.WorkoutTemplate
import javax.inject.Inject

class TemplateMapper @Inject constructor() {

    fun toDomain(entity: WorkoutTemplateEntity): WorkoutTemplate =
        WorkoutTemplate(
            id = entity.id,
            name = entity.name,
            category = decodeEnum<TemplateCategory>(entity.category),
            icon = entity.icon,
        )

    fun toEntity(template: WorkoutTemplate): WorkoutTemplateEntity =
        WorkoutTemplateEntity(
            id = template.id,
            name = template.name,
            category = template.category?.name,
            icon = template.icon,
        )
}
