package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workout_template")
data class WorkoutTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    /** A [com.titan.core.domain.model.TemplateCategory] name, or NULL. */
    @ColumnInfo(name = "category")
    val category: String? = null,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
)
