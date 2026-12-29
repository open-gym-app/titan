package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.titan.core.ui.theme.TitanTheme

/** An eyebrow over a wrapping row of chips. */
@Composable
fun ChipSection(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Eyebrow(text = label)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
            content = content,
        )
    }
}
