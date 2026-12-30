package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * What the completed sets of one exercise add up to over a span of weeks, finished sessions only. Derived, written only
 * by [com.titan.core.data.db.TrainingRollup].
 *
 * @property span one, 16 or 256 weeks, numbered by [com.titan.core.data.db.WeekSpans].
 * @property workingSetCount the sets that are not warm-ups.
 * @property halvedVolume the volume with each set's halved and truncated, which a secondary muscle is credited with.
 * @property lastFinishedAt when the last session holding a working set finished, or null for warm-ups alone.
 */
@Entity(tableName = "exercise_span", primaryKeys = ["span", "exercise_id"])
data class ExerciseSpanEntity(
    @ColumnInfo(name = "span")
    val span: Long,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "set_count")
    val setCount: Int,
    @ColumnInfo(name = "working_set_count")
    val workingSetCount: Int,
    @ColumnInfo(name = "volume")
    val volume: Long,
    @ColumnInfo(name = "halved_volume")
    val halvedVolume: Long,
    @ColumnInfo(name = "last_finished_at")
    val lastFinishedAt: Long?,
)
