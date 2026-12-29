package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * One exercise the user has logged.
 *
 * @property exerciseId the catalogue row.
 * @property name its name, carried along.
 * @property setCount completed working sets, all-time.
 * @property lastPerformedAt when the most recent session holding it was closed out, epoch millis.
 */
data class TrainedExerciseRow(
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "set_count")
    val setCount: Int,
    @ColumnInfo(name = "last_performed_at")
    val lastPerformedAt: Long,
)
