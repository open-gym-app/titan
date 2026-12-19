package com.titan.feature.progression.quests

import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeQuestCompletions
import com.titan.core.domain.fake.FakeRecordTally
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.LevelTitles
import com.titan.core.domain.gamification.Quests
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.UnlockedAchievement
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.QuestProgressUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/** The quest log's state assembly: five reads combined, and the catalogues walked. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuestLogViewModelTest {

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }

    private val gamification = FakeGamificationReads()
    private val records = FakeRecordTally()
    private val completions = FakeQuestCompletions()
    private val collected = FakeCollectedItemReads()

    /** Pinned to [NOW]. */
    private val clock = Clock { NOW.toEpochMilli() }

    private val settings = FakeUserPreferencesRepository()

    @Test
    fun `the milestone count is held over the whole catalogue`() =
        runTest {
            gamification.unlocked.value = listOf(unlock("first_session"), unlock("first_record"))

            val state = collect()

            assertEquals(2, state().achievementsUnlocked)
            assertEquals(Achievements.ALL.size, state().achievementsTotal)
        }

    @Test
    fun `an id on file that matches no catalogue entry does not inflate the count`() =
        runTest {
            gamification.unlocked.value = listOf(unlock("a_milestone_from_an_older_build"))

            val state = collect()

            assertEquals(0, state().achievementsUnlocked)
            assertEquals(Achievements.ALL.size, state().achievementsTotal)
        }

    @Test
    fun `the rank comes from the table rather than from the level number`() =
        runTest {
            gamification.progress.value = UserProgress(totalXp = 14_853, level = 40)

            assertEquals(LevelTitles.STEEL_FORGED, collect()().levelTitle)
        }

    @Test
    fun `a level past the end of the table keeps the last rank`() =
        runTest {
            gamification.progress.value = UserProgress(totalXp = 99_999, level = 400)

            assertEquals(LevelTitles.LEGEND, collect()().levelTitle)
        }

    @Test
    fun `a brand-new user is level one, newcomer, with nothing held`() =
        runTest {
            val state = collect()

            assertEquals(1, state().progress.level)
            assertEquals(LevelTitles.NEWCOMER, state().levelTitle)
            assertEquals(0, state().achievementsUnlocked)
            assertFalse("a user who has never trained is not tying a streak", state().isOnBestStreak)
        }

    @Test
    fun `a brand-new user gets the whole board rather than an empty section`() =
        runTest {
            val state = collect()

            assertEquals(Quests.ALL, state().quests.map { it.quest })
            assertTrue("nothing should be complete", state().quests.none { it.isComplete })
            assertFalse(state().showsEmptyQuests)
        }

    @Test
    fun `a run that ties the best is reported as the best`() =
        runTest {
            gamification.progress.value = UserProgress(currentStreak = 7, longestStreak = 7)

            assertTrue(collect()().isOnBestStreak)
        }

    @Test
    fun `a run short of the best is not`() =
        runTest {
            gamification.progress.value = UserProgress(currentStreak = 3, longestStreak = 21)

            assertFalse(collect()().isOnBestStreak)
        }

    @Test
    fun `xp banked while the screen is open moves the level and the rank`() =
        runTest {
            val state = collect()
            assertEquals(1, state().progress.level)

            gamification.progress.value = UserProgress(totalXp = 4_974, level = 20)

            assertEquals(20, state().progress.level)
            assertEquals(LevelTitles.IRON_DISCIPLE, state().levelTitle)
        }

    @Test
    fun `an achievement unlocked while the screen is open moves the count`() =
        runTest {
            val state = collect()
            assertEquals(0, state().achievementsUnlocked)

            gamification.unlocked.value = listOf(unlock("first_session"))

            assertEquals(1, state().achievementsUnlocked)
        }

    @Test
    fun `a quest completed while the screen is open is marked complete`() =
        runTest {
            val state = collect()
            assertTrue(state().quests.none { it.isComplete })

            completions.completed.value = setOf(Quests.WEEKLY_RECORD.id)

            assertEquals(
                listOf(Quests.WEEKLY_RECORD),
                state().quests.filter { it.isComplete }.map { it.quest },
            )
        }

    @Test
    fun `a record broken while the screen is open moves the quest that counts records`() =
        runTest {
            val state = collect()
            assertEquals(0, state().questFor(Quests.WEEKLY_RECORD).progress)

            records.tally.value = RecordTally(records = 3, exercises = 2)

            assertEquals(3, state().questFor(Quests.WEEKLY_RECORD).progress)
            assertEquals(3, state().questFor(Quests.MONTHLY_RECORDS).progress)
        }

    @Test
    fun `the stored allowance is carried through when it is already this month's`() =
        runTest {
            gamification.streak.value = StreakState(
                protection = StreakProtection(remaining = 1, period = THIS_MONTH),
            )

            val state = collect()

            assertEquals(1, state().protection.remaining)
        }

    @Test
    fun `an allowance stamped with an earlier month is replenished for the month being drawn`() =
        runTest {
            gamification.streak.value = StreakState(
                protection = StreakProtection(remaining = 0, period = THIS_MONTH.minusMonths(1)),
            )

            val state = collect()

            assertEquals(StreakProtection.MONTHLY_ALLOWANCE, state().protection.remaining)
            assertEquals(THIS_MONTH, state().protection.period)
        }

    @Test
    fun `a protection spent while the screen is open lowers the count`() =
        runTest {
            gamification.streak.value = StreakState(
                protection = StreakProtection(remaining = 1, period = THIS_MONTH),
            )
            val state = collect()
            assertEquals(1, state().protection.remaining)

            gamification.streak.value = StreakState(
                protection = StreakProtection(remaining = 0, period = THIS_MONTH),
            )

            assertEquals(0, state().protection.remaining)
        }

    @Test
    fun `this week's sessions are drawn against the user's own goal`() =
        runTest {
            settings.setWeeklyWorkoutGoal(3)
            gamification.streak.value = StreakState(lastCountedAt = YESTERDAY, weekSessions = 2)

            val state = collect()

            assertEquals(2, state().sessionsThisWeek)
            assertEquals(3, state().weeklyGoal)
        }

    @Test
    fun `a count from an earlier week is not this week's`() =
        runTest {
            gamification.streak.value = StreakState(lastCountedAt = LAST_WEEK, weekSessions = 4)

            val state = collect()

            assertEquals(0, state().sessionsThisWeek)
        }

    @Test
    fun `a streak whose last week met its goal is still standing`() =
        runTest {
            gamification.progress.value = UserProgress(currentStreak = 5, lastCountedAt = LAST_WEEK, weekGoalMet = true)

            assertTrue(collect()().isStreakLive)
        }

    @Test
    fun `a streak whose last week fell short has lapsed`() =
        runTest {
            gamification.progress.value = UserProgress(
                currentStreak = 5,
                lastCountedAt = LAST_WEEK,
                weekGoalMet = false,
            )

            assertFalse(collect()().isStreakLive)
        }

    @Test
    fun `a drop is paired with the catalogue entry that describes it`() =
        runTest {
            collected.recent.value = listOf(drop(Collectibles.PET_EGG.id))

            val state = collect()

            assertEquals(Collectibles.PET_EGG, state().recentLoot.single().collectible)
            assertTrue(state().showsLoot)
        }

    @Test
    fun `a drop this build cannot name is kept, without a catalogue entry`() =
        runTest {
            collected.recent.value = listOf(drop("a_collectible_from_the_future"))

            val state = collect()

            assertEquals(1, state().recentLoot.size)
            assertEquals(null, state().recentLoot.single().collectible)
        }

    @Test
    fun `a user with no drops does not get a loot section`() =
        runTest {
            val state = collect()

            assertTrue(state().recentLoot.isEmpty())
            assertFalse(state().showsLoot)
        }

    @Test
    fun `the loot read is asked for a bounded number of rows`() =
        runTest {
            collect()

            assertTrue((collected.requestedLimit ?: 0) >= 1)
        }

    @Test
    fun `a drop earned while the screen is open appears without it being re-created`() =
        runTest {
            val state = collect()
            assertFalse(state().showsLoot)

            collected.recent.value = listOf(drop(Collectibles.IRON_CROWN.id))

            assertTrue(state().showsLoot)
            assertEquals(Collectibles.IRON_CROWN, state().recentLoot.single().collectible)
        }

    /** Starts collecting and hands back a reader for the latest state. */
    private fun TestScope.collect(): () -> QuestLogUiState {
        val viewModel = QuestLogViewModel(
            gamificationRepository = gamification,
            collectedItems = collected,
            questProgress = QuestProgressUseCase(
                progressionRepository = FakeProgressionRepository(),
                personalRecordRepository = records,
                questRepository = completions,
            ),
            userPreferences = settings,
            clock = clock,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return { viewModel.uiState.value }
    }

    private fun QuestLogUiState.questFor(quest: Quest) = quests.single { it.quest == quest }

    private fun unlock(id: String) = UnlockedAchievement(achievementId = id, unlockedAt = Instant.EPOCH)

    private fun drop(
        collectibleId: String,
        id: Long = 1,
    ) = CollectedItem(
        id = id,
        collectibleId = collectibleId,
        source = DropSource.SESSION_FINISHED.key,
        acquiredAt = NOW,
    )

    private companion object {

        /** Mid-March 2026. */
        val NOW: Instant = YearMonth.of(2026, 3).atDay(14).atStartOfDay(ZoneOffset.UTC).toInstant()

        /** The Friday before [NOW], a Saturday: the same week. */
        val YESTERDAY: Instant = NOW.minus(Duration.ofDays(1))

        /** A week before [NOW]: the week before. */
        val LAST_WEEK: Instant = NOW.minus(Duration.ofDays(7))

        val THIS_MONTH: YearMonth = YearMonth.of(2026, 3)
    }
}
