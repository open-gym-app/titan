package com.titan.core.domain.gamification

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.UnlockProgress
import com.titan.core.domain.model.Unlockable

/**
 * Everything that unlocks with the user's training, and which of it a given progress has earned.
 *
 * The gear, habitats included: one catalogue, so one key space for the one stored table.
 */
object Unlocks {

    /** Every unlockable this build knows about. */
    val ALL: List<Unlockable> = Gear.entries

    /**
     * What [progress] has earned that is worth storing: met, and not owned from hatch (those are
     * always owned and never written).
     */
    fun earned(progress: UnlockProgress): List<Unlockable> =
        ALL.filter { it.condition != UnlockCondition.FromHatch && it.condition.isMetBy(progress) }
}
