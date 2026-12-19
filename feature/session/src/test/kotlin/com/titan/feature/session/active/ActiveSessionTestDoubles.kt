package com.titan.feature.session.active

import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MobilityExercise
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.domain.model.WeeklyTraining
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.time.Clock
import com.titan.core.domain.timer.BackgroundRest
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestSkipRequests
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** The stores the active session reads and writes, in memory. */
class FakeActiveSessionStore(
    session: WorkoutSession? = null,
    exercises: List<SessionExercise> = emptyList(),
    sets: List<WorkoutSet> = emptyList(),
    previousSets: Map<Long, List<WorkoutSet>> = emptyMap(),
    private val others: List<WorkoutSession> = emptyList(),
) : SessionRepository {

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

    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> =
        combine(exercises, sets) { exerciseRows, setRows ->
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

    override fun getTotals(): Flow<Map<Long, SessionTotals>> = unsupported()

    override suspend fun getDistanceFinishedBy(atMillis: Long): Long = unsupported()

    override suspend fun countFinishedBy(atMillis: Long): Int = unsupported()

    override suspend fun insert(session: WorkoutSession): Long = unsupported()

    /** Appends past the highest position in use, matching `SessionExerciseDao.appendAll`. */
    override suspend fun insertExercises(
        sessionId: Long,
        exercises: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<Long> {
        val start = (this.exercises.value.maxOfOrNull(SessionExercise::position) ?: -1) + 1
        val stored = exercises.mapIndexed { index, draft ->
            SessionExercise(
                id = nextExerciseId++,
                sessionId = sessionId,
                exerciseId = draft.exerciseId,
                position = start + index,
                supersetGroup = draft.supersetGroup,
                createdAt = createdAt,
                updatedAt = createdAt,
            )
        }
        this.exercises.value += stored
        return stored.map(SessionExercise::id)
    }

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("the active session does not lay a workout out")
}

/** The in-progress draft, held as the object. */
class FakeDraftStore(initial: ActiveSession? = null) : InProgressSessionRepository {

    private var draft: ActiveSession? = initial

    /** Every draft written, oldest first. */
    val saves = mutableListOf<ActiveSession>()

    var clearCount = 0
        private set

    /** Thrown by [save]. */
    var saveFailure: Throwable? = null

    override suspend fun save(session: ActiveSession) {
        saveFailure?.let { throw it }
        draft = session
        saves += session
    }

    /** Held closed by [holdLoad] until [releaseLoad]. */
    private var loadGate: CompletableDeferred<Unit>? = null

    /** Makes the next [load] wait for [releaseLoad]. */
    fun holdLoad() {
        loadGate = CompletableDeferred()
    }

    /** Lets a [load] held by [holdLoad] finish. */
    fun releaseLoad() {
        loadGate?.complete(Unit)
    }

    override suspend fun load(): ActiveSession? {
        val issued = draft
        loadGate?.await()
        return issued
    }

    override suspend fun clear() {
        clearCount++
        draft = null
    }

    /** The stored draft, read directly for assertions. */
    val stored: ActiveSession? get() = draft
}

/** A clock whose reading only changes when a test says so. */
class FixedClock(var now: Long = STARTED_AT) : Clock {
    override fun nowMillis(): Long = now

    fun advance(millis: Long): Long {
        now += millis
        return now
    }
}

/** The history the next-load engine reads, in memory. */
class FakeProgressionStore : ProgressionRepository {

    private val performances = MutableStateFlow<Map<Long, List<PastPerformance>>>(emptyMap())

    /** Every (exercise, excluded session) the history has been asked for, in call order. */
    val reads = mutableListOf<Pair<Long, Long?>>()

    /** Seeds one exercise's history, newest first, each performance as its working sets. */
    fun setPerformances(
        exerciseId: Long,
        vararg newestFirst: List<WorkoutSet>,
    ) {
        performances.value += exerciseId to newestFirst.map(::PastPerformance)
    }

    override fun getRecentPerformances(
        exerciseId: Long,
        excludingSessionId: Long?,
        limit: Int,
    ): Flow<List<PastPerformance>> {
        reads += exerciseId to excludingSessionId
        return performances.map { byExercise -> byExercise[exerciseId].orEmpty().take(limit) }
    }

    override fun getWeeklyVolume(days: ClosedRange<LocalDate>): Flow<List<WeeklyVolume>> = unsupported()
    override fun getWeeklyTraining(days: ClosedRange<LocalDate>): Flow<List<WeeklyTraining>> = unsupported()
    override fun hasTrainingHistory(): Flow<Boolean> = unsupported()
    override fun getMuscleTraining(days: ClosedRange<LocalDate>): Flow<List<MuscleTraining>> = unsupported()
    override fun getTrainingMillis(days: ClosedRange<LocalDate>): Flow<Long> = unsupported()
    override fun countSessionsFinished(days: ClosedRange<LocalDate>): Flow<Int> = unsupported()
    override fun getVolume(days: ClosedRange<LocalDate>): Flow<Long> = unsupported()
    override fun getFirstTrainingDay(): Flow<LocalDate?> = unsupported()
    override fun getExerciseAttempts(
        exerciseId: Long,
        days: ClosedRange<LocalDate>,
    ): Flow<List<ExerciseAttempt>> = unsupported()

    override fun countExerciseSets(exerciseId: Long): Flow<Int> = unsupported()
    override fun getTrainedExercises(): Flow<List<TrainedExercise>> = unsupported()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("the workout reads recent performances only")
}

const val ACTIVE_SESSION_ID = 7L
const val STARTED_AT = 1_700_000_000_000L

val BENCH = Exercise(id = 1L, name = "Bench press")
val INCLINE = Exercise(id = 2L, name = "Incline dumbbell press")
val FLY = Exercise(id = 3L, name = "Cable fly")
val PUSHDOWN = Exercise(id = 4L, name = "Tricep pushdown")

/** The session row as it stands mid-workout: in progress, with no `completedAt`. */
fun runningSession(name: String? = "Push day · Upper") =
    WorkoutSession(
        id = ACTIVE_SESSION_ID,
        name = name,
        completedAt = null,
        isInProgress = true,
        lastActiveAt = STARTED_AT,
        createdAt = STARTED_AT,
        updatedAt = STARTED_AT,
    )

fun activeExercise(
    id: Long,
    exerciseId: Long,
    position: Int,
    supersetGroup: Int? = null,
) = SessionExercise(
    id = id,
    sessionId = ACTIVE_SESSION_ID,
    exerciseId = exerciseId,
    position = position,
    supersetGroup = supersetGroup,
    createdAt = STARTED_AT,
    updatedAt = STARTED_AT,
)

/** One logged set as the screen draws it: the values already in the fields. */
fun loggedRow(
    id: Long,
    weight: String = "60",
    reps: String = "8",
    rpe: Int? = null,
    setType: SetType = SetType.NORMAL,
    isCompleted: Boolean = true,
) = LoggedSet(
    id = id,
    entry = SetEntry(weight = weight, reps = reps, rpe = rpe, setType = setType),
    isCompleted = isCompleted,
)

/** One row of `workout_set`, completed unless a test says otherwise. */
fun loggedSet(
    id: Long,
    sessionExerciseId: Long,
    setNumber: Int,
    reps: Int? = 8,
    weight: Long? = 60_000_000L,
    isCompleted: Boolean = true,
) = WorkoutSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    setNumber = setNumber,
    reps = reps,
    weight = weight,
    isCompleted = isCompleted,
    completedAt = STARTED_AT.takeIf { isCompleted } ?: 0L,
    createdAt = STARTED_AT,
    updatedAt = STARTED_AT,
)

/** The rest as the operating system would keep it, recorded. */
class FakeBackgroundRestTimer : BackgroundRestTimer {

    /** Every call, oldest first. */
    val published = mutableListOf<BackgroundRest?>()

    /** The last thing published: a rest, or null for "there is no rest" and for nothing yet. */
    val current: BackgroundRest? get() = published.lastOrNull()

    override suspend fun set(rest: BackgroundRest?) {
        published += rest
    }
}

/** "Skip rest" presses, driven by the test. */
class FakeRestSkipRequests : RestSkipRequests {

    private val requests = MutableSharedFlow<Long>()

    override val skipped: Flow<Long> = requests

    override suspend fun skip(sessionId: Long) {
        requests.emit(sessionId)
    }
}

/** The idle nudge, as a list of what it was told. */
class FakeIdleSessionMonitor : IdleSessionMonitor {

    /** Every call, oldest first. */
    val calls = mutableListOf<Call>()

    override suspend fun arm() {
        calls += Call.ARMED
    }

    override suspend fun disarm() {
        calls += Call.DISARMED
    }

    /** Whether the nudge is pointed at anything, as far as this fake is concerned. */
    val isArmed: Boolean get() = calls.lastOrNull() == Call.ARMED

    enum class Call { ARMED, DISARMED }
}

val CHEST = MuscleGroup(id = 1L, name = "CHEST")
val SHOULDERS = MuscleGroup(id = 2L, name = "SHOULDERS")
val TRICEPS = MuscleGroup(id = 3L, name = "TRICEPS")

/** One exercise's muscle links: a prime mover, and whatever it assists with. */
fun links(
    primary: MuscleGroup,
    secondary: List<MuscleGroup> = emptyList(),
): List<ExerciseMuscleGroupLink> =
    listOf(ExerciseMuscleGroupLink(muscleGroup = primary, isPrimary = true)) +
        secondary.map { ExerciseMuscleGroupLink(muscleGroup = it, isPrimary = false) }

/** A mobility catalogue with two of everything. */
val MOBILITY_CATALOGUE: List<MobilityExercise> = buildList {
    var id = 100L
    listOf(CHEST, SHOULDERS, TRICEPS).forEach { muscle ->
        val name = muscle.name.lowercase()
        add(mobility(id++, "$name swing", muscle, isDynamic = true))
        add(mobility(id++, "$name circle", muscle, isDynamic = true))
        add(mobility(id++, "$name stretch", muscle, isDynamic = false))
        add(mobility(id++, "$name hold", muscle, isDynamic = false))
    }
}

private fun mobility(
    id: Long,
    name: String,
    primary: MuscleGroup,
    isDynamic: Boolean,
) = MobilityExercise(
    exercise = Exercise(
        id = id,
        name = name,
        type = ExerciseType.ISOMETRIC,
        discipline = Discipline.STRETCHING,
    ),
    primaryMuscleGroupIds = setOf(primary.id),
    isDynamic = isDynamic,
)

/** Whether the system would carry a notification, as a switch the test flips. */
class FakeNotificationPermission(
    var allowed: Boolean = true,
    override val isRuntimePermissionRequired: Boolean = true,
) : NotificationPermission {

    override fun areNotificationsAllowed(): Boolean = allowed
}
