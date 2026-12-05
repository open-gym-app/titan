package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * "Delete this session?", for a finished session — asked by the history's row and by the recap.
 *
 * Shared rather than drawn by each screen, because the two have to say the same thing about
 * what goes and what stays, and a question worded two ways on two screens is two answers.
 *
 * ### What it says
 *
 * What goes with the session — its sets, and the personal records they set, with the records
 * after it worked out again — and what stays: the XP, the achievements and the quests it earned.
 * The second half is the one a lifter needs before deleting a mistaken workout: without it,
 * deleting looks like it costs a level.
 *
 * Then where Health Connect stands, which depends on where the session came from. One Titan
 * logged is deleted there too, if Titan wrote it there — the dialog does not know whether it
 * did, so it says "if". One imported from Health Connect is not touched there: it belongs to the
 * app that recorded it, and the import will not bring it back.
 *
 * ### Why it asks
 *
 * There is no undo — see `DeleteSessionUseCase` for why one does not fit — so the question is
 * asked first, and the confirm is the only `error`-coloured label in the dialog, so it does not
 * read as an ordinary choice between two buttons.
 *
 * @param title what the session is called, as the row or the recap draws it.
 * @param isImported whether the session came from Health Connect, which changes the last line.
 * @param isDeleting the delete is out. Both buttons go inert rather than the dialog closing, so a
 *   failure has somewhere to be reported.
 */
@Composable
fun DeleteSessionDialog(
    title: String,
    isImported: Boolean,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        title = { Text(text = stringResource(R.string.delete_session_title, title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                Text(
                    text = stringResource(R.string.delete_session_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(
                        if (isImported) R.string.delete_session_body_imported else R.string.delete_session_body_health_connect,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                Text(
                    text = stringResource(R.string.delete_session_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(text = stringResource(R.string.delete_session_cancel))
            }
        },
    )
}

// ─── Previews ───────────────────────────────────────────────────────────────────────────

@Preview(name = "Delete session dialog", widthDp = 360)
@Composable
fun DeleteSessionDialogPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        DeleteSessionDialog(title = "Push Day", isImported = false, isDeleting = false, onConfirm = {}, onDismiss = {})
    }
}

@Preview(name = "Delete session dialog - imported, dark", widthDp = 360)
@Composable
fun DeleteSessionDialogImportedDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        DeleteSessionDialog(
            title = "Morning run",
            isImported = true,
            isDeleting = false,
            onConfirm = {},
            onDismiss = {},
        )
    }
}
