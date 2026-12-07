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
        Index("last_active_at"),
        Index("template_id"),
        // Unique, and what makes a second import of the same record a no-op even when two
        // imports race: `INSERT OR IGNORE` keeps whichever lands first. NULL for every session
        // logged here, and SQLite treats NULLs as distinct, so those never collide.
        Index(value = ["health_connect_id"], unique = true),
    ],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "template_id")
    val templateId: Long? = null,
    /** Nullable on purpose — see [com.titan.core.domain.model.WorkoutSession.name]. */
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
    /** See [com.titan.core.domain.model.WorkoutSession.healthConnectId]. */
    @ColumnInfo(name = "health_connect_id")
    val healthConnectId: String? = null,
    /**
     * A [com.titan.core.domain.model.WorkoutActivity] name, for an imported session only. See
     * [com.titan.core.domain.model.WorkoutSession.healthConnectActivity].
     */
    @ColumnInfo(name = "health_connect_activity")
    val healthConnectActivity: String? = null,
    /**
     * A [com.titan.core.domain.model.CalorieSource] name, or null for no figure or one of unknown
     * origin. At the end of the table rather than beside `calories` because version 2 adds it to a
     * version 1 table, and `ALTER TABLE` can only append.
     */
    @ColumnInfo(name = "calories_source")
    val caloriesSource: String? = null,
    /**
     * The average heart rate over the session, in beats per minute, read from Health Connect. See
     * [com.titan.core.domain.model.WorkoutSession.heartRateAvg]. At the end of the table for
     * [caloriesSource]'s reason.
     */
    @ColumnInfo(name = "heart_rate_avg")
    val heartRateAvg: Int? = null,
    /** The highest heart rate over the session, in beats per minute, beside [heartRateAvg]. */
    @ColumnInfo(name = "heart_rate_max")
    val heartRateMax: Int? = null,
    /**
     * Whether the session came from another app's export file. See
     * [com.titan.core.domain.model.WorkoutSession.importedFromFile]. At the end of the table for
     * [caloriesSource]'s reason, with a default so the `ALTER TABLE` that adds it can be `NOT NULL`.
     */
    @ColumnInfo(name = "imported_from_file", defaultValue = "0")
    val importedFromFile: Boolean = false,
)
