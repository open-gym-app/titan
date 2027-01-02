package com.titan.core.domain.gamification

import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.StreakResult
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.stats.TrainingWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** Whether a finished session extends the user's streak, breaks it, or leaves it alone. */
object StreakCalculator {

    /** The weekly goal of a user who has not chosen one. */
    const val DEFAULT_WEEKLY_GOAL = 4

    /** Every weekly goal a user can set: at least one session, at most one a day. */
    val WEEKLY_GOAL_RANGE: IntRange = 1..7

    /** The zone the week, and the month of the protection allowance, are judged in. */
    val STREAK_ZONE: ZoneOffset = ZoneOffset.UTC

    /** The shortest streak a protection is spent on, in weeks. */
    const val MIN_PROTECTED_STREAK = 2

    /** How many weeks that fell short one protection covers. */
    const val MAX_PROTECTED_SHORT_WEEKS = 1L

    /**
     * The whole streak transition for a session finished at [finishedAt]: what it did, and the state to store
     * afterwards.
     *
     * Proof: `gamification/streak-only-counts-forward`.
     *
     * @param state the streak as stored.
     * @param finishedAt when the session being applied finished.
     * @param weeklyGoal how many sessions make a week count, as the user has it set now.
     * @throws IllegalArgumentException if [weeklyGoal] is outside [WEEKLY_GOAL_RANGE], or the stored streak is
     *   negative.
     */
    fun advance(
        state: StreakState,
        finishedAt: Instant,
        weeklyGoal: Int,
    ): StreakUpdate {
        require(weeklyGoal in WEEKLY_GOAL_RANGE) { "weeklyGoal must be in $WEEKLY_GOAL_RANGE, was $weeklyGoal" }
        require(state.currentStreak >= 0) { "currentStreak cannot be negative, was ${state.currentStreak}" }

        val anchor = state.lastCountedAt
        if (anchor != null && !finishedAt.isAfter(anchor)) return StreakUpdate(StreakResult.Unchanged, state)

        val protection = state.protection.replenishedFor(YearMonth.from(finishedAt.atZone(STREAK_ZONE)))
        val sameWeek = anchor != null && anchor.streakWeek() == finishedAt.streakWeek()
        val weekSessions = if (sameWeek) state.weekSessions + 1 else 1
        val alreadyMet = sameWeek && state.weekGoalMet
        val reachesGoal = !alreadyMet && weekSessions >= weeklyGoal
        val shortWeeks = if (anchor == null || sameWeek) {
            0L
        } else {
            shortWeeksBetween(
                anchor,
                state.weekGoalMet,
                finishedAt,
            )
        }
        val result = decide(state.currentStreak, shortWeeks, reachesGoal, protection)

        val streak = result.streakAfter(state.currentStreak)
        return StreakUpdate(
            result = result,
            state = StreakState(
                currentStreak = streak,
                longestStreak = maxOf(state.longestStreak, streak),
                lastCountedAt = finishedAt,
                weekSessions = weekSessions,
                weekGoalMet = alreadyMet || reachesGoal,
                protection = if (result is StreakResult.Protected) protection.consumedAt(finishedAt) else protection,
            ),
        )
    }

    /**
     * What a counted session did to a streak of [streak] weeks, given the [shortWeeks] it revealed and whether it
     * [reachesGoal] of its own week.
     */
    private fun decide(
        streak: Int,
        shortWeeks: Long,
        reachesGoal: Boolean,
        protection: StreakProtection,
    ): StreakResult {
        val added = if (reachesGoal) 1 else 0
        return when {
            shortWeeks == 0L || streak == 0 ->
                if (reachesGoal) StreakResult.Incremented(streak + 1) else StreakResult.Counted

            protection.canCover(streak, shortWeeks) ->
                StreakResult.Protected(newStreak = streak + added, protectionsRemaining = protection.remaining - 1)

            else -> StreakResult.Reset(newStreak = added)
        }
    }

    /**
     * Whether a streak last counted at [lastCountedAt] is still standing at [asOf].
     *
     * @param lastCountedAt when the streak was last counted, or null for a user who has none.
     * @param weekGoalMet whether the week [lastCountedAt] falls in met its goal.
     * @param asOf the moment being asked about, normally now.
     */
    fun isLive(
        lastCountedAt: Instant?,
        weekGoalMet: Boolean,
        asOf: Instant,
    ): Boolean {
        if (lastCountedAt == null) return false
        if (asOf.isBefore(lastCountedAt)) return true

        val weeksLater = ChronoUnit.WEEKS.between(lastCountedAt.streakWeek(), asOf.streakWeek())
        return weeksLater == 0L || (weeksLater == 1L && weekGoalMet)
    }

    /**
     * How many sessions have been counted in the week [asOf] falls in — what a screen draws beside the goal ("2 of 4
     * this week").
     */
    fun sessionsThisWeek(
        lastCountedAt: Instant?,
        weekSessions: Int,
        asOf: Instant,
    ): Int = if (lastCountedAt != null && lastCountedAt.streakWeek() == asOf.streakWeek()) weekSessions else 0

    /** Whether the week [asOf] falls in has already met its goal and joined the streak. */
    fun isWeekGoalMet(
        lastCountedAt: Instant?,
        weekGoalMet: Boolean,
        asOf: Instant,
    ): Boolean = weekGoalMet && lastCountedAt != null && lastCountedAt.streakWeek() == asOf.streakWeek()

    /** Whether this allowance can pay for a break of [shortWeeks] in a streak of [streak] weeks. */
    private fun StreakProtection.canCover(
        streak: Int,
        shortWeeks: Long,
    ): Boolean = hasProtection && streak >= MIN_PROTECTED_STREAK && shortWeeks <= MAX_PROTECTED_SHORT_WEEKS

    /**
     * How many weeks between the anchor's and [finishedAt]'s fell short of the goal: every week strictly between the
     * two, which held no training at all, plus the anchor's own week if it did not meet its goal.
     */
    private fun shortWeeksBetween(
        anchor: Instant,
        anchorWeekMet: Boolean,
        finishedAt: Instant,
    ): Long {
        val empty = ChronoUnit.WEEKS.between(anchor.streakWeek(), finishedAt.streakWeek()) - 1
        return empty + if (anchorWeekMet) 0 else 1
    }

    /** The Monday opening the week an instant counts in, in [STREAK_ZONE]. */
    private fun Instant.streakWeek(): LocalDate = TrainingWeek.startOf(atZone(STREAK_ZONE).toLocalDate())
}
