package com.titan.feature.history.template

import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft

/** A stored template's exercises, in position order, as the drafts a write takes. */
internal fun List<TemplateExercise>.toDrafts(): List<TemplateExerciseDraft> =
    map { exercise ->
        TemplateExerciseDraft(
            exerciseId = exercise.exerciseId,
            sets = exercise.sets,
            notes = exercise.notes,
            supersetGroup = exercise.supersetGroup,
        )
    }
