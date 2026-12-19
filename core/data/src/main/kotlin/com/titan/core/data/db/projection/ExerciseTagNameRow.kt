package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** One tag on one exercise, by the tag's name. */
data class ExerciseTagNameRow(
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "tag_name")
    val tagName: String,
)
