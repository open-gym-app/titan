package com.titan.core.data.db.projection

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.titan.core.data.db.entity.WorkoutSetEntity

/** A set with the session and the exercise it was performed in. */
data class ReplayedSetRow(
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @Embedded
    val set: WorkoutSetEntity,
)
