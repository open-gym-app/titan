package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** One week's distinct training days and session count. [weekStartEpochDay] is a Monday, UTC. */
data class WeeklyTrainingRow(
    @ColumnInfo(name = "week_start")
    val weekStartEpochDay: Long,
    @ColumnInfo(name = "training_days")
    val trainingDays: Int,
    @ColumnInfo(name = "session_count")
    val sessionCount: Int,
)
