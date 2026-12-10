package com.titan.core.domain.repository

import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.WorkoutSession

/**
 * What deleting a finished session needs of the store, beyond the reads [SessionRepository]
 * already offers.
 *
 * Its own interface rather than more methods on [SessionRepository], because each answers a
 * question only the delete asks: which records the deleted session held, how far after it each
 * of them shaped what came next, and which later sessions have to be judged again for them. See
 * [com.titan.core.domain.usecase.DeleteSessionUseCase] for why the records are derived again at
 * all, and why only over that stretch.
 */
interface SessionDeletionRepository {

    /**
     * Runs [block] as one transaction over the **whole** store, as
     * [HistoryImportRepository.atomically] does: the row's delete, the records it forgets and the
     * records the replay writes land together or not at all. A delete that failed half way would
     * leave the records of the exercises it touched missing until the next session beat them.
     *
     * Every other write in the app waits for [block], so it must hold nothing but database work.
     */
    suspend fun <T> atomically(block: suspend () -> T): T

    /**
     * Deletes [session]'s row, and with it everything that cascades from it: its exercises, its
     * sets, the personal records they set, and its XP, loot and pet claims. What it dropped stays
     * owned, with no session — `collected_item.session_id` is `SET NULL`.
     *
     * A session imported from Health Connect leaves its record id behind, in the same transaction,
     * for [HealthConnectSessionRepository.getDeletedImportIds] to answer with: the import
     * recognises a record by the id on a row, and without it the next import would bring the
     * session back.
     */
    suspend fun delete(session: WorkoutSession)

    /**
     * The kinds of record [sessionId]'s sets hold, by catalogue exercise. An exercise the session
     * set no record of is not in the map, so no set in it is empty, and a kind this build cannot
     * read is left out.
     */
    suspend fun getRecordTypes(sessionId: Long): Map<Long, Set<PrType>>

    /**
     * When the first session to finish strictly after [after] that holds a [type] record of
     * [exerciseId] finished, or null when none has — the end of the stretch a deleted record was
     * the one to beat.
     */
    suspend fun getNextRecordFinish(
        exerciseId: Long,
        type: PrType,
        after: Long,
    ): Long?

    /**
     * Deletes every personal record of one of [exerciseIds] set by a session that finished in
     * `[finishedFrom, finishedUntil]`, both ends included — the records [replay] derives again —
     * and runs [replay] with the records those exercises hold from later sessions held aside, then
     * puts those back exactly as they were.
     *
     * Held aside because detection judges a candidate against the **latest** record on file
     * ([PersonalRecordRepository.insertIfBetter]), and inside the stretch that has to be the one
     * before the session judged, not a record set after the stretch. They come back as the same
     * rows, ids included: nothing after the stretch changes, which is why it ends where it does.
     *
     * Bounded by the session's finish rather than the record's own `achieved_at`, for the reason
     * [HistoryImportRepository.forgetRecordsOfSessionsFinishedFrom] gives: detection runs per
     * session, so a session is replayed whole.
     */
    suspend fun replayRecords(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
        replay: suspend () -> Unit,
    )

    /**
     * The id of every finished session that finished in `[finishedFrom, finishedUntil]`, both
     * ends included, and holds one of [exerciseIds], in the order the sessions finished — and,
     * between two that finished at the same millisecond, the order they started — which is the
     * order detection has to run them in.
     *
     * Sessions imported from Health Connect have no exercises, so none is ever among them.
     */
    suspend fun getFinishedWithExercisesBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<Long>
}
