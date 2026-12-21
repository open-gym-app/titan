package com.titan.core.domain.model

/**
 * A template read out as the plan for a session that has not been started yet.
 *
 * @property templateId the template this was read from, which the session records.
 * @property name the template's name at apply time.
 * @property exercises the template's exercises, ordered by position, each with the sets it plans.
 */
data class TemplatePlan(
    val templateId: Long,
    val name: String,
    val exercises: List<TemplateExercise>,
)
