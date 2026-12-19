package com.titan.app.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.OnNewIntentProvider
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.navigation
import androidx.navigation.navOptions
import com.titan.app.BuildConfig
import com.titan.feature.history.navigation.ADDED_EXERCISE_ID_KEY
import com.titan.feature.history.navigation.ExerciseDetailDestination
import com.titan.feature.history.navigation.ExercisePickerDestination
import com.titan.feature.history.navigation.NO_SUGGESTED_TARGET
import com.titan.feature.history.navigation.PlateCalculatorDestination
import com.titan.feature.history.navigation.TemplateEditor
import com.titan.feature.history.navigation.TemplateEditorDestination
import com.titan.feature.history.navigation.exerciseDetailGraph
import com.titan.feature.history.navigation.exercisePickerGraph
import com.titan.feature.history.navigation.historyGraph
import com.titan.feature.history.navigation.libraryGraph
import com.titan.feature.history.navigation.plateCalculatorGraph
import com.titan.feature.home.navigation.HomeGraphDestination
import com.titan.feature.home.navigation.homeGraph
import com.titan.feature.onboarding.navigation.OnboardingDestination
import com.titan.feature.onboarding.navigation.onboardingGraph
import com.titan.feature.progression.navigation.AchievementsDestination
import com.titan.feature.progression.navigation.BodyMeasurementsDestination
import com.titan.feature.progression.navigation.ExerciseProgressionDestination
import com.titan.feature.progression.navigation.PersonalRecordsDestination
import com.titan.feature.progression.navigation.ProgressPhotosDestination
import com.titan.feature.progression.navigation.QuestLogDestination
import com.titan.feature.progression.navigation.progressionDetailGraph
import com.titan.feature.progression.navigation.progressionGraph
import com.titan.feature.progression.stats.component.StatsExploreActions
import com.titan.feature.session.navigation.ActiveSessionDestination
import com.titan.feature.session.navigation.ExercisePicker
import com.titan.feature.session.navigation.NO_TEMPLATE
import com.titan.feature.session.navigation.NewSessionDestination
import com.titan.feature.session.navigation.SessionGraphDestination
import com.titan.feature.session.navigation.SessionSummaryDestination
import com.titan.feature.session.navigation.sessionGraph
import com.titan.feature.session.navigation.sessionSummaryGraph
import com.titan.feature.settings.navigation.BackupDestination
import com.titan.feature.settings.navigation.HealthConnectDestination
import com.titan.feature.settings.navigation.ImportDestination
import com.titan.feature.settings.navigation.OpenSourceLicencesDestination
import com.titan.feature.settings.navigation.ReminderDestination
import com.titan.feature.settings.navigation.settingsGraph
import com.titan.feature.titan.navigation.TitanInventoryDestination
import com.titan.feature.titan.navigation.TitanRosterDestination
import com.titan.feature.titan.navigation.titanGraph

/**
 * The whole app graph — and the only place in the codebase where two features appear in the same expression.
 *
 * @param startsOnOnboarding whether this launch opens on the first-run flow.
 */
