package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * One session's worth of one exercise, rolled up in SQL.
 *
 * @property sessionId the session the exercise was performed in.
 * @property finishedAt when the **session** was closed out, epoch millis.
 * @property setCount completed working sets.
 * @property totalVolume `weight × reps` over those sets, in milligram-reps.
 * @property firstSetAt the earliest set stamp of the attempt, epoch millis.
 * @property topSetWeight the heaviest set's weight in milligrams, or null for an attempt of bodyweight or timed work.
 * @property topSetReps that same set's reps, or null where it recorded none.
 */
data class ExerciseAttemptRow(
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "finished_at")
    val finishedAt: Long,
    @ColumnInfo(name = "set_count")
    val setCount: Int,
    @ColumnInfo(name = "total_volume")
    val totalVolume: Long,
    @ColumnInfo(name = "timed_seconds")
    val timedSeconds: Long,
    @ColumnInfo(name = "total_distance")
    val totalDistance: Long,
    @ColumnInfo(name = "first_set_at")
    val firstSetAt: Long,
    @ColumnInfo(name = "top_weight")
    val topSetWeight: Long?,
    @ColumnInfo(name = "top_reps")
    val topSetReps: Int?,
    @ColumnInfo(name = "top_duration")
    val topSetDuration: Long?,
    @ColumnInfo(name = "top_distance")
    val topSetDistance: Long?,
)
