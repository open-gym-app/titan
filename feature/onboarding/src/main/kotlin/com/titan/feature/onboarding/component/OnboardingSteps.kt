package com.titan.feature.onboarding.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.ICON_TILE_HERO_SIZE
import com.titan.core.ui.component.IconTile
import com.titan.core.ui.component.SelectableOption
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.detail
import com.titan.core.ui.component.icon
import com.titan.core.ui.component.label
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.onboarding.R

/**
 * A step's opening: an optional mark, the question, and one line of context under it.
 *
 * @param mark the picture over the title, on the two steps that are announcing something.
 * @param centred whether the block is centred.
 */
@Composable
private fun StepHeading(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    mark: ImageVector? = null,
    markShape: Shape? = null,
    centred: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        if (mark != null) {
            IconTile(
                icon = mark,
                size = ICON_TILE_HERO_SIZE,
                shape = markShape ?: MaterialTheme.shapes.medium,
                modifier = Modifier.padding(bottom = TitanTheme.spacing.md),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
        )
    }
}

/** Step one: what this app is. */
@Composable
internal fun WelcomeStep(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(STEP_GAP),
    ) {
        StepHeading(
            title = stringResource(R.string.onboarding_welcome_title),
            body = stringResource(R.string.onboarding_welcome_body),
            mark = Icons.Outlined.FitnessCenter,
            centred = true,
        )

        TitanCard(modifier = Modifier.fillMaxWidth()) {
            HighlightRow(
                icon = Icons.Outlined.Checklist,
                label = stringResource(R.string.onboarding_welcome_logging),
                detail = stringResource(R.string.onboarding_welcome_logging_detail),
            )
            HairlineDivider()
            HighlightRow(
                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                label = stringResource(R.string.onboarding_welcome_progress),
                detail = stringResource(R.string.onboarding_welcome_progress_detail),
            )
            HairlineDivider()
            HighlightRow(
                icon = Icons.Outlined.Lock,
                label = stringResource(R.string.onboarding_welcome_privacy),
                detail = stringResource(R.string.onboarding_welcome_privacy_detail),
            )
        }

        Eyebrow(
            text = stringResource(R.string.onboarding_welcome_length),
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
            maxLines = Int.MAX_VALUE,
        )
    }
}

/** One claim: its mark, what it does, and the line saying how. */
@Composable
private fun HighlightRow(
    icon: ImageVector,
    label: String,
    detail: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(TitanTheme.spacing.card),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        IconTile(icon = icon, container = MaterialTheme.colorScheme.surfaceContainer)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Step two: the training goal. */
@Composable
internal fun GoalStep(
    selected: TrainingGoal,
    onSelect: (TrainingGoal) -> Unit,
    modifier: Modifier = Modifier,
) {
    OptionStep(
        title = stringResource(R.string.onboarding_goal_title),
        body = stringResource(R.string.onboarding_goal_body),
        options = TrainingGoal.entries,
        selected = selected,
        label = { it.label() },
        detail = { it.detail() },
        icon = { it.icon() },
        onSelect = onSelect,
        modifier = modifier,
    )
}

/** Step three: the fitness level. */
@Composable
internal fun LevelStep(
    selected: FitnessLevel,
    onSelect: (FitnessLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    OptionStep(
        title = stringResource(R.string.onboarding_level_title),
        body = stringResource(R.string.onboarding_level_body),
        options = FitnessLevel.entries,
        selected = selected,
        label = { it.label() },
        detail = { it.detail() },
        icon = { it.icon() },
        onSelect = onSelect,
        modifier = modifier,
    )
}

/** Step four: kilograms or pounds. */
@Composable
internal fun UnitsStep(
    selected: UnitSystem,
    onSelect: (UnitSystem) -> Unit,
    modifier: Modifier = Modifier,
) {
    OptionStep(
        title = stringResource(R.string.onboarding_units_title),
        body = stringResource(R.string.onboarding_units_body),
        options = UnitSystem.entries,
        selected = selected,
        label = { it.label() },
        detail = { it.detail() },
        icon = { it.icon() },
        onSelect = onSelect,
        modifier = modifier,
    )
}

/** The shape every question step shares: a heading, then one [SelectableOption] per value. */
@Composable
private fun <T> OptionStep(
    title: String,
    body: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    detail: @Composable (T) -> String,
    icon: (T) -> ImageVector,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(STEP_GAP),
    ) {
        StepHeading(title = title, body = body)

        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            options.forEach { option ->
                SelectableOption(
                    label = label(option),
                    detail = detail(option),
                    icon = icon(option),
                    selected = option == selected,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

/**
 * Step five: the answers, read back.
 *
 * @param importEnabled whether the import button can be pressed: not while the completion flag is being written.
 * @param onImport finish onboarding and open the import from another app.
 */
@Composable
internal fun ReadyStep(
    goal: TrainingGoal,
    level: FitnessLevel,
    unitSystem: UnitSystem,
    importEnabled: Boolean,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(STEP_GAP),
    ) {
        StepHeading(
            title = stringResource(R.string.onboarding_ready_title),
            body = stringResource(R.string.onboarding_ready_body),
            mark = Icons.Outlined.Check,
            markShape = CircleShape,
            centred = true,
        )

        TitanCard(modifier = Modifier.fillMaxWidth()) {
            RecapRow(
                icon = goal.icon(),
                label = stringResource(R.string.onboarding_ready_goal),
                value = goal.label(),
            )
            HairlineDivider()
            RecapRow(
                icon = level.icon(),
                label = stringResource(R.string.onboarding_ready_level),
                value = level.label(),
            )
            HairlineDivider()
            RecapRow(
                icon = unitSystem.icon(),
                label = stringResource(R.string.onboarding_ready_units),
                value = unitSystem.label(),
            )
        }

        Text(
            text = stringResource(R.string.onboarding_ready_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        ImportOffer(enabled = importEnabled, onImport = onImport)
    }
}

/** "Coming from another app?", what an import does, and the button straight to it. */
@Composable
private fun ImportOffer(
    enabled: Boolean,
    onImport: () -> Unit,
) {
    TitanCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            Text(
                text = stringResource(R.string.onboarding_ready_import_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.onboarding_ready_import_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onImport, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.onboarding_ready_import_action))
            }
        }
    }
}

/** One answer, read back: its mark, what was asked, and what was stored. */
@Composable
private fun RecapRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val spoken = stringResource(R.string.onboarding_ready_recap_description, label, value)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(TitanTheme.spacing.card)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        IconTile(icon = icon)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Eyebrow(text = label)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** The gap between two blocks of a step. */
private val STEP_GAP: Dp = 24.dp
