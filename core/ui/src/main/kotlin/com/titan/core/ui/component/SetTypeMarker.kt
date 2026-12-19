package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.SetType
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.TitanTheme

/**
 * What goes in a set row's leading cell: the set's number, or the initial of its type.
 *
 * @param setNumber the set's place in its exercise's table, from 1.
 * @param isActive whether this is the row being worked, which tints the number.
 */
@Composable
internal fun SetMarker(
    setNumber: Int,
    setType: SetType,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    if (setType == SetType.NORMAL) {
        WithCappedFontScale {
            Text(
                text = formatCount(setNumber),
                style = TitanTheme.typography.numeric,
                color = if (isActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = modifier,
            )
        }
        return
    }

    SetTypeChip(setType = setType, modifier = modifier)
}

/** The tinted initial alone, without the number it stands in for. */
@Composable
internal fun SetTypeChip(
    setType: SetType,
    modifier: Modifier = Modifier,
) {
    val glyph = setType.markerOrNull()
    val tone = setType.markerTone()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(MARKER_SIZE)
                .background(tone.container, MaterialTheme.shapes.extraSmall),
            contentAlignment = Alignment.Center,
        ) {
            if (glyph != null) {
                WithCappedFontScale {
                    Text(
                        text = glyph,
                        style = TitanTheme.typography.numeric,
                        color = tone.content,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The ground a set type's initial is drawn on, and the ink that reads on it.
 *
 * @property container the chip's fill.
 * @property content the initial itself.
 */
@Immutable
internal data class SetTypeMarkerTone(
    val container: Color,
    val content: Color,
)

/** Which tint a marked set carries. */
@Composable
@ReadOnlyComposable
internal fun SetType.markerTone(): SetTypeMarkerTone {
    val scheme = MaterialTheme.colorScheme

    return when (this) {
        SetType.NORMAL -> SetTypeMarkerTone(Color.Transparent, scheme.onSurface)

        SetType.WARMUP -> SetTypeMarkerTone(
            container = scheme.surfaceContainerHighest,
            content = scheme.onSurfaceVariant,
        )

        SetType.DROP_SET -> SetTypeMarkerTone(
            container = scheme.secondary,
            content = scheme.onSecondary,
        )

        SetType.FAILURE -> SetTypeMarkerTone(
            container = scheme.errorContainer,
            content = scheme.onErrorContainer,
        )

        SetType.INTERVAL -> SetTypeMarkerTone(
            container = scheme.tertiary,
            content = scheme.onTertiary,
        )
    }
}

/** The chip's side. */
internal val MARKER_SIZE: Dp = 24.dp

/** The largest font scale the number or initial inside the marker follows. */
private const val MARKER_MAX_FONT_SCALE = 1.3f

/** Draws [content] with the font scale held to [MARKER_MAX_FONT_SCALE]. */
@Composable
private fun WithCappedFontScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= MARKER_MAX_FONT_SCALE) {
        content()
        return
    }
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = density.density,
            fontScale = MARKER_MAX_FONT_SCALE,
        ),
        content = content,
    )
}
