package com.titan.core.domain.gamification

import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PetStat

/** Which stat each kind of exercise grows. */
object PetTraining {

    /** The stat a set of [type] grows. */
    fun statFor(type: ExerciseType): PetStat =
        when (type) {
            ExerciseType.STRENGTH -> PetStat.STRENGTH
            ExerciseType.ENDURANCE -> PetStat.ENDURANCE
            ExerciseType.ISOMETRIC -> PetStat.MOBILITY
        }
}
