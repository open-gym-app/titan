package com.titan.core.domain.usecase

import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.TemplateRepository

/** Saves a new exercise sequence under [name]. */
class CreateTemplateUseCase(private val templateRepository: TemplateRepository) {

    suspend operator fun invoke(
        name: String,
        exercises: List<TemplateExerciseDraft>,
        category: TemplateCategory? = null,
        icon: String? = null,
    ): Result<WorkoutTemplate> {
        val valid = templateRepository.validateTemplate(name, exercises)
            .getOrElse { return Result.failure(it) }

        val template = WorkoutTemplate(name = valid.name, category = category, icon = icon)
        val id = templateRepository.insert(template, valid.exercises)
        return Result.success(template.copy(id = id))
    }
}
