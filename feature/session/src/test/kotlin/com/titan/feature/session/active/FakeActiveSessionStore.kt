package com.titan.feature.session.active

import com.titan.core.domain.fake.aSessionExercise
import com.titan.core.domain.fake.draft
import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** The stores the active session reads and writes, in memory. */
class FakeActiveSessionStore(
    session: WorkoutSession? = null,
    exercises: List<SessionExercise> = emptyList(),
    sets: List<WorkoutSet> = emptyList(),
    previousSets: Map<Long, List<WorkoutSet>> = emptyMap(),
    private val others: List<WorkoutSession> = emptyList(),
) : SessionRepository by unused() {

    private val session = MutableStateFlow(session)
    private val exercises = MutableStateFlow(exercises)
    private val sets = MutableStateFlow(sets)
    private val previousSets = MutableStateFlow(previousSets)
    private var nextSetId = (sets.maxOfOrNull(WorkoutSet::id) ?: 0L) + 1
    private var nextExerciseId = (exercises.maxOfOrNull(SessionExercise::id) ?: 0L) + 1

    /** Every set written through [insertSet], oldest first. */
    val logged = mutableListOf<WorkoutSet>()

    /** The `workout_set` rows as they now stand. */
    val stored: List<WorkoutSet> get() = sets.value

    /** Thrown by [insertSet]. */
    var insertFailure: Throwable? = null

    /** Runs inside [insertSet], before the row is stored, with the set being written. */
    var beforeInsert: (suspend (WorkoutSet) -> Unit)? = null

    /** Thrown by [update]. */
    var updateFailure: Throwable? = null

    override fun getById(id: Long): Flow<WorkoutSession?> =
        session.map { it?.takeIf { s -> s.id == id } ?: others.firstOrNull { s -> s.id == id } }

    /** The session being logged as it now stands, or null once it has been deleted. */
    val current: WorkoutSession? get() = session.value

    override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> =
        exercises.map { rows -> rows.filter { it.sessionId == sessionId } }

    override fun getSets(sessionExerciseId: Long): Flow<List<WorkoutSet>> =
        sets.map { rows -> rows.filter { it.sessionExerciseId == sessionExerciseId } }

    /** Runs before each result of [getSetsForSession] is delivered. */
    var beforeSetsRead: (suspend () -> Unit)? = null

    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> =
        combine(exercises, sets) { exerciseRows, setRows ->
            beforeSetsRead?.invoke()
            val ids = exerciseRows.filter { it.sessionId == sessionId }.mapTo(HashSet()) { it.id }
            setRows.filter { it.sessionExerciseId in ids }
        }

    /** How many times the previous-performance read has been asked for. */
    var previousSetsReads = 0
        private set

    /** Set by the test, not derived from what this fake stores. */
    override fun getPreviousSets(sessionId: Long): Flow<Map<Long, List<WorkoutSet>>> {
        previousSetsReads++
        return previousSets
    }

    /** Rewrites what the exercises did last time, as a later read would come back with it. */
    fun setPreviousSets(previous: Map<Long, List<WorkoutSet>>) {
        previousSets.value = previous
    }

    override suspend fun insertSet(set: WorkoutSet): Long {
        beforeInsert?.invoke(set)
        insertFailure?.let { throw it }
        val stored = set.copy(id = nextSetId++)
        sets.value += stored
        logged += stored
        return stored.id
    }

    override suspend fun insertSets(sets: List<WorkoutSet>): List<Long> = sets.map { insertSet(it) }

    /** Every set rewritten through [updateSet] or [updateSets], oldest first. */
    val updated = mutableListOf<WorkoutSet>()

    /** Thrown by [updateSet], [updateSets] and [deleteSet]. */
    var editFailure: Throwable? = null

    /** Runs inside [updateSet], before the row is written, with the set being written. */
    var beforeUpdate: (suspend (WorkoutSet) -> Unit)? = null

    override suspend fun updateSet(set: WorkoutSet) {
        beforeUpdate?.invoke(set)
        editFailure?.let { throw it }
        updated += set
        sets.value = sets.value.map { if (it.id == set.id) set else it }
    }

    /** Thrown by [updateSets] alone, when set. */
    var renumberFailure: Throwable? = null

    override suspend fun updateSets(sets: List<WorkoutSet>) {
        editFailure?.let { throw it }
        renumberFailure?.let { throw it }
        sets.forEach { updateSet(it) }

        sets.map(WorkoutSet::sessionExerciseId).distinct().forEach { sessionExerciseId ->
            val numbers = this.sets.value
                .filter { it.sessionExerciseId == sessionExerciseId }
                .map(WorkoutSet::setNumber)
            check(numbers.size == numbers.distinct().size) {
                "two sets of exercise $sessionExerciseId ended up on one number: $numbers"
            }
        }
    }

    /** Runs inside [deleteSet], before the row goes, with the id being removed. */
    var beforeDelete: (suspend (Long) -> Unit)? = null

    override suspend fun deleteSet(setId: Long) {
        beforeDelete?.invoke(setId)
        editFailure?.let { throw it }
        sets.value = sets.value.filterNot { it.id == setId }
    }

    override suspend fun updateExercise(exercise: SessionExercise) {
        exercises.value = exercises.value.map { if (it.id == exercise.id) exercise else it }
    }

    /** Writes several rows at once, refusing what the unique `(session_id, position)` index would refuse. */
    override suspend fun updateExercises(exercises: List<SessionExercise>) {
        val written = exercises.associateBy(SessionExercise::id)
        this.exercises.value = this.exercises.value.map { written[it.id] ?: it }

        val positions = this.exercises.value.map(SessionExercise::position)
        check(positions.size == positions.distinct().size) {
            "two exercises ended up on one position: $positions"
        }
    }

    override suspend fun deleteExercise(sessionExerciseId: Long) {
        exercises.value = exercises.value.filterNot { it.id == sessionExerciseId }
        sets.value = sets.value.filterNot { it.sessionExerciseId == sessionExerciseId }
    }

    override suspend fun update(session: WorkoutSession) {
        updateFailure?.let { throw it }
        this.session.value = session
    }

    override suspend fun delete(id: Long) {
        val orphaned = exercises.value.filter { it.sessionId == id }.mapTo(HashSet()) { it.id }
        session.value = session.value?.takeIf { it.id != id }
        exercises.value = exercises.value.filterNot { it.sessionId == id }
        sets.value = sets.value.filterNot { it.sessionExerciseId in orphaned }
    }

    /** Just the block — no rollback. */
    override suspend fun <T> atomically(block: suspend () -> T): T = block()

    override fun getAll(): Flow<List<WorkoutSession>> = session.map { listOfNotNull(it) + others }

    override fun getActive(): Flow<WorkoutSession?> = session.map { it?.takeIf(WorkoutSession::isInProgress) }

    /** Appends past the highest position in use, matching `SessionExerciseDao.appendAll`. */
    override suspend fun insertExercises(
        sessionId: Long,
        exercises: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<Long> {
        val start = (this.exercises.value.maxOfOrNull(SessionExercise::position) ?: -1) + 1
        val stored = exercises.mapIndexed { index, draft ->
            aSessionExercise(
                id = nextExerciseId++,
                sessionId = sessionId,
                exerciseId = draft.exerciseId,
                position = start + index,
                supersetGroup = draft.supersetGroup,
                createdAt = createdAt,
            )
        }
        this.exercises.value += stored
        return stored.map(SessionExercise::id)
    }
}
