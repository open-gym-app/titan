package com.titan.feature.progression.stats.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.stats.StatsTimeframe

/** The window selector: `7D · 30D · 90D · 1Y · ALL`, one of them taken. */
@Composable
fun TimeframeSelector(
    selected: StatsTimeframe,
    onSelect: (StatsTimeframe) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.small,
            )
            .padding(TRACK_INSET)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(TRACK_INSET),
    ) {
        StatsTimeframe.entries.forEach { timeframe ->
            TimeframeSegment(
                timeframe = timeframe,
                isSelected = timeframe == selected,
                onSelect = { onSelect(timeframe) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One segment. */
@Composable
private fun TimeframeSegment(
    timeframe: StatsTimeframe,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container: Color = if (isSelected) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        Color.Transparent
    }
    val content: Color = if (isSelected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val spoken = stringResource(timeframe.descriptionRes)

    Box(
        modifier = modifier
            .heightIn(min = SEGMENT_MIN_HEIGHT)
            .clip(MaterialTheme.shapes.extraSmall)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .background(color = container, shape = MaterialTheme.shapes.extraSmall)
            .padding(vertical = TitanTheme.spacing.sm)
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(timeframe.labelRes),
            style = TitanTheme.typography.numericSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = content,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** The gap between the track's edge and the chips inside it, and between two chips. */
private val TRACK_INSET = 3.dp

/** How tall a segment is. */
private val SEGMENT_MIN_HEIGHT: Dp = 48.dp
