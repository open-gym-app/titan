package com.titan.feature.progression.quests

import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.LevelTitles
import com.titan.core.domain.gamification.Quests
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.MILLIGRAMS_PER_KILOGRAM
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.UserProgress
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset

/** A lifter several months in: mid-level, a live streak, most of the board part-way done. */
internal fun populatedQuestLog(): QuestLogUiState {
    val progress = UserProgress(
        totalXp = 14_853,
        level = 40,
        currentStreak = 6,
        longestStreak = 21,
    )
    return QuestLogUiState(
        progress = progress,
        levelTitle = LevelTitles.forLevel(progress.level),
        quests = board(
            at(quest = Quests.WEEKLY_SESSIONS, progress = 3),
            at(quest = Quests.WEEKLY_SESSIONS_PLUS, progress = 3),
            at(quest = Quests.WEEKLY_RECORD, progress = 1),
            at(quest = Quests.WEEKLY_VOLUME, progress = kilograms(count = 14_200)),
            at(quest = Quests.MONTHLY_SESSIONS, progress = 9),
            at(quest = Quests.MONTHLY_RECORDS, progress = 2),
            at(quest = Quests.MONTHLY_VOLUME, progress = kilograms(count = 51_000)),
        ),
        achievementsUnlocked = 3,
        achievementsTotal = ACHIEVEMENT_TOTAL,
        protection = StreakProtection(remaining = 0, period = FIXTURE_MONTH),
        sessionsThisWeek = 2,
        weeklyGoal = 4,
        recentLoot = listOf(
            drop(Collectibles.PET_EGG, daysAgo = 1),
            drop(Collectibles.LIFTING_STRAP, daysAgo = 4),
            drop(Collectibles.CHALK_BLOCK, daysAgo = 6),
        ),
        isLoading = false,
    )
}

/** A brand-new install: level 1, no streak, nothing unlocked, every quest at zero. */
internal fun emptyQuestLog(): QuestLogUiState {
    val progress = UserProgress()
    return QuestLogUiState(
        progress = progress,
        levelTitle = LevelTitles.forLevel(progress.level),
        quests = board(*Quests.ALL.map { at(quest = it, progress = 0) }.toTypedArray()),
        achievementsUnlocked = 0,
        achievementsTotal = ACHIEVEMENT_TOTAL,
        protection = StreakProtection(),
        recentLoot = emptyList(),
        isLoading = false,
    )
}

/** The moment after a level-up: a level just reached. */
internal fun justLevelledUpQuestLog(): QuestLogUiState {
    val progress = UserProgress(
        totalXp = 4_974,
        level = 20,
        currentStreak = 3,
        longestStreak = 3,
    )
    return QuestLogUiState(
        progress = progress,
        levelTitle = LevelTitles.forLevel(progress.level),
        quests = board(
            at(quest = Quests.WEEKLY_SESSIONS, progress = 3),
            at(quest = Quests.WEEKLY_SESSIONS_PLUS, progress = 3),
            at(quest = Quests.WEEKLY_RECORD, progress = 0),
            at(quest = Quests.WEEKLY_VOLUME, progress = kilograms(count = 8_000)),
            at(quest = Quests.MONTHLY_SESSIONS, progress = 5),
            at(quest = Quests.MONTHLY_RECORDS, progress = 1),
            at(quest = Quests.MONTHLY_VOLUME, progress = kilograms(count = 24_000)),
        ),
        achievementsUnlocked = 1,
        achievementsTotal = ACHIEVEMENT_TOTAL,
        protection = StreakProtection(remaining = 1, period = FIXTURE_MONTH),
        sessionsThisWeek = 3,
        isWeekGoalMet = true,
        weeklyGoal = 3,
        recentLoot = listOf(drop(Collectibles.WORN_WRISTBAND, daysAgo = 2)),
        isLoading = false,
    )
}

/** The board, with each quest at the progress given. */
private fun at(
    quest: Quest,
    progress: Long,
): Pair<Quest, Long> = quest to progress

private fun board(vararg entries: Pair<Quest, Long>): List<QuestProgress> =
    entries.map { (quest, progress) ->
        QuestProgress(
            quest = quest,
            progress = progress,
            isComplete = quest.isMetBy(progress),
            periodStart = quest.period.startOf(FIXTURE_DAY),
        )
    }

/** What the shipped catalogue holds. */
private const val ACHIEVEMENT_TOTAL = 6

/** Wednesday 3 September 2025. */
private val FIXTURE_DAY: LocalDate = LocalDate.of(2025, Month.SEPTEMBER, 3)

/** [FIXTURE_DAY]'s month. */
private val FIXTURE_MONTH: YearMonth = YearMonth.from(FIXTURE_DAY)

/** [FIXTURE_DAY] at midnight UTC. */
private val FIXTURE_INSTANT: Instant = FIXTURE_DAY.atStartOfDay(ZoneOffset.UTC).toInstant()

/** A drop of [collectible], [daysAgo] days before [FIXTURE_DAY]. */
private fun drop(
    collectible: Collectible,
    daysAgo: Long,
): LootDrop =
    LootDrop(
        item = CollectedItem(
            id = daysAgo,
            collectibleId = collectible.id,
            source = DropSource.SESSION_FINISHED.key,
            acquiredAt = FIXTURE_INSTANT.minus(Duration.ofDays(daysAgo)),
        ),
        collectible = collectible,
    )

/** [count] kilograms as the milligrams a [QuestMetric.VOLUME_MILLIGRAMS] figure is stated in. */
private fun kilograms(count: Int): Long = count * MILLIGRAMS_PER_KILOGRAM.toLong()
