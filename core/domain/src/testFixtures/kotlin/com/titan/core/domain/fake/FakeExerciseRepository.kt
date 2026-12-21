package com.titan.core.domain.fake

import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.Tag
import com.titan.core.domain.repository.ExerciseRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** In-memory [ExerciseRepository] over a catalogue given up front. */
class FakeExerciseRepository(
    exercises: List<Exercise> = emptyList(),
    links: Map<Long, List<ExerciseMuscleGroupLink>> = emptyMap(),
    /** Every muscle group there is, or null to derive them from the links. */
    private val taxonomy: List<MuscleGroup>? = null,
    /** The mobility half of the catalogue, for the warm-up suggestion. */
    private val mobility: List<MobilityExercise> = emptyList(),
) : ExerciseRepository {

    private val catalogue = MutableStateFlow(exercises.associateBy(Exercise::id))
    private val links = MutableStateFlow(links)
    private val answering = MutableStateFlow(true)

    /** Thrown by every insert. */
    var insertFailure: Throwable? = null

    /** Thrown by every update. */
    var updateFailure: Throwable? = null

    /** Thrown by every delete. */
    var deleteFailure: Throwable? = null

    /** When set, an insert waits on it before doing anything. */
    var insertGate: CompletableDeferred<Unit>? = null

    /** Holds [getAll] and [getAllMuscleGroupLinks] silent, as if the queries had not come back yet. */
    fun withholdCatalogue() {
        answering.value = false
    }

    /** Lets the withheld reads answer. */
    fun releaseCatalogue() {
        answering.value = true
    }
    private var nextId = (exercises.maxOfOrNull(Exercise::id) ?: 0L) + 1L

    override fun getAll(): Flow<List<Exercise>> = catalogue.map { it.values.sortedBy(Exercise::name) }.onceAnswering()

    override fun getById(id: Long): Flow<Exercise?> = catalogue.map { it[id] }

    override suspend fun getByIds(ids: Collection<Long>): List<Exercise> = ids.mapNotNull(catalogue.value::get)

    override fun getByType(type: ExerciseType): Flow<List<Exercise>> =
        catalogue.map { stored -> stored.values.filter { it.type == type } }

    override fun getByEquipmentType(equipmentType: EquipmentType): Flow<List<Exercise>> =
        catalogue.map { stored -> stored.values.filter { it.equipmentType == equipmentType } }

    override fun searchByPartialName(query: String): Flow<List<Exercise>> =
        catalogue.map { stored -> stored.values.filter { it.name.contains(query, ignoreCase = true) } }

    /** Ordered primary first then by name, as the contract promises. */
    override fun getMuscleGroupLinks(exerciseId: Long): Flow<List<ExerciseMuscleGroupLink>> =
        links.map { stored ->
            stored[exerciseId].orEmpty().sortedWith(primaryFirst)
        }

    /** The same links, keyed by exercise. */
    override fun getAllMuscleGroupLinks(): Flow<Map<Long, List<ExerciseMuscleGroupLink>>> =
        links.map { stored -> stored.mapValues { (_, value) -> value.sortedWith(primaryFirst) } }.onceAnswering()

    override fun getMuscleGroups(): Flow<List<MuscleGroup>> =
        links.map { stored ->
            taxonomy ?: stored.values.flatten().map { it.muscleGroup }.distinct().sortedBy { it.name }
        }

    override fun getTags(exerciseId: Long): Flow<List<Tag>> = flowOf(emptyList())

    override fun getMobilityExercises(): Flow<List<MobilityExercise>> = flowOf(mobility)

    override suspend fun insert(exercise: Exercise): Long {
        insertGate?.await()
        insertFailure?.let { throw it }
        require(catalogue.value.values.none(exercise::collidesWith)) {
            "an exercise with that name, equipment and machine brand already exists"
        }
        val id = nextId++
        catalogue.value += id to exercise.copy(id = id)
        return id
    }

    override suspend fun insert(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ): Long {
        val id = insert(exercise)
        if (muscleGroups.isNotEmpty()) links.value += id to muscleGroups
        return id
    }

    override suspend fun update(exercise: Exercise) {
        updateFailure?.let { throw it }
        catalogue.value += exercise.id to exercise
    }

    override suspend fun update(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ) {
        update(exercise)
        links.value = if (muscleGroups.isEmpty()) {
            links.value - exercise.id
        } else {
            links.value + (exercise.id to muscleGroups)
        }
    }

    override suspend fun delete(id: Long) {
        deleteFailure?.let { throw it }
        catalogue.value -= id
        links.value -= id
    }

    /** Records which muscle groups [exerciseId] trains, and how hard. */
    fun linkMuscles(
        exerciseId: Long,
        vararg muscleLinks: ExerciseMuscleGroupLink,
    ) {
        links.value += exerciseId to muscleLinks.toList()
    }

    private fun <T : Any> Flow<T>.onceAnswering(): Flow<T> =
        combine(answering) { value, isAnswering -> value.takeIf { isAnswering } }.filterNotNull()

    /** The exercise [exerciseId] names, or a failure the caller can read as a fixture bug. */
    suspend fun exercise(exerciseId: Long): Exercise =
        getById(exerciseId).first() ?: throw AssertionError("exercise $exerciseId is not in the catalogue")
}

/** The order [ExerciseRepository.getMuscleGroupLinks] promises: primary movers, then by name. */
private val primaryFirst = compareByDescending<ExerciseMuscleGroupLink> { it.isPrimary }
    .thenBy { it.muscleGroup.name }

/** Whether the unique index on name, equipment and machine brand rejects the pair. A null column never collides. */
private fun Exercise.collidesWith(other: Exercise): Boolean =
    equipmentType != null &&
        machineBrand != null &&
        name == other.name &&
        equipmentType == other.equipmentType &&
        machineBrand == other.machineBrand
