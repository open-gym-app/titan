package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * A workout that has been decided on but not started.
 *
 * @property exercises the exercises in the order they will be performed.
 * @property templateId the template this came from, recorded on the session.
 * @property name what to call the session, or null to leave it genuinely unnamed and let the UI fall back to the date.
 */
@Serializable
data class SessionPlan(
    val exercises: List<SessionExerciseDraft>,
    val templateId: Long? = null,
    val name: String? = null,
) {

    companion object {

        /** A plan over [exerciseIds], in the order they were picked, with no supersets and no name. */
        fun fromExercises(exerciseIds: List<Long>): SessionPlan =
            SessionPlan(exercises = exerciseIds.map { SessionExerciseDraft(exerciseId = it) })
    }
}

/** This template's plan as a session about to be started from it. */
fun TemplatePlan.toSessionPlan(): SessionPlan =
    SessionPlan(
        exercises = exercises.map { exercise ->
            SessionExerciseDraft(
                exerciseId = exercise.exerciseId,
                supersetGroup = exercise.supersetGroup,
                templateExerciseId = exercise.id,
                sets = exercise.sets,
            )
        },
        templateId = templateId,
        name = name,
    )
