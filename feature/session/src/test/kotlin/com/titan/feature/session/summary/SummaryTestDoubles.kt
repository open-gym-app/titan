package com.titan.feature.session.summary

import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.fake.aSession
import com.titan.core.domain.fake.aSessionExercise
import com.titan.core.domain.fake.aSet
import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PerformedExercise
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory stores behind the four repositories the recap reads, and the one it writes. */
class FakeSummarySessionStore(
    session: WorkoutSession? = null,
    exercises: List<SessionExercise> = emptyList(),
    sets: List<WorkoutSet> = emptyList(),
) : SessionRepository by unused() {

    private val sessions = MutableStateFlow(listOfNotNull(session).associateBy(WorkoutSession::id))
    private val exercises = MutableStateFlow(exercises)
    private val sets = MutableStateFlow(sets)

    /** What a read already open has been told, which lags [sessions] while [holdsReads] is set. */
    private val published = MutableStateFlow(sessions.value)

    /** When set, writing a session throws it. */
    var writeFailure: Throwable? = null

    /** When set, a write lands but reads already open do not see it until [releaseReads]. */
    var holdsReads: Boolean = false

    /** Tells every open read what has been written since [holdsReads] was set. */
    fun releaseReads() {
        published.value = sessions.value
    }

    override fun getById(id: Long): Flow<WorkoutSession?> =
        flow {
            emit(sessions.value[id])
            emitAll(published.map { it[id] })
        }.distinctUntilChanged()

    override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> =
        exercises.map { stored -> stored.filter { it.sessionId == sessionId } }

    /** Every set of the session, across its exercises, in one read. */
    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> {
        val owned = exercises.value.filter { it.sessionId == sessionId }.map(SessionExercise::id).toSet()
        return sets.map { stored -> stored.filter { it.sessionExerciseId in owned } }
    }

    /** When set, a session write waits for it before landing. */
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun update(session: WorkoutSession) {
        writeGate?.await()
        writeFailure?.let { throw it }
        sessions.update { it + (session.id to session) }
        if (!holdsReads) releaseReads()
    }

    /** The stored row, bypassing the Flow, for assertions about what a write left behind. */
    fun stored(id: Long): WorkoutSession? = sessions.value[id]

    /** Takes [id] out of the store, for [FakeSummaryDeletions]. */
    internal fun remove(id: Long) {
        sessions.update { it - id }
        if (!holdsReads) releaseReads()
    }

    /**
     * Runs [block] as it is: the recap's writes read and write one row inside it, and with every test single-threaded
     * there is nothing for a transaction to keep out.
     */
    override suspend fun <T> atomically(block: suspend () -> T): T = block()
}

/**
 * The session delete's store over a [FakeSummarySessionStore]: the row goes, and no later session is held here to work
 * records out again over.
 */
class FakeSummaryDeletions(private val sessions: FakeSummarySessionStore) : SessionDeletionRepository {

    var failure: Throwable? = null

    override suspend fun <T> atomically(block: suspend () -> T): T = block()

    override suspend fun delete(session: WorkoutSession) {
        failure?.let { throw it }
        sessions.remove(session.id)
    }

    override suspend fun getRecordTypes(sessionId: Long): Map<Long, Set<PrType>> = emptyMap()

    override suspend fun getNextRecordFinish(
        exerciseId: Long,
        type: PrType,
        after: Long,
    ): Long? = null

    override suspend fun replayRecords(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
        replay: suspend () -> Unit,
    ) = replay()

    override suspend fun getPerformedBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<PerformedExercise> = emptyList()
}

/** The records the PR engine writes, as the two screens in this feature read them. */
class FakeRecordStore(
    private val headline: Map<Long, PersonalRecord> = emptyMap(),
    private val bySession: Map<Long, List<PersonalRecord>> = emptyMap(),
) : PersonalRecordRepository by unused() {

    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> = MutableStateFlow(headline)

    override fun getRecordsForSession(sessionId: Long): Flow<List<PersonalRecord>> =
        MutableStateFlow(bySession[sessionId].orEmpty())

    /** Unused here: this fake serves the reads its own screen makes, not the records list. */
    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> = emptyList()

    override fun observeRecordCount(): Flow<Int> = flowOf(0)
}

const val SESSION_ID = 1L

val CHEST = MuscleGroup(id = 1, name = "CHEST")
val TRICEPS = MuscleGroup(id = 2, name = "TRICEPS")
val QUADS = MuscleGroup(id = 3, name = "QUADRICEPS")

val BENCH = Exercise(id = 10, name = "Barbell bench press")
val PUSHDOWN = Exercise(id = 11, name = "Triceps pushdown")

/** Bench presses the chest and assists the triceps; the pushdown is a triceps isolation. */
val CATALOGUE_LINKS = mapOf(
    BENCH.id to listOf(
        ExerciseMuscleGroupLink(CHEST, isPrimary = true),
        ExerciseMuscleGroupLink(TRICEPS, isPrimary = false),
    ),
    PUSHDOWN.id to listOf(ExerciseMuscleGroupLink(TRICEPS, isPrimary = true)),
)

/** 10:00 to 11:00 on an arbitrary morning. */
const val STARTED_AT = 1_777_284_000_000L
const val FINISHED_AT = 1_777_287_600_000L

fun finishedSession(
    notes: String? = null,
    name: String? = "Push Day · Upper",
    completedAt: Long? = FINISHED_AT,
) = aSession(
    id = SESSION_ID,
    name = name,
    completedAt = completedAt,
    isInProgress = false,
    lastActiveAt = FINISHED_AT,
    notes = notes,
    createdAt = STARTED_AT,
    updatedAt = FINISHED_AT,
)

fun sessionExercise(
    id: Long,
    exerciseId: Long,
    position: Int,
    supersetGroup: Int? = null,
) = aSessionExercise(
    id = id,
    sessionId = SESSION_ID,
    exerciseId = exerciseId,
    position = position,
    supersetGroup = supersetGroup,
    createdAt = STARTED_AT,
)

fun workoutSet(
    id: Long,
    sessionExerciseId: Long,
    setNumber: Int,
    reps: Int? = null,
    weight: Long? = null,
    isCompleted: Boolean = true,
) = aSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    setNumber = setNumber,
    reps = reps,
    weight = weight,
    completedAt = if (isCompleted) FINISHED_AT else 0L,
    isCompleted = isCompleted,
    createdAt = STARTED_AT,
)

fun record(
    exerciseId: Long,
    workoutSetId: Long,
    type: PrType = PrType.MAX_WEIGHT,
    weight: Long? = 80_000_000,
) = aRecord(
    id = workoutSetId,
    exerciseId = exerciseId,
    workoutSetId = workoutSetId,
    type = type,
    weight = weight,
    achievedAt = FINISHED_AT,
)
