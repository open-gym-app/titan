package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * One set of an in-progress workout as it stands on screen, saved.
 *
 * @property id the `workout_set` row this draft entry was read from, or null for a set the user has typed but that has
 *   not been written yet.
 * @property isCompleted whether the user has ticked the set off.
 * @property completedAt when the set was ticked off, epoch millis UTC, or null while it is not yet completed.
 */
@Serializable
data class ActiveSet(
    val id: Long? = null,
    val reps: Int? = null,
    val weight: Long? = null,
    val duration: Long? = null,
    val distance: Long? = null,
    val heartRateAvg: Int? = null,
    val heartRateMax: Int? = null,
    val elevationGain: Long? = null,
    val steps: Int? = null,
    val restAfter: Long? = null,
    val rpe: Int? = null,
    val setType: SetType = SetType.NORMAL,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val notes: String? = null,
) {
    init {
        require(rpe == null || rpe in WorkoutSet.RPE_MIN..WorkoutSet.RPE_MAX) {
            "rpe must be within ${WorkoutSet.RPE_MIN}..${WorkoutSet.RPE_MAX} (RPE x 10), was $rpe"
        }
        require(!isCompleted || completedAt != null) { "a completed set records when it was completed" }
    }
}
