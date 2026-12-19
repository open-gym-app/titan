package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * One set as a plan says it should be performed: what kind of set it is, and the figures a lifter reads off it.
 *
 * @property setType what kind of set this is.
 * @property reps how many, or null where the plan declines to say.
 * @property weight in milligrams, matching [WorkoutSet.weight], or null for a set planned without one.
 * @property duration in seconds, matching [WorkoutSet.duration], or null.
 * @property distance in centimetres, matching [WorkoutSet.distance], or null.
 */
@Serializable
data class PlannedSet(
    val setType: SetType = SetType.NORMAL,
    val reps: Int? = null,
    val weight: Long? = null,
    val duration: Long? = null,
    val distance: Long? = null,
)
