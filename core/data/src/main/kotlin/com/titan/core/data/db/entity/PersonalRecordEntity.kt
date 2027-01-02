package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A personal record, deleted with the set that achieved it. `weight` holds milligram-reps on a `MAX_VOLUME` row. */
@Entity(
    tableName = "personal_record",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WorkoutSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["workout_set_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["exercise_id", "pr_type", "achieved_at"]),
        Index("workout_set_id"),
        Index("achieved_at"),
    ],
)
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "workout_set_id")
    val workoutSetId: Long,
    @ColumnInfo(name = "pr_type")
    val prType: String,
    @ColumnInfo(name = "weight")
    val weight: Long? = null,
    @ColumnInfo(name = "reps")
    val reps: Int? = null,
    @ColumnInfo(name = "distance")
    val distance: Long? = null,
    @ColumnInfo(name = "duration")
    val duration: Long? = null,
    @ColumnInfo(name = "estimated_1rm")
    val estimated1Rm: Long? = null,
    @ColumnInfo(name = "achieved_at")
    val achievedAt: Long,
)
