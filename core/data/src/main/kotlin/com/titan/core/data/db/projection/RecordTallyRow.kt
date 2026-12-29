package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * How many records were broken over a date range, and across how many exercises.
 *
 * @property recordCount rows achieved in the range.
 * @property exerciseCount distinct exercises those rows belong to.
 */
data class RecordTallyRow(
    @ColumnInfo(name = "record_count")
    val recordCount: Int,
    @ColumnInfo(name = "exercise_count")
    val exerciseCount: Int,
)
