package com.titan.feature.session.active.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatSet
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.active.MobilityCard
import com.titan.feature.session.active.MobilityKind
import com.titan.feature.session.active.MobilityMovement

/**
 * The warm-up above the workout, or the cool-down under it.
 *
 * @param card what to draw, or the caller draws nothing.
 * @param kind which of the two this is: the heading, and whether a ramp-up is possible.
 * @param onExpand fold open or shut.
 * @param onAdd put the suggestion into the workout.
 * @param onDismiss take the card off this workout's screen.
 * @param enabled false leaves the card readable and its actions inert — the workout is paused or on its way out, and
 *   `AddSessionExercisesUseCase` refuses both.
 */
@Composable
internal fun MobilitySuggestionCard(
    card: MobilityCard,
    kind: MobilityKind,
    onExpand: (Boolean) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        FoldHeader(card = card, kind = kind, onExpand = onExpand)

        AnimatedVisibility(visible = card.isExpanded) {
            Column {
                HairlineDivider()
                Column(
                    modifier = Modifier.padding(TitanTheme.spacing.card),
                    verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
                ) {
                    Movements(card = card)
                    if (card.rampUp.isNotEmpty()) RampUp(card = card)
                    if (!card.isAdded) {
                        Actions(card = card, onAdd = onAdd, onDismiss = onDismiss, enabled = enabled)
                    }
                }
            }
        }
    }
}

/** The row that folds the card, and says which card it is and whether it has been taken. */
@Composable
private fun FoldHeader(
    card: MobilityCard,
    kind: MobilityKind,
    onExpand: (Boolean) -> Unit,
) {
    val expanded = stringResource(R.string.active_mobility_expanded)
    val collapsed = stringResource(R.string.active_mobility_collapsed)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.active_mobility_fold),
                role = Role.Button,
                onClick = { onExpand(!card.isExpanded) },
            )
            .semantics { stateDescription = if (card.isExpanded) expanded else collapsed }
            .heightIn(min = MIN_TOUCH_TARGET)
            .padding(horizontal = TitanTheme.spacing.card),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Eyebrow(
            text = stringResource(kind.titleRes()),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (card.isAdded) {
            Text(
                text = stringResource(R.string.active_mobility_added),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            imageVector = if (card.isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The movements themselves, and the line about easy cardio where there is one. */
@Composable
private fun Movements(card: MobilityCard) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
        card.movements.forEach { movement ->
            Text(
                text = movement.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (card.includeGeneralNote) {
            Text(
                text = stringResource(R.string.active_warmup_general_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The ramp-up sets, under the name of the lift they are for. */
@Composable
private fun RampUp(card: MobilityCard) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.active_warmup_ramp_up, card.rampUpExerciseName.orEmpty()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        card.rampUp.forEach { set ->
            val line = formatSet(weightMilligrams = set.weight, reps = set.reps) ?: return@forEach
            Text(
                text = line,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Take it, or send it away. */
@Composable
private fun Actions(
    card: MobilityCard,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    enabled: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onDismiss,
            enabled = enabled && !card.isAdding,
            modifier = Modifier.weight(1f),
        ) {
            ActionLabel(stringResource(R.string.active_mobility_dismiss))
        }
        Button(
            onClick = onAdd,
            enabled = enabled && card.canAdd,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.weight(1f),
        ) {
            ActionLabel(stringResource(R.string.active_mobility_add))
        }
    }
}

/** A button's label, allowed to wrap. */
@Composable
private fun ActionLabel(text: String) {
    Text(text = text, textAlign = TextAlign.Center)
}

/** What the card is called. */
private fun MobilityKind.titleRes(): Int =
    when (this) {
        MobilityKind.WARMUP -> R.string.active_warmup_title
        MobilityKind.COOLDOWN -> R.string.active_cooldown_title
    }

// Previews

@Preview(name = "Warm-up card", showBackground = true, widthDp = 360)
@Composable
fun MobilitySuggestionCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MobilitySuggestionCard(
            card = previewWarmup(),
            kind = MobilityKind.WARMUP,
            onExpand = {},
            onAdd = {},
            onDismiss = {},
        )
    }
}

@Preview(name = "Warm-up card, dark", showBackground = true, widthDp = 360)
@Composable
fun MobilitySuggestionCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        MobilitySuggestionCard(
            card = previewWarmup(),
            kind = MobilityKind.WARMUP,
            onExpand = {},
            onAdd = {},
            onDismiss = {},
        )
    }
}

/** Taken and folded away, which is every card's resting state once the workout has it. */
@Preview(name = "Cool-down card, added", showBackground = true, widthDp = 360)
@Composable
fun MobilitySuggestionCardAddedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MobilitySuggestionCard(
            card = MobilityCard(
                movements = listOf(
                    MobilityMovement(exerciseId = 10L, name = "Standing chest stretch"),
                    MobilityMovement(exerciseId = 11L, name = "Overhead triceps stretch"),
                ),
                isExpanded = false,
                isAdded = true,
            ),
            kind = MobilityKind.COOLDOWN,
            onExpand = {},
            onAdd = {},
            onDismiss = {},
        )
    }
}

/** Every label at twice its size. */
@Preview(name = "Warm-up card - twice the font", showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
fun MobilitySuggestionCardLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MobilitySuggestionCard(
            card = previewWarmup(),
            kind = MobilityKind.WARMUP,
            onExpand = {},
            onAdd = {},
            onDismiss = {},
        )
    }
}

/** A push day's warm-up: two movements, the cardio note, and an 80 kg bench to ramp into. */
private fun previewWarmup(): MobilityCard =
    MobilityCard(
        movements = listOf(
            MobilityMovement(exerciseId = 1L, name = "Arm circles"),
            MobilityMovement(exerciseId = 2L, name = "Band pull-apart"),
            MobilityMovement(exerciseId = 3L, name = "Scapular push-up"),
        ),
        rampUp = listOf(
            PlannedSet(setType = SetType.WARMUP, reps = 5, weight = 40_000_000L),
            PlannedSet(setType = SetType.WARMUP, reps = 3, weight = 60_000_000L),
        ),
        rampUpExerciseName = "Bench press",
        includeGeneralNote = true,
    )
