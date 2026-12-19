package com.titan.core.data.repository

import com.titan.core.data.db.dao.WorkoutTemplateDao
import com.titan.core.data.mapper.TemplateExerciseMapper
import com.titan.core.data.mapper.TemplateMapper
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.TemplateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Saved exercise sequences, over [WorkoutTemplateDao]. */
class TemplateRepositoryImpl @Inject constructor(
    private val templateDao: WorkoutTemplateDao,
    private val templateMapper: TemplateMapper,
    private val templateExerciseMapper: TemplateExerciseMapper,
) : TemplateRepository {

    override fun getAll(): Flow<List<WorkoutTemplate>> =
        templateDao.getAll().map { rows -> rows.map(templateMapper::toDomain) }

    override fun getById(id: Long): Flow<WorkoutTemplate?> =
        templateDao.getById(id).map { row -> row?.let(templateMapper::toDomain) }

    override fun getExercises(templateId: Long): Flow<List<TemplateExercise>> =
        templateDao.getExercises(templateId).map { rows -> rows.map(templateExerciseMapper::toDomain) }

    override fun getAllExercises(): Flow<List<TemplateExercise>> =
        templateDao.getAllExercises().map { rows -> rows.map(templateExerciseMapper::toDomain) }

    override suspend fun insert(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ): Long =
        templateDao.insertWithExercises(
            template = templateMapper.toEntity(template.copy(id = 0)),
            exercises = templateExerciseMapper.toEntities(templateId = 0, drafts = exercises),
        )

    override suspend fun update(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ) = templateDao.updateWithExercises(
        template = templateMapper.toEntity(template),
        exercises = templateExerciseMapper.toEntities(templateId = template.id, drafts = exercises),
    )

    override suspend fun delete(id: Long) = templateDao.delete(id)
}
