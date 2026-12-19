package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.ui.R
import com.titan.core.ui.format.formatAsClock
import com.titan.core.ui.theme.TitanTheme
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The rest timer, as a bottom sheet's contents.
 *
 * @param state what the timer is doing.
 * @param onAdjust called with a signed [Duration]: `+15s` from the extend button, `-15s` from the shorten one.
 * @param onSkip ends the rest.
 * @param onTogglePause pauses a running rest or resumes a paused one.
 * @param nextSet what is coming, formatted by the caller: `80 kg × 5`.
 * @param adjustStep how much the two adjust buttons move the countdown by.
 */
@Composable
fun RestTimerSheet(
    state: RestTimerState,
    onAdjust: (Duration) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    onTogglePause: (() -> Unit)? = null,
    nextSet: String? = null,
    adjustStep: Duration = RestTimerDefaults.ADJUST_STEP,
) {
    val adjustable = state is RestTimerState.Running || state is RestTimerState.Paused
    val stepSeconds = adjustStep.inWholeSeconds.toInt()
    val shorterLabel = stringResource(R.string.rest_timer_shorter, stepSeconds)
    val longerLabel = stringResource(R.string.rest_timer_longer, stepSeconds)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = TitanTheme.spacing.screen,
                end = TitanTheme.spacing.screen,
                bottom = TitanTheme.spacing.section,
            ),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        RestCountdown(state = state, nextSet = nextSet, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            OutlinedButton(
                onClick = { onAdjust(-adjustStep) },
                enabled = adjustable,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = shorterLabel },
            ) {
                Text(
                    text = stringResource(R.string.rest_timer_shorter_label, stepSeconds),
                    style = TitanTheme.typography.numericSmall,
                )
            }

            if (onTogglePause != null) {
                PauseResumeButton(
                    state = state,
                    onTogglePause = onTogglePause,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedButton(
                onClick = { onAdjust(adjustStep) },
                enabled = adjustable,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = longerLabel },
            ) {
                Text(
                    text = stringResource(R.string.rest_timer_longer_label, stepSeconds),
                    style = TitanTheme.typography.numericSmall,
                )
            }
        }

        Button(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (state is RestTimerState.Finished) {
                    stringResource(R.string.rest_timer_next_set)
                } else {
                    stringResource(R.string.rest_timer_skip)
                },
            )
        }
    }
}

/**
 * The readout alone: what the timer is doing, how long is left, and how far through it is.
 *
 * @param valueStyle the type role the figure is set in.
 */
@Composable
fun RestCountdown(
    state: RestTimerState,
    modifier: Modifier = Modifier,
    nextSet: String? = null,
    valueStyle: TextStyle = TitanTheme.typography.numericDisplay,
) {
    val remaining = state.remaining()
    val total = state.total()
    val spoken = spokenRemaining(remaining)
    val separator = stringResource(R.string.exercise_meta_separator)
    val supporting = listOfNotNull(
        total?.let { stringResource(R.string.rest_timer_of_total, it.formatAsClock()) },
        nextSet?.let { stringResource(R.string.rest_timer_up_next, it) },
    ).joinToString(separator)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        Eyebrow(
            text = state.statusLabel(),
            color = state.accentOrMuted(),
            contentDescription = state.announcement(),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            text = remaining.formatAsClock(),
            style = valueStyle,
            color = state.accentOrMuted(),
            modifier = Modifier.semantics { contentDescription = spoken },
        )
        if (supporting.isNotEmpty()) {
            Text(
                text = supporting,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RestProgressBar(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = TitanTheme.spacing.xs),
        )
    }
}

/**
 * How far through the rest is, as one bar that fills from empty to full.
 *
 * @param color the fill.
 * @param trackColor what the unfilled remainder is drawn on.
 * @param height how thick the bar is.
 */
