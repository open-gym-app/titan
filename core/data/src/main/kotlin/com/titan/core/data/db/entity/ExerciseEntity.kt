package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exercise",
    indices = [
        Index("name"),
        Index("equipment_type"),
        Index("exercise_type"),
        Index("discipline"),
        // A movement is identified by name + equipment + (for machines) brand, so PRs
        // stay separate per machine. NULL brand doesn't collide with other NULLs, so
        // non-machine equipment (barbell, dumbbell, bodyweight...) is unaffected.
        Index(value = ["name", "equipment_type", "machine_brand"], unique = true),
    ],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "exercise_type", defaultValue = "STRENGTH")
    val exerciseType: String = "STRENGTH",
    @ColumnInfo(name = "discipline")
    val discipline: String? = null,
    @ColumnInfo(name = "equipment_type")
    val equipmentType: String? = null,
    @ColumnInfo(name = "machine_brand")
    val machineBrand: String? = null,
    @ColumnInfo(name = "mechanic_type")
    val mechanicType: String? = null,
    @ColumnInfo(name = "difficulty_level")
    val difficultyLevel: String? = null,
    @ColumnInfo(name = "is_unilateral", defaultValue = "0")
    val isUnilateral: Boolean = false,
    @ColumnInfo(name = "default_rest")
    val defaultRest: Long? = null,
    // The user's own remarks on this exercise ("the leg press here reads 20kg
    // light"), never written by the seed. Distinct from `instructions`, which is
    // the canonical how-to and is seeded: keeping a summary or a how-to here
    // would put the same text under two names.
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "instructions")
    val instructions: String? = null,
    @ColumnInfo(name = "is_custom", defaultValue = "0")
    val isCustom: Boolean = false,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    // A WorkoutActivity name: what a session of only this exercise is written to Health Connect
    // as. Written by the seed on the cardio rows Health Connect has a type for (and by
    // MIGRATION_1_2 and the version 1 backup upgrade on those rows of an older catalogue), null
    // on every other row; held here rather than looked up by name, so renaming the exercise
    // keeps it. Last, because MIGRATION_1_2 appends it to a version 1 table. See
    // Exercise.workoutActivity.
    @ColumnInfo(name = "workout_activity")
    val workoutActivity: String? = null,
)
