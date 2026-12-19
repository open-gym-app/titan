package com.titan.core.ui.component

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
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * "Throw this workout away?".
 *
 * @param loggedSets how many sets go with it.
 * @param isDiscarding the delete is in flight.
 */
@Composable
fun DiscardSessionDialog(
    loggedSets: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isDiscarding: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = { if (!isDiscarding) onDismiss() },
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        title = { Text(text = stringResource(R.string.discard_session_title)) },
        text = {
            Text(
                text = if (loggedSets > 0) {
                    pluralStringResource(R.plurals.discard_session_body, loggedSets, loggedSets)
                } else {
                    stringResource(R.string.discard_session_body_empty)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDiscarding) {
                Text(
                    text = stringResource(R.string.discard_session_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDiscarding) {
                Text(text = stringResource(R.string.discard_session_cancel))
            }
        },
    )
}

// Previews

@Preview(name = "Discard - a workout with sets in it", widthDp = 360)
@Composable
fun DiscardSessionDialogPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        DiscardSessionDialog(loggedSets = 11, onConfirm = {}, onDismiss = {})
    }
}

@Preview(name = "Discard - nothing logged, dark", widthDp = 360)
@Composable
fun DiscardSessionDialogEmptyDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        DiscardSessionDialog(loggedSets = 0, onConfirm = {}, onDismiss = {})
    }
}
