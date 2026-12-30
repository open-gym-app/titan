package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.SessionXp
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.AchievementMetric
import com.titan.core.domain.model.AchievementProgress
import com.titan.core.domain.model.AchievementUnlock
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PetGrowth
import com.titan.core.domain.model.QuestCompletion
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.SessionProgressionFailure
import com.titan.core.domain.model.SessionProgressionStep
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.model.XpGrant
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TransactionRunner
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Everything that happens when a session is finished, in one ordered place. A step that throws is caught, recorded in
 * [SessionProgression.failures] and not rethrown.
 *
 * @property transaction what runs the steps as one transaction, or null to let each write commit on its own.
 */
class SessionCompletionPipeline(
    private val detectPersonalRecords: PrDetectionUseCase,
    private val awardXp: AwardXpUseCase,
    private val triggerAchievements: AchievementTriggerUseCase,
    private val completeQuests: QuestCompletionUseCase,
    private val rollLoot: LootRollUseCase,
    private val growPet: GrowPetUseCase,
    private val rollDrops: RollDropsUseCase,
    private val sessionRepository: SessionRepository,
    private val personalRecordRepository: PersonalRecordRepository,
    private val gamificationRepository: GamificationRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val transaction: TransactionRunner? = null,
) {

    /**
     * Runs every step for [sessionId] and returns what each one moved. Throws for a step that failed only if
     * [inTransaction].
     *
     * @param sessionId the session that has just been closed out.
     * @param finishedAt when that session finished.
     * @param growsPet false for a workout trained in another app, which spends its pet claim and grows nothing and pays
     *   the titan no food.
     * @param inTransaction whether the caller already holds a transaction, which the steps then join. The first
     *   step to fail ends the cascade with an exception, which the caller must let roll the transaction back.
     *
     * Proof: `sessions/cascade-survives-a-failed-step`.
     */
    suspend operator fun invoke(
        sessionId: Long,
        finishedAt: Instant,
        growsPet: Boolean = true,
        inTransaction: Boolean = false,
    ): SessionProgression {
        val together = transaction.takeUnless { inTransaction }?.let {
            runTogether(it, sessionId, finishedAt, growsPet)
        }
        return together ?: runSteps(sessionId, finishedAt, growsPet, inTransaction)
    }

    /** Every step in one transaction, or null, with nothing written, if one of them failed. */
    private suspend fun runTogether(
        transaction: TransactionRunner,
        sessionId: Long,
        finishedAt: Instant,
        growsPet: Boolean,
    ): SessionProgression? {
        val outcome = runCatching {
            withContext(NonCancellable) {
                transaction.run {
                    runSteps(sessionId, finishedAt, growsPet, inTransaction = true)
                }
            }
        }
        outcome.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return outcome.getOrNull()
    }

    /** Every step in order. If [inTransaction], the first to fail is thrown as a [StepFailed]. */
    private suspend fun runSteps(
        sessionId: Long,
        finishedAt: Instant,
        growsPet: Boolean,
        inTransaction: Boolean,
    ): SessionProgression {
        val failures = Failures(sessionId, thrown = inTransaction)

        val records = mutableListOf<PersonalRecord>()
        val beaten = mutableListOf<PersonalRecord>()
        runStep(SessionProgressionStep.PR_DETECTION, failures) {
            detectPersonalRecords(sessionId, into = records, beaten = beaten)
        }

        val xp = mutableListOf<XpGrant>()
        runStep(SessionProgressionStep.XP, failures) {
            awardSessionXp(sessionId, beaten, into = xp, inTransaction = inTransaction)
        }

        val streak = runStep(SessionProgressionStep.STREAK, failures) {
            val weeklyGoal = userPreferencesRepository.observe().first().weeklyWorkoutGoal
            gamificationRepository.updateStreak { state -> StreakCalculator.advance(state, finishedAt, weeklyGoal) }
        }

        val unlocks = mutableListOf<AchievementUnlock>()
        runStep(SessionProgressionStep.ACHIEVEMENTS, failures) {
            triggerAchievements(progressAfter(streak, finishedAt), finishedAt, into = unlocks)
        }

        val quests = mutableListOf<QuestCompletion>()
        runStep(SessionProgressionStep.QUESTS, failures) {
            completeQuests(finishedAt, into = quests)
        }

        val looted = mutableListOf<Collectible>()
        runStep(SessionProgressionStep.LOOT, failures) {
            rollLoot.roll(sessionId, finishedAt, paysFood = growsPet, into = looted)
        }

        val petGrowth: PetGrowth? = runStep(SessionProgressionStep.PET, failures) {
            growPet(sessionId, grows = growsPet)
        }

        val unlocked = runStep(SessionProgressionStep.UNLOCKS, failures) {
            rollDrops(finishedAt.toEpochMilli())
        }.orEmpty().toSet()

        return SessionProgression(
            sessionId = sessionId,
            recordsBroken = records,
            xp = xp +
                unlocks.map { XpGrant(XpEvent.AchievementUnlocked(it.achievement.id), it.xp) } +
                quests.map { XpGrant(XpEvent.QuestCompleted(it.quest.id, it.quest.xpReward), it.xp) },
            streak = streak,
            achievementsUnlocked = unlocks,
            questsCompleted = quests,
            lootDropped = looted.firstOrNull { it.kind != CollectibleKind.FOOD },
            foodDropped = looted.filter { it.kind == CollectibleKind.FOOD },
            pet = petGrowth,
            unlocked = unlocked,
            failures = failures.recorded,
        )
    }

    /**
     * Banks the session's own awards into [into] — the session, its working sets and the records it beat, as
     * [SessionXp] decides — or nothing at all if this session's XP has already been claimed.
     */
    private suspend fun awardSessionXp(
        sessionId: Long,
        beatenRecords: List<PersonalRecord>,
        into: MutableList<XpGrant>,
        inTransaction: Boolean,
    ) {
        val sets = sessionRepository.getSetsForSession(sessionId).first()
        val events = SessionXp.eventsFor(sets, beatenRecords)

        if (!gamificationRepository.claimSessionXp(sessionId)) return

        awardXp.each(events, into, inTransaction)
    }

    /**
     * The three figures the catalogue is evaluated against, as of [finishedAt].
     *
     * @throws IllegalStateException if [streak] is null.
     */
    private suspend fun progressAfter(
        streak: StreakUpdate?,
        finishedAt: Instant,
    ): AchievementProgress {
        val counted = checkNotNull(streak) {
            "achievements cannot be evaluated against a streak that could not be read"
        }
        return AchievementProgress(
            sessionsFinished = sessionRepository.countFinishedBy(
                finishedAt.toEpochMilli(),
                atMost = triggerAchievements.enoughOf(AchievementMetric.SESSIONS_FINISHED),
            ),
            currentStreak = counted.weeks,
            recordsBroken = personalRecordRepository.count(
                atMost = triggerAchievements.enoughOf(AchievementMetric.RECORDS_BROKEN),
            ),
        )
    }

    /** Runs one step, returning its value, or null having handed [failures] why it could not. */
    private suspend fun <T> runStep(
        step: SessionProgressionStep,
        failures: Failures,
        block: suspend () -> T,
    ): T? {
        val outcome = runCatching { block() }
        val cause = outcome.exceptionOrNull() ?: return outcome.getOrNull()
        if (cause is CancellationException) throw cause
        failures.add(step, cause)
        return null
    }

    /** The failed steps of [sessionId]'s cascade: [recorded], or [thrown] at the first. */
    private class Failures(
        private val sessionId: Long,
        private val thrown: Boolean,
    ) {
        val recorded = mutableListOf<SessionProgressionFailure>()

        fun add(
            step: SessionProgressionStep,
            cause: Throwable,
        ) {
            if (thrown) throw StepFailed(sessionId, step, cause)
            recorded += SessionProgressionFailure(step, cause)
        }
    }

    /** Rolls back the transaction the steps of a cascade share. */
    private class StepFailed(
        sessionId: Long,
        step: SessionProgressionStep,
        cause: Throwable,
    ) : IllegalStateException(
        "session $sessionId failed at $step: ${cause.message ?: cause::class.java.simpleName}",
        cause,
    )
}
