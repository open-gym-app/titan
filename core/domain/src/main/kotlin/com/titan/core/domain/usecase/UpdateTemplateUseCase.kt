package com.titan.core.domain.usecase

import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.TemplateRepository

/** Rewrites an existing template: its name, its category, its icon, and its whole exercise list. */
class UpdateTemplateUseCase(private val templateRepository: TemplateRepository) {

    suspend operator fun invoke(
        templateId: Long,
        name: String,
        exercises: List<TemplateExerciseDraft>,
        category: TemplateCategory? = null,
        icon: String? = null,
    ): Result<WorkoutTemplate> {
        templateRepository.loadTemplate(templateId)
            .getOrElse { return Result.failure(it) }

        val valid = templateRepository.validateTemplate(name, exercises, selfId = templateId)
            .getOrElse { return Result.failure(it) }

        val updated = WorkoutTemplate(
            id = templateId,
            name = valid.name,
            category = category,
            icon = icon,
        )
        templateRepository.update(updated, valid.exercises)
        return Result.success(updated)
    }
}
