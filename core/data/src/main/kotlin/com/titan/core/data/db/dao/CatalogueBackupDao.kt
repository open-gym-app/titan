package com.titan.core.data.db.dao

import androidx.room.Insert
import androidx.room.Query
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.MuscleGroupEntity
import com.titan.core.data.db.entity.TagEntity

/**
 * Whole-table reads, inserts and deletes over the exercise library, for backup only. Reads are ordered by primary key.
 * Deletes are queries.
 */
interface CatalogueBackupDao {

    @Query("SELECT * FROM muscle_group ORDER BY id LIMIT :limit OFFSET :offset")
    suspend fun readMuscleGroups(
        limit: Int,
        offset: Int,
    ): List<MuscleGroupEntity>

    @Insert
    suspend fun insertMuscleGroups(rows: List<MuscleGroupEntity>)

    @Query("DELETE FROM muscle_group")
    suspend fun deleteMuscleGroups()

    @Query("SELECT * FROM tag ORDER BY id LIMIT :limit OFFSET :offset")
    suspend fun readTags(
        limit: Int,
        offset: Int,
    ): List<TagEntity>

    @Insert
    suspend fun insertTags(rows: List<TagEntity>)

    @Query("DELETE FROM tag")
    suspend fun deleteTags()

    @Query("SELECT * FROM exercise ORDER BY id LIMIT :limit OFFSET :offset")
    suspend fun readExercises(
        limit: Int,
        offset: Int,
    ): List<ExerciseEntity>

    @Insert
    suspend fun insertExercises(rows: List<ExerciseEntity>)

    @Query("DELETE FROM exercise")
    suspend fun deleteExercises()

    @Query(
        "SELECT * FROM exercise_muscle_group ORDER BY exercise_id, muscle_group_id LIMIT :limit OFFSET :offset",
    )
    suspend fun readExerciseMuscleGroups(
        limit: Int,
        offset: Int,
    ): List<ExerciseMuscleGroupEntity>

    @Insert
    suspend fun insertExerciseMuscleGroups(rows: List<ExerciseMuscleGroupEntity>)

    @Query("DELETE FROM exercise_muscle_group")
    suspend fun deleteExerciseMuscleGroups()

    @Query("SELECT * FROM exercise_tag ORDER BY exercise_id, tag_id LIMIT :limit OFFSET :offset")
    suspend fun readExerciseTags(
        limit: Int,
        offset: Int,
    ): List<ExerciseTagEntity>

    @Insert
    suspend fun insertExerciseTags(rows: List<ExerciseTagEntity>)

    @Query("DELETE FROM exercise_tag")
    suspend fun deleteExerciseTags()
}
