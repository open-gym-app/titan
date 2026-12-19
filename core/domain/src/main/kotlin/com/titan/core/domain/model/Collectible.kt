package com.titan.core.domain.model

/**
 * One collectible the drop table can hand out, as data: what it is, how rare it is, and what drops it. A trophy does
 * nothing, an egg hatches, food is eaten.
 *
 * @property id the stable key the drop is stored under and the string-resource key the quest log draws.
 * @property rarity how rare this one is, and therefore how often it drops.
 * @property source what has to happen for it to drop at all.
 */
data class Collectible(
    val id: String,
    val rarity: Rarity,
    val source: DropSource,
    val kind: CollectibleKind = CollectibleKind.TROPHY,
    val fuel: Int? = null,
) {

    init {
        require(id.isNotBlank()) { "a collectible needs an id: it is the key its drops are stored under" }
        require((kind == CollectibleKind.FOOD) == (fuel != null)) { "food, and only food, restores fuel: $id" }
        require(fuel == null || fuel > 0) { "a food that restores nothing is not food: $id" }
    }
}

/** What a [Collectible] does once the user holds it. */
enum class CollectibleKind {

    /** Nothing. */
    TROPHY,

    /** Hatches into a pet when the user asks it to. */
    EGG,

    /** Eaten by the titan, restoring [Collectible.fuel]. */
    FOOD,
}

/** How rare a [Collectible] is. */
enum class Rarity {

    /** The floor of the table: what most drops are, and what a first drop almost always is. */
    COMMON,

    /** A step up. */
    UNCOMMON,

    /** The egg's band. */
    RARE,

    /** The second rarest band. */
    EPIC,

    /** Years, not months. */
    LEGENDARY,
}

/**
 * What has to happen for a drop to be rolled at all.
 *
 * @property key the stable id written to `collected_item.source` and resolved to a string resource by the recent-loot
 *   section.
 */
enum class DropSource(val key: String) {

    /** A workout was closed out. */
    SESSION_FINISHED("session_finished"),
}
