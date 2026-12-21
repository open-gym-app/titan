package com.titan.core.domain.usecase

import com.titan.core.domain.model.TemplateError
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplatePlan
import com.titan.core.domain.repository.TemplateRepository
import kotlinx.coroutines.flow.first

/** Reads out the plan a template holds — its name, and its exercises ordered by position. */
class ApplyTemplateUseCase(private val templateRepository: TemplateRepository) {

    suspend operator fun invoke(templateId: Long): Result<TemplatePlan> {
        val template = templateRepository.loadTemplate(templateId)
            .getOrElse { return Result.failure(it) }

        val exercises = templateRepository.getExercises(templateId).first()
            .sortedBy(TemplateExercise::position)

        return if (exercises.isEmpty()) {
            Result.failure(TemplateError.NoExercises)
        } else {
            Result.success(
                TemplatePlan(templateId = templateId, name = template.name, exercises = exercises),
            )
        }
    }
}
