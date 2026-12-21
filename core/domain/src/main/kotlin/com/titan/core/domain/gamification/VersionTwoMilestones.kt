package com.titan.core.domain.gamification

/**
 * The milestones schema version 2 unlocked the titan's places and gear by, frozen.
 *
 * Gear and habitats drop at random instead ([Drops]). These are only for training that predates
 * version 2 — a version 1 install upgrading, a version 1 backup restored — which keeps what
 * version 2 would have given it. Version 2 also unlocked the dojo and the scarf by spars won; no
 * version 1 training holds a spar, so neither is listed.
 */
object VersionTwoMilestones {

    private const val CENTIMETRES_PER_KILOMETRE = 100_000L
    private const val HUNDRED_KM = 100 * CENTIMETRES_PER_KILOMETRE
    private const val SAUNA_STREAK_WEEKS = 8
    private const val CHALK_LEVEL = 20
    private const val CAPE_LEVEL = 40
    private const val LEGEND_LEVEL = 100

    /**
     * The keys unlocked by a best weekly streak of [bestStreakWeeks], [distanceCentimetres]
     * covered in all and [level], in version 2's catalogue order.
     */
    fun earned(
        level: Int,
        bestStreakWeeks: Int,
        distanceCentimetres: Long,
    ): List<String> =
        listOf(
            "sauna" to (bestStreakWeeks >= SAUNA_STREAK_WEEKS),
            "trail" to (distanceCentimetres >= HUNDRED_KM),
            "summit" to (level >= LEGEND_LEVEL),
            "chalk" to (level >= CHALK_LEVEL),
            "cap" to (distanceCentimetres >= HUNDRED_KM),
            "cape" to (level >= CAPE_LEVEL),
            "medal" to (level >= LEGEND_LEVEL),
        ).filter { (_, met) -> met }.map { (key, _) -> key }
}
