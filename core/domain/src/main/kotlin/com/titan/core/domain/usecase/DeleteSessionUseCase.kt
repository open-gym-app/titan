package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Deletes a finished session from the history, and asks for the records Titan wrote for it to be
 * taken out of Health Connect.
 *
 * The finished counterpart of [DiscardSessionUseCase], which only ever deals with the session in
 * progress. A session still running is refused with [SessionError.SessionStillInProgress]: it is
 * discarded, not deleted, and the discard is what also ends it. One that is not there is refused
 * with [SessionError.SessionNotFound].
 *
 * ### What goes with it
 *
 * The row cascades to its exercises and sets, the personal records those sets set, and its XP,
 * loot and pet claims — see [SessionDeletionRepository.delete]. What it dropped stays owned.
 *
 * What stays, deliberately, is everything the session *earned*: the XP it paid, the
 * achievements it unlocked, the quests it completed, the pet growth and the titan's unlocks. That
 * is the trade [com.titan.core.domain.model.QuestProgress] states — the app does not take XP
 * back — and the rest follows from it, since each of them was paid for, in XP or in the user's
 * attention, the moment it was announced. Taking an achievement back because a session was
 * deleted would also teach that deleting a workout costs something, which is the opposite of
 * what an honest history wants.
 *
 * **The streak stays as it is too**, for a reason of its own: it cannot be worked out again. It
 * is a run of weeks each judged against the weekly goal in force at the time, with protections
 * spent from a monthly allowance along the way, and neither the goal's history nor what was
 * spent is stored. [com.titan.core.domain.gamification.StreakCalculator] judges a week once, as
 * it closes, and a week already judged keeps its answer — the same rule a history import lives
 * with when it lands older workouts behind the last counted one. The count of sessions in the
 * week in progress stays as well, for the same reason: whether the deleted session was counted
 * at all is not recorded.
 *
 * Quests in progress need nothing: [QuestProgressUseCase] derives their progress from the
 * sessions there are, so it drops with the row. A completed quest is a row of its own and stays.
 *
 * ### Records that only stood because of it
 *
 * A personal record is a record against the ones before it ([PrDetectionUseCase]). The records
 * the session set go with its sets, but the sessions after it were judged against them: a later
 * lift that fell short of a record set here is no record on file, and once that record is gone
 * nothing on file says the later lift was the best. So those records are derived again: the ones
 * set over the stretch the deleted session shaped are forgotten, and every session in it is run
 * through detection again, for the exercises concerned alone, in the order the sessions finished.
 * Afterwards the records are the ones the remaining sets would have set, which is what a history
 * the session was never logged in would hold — judged, like every detection, by the settings in
 * force now. A user who has changed the one-rep-max formula since gets the stretch's estimated
 * records worked out with the new one, against records on either side of it worked out with the
 * old: which formula set a record is not stored, so the old one cannot be used again. Their XP is
 * not paid — this calls detection, not [SessionCompletionPipeline] — since the sessions that set
 * them were paid when they finished.
 *
 * The stretch is as short as the records allow, because detection compares with the record on
 * file and nothing else:
 *
 * - **Only the exercises the session holds a record of.** A kind of record the session did not
 *   set was not beaten by it, so the record every later session was judged against is the one
 *   that stood before it, whether the session is there or not.
 * - **Only until each kind's next record.** The first later session to set a record of the same
 *   exercise and kind beat the deleted one, so it beats everything in between too, and from it on
 *   the record on file is the one it was. An exercise is replayed up to and including the latest
 *   of those next records across its kinds, and to the end of the history when one of its kinds
 *   was never beaten. The records after that are held aside while the stretch is judged, since
 *   detection compares with the latest record on file, and put back as they were
 *   ([SessionDeletionRepository.replayRecords]).
 *
 * Every other exercise's records never looked at this session and are left as they are. A recent
 * workout logged by mistake has no sessions after it, and a session that set no record has
 * nothing to replay; the worst case, an old session holding a record nothing has beaten since,
 * replays every later session holding that exercise (`LargeHistoryBenchmarkTest` holds it to a
 * budget at the target scale).
 *
 * It runs inside one transaction with the delete ([SessionDeletionRepository.atomically]), so a
 * failure leaves the session and every record as they were. The stretch is read inside it too,
 * before the delete, while the session's own records are still on file to say what it held.
 *
 * ### Health Connect
 *
 * A session Titan wrote has its records removed from Health Connect, queued after the delete has
 * committed ([HealthConnectSyncScheduler.requestDelete]) — the screen does not wait on another
 * app's provider, and whether anything is deleted there is decided when the job runs, by what is
 * granted then ([DeleteSessionFromHealthConnectUseCase]). Without Health Connect, or without the
 * permission, the local delete is the whole of it. The request carries the session's start and
 * finish, since the row they could have been read from is gone.
 *
 * A session imported **from** Health Connect is deleted here alone. Its record is another app's,
 * which Titan may not delete and should not, and the import is kept from bringing it back by the
 * id the delete leaves behind — see [SessionDeletionRepository.delete] and
 * [ImportFromHealthConnectUseCase].
 *
 * A session logged here that another app also recorded is the other way round, and nothing is
 * kept for it. The import passed over the other app's record only because this session started at
 * the same instant, so once it is gone an import that still reads that far back brings the record
 * in as an imported session: it is a workout Health Connect holds, which the delete did not touch
 * and could not. Deleting that one too is remembered like any import's delete. Keeping it out
 * instead would mean remembering the start of every session deleted here, for a record the user
 * may well want once the copy they logged by hand is gone.
 *
 * ### No undo
 *
 * The screens ask first instead. An undo would have to put back the row, its sets, its records
 * — as they stood before the replay rewrote them — its three claims and the session its drops
 * named, and call back a Health Connect delete that may already have run. Held in memory until a
 * snackbar times out, that is a snapshot of a slice of the database; the confirmation costs one
 * tap on an action taken rarely.
 *
 * Holding the delete back until the snackbar has gone, and hiding the row meanwhile, does not fit
 * either. The recap leaves the moment its session is gone, so the snackbar would outlive the screen
 * it undoes from, and every other screen — the records, the charts, the quests — would go on
 * reading the session in the meantime, and a process that died before the snackbar did would never
 * delete it at all.
 *
 * Runs under [SessionLifecycleLock], so no finish lands between the records it forgets and the
 * ones it writes: a finish runs detection too, under the same lock, and two detections over one
 * exercise interleaved would each be judging records the other was replacing.
 */
class DeleteSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val deletions: SessionDeletionRepository,
    private val detectPersonalRecords: PrDetectionUseCase,
    private val healthConnectSync: HealthConnectSyncScheduler?,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * Deletes [sessionId].
     *
     * @return the deleted session as it was, for a caller that names it in what it says next.
     */
    suspend operator fun invoke(sessionId: Long): Result<WorkoutSession> =
        lock.withTransition {
            val session = sessionRepository.getById(sessionId).first()
                ?: return@withTransition Result.failure(SessionError.SessionNotFound(sessionId))
            if (session.isInProgress) {
                return@withTransition Result.failure(SessionError.SessionStillInProgress(sessionId))
            }
            val finishedAt = session.completedAt ?: session.lastActiveAt

            // Uncancellable from here, as [DiscardSessionUseCase]'s delete is: a cancellation
            // between the commit and the request would leave the session's records in Health
            // Connect with nothing left to ask for their removal. The transaction itself is
            // all-or-nothing either way. The catch is inside, so a store failure comes back as a
            // value rather than across a coroutine boundary.
            withContext(NonCancellable) {
                runCatching {
                    deletions.atomically {
                        val reach = replayReach(session.id, finishedAt)
                        deletions.delete(session)
                        rederiveRecords(reach, finishedAt)
                    }
                    if (!session.isImported) {
                        // Best-effort and after the commit: the session is gone either way, and a
                        // queue that refused the request must not turn a delete that happened into
                        // one the screen reports as failed.
                        runCatching { healthConnectSync?.requestDelete(session.id, session.createdAt, finishedAt) }
                    }
                    session
                }
            }
        }

    /**
     * Each exercise [sessionId] holds a record of, to the finish of the last session its records
     * have to be derived again up to — [Long.MAX_VALUE] for the rest of the history. Read before
     * the delete, while the session's records are still on file. See "Records that only stood
     * because of it".
     */
    private suspend fun replayReach(
        sessionId: Long,
        finishedAt: Long,
    ): Map<Long, Long> =
        deletions.getRecordTypes(sessionId)
            .mapValues { (exerciseId, types) ->
                types.maxOf { type ->
                    deletions.getNextRecordFinish(exerciseId, type, after = finishedAt) ?: Long.MAX_VALUE
                }
            }

    /**
     * Forgets the records each exercise of [reach] set from [finishedAt] up to its reach and
     * detects them again, in finishing order.
     *
     * Exercises that reach as far go in one pass. Records of different exercises never compare
     * with each other, so the passes are independent; a session holding exercises of two passes
     * is read by both, which only happens over a stretch that ended at a record.
     */
    private suspend fun rederiveRecords(
        reach: Map<Long, Long>,
        finishedAt: Long,
    ) {
        reach.entries.groupBy(keySelector = { it.value }, valueTransform = { it.key }).forEach { (until, ids) ->
            val exerciseIds = ids.toSet()
            deletions.replayRecords(exerciseIds, finishedFrom = finishedAt, finishedUntil = until) {
                deletions.getFinishedWithExercisesBetween(exerciseIds, finishedAt, until).forEach { later ->
                    detectPersonalRecords(later, onlyExercises = exerciseIds)
                }
            }
        }
    }
}
