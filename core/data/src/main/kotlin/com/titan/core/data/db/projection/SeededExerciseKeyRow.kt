package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/** A seeded exercise's id and its catalogue key. */
data class SeededExerciseKeyRow(
    @ColumnInfo(name = "id")
    val id: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "equipment_type")
    val equipmentType: String,
)
