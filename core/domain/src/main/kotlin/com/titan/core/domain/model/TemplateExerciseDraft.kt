package com.titan.core.domain.model

/** One exercise of a template as the caller supplies it, before it is stored. */
data class TemplateExerciseDraft(
    override val exerciseId: Long,
    /** What to perform, in order. */
    override val sets: List<PlannedSet> = emptyList(),
    val notes: String? = null,
    override val supersetGroup: Int? = null,
) : PlannedExercise
