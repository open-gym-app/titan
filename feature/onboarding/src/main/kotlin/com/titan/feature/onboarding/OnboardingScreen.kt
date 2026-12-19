package com.titan.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.onboarding.component.GoalStep
import com.titan.feature.onboarding.component.LevelStep
import com.titan.feature.onboarding.component.OnboardingFooter
import com.titan.feature.onboarding.component.OnboardingHeader
import com.titan.feature.onboarding.component.ReadyStep
import com.titan.feature.onboarding.component.UnitsStep
import com.titan.feature.onboarding.component.WelcomeStep
import kotlinx.coroutines.flow.filterNotNull

/**
 * The first-run flow, wired to its ViewModel.
 *
 * @param onFinished onboarding is over and recorded.
 * @param onFinishedIntoImport the same, raised instead when the finish came from the last step's "Import my history".
 */
@Composable
fun OnboardingRoute(
    onFinished: () -> Unit,
    onFinishedIntoImport: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isFinished) {
        if (state.isFinished) {
            if (state.finishesIntoImport) onFinishedIntoImport() else onFinished()
        }
    }

    BackHandler(enabled = state.step != OnboardingStep.FIRST) {
        viewModel.onEvent(OnboardingEvent.BackPressed)
    }

    OnboardingScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

/** Five steps, one screen at a time. */
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onEvent: (OnboardingEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message?.let { stringResource(it.textRes()) }

    val currentMessage by rememberUpdatedState(message)
    LaunchedEffect(Unit) {
        snapshotFlow { currentMessage }
            .filterNotNull()
            .collect { text ->
                onEvent(OnboardingEvent.MessageShown)
                snackbarHostState.showSnackbar(text)
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            OnboardingFooter(
                step = state.step,
                enabled = !state.isFinishing,
                onBack = { onEvent(OnboardingEvent.BackPressed) },
                onContinue = { onEvent(OnboardingEvent.Continued) },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            OnboardingHeader(
                step = state.step,
                onSkip = { onEvent(OnboardingEvent.Skipped) },
                modifier = Modifier.padding(top = TitanTheme.spacing.md),
            )

            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val direction = if (forward) 1 else -1
                    (
                        slideInHorizontally { width -> direction * width / STEP_SLIDE_FRACTION } +
                            fadeIn()
                        ) togetherWith (
                        slideOutHorizontally { width -> -direction * width / STEP_SLIDE_FRACTION } +
                            fadeOut()
                        ) using SizeTransform(clip = false)
                },
                label = "onboarding step",
                modifier = Modifier.weight(1f),
            ) { step ->
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val available = maxHeight

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = available)
                            .padding(
                                start = TitanTheme.spacing.screen,
                                end = TitanTheme.spacing.screen,
                                top = TitanTheme.spacing.section,
                                bottom = TitanTheme.spacing.section,
                            ),
                        verticalArrangement = if (step.isCentred) {
                            Arrangement.Center
                        } else {
                            Arrangement.Top
                        },
                    ) {
                        StepBody(step = step, state = state, onEvent = onEvent)
                    }
                }
            }
        }
    }
}

/** Which step is drawn. */
@Composable
private fun StepBody(
    step: OnboardingStep,
    state: OnboardingUiState,
    onEvent: (OnboardingEvent) -> Unit,
) {
    when (step) {
        OnboardingStep.WELCOME -> WelcomeStep(modifier = Modifier.fillMaxWidth())

        OnboardingStep.GOAL -> GoalStep(
            selected = state.preferences.trainingGoal,
            onSelect = { onEvent(OnboardingEvent.TrainingGoalSelected(it)) },
            modifier = Modifier.fillMaxWidth(),
        )

        OnboardingStep.LEVEL -> LevelStep(
            selected = state.preferences.fitnessLevel,
            onSelect = { onEvent(OnboardingEvent.FitnessLevelSelected(it)) },
            modifier = Modifier.fillMaxWidth(),
        )

        OnboardingStep.UNITS -> UnitsStep(
            selected = state.preferences.unitSystem,
            onSelect = { onEvent(OnboardingEvent.UnitSystemSelected(it)) },
            modifier = Modifier.fillMaxWidth(),
        )

        OnboardingStep.READY -> ReadyStep(
            goal = state.preferences.trainingGoal,
            level = state.preferences.fitnessLevel,
            unitSystem = state.preferences.unitSystem,
            importEnabled = !state.isFinishing,
            onImport = { onEvent(OnboardingEvent.ImportRequested) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Whether a step's content is centred in the space it was given, or set from the top. */
private val OnboardingStep.isCentred: Boolean
    get() = when (this) {
        OnboardingStep.WELCOME, OnboardingStep.READY -> true
        OnboardingStep.GOAL, OnboardingStep.LEVEL, OnboardingStep.UNITS -> false
    }

/** The sentence a message is shown as. */
private fun OnboardingMessage.textRes(): Int =
    when (this) {
        OnboardingMessage.SAVE_FAILED -> R.string.onboarding_save_failed
        OnboardingMessage.FINISH_FAILED -> R.string.onboarding_finish_failed
    }

/** How far a step slides in from: a fifth of the width, not the whole of it. */
private const val STEP_SLIDE_FRACTION = 5

// Previews

@Preview(name = "Onboarding - welcome", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun OnboardingWelcomePreview() {
    TitanTheme {
        OnboardingScreen(state = OnboardingUiState(), onEvent = {})
    }
}

@Preview(name = "Onboarding - training goal", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun OnboardingGoalPreview() {
    TitanTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                step = OnboardingStep.GOAL,
                preferences = UserPreferences(trainingGoal = TrainingGoal.HYPERTROPHY),
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "Onboarding - fitness level", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun OnboardingLevelPreview() {
    TitanTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                step = OnboardingStep.LEVEL,
                preferences = UserPreferences(fitnessLevel = FitnessLevel.INTERMEDIATE),
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "Onboarding - units, dark", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun OnboardingUnitsDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        OnboardingScreen(
            state = OnboardingUiState(
                step = OnboardingStep.UNITS,
                preferences = UserPreferences(
                    theme = ThemePreference.DARK,
                    unitSystem = UnitSystem.IMPERIAL,
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "Onboarding - ready", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun OnboardingReadyPreview() {
    TitanTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                step = OnboardingStep.READY,
                preferences = UserPreferences(
                    trainingGoal = TrainingGoal.HYPERTROPHY,
                    fitnessLevel = FitnessLevel.ADVANCED,
                    unitSystem = UnitSystem.IMPERIAL,
                ),
            ),
            onEvent = {},
        )
    }
}

@Preview(
    name = "Onboarding - goal, twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    fontScale = 2f,
)
@Composable
fun OnboardingGoalLargeFontPreview() {
    TitanTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                step = OnboardingStep.GOAL,
                preferences = UserPreferences(trainingGoal = TrainingGoal.STRENGTH),
            ),
            onEvent = {},
        )
    }
}

/** The height the previews render at. */
private const val FULL_SCREEN_HEIGHT_DP = 780
