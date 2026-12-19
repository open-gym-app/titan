package com.titan.core.data.db.projection

import androidx.room.ColumnInfo
import androidx.room.Embedded

/**
 * One row of the records list.
 *
 * @property previousValue the figure the record beat, in the kind's own unit — whole nanoseconds per centimetre for a
 *   `BEST_PACE`, see `paceOf` — or **null** when it is the first of its kind for that exercise.
 * @property exerciseName the exercise's name, or **null** when it has been removed from the catalogue since.
 * @property isRecent whether the record was set in the most recently finished session, as `1` or `0` — SQLite has no
 *   boolean and Room maps the integer for us.
 */
data class PersonalRecordEntryRow(
    @Embedded
    val record: PersonalRecordColumns,
    @ColumnInfo(name = "previous_value")
    val previousValue: Long?,
    @ColumnInfo(name = "exercise_name")
    val exerciseName: String?,
    @ColumnInfo(name = "is_recent")
    val isRecent: Boolean,
)

/** The `personal_record` columns the list needs, named as [PersonalRecordEntity] names them for `@Embedded`. */
data class PersonalRecordColumns(
    val id: Long,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "workout_set_id")
    val workoutSetId: Long,
    @ColumnInfo(name = "pr_type")
    val prType: String,
    val weight: Long?,
    val reps: Int?,
    val distance: Long?,
    val duration: Long?,
    @ColumnInfo(name = "estimated_1rm")
    val estimated1Rm: Long?,
    @ColumnInfo(name = "achieved_at")
    val achievedAt: Long,
)
