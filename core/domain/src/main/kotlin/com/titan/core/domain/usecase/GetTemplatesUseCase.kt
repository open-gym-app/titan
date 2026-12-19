package com.titan.core.domain.usecase

import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.TemplateRepository
import kotlinx.coroutines.flow.Flow

/** The saved templates, ordered by name, re-emitted on every template write. */
class GetTemplatesUseCase(private val templateRepository: TemplateRepository) {

    operator fun invoke(): Flow<List<WorkoutTemplate>> = templateRepository.getAll()
}
