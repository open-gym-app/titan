package com.titan.core.domain.model

/**
 * One species a pet egg can hatch into, as data: what it is called in storage and how rare it is.
 *
 * @property id the stable key a pet row stores as its species and the string-resource key its name is drawn from.
 * @property rarity the hatch band this species sits in.
 */
data class PetSpecies(
    val id: String,
    val rarity: Rarity,
) {

    init {
        require(id.isNotBlank()) { "a species needs an id: it is the key its pets are stored under" }
    }
}
