package com.titan.core.data.db.projection

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.titan.core.data.db.entity.WorkoutSetEntity

/** A set with the three things about its exercise the Health Connect segment is told from. */
data class PerformedSetRow(
    @Embedded
    val set: WorkoutSetEntity,
    @ColumnInfo(name = "exercise_name")
    val exerciseName: String,
    @ColumnInfo(name = "exercise_discipline")
    val discipline: String?,
    @ColumnInfo(name = "exercise_activity")
    val workoutActivity: String?,
)
