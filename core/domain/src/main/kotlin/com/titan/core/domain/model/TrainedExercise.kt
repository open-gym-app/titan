package com.titan.core.domain.model

/**
 * An exercise the user has actually logged, and enough about it to pick from a list.
 *
 * @property exerciseId the catalogue row.
 * @property name its name, carried.
 * @property sets completed working sets, all-time.
 * @property lastPerformedAt when the most recent session holding it was closed out, epoch millis.
 */
data class TrainedExercise(
    val exerciseId: Long,
    val name: String,
    val sets: Int,
    val lastPerformedAt: Long,
)
