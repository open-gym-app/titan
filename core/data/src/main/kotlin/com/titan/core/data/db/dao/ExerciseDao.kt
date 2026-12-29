package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.TagEntity
import com.titan.core.data.db.projection.CatalogueMuscleGroupLinkRow
import com.titan.core.data.db.projection.ExerciseMuscleGroupLinkRow
import com.titan.core.data.db.projection.MobilityExerciseRow
import com.titan.core.data.db.projection.SeededExerciseKeyRow
import kotlinx.coroutines.flow.Flow

@Suppress("TooManyFunctions")
@Dao
interface ExerciseDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Query("DELETE FROM exercise WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM exercise ORDER BY name ASC")
    fun getAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE id = :id")
    fun getById(id: Long): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercise WHERE id IN (:ids)")
    suspend fun getByIds(ids: Collection<Long>): List<ExerciseEntity>

    /** The seeded exercises called any of [names]. Custom exercises are excluded. */
    @Query(
        """
        SELECT id, name, equipment_type FROM exercise
        WHERE name IN (:names) AND machine_brand IS NULL AND is_custom = 0
            AND equipment_type IS NOT NULL
        """,
    )
    suspend fun getSeededByName(names: Collection<String>): List<SeededExerciseKeyRow>

    @Query("SELECT * FROM exercise WHERE exercise_type = :type ORDER BY name ASC")
    fun getByType(type: String): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE equipment_type = :equipmentType ORDER BY name ASC")
    fun getByEquipmentType(equipmentType: String): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE name LIKE '%' || :query || '%' ORDER BY name ASC")
    fun searchByPartialName(query: String): Flow<List<ExerciseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addMuscleGroup(ref: ExerciseMuscleGroupEntity)

    @Query("DELETE FROM exercise_muscle_group WHERE exercise_id = :exerciseId AND muscle_group_id = :muscleGroupId")
    suspend fun removeMuscleGroup(
        exerciseId: Long,
        muscleGroupId: Long,
    )

    @Query("DELETE FROM exercise_muscle_group WHERE exercise_id = :exerciseId")
    suspend fun clearMuscleGroups(exerciseId: Long)

    /** The muscle groups [exerciseId] trains, with their `is_primary` flag, primary first and then by name. */
    @Query(
        """
        SELECT
            mg.id AS muscle_group_id,
            mg.name AS muscle_group_name,
            mg.icon AS muscle_group_icon,
            emg.is_primary AS is_primary
        FROM muscle_group mg
        INNER JOIN exercise_muscle_group emg ON mg.id = emg.muscle_group_id
        WHERE emg.exercise_id = :exerciseId
        ORDER BY emg.is_primary DESC, mg.name ASC
        """,
    )
    fun getMuscleGroupLinks(exerciseId: Long): Flow<List<ExerciseMuscleGroupLinkRow>>

    /** Every link in the catalogue in one query, ordered by exercise and then as [getMuscleGroupLinks] orders one. */
    @Query(
        """
        SELECT
            emg.exercise_id AS exercise_id,
            mg.id AS muscle_group_id,
            mg.name AS muscle_group_name,
            mg.icon AS muscle_group_icon,
            emg.is_primary AS is_primary
        FROM muscle_group mg
        INNER JOIN exercise_muscle_group emg ON mg.id = emg.muscle_group_id
        ORDER BY emg.exercise_id ASC, emg.is_primary DESC, mg.name ASC
        """,
    )
    fun getAllMuscleGroupLinks(): Flow<List<CatalogueMuscleGroupLinkRow>>

    /**
     * Every mobility movement, one row per prime mover, each saying whether it is tagged `DYNAMIC`. Ordered by name and
     * then muscle group.
     *
     * @param disciplines the `discipline` column values to admit — `STRETCHING` and `PLYOMETRICS`.
     * @param dynamicTag the name of the tag that marks a movement as dynamic.
     */
    @Query(
        """
        SELECT
            e.*,
            emg.muscle_group_id AS muscle_group_id,
            EXISTS (
                SELECT 1 FROM exercise_tag et
                INNER JOIN tag t ON t.id = et.tag_id
                WHERE et.exercise_id = e.id AND t.name = :dynamicTag
            ) AS is_dynamic
        FROM exercise e
        INNER JOIN exercise_muscle_group emg
            ON emg.exercise_id = e.id AND emg.is_primary = 1
        WHERE e.discipline IN (:disciplines)
        ORDER BY e.name ASC, emg.muscle_group_id ASC
        """,
    )
    fun getMobilityExercises(
        disciplines: List<String>,
        dynamicTag: String,
    ): Flow<List<MobilityExerciseRow>>

    /** Writes an exercise and its muscle links in one transaction. [links] are re-pointed at the inserted row. */
    @Transaction
    suspend fun insertWithMuscleGroups(
        exercise: ExerciseEntity,
        links: List<ExerciseMuscleGroupEntity>,
    ): Long {
        val exerciseId = insert(exercise)
        links.forEach { link -> addMuscleGroup(link.copy(exerciseId = exerciseId)) }
        return exerciseId
    }

    /** Rewrites an exercise and replaces its muscle links with [links], in one transaction. */
    @Transaction
    suspend fun updateWithMuscleGroups(
        exercise: ExerciseEntity,
        links: List<ExerciseMuscleGroupEntity>,
    ) {
        update(exercise)
        clearMuscleGroups(exercise.id)
        links.forEach { link -> addMuscleGroup(link.copy(exerciseId = exercise.id)) }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTag(ref: ExerciseTagEntity)

    @Query("DELETE FROM exercise_tag WHERE exercise_id = :exerciseId AND tag_id = :tagId")
    suspend fun removeTag(
        exerciseId: Long,
        tagId: Long,
    )

    @Query(
        """
        SELECT t.* FROM tag t
        INNER JOIN exercise_tag et ON t.id = et.tag_id
        WHERE et.exercise_id = :exerciseId
        ORDER BY t.name ASC
        """,
    )
    fun getTags(exerciseId: Long): Flow<List<TagEntity>>
}
