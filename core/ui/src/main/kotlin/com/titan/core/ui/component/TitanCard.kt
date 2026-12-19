package com.titan.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.titan.core.ui.theme.HAIRLINE_SOFT_ALPHA
import com.titan.core.ui.theme.HAIRLINE_WIDTH

/**
 * A surface a step above the page, bounded by a hairline.
 *
 * @param shape defaults to `shapes.medium`, the radius the wireframes give a surface holding other content.
 * @param accented draws the border in the accent.
 */
@Composable
fun TitanCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    accented: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = HAIRLINE_WIDTH,
            color = if (accented) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        content = { Column(content = content) },
    )
}

/** The separator between two rows inside an [TitanCard]. */
@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = HAIRLINE_WIDTH,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = HAIRLINE_SOFT_ALPHA),
    )
}
