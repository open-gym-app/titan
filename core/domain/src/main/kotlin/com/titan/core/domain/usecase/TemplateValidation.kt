package com.titan.core.domain.usecase

import com.titan.core.domain.model.TemplateError
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.superset.Supersets
import kotlinx.coroutines.flow.first

/** Checks name and body, returning what to store. */
internal suspend fun TemplateRepository.validateTemplate(
    name: String,
    exercises: List<TemplateExerciseDraft>,
    selfId: Long = 0,
): Result<ValidTemplate> {
    val trimmed = name.trim()
    val grouped = exercises.withNormalizedSupersets()
    val supersetReason = Supersets
        .validate(grouped.map(TemplateExerciseDraft::supersetGroup))
        .reasonOrNull()

    val failure = when {
        trimmed.isEmpty() -> TemplateError.EmptyName
        exercises.isEmpty() -> TemplateError.NoExercises
        supersetReason != null -> TemplateError.InvalidSuperset(supersetReason)
        nameTaken(trimmed, selfId) -> TemplateError.DuplicateName(trimmed)
        else -> null
    }
    return failure?.let { Result.failure(it) }
        ?: Result.success(ValidTemplate(name = trimmed, exercises = grouped))
}

/**
 * The drafts with their grouping in canonical form — undersized groups dissolved, survivors renumbered — leaving every
 * other field alone.
 */
private fun List<TemplateExerciseDraft>.withNormalizedSupersets(): List<TemplateExerciseDraft> {
    val normalized = Supersets.normalize(map(TemplateExerciseDraft::supersetGroup))
    return mapIndexed { index, draft -> draft.copy(supersetGroup = normalized[index]) }
}

/** Whether a template other than [selfId] already carries [name]. */
private suspend fun TemplateRepository.nameTaken(
    name: String,
    selfId: Long,
): Boolean = getAll().first().any { it.id != selfId && it.name.equals(name, ignoreCase = true) }

/** Reads one template row, failing with [TemplateError.NotFound]. */
internal suspend fun TemplateRepository.loadTemplate(templateId: Long): Result<WorkoutTemplate> =
    getById(templateId).first()
        ?.let { Result.success(it) }
        ?: Result.failure(TemplateError.NotFound(templateId))
