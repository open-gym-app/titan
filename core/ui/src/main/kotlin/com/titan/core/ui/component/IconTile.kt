package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/**
 * An icon on a tinted square.
 *
 * @param size the tile's side.
 * @param shape defaults to `shapes.small`, the button-and-card radius.
 */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = ICON_TILE_SIZE,
    tint: Color = MaterialTheme.colorScheme.primary,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    shape: Shape = MaterialTheme.shapes.small,
) {
    Box(
        modifier = modifier.size(size).background(color = container, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size / 2),
        )
    }
}

/** The tile that sits beside a line of text. */
val ICON_TILE_SIZE: Dp = 40.dp

/** The single large mark at the top of a screen. */
val ICON_TILE_HERO_SIZE: Dp = 64.dp

// Previews

@Preview(name = "Icon tile")
@Composable
fun IconTilePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        IconTile(icon = Icons.Outlined.FitnessCenter)
    }
}

@Preview(name = "Icon tile, hero, dark")
@Composable
fun IconTileHeroDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        IconTile(icon = Icons.Outlined.FitnessCenter, size = ICON_TILE_HERO_SIZE)
    }
}
