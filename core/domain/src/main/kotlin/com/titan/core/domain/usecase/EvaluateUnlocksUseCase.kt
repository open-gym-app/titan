package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Unlocks
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.UnlockProgress
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SparTally
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Stores whatever the user's training has newly earned.
 *
 * Runs after a finished session, as the cascade's last step, after a spar, and once after a backup
 * restore.
 * Idempotent by the store's key: a re-run writes nothing new, and an unlock is never taken back
 * when its condition lapses.
 *
 * It reads the user's training — the streak, the distance, the level — and nothing it writes is
 * ever read back by XP, records, the streak, quests or drops.
 *
 * ### When an unlock is stamped
 *
 * The distance is summed as of the moment judged, so a distance unlock is stamped with it. The
 * level, the streak and the spar tally are stored running figures with no history behind them,
 * so they can only be read as they stand now. While nothing has finished after the moment judged
 * — a workout finished just now, a history imported in order onto an empty device — that is the
 * same thing, and their unlocks are stamped with the moment too. Once a later session is on file
 * — an imported history replayed among the device's newer sessions — those figures already hold
 * the later training, so what they unlock is stamped with the clock instead: never earlier than
 * the user earned it.
 */
class EvaluateUnlocksUseCase(
    private val gamificationRepository: GamificationRepository,
    private val sessionRepository: SessionRepository,
    private val sparTally: SparTally,
    private val unlockRepository: UnlockRepository,
    private val clock: Clock = Clock.SYSTEM,
) {

    /**
     * @param at the moment judged: when the session just processed finished, or now.
     * @param distanceByThen [SessionRepository.getDistanceFinishedBy] at [at], when the caller
     *   already holds it — a history import keeps it as a running total — or null to read it.
     * @return the keys this call unlocked, in no particular order.
     */
    suspend operator fun invoke(
        at: Long = clock.nowMillis(),
        distanceByThen: Long? = null,
    ): Set<String> {
        val progress = gamificationRepository.observeProgress().first()
        val distance = distanceByThen ?: sessionRepository.getDistanceFinishedBy(at)

        val earned = Unlocks.earned(
            UnlockProgress(
                bestStreakWeeks = maxOf(progress?.currentStreak ?: 0, progress?.longestStreak ?: 0),
                distanceCentimetres = distance.coerceAtLeast(0),
                level = progress?.level ?: XpCalculator.FIRST_LEVEL,
                sparsWon = sparTally.sparsWon(),
            ),
        )
        if (earned.isEmpty()) return emptySet()

        val (asOfThen, asOfNow) = earned.partition { it.condition is UnlockCondition.DistanceKm }
        val nowStamp = if (asOfNow.isNotEmpty() && finishedAfter(at)) clock.nowMillis() else at
        return if (nowStamp == at) {
            unlockRepository.unlock(earned.mapTo(mutableSetOf()) { it.key }, at)
        } else {
            unlockRepository.unlock(asOfThen.mapTo(mutableSetOf()) { it.key }, at) +
                unlockRepository.unlock(asOfNow.mapTo(mutableSetOf()) { it.key }, nowStamp)
        }
    }

    /** Whether any session on file was closed out after [at]. */
    private suspend fun finishedAfter(at: Long): Boolean =
        at < Long.MAX_VALUE && sessionRepository.countFinishedBy(Long.MAX_VALUE) > sessionRepository.countFinishedBy(at)
}
