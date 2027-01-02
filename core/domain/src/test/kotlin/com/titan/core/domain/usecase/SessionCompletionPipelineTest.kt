package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeCollectedItemRepository
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakeGamificationRepository
import com.titan.core.domain.fake.FakePersonalRecordRepository
import com.titan.core.domain.fake.FakePetRepository
import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeQuestRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeUnlockRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.aSession
import com.titan.core.domain.fake.aSet
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.DropRates
import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.gamification.FoodDrop
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.SessionProgressionStep
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.StreakResult
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.XpAward
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.random.RandomSource
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/**
 * The cascade's three contracts — the order, the failure contract and the re-entry contract — against the real use
 * cases over in-memory stores.
 */
class SessionCompletionPipelineTest {

    private val rig = Rig()

    private val sessions get() = rig.sessions
    private val records get() = rig.records
    private val gamification get() = rig.gamification
    private val inventory get() = rig.inventory
    private val pets get() = rig.pets
    private val pipeline get() = rig.pipeline

    @Test
    fun `the steps run in the order records, xp, streak, achievements, loot`() =
        runTest {
            val journal = mutableListOf<String>()
            val journalled = Rig(journal)
            val sessionId = journalled.finishSession()

            journalled.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf("record", "xp", "streak", "achievement", "loot"), journal.distinct())
        }

    @Test
    fun `a record that beats an earlier one is paid for, which it could not be if xp ran first`() =
        runTest {
            pipeline(rig.finishSession(workingWeight = LIGHT_WEIGHT), FINISHED_AT)
            val later = FINISHED_AT.plusSeconds(DAY_SECONDS)
            val sessionId = rig.finishSession(completedAt = later)

            val progression = pipeline(sessionId, later)

            val broken = progression.recordsBroken.map(PersonalRecord::type).toSet()
            assertTrue(PrType.MAX_WEIGHT in broken)
            assertEquals(
                broken.map { XpEvent.PrBroken(it) }.toSet(),
                progression.xp.map { it.event }.filterIsInstance<XpEvent.PrBroken>().toSet(),
            )
            assertEquals(
                XpCalculator.XP_PER_PR * broken.size,
                progression.xp.filter { it.event is XpEvent.PrBroken }.sumOf { it.award.awarded },
            )
        }

    @Test
    fun `the first figure ever written for an exercise is recorded and not paid for`() =
        runTest {
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(BROKEN_TYPES, progression.recordsBroken.map(PersonalRecord::type).toSet())
            assertTrue(progression.xp.none { it.event is XpEvent.PrBroken })
        }

    @Test
    fun `warm-ups are not paid for`() =
        runTest {
            val sessionId = rig.finishSession(warmUpSets = 6)

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(PAID_SETS, progression.xp.count { it.event == XpEvent.SetLogged })
        }

    @Test
    fun `the first-record achievement unlocks on the session that broke the record`() =
        runTest {
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(Achievements.FIRST_SESSION.id, Achievements.FIRST_RECORD.id),
                progression.achievementsUnlocked.map { it.achievement.id },
            )
        }

    @Test
    fun `sessions that finished after this one do not count towards its achievements`() =
        runTest {
            repeat(Achievements.TEN_SESSIONS.threshold - 1) { day ->
                rig.finishSession(completedAt = FINISHED_AT.plusSeconds((day + 1) * DAY_SECONDS))
            }
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            val unlocked = progression.achievementsUnlocked.map { it.achievement.id }
            assertTrue(Achievements.FIRST_SESSION.id in unlocked)
            assertFalse(Achievements.TEN_SESSIONS.id in unlocked)
        }

    @Test
    fun `the session that reaches the highest threshold unlocks its achievement`() =
        runTest {
            repeat(Achievements.HUNDRED_SESSIONS.threshold - 1) { day ->
                rig.finishSession(completedAt = FINISHED_AT.minusSeconds((day + 1) * DAY_SECONDS))
            }
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertTrue(Achievements.HUNDRED_SESSIONS.id in progression.achievementsUnlocked.map { it.achievement.id })
        }

    @Test
    fun `a streak achievement is evaluated against the streak this session produced`() =
        runTest {
            val threshold = Achievements.FOUR_WEEK_STREAK.threshold
            gamification.seedStreak(weeks = threshold - 1, lastCountedAt = FINISHED_AT.minusSeconds(WEEK_SECONDS))
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(threshold, progression.streak?.weeks)
            assertTrue(
                progression.achievementsUnlocked.map { it.achievement.id }
                    .contains(Achievements.FOUR_WEEK_STREAK.id),
            )
        }

    @Test
    fun `the result carries every award, the session's and its achievements'`() =
        runTest {
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            val expected = XpCalculator.XP_PER_SESSION +
                XpCalculator.XP_PER_SET * PAID_SETS +
                XpCalculator.XP_PER_ACHIEVEMENT * 2
            assertEquals(expected, progression.xpAwarded)
            assertEquals(expected.toLong(), progression.totalXp)
            assertEquals(gamification.totalXp, progression.totalXp)
        }

    @Test
    fun `the result reports the level-ups the awards observed, without a second read`() =
        runTest {
            gamification.addXp(XpCalculator.xpRequiredForLevel(2).toInt() - 1, XpCalculator::levelForTotalXp)
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(XpCalculator.FIRST_LEVEL, progression.levelBefore)
            assertEquals(XpCalculator.levelForTotalXp(gamification.totalXp), progression.levelAfter)
            assertTrue(progression.leveledUp)
            assertTrue(progression.isComplete)
        }

    @Test
    fun `an achievement's award appears in the breakdown and beside what earned it`() =
        runTest {
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            val unlockEvents = progression.xp.map { it.event }.filterIsInstance<XpEvent.AchievementUnlocked>()
            assertEquals(
                progression.achievementsUnlocked.map { it.achievement.id },
                unlockEvents.map { it.achievementId },
            )
            assertEquals(
                progression.achievementsUnlocked.map { it.xp },
                progression.xp.filter { it.event is XpEvent.AchievementUnlocked }.map { it.award },
            )
        }

    @Test
    fun `a session that moved nothing reports empty rather than failing`() =
        runTest {
            val sessionId = rig.finishSession(workingSets = 0, warmUpSets = 0)

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(sessionId, progression.sessionId)
            assertTrue(progression.recordsBroken.isEmpty())
            assertTrue(progression.isComplete)
            assertEquals(XpCalculator.XP_PER_ACHIEVEMENT, progression.xpAwarded)
            assertEquals(StreakResult.Incremented(1), progression.streak?.result)
        }

    @Test
    fun `a store that refuses the records leaves the rest of the cascade running`() =
        runTest {
            records.insertFailure = IllegalStateException("the records table is not writable")
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.PR_DETECTION), progression.failures.map { it.step })
            assertTrue(progression.recordsBroken.isEmpty())
            assertEquals(
                XpCalculator.XP_PER_SESSION + XpCalculator.XP_PER_SET * PAID_SETS +
                    XpCalculator.XP_PER_ACHIEVEMENT,
                progression.xpAwarded,
            )
            assertEquals(StreakResult.Incremented(1), progression.streak?.result)
            assertEquals(
                listOf(Achievements.FIRST_SESSION.id),
                progression.achievementsUnlocked.map { it.achievement.id },
            )
        }

    @Test
    fun `a store that refuses the xp still moves the streak and unlocks the achievements`() =
        runTest {
            gamification.addXpFailure = IllegalStateException("the progress row is locked")
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(SessionProgressionStep.XP, SessionProgressionStep.ACHIEVEMENTS),
                progression.failures.map { it.step },
            )
            assertEquals(BROKEN_TYPES.size, progression.recordsBroken.size)
            assertEquals(StreakResult.Incremented(1), progression.streak?.result)
            assertTrue(Achievements.FIRST_SESSION.id in gamification.unlockedAchievements)
        }

    @Test
    fun `awards banked before the store refused are still reported`() =
        runTest {
            val paid = 3
            val torn = Rig(decorateGamification = { FailsAfter(it, awards = paid) })
            val sessionId = torn.finishSession()

            val progression = torn.pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(SessionProgressionStep.XP, SessionProgressionStep.ACHIEVEMENTS),
                progression.failures.map { it.step },
            )
            assertEquals(paid, progression.xp.size)
            assertEquals(XpCalculator.XP_PER_SESSION + XpCalculator.XP_PER_SET * 2, progression.xpAwarded)
            assertEquals(torn.gamification.totalXp, progression.totalXp)
        }

    @Test
    fun `records written before the store refused are still reported`() =
        runTest {
            val written = 2
            records.refuseWriteAfter = written
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.PR_DETECTION), progression.failures.map { it.step })
            assertEquals(records.inserted, progression.recordsBroken)
            assertEquals(written, progression.recordsBroken.size)
            assertEquals(
                XpCalculator.XP_PER_SESSION + XpCalculator.XP_PER_SET * PAID_SETS +
                    XpCalculator.XP_PER_ACHIEVEMENT * 2,
                progression.xpAwarded,
            )
        }

    @Test
    fun `achievements unlocked before the store refused are still reported`() =
        runTest {
            val sessionAwards = 1 + PAID_SETS
            val torn = Rig(decorateGamification = { FailsAfter(it, awards = sessionAwards + 1) })
            val sessionId = torn.finishSession()

            val progression = torn.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.ACHIEVEMENTS), progression.failures.map { it.step })
            assertEquals(
                listOf(Achievements.FIRST_SESSION.id),
                progression.achievementsUnlocked.map { it.achievement.id },
            )
            assertTrue(Achievements.FIRST_RECORD.id in torn.gamification.unlockedAchievements)
            assertEquals(sessionAwards + 1, progression.xp.size)
        }

    @Test
    fun `a streak that cannot be read takes the achievements with it rather than guessing`() =
        runTest {
            gamification.streakFailure = IllegalStateException("the progress row is locked")
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(SessionProgressionStep.STREAK, SessionProgressionStep.ACHIEVEMENTS),
                progression.failures.map { it.step },
            )
            assertNull(progression.streak)
            assertTrue(progression.achievementsUnlocked.isEmpty())
            assertTrue(gamification.unlockedAchievements.isEmpty())
        }

    @Test
    fun `a failed step is reported with its cause rather than swallowed`() =
        runTest {
            val cause = IllegalStateException("the records table is not writable")
            records.insertFailure = cause
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(cause, progression.failures.single().cause)
            assertEquals(false, progression.isComplete)
        }

    @Test
    fun `cancellation is not a failure and is rethrown`() =
        runTest {
            gamification.streakFailure = CancellationException("the caller's scope went away")
            val sessionId = rig.finishSession()

            val thrown = runCatching { pipeline(sessionId, FINISHED_AT) }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }

    @Test
    fun `running the cascade twice breaks no second record`() =
        runTest {
            val sessionId = rig.finishSession()
            pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertTrue(second.recordsBroken.isEmpty())
            assertEquals(BROKEN_TYPES.size, records.inserted.size)
        }

    @Test
    fun `running the cascade twice awards no second xp`() =
        runTest {
            val sessionId = rig.finishSession()
            val first = pipeline(sessionId, FINISHED_AT)
            val bankedAfterFirst = gamification.totalXp

            val second = pipeline(sessionId, FINISHED_AT)

            assertTrue(first.xpAwarded > 0)
            assertEquals(0, second.xpAwarded)
            assertEquals(bankedAfterFirst, gamification.totalXp)
        }

    @Test
    fun `running the cascade twice does not increment the streak twice`() =
        runTest {
            val sessionId = rig.finishSession()
            pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertEquals(StreakResult.Unchanged, second.streak?.result)
            assertEquals(1, second.streak?.weeks)
            assertEquals(1, gamification.streakWeeks)
        }

    @Test
    fun `running the cascade twice unlocks no achievement twice`() =
        runTest {
            val sessionId = rig.finishSession()
            val first = pipeline(sessionId, FINISHED_AT)
            val unlockedAfterFirst = gamification.unlockedAchievements

            val second = pipeline(sessionId, FINISHED_AT)

            assertEquals(2, first.achievementsUnlocked.size)
            assertTrue(second.achievementsUnlocked.isEmpty())
            assertEquals(unlockedAfterFirst, gamification.unlockedAchievements)
        }

    @Test
    fun `a cascade torn between detection and the awards completes what had not run`() =
        runTest {
            val sessionId = rig.finishSession()
            rig.detectPersonalRecords(sessionId)
            val recordsWritten = records.inserted

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(recordsWritten, records.inserted)
            assertEquals(1, gamification.streakWeeks)
            assertEquals(
                listOf(Achievements.FIRST_SESSION.id, Achievements.FIRST_RECORD.id),
                progression.achievementsUnlocked.map { it.achievement.id },
            )
            assertEquals(
                XpCalculator.XP_PER_SESSION + XpCalculator.XP_PER_SET * PAID_SETS +
                    XpCalculator.XP_PER_ACHIEVEMENT * 2,
                progression.xpAwarded,
            )
        }

    @Test
    fun `xp lost to a torn award run is not re-paid on re-entry`() =
        runTest {
            Achievements.ALL.forEach { gamification.unlockAchievement(it.id, FINISHED_AT) }
            gamification.addXpFailure = IllegalStateException("the progress row is locked")
            val sessionId = rig.finishSession()
            pipeline(sessionId, FINISHED_AT)
            gamification.addXpFailure = null

            val second = pipeline(sessionId, FINISHED_AT)

            assertEquals(0, second.xpAwarded)
            assertEquals(0L, gamification.totalXp)
        }

    @Test
    fun `a second session in a week that met its goal does not count the week twice`() =
        runTest {
            val morning = rig.finishSession(exerciseId = 10L)
            pipeline(morning, FINISHED_AT)
            val laterThatDay = FINISHED_AT.plusSeconds(HOUR_SECONDS * 2)
            val evening = rig.finishSession(exerciseId = 20L, completedAt = laterThatDay)

            val progression = pipeline(evening, laterThatDay)

            assertTrue(progression.xpAwarded > 0)
            assertEquals(StreakResult.Counted, progression.streak?.result)
            assertEquals(1, gamification.streakWeeks)
        }

    @Test
    fun `a quest the session completes is reported and paid`() =
        runTest {
            val rig = Rig(questCatalogue = listOf(ONE_SESSION_QUEST))
            rig.progression.setSessionsOn(FINISHED_AT.atZone(ZoneOffset.UTC).toLocalDate(), 1)
            val sessionId = rig.finishSession()

            val progression = rig.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(ONE_SESSION_QUEST), progression.questsCompleted.map { it.quest })
            assertTrue(
                "the quest's award is missing from the ledger",
                progression.xp.any { it.event == XpEvent.QuestCompleted(ONE_SESSION_QUEST.id, QUEST_XP) },
            )
            assertEquals(QUEST_XP, progression.questsCompleted.single().xp.awarded)
        }

    @Test
    fun `a quest that completes on a record sees the record this session broke`() =
        runTest {
            val rig = Rig(questCatalogue = listOf(ONE_RECORD_QUEST))
            val sessionId = rig.finishSession()

            val progression = rig.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(ONE_RECORD_QUEST), progression.questsCompleted.map { it.quest })
        }

    @Test
    fun `re-running the cascade completes no quest a second time`() =
        runTest {
            val rig = Rig(questCatalogue = listOf(ONE_SESSION_QUEST))
            rig.progression.setSessionsOn(FINISHED_AT.atZone(ZoneOffset.UTC).toLocalDate(), 1)
            val sessionId = rig.finishSession()

            rig.pipeline(sessionId, FINISHED_AT)
            val again = rig.pipeline(sessionId, FINISHED_AT)

            assertEquals(emptyList<Any>(), again.questsCompleted)
            assertEquals(1, rig.quests.written.size)
        }

    @Test
    fun `a quest store that refuses leaves the workout and every earlier step intact`() =
        runTest {
            val rig = Rig(questCatalogue = listOf(ONE_SESSION_QUEST))
            rig.progression.setSessionsOn(FINISHED_AT.atZone(ZoneOffset.UTC).toLocalDate(), 1)
            val sessionId = rig.finishSession()
            rig.quests.failNext = IllegalStateException("the quest table is not writable")

            val progression = rig.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.QUESTS), progression.failures.map { it.step })
            assertEquals(emptyList<Any>(), progression.questsCompleted)
            assertTrue("the earlier steps did not run", progression.recordsBroken.isNotEmpty())
            assertTrue("the session was not paid for", progression.xpAwarded > 0)
        }

    @Test
    fun `a streak that could not be read does not stop the quests`() =
        runTest {
            val rig = Rig(
                questCatalogue = listOf(ONE_SESSION_QUEST),
                decorateGamification = { FailingStreak(it) },
            )
            rig.progression.setSessionsOn(FINISHED_AT.atZone(ZoneOffset.UTC).toLocalDate(), 1)
            val sessionId = rig.finishSession()

            val progression = rig.pipeline(sessionId, FINISHED_AT)

            assertEquals(
                listOf(SessionProgressionStep.STREAK, SessionProgressionStep.ACHIEVEMENTS),
                progression.failures.map { it.step },
            )
            assertEquals(listOf(ONE_SESSION_QUEST), progression.questsCompleted.map { it.quest })
        }

    /** A store whose streak write refuses, leaving every other write working. */
    private class FailingStreak(private val delegate: GamificationRepository) :
        GamificationRepository by delegate {

        override suspend fun updateStreak(advance: (state: StreakState) -> StreakUpdate): StreakUpdate =
            error("the progress row is not writable")
    }

    @Test
    fun `with no pet the session grows nothing and that is not a failure`() =
        runTest {
            val progression = pipeline(rig.finishSession(), FINISHED_AT)

            assertNull(progression.pet)
            assertTrue(progression.isComplete)
        }

    @Test
    fun `a finished session grows the active pet once, and a re-run reports nothing`() =
        runTest {
            pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = FINISHED_AT)
            val sessionId = rig.finishSession(workingSets = 3, warmUpSets = 1)

            val first = pipeline(sessionId, FINISHED_AT)
            val again = pipeline(sessionId, FINISHED_AT)

            assertEquals(65L, first.pet?.xpGained)
            assertNull(again.pet)
            assertEquals(65L, pets.held.single().xp)
        }

    @Test
    fun `a failed xp step does not stop the pet growing in full`() =
        runTest {
            pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = FINISHED_AT)
            gamification.addXpFailure = IllegalStateException("the progress row is locked")

            val progression = pipeline(rig.finishSession(workingSets = 3), FINISHED_AT)

            assertTrue(SessionProgressionStep.XP in progression.failures.map { it.step })
            assertEquals(65L, progression.pet?.xpGained)
        }

    @Test
    fun `a run that died before the pet step pays the pet in full on re-entry`() =
        runTest {
            val torn = Rig(decorateGamification = { FailingPetClaim(it, times = 1) })
            torn.pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = FINISHED_AT)
            val sessionId = torn.finishSession(workingSets = 3)

            val first = torn.pipeline(sessionId, FINISHED_AT)
            val reEntered = torn.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.PET), first.failures.map { it.step })
            assertEquals("the xp claim was spent by the first run", 0, reEntered.xpAwarded)
            assertEquals(65L, reEntered.pet?.xpGained)
            assertEquals(65L, torn.pets.held.single().xp)
        }

    @Test
    fun `a pet step that throws is recorded under PET and leaves every earlier write intact`() =
        runTest {
            val failing = Rig(decorateGamification = { FailingPetClaim(it) })
            failing.pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = FINISHED_AT)
            val sessionId = failing.finishSession()

            val progression = failing.pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.PET), progression.failures.map { it.step })
            assertNull(progression.pet)
            assertTrue(progression.xpAwarded > 0)
            assertEquals(StreakResult.Incremented(1), progression.streak?.result)
            assertEquals(0L, failing.pets.held.single().xp)
        }

    @Test
    fun `with no titan a session drops no food`() =
        runTest {
            assertTrue(pipeline(rig.finishSession(), FINISHED_AT).foodDropped.isEmpty())
        }

    @Test
    fun `with a titan the session's food is reported beside its drop, and a re-run reports none`() =
        runTest {
            pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = FINISHED_AT)
            val sessionId = rig.finishSession(workingSets = 3)

            val first = pipeline(sessionId, FINISHED_AT)
            val again = pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(Collectibles.STEAK), first.foodDropped)
            assertEquals(DROPPED_COLLECTIBLE, first.lootDropped)
            assertTrue(again.foodDropped.isEmpty())
        }

    @Test
    fun `a workout trained in another app feeds the titan nothing, and still rolls its trophy`() =
        runTest {
            pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = FINISHED_AT)

            val progression = pipeline(rig.finishSession(workingSets = 3), FINISHED_AT, growsPet = false)

            assertTrue(progression.foodDropped.isEmpty())
            assertEquals(DROPPED_COLLECTIBLE, progression.lootDropped)
            assertEquals(listOf(DROPPED_COLLECTIBLE.id), inventory.recorded.map { it.collectibleId })
        }

    @Test
    fun `the drops step reports what the session's level-ups and achievements dropped, and rolls each once`() =
        runTest {
            val sessionId = rig.finishSession()
            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(rig.unlocks.unlocked.keys, progression.unlocked)
            assertTrue("the first session reached no event", rig.unlocks.claimed.isNotEmpty())
            assertTrue(progression.isComplete)
            val claims = rig.unlocks.claimed
            assertTrue(pipeline(sessionId, FINISHED_AT).unlocked.isEmpty())
            assertEquals(claims, rig.unlocks.claimed)
        }

    /** A store whose pet claim refuses [times] times, leaving every other write working. */
    private class FailingPetClaim(
        private val delegate: GamificationRepository,
        private var times: Int = Int.MAX_VALUE,
    ) : GamificationRepository by delegate {

        override suspend fun claimSessionPet(sessionId: Long): Boolean {
            if (times > 0) {
                times--
                error("the claim table is not writable")
            }
            return delegate.claimSessionPet(sessionId)
        }
    }

    @Test
    fun `a finished session's drop is reported and stored against the workout's moment`() =
        runTest {
            val sessionId = rig.finishSession()

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(DROPPED_COLLECTIBLE, progression.lootDropped)
            assertEquals(
                listOf(
                    CollectedItem(1L, DROPPED_COLLECTIBLE.id, DropSource.SESSION_FINISHED.key, FINISHED_AT),
                ),
                inventory.recorded,
            )
        }

    @Test
    fun `a session whose roll pays out nothing reports no drop and is not a failure`() =
        runTest {
            val rig = Rig(dropTable = NEVER_DROPS)
            val sessionId = rig.finishSession()

            val progression = rig.pipeline(sessionId, FINISHED_AT)

            assertNull(progression.lootDropped)
            assertTrue(rig.inventory.recorded.isEmpty())
            assertTrue(progression.isComplete)
        }

    @Test
    fun `re-running the cascade rolls no second drop`() =
        runTest {
            val sessionId = rig.finishSession()
            val first = pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertEquals(DROPPED_COLLECTIBLE, first.lootDropped)
            assertNull(second.lootDropped)
            assertEquals(1, inventory.recorded.size)
        }

    @Test
    fun `a second session rolls on a claim of its own`() =
        runTest {
            val morning = rig.finishSession(exerciseId = 10L)
            pipeline(morning, FINISHED_AT)
            val laterThatDay = FINISHED_AT.plusSeconds(HOUR_SECONDS * 2)
            val evening = rig.finishSession(exerciseId = 20L, completedAt = laterThatDay)

            val progression = pipeline(evening, laterThatDay)

            assertEquals(DROPPED_COLLECTIBLE, progression.lootDropped)
            assertEquals(2, inventory.recorded.size)
        }

    @Test
    fun `an inventory that refuses leaves the workout and every earlier step intact`() =
        runTest {
            val sessionId = rig.finishSession()
            inventory.failNext = IllegalStateException("the inventory is not writable")

            val progression = pipeline(sessionId, FINISHED_AT)

            assertEquals(listOf(SessionProgressionStep.LOOT), progression.failures.map { it.step })
            assertNull(progression.lootDropped)
            assertTrue("the earlier steps did not run", progression.recordsBroken.isNotEmpty())
            assertTrue("the session was not paid for", progression.xpAwarded > 0)
            assertEquals(1, gamification.streakWeeks)
            assertEquals(2, progression.achievementsUnlocked.size)
        }

    @Test
    fun `a drop lost to a refused write is not rolled again on re-entry`() =
        runTest {
            val sessionId = rig.finishSession()
            inventory.failNext = IllegalStateException("the inventory is not writable")
            pipeline(sessionId, FINISHED_AT)

            val second = pipeline(sessionId, FINISHED_AT)

            assertNull(second.lootDropped)
            assertTrue(inventory.recorded.isEmpty())
            assertTrue(second.isComplete)
        }

    /** The stores and the composition under test, bundled. */
    private class Rig(
        journal: MutableList<String>? = null,
        decorateGamification: (GamificationRepository) -> GamificationRepository = { it },
        questCatalogue: List<Quest> = emptyList(),
        dropTable: DropTableEvaluator = ALWAYS_DROPS,
    ) {

        val sessions = FakeSessionRepository()
        val records = FakePersonalRecordRepository()
        val gamification = FakeGamificationRepository()
        val quests = FakeQuestRepository()
        val progression = FakeProgressionRepository()
        val inventory = FakeCollectedItemRepository()
        val pets = FakePetRepository()
        val unlocks = FakeUnlockRepository()

        val preferences = FakeUserPreferencesRepository(UserPreferences(weeklyWorkoutGoal = 1))

        private val observedRecords: PersonalRecordRepository =
            journal?.let { JournallingRecords(records, it) } ?: records
        private val observedGamification: GamificationRepository =
            decorateGamification(journal?.let { JournallingGamification(gamification, it) } ?: gamification)
        private val observedInventory: CollectedItemRepository =
            journal?.let { JournallingInventory(inventory, it) } ?: inventory

        val detectPersonalRecords = PrDetectionUseCase(
            sessionRepository = sessions,
            exerciseRepository = FakeExerciseRepository(),
            personalRecordRepository = observedRecords,
            userPreferencesRepository = preferences,
        )

        private val awardXp = AwardXpUseCase(observedGamification)

        /** The quest step, over an empty catalogue unless a test asks for one. */
        private val completeQuests = QuestCompletionUseCase(
            questProgress = QuestProgressUseCase(
                progressionRepository = progression,
                personalRecordRepository = observedRecords,
                questRepository = quests,
                catalogue = questCatalogue,
            ),
            questRepository = quests,
            awardXp = awardXp,
        )

        /** The loot step, over a one-entry catalogue that always drops unless a test says otherwise. */
        private val rollLoot = LootRollUseCase(
            dropTable = dropTable,
            collectedItemRepository = observedInventory,
            gamificationRepository = observedGamification,
            petRepository = pets,
            sessionRepository = sessions,
            foodDrop = FoodDrop(RandomSource { 0 }),
        )

        val pipeline = SessionCompletionPipeline(
            detectPersonalRecords = detectPersonalRecords,
            awardXp = awardXp,
            triggerAchievements = AchievementTriggerUseCase(observedGamification, awardXp),
            completeQuests = completeQuests,
            rollLoot = rollLoot,
            growPet = growPetUseCase(
                sessionRepository = sessions,
                exerciseRepository = FakeExerciseRepository(),
                petRepository = pets,
                gamificationRepository = observedGamification,
            ),
            rollDrops = RollDropsUseCase(observedGamification, unlocks),
            sessionRepository = sessions,
            personalRecordRepository = observedRecords,
            gamificationRepository = observedGamification,
            userPreferencesRepository = preferences,
        )

        /**
         * A session already closed out, as [FinishSessionUseCase] leaves one: the row stamped and out of progress,
         * holding [warmUpSets] warm-ups and [workingSets] working sets on one exercise.
         */
        suspend fun finishSession(
            exerciseId: Long = 10L,
            workingSets: Int = 3,
            warmUpSets: Int = 1,
            completedAt: Instant = FINISHED_AT,
            workingWeight: Long = WORKING_WEIGHT,
        ): Long {
            val millis = completedAt.toEpochMilli()
            val sessionId = sessions.insert(
                aSession(completedAt = millis, isInProgress = false, lastActiveAt = millis, updatedAt = millis),
            )
            val sessionExerciseId = sessions.addExercise(sessionId = sessionId, exerciseId = exerciseId)
            repeat(warmUpSets) { addSet(sessionExerciseId, WARM_UP_WEIGHT, millis, SetType.WARMUP) }
            repeat(workingSets) { addSet(sessionExerciseId, workingWeight, millis, SetType.NORMAL) }
            return sessionId
        }

        private fun addSet(
            sessionExerciseId: Long,
            weight: Long,
            completedAt: Long,
            setType: SetType,
        ) {
            sessions.addSet(
                sessionExerciseId,
                aSet(
                    sessionExerciseId = sessionExerciseId,
                    setNumber = 0,
                    weight = weight,
                    reps = REPS,
                    setType = setType,
                    isCompleted = true,
                    completedAt = completedAt,
                ),
            )
        }
    }

    /** Notes that detection reached the records table, and otherwise changes nothing. */
    private class JournallingRecords(
        private val delegate: PersonalRecordRepository,
        private val journal: MutableList<String>,
    ) : PersonalRecordRepository by delegate {

        override suspend fun insertIfBetter(
            exerciseId: Long,
            type: PrType,
            record: PersonalRecord,
            isBetter: (current: PersonalRecord?) -> Boolean,
        ): PersonalRecord? {
            journal += "record"
            return delegate.insertIfBetter(exerciseId, type, record, isBetter)
        }
    }

    /** The same, for the three writes the other steps make. */
    private class JournallingGamification(
        private val delegate: GamificationRepository,
        private val journal: MutableList<String>,
    ) : GamificationRepository by delegate {

        override suspend fun addXp(
            delta: Int,
            levelForTotalXp: (totalXp: Long) -> Int,
        ): XpAward {
            journal += "xp"
            return delegate.addXp(delta, levelForTotalXp)
        }

        override suspend fun addEachXp(
            deltas: List<Int>,
            levelForTotalXp: (totalXp: Long) -> Int,
        ): List<XpAward> = deltas.map { addXp(it, levelForTotalXp) }

        override suspend fun updateStreak(advance: (state: StreakState) -> StreakUpdate): StreakUpdate {
            journal += "streak"
            return delegate.updateStreak(advance)
        }

        override suspend fun unlockAchievement(
            achievementId: String,
            unlockedAt: Instant,
        ): Boolean {
            journal += "achievement"
            return delegate.unlockAchievement(achievementId, unlockedAt)
        }
    }

    /** The same again, for the one row the loot step writes. */
    private class JournallingInventory(
        private val delegate: CollectedItemRepository,
        private val journal: MutableList<String>,
    ) : CollectedItemRepository by delegate {

        override suspend fun recordDrop(
            collectibleId: String,
            source: String,
            acquiredAt: Instant,
            sessionId: Long?,
        ) {
            journal += "loot"
            delegate.recordDrop(collectibleId, source, acquiredAt, sessionId)
        }
    }

    /** Banks [awards] awards and refuses every one after them. */
    private class FailsAfter(
        private val delegate: GamificationRepository,
        private val awards: Int,
    ) : GamificationRepository by delegate {

        private var banked = 0

        override suspend fun addXp(
            delta: Int,
            levelForTotalXp: (totalXp: Long) -> Int,
        ): XpAward {
            check(banked++ < awards) { "the progress row is locked" }
            return delegate.addXp(delta, levelForTotalXp)
        }

        override suspend fun addEachXp(
            deltas: List<Int>,
            levelForTotalXp: (totalXp: Long) -> Int,
        ): List<XpAward> {
            check(banked + deltas.size <= awards) { "the progress row is locked" }
            return deltas.map { addXp(it, levelForTotalXp) }
        }
    }

    private companion object {

        /** When the fixture's session finished. */
        val FINISHED_AT: Instant = Instant.parse("2026-03-02T18:00:00Z")

        const val QUEST_XP = 60

        /** The whole catalogue this suite rolls against. */
        val DROPPED_COLLECTIBLE = Collectible(
            id = "test_chalk",
            rarity = Rarity.COMMON,
            source = DropSource.SESSION_FINISHED,
        )

        /** Lowest roll there is: the first band, and its first entry. */
        val ALWAYS_DROPS = DropTableEvaluator(RandomSource { 0 }, listOf(DROPPED_COLLECTIBLE))

        /** Past the last band. */
        val NEVER_DROPS = DropTableEvaluator(
            RandomSource { DropRates.TOTAL_WEIGHT - 1 },
            listOf(DROPPED_COLLECTIBLE),
        )

        /** Met by the one session these tests finish. */
        val ONE_SESSION_QUEST = Quest(
            id = "one_session",
            metric = QuestMetric.SESSIONS_FINISHED,
            target = 1,
            period = QuestPeriod.WEEKLY,
            xpReward = QUEST_XP,
        )

        /** Met by the records PR detection writes for that session. */
        val ONE_RECORD_QUEST = Quest(
            id = "one_record",
            metric = QuestMetric.RECORDS_BROKEN,
            target = 1,
            period = QuestPeriod.WEEKLY,
            xpReward = QUEST_XP,
        )

        const val DAY_SECONDS = 24L * 60 * 60
        const val WEEK_SECONDS = 7 * DAY_SECONDS
        const val HOUR_SECONDS = 60L * 60

        const val WORKING_WEIGHT = 100_000L
        const val LIGHT_WEIGHT = 80_000L
        const val WARM_UP_WEIGHT = 40_000L
        const val REPS = 5

        /** The fixture's working sets: the warm-up before them pays nothing. */
        const val PAID_SETS = 3

        /** What the fixture beats on a fresh install. */
        val BROKEN_TYPES = setOf(
            PrType.MAX_WEIGHT,
            PrType.MAX_REPS,
            PrType.MAX_VOLUME,
            PrType.ESTIMATED_1RM,
        )
    }
}
