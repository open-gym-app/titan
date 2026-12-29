package com.titan.core.data.repository

import com.titan.core.data.db.dao.ExerciseDao
import com.titan.core.data.db.dao.MuscleGroupDao
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.mapper.ExerciseMapper
import com.titan.core.data.mapper.MuscleGroupLinkMapper
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.isMobility
import com.titan.core.domain.repository.ExerciseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** The catalogue, over [ExerciseDao], plus the muscle groups its links are drawn from. */
class ExerciseRepositoryImpl @Inject constructor(
    private val exerciseDao: ExerciseDao,
    private val muscleGroupDao: MuscleGroupDao,
    private val exerciseMapper: ExerciseMapper,
    private val muscleGroupLinkMapper: MuscleGroupLinkMapper,
) : ExerciseRepository {

    override fun getAll(): Flow<List<Exercise>> =
        exerciseDao.getAll().map { rows -> rows.map(exerciseMapper::toDomain) }

    override fun getById(id: Long): Flow<Exercise?> =
        exerciseDao.getById(id).map { row -> row?.let(exerciseMapper::toDomain) }

    override suspend fun getByIds(ids: Collection<Long>): List<Exercise> =
        exerciseDao.getByIds(ids).map(exerciseMapper::toDomain)

    override fun searchByPartialName(query: String): Flow<List<Exercise>> =
        exerciseDao.searchByPartialName(query).map { rows -> rows.map(exerciseMapper::toDomain) }

    override fun getMuscleGroupLinks(exerciseId: Long): Flow<List<ExerciseMuscleGroupLink>> =
        exerciseDao.getMuscleGroupLinks(exerciseId).map { rows -> rows.map(muscleGroupLinkMapper::toDomain) }

    override fun getAllMuscleGroupLinks(): Flow<Map<Long, List<ExerciseMuscleGroupLink>>> =
        exerciseDao.getAllMuscleGroupLinks().map { rows ->
            rows.groupBy(
                keySelector = { it.exerciseId },
                valueTransform = { muscleGroupLinkMapper.toDomain(it.link) },
            )
        }

    override fun getMobilityExercises(): Flow<List<MobilityExercise>> =
        exerciseDao.getMobilityExercises(
            disciplines = MOBILITY_DISCIPLINES.map(Discipline::name),
            dynamicTag = MobilityExercise.DYNAMIC_TAG,
        ).map { rows ->
            rows.groupBy { it.exercise.id }
                .map { (_, sameExercise) ->
                    MobilityExercise(
                        exercise = exerciseMapper.toDomain(sameExercise.first().exercise),
                        primaryMuscleGroupIds = sameExercise.mapTo(mutableSetOf()) { it.muscleGroupId },
                        isDynamic = sameExercise.first().isDynamic,
                    )
                }
        }

    override fun getMuscleGroups(): Flow<List<MuscleGroup>> =
        muscleGroupDao.getAll().map { rows -> rows.map(muscleGroupLinkMapper::toDomain) }

    override suspend fun insert(exercise: Exercise): Long = exerciseDao.insert(exerciseMapper.toEntity(exercise))

    override suspend fun insert(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ): Long =
        exerciseDao.insertWithMuscleGroups(
            exercise = exerciseMapper.toEntity(exercise),
            links = muscleGroups.map(::linkEntity),
        )

    override suspend fun update(exercise: Exercise) = exerciseDao.update(replacing(exercise))

    override suspend fun update(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ) = exerciseDao.updateWithMuscleGroups(
        exercise = replacing(exercise),
        links = muscleGroups.map(::linkEntity),
    )

    override suspend fun delete(id: Long) = exerciseDao.delete(id)

    /** [exercise] as the row an update writes, keeping stored values this build can't name. */
    private suspend fun replacing(exercise: Exercise): ExerciseEntity {
        val stored = exerciseDao.getByIds(listOf(exercise.id)).singleOrNull()
        return if (stored == null) exerciseMapper.toEntity(exercise) else exerciseMapper.toEntity(exercise, stored)
    }

    /** A domain link as a join row. The DAO fills in the exercise id. */
    private fun linkEntity(link: ExerciseMuscleGroupLink) =
        ExerciseMuscleGroupEntity(
            exerciseId = 0,
            muscleGroupId = link.muscleGroup.id,
            isPrimary = link.isPrimary,
        )

    private companion object {

        val MOBILITY_DISCIPLINES = Discipline.entries.filter { it.isMobility }
    }
}
