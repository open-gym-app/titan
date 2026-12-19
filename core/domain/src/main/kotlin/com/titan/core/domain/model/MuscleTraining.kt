package com.titan.core.domain.model

/**
 * What one muscle group was trained over a period.
 *
 * @property muscle the group.
 * @property sets completed sets that credited this group, and what the map is ranked by.
 * @property volume attributed volume in milligram-reps, 100% for a primary link and 50% for a secondary one — identical
 *   to `MuscleVolumeCalculator`'s figures for identical input.
 * @property isPrimary whether any exercise in the period worked this group as a prime mover.
 */
data class MuscleTraining(
    val muscle: MuscleGroup,
    val sets: Int,
    val volume: Long,
    val isPrimary: Boolean,
)
