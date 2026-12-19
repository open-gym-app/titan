package com.titan.feature.home

import com.titan.core.domain.gamification.Quests
import com.titan.core.domain.model.MILLIGRAMS_PER_KILOGRAM
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.ui.component.WeekDay
import java.time.LocalDate
import java.time.Month
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** 2026-04-27, a Monday. */
private val PREVIEW_WEEK_START: LocalDate = LocalDate.of(2026, 4, 27)

/** 2026-04-29, 10:14 UTC — the day the previewed workout was opened. */
private const val PREVIEW_STARTED_AT = 1_777_803_240_000L

/** 2026-04-27, midday UTC — the Monday of the previewed week, when the record below was set. */
private const val PREVIEW_RECORD_AT = 1_777_291_200_000L

/** Trained Monday and Tuesday, twice on Wednesday, which is also today. */
private val PREVIEW_DAYS: List<WeekDay> = List(7) { offset ->
    WeekDay(
        date = PREVIEW_WEEK_START.plusDays(offset.toLong()),
        sessionCount = when (offset) {
            0, 1 -> 1
            2 -> 2
            else -> 0
        },
        isToday = offset == 2,
        isFuture = offset > 2,
    )
}

/** The everyday banner: a named workout, twenty-three minutes in, part way through an exercise. */
internal val PREVIEW_RESUME = ResumeState(
    sessionId = 1L,
    name = "Push Day · Upper",
    startedAt = PREVIEW_STARTED_AT,
    elapsed = 23.minutes + 14.seconds,
    loggedSets = 7,
    position = SessionPosition(exerciseName = "Bench press", setNumber = 3),
)

/** A paused, unnamed workout with nothing logged. */
internal val PREVIEW_PAUSED = ResumeState(
    sessionId = 2L,
    startedAt = PREVIEW_STARTED_AT,
    elapsed = 8.minutes + 2.seconds,
    isPaused = true,
)

/** Part way through level 14. */
internal val PREVIEW_LEVEL = LevelState(level = 14, xpIntoLevel = 240, xpForLevel = 331)

/**
 * A one-rep-max estimate on the deadlift, set in the last session and up 7 kg on the one it beat — the card with
 * everything on it: a kind, a name, a figure, a `NEW` badge and an improvement.
 */
internal val PREVIEW_RECORD = PersonalRecordEntry(
    record = PersonalRecord(
        id = 1L,
        exerciseId = 1L,
        workoutSetId = 1L,
        type = PrType.ESTIMATED_1RM,
        estimated1Rm = 142_000_000L,
        achievedAt = PREVIEW_RECORD_AT,
    ),
    exerciseName = "Deadlift",
    previousValue = 135_000_000L,
    isRecent = true,
)

/** Eight weeks of volume with one week clearly the heaviest and a week off in the middle of it. */
internal val PREVIEW_VOLUME: List<WeeklyVolume> = listOf(
    18_400,
    21_200,
    19_800,
    24_600,
    0,
    26_100,
    31_800,
    28_400,
).mapIndexed { index, kilograms ->
    WeeklyVolume(
        weekStart = PREVIEW_WEEK_START.minusWeeks((PREVIEW_VOLUME_WEEKS - 1 - index).toLong()),
        totalVolume = kilograms * MILLIGRAMS_PER_KILOGRAM.toLong(),
    )
}

/** How many weeks [PREVIEW_VOLUME] covers. */
private const val PREVIEW_VOLUME_WEEKS = 8

/** Three saved templates — as many as the list holds — in the order it draws them. */
private val PREVIEW_TEMPLATES: List<TemplateSummary> = listOf(
    previewTemplate(1L, "Push Day", 8, 77.minutes, TemplateCategory.STRENGTH),
    previewTemplate(2L, "Pull Day", 7, 68.minutes, TemplateCategory.STRENGTH),
    previewTemplate(3L, "Leg Day · Heavy", 6, 60.minutes, TemplateCategory.HYPERTROPHY),
)

/** A settled Home with every card on it. */
internal fun previewHome(resume: ResumeState? = PREVIEW_RESUME) =
    HomeUiState(
        level = PREVIEW_LEVEL,
        resume = resume,
        week = WeekState(days = PREVIEW_DAYS, sessionCount = 4, streak = 12),
        templates = PREVIEW_TEMPLATES,
        recentRecord = PREVIEW_RECORD,
        volume = PREVIEW_VOLUME,
        quests = PREVIEW_QUESTS,
        isLoading = false,
    )

/** A week in: a level, a week and a streak, and nothing the progression engines can answer yet. */
internal fun previewPartialHome() =
    HomeUiState(
        level = LevelState(level = 12, xpIntoLevel = 200, xpForLevel = 305),
        week = WeekState(days = PREVIEW_DAYS, sessionCount = 4, streak = 3),
        templates = PREVIEW_TEMPLATES,
        isLoading = false,
    )

private fun previewTemplate(
    id: Long,
    name: String,
    exerciseCount: Int,
    duration: Duration,
    category: TemplateCategory,
) = TemplateSummary(
    template = WorkoutTemplate(id = id, name = name, category = category),
    exerciseCount = exerciseCount,
    estimatedDuration = duration,
)

/** Wednesday 3 September 2025. */
private val PREVIEW_DAY: LocalDate = LocalDate.of(2025, Month.SEPTEMBER, 3)

/** A mid-week board: one weekly quest banked, three still open. */
private val PREVIEW_QUESTS = QuestSummary(
    clearedThisPeriod = 1,
    totalThisPeriod = 4,
    period = QuestPeriod.WEEKLY,
    next = listOf(
        previewQuest(quest = Quests.WEEKLY_SESSIONS_PLUS, progress = 4),
        previewQuest(quest = Quests.WEEKLY_RECORD, progress = 0),
        previewQuest(quest = Quests.WEEKLY_VOLUME, progress = kilograms(count = 12_400)),
    ),
)

private fun previewQuest(
    quest: Quest,
    progress: Long,
): QuestProgress =
    QuestProgress(
        quest = quest,
        progress = progress,
        isComplete = false,
        periodStart = quest.period.startOf(PREVIEW_DAY),
    )

/** [count] kilograms as the milligrams a [QuestMetric.VOLUME_MILLIGRAMS] figure is stated in. */
private fun kilograms(count: Int): Long = count * MILLIGRAMS_PER_KILOGRAM.toLong()
