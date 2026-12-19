package com.titan.feature.session.newsession

/** Everything the new-session screen can report. */
sealed interface NewSessionEvent {

    /** The quick-start action. */
    data object ExerciseSelectionOpened : NewSessionEvent

    /** The picker is no longer up, however it went away. */
    data object ExerciseSelectionClosed : NewSessionEvent

    /** A template row was tapped. */
    data class TemplateSelected(val templateId: Long) : NewSessionEvent

    /**
     * The picker's answer: the exercises chosen, in the order they were picked, which becomes the order of the session.
     */
    data class ExercisesSelected(val exerciseIds: List<Long>) : NewSessionEvent

    /** An exercise was dropped from the ready-to-start list. */
    data class ExerciseRemoved(val index: Int) : NewSessionEvent

    /** The user backed out of ready-to-start. */
    data object PlanDiscarded : NewSessionEvent

    /** START. */
    data object SessionStartRequested : NewSessionEvent

    /** Pick the workout that is already running back up. */
    data object ResumeRequested : NewSessionEvent

    /** Throw the workout that is in the way away, and start the planned one in its place. */
    data object RunningSessionDiscarded : NewSessionEvent

    /** The offer was declined. */
    data object ResumeDismissed : NewSessionEvent

    /** Open the name dialog on whatever the plan is called now. */
    data object NameEditRequested : NewSessionEvent

    /** The name field changed. */
    data class NameChanged(val text: String) : NewSessionEvent

    /** Close the name dialog without applying it. */
    data object NameEditCancelled : NewSessionEvent

    /** Apply the name to the plan. */
    data object NameConfirmed : NewSessionEvent

    /** The snackbar has been shown. */
    data object MessageShown : NewSessionEvent
}
