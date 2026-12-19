package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import com.titan.core.ui.theme.PillShape
import com.titan.core.ui.theme.TitanTheme

/** A small capsule of text against a filled ground: `PR`, `SOON`, `DROP SET`, `3× WEEK`. */
@Composable
fun TitanBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.NEUTRAL,
) {
    val container: Color = when (tone) {
        BadgeTone.ACCENT -> MaterialTheme.colorScheme.primaryContainer
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerHigh
        BadgeTone.CRITICAL -> MaterialTheme.colorScheme.errorContainer
    }
    val content: Color = when (tone) {
        BadgeTone.ACCENT -> MaterialTheme.colorScheme.onPrimaryContainer
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        BadgeTone.CRITICAL -> MaterialTheme.colorScheme.onErrorContainer
    }

    Text(
        text = text.uppercase(LocalLocale.current.platformLocale),
        style = TitanTheme.typography.eyebrow,
        color = content,
        maxLines = 1,
        modifier = modifier
            .background(color = container, shape = PillShape)
            .padding(horizontal = TitanTheme.spacing.sm, vertical = TitanTheme.spacing.xs),
    )
}
