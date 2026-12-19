package com.titan.feature.session.active.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R

/**
 * "End this workout?".
 *
 * @param loggedSets the completed sets that will be saved.
 * @param untouchedExercises exercises in the workout with nothing logged against them.
 * @param canConfirm false while a set write is still in flight.
 */
@Composable
fun FinishSessionDialog(
    loggedSets: Int,
    untouchedExercises: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    canConfirm: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        title = { Text(text = stringResource(R.string.finish_session_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                Text(
                    text = pluralStringResource(R.plurals.finish_session_sets, loggedSets, loggedSets),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (untouchedExercises > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.finish_session_untouched,
                            untouchedExercises,
                            untouchedExercises,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = canConfirm) {
                Text(text = stringResource(R.string.finish_session_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.finish_session_cancel))
            }
        },
    )
}

// Previews

@Preview(name = "Finish - exercises still to go", widthDp = 360)
@Composable
fun FinishSessionDialogPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        FinishSessionDialog(loggedSets = 11, untouchedExercises = 2, onConfirm = {}, onDismiss = {})
    }
}

@Preview(name = "Finish - everything logged, dark", widthDp = 360)
@Composable
fun FinishSessionDialogCompleteDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        FinishSessionDialog(loggedSets = 18, untouchedExercises = 0, onConfirm = {}, onDismiss = {})
    }
}
