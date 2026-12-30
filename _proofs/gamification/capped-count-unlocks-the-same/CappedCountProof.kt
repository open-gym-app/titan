// proof:target core/domain
package com.titan.core.domain.usecase

import com.titan.core.domain.fake.unused
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.model.Achievement
import com.titan.core.domain.model.AchievementMetric
import com.titan.core.domain.model.AchievementProgress
import com.titan.core.domain.repository.GamificationRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/** `gamification/capped-count-unlocks-the-same` for the shipped catalogue and random ones. */
class CappedCountProof {

    @Test
    fun `a count held at enough unlocks what the whole one does`() {
        val random = Random(1)
        val catalogues = List(200) {
            List(random.nextInt(6)) { Achievement("a$it", AchievementMetric.entries.random(random), 1 + random.nextInt(40)) }
        }
        for (catalogue in catalogues + listOf(Achievements.ALL)) {
            val trigger = AchievementTriggerUseCase(gamification, AwardXpUseCase(gamification), catalogue)
            for (count in 0..150) {
                val whole = AchievementProgress(count, count, count)
                val held = AchievementProgress(
                    sessionsFinished = minOf(count, trigger.enoughOf(AchievementMetric.SESSIONS_FINISHED)),
                    currentStreak = count,
                    recordsBroken = minOf(count, trigger.enoughOf(AchievementMetric.RECORDS_BROKEN)),
                )
                assertEquals(catalogue.filter { it.isUnlockedBy(whole) }, catalogue.filter { it.isUnlockedBy(held) })
            }
        }
    }

    private val gamification: GamificationRepository = unused()
}
