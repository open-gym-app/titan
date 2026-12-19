package com.titan.core.domain.usecase

import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.template.TemplateDuration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The saved templates as a list renders them: name, category, exercise count and the estimated duration, re-emitted
 * whenever any of the four inputs changes.
 */
class GetTemplateSummariesUseCase(
    private val templateRepository: TemplateRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val exerciseRepository: ExerciseRepository,
) {

    operator fun invoke(): Flow<List<TemplateSummary>> =
        combine(
            templateRepository.getAll(),
            templateRepository.getAllExercises(),
            userPreferencesRepository.observe(),
            exerciseRepository.getAll(),
        ) { templates, exercises, preferences, catalogue ->
            val byTemplate = exercises.groupBy(TemplateExercise::templateId)
            val byId = catalogue.associateBy { it.id }

            templates.map { template ->
                val body = byTemplate[template.id].orEmpty().sortedBy(TemplateExercise::position)

                TemplateSummary(
                    template = template,
                    exerciseCount = body.size,
                    estimatedDuration = TemplateDuration.estimate(
                        exercises = body,
                        defaultRest = preferences.defaultRestDuration,
                        catalogue = byId,
                    ),
                )
            }
        }
}
