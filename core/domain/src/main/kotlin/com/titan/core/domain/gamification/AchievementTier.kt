package com.titan.core.domain.gamification

import com.titan.core.domain.model.Achievement

/** How hard a milestone was to reach, relative to the others measured the same way. */
enum class AchievementTier {

    /** The first rung of a ladder. */
    BRONZE,

    /** Anything between the ends: the user is into the metric and not at the end of it. */
    SILVER,

    /** The last rung a metric offers, and the only one that means there is nothing above it. */
    GOLD,
}

/**
 * Which metal this milestone is worth, judged against every other milestone on its own metric.
 *
 * @param catalogue the ladder to rank against.
 */
fun Achievement.tier(catalogue: List<Achievement> = Achievements.ALL): AchievementTier {
    val ladder = catalogue.asSequence()
        .filter { it.metric == metric }
        .map { it.threshold }
        .distinct()
        .sorted()
        .toList()

    return when (ladder.indexOf(threshold)) {
        -1, 0 -> AchievementTier.BRONZE
        ladder.lastIndex -> AchievementTier.GOLD
        else -> AchievementTier.SILVER
    }
}
