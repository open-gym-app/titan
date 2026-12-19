package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.format.formatAsElapsed
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The bar the active workout runs under: its name, its clock, and the pause and finish controls.
 *
 * @param name what the session is called, already resolved.
 * @param elapsed how long the user has been working out, which is wall-clock time less every paused stretch.
 * @param progress how far through the planned exercises the workout is, one entry per exercise in the order they are
 *   performed.
 * @param isPaused whether the session is suspended.
 * @param onPauseToggle pause if running, resume if paused.
 * @param onFinish end the workout and go to the recap.
 * @param onDiscard throw the workout away.
 * @param onNameClick rename the workout.
 * @param onClockClick manages the rest window from the clock: the tap opens the rest sheet over a rest that is going,
 *   and starts one where none is.
 * @param enabled false makes the three controls, the name and the clock inert, for the one situation that needs it: a
 *   workout already on its way out.
 * @param canFinish whether END in particular is live.
 */
@Composable
fun SessionHeaderBar(
    name: String,
    elapsed: Duration,
    modifier: Modifier = Modifier,
    progress: SessionProgress = SessionProgress(),
    isPaused: Boolean = false,
    enabled: Boolean = true,
    canFinish: Boolean = true,
    onPauseToggle: () -> Unit = {},
    onFinish: () -> Unit = {},
    onDiscard: (() -> Unit)? = null,
    onNameClick: (() -> Unit)? = null,
    onClockClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = TitanTheme.spacing.screen, vertical = TitanTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionTitle(
                name = name,
                elapsed = elapsed,
                isPaused = isPaused,
                onNameClick = onNameClick?.takeIf { enabled },
                onClockClick = onClockClick?.takeIf { enabled },
                modifier = Modifier.weight(1f),
            )

            if (onDiscard != null) {
                ChromeButton(
                    onClick = onDiscard,
                    description = stringResource(R.string.session_header_discard),
                    container = colors.surfaceContainerHigh,
                    content = colors.onBackground,
                    enabled = enabled,
                ) {
                    Icon(imageVector = Icons.Filled.Close, contentDescription = null)
                }
            }

            ChromeButton(
                onClick = onPauseToggle,
                description = stringResource(
                    if (isPaused) R.string.session_header_resume else R.string.session_header_pause,
                ),
                container = colors.surfaceContainerHigh,
                content = colors.onBackground,
                enabled = enabled,
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = null,
                )
            }

            ChromeButton(
                onClick = onFinish,
                description = stringResource(R.string.session_header_finish),
                container = colors.primary,
                content = colors.onPrimary,
                enabled = enabled && canFinish,
                width = FINISH_WIDTH,
            ) {
                Eyebrow(
                    text = stringResource(R.string.session_header_finish_label),
                    color = colors.onPrimary,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }

        if (progress.total > 0) {
            SessionProgressRail(progress = progress, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The name over the clock, and — where the caller allows it — the way to rename the workout. Inert, the two stay
 * separate nodes: a name that does nothing has no business merging with a clock a reader may want to find on its own.
 */
@Composable
private fun SessionTitle(
    name: String,
    elapsed: Duration,
    isPaused: Boolean,
    onNameClick: (() -> Unit)?,
    onClockClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val clock = elapsed.formatAsElapsed()
    val spoken = stringResource(
        if (isPaused) R.string.session_elapsed_paused else R.string.session_elapsed,
        clock,
    )
    val rename = stringResource(R.string.session_header_rename)
    val merged = stringResource(R.string.session_header_title, name, spoken)
    val restWindow = stringResource(R.string.session_header_rest_window)

    Column(
        modifier = if (onNameClick != null) {
            modifier
                .clearAndSetSemantics {
                    contentDescription = merged
                    onClick(label = rename) {
                        onNameClick()
                        true
                    }
                    if (onClockClick != null) {
                        customActions = listOf(
                            CustomAccessibilityAction(restWindow) {
                                onClockClick()
                                true
                            },
                        )
                    }
                }
                .clickable(onClick = onNameClick)
        } else {
            modifier
        },
    ) {
        Eyebrow(text = name, color = colors.onSurfaceVariant)
        Text(
            text = clock,
            style = TitanTheme.typography.numericLarge,
            color = colors.onBackground,
            maxLines = 1,
            modifier = if (onClockClick != null) {
                Modifier
                    .clickable(onClickLabel = restWindow, onClick = onClockClick)
                    .heightIn(min = MIN_TOUCH_TARGET)
                    .wrapContentHeight(Alignment.CenterVertically)
            } else {
                Modifier.padding(top = TitanTheme.spacing.xs)
            }.semantics { contentDescription = spoken },
        )
    }
}

/** The workout as a row of slivers: one per exercise, filled for the ones that are behind you. */
@Composable
fun SessionProgressRail(
    progress: SessionProgress,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val description = pluralStringResource(
        R.plurals.session_progress,
        progress.total,
        progress.completed,
        progress.total,
    )

    val upNext = progress.exercises.indexOfFirst { !it }

    Row(
        modifier = modifier
            .height(RAIL_HEIGHT)
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(RAIL_GAP),
    ) {
        progress.exercises.forEachIndexed { index, isDone ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        color = when {
                            isDone -> colors.primary
                            index == upNext -> colors.primary.copy(alpha = CURRENT_ALPHA)
                            else -> colors.surfaceContainerHighest
                        },
                        shape = RoundedCornerShape(RAIL_HEIGHT / 2),
                    ),
            )
        }
    }
}

/**
 * How far through its exercises a workout is: one flag per exercise, in the order they are performed.
 *
 * @param exercises whether each exercise has at least one logged set.
 */
@Immutable
data class SessionProgress(val exercises: List<Boolean> = emptyList()) {

    /** Exercises with something logged against them. */
    val completed: Int get() = exercises.count { it }

    /** Exercises in the session, laid out or added along the way. */
    val total: Int get() = exercises.size

    companion object {

        /** [completed] exercises done out of [total], the first ones first. */
        fun of(
            completed: Int,
            total: Int,
        ): SessionProgress {
            require(completed >= 0) { "completed cannot be negative, was $completed" }
            require(total >= 0) { "total cannot be negative, was $total" }
            require(completed <= total) { "completed ($completed) is past total ($total)" }
            return SessionProgress(List(total) { index -> index < completed })
        }
    }
}

/** A control on the bar: a square of [container] with [content] drawn on it. */
@Composable
private fun ChromeButton(
    onClick: () -> Unit,
    description: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    width: Dp = BUTTON_SIZE,
    body: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(width = width, height = BUTTON_SIZE)
            .semantics { contentDescription = description },
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        color = if (enabled) container else container.copy(alpha = DISABLED_ALPHA),
        contentColor = if (enabled) content else content.copy(alpha = DISABLED_ALPHA),
    ) {
        Box(contentAlignment = Alignment.Center) { body() }
    }
}

