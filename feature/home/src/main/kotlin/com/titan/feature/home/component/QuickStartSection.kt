package com.titan.feature.home.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TemplateRow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.R
import com.titan.core.ui.R as CoreR

/**
 * The ways into a workout.
 *
 * @param templates what the list offers.
 * @param enabled false while a workout is already open.
 * @param isFirstLaunch nothing has ever been logged.
 */
@Composable
fun QuickStartSection(
    templates: List<TemplateSummary>,
    onStartEmptySession: () -> Unit,
    onStartFromTemplates: () -> Unit,
    onStartFromTemplate: (templateId: Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isFirstLaunch: Boolean = false,
) {
    val disabledLabel = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            SectionHeading(text = stringResource(R.string.home_quick_start_heading))

            val note = when {
                !enabled -> R.string.home_quick_start_blocked
                isFirstLaunch -> R.string.home_first_launch
                else -> null
            }
            if (note != null) {
                Text(
                    text = stringResource(note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Button(
                onClick = onStartEmptySession,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Eyebrow(
                    text = stringResource(R.string.home_start_empty),
                    color = if (enabled) MaterialTheme.colorScheme.onPrimary else disabledLabel,
                    maxLines = 2,
                )
            }

            if (templates.isEmpty()) {
                OutlinedButton(
                    onClick = onStartFromTemplates,
                    enabled = enabled,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.home_start_from_template),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else disabledLabel,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        if (templates.isNotEmpty()) {
            TemplateList(
                templates = templates,
                enabled = enabled,
                onStartFromTemplate = onStartFromTemplate,
                onSeeAll = onStartFromTemplates,
            )
        }
    }
}

/** The user's templates as rows in one card, closed by the way to all of them. */
@Composable
private fun TemplateList(
    templates: List<TemplateSummary>,
    enabled: Boolean,
    onStartFromTemplate: (templateId: Long) -> Unit,
    onSeeAll: () -> Unit,
) {
    val startLabel = stringResource(CoreR.string.template_start)

    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        SectionHeading(text = stringResource(R.string.home_templates_heading))

        TitanCard(modifier = Modifier.fillMaxWidth()) {
            templates.forEachIndexed { index, summary ->
                if (index > 0) HairlineDivider()
                TemplateRow(
                    summary = summary,
                    onClick = { onStartFromTemplate(summary.template.id) },
                    onClickLabel = startLabel,
                    enabled = enabled,
                )
            }
            HairlineDivider()
            SeeAllRow(enabled = enabled, onClick = onSeeAll)
        }
    }
}

/**
 * The card's last row, in the accent as the quest card's way to its board is: a link, set apart from the templates
 * above it by colour.
 */
@Composable
private fun SeeAllRow(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = TitanTheme.spacing.card, vertical = TitanTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.home_all_templates),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Material's own, for the labels it does not fade. */
private const val DISABLED_ALPHA = 0.38f
