package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** What a record can be read off a set, with the session and the exercise it was performed in. */
data class ReplayedSetRow(
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: Long,
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "reps") val reps: Int?,
    @ColumnInfo(name = "weight") val weight: Long?,
    @ColumnInfo(name = "duration") val duration: Long?,
    @ColumnInfo(name = "distance") val distance: Long?,
    @ColumnInfo(name = "completed_at") val completedAt: Long,
)
