package com.titan.core.domain.gamification

import com.titan.core.domain.model.BranchScores
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetLean
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TrainedSession
import com.titan.core.domain.model.WorkoutActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetBranchRulesTest {

    // ─── Buckets ────────────────────────────────────────────────────────────────────────

    @Test
    fun `lifting is power, mobility work is flow, cardio and intervals are engine, and other is split`() {
        val power = setOf(
            WorkoutActivity.STRENGTH_TRAINING,
            WorkoutActivity.WEIGHTLIFTING,
            WorkoutActivity.CALISTHENICS,
        )
        val flow = setOf(WorkoutActivity.STRETCHING, WorkoutActivity.YOGA, WorkoutActivity.PILATES)
        WorkoutActivity.entries.forEach { activity ->
            val expected = when (activity) {
                in power -> PetBranch.POWER
                in flow -> PetBranch.FLOW
                WorkoutActivity.OTHER -> null
                else -> PetBranch.ENGINE
            }
            assertEquals("$activity", expected, PetBranchRules.branchOf(activity))
        }
    }

    // ─── Scores ─────────────────────────────────────────────────────────────────────────

    @Test
    fun `a session's minutes go to what it was, held to the cap`() {
        val scores = PetBranchRules.scores(
            listOf(
                session(WorkoutActivity.RUNNING, minutes = 45),
                session(WorkoutActivity.HIKING, minutes = 400),
                session(WorkoutActivity.WEIGHTLIFTING, minutes = 30, strength = 6),
            ),
        )

        assertEquals(165.0, scores.engine, 0.0)
        assertEquals(30.0, scores.power, 0.0)
        assertEquals(0.0, scores.flow, 0.0)
    }

    @Test
    fun `a minute of mobility work counts one and a half`() {
        assertEquals(60.0, PetBranchRules.scores(listOf(session(WorkoutActivity.YOGA, minutes = 40))).flow, 0.0)
    }

    @Test
    fun `an other session, or one whose sets span kinds, is split by its paid sets`() {
        val other = PetBranchRules.scores(
            listOf(session(WorkoutActivity.OTHER, minutes = 60, endurance = 2, mobility = 1)),
        )
        assertEquals(40.0, other.engine, 1e-9)
        assertEquals(30.0, other.flow, 1e-9)

        val mixed = PetBranchRules.scores(
            listOf(session(WorkoutActivity.STRENGTH_TRAINING, minutes = 40, strength = 3, mobility = 1)),
        )
        assertEquals(30.0, mixed.power, 1e-9)
        assertEquals(15.0, mixed.flow, 1e-9)
    }

    @Test
    fun `a run with its warm-up and cool-down is all engine`() {
        val run = session(WorkoutActivity.RUNNING, minutes = 40, strength = 2, endurance = 1, mobility = 2)

        assertEquals(BranchScores(0.0, 40.0, 0.0), PetBranchRules.scores(listOf(run)))
        assertEquals(PetBranch.ENGINE, PetBranchRules.pick(listOf(run), PetStats.ZERO))
    }

    @Test
    fun `an other session with no sets says nothing, and a negative length counts none`() {
        assertEquals(
            0.0,
            PetBranchRules.scores(
                listOf(session(WorkoutActivity.OTHER, minutes = 60)),
            ).let { it.power + it.engine + it.flow },
            0.0,
        )
        assertEquals(0.0, PetBranchRules.scores(listOf(session(WorkoutActivity.RUNNING, minutes = -5))).engine, 0.0)
    }

    // ─── The pick ───────────────────────────────────────────────────────────────────────

    @Test
    fun `the highest score is the branch`() {
        assertEquals(
            PetBranch.ENGINE,
            PetBranchRules.pick(
                listOf(
                    session(WorkoutActivity.RUNNING, minutes = 50, at = 1),
                    session(WorkoutActivity.STRENGTH_TRAINING, minutes = 40, at = 2),
                ),
                PetStats.ZERO,
            ),
        )
    }

    @Test
    fun `within five percent, the most recent session's bucket settles it`() {
        val older = session(WorkoutActivity.RUNNING, minutes = 100, at = 1)
        val newer = session(WorkoutActivity.STRENGTH_TRAINING, minutes = 96, at = 2)

        assertEquals(PetBranch.POWER, PetBranchRules.pick(listOf(older, newer), PetStats.ZERO))
        assertEquals(PetBranch.ENGINE, PetBranchRules.pick(listOf(older, newer.copy(minutes = 94)), PetStats.ZERO))
    }

    @Test
    fun `a latest session outside the tie leaves the highest`() {
        val sessions = listOf(
            session(WorkoutActivity.RUNNING, minutes = 100, at = 1),
            session(WorkoutActivity.STRENGTH_TRAINING, minutes = 98, at = 2),
            session(WorkoutActivity.OTHER, minutes = 30, at = 3),
        )

        assertEquals(PetBranch.ENGINE, PetBranchRules.pick(sessions, PetStats.ZERO))
    }

    @Test
    fun `an empty window reads the pet's lifetime stats, mobility weighted`() {
        assertEquals(
            PetBranch.ENGINE,
            PetBranchRules.pick(emptyList(), PetStats(strength = 3, endurance = 5, mobility = 3)),
        )
        assertEquals(
            PetBranch.FLOW,
            PetBranchRules.pick(emptyList(), PetStats(strength = 4, endurance = 0, mobility = 3)),
        )
    }

    @Test
    fun `the lean shows the scores that picked it, the lifetime ones for an empty window`() {
        val lifetime = PetStats(strength = 4, endurance = 0, mobility = 3)
        assertEquals(PetLean(BranchScores(4.0, 0.0, 4.5), PetBranch.FLOW), PetBranchRules.lean(emptyList(), lifetime))

        val run = session(WorkoutActivity.RUNNING, minutes = 30)
        assertEquals(
            PetLean(BranchScores(0.0, 30.0, 0.0), PetBranch.ENGINE),
            PetBranchRules.lean(listOf(run), lifetime),
        )
    }

    @Test
    fun `with nothing to read, the pick is power`() {
        assertEquals(PetBranch.POWER, PetBranchRules.pick(emptyList(), PetStats.ZERO))
        assertEquals(
            PetBranch.POWER,
            PetBranchRules.pick(listOf(session(WorkoutActivity.OTHER, minutes = 60)), PetStats.ZERO),
        )
    }

    // ─── Steadfast ──────────────────────────────────────────────────────────────────────

    @Test
    fun `steadfast is training in three weeks out of four since the hatch`() {
        val week = 7 * DAY
        val until = 8 * week - 1

        assertTrue(PetBranchRules.isSteadfast(0, until, (0 until 6).map { it * week + DAY }))
        assertFalse(PetBranchRules.isSteadfast(0, until, (0 until 5).map { it * week + DAY }))
        // Two sessions in one week are one week trained, and a session outside the span is none.
        assertFalse(PetBranchRules.isSteadfast(0, until, List(6) { DAY } + (until + DAY)))
    }

    @Test
    fun `a pet a day old is steadfast if it trained that day`() {
        assertTrue(PetBranchRules.isSteadfast(0, DAY, listOf(DAY / 2)))
        assertFalse(PetBranchRules.isSteadfast(0, DAY, emptyList()))
    }

    private fun session(
        activity: WorkoutActivity,
        minutes: Int,
        at: Long = 0,
        strength: Int = 0,
        endurance: Int = 0,
        mobility: Int = 0,
    ) = TrainedSession(
        sessionId = at,
        completedAt = at,
        minutes = minutes,
        activity = activity,
        gain = PetGain(xp = 0, stats = PetStats(strength, endurance, mobility)),
    )

    private companion object {
        const val DAY = 86_400_000L
    }
}
