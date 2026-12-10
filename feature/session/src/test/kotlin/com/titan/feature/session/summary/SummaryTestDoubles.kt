package com.titan.feature.session.summary

import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.Tag
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TemplateRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * In-memory stores behind the four repositories the recap reads, and the one it writes.
 *
 * Hand-written rather than mocked, for the reason the new-session flow's doubles give: what is
 * under test is *what the screen ends up showing* for a given session on disk, and a mock
 * verifying calls would assert that the ViewModel asked a question rather than that it got the
 * answer right.
 *
 * They honour the parts of the contract the recap leans on — `getSetsForSession` returning
 * every set of a session across its exercises, muscle links keyed by exercise, one headline
 * record per exercise — so a test that passes here is testing the recap and not the fake.
 * Methods it never reaches are left unsupported rather than given a plausible body nobody has
 * checked.
 */
class FakeSummarySessionStore(
    session: WorkoutSession? = null,
    exercises: List<SessionExercise> = emptyList(),
    sets: List<WorkoutSet> = emptyList(),
) : SessionRepository {

    private val sessions = MutableStateFlow(listOfNotNull(session).associateBy(WorkoutSession::id))
    private val exercises = MutableStateFlow(exercises)
    private val sets = MutableStateFlow(sets)

    /** What a read already open has been told, which lags [sessions] while [holdsReads] is set. */
    private val published = MutableStateFlow(sessions.value)

    /** When set, writing a session throws it — the store that cannot be written. */
    var writeFailure: Throwable? = null

    /**
     * When set, a write lands but reads already open do not see it until [releaseReads]. Room
     * re-emits an open query a moment after the write it follows, and this is that moment held
     * open. A new read still starts from what is stored, as a fresh query does.
     */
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

    /**
     * Every set of the session, across its exercises, in one read — the contract the real
     * repository is held to, and what lets the recap group by exercise without a second query.
     */
    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> {
        val owned = exercises.value.filter { it.sessionId == sessionId }.map(SessionExercise::id).toSet()
        return sets.map { stored -> stored.filter { it.sessionExerciseId in owned } }
    }

    /**
     * When set, a session write waits for it before landing — a write in flight, held there so
     * another can be started beside it.
     */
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

    override fun getAll(): Flow<List<WorkoutSession>> = unsupported()

    override fun getActive(): Flow<WorkoutSession?> = unsupported()

    override fun getSets(sessionExerciseId: Long): Flow<List<WorkoutSet>> = unsupported()

    override fun getPreviousSets(sessionId: Long): Flow<Map<Long, List<WorkoutSet>>> = unsupported()

    override fun getTotals(): Flow<Map<Long, SessionTotals>> = unsupported()

    override suspend fun getDistanceFinishedBy(atMillis: Long): Long = unsupported()

    override suspend fun countFinishedBy(atMillis: Long): Int = unsupported()

    override suspend fun insertSet(set: WorkoutSet): Long = unsupported()
    override suspend fun insertSets(sets: List<WorkoutSet>): List<Long> = unsupported()
    override suspend fun updateSet(set: WorkoutSet) = unsupported()
    override suspend fun updateSets(sets: List<WorkoutSet>) = unsupported()
    override suspend fun deleteSet(setId: Long) = unsupported()
    override suspend fun updateExercise(exercise: SessionExercise) = unsupported()
    override suspend fun updateExercises(exercises: List<SessionExercise>) = unsupported()
    override suspend fun deleteExercise(sessionExerciseId: Long) = unsupported()
    override suspend fun insert(session: WorkoutSession): Long = unsupported()

    override suspend fun insertExercises(
        sessionId: Long,
        exercises: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<Long> = unsupported()

    override suspend fun delete(id: Long) = unsupported()

    /**
     * Runs [block] as it is: the recap's writes read and write one row inside it, and with every
     * test single-threaded there is nothing for a transaction to keep out.
     */
    override suspend fun <T> atomically(block: suspend () -> T): T = block()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("the recap reads one session and writes it back")
}

/**
 * The session delete's store over a [FakeSummarySessionStore]: the row goes, and no later session
 * is held here to work records out again over. Set [failure] for a store that refuses the delete.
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

    override suspend fun getFinishedWithExercisesBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<Long> = emptyList()
}

/** The exercise catalogue, read to turn session rows into names and muscles. */
class FakeSummaryCatalogue(
    private val exercises: List<Exercise> = emptyList(),
    private val links: Map<Long, List<ExerciseMuscleGroupLink>> = emptyMap(),
    /**
     * When set, neither read ever answers — the catalogue that has not come back yet, as
     * opposed to one that is genuinely empty. The recap must not be able to tell them apart by
     * drawing the second.
     */
    private val unread: Boolean = false,
) : ExerciseRepository {

    override fun getAll(): Flow<List<Exercise>> = if (unread) emptyFlow() else MutableStateFlow(exercises)

    override fun getAllMuscleGroupLinks(): Flow<Map<Long, List<ExerciseMuscleGroupLink>>> =
        if (unread) emptyFlow() else MutableStateFlow(links)

    override fun getById(id: Long): Flow<Exercise?> = unsupported()

    override suspend fun getByIds(ids: Collection<Long>): List<Exercise> = unsupported()

    override fun getByType(type: ExerciseType): Flow<List<Exercise>> = unsupported()

    override fun getByEquipmentType(equipmentType: EquipmentType): Flow<List<Exercise>> = unsupported()

    override fun searchByPartialName(query: String): Flow<List<Exercise>> = unsupported()

    override fun getMuscleGroupLinks(exerciseId: Long): Flow<List<ExerciseMuscleGroupLink>> = unsupported()

    override fun getTags(exerciseId: Long): Flow<List<Tag>> = unsupported()

    override fun getMobilityExercises(): Flow<List<MobilityExercise>> = unsupported()

    override fun getMuscleGroups(): Flow<List<MuscleGroup>> = unsupported()

    override suspend fun insert(exercise: Exercise): Long = unsupported()

    override suspend fun insert(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ): Long = unsupported()

    override suspend fun update(exercise: Exercise) = unsupported()

    override suspend fun update(
        exercise: Exercise,
        muscleGroups: List<ExerciseMuscleGroupLink>,
    ) = unsupported()

    override suspend fun delete(id: Long) = unsupported()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("the recap reads the catalogue in bulk and never writes it")
}

/**
 * The records the PR engine writes, as the two screens in this feature read them.
 *
 * The workout reads [headline] — the mark each exercise is worked against — and the recap reads
 * [bySession], the records each session's sets set, which a test lays out in the order the store
 * promises. Nothing in this feature writes a record, so [insertIfBetter] has no caller to satisfy
 * here.
 */
class FakeRecordStore(
    private val headline: Map<Long, PersonalRecord> = emptyMap(),
    private val bySession: Map<Long, List<PersonalRecord>> = emptyMap(),
) : PersonalRecordRepository {

    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> = MutableStateFlow(headline)

    override fun getRecordsForSession(sessionId: Long): Flow<List<PersonalRecord>> =
        MutableStateFlow(bySession[sessionId].orEmpty())

    override fun observeSessionsWithRecords(): Flow<Set<Long>> =
        throw UnsupportedOperationException("no test here badges sessions")

    override suspend fun count(): Int = throw UnsupportedOperationException("no test here counts records")

    override fun getRecordsForExercise(exerciseId: Long): Flow<List<PersonalRecord>> =
        throw UnsupportedOperationException("no test here reads one exercise's records")

    override fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally> =
        throw UnsupportedOperationException("no test here tallies records over a period")

    override suspend fun insertIfBetter(
        exerciseId: Long,
        type: PrType,
        record: PersonalRecord,
        isBetter: (current: PersonalRecord?) -> Boolean,
    ): PersonalRecord? = throw UnsupportedOperationException("no test here writes a personal record")

    /** Unused here: this fake serves the reads its own screen makes, not the records list. */
    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> = emptyList()

    override fun observeRecordCount(): Flow<Int> = flowOf(0)
}

/**
 * The template store the "save as template" write lands in.
 *
 * [getAll] is real, because `CreateTemplateUseCase`'s duplicate check reads it — so a name
 * already in use is refused here exactly the way it is on a device, through the domain's own
 * validation rather than through a fake that agrees with it.
 */
class FakeTemplateWriteStore : TemplateRepository {

    private val templates = MutableStateFlow<Map<Long, WorkoutTemplate>>(emptyMap())
    private val exercises = MutableStateFlow<Map<Long, List<TemplateExerciseDraft>>>(emptyMap())
    private var nextId = 1L

    /** When set, the insert throws it — the store that cannot be written. */
    var writeFailure: Throwable? = null

    /** When set, the insert waits on it — a write still in flight, for the dialog's guards. */
    var writeGate: CompletableDeferred<Unit>? = null

    override fun getAll(): Flow<List<WorkoutTemplate>> =
        templates.map { stored -> stored.values.sortedBy(WorkoutTemplate::name) }

    override suspend fun insert(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ): Long {
        writeGate?.await()
        writeFailure?.let { throw it }

        val id = nextId++
        templates.update { it + (id to template.copy(id = id)) }
        this.exercises.update { it + (id to exercises) }
        return id
    }

    /** Puts a template in the store, so a duplicate name has something to collide with. */
    fun seed(name: String) {
        val id = nextId++
        templates.update { it + (id to WorkoutTemplate(id = id, name = name)) }
    }

    /** What was written, for assertions. */
    fun stored(): List<WorkoutTemplate> = templates.value.values.toList()

    fun storedExercises(templateId: Long): List<TemplateExerciseDraft> = exercises.value[templateId].orEmpty()

    override fun getById(id: Long): Flow<WorkoutTemplate?> = unsupported()

    override fun getExercises(templateId: Long): Flow<List<TemplateExercise>> = unsupported()

    override fun getAllExercises(): Flow<List<TemplateExercise>> = unsupported()

    override suspend fun update(
        template: WorkoutTemplate,
        exercises: List<TemplateExerciseDraft>,
    ) = unsupported()

    override suspend fun delete(id: Long) = unsupported()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("the recap only creates templates")
}

// ─── The session under test ─────────────────────────────────────────────────────────────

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
) = WorkoutSession(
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
) = SessionExercise(
    id = id,
    sessionId = SESSION_ID,
    exerciseId = exerciseId,
    position = position,
    supersetGroup = supersetGroup,
    createdAt = STARTED_AT,
    updatedAt = STARTED_AT,
)

fun workoutSet(
    id: Long,
    sessionExerciseId: Long,
    setNumber: Int,
    reps: Int? = null,
    weight: Long? = null,
    isCompleted: Boolean = true,
) = WorkoutSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    setNumber = setNumber,
    reps = reps,
    weight = weight,
    completedAt = if (isCompleted) FINISHED_AT else 0L,
    isCompleted = isCompleted,
    createdAt = STARTED_AT,
    updatedAt = STARTED_AT,
)

fun record(
    exerciseId: Long,
    workoutSetId: Long,
    type: PrType = PrType.MAX_WEIGHT,
    weight: Long? = 80_000_000,
) = PersonalRecord(
    id = workoutSetId,
    exerciseId = exerciseId,
    workoutSetId = workoutSetId,
    type = type,
    weight = weight,
    achievedAt = FINISHED_AT,
)
