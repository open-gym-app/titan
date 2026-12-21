package com.titan.feature.history.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.titan.feature.history.detail.ExerciseDetailRoute
import com.titan.feature.history.library.ExerciseLibraryRoute
import com.titan.feature.history.plate.PlateCalculatorRoute
import com.titan.feature.history.sessions.SessionsRoute
import com.titan.feature.history.template.TemplateEditorRoute
import kotlinx.serialization.Serializable

/** The Sessions tab's graph. */
@Serializable
data object HistoryGraphDestination

/** The session browser — history, templates and calendar. */
@Serializable
data object SessionsDestination

/**
 * One saved template, opened to be changed.
 *
 * @param templateId the template to edit, or [NEW_TEMPLATE] to build one from nothing.
 */
@Serializable
data class TemplateEditorDestination(val templateId: Long = NEW_TEMPLATE)

/** "There is no template yet", as a route argument. */
const val NEW_TEMPLATE: Long = 0L

/** The Library tab's graph. */
@Serializable
data object LibraryGraphDestination

/** The exercise catalogue, browsed. */
@Serializable
data object ExerciseLibraryDestination

/**
 * One exercise: its photo, what it works, how to do it, and the user's own note.
 *
 * @param addToSession whether the screen offers "Add to session".
 */
@Serializable
data class ExerciseDetailDestination(
    val exerciseId: Long,
    val addToSession: Boolean,
)

/**
 * The plate calculator.
 *
 * @param target a weight to open on, in milligrams, or [NO_SUGGESTED_TARGET] for none.
 */
@Serializable
data class PlateCalculatorDestination(val target: Long = NO_SUGGESTED_TARGET)

/** "Nobody suggested a weight", as a route argument. */
const val NO_SUGGESTED_TARGET: Long = 0L

/**
 * The exercise catalogue, used to pick from.
 *
 * @param replacing whether the picker is being opened to fill one slot.
 */
@Serializable
data class ExercisePickerDestination(val replacing: Boolean = false)

/**
 * The template editor, as the Sessions tab is allowed to see it.
 *
 * @param open a template row was tapped; the id is the template to edit.
 * @param create the templates tab's `+ NEW`, and the way out of an empty one.
 * @param onExit the editor is done with.
 * @param openExercisePicker push the picker over the editor, saying which of the two questions it is being asked.
 * @param pickedExerciseIds what the picker came back with, or null when it has not answered.
 * @param onPickedExercisesHandled the answer has been applied and should be forgotten.
 */
data class TemplateEditor(
    val open: (templateId: Long) -> Unit,
    val create: () -> Unit,
    val onExit: () -> Unit,
    val openExercisePicker: (replacing: Boolean) -> Unit,
    val pickedExerciseIds: () -> List<Long>?,
    val onPickedExercisesHandled: () -> Unit,
)

/**
 * The Sessions tab.
 *
 * @param onSessionClick a row was tapped.
 * @param onStartSession the header's `+ NEW`, and the way out of an empty history.
 * @param templateEditor the second destination in this tab, and everything it needs to be reached and left.
 */
fun NavGraphBuilder.historyGraph(
    onSessionClick: (sessionId: Long) -> Unit,
    onStartSession: () -> Unit,
    templateEditor: TemplateEditor,
) {
    navigation<HistoryGraphDestination>(startDestination = SessionsDestination) {
        composable<SessionsDestination> {
            SessionsRoute(
                onSessionClick = onSessionClick,
                onStartSession = onStartSession,
                onTemplateClick = templateEditor.open,
                onNewTemplate = templateEditor.create,
            )
        }

        composable<TemplateEditorDestination> {
            TemplateEditorRoute(
                onExit = templateEditor.onExit,
                onPickExercises = templateEditor.openExercisePicker,
                pickedExerciseIds = templateEditor.pickedExerciseIds(),
                onPickedExercisesHandled = templateEditor.onPickedExercisesHandled,
            )
        }
    }
}

/**
 * The Library tab.
 *
 * @param onExerciseClick open an exercise's detail screen.
 */
fun NavGraphBuilder.libraryGraph(onExerciseClick: ((exerciseId: Long) -> Unit)? = null) {
    navigation<LibraryGraphDestination>(startDestination = ExerciseLibraryDestination) {
        composable<ExerciseLibraryDestination> {
            ExerciseLibraryRoute(onExerciseClick = onExerciseClick)
        }
    }
}

/**
 * The exercise detail screen, registered once, outside the tab scaffold.
 *
 * @param onBack leave the screen.
 * @param onAddToSession the user pressed "Add to session".
 * @param onOpenPlateCalculator the shortcut into the plate calculator, which lives outside this graph.
 * @param onViewProgression the shortcut into this exercise's progression, which lives in `:feature:progression`.
 */
fun NavGraphBuilder.exerciseDetailGraph(
    onBack: () -> Unit,
    onAddToSession: (exerciseId: Long) -> Unit,
    onOpenPlateCalculator: () -> Unit,
    onViewProgression: (exerciseId: Long) -> Unit,
) {
    composable<ExerciseDetailDestination> { entry ->
        val destination: ExerciseDetailDestination = entry.toRoute()
        ExerciseDetailRoute(
            onBack = onBack,
            onAddToSession = if (destination.addToSession) {
                { onAddToSession(destination.exerciseId) }
            } else {
                null
            },
            onOpenPlateCalculator = onOpenPlateCalculator,
            onViewProgression = { onViewProgression(destination.exerciseId) },
        )
    }
}

/**
 * The plate calculator, registered once, outside the tab scaffold.
 *
 * @param onBack leave the screen.
 */
fun NavGraphBuilder.plateCalculatorGraph(onBack: () -> Unit) {
    composable<PlateCalculatorDestination> {
        PlateCalculatorRoute(onBack = onBack)
    }
}

/**
 * The exercise picker, registered outside the tab scaffold.
 *
 * @param onBack the user left without picking anything.
 * @param onExerciseClick open an exercise's detail screen, to check it before picking it.
 * @param onExercisesSelected the picker's result, in the order the user picked them.
 */
fun NavGraphBuilder.exercisePickerGraph(
    onBack: () -> Unit,
    onExercisesSelected: (List<Long>) -> Unit,
    onExerciseClick: ((exerciseId: Long) -> Unit)? = null,
) {
    composable<ExercisePickerDestination> { entry ->
        val destination: ExercisePickerDestination = entry.toRoute()

        val handle = entry.savedStateHandle
        val addedExerciseId by handle
            .getStateFlow<Long?>(ADDED_EXERCISE_ID_KEY, null)
            .collectAsStateWithLifecycle()

        BackHandler { onBack() }

        ExerciseLibraryRoute(
            selecting = true,
            singleSelection = destination.replacing,
            onBack = onBack,
            onExerciseClick = onExerciseClick,
            onSelectionConfirmed = onExercisesSelected,
            addedExerciseId = addedExerciseId,
            onAddedExerciseHandled = { handle[ADDED_EXERCISE_ID_KEY] = null },
        )
    }
}

/** The key the detail screen's "Add to session" hands its exercise back under. */
const val ADDED_EXERCISE_ID_KEY = "com.titan.feature.history.addedExerciseId"
