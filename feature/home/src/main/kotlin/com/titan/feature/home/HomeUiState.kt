package com.titan.feature.home

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.ui.component.WeekDay
import kotlin.time.Duration

/**
 * Everything the home screen draws, as one value.
 *
 * @param level the standing the header draws — the level, and how far into it the user is — or null for somebody who
 *   has never banked a point, whose header would otherwise read `LVL 1 · 0 / 60 XP` before they have done anything at
 *   all.
 * @param resume the workout the app is holding open, or null when there is none.
 * @param week the seven days the user is in the middle of, or null for somebody who has never finished a session.
 * @param quests what is left to clear this week, or null for a user with nothing to show yet.
 * @param templates the saved templates the quick-start list offers, already ordered and cut to the handful that fit.
 * @param recentRecord the last personal record the user broke, with what it beat, or null for somebody who has broken
 *   none.
 * @param volume the last eight weeks of training volume, one bucket per week, untrained weeks included as zeroes.
 * @param isLoading no read has answered yet.
 * @param confirmingDiscard the discard confirmation is up.
 * @param isDiscarding the delete is in flight.
 * @param message something that happened and needs saying once.
 */
@Immutable
data class HomeUiState(
    val level: LevelState? = null,
    val resume: ResumeState? = null,
    val week: WeekState? = null,
    val quests: QuestSummary? = null,
    val templates: List<TemplateSummary> = emptyList(),
    val recentRecord: PersonalRecordEntry? = null,
    val volume: List<WeeklyVolume> = emptyList(),
    val isLoading: Boolean = true,
    val confirmingDiscard: Boolean = false,
    val isDiscarding: Boolean = false,
    val message: HomeMessage? = null,
)

/**
 * The workout the app was left holding, as the banner that offers it back draws it.
 *
 * @param name what the user called it, or null for one started unnamed.
 * @param startedAt when the session row was opened.
 * @param elapsed how long it has been running, paused stretches taken out.
 * @param isPaused whether it was suspended when the app last wrote its draft.
 * @param loggedSets how many ticked sets are in it, the same figure the workout screen puts in this question.
 * @param position where the user left off, or null when there is no draft to say.
 */
@Immutable
data class ResumeState(
    val sessionId: Long,
    val name: String? = null,
    val startedAt: Long = 0L,
    val elapsed: Duration = Duration.ZERO,
    val isPaused: Boolean = false,
    val loggedSets: Int = 0,
    val position: SessionPosition? = null,
)

/**
 * Where in the workout the user stopped: `Bench press · set 3`.
 *
 * @param setNumber the set they are on, one-based: the sets already ticked off on this exercise, plus one.
 */
@Immutable
data class SessionPosition(
    val exerciseName: String,
    val setNumber: Int,
)

/**
 * The week the user is in the middle of.
 *
 * @param days exactly seven, in the order the strip draws them.
 * @param sessionCount how many sessions were logged across those seven days.
 * @param streak consecutive weeks that met the weekly goal, or null when there is no streak to report.
 */
@Immutable
data class WeekState(
    val days: List<WeekDay>,
    val sessionCount: Int,
    val streak: Int? = null,
)

/**
 * The standing the header draws: which level, and how far into it.
 *
 * @param level the level the user is on.
 * @param xpIntoLevel points banked toward the next one, `0..xpForLevel`.
 * @param xpForLevel what [level] costs on its own — the width of this level on
 *   [com.titan.core.domain.gamification.XpCalculator]'s curve, which grows level by level — carried.
 */
@Immutable
data class LevelState(
    val level: Int,
    val xpIntoLevel: Int,
    val xpForLevel: Int,
) {

    /** How far through the level, `0f..1f`. */
    val progress: Float
        get() = if (xpForLevel <= 0) 0f else (xpIntoLevel.toFloat() / xpForLevel).coerceIn(0f, 1f)
}

/** Something that happened and needs saying once. */
enum class HomeMessage {

    /** The workout could not be thrown away. */
    DISCARD_FAILED,
}

/**
 * The quest board as the dashboard shows it: this week's score, and the quests closest to done. Built as null for a
 * user who has never moved a quest.
 *
 * @param clearedThisPeriod how many of [totalThisPeriod] are banked, in the cadence [period] names.
 * @param totalThisPeriod how many quests that cadence has.
 * @param period which cadence the score is about.
 * @param next the quests still open, nearest to done first, cut to the handful that fit.
 */
@Immutable
data class QuestSummary(
    val clearedThisPeriod: Int,
    val totalThisPeriod: Int,
    val period: QuestPeriod,
    val next: List<QuestProgress>,
) {

    /** Whether every quest of [period] is banked. */
    val isCleared: Boolean get() = clearedThisPeriod == totalThisPeriod
}
