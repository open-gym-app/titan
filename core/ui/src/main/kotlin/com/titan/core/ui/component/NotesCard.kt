package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * The user's own remarks on something, read and written in the same place.
 *
 * @param notes what is stored, or null for nothing yet.
 * @param draft what is in the field, or null when the note is not being edited.
 * @param isSaving a write is in flight.
 * @param emptyPrompt the sentence shown in place of a note that has not been written.
 * @param fieldLabel the label on the open field.
 */
@Composable
fun NotesCard(
    notes: String?,
    draft: String?,
    isSaving: Boolean,
    emptyPrompt: String,
    fieldLabel: String,
    onEdit: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        if (draft == null) {
            NotesReadRow(notes = notes, emptyPrompt = emptyPrompt, onEdit = onEdit)
        } else {
            NotesEditor(
                draft = draft,
                fieldLabel = fieldLabel,
                isSaving = isSaving,
                onDraftChange = onDraftChange,
                onSave = onSave,
                onCancel = onCancel,
            )
        }
    }
}

/** The note as written, with a pencil. */
@Composable
private fun NotesReadRow(
    notes: String?,
    emptyPrompt: String,
    onEdit: () -> Unit,
) {
    val hasNote = !notes.isNullOrBlank()
    val action = if (hasNote) {
        stringResource(R.string.notes_edit)
    } else {
        stringResource(R.string.notes_add)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(TitanTheme.spacing.card),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = notes?.takeIf { hasNote } ?: emptyPrompt,
            style = MaterialTheme.typography.bodyMedium,
            color = if (hasNote) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = action,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The field, and the two ways out of it. */
@Composable
private fun NotesEditor(
    draft: String,
    fieldLabel: String,
    isSaving: Boolean,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        modifier = Modifier.padding(TitanTheme.spacing.card),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
            label = { Text(fieldLabel) },
            shape = MaterialTheme.shapes.small,
            enabled = !isSaving,
            maxLines = NOTES_MAX_LINES,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            TextButton(
                onClick = onCancel,
                enabled = !isSaving,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.notes_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Button(
                onClick = onSave,
                enabled = !isSaving,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.notes_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** How many lines the field grows to before it scrolls. */
private const val NOTES_MAX_LINES = 6

// Previews

@Preview(name = "Notes card", widthDp = 360)
@Composable
fun NotesCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        NotesCatalogue()
    }
}

@Preview(name = "Notes card, dark", widthDp = 360)
@Composable
fun NotesCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        NotesCatalogue()
    }
}

@Composable
private fun NotesCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        PreviewNotesCard(
            notes = "Seat on 3. Bar to the nipple line, pause. Left arm lags on the last set.",
            draft = null,
        )
        PreviewNotesCard(notes = null, draft = null)
        PreviewNotesCard(notes = "Seat on 3.", draft = "Seat on 3. Elbows tucked")
    }
}

@Composable
private fun PreviewNotesCard(
    notes: String?,
    draft: String?,
) {
    NotesCard(
        notes = notes,
        draft = draft,
        isSaving = false,
        emptyPrompt = "Add a note about this exercise — a seat setting, a cue, which machine at your gym.",
        fieldLabel = "Note",
        onEdit = {},
        onDraftChange = {},
        onSave = {},
        onCancel = {},
    )
}
