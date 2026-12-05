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
 * nothing on file says the later lift was the best. So the records of the session's exercises
 * are derived again from the moment it finished: those its later sessions set are forgotten, and
 * every later session that holds one of those exercises is run through detection again, for
 * those exercises alone, in the order the sessions finished. Every other exercise's records
 * never looked at this session and are left as they are. Afterwards the records of the session's
 * exercises are exactly the ones its remaining sets would have set, which is what a history the
 * session was never logged in would hold. Their XP is not paid — this calls detection, not
 * [SessionCompletionPipeline] — since the sessions that set them were paid when they finished.
 *
 * It runs inside one transaction with the delete ([SessionDeletionRepository.atomically]), so a
 * failure leaves the session and every record as they were. On a long history a session from
 * years ago replays a lot of sessions; that is the price of an answer that is right, paid once
 * on a rare action, rather than records that are quietly wrong for good.
 *
 * ### Health Connect
 *
 * A session Titan wrote has its records removed from Health Connect, queued after the delete has
 * committed ([HealthConnectSyncScheduler.requestDelete]) — the screen does not wait on another
 * app's provider, and whether anything is deleted there is decided when the job runs, by what is
 * granted then ([DeleteSessionFromHealthConnectUseCase]). Without Health Connect, or without the
 * permission, the local delete is the whole of it. The request carries the session's start,
 * since the row it could have been read from is gone.
 *
 * A session imported **from** Health Connect is deleted here alone. Its record is another app's,
 * which Titan may not delete and should not, and the import is kept from bringing it back by the
 * id the delete leaves behind — see [SessionDeletionRepository.delete] and
 * [ImportFromHealthConnectUseCase].
 *
 * ### No undo
 *
 * The screens ask first instead. An undo would have to put back the row, its sets, its records
 * — as they stood before the replay rewrote them — its three claims and the session its drops
 * named, and call back a Health Connect delete that may already have run. Held in memory until a
 * snackbar times out, that is a snapshot of a slice of the database; the confirmation costs one
 * tap on an action taken rarely.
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
            val exerciseIds = sessionRepository.getExercises(sessionId).first().mapTo(HashSet()) { it.exerciseId }

            // Uncancellable from here, as [DiscardSessionUseCase]'s delete is: a cancellation
            // between the commit and the request would leave the session's records in Health
            // Connect with nothing left to ask for their removal. The transaction itself is
            // all-or-nothing either way. The catch is inside, so a store failure comes back as a
            // value rather than across a coroutine boundary.
            withContext(NonCancellable) {
                runCatching {
                    deletions.atomically {
                        deletions.delete(session)
                        rederiveRecords(exerciseIds, finishedAt = session.completedAt ?: session.lastActiveAt)
                    }
                    if (!session.isImported) {
                        // Best-effort and after the commit: the session is gone either way, and a
                        // queue that refused the request must not turn a delete that happened into
                        // one the screen reports as failed.
                        runCatching { healthConnectSync?.requestDelete(session.id, session.createdAt) }
                    }
                    session
                }
            }
        }

    /**
     * Forgets the records of [exerciseIds] set from [finishedAt] on and detects them again, in
     * finishing order. See "Records that only stood because of it".
     */
    private suspend fun rederiveRecords(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ) {
        if (exerciseIds.isEmpty()) return
        deletions.forgetRecords(exerciseIds, finishedAt)
        deletions.getFinishedWithExercisesFrom(exerciseIds, finishedAt).forEach { later ->
            detectPersonalRecords(later, onlyExercises = exerciseIds)
        }
    }
}
