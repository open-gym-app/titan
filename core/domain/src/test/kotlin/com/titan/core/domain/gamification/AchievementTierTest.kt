package com.titan.core.domain.gamification

import com.titan.core.domain.model.Achievement
import com.titan.core.domain.model.AchievementMetric
import org.junit.Assert.assertEquals
import org.junit.Test

/** The metal a milestone is worth, read off its own ladder. */
class AchievementTierTest {

    @Test
    fun `the shipped catalogue ranks each ladder from its own ends`() {
        assertEquals(AchievementTier.BRONZE, Achievements.FIRST_SESSION.tier())
        assertEquals(AchievementTier.SILVER, Achievements.TEN_SESSIONS.tier())
        assertEquals(AchievementTier.GOLD, Achievements.HUNDRED_SESSIONS.tier())

        assertEquals(AchievementTier.BRONZE, Achievements.FOUR_WEEK_STREAK.tier())
        assertEquals(AchievementTier.GOLD, Achievements.TWELVE_WEEK_STREAK.tier())
    }

    @Test
    fun `a ladder of one is bronze, because a first is a first`() {
        assertEquals(AchievementTier.BRONZE, Achievements.FIRST_RECORD.tier())
    }

    @Test
    fun `a new top rung takes the gold, and the one below it drops to silver`() {
        val fiveHundred = Achievement(
            id = "five_hundred_sessions",
            metric = AchievementMetric.SESSIONS_FINISHED,
            threshold = 500,
        )
        val catalogue = Achievements.ALL + fiveHundred

        assertEquals(AchievementTier.GOLD, fiveHundred.tier(catalogue))
        assertEquals(AchievementTier.SILVER, Achievements.HUNDRED_SESSIONS.tier(catalogue))
        assertEquals(AchievementTier.BRONZE, Achievements.FIRST_SESSION.tier(catalogue))
    }

    @Test
    fun `a rung is ranked against its own metric and not against every threshold`() {
        assertEquals(AchievementTier.BRONZE, Achievements.FOUR_WEEK_STREAK.tier())
    }

    @Test
    fun `a milestone the catalogue does not know is bronze`() {
        val stranger = Achievement(id = "unknown", metric = AchievementMetric.SESSIONS_FINISHED, threshold = 42)

        assertEquals(AchievementTier.BRONZE, stranger.tier())
    }
}
