package com.titan.core.data.db.projection

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.titan.core.data.db.entity.ExerciseEntity

/**
 * One mobility exercise joined to one of its prime movers; two prime movers are two rows.
 *
 * @property muscleGroupId the `muscle_group` row this exercise moves as the prime mover.
 */
data class MobilityExerciseRow(
    @Embedded
    val exercise: ExerciseEntity,
    @ColumnInfo(name = "muscle_group_id")
    val muscleGroupId: Long,
    @ColumnInfo(name = "is_dynamic")
    val isDynamic: Boolean,
)
