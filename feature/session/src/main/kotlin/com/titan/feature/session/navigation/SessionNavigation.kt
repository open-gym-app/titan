package com.titan.feature.session.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.titan.core.domain.navigation.DeepLinks
import com.titan.feature.session.active.ActiveSessionEvent
import com.titan.feature.session.active.ActiveSessionRoute
import com.titan.feature.session.active.ActiveSessionViewModel
import com.titan.feature.session.newsession.NewSessionRoute
import com.titan.feature.session.summary.SessionSummaryRoute
import kotlinx.serialization.Serializable

/** The session flow as a whole: set up → work out → recap. */
@Serializable
data object SessionGraphDestination

/**
 * Template picking and exercise selection, before the clock starts.
 *
 * @param templateId a template to open on, or [NO_TEMPLATE].
 * @param pickExercises open the exercise picker straight away, for a workout with no template behind it.
 */
@Serializable
data class NewSessionDestination(
    val templateId: Long = NO_TEMPLATE,
    val pickExercises: Boolean = false,
)

/** No template: open the flow on its own list. */
const val NO_TEMPLATE: Long = -1L

/** The workout in progress. */
@Serializable
data class ActiveSessionDestination(val sessionId: Long)

/**
 * A session's recap — the payoff after a workout, and the record of one in history.
 *
 * @param historical whether this is the record of a past session.
 */
@Serializable
data class SessionSummaryDestination(
    val sessionId: Long,
    val historical: Boolean = false,
)

/**
 * The exercise picker, as the session flow is allowed to see it.
 *
 * @param open push the picker.
 * @param selectedIds the exercises chosen, in the order they were picked, or null when the picker has not answered.
 * @param onSelectionHandled the answer has been applied and should be forgotten.
 */
data class ExercisePicker(
    val open: (replacing: Boolean) -> Unit,
    val selectedIds: () -> List<Long>?,
    val onSelectionHandled: () -> Unit,
)

/**
 * The session flow.
 *
 * @param onCancelSetup the user backed out before the session began.
 * @param exercisePicker the picker, as this flow is allowed to see it.
 * @param onSessionStarted the workout should open; the id is the session to open.
 * @param onSessionFinished the workout ended and should be recapped.
 * @param onSessionDiscarded the workout was thrown away.
 * @param onSessionLeft the user left a workout page whose workout is not running.
 */
fun NavGraphBuilder.sessionGraph(
    onCancelSetup: () -> Unit,
    exercisePicker: ExercisePicker,
    onSessionStarted: (sessionId: Long) -> Unit,
    onSessionFinished: (sessionId: Long) -> Unit,
    onSessionDiscarded: () -> Unit,
    onSessionLeft: () -> Unit,
) {
    navigation<SessionGraphDestination>(startDestination = NewSessionDestination()) {
        composable<NewSessionDestination>(
            deepLinks = listOf(navDeepLink<NewSessionDestination>(basePath = DeepLinks.NEW_SESSION)),
        ) { entry ->
            val destination: NewSessionDestination = entry.toRoute()

            NewSessionRoute(
                onCancel = onCancelSetup,
                onSessionOpened = onSessionStarted,
                templateId = destination.templateId,
                pickExercises = destination.pickExercises,
                onPickExercises = { exercisePicker.open(false) },
                pickedExerciseIds = exercisePicker.selectedIds(),
                onPickedExercisesHandled = exercisePicker.onSelectionHandled,
            )
        }
        composable<ActiveSessionDestination>(
            deepLinks = listOf(navDeepLink<ActiveSessionDestination>(basePath = DeepLinks.ACTIVE_SESSION)),
        ) {
            val snackbarHostState = remember { SnackbarHostState() }
            val viewModel: ActiveSessionViewModel = hiltViewModel()

            BackHandler {
                if (viewModel.uiState.value.isMissing) {
                    onSessionLeft()
                } else {
                    viewModel.onEvent(ActiveSessionEvent.DiscardRequested)
                }
            }

            ActiveSessionRoute(
                onFinishSession = onSessionFinished,
                onDiscardSession = onSessionDiscarded,
                onPickExercises = exercisePicker.open,
                onLeave = onSessionLeft,
                pickedExerciseIds = exercisePicker.selectedIds(),
                onPickedExercisesHandled = exercisePicker.onSelectionHandled,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
            )
        }
    }
}

/**
 * The session recap, registered once, outside every graph.
 *
 * @param onExit the way off the screen.
 */
fun NavGraphBuilder.sessionSummaryGraph(onExit: () -> Unit) {
    composable<SessionSummaryDestination> {
        SessionSummaryRoute(onExit = onExit)
    }
}