@Composable
fun TitanNavHost(
    appState: TitanAppState,
    startsOnOnboarding: Boolean,
    modifier: Modifier = Modifier,
) {
    val navController = appState.navController

    val activity = LocalActivity.current

    // Takes the launch link off the activity before `NavHost` reads the intent.
    val launchLink = remember(activity) { activity?.intent?.consumeDeepLink() }

    DisposableEffect(activity, navController) {
        val provider = activity as? OnNewIntentProvider
        val listener = Consumer<Intent> { intent ->
            intent.consumeDeepLink()?.let(appState::openDeepLink)
        }
        provider?.addOnNewIntentListener(listener)
        onDispose { provider?.removeOnNewIntentListener(listener) }
    }

    LaunchedEffect(launchLink, navController) {
        launchLink?.let(appState::openDeepLink)
    }

    var pickedExerciseIds by rememberSaveable { mutableStateOf<LongArray?>(null) }

    var pickerOpenedTheFlow by rememberSaveable { mutableStateOf(false) }

    NavHost(
        navController = navController,
        startDestination = if (startsOnOnboarding) OnboardingDestination else TabsGraphDestination,
        modifier = modifier,
        enterTransition = { enter() },
        exitTransition = { exit() },
        popEnterTransition = { popEnter() },
        popExitTransition = { popExit() },
    ) {
        onboardingGraph(
            onFinished = {
                navController.navigate(TabsGraphDestination) {
                    popUpTo<OnboardingDestination> { inclusive = true }
                }
            },
            onFinishedIntoImport = {
                navController.navigate(TabsGraphDestination) {
                    popUpTo<OnboardingDestination> { inclusive = true }
                }
                navController.navigate(ImportDestination) { launchSingleTop = true }
            },
        )

        navigation<TabsGraphDestination>(startDestination = HomeGraphDestination) {
            homeGraph(
                onResumeSession = { sessionId ->
                    navController.navigate(ActiveSessionDestination(sessionId)) {
                        launchSingleTop = true
                    }
                },
                onStartEmptySession = {
                    pickerOpenedTheFlow = true
                    navController.openSetup(pickExercises = true)
                },
                onStartFromTemplates = { navController.openSetup() },
                onStartFromTemplate = { templateId ->
                    navController.openSetup(templateId = templateId)
                },
                onOpenQuestLog = { navController.openProgressionDetail(QuestLogDestination) },
                onOpenSessions = {
                    appState.navigateToTopLevelDestination(TopLevelDestination.SESSIONS)
                },
                onOpenRecords = { navController.openProgressionDetail(PersonalRecordsDestination) },
                onOpenStats = {
                    appState.navigateToTopLevelDestination(TopLevelDestination.STATS)
                },
            )
            historyGraph(
                onSessionClick = { sessionId ->
                    navController.navigate(
                        SessionSummaryDestination(sessionId = sessionId, historical = true),
                    ) {
                        launchSingleTop = true
                    }
                },
                onStartSession = { navController.openSetup() },
                templateEditor = TemplateEditor(
                    open = { templateId ->
                        navController.navigate(TemplateEditorDestination(templateId)) {
                            launchSingleTop = true
                        }
                    },
                    create = {
                        navController.navigate(TemplateEditorDestination()) {
                            launchSingleTop = true
                        }
                    },
                    onExit = { navController.popBackStackIfResumed() },
                    openExercisePicker = { replacing ->
                        navController.navigate(ExercisePickerDestination(replacing = replacing)) {
                            launchSingleTop = true
                        }
                    },
                    pickedExerciseIds = { pickedExerciseIds?.toList() },
                    onPickedExercisesHandled = { pickedExerciseIds = null },
                ),
            )
            libraryGraph(onExerciseClick = { exerciseId -> navController.openExercise(exerciseId) })
            progressionGraph(
                actions = StatsExploreActions(
                    onOpenRecords = { navController.openProgressionDetail(PersonalRecordsDestination) },
                    onOpenExerciseProgression = {
                        navController.openProgressionDetail(ExerciseProgressionDestination())
                    },
                    onOpenQuestLog = { navController.openProgressionDetail(QuestLogDestination) },
                    onOpenMeasurements = {
                        navController.openProgressionDetail(BodyMeasurementsDestination)
                    },
                    onOpenCalendar = {
                        appState.navigateToTopLevelDestination(TopLevelDestination.SESSIONS)
                    },
                ),
            )
            titanGraph(
                onOpenInventory = { item ->
                    navController.navigate(TitanInventoryDestination(item)) { launchSingleTop = true }
                },
                onOpenRoster = { navController.navigate(TitanRosterDestination) { launchSingleTop = true } },
                onBack = { navController.popBackStackIfResumed() },
            )
        }

        sessionGraph(
            onCancelSetup = { navController.exitSessionFlow() },
            exercisePicker = ExercisePicker(
                open = { replacing ->
                    navController.navigate(ExercisePickerDestination(replacing = replacing)) {
                        launchSingleTop = true
                    }
                },
                selectedIds = { pickedExerciseIds?.toList() },
                onSelectionHandled = { pickedExerciseIds = null },
            ),
            onSessionStarted = { sessionId ->
                navController.navigate(ActiveSessionDestination(sessionId)) {
                    popUpTo<NewSessionDestination> { inclusive = true }
                }
            },
            onSessionFinished = { sessionId ->
                navController.navigate(SessionSummaryDestination(sessionId)) {
                    popUpTo<SessionGraphDestination> { inclusive = true }
                }
            },
            onSessionDiscarded = { navController.exitSessionFlow() },
            onSessionLeft = { navController.exitSessionFlow() },
        )

        sessionSummaryGraph(onExit = { navController.popBackStackIfResumed() })

        exercisePickerGraph(
            onBack = {
                navController.ifResumed {
                    if (pickerOpenedTheFlow) {
                        pickerOpenedTheFlow = false
                        navController.exitSessionFlow()
                    } else {
                        navController.popBackStack()
                    }
                }
            },
            onExercisesSelected = { exerciseIds ->
                navController.ifResumed {
                    pickerOpenedTheFlow = false
                    pickedExerciseIds = exerciseIds.toLongArray()
                    navController.popBackStack()
                }
            },
            onExerciseClick = { exerciseId ->
                navController.openExercise(exerciseId, addToSession = true)
            },
        )

        exerciseDetailGraph(
            onBack = { navController.popBackStackIfResumed() },
            onAddToSession = { exerciseId ->
                navController.ifResumed {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(ADDED_EXERCISE_ID_KEY, exerciseId)
                    navController.popBackStack()
                }
            },
            onOpenPlateCalculator = { navController.openPlateCalculator() },
            onViewProgression = { exerciseId ->
                navController.openProgressionDetail(ExerciseProgressionDestination(exerciseId))
            },
        )

        plateCalculatorGraph(onBack = { navController.popBackStackIfResumed() })

        progressionDetailGraph(
            onBack = { navController.popBackStackIfResumed() },
            onOpenExerciseProgression = { exerciseId ->
                navController.navigate(ExerciseProgressionDestination(exerciseId)) {
                    launchSingleTop = true
                }
            },
            onOpenAchievements = {
                navController.navigate(AchievementsDestination) { launchSingleTop = true }
            },
            onOpenProgressPhotos = {
                navController.navigate(ProgressPhotosDestination) { launchSingleTop = true }
            },
            onOpenHealthConnect = {
                navController.navigate(HealthConnectDestination) { launchSingleTop = true }
            },
        )

        settingsGraph(
            appVersion = BuildConfig.VERSION_NAME,
            onBack = { navController.popBackStackIfResumed() },
            onOpenBackup = {
                navController.navigate(BackupDestination) { launchSingleTop = true }
            },
            onOpenImport = {
                navController.navigate(ImportDestination) { launchSingleTop = true }
            },
            onOpenExerciseLibrary = {
                appState.navigateToTopLevelDestination(TopLevelDestination.LIBRARY)
            },
            onOpenReminders = {
                navController.navigate(ReminderDestination) { launchSingleTop = true }
            },
            onOpenLicences = {
                navController.navigate(OpenSourceLicencesDestination) { launchSingleTop = true }
            },
            onOpenHealthConnect = {
                navController.navigate(HealthConnectDestination) { launchSingleTop = true }
            },
        )
    }
}

