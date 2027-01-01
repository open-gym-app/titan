package com.titan.core.domain.repository

import com.titan.core.domain.model.PerformedExercise
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.WorkoutSession

/** What deleting a finished session needs of the store, beyond the reads [SessionRepository] already offers. */
interface SessionDeletionRepository {

    /**
     * Runs [block] as one transaction over the whole store, as [HistoryImportRepository.atomically] does: the row's
     * delete, the records it forgets and the records the replay writes land together or not at all.
     */
    suspend fun <T> atomically(block: suspend () -> T): T

    /**
     * Deletes [session]'s row, and with it everything that cascades from it: its exercises, its sets, the personal
     * records they set, and its XP, loot and pet claims. What it dropped stays owned, with no session —
     * `collected_item.session_id` is `SET NULL`.
     */
    suspend fun delete(session: WorkoutSession)

    /** The kinds of record [sessionId]'s sets hold, by catalogue exercise. */
    suspend fun getRecordTypes(sessionId: Long): Map<Long, Set<PrType>>

    /**
     * When the first session to finish strictly after [after] with a [type] record of [exerciseId] that beats all those
     * of the sessions finished by then finished, or null when there is none.
     */
    suspend fun getNextRecordFinish(
        exerciseId: Long,
        type: PrType,
        after: Long,
    ): Long?

    /**
     * Deletes every personal record of one of [exerciseIds] set by a session that finished in `[finishedFrom,
     * finishedUntil]`, both ends included — the records [replay] derives again — and runs [replay] with the records
     * those exercises hold from later sessions held aside, then puts those back exactly as they were.
     */
    suspend fun replayRecords(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
        replay: suspend () -> Unit,
    )

    /**
     * What the sessions that finished in `[finishedFrom, finishedUntil]`, both ends included, performed of
     * [exerciseIds]: one entry per session and exercise. Sessions come in the order they finished, then started, then
     * by id, and exercises in the order their first set was performed. A set carries its id, its figures and when it was
     * completed, and nothing else.
     */
    suspend fun getPerformedBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<PerformedExercise>
}
