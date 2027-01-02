package com.titan.core.domain.repository

import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionHeading
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow

@Suppress("TooManyFunctions")
interface SessionRepository {
    fun getAll(): Flow<List<WorkoutSession>>

    /** Every session started at or after [from], latest first. */
    fun getStartedSince(from: Long): Flow<List<WorkoutSession>>

    /** Whether any session is not in progress. */
    fun hasClosedSession(): Flow<Boolean>

    /** When the last session started from each template was started, by template id; no entry for one never used. */
    fun getLastStartByTemplate(): Flow<Map<Long, Long>>
    fun getById(id: Long): Flow<WorkoutSession?>
    fun getActive(): Flow<WorkoutSession?>
    fun getExercises(sessionId: Long): Flow<List<SessionExercise>>
    fun getSets(sessionExerciseId: Long): Flow<List<WorkoutSet>>

    /** Every set logged against [sessionId], across all of its exercises. */
    fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>>

    /** What was done, last time, for every exercise [sessionId] holds. */
    fun getPreviousSets(sessionId: Long): Flow<Map<Long, List<WorkoutSet>>>

    /** The set count and volume of each of [sessionIds], by session id; no entry for one with no completed set. */
    fun getTotals(sessionIds: Collection<Long>): Flow<Map<Long, SessionTotals>>

    /** How many sessions are not in progress. */
    fun countClosed(): Flow<Int>

    /** When the [rank]th latest closed session started, counting from 1, or null if there are fewer. */
    fun getClosedStart(rank: Int): Flow<Long?>

    /** The closed sessions started in `[from, before)`, latest first. */
    fun getHeadings(
        from: Long,
        before: Long,
    ): Flow<List<SessionHeading>>

    /**
     * How many sessions the user had finished by [atMillis] — closed out, not merely started — counting one that
     * finished at that very millisecond. Counts no further than [atMost].
     */
    suspend fun countFinishedBy(
        atMillis: Long,
        atMost: Int,
    ): Int

    suspend fun insert(session: WorkoutSession): Long

    /**
     * Adds [exercises] to the end of [sessionId]'s layout, in the order given, and returns the ids of the rows written
     * in that same order.
     *
     * @param createdAt stamped on every row's `created_at` and `updated_at`.
     */
    suspend fun insertExercises(
        sessionId: Long,
        exercises: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<Long>

    /**
     * Writes [set] against the `session_exercise` row it names, and returns the id of the row that now holds it.
     *
     * @param set with `id = 0`, the value [WorkoutSet] defaults to: the row does not exist yet, and the store assigns
     *   its id.
     */
    suspend fun insertSet(set: WorkoutSet): Long

    /** Writes several sets atomically, and returns their ids in the order given. */
    suspend fun insertSets(sets: List<WorkoutSet>): List<Long>

    /**
     * Replaces one `workout_set` row.
     *
     * @param set carrying the id of the row to replace.
     */
    suspend fun updateSet(set: WorkoutSet)

    /** Replaces several `workout_set` rows atomically. */
    suspend fun updateSets(sets: List<WorkoutSet>)

    /** Removes one set. */
    suspend fun deleteSet(setId: Long)

    /** Replaces one `session_exercise` row. */
    suspend fun updateExercise(exercise: SessionExercise)

    /**
     * Replaces several `session_exercise` rows atomically, and safely against the unique `(session_id, position)`
     * index.
     *
     * @param exercises the rows as they should end up, each carrying its new `position`, `supersetGroup` and
     *   `updatedAt`.
     */
    suspend fun updateExercises(exercises: List<SessionExercise>)

    /**
     * Removes one exercise from its session, and its sets with it — the schema cascades from `session_exercise` to
     * `workout_set`.
     */
    suspend fun deleteExercise(sessionExerciseId: Long)

    suspend fun update(session: WorkoutSession)
    suspend fun delete(id: Long)

    /**
     * Runs [block] as one unit of work against the store: every write it makes lands, or none does.
     */
    suspend fun <T> atomically(block: suspend () -> T): T
}
