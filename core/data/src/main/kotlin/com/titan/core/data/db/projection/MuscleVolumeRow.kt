package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * What one muscle group was trained over a date range. [totalVolume] credits every linked muscle with the whole volume;
 * [weightedVolume] credits a secondary link with half.
 */
data class MuscleVolumeRow(
    @ColumnInfo(name = "muscle_group_id")
    val muscleGroupId: Long,
    @ColumnInfo(name = "muscle_group_name")
    val muscleGroupName: String,
    @ColumnInfo(name = "total_volume")
    val totalVolume: Long,
    @ColumnInfo(name = "weighted_volume")
    val weightedVolume: Long,
    /** How many completed sets credited this group, each once. */
    @ColumnInfo(name = "set_count")
    val setCount: Int,
    /** Whether any of the sets worked this group as a prime mover. */
    @ColumnInfo(name = "worked_directly")
    val workedDirectly: Boolean,
)
