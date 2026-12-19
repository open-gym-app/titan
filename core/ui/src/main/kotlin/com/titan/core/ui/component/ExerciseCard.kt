package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * One exercise as a list row.
 *
 * @param muscleGroups what the exercise works.
 * @param lastPerformed a formatted snippet — `Last Tue · 80 kg × 5` — or null for an exercise that has never been
 *   logged, which draws the "not logged yet" line instead.
 * @param onClick null makes the row inert.
 * @param trailing drawn at the end of the row: a chevron, a badge, a drag handle.
 */
@Composable
fun ExerciseListItem(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    muscleGroups: List<ExerciseMuscleGroupLink> = emptyList(),
    lastPerformed: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    ExerciseRow(
        exercise = exercise,
        muscleGroups = muscleGroups,
        lastPerformed = lastPerformed,
        imageSize = ExerciseImageDefaults.LIST_SIZE,
        nameStyle = MaterialTheme.typography.titleSmall,
        trailing = trailing,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = TitanTheme.spacing.card, vertical = TitanTheme.spacing.lg),
    )
}

/**
 * One exercise as a card, with room underneath for whatever the screen logs against it.
 *
 * @param active draws the card's border in the accent.
 * @param content the slot under the header: the set table on the active session screen, the logged sets on the summary.
 */
@Composable
fun ExerciseCard(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    muscleGroups: List<ExerciseMuscleGroupLink> = emptyList(),
    lastPerformed: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    active: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    TitanCard(
        modifier = modifier.fillMaxWidth(),
        accented = active,
    ) {
        ExerciseRow(
            exercise = exercise,
            muscleGroups = muscleGroups,
            lastPerformed = lastPerformed,
            imageSize = ExerciseImageDefaults.CARD_SIZE,
            nameStyle = MaterialTheme.typography.titleMedium,
            trailing = trailing,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(TitanTheme.spacing.card),
        )
        content()
    }
}

/** The shared body of both. */
@Composable
private fun ExerciseRow(
    exercise: Exercise,
    muscleGroups: List<ExerciseMuscleGroupLink>,
    lastPerformed: String?,
    imageSize: Dp,
    nameStyle: TextStyle,
    trailing: (@Composable () -> Unit)?,
    modifier: Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseImage(exercise = exercise, size = imageSize)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Text(
                text = exercise.name,
                style = nameStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val meta = exerciseMeta(exercise.equipmentType, muscleGroups)
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LastPerformed(lastPerformed)
        }

        if (trailing != null) trailing()
    }
}

/** `Last Tue · 80 kg × 5`, or `Not logged yet`, or nothing. */
@Composable
private fun LastPerformed(lastPerformed: String?) {
    val text = when {
        lastPerformed == null -> stringResource(R.string.exercise_never_performed)
        lastPerformed.isEmpty() -> return
        else -> stringResource(R.string.exercise_last_performed, lastPerformed)
    }
    Text(
        text = text,
        style = TitanTheme.typography.numericSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** `Barbell · Chest, Triceps` — the equipment, then the muscles, primary movers first. */
@Composable
private fun exerciseMeta(
    equipment: EquipmentType?,
    muscleGroups: List<ExerciseMuscleGroupLink>,
): String {
    val separator = stringResource(R.string.exercise_meta_separator)
    val muscleSeparator = stringResource(R.string.body_muscle_separator)
    val ordered = muscleGroups.sortedByDescending { it.isPrimary }
    val muscles = ordered.map { it.muscleGroup.displayName() }.joinToString(muscleSeparator)

    return listOfNotNull(equipment?.labelOrNull(), muscles.ifEmpty { null }).joinToString(separator)
}

// Previews

private fun previewLink(
    name: String,
    primary: Boolean,
) = ExerciseMuscleGroupLink(MuscleGroup(id = name.hashCode().toLong(), name = name), isPrimary = primary)

private val PREVIEW_BENCH = Exercise(
    id = 1,
    name = "Barbell bench press",
    equipmentType = EquipmentType.BARBELL,
)

private val PREVIEW_LINKS = listOf(
    previewLink("TRICEPS", primary = false),
    previewLink("CHEST", primary = true),
    previewLink("SHOULDERS", primary = false),
)

@Preview(name = "Exercise - card and rows", widthDp = 360)
@Composable
fun ExerciseCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseCatalogue()
    }
}

@Preview(name = "Exercise - card and rows, dark", widthDp = 360)
@Composable
fun ExerciseCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ExerciseCatalogue()
    }
}

@Composable
private fun ExerciseCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        ExerciseCard(
            exercise = PREVIEW_BENCH,
            muscleGroups = PREVIEW_LINKS,
            lastPerformed = "Tue · 80 kg × 5",
            active = true,
            trailing = { PrBadge() },
        )
        TitanCard(modifier = Modifier.fillMaxWidth()) {
            ExerciseListItem(
                exercise = PREVIEW_BENCH,
                muscleGroups = PREVIEW_LINKS,
                lastPerformed = "Tue · 80 kg × 5",
                onClick = {},
            )
            HairlineDivider()
            ExerciseListItem(
                exercise = Exercise(id = 2, name = "Cable fly", equipmentType = EquipmentType.CABLE),
                muscleGroups = listOf(previewLink("CHEST", primary = true)),
                onClick = {},
            )
            HairlineDivider()
            ExerciseListItem(
                exercise = Exercise(id = 3, name = "Farmer's carry", equipmentType = EquipmentType.OTHER),
                muscleGroups = listOf(previewLink("FOREARMS", primary = true), previewLink("TRAPS", primary = false)),
                lastPerformed = "",
                trailing = { StatChip(value = "3", label = "sets") },
            )
        }
    }
}
