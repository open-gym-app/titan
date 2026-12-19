package com.titan.feature.session.newsession.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.newsession.RunningWorkout

/**
 * The workout that is in the way, and the three things that can be done about it.
 *
 * @param isBusy a discard is in flight.
 */
@Composable
fun ResumeSessionDialog(
    workout: RunningWorkout,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
) {
    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                RunningWorkoutBanner(workout)
                HairlineDivider()

                Column(
                    modifier = Modifier.padding(TitanTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.new_session_resume_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = onConfirm,
                        enabled = !isBusy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.new_session_resume_confirm),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Button(
                        onClick = onDiscard,
                        enabled = !isBusy,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.new_session_resume_discard),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.new_session_resume_dismiss),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** The running workout, as a band of its own. */
@Composable
private fun RunningWorkoutBanner(
    workout: RunningWorkout,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val logged = if (workout.loggedSets > 0) {
        pluralStringResource(R.plurals.new_session_resume_sets, workout.loggedSets, workout.loggedSets)
    } else {
        stringResource(R.string.new_session_resume_nothing_logged)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow)
            .padding(TitanTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Eyebrow(text = stringResource(R.string.new_session_resume_eyebrow), color = colors.primary)
        Text(
            text = workout.name?.takeIf { it.isNotBlank() } ?: formatSessionDate(workout.startedAt),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Eyebrow(text = logged, color = colors.onSurfaceVariant)
    }
}

// Previews

@Preview(name = "Workout already running", widthDp = 360)
@Composable
fun ResumeSessionDialogPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ResumeSessionDialog(
            workout = RunningWorkout(sessionId = 1L, name = "Push day", loggedSets = 11),
            onConfirm = {},
            onDiscard = {},
            onDismiss = {},
        )
    }
}

@Preview(name = "Workout already running, dark", widthDp = 360)
@Composable
fun ResumeSessionDialogDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ResumeSessionDialog(
            workout = RunningWorkout(sessionId = 1L, startedAt = 1_755_000_000_000L),
            onConfirm = {},
            onDiscard = {},
            onDismiss = {},
        )
    }
}
