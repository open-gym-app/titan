package com.titan.core.domain.repository

import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.Tag
import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    fun getAll(): Flow<List<Exercise>>
    fun getById(id: Long): Flow<Exercise?>

    /** Every exercise in [ids] that the catalogue still holds, in one read. */
    suspend fun getByIds(ids: Collection<Long>): List<Exercise>
    fun getByType(type: ExerciseType): Flow<List<Exercise>>
    fun getByEquipmentType(equipmentType: EquipmentType): Flow<List<Exercise>>
    fun searchByPartialName(query: String): Flow<List<Exercise>>

    /** The muscle groups [exerciseId] trains, each carrying its `is_primary` flag. */
    fun getMuscleGroupLinks(exerciseId: Long): Flow<List<ExerciseMuscleGroupLink>>

    /** Every exercise's muscle group links at once, keyed by exercise id. */
    fun getAllMuscleGroupLinks(): Flow<Map<Long, List<ExerciseMuscleGroupLink>>>

    /**
     * The mobility half of the catalogue: every [com.titan.core.domain.model.Discipline.STRETCHING] and
     * [com.titan.core.domain.model.Discipline.PLYOMETRICS] movement, with its prime movers and whether it is dynamic.
     * Ordered by name, and an exercise appears once however many prime movers it has.
     */
    fun getMobilityExercises(): Flow<List<MobilityExercise>>

    fun getTags(exerciseId: Long): Flow<List<Tag>>
    suspend fun insert(exercise: Exercise): Long

    /**
     * Insert [exercise] and link it to [muscleGroups] as one atomic write.
     *
     * @return the new exercise's id.
     */
    suspend fun insert(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ): Long

    /** The muscle group taxonomy, ordered by name. */
    fun getMuscleGroups(): Flow<List<MuscleGroup>>

    /** Rewrite [exercise]'s own row, leaving its muscle links alone. */
    suspend fun update(exercise: Exercise)

    /** Rewrite [exercise] and replace its muscle links with [muscleGroups], atomically. */
    suspend fun update(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    )

    suspend fun delete(id: Long)
}