@Composable
fun RestProgressBar(
    state: RestTimerState,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    height: Dp = PROGRESS_HEIGHT,
) {
    LinearProgressIndicator(
        progress = { state.elapsedFraction() },
        modifier = modifier.height(height),
        color = color,
        trackColor = trackColor,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Defaults for the rest timer components. */
object RestTimerDefaults {

    /** How much the adjust buttons move a rest by. */
    val ADJUST_STEP: Duration = 15.seconds
}

// State, read four ways

internal fun RestTimerState.remaining(): Duration =
    when (this) {
        is RestTimerState.Running -> remaining
        is RestTimerState.Paused -> remaining
        RestTimerState.Finished, RestTimerState.Idle -> Duration.ZERO
    }

/** The countdown's denominator, or null where there is nothing being counted down. */
private fun RestTimerState.total(): Duration? =
    when (this) {
        is RestTimerState.Running -> total
        is RestTimerState.Paused -> total
        RestTimerState.Finished, RestTimerState.Idle -> null
    }

/** How much of the rest has gone, 0..1. */
internal fun RestTimerState.elapsedFraction(): Float {
    val total = total() ?: return if (this is RestTimerState.Finished) 1f else 0f
    if (!total.isFinite() || !remaining().isFinite()) return 0f
    if (total <= Duration.ZERO) return 1f
    return ((total - remaining()) / total).toFloat().coerceIn(0f, 1f)
}

@Composable
internal fun RestTimerState.statusLabel(): String =
    when (this) {
        is RestTimerState.Running -> stringResource(R.string.rest_timer_running)
        is RestTimerState.Paused -> stringResource(R.string.rest_timer_paused)
        RestTimerState.Finished -> stringResource(R.string.rest_timer_finished)
        RestTimerState.Idle -> stringResource(R.string.rest_timer_idle)
    }

/** The accent while the rest is live, a neutral once it is not. */
@Composable
private fun RestTimerState.accentOrMuted(): Color =
    when (this) {
        is RestTimerState.Running, RestTimerState.Finished -> MaterialTheme.colorScheme.primary
        is RestTimerState.Paused, RestTimerState.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
    }

@Composable
internal fun spokenRemaining(remaining: Duration): String =
    stringResource(R.string.rest_timer_remaining, remaining.formatAsClock())

/** What the live region says. */
@Composable
internal fun RestTimerState.announcement(): String =
    when (this) {
        is RestTimerState.Running ->
            stringResource(R.string.rest_timer_live_running, remaining.roundedUpTo(ANNOUNCEMENT_STEP).formatAsClock())

        is RestTimerState.Paused -> stringResource(R.string.rest_timer_live_paused, remaining.formatAsClock())

        RestTimerState.Finished -> stringResource(R.string.rest_timer_finished)

        RestTimerState.Idle -> stringResource(R.string.rest_timer_idle)
    }

/** The smallest multiple of [step] that is not below this duration. */
private fun Duration.roundedUpTo(step: Duration): Duration {
    val steps = inWholeMilliseconds / step.inWholeMilliseconds
    val remainder = inWholeMilliseconds % step.inWholeMilliseconds
    return step * (steps + if (remainder > 0) 1 else 0).toInt()
}

/** How often a running rest is announced. */
private val ANNOUNCEMENT_STEP: Duration = 15.seconds

@Composable
private fun PauseResumeButton(
    state: RestTimerState,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paused = state is RestTimerState.Paused
    val spoken = if (paused) {
        stringResource(R.string.rest_timer_resume)
    } else {
        stringResource(R.string.rest_timer_pause)
    }

    OutlinedButton(
        onClick = onTogglePause,
        enabled = state is RestTimerState.Running || paused,
        modifier = modifier.semantics { contentDescription = spoken },
    ) {
        Icon(
            imageVector = if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            contentDescription = null,
        )
    }
}

/** The height of the progress bar. */
private val PROGRESS_HEIGHT: Dp = 6.dp

// Previews

@Preview(name = "Rest timer - running", widthDp = 360)
@Composable
fun RestTimerSheetRunningPreview() {
    RestSheetPreview(
        theme = ThemePreference.LIGHT,
        state = RestTimerState.Running(remaining = 83.seconds, total = 120.seconds),
    )
}

@Preview(name = "Rest timer - running, dark", widthDp = 360)
@Composable
fun RestTimerSheetRunningDarkPreview() {
    RestSheetPreview(
        theme = ThemePreference.DARK,
        state = RestTimerState.Running(remaining = 83.seconds, total = 120.seconds),
    )
}

@Preview(name = "Rest timer - paused", widthDp = 360)
@Composable
fun RestTimerSheetPausedPreview() {
    RestSheetPreview(
        theme = ThemePreference.LIGHT,
        state = RestTimerState.Paused(remaining = 83.seconds, total = 120.seconds),
    )
}

@Preview(name = "Rest timer - finished", widthDp = 360)
@Composable
fun RestTimerSheetFinishedPreview() {
    RestSheetPreview(theme = ThemePreference.LIGHT, state = RestTimerState.Finished)
}

@Composable
private fun RestSheetPreview(
    theme: ThemePreference,
    state: RestTimerState,
) {
    TitanTheme(theme = theme) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(top = TitanTheme.spacing.section),
        ) {
            RestTimerSheet(
                state = state,
                onAdjust = {},
                onSkip = {},
                onTogglePause = {},
                nextSet = "80 kg × 5",
            )
        }
    }
}
