package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.validation.SessionEffortValidator
import com.titan.core.domain.validation.ValidationResult
import kotlinx.coroutines.CancellationException

/**
 * Sets — or clears — what a workout burned and how the user rates it.
 *
 * Written from the recap, which is both the screen a workout ends on and the screen a past one is
 * reopened on, so like [RenameSessionUseCase] it makes no state check: a rating given to last
 * Tuesday's session is as much the point as one given a minute after finishing.
 *
 * Both figures are written together because they are edited together, on one card; either may be
 * null, and null clears it. A figure written here replaces the estimate [FinishSessionUseCase]
 * left, and clearing it does not bring the estimate back: an empty field is the user saying the
 * workout was not measured. They are bounded by [SessionEffortValidator] first, and a refusal is
 * [SessionError.EffortRejected] with nothing written.
 *
 * Only a figure that changes is bounded. The recap hands back the stored one alongside the one
 * being edited, and a restore writes rows without validating them, so checking both would let an
 * out-of-bounds calorie count from a backup refuse every star the user tapped afterwards.
 *
 * ### A changed figure is the user's
 *
 * Calories that change are stored as [CalorieSource.USER], so the recap stops calling them an
 * estimate and a figure read from Health Connect never replaces them. Cleared calories keep
 * [CalorieSource.USER] too, with no figure beside it: the user has said the workout was not
 * measured, and without the marker the next visit to the recap would fill the empty field from
 * Health Connect again (see [com.titan.core.domain.model.WorkoutSession.acceptsMeasuredCalories]).
 * Calories handed back unchanged — a star tapped, or the field saved as it was opened — keep the
 * source they had: an estimate the user did not touch is still an estimate.
 *
 * A star tapped says so (`keepCalories`) rather than handing back the figure on screen. The recap
 * reads Health Connect as it opens and can store a watch's figure a moment before the tap, while
 * the screen still shows the estimate: compared with the row, the estimate handed back with the
 * star would read as a figure the user typed, replace the measurement and, as
 * [CalorieSource.USER], keep every later measurement out. Kept, the calories stay as the row holds
 * them now.
 *
 * ### And goes to Health Connect
 *
 * A finished session's calories are written to Health Connect beside its session record, so a
 * change to them asks [healthConnectSync] to write the records again — which replaces the figure,
 * or removes it when it was cleared. A change to the rating alone asks for nothing: Health Connect
 * holds no rating. A session still running is left alone, as [RenameSessionUseCase] leaves it.
 *
 * `updatedAt` is left where it is, for the reason [RenameSessionUseCase] gives: neither figure is
 * a change to what was performed.
 *
 * @param healthConnectSync what queues the rewrite, or **null** to queue nothing. The app always
 *   passes one; null is for the tests of the figures themselves.
 */
class RecordSessionEffortUseCase(
    private val sessionRepository: SessionRepository,
    private val healthConnectSync: HealthConnectSyncScheduler? = null,
) {

    /**
     * Fails with [SessionError.SessionNotFound] for an id that no longer resolves, and with
     * [SessionError.EffortRejected] for a figure out of bounds.
     *
     * @param keepCalories whether the user left the calories alone — a star tapped — so that
     *   [calories] is ignored and the row keeps the figure it holds now, whatever that has become
     *   since the caller read it. See "A changed figure is the user's".
     */
    suspend operator fun invoke(
        sessionId: Long,
        calories: Int?,
        rating: Int?,
        keepCalories: Boolean = false,
    ): Result<Unit> {
        // One transaction from the read to the write, because the write is the whole row: a
        // figure the recap's Health Connect read stores in between — the heart rate, or a
        // watch's calories — would otherwise be written back over with the row as it was read.
        // The store is single-writer, so that read's own write waits for this one to commit.
        val outcome = runCatching {
            sessionRepository.atomically { write(sessionId, calories, rating, keepCalories) }
        }.getOrElse { failure ->
            // A cancellation is not a failed save: a caller whose scope has gone must not be told
            // the call came back.
            if (failure is CancellationException) throw failure
            return Result.failure(failure)
        }
        return outcome.map { caloriesChangedWhenFinished ->
            // Best-effort: the figure is saved, and a queue that refused the request leaves the old
            // one in Health Connect rather than a save that did not happen.
            if (caloriesChangedWhenFinished) runCatching { healthConnectSync?.requestSync(sessionId) }
        }
    }

    /**
     * Reads the row and writes the figures over it, inside [invoke]'s transaction.
     *
     * @return whether the calories of a finished session changed, which asks for a sync once the
     *   transaction has committed — or the refusal, with nothing written.
     */
    private suspend fun write(
        sessionId: Long,
        calories: Int?,
        rating: Int?,
        keepCalories: Boolean,
    ): Result<Boolean> {
        val session = sessionRepository.loadSession(sessionId)
            .getOrElse { return Result.failure(it) }

        val written = if (keepCalories) session.calories else calories
        val verdict = SessionEffortValidator.validate(
            calories = written.takeUnless { it == session.calories },
            rating = rating.takeUnless { it == session.rating },
        )
        if (verdict is ValidationResult.Invalid) return Result.failure(SessionError.EffortRejected(verdict.reason))
        val caloriesChanged = session.calories != written
        if (!caloriesChanged && session.rating == rating) return Result.success(false)

        val source = if (caloriesChanged) CalorieSource.USER else session.caloriesSource
        sessionRepository.update(session.copy(calories = written, caloriesSource = source, rating = rating))
        return Result.success(caloriesChanged && session.completedAt != null)
    }
}
