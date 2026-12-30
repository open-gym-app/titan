package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "workout_session",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["template_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("is_in_progress"),
        Index("created_at"),
        Index("completed_at", "is_in_progress", "health_connect_id"),
        Index("last_active_at"),
        Index("template_id", "created_at"),
        Index(value = ["health_connect_id"], unique = true),
    ],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "template_id")
    val templateId: Long? = null,
    @ColumnInfo(name = "name")
    val name: String? = null,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long? = null,
    @ColumnInfo(name = "is_in_progress", defaultValue = "1")
    val isInProgress: Boolean = true,
    @ColumnInfo(name = "last_active_at")
    val lastActiveAt: Long,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "calories")
    val calories: Int? = null,
    @ColumnInfo(name = "rating")
    val rating: Int? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "health_connect_id")
    val healthConnectId: String? = null,
    /** A [com.titan.core.domain.model.WorkoutActivity] name, for an imported session only. */
    @ColumnInfo(name = "health_connect_activity")
    val healthConnectActivity: String? = null,
    /** A [com.titan.core.domain.model.CalorieSource] name, or null for no figure or an unknown origin. */
    @ColumnInfo(name = "calories_source")
    val caloriesSource: String? = null,
    /** Beats per minute, read from Health Connect. */
    @ColumnInfo(name = "heart_rate_avg")
    val heartRateAvg: Int? = null,
    /** Beats per minute, read from Health Connect. */
    @ColumnInfo(name = "heart_rate_max")
    val heartRateMax: Int? = null,
    /** Whether the session came from another app's export file. */
    @ColumnInfo(name = "imported_from_file", defaultValue = "0")
    val importedFromFile: Boolean = false,
)
