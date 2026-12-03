package com.titan.feature.titan.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.component.TitanDialog
import com.titan.core.ui.component.label
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.petSpeciesLabel
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.R

/**
 * The choice a hatch beside a titan asks for: the two side by side, one kept and one released.
 *
 * It cannot be dismissed. Two titans and one place is a question the tab cannot draw around, and
 * a choice put off would come straight back: it is read from the store, not from this dialog.
 */
@Composable
internal fun KeepDialog(
    choice: TitanTabUiState.KeepChoice,
    onEvent: (TitanTabEvent) -> Unit,
) {
    val current = choice.current.name ?: petSpeciesLabel(choice.current.speciesId)
    val newcomer = choice.newcomer.name ?: petSpeciesLabel(choice.newcomer.speciesId)
    // An unnamed titan and a newcomer of its species read the same, so the buttons name the
    // side instead: two "Keep Iron cub" buttons would leave the user guessing which one goes.
    val sameName = current == newcomer
    TitanDialog(
        onDismissRequest = {},
        confirmButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.Keep(keep = choice.newcomer.petId, release = choice.current.petId)) },
            ) {
                Text(
                    if (sameName) {
                        stringResource(R.string.titan_choice_keep_new)
                    } else {
                        stringResource(R.string.titan_choice_keep, newcomer)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.Keep(keep = choice.current.petId, release = choice.newcomer.petId)) },
            ) {
                Text(
                    if (sameName) {
                        stringResource(R.string.titan_choice_keep_current)
                    } else {
                        stringResource(R.string.titan_choice_keep, current)
                    },
                )
            }
        },
        title = { Text(stringResource(R.string.titan_choice_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                    ChoiceCard(choice.current, current, R.string.titan_choice_current, Modifier.weight(1f))
                    ChoiceCard(choice.newcomer, newcomer, R.string.titan_choice_new, Modifier.weight(1f))
                }
                Text(
                    stringResource(R.string.titan_choice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun ChoiceCard(
    titan: TitanTabUiState.TitanCard,
    name: String,
    tag: Int,
    modifier: Modifier,
) {
    val rarity = PetSpeciesCatalogue.byId(titan.speciesId)?.rarity.label()
    val detail = stringResource(R.string.titan_choice_detail, rarity, titan.level)
    // One node, read as the tag, the name and the band, so each half of the choice is heard whole.
    val tagText = stringResource(tag)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            tagText.uppercase(),
            style = TitanTheme.typography.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TitanSprite(
            activity = TitanActivity.IDLE,
            head = titan.head,
            face = titan.face,
            contentDescription = null,
            still = true,
            modifier = Modifier.fillMaxWidth().height(CHOICE_SPRITE_HEIGHT.dp),
        )
        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ReleaseDialog(
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
) {
    TitanDialog(
        onDismissRequest = { onEvent(TitanTabEvent.CancelRelease) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.ConfirmRelease) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.titan_release_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(TitanTabEvent.CancelRelease) }) {
                Text(stringResource(R.string.titan_release_cancel))
            }
        },
        title = { Text(stringResource(R.string.titan_release_title, name)) },
        text = { Text(stringResource(R.string.titan_release_body, name)) },
    )
}

@Composable
internal fun RenameDialog(
    rename: TitanTabUiState.RenameState,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
) {
    val error = when (rename.refusal) {
        PetNicknameResult.TooLong -> stringResource(R.string.titan_rename_too_long)
        PetNicknameResult.ControlCharacters -> stringResource(R.string.titan_rename_control)
        else -> null
    }
    TitanDialog(
        onDismissRequest = { onEvent(TitanTabEvent.CancelRename) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.SaveRename) },
            ) { Text(stringResource(R.string.titan_rename_save)) }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.CancelRename) },
            ) { Text(stringResource(R.string.titan_rename_cancel)) }
        },
        title = { Text(stringResource(R.string.titan_rename_title, name)) },
        text = {
            OutlinedTextField(
                value = rename.draft,
                onValueChange = { onEvent(TitanTabEvent.EditRename(it)) },
                label = { Text(stringResource(R.string.titan_rename_field)) },
                singleLine = true,
                isError = error != null,
                supportingText = { Text(error ?: stringResource(R.string.titan_rename_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

private const val CHOICE_SPRITE_HEIGHT = 72
