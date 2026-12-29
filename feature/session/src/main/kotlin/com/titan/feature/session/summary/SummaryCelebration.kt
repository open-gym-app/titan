package com.titan.feature.session.summary

import androidx.compose.runtime.Immutable
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.XpEvent

/**
 * What the just-finished recap celebrates: the points, where they came from, and what they moved.
 *
 * @property xpAwarded the points banked across every award, session events and the ones the achievement unlocks paid
 *   alike.
 * @property sources the breakdown, ordered as [XpSourceKind] declares.
 * @property levelBefore the level held when the session started.
 * @property levelProgressBefore how far into [levelBefore] the user stood before the session, `0f..1f`.
 * @property level the level held after the session.
 * @property leveledUp whether the session crossed a boundary.
 * @property levelProgress how far into [level] the user now stands, `0f..1f`.
 * @property xpIntoLevel points banked toward the next level.
 * @property xpForLevel what [level] costs on its own.
 * @property achievements what unlocked, in the order the cascade unlocked them.
 * @property quests what was cleared, in the order the cascade banked them.
 */
@Immutable
data class SummaryCelebration(
    val xpAwarded: Int,
    val sources: List<XpSource>,
    val levelBefore: Int,
    val levelProgressBefore: Float,
    val level: Int,
    val leveledUp: Boolean,
    val levelProgress: Float,
    val xpIntoLevel: Int,
    val xpForLevel: Int,
    val achievements: List<SummaryAchievement>,
    val quests: List<SummaryQuest>,
) {

    /** What [level] costs on its own. */
    fun xpForLevel(level: Int): Int = if (level == this.level) xpForLevel else XpCalculator.xpToNextLevel(level)

    companion object {

        /**
         * [progression] as something to draw, or null when there is nothing to celebrate. Null on two inputs that are
         * the same to a reader and different to the engine: a cascade that ran and moved nothing, and a re-run of a
         * session already processed.
         */
        fun from(progression: SessionProgression): SummaryCelebration? {
            val awarded = progression.xpAwarded
            if (awarded <= 0 && progression.achievementsUnlocked.isEmpty()) return null

            val level = progression.levelAfter ?: XpCalculator.FIRST_LEVEL
            val total = progression.totalXp ?: XpCalculator.xpRequiredForLevel(level)
            val into = (total - XpCalculator.xpRequiredForLevel(level)).toInt()

            val before = progression.levelBefore ?: level
            val totalBefore = (total - awarded).coerceAtLeast(XpCalculator.xpRequiredForLevel(before))
            val intoBefore = (totalBefore - XpCalculator.xpRequiredForLevel(before)).toInt()

            return SummaryCelebration(
                xpAwarded = awarded,
                sources = sourcesOf(progression),
                levelBefore = before,
                levelProgressBefore = intoBefore.toFloat() / XpCalculator.xpToNextLevel(before),
                level = level,
                leveledUp = progression.leveledUp,
                levelProgress = into.toFloat() / XpCalculator.xpToNextLevel(level),
                xpIntoLevel = into,
                xpForLevel = XpCalculator.xpToNextLevel(level),
                achievements = progression.achievementsUnlocked.map {
                    SummaryAchievement(id = it.achievement.id, xp = it.xp.awarded)
                },
                quests = progression.questsCompleted.map {
                    SummaryQuest(
                        id = it.quest.id,
                        period = it.quest.period,
                        xp = it.xp.awarded,
                    )
                },
            )
        }

        /** The awards folded into one line per kind. */
        private fun sourcesOf(progression: SessionProgression): List<XpSource> =
            progression.xp
                .groupBy { grant -> grant.event.sourceKind() }
                .map { (kind, grants) ->
                    XpSource(
                        kind = kind,
                        count = grants.size,
                        xp = grants.sumOf { it.award.awarded },
                    )
                }
                .filter { it.xp > 0 }
                .sortedBy { it.kind.ordinal }

        /** Which line of the breakdown an event belongs on. */
        private fun XpEvent.sourceKind(): XpSourceKind =
            when (this) {
                XpEvent.SetLogged -> XpSourceKind.SETS
                XpEvent.SessionFinished -> XpSourceKind.SESSION
                is XpEvent.PrBroken -> XpSourceKind.RECORDS
                is XpEvent.AchievementUnlocked -> XpSourceKind.ACHIEVEMENTS
                is XpEvent.QuestCompleted -> XpSourceKind.QUESTS
            }
    }
}

/**
 * One line of the XP breakdown.
 *
 * @property kind what earned it.
 * @property count how many of that thing happened.
 * @property xp what they paid together.
 */
@Immutable
data class XpSource(
    val kind: XpSourceKind,
    val count: Int,
    val xp: Int,
)

/** The five things a session can be paid for, in the order the breakdown lists them. */
enum class XpSourceKind {

    /** One per completed working set. */
    SETS,

    /** The flat award for finishing at all. */
    SESSION,

    /** One per personal record beaten. */
    RECORDS,

    /** One per milestone unlocked. */
    ACHIEVEMENTS,

    /** One per quest completed. */
    QUESTS,
}

/**
 * A milestone unlocked by this session.
 *
 * @property id the achievement's stable id, e.g. `first_session`.
 * @property xp what unlocking it paid.
 */
@Immutable
data class SummaryAchievement(
    val id: String,
    val xp: Int,
)

/**
 * A quest this session cleared.
 *
 * @property id the quest's stable id, e.g. `weekly_sessions`.
 * @property period the cadence it belongs to.
 * @property xp what clearing it paid.
 */
@Immutable
data class SummaryQuest(
    val id: String,
    val period: QuestPeriod,
    val xp: Int,
)
