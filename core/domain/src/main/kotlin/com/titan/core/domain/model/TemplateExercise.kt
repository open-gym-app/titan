package com.titan.core.domain.model

/**
 * One exercise of a saved template, in the order it is laid out, with the sets it plans.
 *
 * @property sets what to perform, in order.
 * @property supersetGroup which superset this exercise belongs to within its template, or null when it stands alone.
 */
data class TemplateExercise(
    val id: Long = 0,
    val templateId: Long,
    override val exerciseId: Long,
    val position: Int,
    override val supersetGroup: Int? = null,
    override val sets: List<PlannedSet> = emptyList(),
    val notes: String? = null,
) : PlannedExercise
