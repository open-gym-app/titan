package com.titan.feature.session.summary

import com.titan.core.domain.model.ExerciseStats
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.SessionStats
import com.titan.core.ui.component.muscleContributions

/** A finished push day, in the shape the ViewModel would have assembled it. */
internal fun previewState(
    mode: SessionSummaryMode = SessionSummaryMode.JUST_FINISHED,
    records: List<SummaryRecord> = previewRecords(),
    notes: String? = "Felt strong on bench. Bumped to 80 kg × 5 for the top set.",
    notesDraft: String? = null,
    templateName: String? = null,
    celebration: SummaryCelebration? = null,
    streakSave: SummaryStreakSave? = null,
): SessionSummaryUiState {
    val muscles = previewMuscleVolume()

    return SessionSummaryUiState(
        mode = mode,
        header = SummaryHeader(
            name = "Push Day · Upper",
            startedAt = PREVIEW_STARTED_AT,
            finishedAt = PREVIEW_FINISHED_AT,
        ),
        stats = previewStats(),
        records = records,
        muscles = muscleContributions(
            volumeByMuscle = muscles,
            primaryMuscleIds = setOf(CHEST_ID, SHOULDERS_ID),
        ),
        primaryMuscles = muscles.keys.filter { it.id in setOf(CHEST_ID, SHOULDERS_ID) },
        secondaryMuscles = muscles.keys.filterNot { it.id in setOf(CHEST_ID, SHOULDERS_ID) },
        exercises = previewExercises(),
        celebration = celebration,
        streakSave = streakSave,
        notes = notes,
        notesDraft = notesDraft,
        templateName = templateName,
        isLoading = false,
    )
}

internal fun previewStats(): SessionStats =
    SessionStats(
        totalSets = 17,
        totalVolume = 4_820_000_000,
        durationSeconds = 3_144,
        exerciseBreakdown = List(PREVIEW_EXERCISE_COUNT) { index ->
            ExerciseStats(sessionExerciseId = index + 1L, totalSets = 3, totalVolume = 964_000_000)
        },
    )

internal fun previewRecords(): List<SummaryRecord> =
    listOf(
        SummaryRecord(
            record = PersonalRecord(
                id = 1,
                exerciseId = 1,
                workoutSetId = 4,
                type = PrType.ESTIMATED_1RM,
                estimated1Rm = 92_000_000,
                achievedAt = PREVIEW_FINISHED_AT,
            ),
            exerciseName = "Barbell bench press",
        ),
    )

internal fun previewExercises(): List<SummaryExerciseRow> =
    listOf(
        SummaryExerciseRow(
            sessionExerciseId = 1,
            name = "Barbell bench press",
            setCount = 4,
            lowestReps = 5,
            highestReps = 10,
            topWeight = 80_000_000,
            record = previewRecords().first().record,
        ),
        SummaryExerciseRow(
            sessionExerciseId = 2,
            name = "Incline dumbbell press",
            setCount = 4,
            lowestReps = 10,
            highestReps = 10,
            topWeight = 22_000_000,
        ),
        SummaryExerciseRow(
            sessionExerciseId = 3,
            name = "Cable fly",
            setCount = 3,
            lowestReps = 12,
            highestReps = 12,
            topWeight = 18_000_000,
        ),
        SummaryExerciseRow(
            sessionExerciseId = 4,
            name = "Triceps pushdown",
            setCount = 3,
            lowestReps = 12,
            highestReps = 15,
            topWeight = 30_000_000,
        ),
        SummaryExerciseRow(
            sessionExerciseId = 5,
            name = "Plank",
            setCount = 3,
            lowestReps = null,
            highestReps = null,
            topWeight = null,
        ),
    )

