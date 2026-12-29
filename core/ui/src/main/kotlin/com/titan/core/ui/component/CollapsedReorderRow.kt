package com.titan.core.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.ui.R
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.TitanTheme

/**
 * One item of a list that is being reordered: its place, what it is, and a word about it.
 *
 * @param position where it sits in the order as currently dragged, from 0.
 * @param name what the item is.
 * @param isHeld whether this is the item under the finger.
 * @param meta one short fact, drawn in the numeric role before the badge: how many sets have been logged against it,
 *   what its plan says.
 * @param supersetLabel the `A1`/`A2` marker, or null.
 */
@Composable
fun CollapsedReorderRow(
    position: Int,
    name: String,
    modifier: Modifier = Modifier,
    isHeld: Boolean = false,
    meta: String? = null,
    supersetLabel: String? = null,
) {
    val description = stringResource(R.string.reorder_position, position + 1, name)

    val scale by animateFloatAsState(
        targetValue = if (isHeld) HELD_SCALE else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "held scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (isHeld) 1f else PASSING_ALPHA,
        label = "passing alpha",
    )
    val elevation by animateDpAsState(
        targetValue = if (isHeld) HELD_ELEVATION else 0.dp,
        label = "held elevation",
    )
    val shape = MaterialTheme.shapes.small

    TitanCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                shadowElevation = elevation.toPx()
                this.shape = shape
                clip = false
            }
            .clearAndSetSemantics { contentDescription = description },
        shape = MaterialTheme.shapes.small,
        accented = isHeld,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = TitanTheme.spacing.lg,
                    vertical = TitanTheme.spacing.md,
                ),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DragHandle(
                modifier = Modifier.size(HANDLE_SIZE),
                tint = if (isHeld) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            )
            Text(
                text = formatCount(position + 1),
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (meta != null) {
                Text(
                    text = meta,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (supersetLabel != null) SupersetBadge(label = supersetLabel)
        }
    }
}

/** Matches the glyph size the set rows use. */
private val HANDLE_SIZE: Dp = 18.dp

private const val HELD_SCALE = 1.04f
private val HELD_ELEVATION: Dp = 10.dp

/** How much of itself a row the held one is being dragged past keeps. */
private const val PASSING_ALPHA = 0.72f
