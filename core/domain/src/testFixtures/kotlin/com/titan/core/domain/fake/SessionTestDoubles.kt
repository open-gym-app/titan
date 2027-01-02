package com.titan.core.domain.fake

import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionHeading
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Clock whose reading only changes when a test says so. */
class MutableClock(var now: Long = 1_000L) : Clock {
    override fun nowMillis(): Long = now

    /** Advances the clock and returns the new reading. */
    fun advance(millis: Long): Long {
        now += millis
        return now
    }
}

class FakeSessionStateRepository(initial: SessionState = SessionState.Idle) : SessionStateRepository {

    private val state = MutableStateFlow(initial)

    /** Every state this repository has held, oldest first, for transition assertions. */
    val recorded = mutableListOf(initial)

    override fun observe(): Flow<SessionState> = state.asStateFlow()

    override suspend fun update(state: SessionState) {
        this.state.value = state
        recorded += state
    }

    val current: SessionState get() = state.value
}

/** The closed ones among these started in `[from, before)`, as `SessionRepository.getHeadings` lists them. */
fun List<WorkoutSession>.headings(
    from: Long,
    before: Long,
): List<SessionHeading> =
    filter { !it.isInProgress && it.createdAt >= from && it.createdAt < before }
        .sortedWith(compareByDescending(WorkoutSession::createdAt).thenByDescending(WorkoutSession::id))
        .map { session ->
            SessionHeading(
                id = session.id,
                name = session.name,
                notes = session.notes,
                startedAt = session.createdAt,
                endedAt = session.completedAt ?: session.lastActiveAt,
                isImported = session.isImported,
            )
        }

class FakeSessionRepository : SessionRepository by unused() {

    private val sessions = MutableStateFlow<Map<Long, WorkoutSession>>(emptyMap())
    private val exercises = MutableStateFlow<Map<Long, List<SessionExercise>>>(emptyMap())
    private val sets = MutableStateFlow<Map<Long, List<WorkoutSet>>>(emptyMap())
    private var nextSessionId = 1L
    private var nextExerciseId = 1L
    private var nextSetId = 1L

    /** Number of times [update] was called, to catch writes that should not have happened. */
    var updateCount = 0
        private set

    /** Reads of a whole session's sets, to pin down that summarising takes one. */
    var setsForSessionReads = 0
        private set

    /** Per-exercise set reads, which the summary must no longer make. */
    var setsByExerciseReads = 0
        private set

    override fun getAll(): Flow<List<WorkoutSession>> = sessions.map { it.values.toList() }

    override fun getStartedSince(from: Long): Flow<List<WorkoutSession>> =
        getAll().map { all -> all.filter { it.createdAt >= from }.sortedByDescending(WorkoutSession::createdAt) }

    override fun hasClosedSession(): Flow<Boolean> = getAll().map { all -> all.any { !it.isInProgress } }

    override fun countClosed(): Flow<Int> = getAll().map { all -> all.count { !it.isInProgress } }

    override fun getClosedStart(rank: Int): Flow<Long?> =
        getAll().map { all ->
            all.filterNot(WorkoutSession::isInProgress).map(WorkoutSession::createdAt).sortedDescending()
                .getOrNull(rank - 1)
        }

    override fun getHeadings(
        from: Long,
        before: Long,
    ): Flow<List<SessionHeading>> = getAll().map { all -> all.headings(from, before) }

    override fun getLastStartByTemplate(): Flow<Map<Long, Long>> =
        getAll().map { all ->
            all.filter { it.templateId != null }
                .groupBy({ checkNotNull(it.templateId) }, WorkoutSession::createdAt)
                .mapValues { (_, starts) -> starts.max() }
        }

    /** The same "finished" the real query counts. */
    override suspend fun countFinishedBy(
        atMillis: Long,
        atMost: Int,
    ): Int =
        sessions.value.values.count {
            !it.isInProgress && !it.isImported && (it.completedAt ?: Long.MAX_VALUE) <= atMillis
        }.coerceAtMost(atMost)

    override fun getById(id: Long): Flow<WorkoutSession?> = sessions.map { it[id] }

    override fun getActive(): Flow<WorkoutSession?> =
        sessions.map { stored ->
            stored.values.filter { it.isInProgress }.maxByOrNull { it.lastActiveAt }
        }

    override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> = exercises.map { it[sessionId].orEmpty() }

    override fun getSets(sessionExerciseId: Long): Flow<List<WorkoutSet>> =
        sets.map { stored ->
            setsByExerciseReads++
            stored[sessionExerciseId].orEmpty()
        }

    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> =
        combine(exercises, sets) { exercisesBySession, setsByExercise ->
            setsForSessionReads++
            exercisesBySession[sessionId].orEmpty().flatMap { setsByExercise[it.id].orEmpty() }
        }

