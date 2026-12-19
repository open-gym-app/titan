package com.titan.core.data.db.projection

import androidx.room.ColumnInfo
import androidx.room.Embedded

/** One [ExerciseMuscleGroupLinkRow] and the exercise it belongs to. */
data class CatalogueMuscleGroupLinkRow(
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @Embedded
    val link: ExerciseMuscleGroupLinkRow,
)
