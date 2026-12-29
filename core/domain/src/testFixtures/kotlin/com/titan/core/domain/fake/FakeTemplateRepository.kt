package com.titan.core.domain.fake

import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.TemplateRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [TemplateRepository]. */
class FakeTemplateRepository(
    templates: List<WorkoutTemplate> = emptyList(),
    exercises: List<TemplateExercise> = emptyList(),
) : TemplateRepository {

    private val templates = MutableStateFlow(templates.associateBy(WorkoutTemplate::id))
    private val exercises = MutableStateFlow(exercises.groupBy(TemplateExercise::templateId))
    private var nextTemplateId = (templates.maxOfOrNull(WorkoutTemplate::id) ?: 0L) + 1L
    private var nextExerciseId = (exercises.maxOfOrNull(TemplateExercise::id) ?: 0L) + 1L

    /** Thrown by every write. */
    var writeFailure: Throwable? = null

    /** When set, every write waits on it before doing anything. */
    var writeGate: CompletableDeferred<Unit>? = null

    /** Writes seen. */
    var insertCount = 0
        private set
    var updateCount = 0
        private set
    var deleteCount = 0
        private set

    /** Total writes of any kind — the assertion for "this was a pure read". */
    val writeCount: Int get() = insertCount + updateCount + deleteCount

    /** Whether [getExercises] honours the ordering its contract promises. */
    var honoursPositionOrder = true

    override fun getAll(): Flow<List<WorkoutTemplate>> =
        templates.map { stored -> stored.values.sortedBy(WorkoutTemplate::name) }

    override fun getById(id: Long): Flow<WorkoutTemplate?> = templates.map { it[id] }

    override fun getExercises(templateId: Long): Flow<List<TemplateExercise>> =
        exercises.map { stored ->
            val list = stored[templateId].orEmpty()
            if (honoursPositionOrder) list else list.reversed()
        }

    override fun getAllExercises(): Flow<List<TemplateExercise>> =
        exercises.map { stored ->
            val list = stored.values.flatten()
            if (honoursPositionOrder) list else list.reversed()
        }

    override suspend fun insert(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ): Long {
        awaitWrite()
        insertCount++
        return put(template, exercises)
    }

    override suspend fun update(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ) {
        awaitWrite()
        updateCount++
        templates.value += template.id to template
        store(template.id, exercises)
    }

    override suspend fun delete(id: Long) {
        awaitWrite()
        deleteCount++
        templates.value -= id
        exercises.value -= id
    }

    private suspend fun awaitWrite() {
        writeGate?.await()
        writeFailure?.let { throw it }
    }

    /** Stores [template] under a fresh id with [exercises], returning that id. */
    private fun put(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ): Long {
        val id = nextTemplateId++
        templates.value += id to template.copy(id = id)
        store(id, exercises)
        return id
    }

    /** Replaces [templateId]'s list, numbering positions from the order given. */
    private fun store(
        templateId: Long,
        drafts: List<TemplateExerciseDraft>,
    ) {
        exercises.value += templateId to drafts.mapIndexed { position, draft ->
            TemplateExercise(
                id = nextExerciseId++,
                templateId = templateId,
                exerciseId = draft.exerciseId,
                position = position,
                supersetGroup = draft.supersetGroup,
                sets = draft.sets,
                notes = draft.notes,
            )
        }
    }

    /** Direct reads, bypassing the Flows, for assertions. */
    fun stored(id: Long): WorkoutTemplate? = templates.value[id]

    fun storedExercises(templateId: Long): List<TemplateExercise> = exercises.value[templateId].orEmpty()

    /** Every template held, in the order they were stored. */
    val all: List<WorkoutTemplate> get() = templates.value.values.toList()

    fun storedCount(): Int = templates.value.size

    /** Seeds a template straight into the store without counting as a write. */
    fun seed(
        name: String,
        drafts: List<TemplateExerciseDraft> = listOf(draft(exerciseId = 1L)),
        category: TemplateCategory? = null,
        icon: String? = null,
    ): Long = put(WorkoutTemplate(name = name, category = category, icon = icon), drafts)

    /** Seeds a template whose exercises were removed underneath the use cases. */
    fun seedEmpty(name: String): Long = seed(name, drafts = emptyList())
}

/** Terse [TemplateExerciseDraft] for tests that only care about identity and order. */
fun draft(
    exerciseId: Long,
    sets: List<PlannedSet> = emptyList(),
    notes: String? = null,
    supersetGroup: Int? = null,
): TemplateExerciseDraft =
    TemplateExerciseDraft(
        exerciseId = exerciseId,
        sets = sets,
        notes = notes,
        supersetGroup = supersetGroup,
    )

/** [count] identical sets. */
fun plannedSets(
    count: Int,
    reps: Int? = null,
    weight: Long? = null,
    setType: SetType = SetType.NORMAL,
): List<PlannedSet> = List(count) { PlannedSet(setType = setType, reps = reps, weight = weight) }
