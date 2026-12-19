package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One set a template plans: [weight] in milligrams, [duration] in seconds, [distance] in centimetres. */
@Entity(
    tableName = "template_set",
    foreignKeys = [
        ForeignKey(
            entity = TemplateExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["template_exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("template_exercise_id"),
        Index(value = ["template_exercise_id", "set_number"], unique = true),
    ],
)
data class TemplateSetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "template_exercise_id")
    val templateExerciseId: Long,
    /** 1-based and contiguous within one exercise. */
    @ColumnInfo(name = "set_number")
    val setNumber: Int,
    /** A [com.titan.core.domain.model.SetType] name, read back leniently. */
    @ColumnInfo(name = "set_type", defaultValue = "NORMAL")
    val setType: String = "NORMAL",
    @ColumnInfo(name = "reps")
    val reps: Int? = null,
    /** Milligrams. */
    @ColumnInfo(name = "weight")
    val weight: Long? = null,
    /** Seconds. */
    @ColumnInfo(name = "duration")
    val duration: Long? = null,
    /** Centimetres. */
    @ColumnInfo(name = "distance")
    val distance: Long? = null,
)
