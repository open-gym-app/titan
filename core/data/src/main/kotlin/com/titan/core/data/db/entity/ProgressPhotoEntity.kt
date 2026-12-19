package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One progress photo. [fileName] is a name inside the private photo directory, never a path. Not exported. */
@Entity(
    tableName = "progress_photo",
    indices = [Index("taken_at"), Index(value = ["file_name"], unique = true)],
)
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "taken_at")
    val takenAt: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
