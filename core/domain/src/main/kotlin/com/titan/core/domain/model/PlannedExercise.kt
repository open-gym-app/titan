package com.titan.core.domain.model

/** The facts about a planned exercise that decide how long it takes. */
interface PlannedExercise {

    /** The catalogue exercise it plans. */
    val exerciseId: Long

    /** The sets planned for it, in the order they are performed. */
    val sets: List<PlannedSet>

    /** The superset this exercise belongs to, or null when it stands alone. */
    val supersetGroup: Int?
}
