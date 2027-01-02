package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * What the sessions finished in one week add up to. Derived, written only by [com.titan.core.data.db.TrainingRollup].
 *
 * @property week the week's number, 0 being the one that holds 1970-01-01.
 * @property volume in milligram-reps, or null when no set was completed.
 */
@Entity(tableName = "training_week")
data class TrainingWeekEntity(
    @PrimaryKey
    @ColumnInfo(name = "week")
    val week: Long,
    @ColumnInfo(name = "volume")
    val volume: Long?,
    @ColumnInfo(name = "training_days")
    val trainingDays: Int,
    @ColumnInfo(name = "session_count")
    val sessionCount: Int,
    @ColumnInfo(name = "training_millis")
    val trainingMillis: Long,
)
