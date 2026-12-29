package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.ui.R
import com.titan.core.ui.format.formatAsEstimate
import com.titan.core.ui.theme.TitanTheme
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * One saved template as every list of them draws it: a mark, the name, what it costs, and what it trains.
 *
 * @param onClick what tapping the row does, or null for a row that is being shown.
 * @param onClickLabel what a screen reader says the tap does, for a caller whose tap does something more specific than
 *   "activate".
 * @param enabled false dims the row and takes the click off it, announcing it as disabled.
 * @param trailing drawn after the category chip: a chevron, an overflow menu, a checkmark.
 */
@Composable
fun TemplateRow(
    summary: TemplateSummary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val category = summary.template.category
    val meta = summary.meta()
    val description = summary.spokenDescription(meta)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, onClickLabel = onClickLabel, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = TitanTheme.spacing.card, vertical = TitanTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TemplateMark(name = summary.template.name)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
            ) {
                Text(
                    text = summary.template.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = meta,
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (category != null) {
                        TitanBadge(text = category.label())
                    }
                }
            }
        }

        if (trailing != null) trailing()
    }
}

/** The square with the template's opening letter in it. */
@Composable
private fun TemplateMark(name: String) {
    Box(
        modifier = Modifier
            .size(MARK_SIZE)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.initialGrapheme(),
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** `8 ex · ~55m`, or just `8 ex` for a template there is nothing to pace. */
@Composable
private fun TemplateSummary.meta(): String {
    val count = pluralStringResource(R.plurals.template_exercise_count, exerciseCount, exerciseCount)

    return if (exerciseCount == 0) {
        count
    } else {
        stringResource(R.string.template_meta, count, estimatedDuration.formatAsEstimate())
    }
}

/** The whole row as one sentence: the name, the figures as they are drawn, the category. */
@Composable
private fun TemplateSummary.spokenDescription(meta: String): String =
    when (val category = template.category) {
        null -> stringResource(R.string.template_description, template.name, meta)

        else -> stringResource(
            R.string.template_description_category,
            template.name,
            meta,
            category.label(),
        )
    }

/** The mark's edge. */
private val MARK_SIZE = 36.dp

/** Material's own figure for disabled content. */
private const val DISABLED_ALPHA = 0.38f

// Previews

@Preview(name = "Template row", widthDp = 360)
@Composable
fun TemplateRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateRowCatalogue()
    }
}

@Preview(name = "Template row, dark", widthDp = 360)
@Composable
fun TemplateRowDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TemplateRowCatalogue()
    }
}

@Composable
private fun TemplateRowCatalogue() {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        TemplateRow(
            previewSummary(
                name = "Push Day · Upper",
                exerciseCount = 8,
                duration = 55.minutes,
                category = TemplateCategory.STRENGTH,
            ),
        )
        HairlineDivider()
        TemplateRow(
            previewSummary(
                name = "Leg Day · Heavy",
                exerciseCount = 6,
                duration = 62.minutes,
                category = TemplateCategory.HYPERTROPHY,
            ),
        )
        HairlineDivider()
        TemplateRow(
            previewSummary(
                name = "HIIT Cardio",
                exerciseCount = 3,
                duration = 28.minutes,
                category = TemplateCategory.ENDURANCE,
            ),
        )
        HairlineDivider()
        TemplateRow(
            previewSummary(
                name = "Saturday morning full body and conditioning",
                exerciseCount = 12,
                duration = 95.minutes,
            ),
        )
        HairlineDivider()
        TemplateRow(
            previewSummary(
                name = "Emptied out",
                exerciseCount = 0,
                duration = Duration.ZERO,
                category = TemplateCategory.MOBILITY,
            ),
        )
    }
}

private fun previewSummary(
    name: String,
    exerciseCount: Int,
    duration: Duration,
    category: TemplateCategory? = null,
) = TemplateSummary(
    template = WorkoutTemplate(id = name.hashCode().toLong(), name = name, category = category),
    exerciseCount = exerciseCount,
    estimatedDuration = duration,
)
