package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.SessionXp
import com.titan.core.domain.gamification.StreakCalculator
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
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Instant

/**
 * Everything that happens when a session is finished, in one ordered place. A step that throws is caught, recorded in
 * [SessionProgression.failures] and not rethrown.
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
) {

    /**
     * Runs every step for [sessionId] and returns what each one moved. Never throws for a step that failed.
     *
     * @param sessionId the session that has just been closed out.
     * @param finishedAt when that session finished.
     * @param growsPet false for a workout trained in another app, which spends its pet claim and grows nothing and pays
     *   the titan no food.
     */
    suspend operator fun invoke(
        sessionId: Long,
        finishedAt: Instant,
        growsPet: Boolean = true,
    ): SessionProgression {
        val failures = mutableListOf<SessionProgressionFailure>()

        val records = mutableListOf<PersonalRecord>()
        val beaten = mutableListOf<PersonalRecord>()
        runStep(SessionProgressionStep.PR_DETECTION, failures) {
            detectPersonalRecords(sessionId, into = records, beaten = beaten)
        }

        val xp = mutableListOf<XpGrant>()
        runStep(SessionProgressionStep.XP, failures) {
            awardSessionXp(sessionId, beaten, into = xp)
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
            failures = failures,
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
    ) {
        val sets = sessionRepository.getSetsForSession(sessionId).first()
        val events = SessionXp.eventsFor(sets, beatenRecords)

        if (!gamificationRepository.claimSessionXp(sessionId)) return

        events.forEach { event -> into += XpGrant(event, awardXp(event)) }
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
            sessionsFinished = sessionRepository.countFinishedBy(finishedAt.toEpochMilli()),
            currentStreak = counted.weeks,
            recordsBroken = personalRecordRepository.count(),
        )
    }

    /** Runs one step, returning its value, or null having recorded why it could not. */
    private suspend fun <T> runStep(
        step: SessionProgressionStep,
        failures: MutableList<SessionProgressionFailure>,
        block: suspend () -> T,
    ): T? {
        val outcome = runCatching { block() }
        val cause = outcome.exceptionOrNull() ?: return outcome.getOrNull()
        if (cause is CancellationException) throw cause
        failures += SessionProgressionFailure(step, cause)
        return null
    }
}
