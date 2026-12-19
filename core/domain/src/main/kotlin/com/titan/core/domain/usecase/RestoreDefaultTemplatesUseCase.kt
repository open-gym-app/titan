package com.titan.core.domain.usecase

import com.titan.core.domain.model.DefaultTemplateName
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.DefaultTemplateCatalogue
import com.titan.core.domain.repository.TemplateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Puts back the default templates the user has deleted, and leaves the rest alone. */
class RestoreDefaultTemplatesUseCase(
    private val catalogue: DefaultTemplateCatalogue,
    private val templateRepository: TemplateRepository,
    private val createTemplate: CreateTemplateUseCase,
) {

    /**
     * The names of the defaults that restoring would add, in the order the app defines them, re-emitted whenever a
     * template is written. Empty when every default is present.
     */
    fun observeMissing(): Flow<List<DefaultTemplateName>> =
        templateRepository.getAll().map { existing ->
            catalogue.getNames().filterNot { it.isTakenIn(existing) }
        }

    /** Creates every missing default, returning how many were added. */
    suspend operator fun invoke(): Result<Int> {
        val existing = templateRepository.getAll().first()
        val missing = catalogue.getAll().filterNot { it.name.isTakenIn(existing) }
        for (default in missing) {
            createTemplate(
                name = default.name.current,
                exercises = default.exercises,
                category = default.category,
            ).onFailure { return Result.failure(it) }
        }
        val unresolved = catalogue.getNames().count { !it.isTakenIn(existing) } - missing.size
        if (unresolved > 0) {
            val reason = "$unresolved missing defaults name exercises not in the catalogue"
            return Result.failure(IllegalStateException(reason))
        }
        return Result.success(missing.size)
    }

    private fun DefaultTemplateName.isTakenIn(existing: List<WorkoutTemplate>): Boolean =
        everyLanguage.any { candidate ->
            val name = candidate.trim()
            existing.any { it.name.equals(name, ignoreCase = true) }
        }
}
