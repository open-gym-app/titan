package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * One exercise done in one session, by discipline and activity, produced by
 * [com.titan.core.data.db.dao.WorkoutSessionDao.getPerformedExercises].
 *
 * @property discipline a [com.titan.core.domain.model.Discipline] name, or null for an exercise
 *   that has none.
 * @property workoutActivity a [com.titan.core.domain.model.WorkoutActivity] name, or null for an
 *   exercise that has none.
 */
data class PerformedExerciseRow(
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "discipline")
    val discipline: String?,
    @ColumnInfo(name = "workout_activity")
    val workoutActivity: String?,
)
