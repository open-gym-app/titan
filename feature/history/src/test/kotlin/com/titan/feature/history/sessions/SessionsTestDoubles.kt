package com.titan.feature.history.sessions

import com.titan.core.domain.fake.aSession
import com.titan.core.domain.fake.headings
import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.PerformedExercise
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionHeading
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** The sessions and their aggregates, in memory. */
class FakeSessionStore(sessions: List<WorkoutSession>? = emptyList()) : SessionRepository by unused() {

    private val stored = MutableStateFlow(sessions)
    private val totals = MutableStateFlow<Map<Long, SessionTotals>>(emptyMap())

    /** How long a read of the headings takes to answer. */
    var headingsDelay: Duration = Duration.ZERO

    override fun getAll(): Flow<List<WorkoutSession>> = stored.filterNotNull()

    override fun countClosed(): Flow<Int> = getAll().map { all -> all.count { !it.isInProgress } }

    override fun getClosedStart(rank: Int): Flow<Long?> =
        getAll().map { all ->
            all.filterNot(WorkoutSession::isInProgress).map(WorkoutSession::createdAt).sortedDescending()
                .getOrNull(rank - 1)
        }

    override fun getHeadings(
        from: Long,
        before: Long,
    ): Flow<List<SessionHeading>> = getAll().map { all -> all.headings(from, before) }.onStart { delay(headingsDelay) }

    override fun getTotals(sessionIds: Collection<Long>): Flow<Map<Long, SessionTotals>> =
        totals.map { all -> all.filterKeys { it in sessionIds } }

    /** Records what a session logged, as the grouped query would report it. */
    fun setTotals(
        sessionId: Long,
        sets: Int,
        volume: Long,
    ) {
        totals.value += sessionId to SessionTotals(totalSets = sets, totalVolume = volume)
    }

    fun setSessions(sessions: List<WorkoutSession>) {
        stored.value = sessions
    }

    /** What a session delete reads first, to tell a finished session from a running one. */
    override fun getById(id: Long): Flow<WorkoutSession?> =
        stored.filterNotNull().map { sessions -> sessions.firstOrNull { it.id == id } }

    /** The one in progress, if any. */
    override fun getActive(): Flow<WorkoutSession?> =
        stored.filterNotNull().map { sessions -> sessions.firstOrNull(WorkoutSession::isInProgress) }

    /** None, for every session: the history's rows are drawn from totals, never from exercises. */
    override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> = flowOf(emptyList())

    /** Takes [id] out of the store, for [FakeSessionDeletions]. */
    internal fun remove(id: Long) {
        stored.value = stored.value?.filterNot { it.id == id }
    }
}

/** The session delete's store over a [FakeSessionStore]: the row goes, and nothing else is held here to go with it. */
class FakeSessionDeletions(private val sessions: FakeSessionStore) : SessionDeletionRepository {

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

/** The records the PR engine writes, as far as the session list reads them: which sessions set one. */
class FakePersonalRecordStore(private val sessionsWithRecords: Set<Long> = emptySet()) :
    PersonalRecordRepository by unused() {
    override fun observeSessionsWithRecords(sessionIds: Collection<Long>): Flow<Set<Long>> =
        MutableStateFlow(sessionsWithRecords intersect sessionIds.toSet())

    /** Unused here: this fake serves the reads its own screen makes, not the records list. */
    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> = emptyList()

    override fun observeRecordCount(): Flow<Int> = flowOf(0)
}

/** A template with a name and a category, and nothing else the row draws. */
fun namedTemplate(
    id: Long,
    name: String,
    category: TemplateCategory? = null,
): WorkoutTemplate = WorkoutTemplate(id = id, name = name, category = category)

/** The zone these fixtures are written in. */
val TEST_ZONE: ZoneId = ZoneId.systemDefault()

/** Midday on [date] in [TEST_ZONE], as epoch millis. */
fun middayOn(date: LocalDate): Long = date.atTime(LocalTime.NOON).atZone(TEST_ZONE).toInstant().toEpochMilli()

/** A finished session that started at midday on [date] and ran for [duration]. */
fun loggedSession(
    id: Long,
    date: LocalDate,
    name: String? = null,
    notes: String? = null,
    duration: Duration = 50.minutes,
    isInProgress: Boolean = false,
): WorkoutSession {
    val startedAt = middayOn(date)

    return aSession(
        id = id,
        name = name,
        notes = notes,
        isInProgress = isInProgress,
        completedAt = (startedAt + duration.inWholeMilliseconds).takeUnless { isInProgress },
        lastActiveAt = startedAt + duration.inWholeMilliseconds,
        createdAt = startedAt,
    )
}