    /** The same aggregate the real store computes in SQL, computed here over what is held. */
    override fun getTotals(sessionIds: Collection<Long>): Flow<Map<Long, SessionTotals>> =
        combine(exercises, sets) { exercisesBySession, setsByExercise ->
            exercisesBySession.filterKeys { it in sessionIds }.mapNotNull { (sessionId, sessionExercises) ->
                val performed = sessionExercises
                    .flatMap { setsByExercise[it.id].orEmpty() }
                    .filter(WorkoutSet::isCompleted)

                performed.takeIf { it.isNotEmpty() }?.let {
                    sessionId to SessionTotals(
                        totalSets = it.size,
                        totalVolume = it.sumOf { set ->
                            (set.weight ?: 0L) * (set.reps ?: 0).toLong()
                        },
                        totalDistance = it.sumOf { set -> set.distance ?: 0L },
                    )
                }
            }.toMap()
        }

    /** Runs inside [insert] before the row is stored. */
    var beforeInsert: (suspend () -> Unit)? = null

    override suspend fun insert(session: WorkoutSession): Long {
        beforeInsert?.invoke()
        val id = nextSessionId++
        sessions.value += id to session.copy(id = id)
        return id
    }

    /** Thrown by [insertExercises]. */
    var exerciseInsertFailure: Throwable? = null