/** Open an exercise's detail screen. */
private fun NavHostController.openExercise(
    exerciseId: Long,
    addToSession: Boolean = false,
) {
    navigate(ExerciseDetailDestination(exerciseId = exerciseId, addToSession = addToSession)) {
        launchSingleTop = true
    }
}

/** Open one of the stats hub's drill-downs. */
private fun NavHostController.openProgressionDetail(destination: Any) {
    navigate(destination) { launchSingleTop = true }
}

/**
 * Open the plate calculator.
 *
 * @param target a weight to open on, or [NO_SUGGESTED_TARGET].
 */
private fun NavHostController.openPlateCalculator(target: Long = NO_SUGGESTED_TARGET) {
    navigate(PlateCalculatorDestination(target)) { launchSingleTop = true }
}

/**
 * Opens the flow that sets a workout up, at the step the caller asked for, popping any setup entry already on the
 * stack.
 */
private fun NavHostController.openSetup(
    templateId: Long = NO_TEMPLATE,
    pickExercises: Boolean = false,
) {
    navigate(NewSessionDestination(templateId = templateId, pickExercises = pickExercises)) {
        popUpTo<NewSessionDestination> { inclusive = true }
        launchSingleTop = true
    }
}

/** Run [action] only while the screen on top is resumed. */
private inline fun NavController.ifResumed(action: () -> Unit) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) action()
}

/** Pops the top entry, unless a pop is already running. */
private fun NavController.popBackStackIfResumed() {
    ifResumed { popBackStack() }
}

/** Leave the session flow entirely, dropping every screen inside it. */
private fun NavHostController.exitSessionFlow() {
    popBackStack(SessionGraphDestination, inclusive = true)
}

/** The `titan://` link this intent carries, taken off it. Null for an ordinary launch. */
internal fun Intent.consumeDeepLink(): Uri? {
    if (action != Intent.ACTION_VIEW) return null
    return data?.also { data = null }
}

/**
 * Open [uri], leaving the tabs underneath it. `navigate` throws for a URI no destination matches — a link from a later
 * version left in the notification shade across a downgrade, or a hand-typed `adb` command.
 */
internal fun NavHostController.openDeepLink(uri: Uri) {
    if (!graph.hasDeepLink(uri)) return

    navigate(
        NavDeepLinkRequest.Builder.fromUri(uri).build(),
        navOptions {
            popUpTo(graph.findStartDestination().id) { inclusive = false }
            launchSingleTop = true
        },
    )
}
