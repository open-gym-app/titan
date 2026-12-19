package com.titan.core.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.ui.theme.TitanTheme

/**
 * The section header: `THIS WEEK`, `APPEARANCE`, `RESUME · 00:23:14`.
 *
 * @param color defaults to `onSurfaceVariant`, the quiet role for a heading that must be findable without competing
 *   with the content under it.
 * @param textAlign how it sits in the width it was given.
 * @param maxLines how many lines it may wrap to.
 * @param contentDescription what a screen reader hears in place of the drawn text.
 */
@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    contentDescription: String = text,
) {
    val spoken = contentDescription
    Text(
        text = text.uppercase(LocalLocale.current.platformLocale),
        style = TitanTheme.typography.eyebrow,
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Clip,
        modifier = modifier.semantics { this.contentDescription = spoken },
    )
}
