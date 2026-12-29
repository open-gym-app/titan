package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * One exercise of a session as the caller supplies it, before the rows exist.
 *
 * @property sets the sets the session opens with, in order.
 * @property templateExerciseId the `template_exercise` row this came from, or null for an exercise the user picked
 *   themselves.
 */
@Serializable
data class SessionExerciseDraft(
    val exerciseId: Long,
    val supersetGroup: Int? = null,
    val templateExerciseId: Long? = null,
    val notes: String? = null,
    val sets: List<PlannedSet> = emptyList(),
)
