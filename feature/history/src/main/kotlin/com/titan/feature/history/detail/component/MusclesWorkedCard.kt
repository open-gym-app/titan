package com.titan.feature.history.detail.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.BodyDiagram
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.displayName
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R

/** The figures with the worked muscles lit up, and the same answer in words beside them. */
@Composable
internal fun MusclesWorkedCard(
    primary: List<MuscleGroup>,
    secondary: List<MuscleGroup>,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BodyDiagram(
                primary = primary,
                secondary = secondary,
                height = DIAGRAM_HEIGHT,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
            ) {
                MuscleLine(
                    badge = stringResource(R.string.detail_muscles_primary),
                    tone = BadgeTone.ACCENT,
                    muscles = primary,
                )
                MuscleLine(
                    badge = stringResource(R.string.detail_muscles_secondary),
                    tone = BadgeTone.NEUTRAL,
                    muscles = secondary,
                )
            }
        }
    }
}

/** `PRIMARY` over `Chest`, or nothing. */
@Composable
private fun MuscleLine(
    badge: String,
    tone: BadgeTone,
    muscles: List<MuscleGroup>,
) {
    if (muscles.isEmpty()) return

    val separator = stringResource(R.string.detail_muscle_separator)
    val names = muscles.map { it.displayName() }.joinToString(separator)
    val spoken = stringResource(R.string.detail_muscles_description, badge, names)

    Column(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        horizontalAlignment = Alignment.Start,
    ) {
        TitanBadge(text = badge, tone = tone)
        Text(
            text = names,
            style = MaterialTheme.typography.bodyMedium,
            color = if (tone == BadgeTone.ACCENT) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** Shorter than `BodyDiagramDefaults.HEIGHT`, which is sized for a figure standing alone. */
private val DIAGRAM_HEIGHT = 130.dp

// Previews

private fun previewMuscle(name: String) = MuscleGroup(id = name.hashCode().toLong(), name = name)

@Preview(name = "Muscles worked", widthDp = 360)
@Composable
fun MusclesWorkedCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MusclesWorkedCatalogue()
    }
}

@Preview(name = "Muscles worked, dark", widthDp = 360)
@Composable
fun MusclesWorkedCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        MusclesWorkedCatalogue()
    }
}

@Composable
private fun MusclesWorkedCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        MusclesWorkedCard(
            primary = listOf(previewMuscle("CHEST")),
            secondary = listOf(previewMuscle("TRICEPS"), previewMuscle("SHOULDERS")),
        )
        MusclesWorkedCard(
            primary = listOf(previewMuscle("BICEPS")),
            secondary = emptyList(),
        )
    }
}
