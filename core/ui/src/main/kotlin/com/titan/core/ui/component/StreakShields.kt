package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/**
 * What is left of a fixed monthly allowance, drawn as one mark per charge. A card that draws the marks next to the
 * sentence that counts them must pass null, or a reader hears the same fact twice.
 *
 * @param remaining how many charges are still in hand.
 * @param allowance how many the period holds.
 * @param contentDescription the whole sentence a screen reader hears in place of the marks, or null where the caller's
 *   own text already says it.
 * @param markSize a mark's size.
 */
@Composable
fun StreakShields(
    remaining: Int,
    allowance: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    markSize: Dp = SHIELD_MARK_SIZE,
) {
    require(allowance > 0) { "an allowance has at least one charge, was $allowance" }

    val held = remaining.coerceIn(0, allowance)

    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription?.let { this.contentDescription = it }
        },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(allowance) { index ->
            val isHeld = index < held
            Icon(
                imageVector = if (isHeld) Icons.Filled.Shield else Icons.Outlined.Shield,
                contentDescription = null,
                tint = if (isHeld) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                modifier = Modifier.size(markSize),
            )
        }
    }
}

/** A mark's drawn size. */
val SHIELD_MARK_SIZE: Dp = 16.dp

// Previews

@Preview(name = "Streak shields", widthDp = 360)
@Composable
fun StreakShieldsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StreakShieldsCatalogue()
    }
}

@Preview(name = "Streak shields, dark", widthDp = 360)
@Composable
fun StreakShieldsDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        StreakShieldsCatalogue()
    }
}

/** Every state an allowance of three can be in, full to empty. */
@Composable
private fun StreakShieldsCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        for (remaining in PREVIEW_ALLOWANCE downTo 0) {
            StreakShields(
                remaining = remaining,
                allowance = PREVIEW_ALLOWANCE,
                contentDescription = "$remaining of $PREVIEW_ALLOWANCE left",
            )
        }
    }
}

private const val PREVIEW_ALLOWANCE = 3
