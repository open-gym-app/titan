package com.titan.core.data.mapper

import com.titan.core.data.db.entity.TemplateExerciseEntity
import com.titan.core.data.db.entity.TemplateSetEntity
import com.titan.core.data.db.projection.TemplateExerciseWithSets
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft
import javax.inject.Inject

class TemplateExerciseMapper @Inject constructor() {

    /** One exercise and its sets, sorted. */
    fun toDomain(row: TemplateExerciseWithSets): TemplateExercise =
        TemplateExercise(
            id = row.exercise.id,
            templateId = row.exercise.templateId,
            exerciseId = row.exercise.exerciseId,
            position = row.exercise.position,
            supersetGroup = row.exercise.supersetGroup,
            sets = row.sets.sortedBy(TemplateSetEntity::setNumber).map(::toDomain),
            notes = row.exercise.notes,
        )

    /**
     * [drafts] as the rows of [templateId], numbered from position 0, each set from 1. The DAO stamps ids that don't
     * exist yet.
     */
    fun toEntities(
        templateId: Long,
        drafts: List<TemplateExerciseDraft>,
    ): List<TemplateExerciseWithSets> =
        drafts.mapIndexed { position, draft ->
            TemplateExerciseWithSets(
                exercise = TemplateExerciseEntity(
                    templateId = templateId,
                    exerciseId = draft.exerciseId,
                    position = position,
                    supersetGroup = draft.supersetGroup,
                    notes = draft.notes,
                ),
                sets = draft.sets.mapIndexed { index, set ->
                    TemplateSetEntity(
                        templateExerciseId = 0,
                        setNumber = index + 1,
                        setType = set.setType.name,
                        reps = set.reps,
                        weight = set.weight,
                        duration = set.duration,
                        distance = set.distance,
                    )
                },
            )
        }

    /** An unknown `set_type` reads as [SetType.NORMAL]. */
    private fun toDomain(entity: TemplateSetEntity): PlannedSet =
        PlannedSet(
            setType = decodeEnum<SetType>(entity.setType) ?: SetType.NORMAL,
            reps = entity.reps,
            weight = entity.weight,
            duration = entity.duration,
            distance = entity.distance,
        )
}