/** Ordered highest first, as `MuscleVolumeCalculator` returns it. */
private fun previewMuscleVolume(): Map<MuscleGroup, Long> =
    linkedMapOf(
        MuscleGroup(id = CHEST_ID, name = "CHEST") to CHEST_VOLUME,
        MuscleGroup(id = SHOULDERS_ID, name = "SHOULDERS") to SHOULDERS_VOLUME,
        MuscleGroup(id = TRICEPS_ID, name = "TRICEPS") to TRICEPS_VOLUME,
        MuscleGroup(id = ABS_ID, name = "ABDOMINALS") to ABS_VOLUME,
    )

/** How many exercises the fixture's session performed. */
private const val PREVIEW_EXERCISE_COUNT = 5

private const val CHEST_ID = 1L
private const val SHOULDERS_ID = 2L
private const val TRICEPS_ID = 3L
private const val ABS_ID = 4L

/** Attributed volume in milligram-reps: a chest that took about twice what the triceps did. */
private const val CHEST_VOLUME = 2_480_000_000L
private const val SHOULDERS_VOLUME = 1_960_000_000L
private const val TRICEPS_VOLUME = 1_240_000_000L
private const val ABS_VOLUME = 420_000_000L

/** 2026-04-28, 10:14 and 11:06 UTC — a Tuesday morning, and a 52-minute session. */
private const val PREVIEW_STARTED_AT = 1_777_284_840_000L
private const val PREVIEW_FINISHED_AT = 1_777_287_984_000L

/** A session that earned points without crossing a level boundary. */
internal fun previewCelebration(): SummaryCelebration =
    SummaryCelebration(
        xpAwarded = 180,
        sources = listOf(
            XpSource(kind = XpSourceKind.SETS, count = 12, xp = 60),
            XpSource(kind = XpSourceKind.SESSION, count = 1, xp = 50),
            XpSource(kind = XpSourceKind.RECORDS, count = 1, xp = 10),
            XpSource(kind = XpSourceKind.QUESTS, count = 1, xp = 60),
        ),
        levelBefore = 22,
        levelProgressBefore = 0.23f,
        level = 22,
        leveledUp = false,
        levelProgress = 0.66f,
        xpIntoLevel = 276,
        xpForLevel = 417,
        achievements = emptyList(),
        quests = listOf(
            SummaryQuest(id = "weekly_sessions", period = QuestPeriod.WEEKLY, xp = 60),
        ),
    )

/**
 * A session that crossed a level boundary and unlocked a milestone: the loudest the recap ever gets, and the state the
 * banner, the confetti and the achievements card are drawn from.
 */
internal fun previewLevelUpCelebration(): SummaryCelebration =
    SummaryCelebration(
        xpAwarded = 240,
        sources = listOf(
            XpSource(kind = XpSourceKind.SETS, count = 14, xp = 70),
            XpSource(kind = XpSourceKind.SESSION, count = 1, xp = 50),
            XpSource(kind = XpSourceKind.RECORDS, count = 2, xp = 20),
            XpSource(kind = XpSourceKind.ACHIEVEMENTS, count = 1, xp = 100),
        ),
        levelBefore = 21,
        levelProgressBefore = 0.59f,
        level = 22,
        leveledUp = true,
        levelProgress = 0.173f,
        xpIntoLevel = 72,
        xpForLevel = 417,
        achievements = listOf(SummaryAchievement(id = "four_week_streak", xp = 100)),
        quests = emptyList(),
    )

/** A session that crossed onto a milestone level. */
internal fun previewMilestoneCelebration(): SummaryCelebration =
    previewLevelUpCelebration().copy(
        levelBefore = 3,
        levelProgressBefore = 0.72f,
        level = 5,
        levelProgress = 0.17f,
        xpIntoLevel = 32,
        xpForLevel = 191,
    )

/**
 * A session that spent a streak protection: the streak stands at thirteen weeks and the month's one protection is gone.
 */
internal fun previewStreakSave(): SummaryStreakSave = SummaryStreakSave(streakWeeks = 13, protectionsRemaining = 0)
