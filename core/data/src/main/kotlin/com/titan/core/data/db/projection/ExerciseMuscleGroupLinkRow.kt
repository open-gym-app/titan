package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** A `muscle_group` row joined to the row that links it to one exercise. */
data class ExerciseMuscleGroupLinkRow(
    @ColumnInfo(name = "muscle_group_id")
    val muscleGroupId: Long,
    @ColumnInfo(name = "muscle_group_name")
    val muscleGroupName: String,
    @ColumnInfo(name = "muscle_group_icon")
    val muscleGroupIcon: String?,
    @ColumnInfo(name = "is_primary")
    val isPrimary: Boolean,
)
