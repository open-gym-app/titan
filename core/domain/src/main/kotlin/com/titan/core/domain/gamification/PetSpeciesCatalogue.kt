package com.titan.core.domain.gamification

import com.titan.core.domain.model.PetSpecies
import com.titan.core.domain.model.Rarity

/** The species a pet egg can hatch into, and the only place they are written down. */
object PetSpeciesCatalogue {

    // Common

    /** The one most eggs hold. */
    val IRON_CUB = PetSpecies("iron_cub", Rarity.COMMON)

    /** Small, pale, and leaves marks on everything. */
    val CHALK_SPRITE = PetSpecies("chalk_sprite", Rarity.COMMON)

    /** Ears like a skipping rope's handles, and never stops bouncing. */
    val ROPE_HARE = PetSpecies("rope_hare", Rarity.COMMON)

    /** Ridged like a foam roller, and rolls out after every session. */
    val ROLLER_PUP = PetSpecies("roller_pup", Rarity.COMMON)

    // Uncommon

    /** Slow, and carries its plates on its back. */
    val PLATE_TORTOISE = PetSpecies("plate_tortoise", Rarity.UNCOMMON)

    /** Squats on the edge of a plyo box, waiting to jump. */
    val BOX_FROG = PetSpecies("box_frog", Rarity.UNCOMMON)

    /** A sandbag with a face, tied at the top. */
    val SANDBAG_BADGER = PetSpecies("sandbag_badger", Rarity.UNCOMMON)

    // Rare

    /** Horns like a kettlebell's handle. */
    val KETTLE_RAM = PetSpecies("kettle_ram", Rarity.RARE)

    /** Wears the harness of the sled it pulls. */
    val SLED_OX = PetSpecies("sled_ox", Rarity.RARE)

    // Epic

    /** A drake with a bar for a spine. */
    val BARBELL_DRAKE = PetSpecies("barbell_drake", Rarity.EPIC)

    /** Keeps the tempo of every rep with its arms. */
    val METRONOME_MANTIS = PetSpecies("metronome_mantis", Rarity.EPIC)

    // Legendary

    /** The one that holds the sky up. */
    val ATLAS = PetSpecies("atlas", Rarity.LEGENDARY)

    /** Every species this build knows about, commonest band first. */
    val ALL: List<PetSpecies> = listOf(
        IRON_CUB,
        CHALK_SPRITE,
        ROPE_HARE,
        ROLLER_PUP,
        PLATE_TORTOISE,
        BOX_FROG,
        SANDBAG_BADGER,
        KETTLE_RAM,
        SLED_OX,
        BARBELL_DRAKE,
        METRONOME_MANTIS,
        ATLAS,
    )

    /** The species [id] names, or null if this build has none. */
    fun byId(id: String): PetSpecies? = ALL.firstOrNull { it.id == id }

    /** The species in [rarity]'s band, in catalogue order. */
    fun inBand(rarity: Rarity): List<PetSpecies> = ALL.filter { it.rarity == rarity }
}
