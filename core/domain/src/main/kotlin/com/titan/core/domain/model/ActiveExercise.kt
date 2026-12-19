package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * One exercise of an in-progress workout, with the sets logged against it so far.
 *
 * @property exerciseId the catalogue [Exercise] being performed.
 * @property sessionExerciseId the `session_exercise` row this draft entry was read from, or null for an exercise added
 *   to the running session but not yet written.
 * @property supersetGroup which superset this exercise belongs to, or null when it stands alone.
 * @property notes what the user typed against this exercise, or null.
 * @property sets every set on this exercise, completed or not, in the order they are shown.
 */
@Serializable
data class ActiveExercise(
    val exerciseId: Long,
    val sessionExerciseId: Long? = null,
    val supersetGroup: Int? = null,
    val notes: String? = null,
    val sets: List<ActiveSet> = emptyList(),
) {
    init {
        require(exerciseId > 0) { "an active exercise references a catalogue exercise, was $exerciseId" }
    }

    /** The sets the user has ticked off, which are the ones any figure counts. */
    val completedSets: List<ActiveSet> get() = sets.filter { it.isCompleted }
}
