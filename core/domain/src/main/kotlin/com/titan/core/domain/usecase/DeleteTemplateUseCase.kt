package com.titan.core.domain.usecase

import com.titan.core.domain.repository.TemplateRepository

/** Removes a template and, by cascade, its exercises. */
class DeleteTemplateUseCase(private val templateRepository: TemplateRepository) {

    suspend operator fun invoke(templateId: Long): Result<Unit> {
        templateRepository.loadTemplate(templateId)
            .getOrElse { return Result.failure(it) }

        templateRepository.delete(templateId)
        return Result.success(Unit)
    }
}
