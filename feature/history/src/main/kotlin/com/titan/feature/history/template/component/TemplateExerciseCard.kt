package com.titan.feature.history.template.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.component.DragHandle
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PlannedSetHeader
import com.titan.core.ui.component.PlannedSetRow
import com.titan.core.ui.component.SupersetBadge
import com.titan.core.ui.component.SwipeToDelete
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.distanceEntryUnit
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.template.TemplateExerciseRow
import com.titan.feature.history.template.TemplateSetField

/**
 * One exercise of a template: what it is, and every set of it that is planned.
 *
 * @param position where it sits in the plan, from 0.
 * @param onSwap plan a different movement in this slot, keeping its place, its superset and the sets already written
 *   into it.
 * @param isMovable whether holding this card would pick it up.
 * @param unitSystem what the weight and distance columns are captioned and spoken in.
 * @param enabled false makes the whole card read-only.
 */
@Composable
internal fun TemplateExerciseCard(
    row: TemplateExerciseRow,
    position: Int,
    onSetFieldChange: (setKey: Long, TemplateSetField, String) -> Unit,
    onSetTypeChange: (setKey: Long, SetType) -> Unit,
    onSetAdd: () -> Unit,
    onSetRemove: (setKey: Long) -> Unit,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    enabled: Boolean = true,
    isMovable: Boolean = false,
) {
    val name = row.exercise?.name ?: stringResource(R.string.template_exercise_removed)

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(vertical = TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        ) {
            Header(
                name = name,
                position = position,
                supersetLabel = row.supersetLabel,
                onSwap = onSwap,
                onRemove = onRemove,
                enabled = enabled,
                isMovable = isMovable,
            )

            PlanTable(
                row = row,
                name = name,
                unitSystem = unitSystem,
                enabled = enabled,
                onSetFieldChange = onSetFieldChange,
                onSetTypeChange = onSetTypeChange,
                onSetRemove = onSetRemove,
            )

            AddSetButton(
                canAddSet = row.canAddSet,
                enabled = enabled,
                onClick = onSetAdd,
            )
        }
    }
}

/** The exercise's own heading: where it sits, what it is, and the two ways to change it. */
@Composable
private fun Header(
    name: String,
    position: Int,
    supersetLabel: String?,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
    enabled: Boolean,
    isMovable: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.card),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isMovable) {
                    DragHandle(
                        modifier = Modifier.size(HANDLE_SIZE),
                        tint = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Eyebrow(text = stringResource(R.string.template_exercise_position, position + 1))
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = TitanTheme.spacing.xs),
            )
        }
        if (supersetLabel != null) SupersetBadge(label = supersetLabel)
        IconButton(onClick = onSwap, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.SwapHoriz,
                contentDescription = stringResource(R.string.template_swap_exercise, name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.template_remove_exercise, name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The sets, in the order they are performed. */
@Composable
private fun PlanTable(
    row: TemplateExerciseRow,
    name: String,
    unitSystem: UnitSystem,
    enabled: Boolean,
    onSetFieldChange: (setKey: Long, TemplateSetField, String) -> Unit,
    onSetTypeChange: (setKey: Long, SetType) -> Unit,
    onSetRemove: (setKey: Long) -> Unit,
) {
    if (row.sets.isEmpty()) return

    val invalid = stringResource(R.string.template_field_invalid)

    Column(modifier = Modifier.fillMaxWidth()) {
        PlannedSetHeader(
            weightUnit = unitSystem.weightSuffix,
            exerciseType = row.exerciseType,
            distanceUnit = unitSystem.distanceEntryUnit,
        )

        row.sets.forEachIndexed { index, set ->
            HairlineDivider()

            key(set.key) {
                SwipeToDelete(
                    onDelete = { onSetRemove(set.key) },
                    actionLabel = stringResource(R.string.template_remove_set, index + 1, name),
                    enabled = enabled,
                ) {
                    PlannedSetRow(
                        setNumber = index + 1,
                        weight = set.weight,
                        reps = set.reps,
                        onWeightChange = { onSetFieldChange(set.key, TemplateSetField.WEIGHT, it) },
                        onRepsChange = { onSetFieldChange(set.key, TemplateSetField.REPS, it) },
                        exerciseType = row.exerciseType,
                        duration = set.duration,
                        onDurationChange = { onSetFieldChange(set.key, TemplateSetField.DURATION, it) },
                        distance = set.distance,
                        onDistanceChange = { onSetFieldChange(set.key, TemplateSetField.DISTANCE, it) },
                        distanceUnit = unitSystem.distanceEntryUnit,
                        setType = set.setType,
                        onSetTypeChange = { onSetTypeChange(set.key, it) },
                        error = invalid.takeIf { set.errors.isNotEmpty() },
                        enabled = enabled,
                    )
                }
            }
        }
    }
}

/** ADD SET, on its own line under the table. */
@Composable
private fun AddSetButton(
    canAddSet: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled && canAddSet,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.card),
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            modifier = Modifier.size(ADD_ICON_SIZE),
        )
        Text(
            text = stringResource(R.string.template_add_set),
            modifier = Modifier.padding(start = TitanTheme.spacing.xs),
        )
    }
}

/** The size of the one control that is not one of the workout card's own. */
private val ADD_ICON_SIZE: Dp = 18.dp

/** Smaller than the controls it sits opposite. */
private val HANDLE_SIZE: Dp = 14.dp
