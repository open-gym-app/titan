package com.titan.feature.titan.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.component.TitanDialog
import com.titan.core.ui.component.label
import com.titan.core.ui.component.titan.TitanLook
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.titanName
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.R

/**
 * The light question a hatch beside a titan asks: does the newcomer take over? It joins the
 * roster either way, so nothing is given up — "Later" leaves it waiting, paused, for the roster.
 */
@Composable
internal fun OfferDialog(
    newcomer: TitanTabUiState.TitanCard,
    onEvent: (TitanTabEvent) -> Unit,
) {
    val name = titanName(newcomer.name, newcomer.speciesId, newcomer.form)
    val rarity = PetSpeciesCatalogue.byId(newcomer.speciesId)?.rarity.label()
    TitanDialog(
        onDismissRequest = { onEvent(TitanTabEvent.DismissOffer) },
        confirmButton = {
            TextButton(onClick = { onEvent(TitanTabEvent.MakeActive(newcomer.petId)) }) {
                Text(stringResource(R.string.titan_offer_yes))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(TitanTabEvent.DismissOffer) }) {
                Text(stringResource(R.string.titan_offer_later))
            }
        },
        title = { Text(stringResource(R.string.titan_offer_title, name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                TitanSprite(
                    activity = TitanActivity.IDLE,
                    look = newcomer.look,
                    contentDescription = stringResource(R.string.titan_offer_sprite_description, name, rarity),
                    still = true,
                    modifier = Modifier.fillMaxWidth().height(OFFER_SPRITE_HEIGHT.dp),
                )
                Text(stringResource(R.string.titan_offer_body, name), style = MaterialTheme.typography.bodyMedium)
            }
        },
    )
}

/**
 * The evolution moment: the form the titan has taken, shown once — after the growth that reached
 * it, or for a titan that evolved at launch, the next time the app opens — so a titan never
 * changes silently. From adult on it says the branch its training shaped, and on a steadfast
 * titan, the gold trim's reason.
 *
 * @param nickname the titan's nickname, or null to name it by the form it was.
 * @param from the form the user last saw it as, or null for one this build cannot name: its
 *   species' name stands in.
 * @param form the form it has taken, drawn in the gear [look] wears.
 * @param look the titan as it looks now: its gear and its steadfast trim, which the new form wears.
 */
@Composable
internal fun EvolutionDialog(
    nickname: String?,
    speciesId: String,
    from: PetForm?,
    form: PetForm,
    look: TitanLook,
    onSeen: () -> Unit,
) {
    val was = titanName(nickname, speciesId, from)
    val now = titanName(nickname = null, speciesId = speciesId, form = form)
    val trimmed = look.steadfast && form.stage == PetStage.TITAN
    TitanDialog(
        onDismissRequest = onSeen,
        confirmButton = { TextButton(onClick = onSeen) { Text(stringResource(R.string.titan_evolved_ok)) } },
        title = { Text(stringResource(R.string.titan_evolved_title)) },
        text = {
            BoxWithConstraints {
                // Scrolls in a window too short for it (split screen, large text), so the button stays in reach.
                val room = (maxHeight - EVOLUTION_BUTTON_ROOM.dp).coerceAtLeast(0.dp)
                Column(
                    modifier = Modifier.heightIn(max = room).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
                ) {
                    TitanSprite(
                        activity = TitanActivity.IDLE,
                        look = look.copy(form = form, steadfast = trimmed),
                        contentDescription = now,
                        still = true,
                        modifier = Modifier.fillMaxWidth().height(EVOLUTION_SPRITE_HEIGHT.dp),
                    )
                    Text(
                        stringResource(R.string.titan_evolved_body, was, now),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    form.branch?.let {
                        Text(
                            stringResource(R.string.titan_evolved_branch, it.label()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (trimmed) {
                        Text(
                            stringResource(R.string.titan_evolved_steadfast),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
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

private const val OFFER_SPRITE_HEIGHT = 96
private const val EVOLUTION_SPRITE_HEIGHT = 120

/** What the evolution's text leaves of its dialog for the button under it, and the gap between them. */
private const val EVOLUTION_BUTTON_ROOM = 80
