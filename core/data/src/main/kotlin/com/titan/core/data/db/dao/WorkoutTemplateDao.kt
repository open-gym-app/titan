package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.titan.core.data.db.entity.TemplateExerciseEntity
import com.titan.core.data.db.entity.TemplateSetEntity
import com.titan.core.data.db.entity.WorkoutTemplateEntity
import com.titan.core.data.db.projection.TemplateExerciseWithSets
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutTemplateDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(template: WorkoutTemplateEntity): Long

    /** Returns the number of rows changed: 0 when `template.id` matches nothing. */
    @Update
    suspend fun update(template: WorkoutTemplateEntity): Int

    @Query("DELETE FROM workout_template WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM workout_template ORDER BY name ASC")
    fun getAll(): Flow<List<WorkoutTemplateEntity>>

    @Query("SELECT * FROM workout_template WHERE id = :id")
    fun getById(id: Long): Flow<WorkoutTemplateEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExercise(templateExercise: TemplateExerciseEntity): Long

    @Update
    suspend fun updateExercise(templateExercise: TemplateExerciseEntity)

    @Query("DELETE FROM template_exercise WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    /** The sets of one exercise, numbered from 1 in the order they are performed. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSets(sets: List<TemplateSetEntity>)

    @Transaction
    @Query("SELECT * FROM template_exercise WHERE template_id = :templateId ORDER BY position ASC")
    fun getExercises(templateId: Long): Flow<List<TemplateExerciseWithSets>>

    /** Every template's exercises, ordered by template and then position. */
    @Transaction
    @Query("SELECT * FROM template_exercise ORDER BY template_id ASC, position ASC")
    fun getAllExercises(): Flow<List<TemplateExerciseWithSets>>

    @Query("DELETE FROM template_exercise WHERE template_id = :templateId")
    suspend fun deleteExercises(templateId: Long)

    /**
     * Stores [template] and its [exercises] in one transaction, filling in the generated ids, and returns the template
     * id.
     */
    @Transaction
    suspend fun insertWithExercises(
        template: WorkoutTemplateEntity,
        exercises: List<TemplateExerciseWithSets>,
    ): Long {
        val templateId = insert(template)
        insertBodies(templateId, exercises)
        return templateId
    }

    /**
     * Replaces `template.id`'s row and its whole exercise list in one transaction; a no-op when the id is absent. The
     * delete sets `session_exercise.template_exercise_id` to null on past sessions.
     */
    @Transaction
    suspend fun updateWithExercises(
        template: WorkoutTemplateEntity,
        exercises: List<TemplateExerciseWithSets>,
    ) {
        if (update(template) == 0) return
        deleteExercises(template.id)
        insertBodies(template.id, exercises)
    }

    /** Writes each exercise under [templateId] and then its sets. Call it inside a transaction. */
    suspend fun insertBodies(
        templateId: Long,
        exercises: List<TemplateExerciseWithSets>,
    ) {
        exercises.forEach { body ->
            val exerciseId = insertExercise(body.exercise.copy(templateId = templateId))
            if (body.sets.isNotEmpty()) {
                insertSets(body.sets.map { it.copy(templateExerciseId = exerciseId) })
            }
        }
    }
}
