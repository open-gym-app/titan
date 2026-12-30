package com.titan.core.domain.gamification

import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.Rarity

/** The collectibles this build can drop, and the only place they are written down. */
object Collectibles {

    // Common

    /** A block of chalk. */
    val CHALK_BLOCK = collectible("chalk_block", Rarity.COMMON)

    /** A spare barbell collar. */
    val SPARE_COLLAR = collectible("spare_collar", Rarity.COMMON)

    /** A wristband, worn through. */
    val WORN_WRISTBAND = collectible("worn_wristband", Rarity.COMMON)

    // Uncommon

    /** A lifting strap, single, its pair long gone. */
    val LIFTING_STRAP = collectible("lifting_strap", Rarity.UNCOMMON)

    /** A steel shaker, dented. */
    val STEEL_SHAKER = collectible("steel_shaker", Rarity.UNCOMMON)

    // Rare

    /** The egg a pet hatches from. */
    val PET_EGG = collectible("pet_egg", Rarity.RARE, CollectibleKind.EGG)

    // Epic

    /** A dumbbell cast in gold. */
    val GOLDEN_DUMBBELL = collectible("golden_dumbbell", Rarity.EPIC)

    // Legendary

    /** The top of the table: a crown of iron, and a story about the session that produced it. */
    val IRON_CROWN = collectible("iron_crown", Rarity.LEGENDARY)

    val STEAK = food("steak", fuel = 40)
    val RICE = food("rice", fuel = 30)
    val SHAKE = food("shake", fuel = 25)
    val EGGS = food("eggs", fuel = 20)
    val OATS = food("oats", fuel = 15)
    val HONEY = food("honey", fuel = 12)
    val BANANA = food("banana", fuel = 10)
    val BERRIES = food("berries", fuel = 8)

    /**
     * Every food, most filling first: the pantry's order.
     *
     * Proof: `gamification/catalogue-is-complete`.
     */
    val FOOD: List<Collectible> = listOf(STEAK, RICE, SHAKE, EGGS, OATS, HONEY, BANANA, BERRIES)

    /** What the trophy roll draws from: the trophies and the egg, commonest band first. */
    val TROPHY_POOL: List<Collectible> = listOf(
        CHALK_BLOCK,
        SPARE_COLLAR,
        WORN_WRISTBAND,
        LIFTING_STRAP,
        STEEL_SHAKER,
        PET_EGG,
        GOLDEN_DUMBBELL,
        IRON_CROWN,
    )

    /** Every collectible this build knows about, commonest band first. */
    val ALL: List<Collectible> = TROPHY_POOL + FOOD

    /** The catalogue entry [id] names, or null if this build has none. */
    fun byId(id: String): Collectible? = ALL.firstOrNull { it.id == id }
}

/** A catalogue entry, with the one trigger this build rolls filled in. */
private fun collectible(
    id: String,
    rarity: Rarity,
    kind: CollectibleKind = CollectibleKind.TROPHY,
): Collectible = Collectible(id = id, rarity = rarity, source = DropSource.SESSION_FINISHED, kind = kind)

/** A food. */
private fun food(
    id: String,
    fuel: Int,
): Collectible =
    Collectible(
        id = id,
        rarity = Rarity.COMMON,
        source = DropSource.SESSION_FINISHED,
        kind = CollectibleKind.FOOD,
        fuel = fuel,
    )
