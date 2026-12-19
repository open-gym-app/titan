package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** One session's roll-up. [totalVolume] is in milligram-reps. */
data class SessionTotalsRow(
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "total_sets")
    val totalSets: Int,
    @ColumnInfo(name = "total_volume")
    val totalVolume: Long,
    @ColumnInfo(name = "timed_seconds")
    val timedSeconds: Long,
    @ColumnInfo(name = "total_distance")
    val totalDistance: Long,
)