private val BUTTON_SIZE: Dp = 36.dp
private val FINISH_WIDTH: Dp = 48.dp
private val RAIL_HEIGHT: Dp = 4.dp
private val RAIL_GAP: Dp = 4.dp

/** How much of the accent the exercise currently underway keeps. */
private const val CURRENT_ALPHA = 0.45f

/** How much of itself a control that cannot be pressed keeps. */
private const val DISABLED_ALPHA = 0.38f

// Previews

@Preview(name = "Session header", widthDp = 360, heightDp = CATALOGUE_HEIGHT_DP)
@Composable
fun SessionHeaderBarPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionHeaderCatalogue()
    }
}

@Preview(name = "Session header, dark", widthDp = 360, heightDp = CATALOGUE_HEIGHT_DP)
@Composable
fun SessionHeaderBarDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        SessionHeaderCatalogue()
    }
}

@Composable
private fun SessionHeaderCatalogue() {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        SessionHeaderBar(
            name = "Push day · Upper",
            elapsed = 23.minutes + 14.seconds,
            progress = SessionProgress.of(completed = 3, total = 8),
        )
        SessionHeaderBar(
            onNameClick = {},
            name = "Empty session",
            elapsed = 1.minutes + 4.seconds,
            progress = SessionProgress.of(completed = 0, total = 3),
            isPaused = true,
            onDiscard = {},
        )
        SessionHeaderBar(
            name = "Pull day",
            elapsed = 12.minutes,
            progress = SessionProgress(listOf(false, true, false, true, false)),
        )
    }
}

/** Three bars. */
private const val CATALOGUE_HEIGHT_DP = 460