    override suspend fun insertExercises(
        sessionId: Long,
        exercises: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<Long> {
        exerciseInsertFailure?.let { throw it }

        val existing = this.exercises.value[sessionId].orEmpty()
        val nextPosition = (existing.maxOfOrNull(SessionExercise::position) ?: -1) + 1
        val stored = exercises.mapIndexed { index, draft ->
            SessionExercise(
                id = nextExerciseId++,
                sessionId = sessionId,
                exerciseId = draft.exerciseId,
                position = nextPosition + index,
                supersetGroup = draft.supersetGroup,
                templateExerciseId = draft.templateExerciseId,
                notes = draft.notes,
                createdAt = createdAt,
                updatedAt = createdAt,
            )
        }
        this.exercises.value += sessionId to existing + stored
        return stored.map(SessionExercise::id)
    }

    /** Thrown by [insertSet]. */
    var setInsertFailure: Throwable? = null

    override suspend fun insertSet(set: WorkoutSet): Long {
        setInsertFailure?.let { throw it }
        return store(set.sessionExerciseId, set).id
    }

    /** Written one at a time through [store]. */
    override suspend fun insertSets(sets: List<WorkoutSet>): List<Long> {
        setInsertFailure?.let { throw it }
        return sets.map { store(it.sessionExerciseId, it).id }
    }

    /** Thrown by [updateSet] and [updateSets]. */
    var setUpdateFailure: Throwable? = null

    /** Every set row rewritten, oldest first. */
    val setUpdates = mutableListOf<WorkoutSet>()

    override suspend fun updateSet(set: WorkoutSet) {
        setUpdateFailure?.let { throw it }
        setUpdates += set
        sets.value += set.sessionExerciseId to
            sets.value[set.sessionExerciseId].orEmpty()
                .map { if (it.id == set.id) set else it }
    }

    /** Writes several sets at once, and checks the invariant the schema does not. */
    override suspend fun updateSets(sets: List<WorkoutSet>) {
        setUpdateFailure?.let { throw it }
        sets.forEach { updateSet(it) }

        sets.map(WorkoutSet::sessionExerciseId).distinct().forEach { sessionExerciseId ->
            val numbers = this.sets.value[sessionExerciseId].orEmpty().map(WorkoutSet::setNumber)
            check(numbers.size == numbers.distinct().size) {
                "two sets of exercise $sessionExerciseId ended up on one number: $numbers"
            }
        }
    }

    /** Thrown by [deleteSet]. */
    var setDeleteFailure: Throwable? = null

    override suspend fun deleteSet(setId: Long) {
        setDeleteFailure?.let { throw it }
        sets.value = sets.value.mapValues { (_, rows) -> rows.filterNot { it.id == setId } }
    }

    /** Thrown by [updateExercise]. */
    var exerciseUpdateFailure: Throwable? = null

    override suspend fun updateExercise(exercise: SessionExercise) {
        exerciseUpdateFailure?.let { throw it }
        exerciseUpdates += exercise
        exercises.value += exercise.sessionId to
            exercises.value[exercise.sessionId].orEmpty()
                .map { if (it.id == exercise.id) exercise else it }
    }

    /** Writes several rows at once, refusing what the unique `(session_id, position)` index would refuse. */
    override suspend fun updateExercises(exercises: List<SessionExercise>) {
        exercises.forEach { updateExercise(it) }

        exercises.map(SessionExercise::sessionId).distinct().forEach { sessionId ->
            val positions = this.exercises.value[sessionId].orEmpty().map(SessionExercise::position)
            check(positions.size == positions.distinct().size) {
                "two exercises of session $sessionId ended up on one position: $positions"
            }
        }
    }

    /** Every exercise row rewritten. */
    val exerciseUpdates = mutableListOf<SessionExercise>()

    /** Thrown by [deleteExercise]. */
    var exerciseDeleteFailure: Throwable? = null

    override suspend fun deleteExercise(sessionExerciseId: Long) {
        exerciseDeleteFailure?.let { throw it }
        exercises.value = exercises.value.mapValues { (_, rows) ->
            rows.filterNot { it.id == sessionExerciseId }
        }
        sets.value -= sessionExerciseId
    }

    /** Thrown from [update]. */
    var sessionUpdateFailure: Throwable? = null

    /** Whether the last [update] ran inside [atomically]. */
    var lastUpdateWasAtomic: Boolean = false
        private set

    private var transactionDepth = 0

    override suspend fun update(session: WorkoutSession) {
        sessionUpdateFailure?.let { throw it }
        updateCount++
        lastUpdateWasAtomic = transactionDepth > 0
        sessions.value += session.id to session
    }

    /** Thrown by [delete]. */
    var deleteFailure: Throwable? = null

    /** Runs inside [delete] before the row is removed. */
    var beforeDelete: (suspend () -> Unit)? = null

    override suspend fun delete(id: Long) {
        beforeDelete?.invoke()
        deleteFailure?.let { throw it }
        val orphaned = exercises.value[id].orEmpty().map(SessionExercise::id).toSet()
        sessions.value -= id
        exercises.value -= id
        sets.value -= orphaned
    }

    /** Just the block. */
    override suspend fun <T> atomically(block: suspend () -> T): T {
        transactionDepth++
        try {
            return block()
        } finally {
            transactionDepth--
        }
    }

    /** Direct read, bypassing the Flow, for assertions. */
    fun stored(id: Long): WorkoutSession? = sessions.value[id]

    /** Direct read of a session's layout, bypassing the Flow, for assertions. */
    fun storedExercises(sessionId: Long): List<SessionExercise> = exercises.value[sessionId].orEmpty()

    /** Replaces every session held, ids as given. */
    fun setSessions(sessions: List<WorkoutSession>) {
        this.sessions.value = sessions.associateBy(WorkoutSession::id)
        nextSessionId = maxOf(nextSessionId, (sessions.maxOfOrNull(WorkoutSession::id) ?: 0L) + 1)
    }

    fun storedSessions(): List<WorkoutSession> = sessions.value.values.toList()

    /** Every session exercise held, however many sessions there are. */
    fun allStoredExercises(): List<SessionExercise> = exercises.value.values.flatten()

    /** Every set held, across every session. */
    fun allStoredSets(): List<WorkoutSet> = sets.value.values.flatten()

    /** Seeds one exercise of [count] completed sets on [sessionId]. */
    fun seedSets(
        sessionId: Long,
        count: Int,
    ) {
        val exercise = addExercise(sessionId)
        repeat(count) { addSet(exercise) }
    }

    /** Seeds an exercise on [sessionId], in [supersetGroup] or standalone, and returns its id. */
    fun addExercise(
        sessionId: Long,
        exerciseId: Long = 1L,
        supersetGroup: Int? = null,
    ): Long {
        val id = nextExerciseId++
        val existing = exercises.value[sessionId].orEmpty()
        exercises.value += sessionId to existing + SessionExercise(
            id = id,
            sessionId = sessionId,
            exerciseId = exerciseId,
            position = existing.size,
            supersetGroup = supersetGroup,
            createdAt = 0,
            updatedAt = 0,
        )
        return id
    }

    /** Seeds a set on [sessionExerciseId]. */
    fun addSet(
        sessionExerciseId: Long,
        reps: Int? = 10,
        weight: Long? = 50_000L,
        isCompleted: Boolean = true,
    ) {
        val existing = sets.value[sessionExerciseId].orEmpty()
        store(
            sessionExerciseId,
            WorkoutSet(
                sessionExerciseId = sessionExerciseId,
                setNumber = existing.size + 1,
                reps = reps,
                weight = weight,
                isCompleted = isCompleted,
                completedAt = if (isCompleted) 1L else 0L,
                createdAt = 0,
                updatedAt = 0,
            ),
        )
    }

    /** Seeds [set] as given, returning it with the id and set number the store assigned. */
    fun addSet(
        sessionExerciseId: Long,
        set: WorkoutSet,
    ): WorkoutSet {
        val existing = sets.value[sessionExerciseId].orEmpty()
        return store(
            sessionExerciseId,
            set.copy(sessionExerciseId = sessionExerciseId, setNumber = existing.size + 1),
        )
    }

    /** Drops the set numbered [setNumber] from [sessionExerciseId], leaving a gap. */
    fun removeSet(
        sessionExerciseId: Long,
        setNumber: Int,
    ) {
        sets.value += sessionExerciseId to
            sets.value[sessionExerciseId].orEmpty().filterNot { it.setNumber == setNumber }
    }

    /** Files [set] under [sessionExerciseId] with a fresh id, and returns it as stored. */
    private fun store(
        sessionExerciseId: Long,
        set: WorkoutSet,
    ): WorkoutSet {
        val stored = set.copy(id = nextSetId++)
        sets.value += sessionExerciseId to sets.value[sessionExerciseId].orEmpty() + stored
        return stored
    }
}
