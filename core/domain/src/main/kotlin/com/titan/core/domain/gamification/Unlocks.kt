package com.titan.core.domain.gamification

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.Unlockable

/**
 * Everything the titan can have: the gear and the habitats, one catalogue, so one key space for the
 * one stored table. A test keeps the keys apart.
 */
object Unlocks {

    /** Every unlockable this build knows about. */
    val ALL: List<Unlockable> = Gear.entries + Habitat.entries

    /** The unlockable [key] names, or null for one this build does not know. */
    fun byKey(key: String): Unlockable? = ALL.firstOrNull { it.key == key }
}
