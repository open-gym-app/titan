package com.titan.core.domain.gamification

/** The rank a level carries, as a table. */
object LevelTitles {

    /** Level 1 and up: everybody starts here. */
    val NEWCOMER = LevelTitle(id = "newcomer", fromLevel = XpCalculator.FIRST_LEVEL)

    /** Level 10. */
    val REGULAR = LevelTitle(id = "regular", fromLevel = 10)

    /** Level 20, about a month in. */
    val IRON_DISCIPLE = LevelTitle(id = "iron_disciple", fromLevel = 20)

    /** Level 40, about three months in. */
    val STEEL_FORGED = LevelTitle(id = "steel_forged", fromLevel = 40)

    /** Level 60, about six months in. */
    val RELENTLESS = LevelTitle(id = "relentless", fromLevel = 60)

    /** Level 80, about nine months in. */
    val UNBREAKABLE = LevelTitle(id = "unbreakable", fromLevel = 80)

    /** Level 100, a year in, and every level after it. */
    val LEGEND = LevelTitle(id = "legend", fromLevel = 100)

    /** Every rank, lowest first. */
    val ALL: List<LevelTitle> = listOf(
        NEWCOMER,
        REGULAR,
        IRON_DISCIPLE,
        STEEL_FORGED,
        RELENTLESS,
        UNBREAKABLE,
        LEGEND,
    )

    /** The rank [level] holds. */
    fun forLevel(level: Int): LevelTitle = ALL.lastOrNull { level >= it.fromLevel } ?: NEWCOMER
}

/**
 * One rank and the level it opens at.
 *
 * @property id the stable key the screen resolves to words.
 * @property fromLevel the lowest level holding this rank.
 */
data class LevelTitle(
    val id: String,
    val fromLevel: Int,
) {

    init {
        require(fromLevel >= XpCalculator.FIRST_LEVEL) {
            "a rank cannot open below level ${XpCalculator.FIRST_LEVEL}, was $fromLevel for $id"
        }
    }
}
