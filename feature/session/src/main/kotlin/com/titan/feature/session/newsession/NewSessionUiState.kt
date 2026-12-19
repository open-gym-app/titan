package com.titan.feature.session.newsession

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.TemplateSummary
import kotlin.time.Duration

/**
 * Everything the new-session screen draws, as one value.
 *
 * @param templates the saved templates, with the figures a row shows.
 * @param isLoading the template read has not come back yet.
 * @param step which of the three faces is showing.
 * @param isStarting the session is being written.
 * @param openSessionId the workout this flow has landed the user on.
 * @param runningWorkout the workout that refused the start, or null.
 * @param nameDraft what is in the name field, or null when the dialog is closed.
 * @param message something that happened and needs saying once.
 */
@Immutable
data class NewSessionUiState(
    val templates: List<TemplateSummary> = emptyList(),
    val isLoading: Boolean = true,
    val step: NewSessionStep = NewSessionStep.TemplateSelection,
    val isStarting: Boolean = false,
    val openSessionId: Long? = null,
    val runningWorkout: RunningWorkout? = null,
    val nameDraft: String? = null,
    val message: NewSessionMessage? = null,
)

/**
 * The workout in the way, as much of it as the offer to pick it back up has to show.
 *
 * @param name what the user called it, or null for one started unnamed, which the dialog falls back to the date for
 *   exactly as the workout's own header does.
 * @param startedAt when it was opened.
 * @param loggedSets how much is in it.
 */
@Immutable
data class RunningWorkout(
    val sessionId: Long,
    val name: String? = null,
    val startedAt: Long = 0L,
    val loggedSets: Int = 0,
)

/** Where the user is in deciding what to train. */
sealed interface NewSessionStep {

    /** The list of saved templates, over the quick-start action. */
    data object TemplateSelection : NewSessionStep

    /** The exercise picker is open over this screen. */
    data object ExerciseSelection : NewSessionStep

    /**
     * The workout as it will be started, for the user to look at before committing.
     *
     * @param name what the session will be called, or null for one built by hand.
     * @param estimatedDuration the template's estimate, or null for a hand-picked session and for one whose plan has
     *   been edited.
     * @param exercises what will be performed, in order.
     */
    @Immutable
    data class ReadyToStart(
        val name: String?,
        val estimatedDuration: Duration?,
        val exercises: List<PlannedExerciseRow>,
    ) : NewSessionStep {

        /** Whether there is anything left to start. */
        val canStart: Boolean get() = exercises.isNotEmpty()
    }
}

/**
 * One line of the ready-to-start list: the exercise, and what the plan says about it.
 *
 * @param supersetLabel the `A1`/`A2` marker, or null for an exercise that stands alone.
 */
@Immutable
data class PlannedExerciseRow(
    val exercise: Exercise,
    val muscleGroups: List<ExerciseMuscleGroupLink> = emptyList(),
    val supersetLabel: String? = null,
)

/** Something that happened and needs saying once. */
enum class NewSessionMessage {
    /** The workout in the way could not be thrown away. */
    DISCARD_FAILED,

    /** The session could not be written. */
    START_FAILED,

    /** The template could not be read. */
    TEMPLATE_UNAVAILABLE,

    /** Some of the plan's exercises are no longer in the catalogue and were left out. */
    EXERCISES_UNAVAILABLE,
}
