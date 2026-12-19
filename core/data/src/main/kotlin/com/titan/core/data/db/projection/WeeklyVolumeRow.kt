package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** One week's volume in milligram-reps. [weekStartEpochDay] is a Monday, UTC. */
data class WeeklyVolumeRow(
    @ColumnInfo(name = "week_start")
    val weekStartEpochDay: Long,
    @ColumnInfo(name = "total_volume")
    val totalVolume: Long,
)
