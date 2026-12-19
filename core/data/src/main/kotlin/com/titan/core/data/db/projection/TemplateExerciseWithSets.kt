package com.titan.core.data.db.projection

import androidx.room.Embedded
import androidx.room.Relation
import com.titan.core.data.db.entity.TemplateExerciseEntity
import com.titan.core.data.db.entity.TemplateSetEntity

/** One template exercise and the sets it plans. [sets] comes back unordered. */
data class TemplateExerciseWithSets(
    @Embedded val exercise: TemplateExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "template_exercise_id")
    val sets: List<TemplateSetEntity> = emptyList(),
)
