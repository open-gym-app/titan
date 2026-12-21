package com.titan.core.domain.repository

import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutTemplate
import kotlinx.coroutines.flow.Flow

/** Storage for saved exercise sequences. */
interface TemplateRepository {

    /** Every template, ordered by name. */
    fun getAll(): Flow<List<WorkoutTemplate>>

    fun getById(id: Long): Flow<WorkoutTemplate?>

    /** [templateId]'s exercises, ordered by position. Empty when the template is absent. */
    fun getExercises(templateId: Long): Flow<List<TemplateExercise>>

    /** Every template's exercises in one read, ordered by template and then by position. */
    fun getAllExercises(): Flow<List<TemplateExercise>>

    /** Stores [template] and [exercises] together, returning the new template id. */
    suspend fun insert(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ): Long

    /**
     * Replaces `template.id`'s row and its whole exercise list, numbered from position 0 as in [insert]. A no-op when
     * `template.id` is absent, as in [delete].
     */
    suspend fun update(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    )

    /** Deletes the template and, by cascade, its exercises. A no-op when [id] is absent. */
    suspend fun delete(id: Long)
}
