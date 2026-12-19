package com.titan.core.data.db.projection

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.titan.core.data.db.entity.WorkoutSetEntity

/** One set of a previous session, with the catalogue exercise it was performed on. */
data class PreviousSetRow(
    @Embedded
    val set: WorkoutSetEntity,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
)
