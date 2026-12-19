package com.titan.feature.progression.exercise.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/**
 * The lifts the user has actually trained, most recent first.
 *
 * @param choices the lifts, in the order the store returned them.
 * @param onSelect a row was tapped.
 * @param contentPadding the screen margin, spent inside the scroll.
 */
@Composable
fun ExerciseChooser(
    choices: List<TrainedExercise>,
    onSelect: (exerciseId: Long) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        item(key = HEADING_KEY) {
            SectionHeading(
                text = stringResource(R.string.exercise_chooser_heading),
                modifier = Modifier.padding(bottom = TitanTheme.spacing.xs),
            )
        }
        items(items = choices, key = { it.exerciseId }) { choice ->
            ChooserRow(choice = choice, onClick = { onSelect(choice.exerciseId) })
        }
    }
}

/** The heading's key. */
private const val HEADING_KEY = "heading"

/** One lift: its name, how much of it there is, and when it was last done. */
@Composable
private fun ChooserRow(
    choice: TrainedExercise,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val caption = stringResource(
        R.string.exercise_chooser_caption,
        pluralStringResource(R.plurals.exercise_chooser_sets, choice.sets, choice.sets),
        formatDayAndMonth(choice.lastPerformedAt),
    )

    TitanCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { }
                .padding(
                    horizontal = TitanTheme.spacing.xl,
                    vertical = TitanTheme.spacing.lg,
                ),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = choice.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = caption,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
