package com.titan.core.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.component.StatChip
import com.titan.core.ui.theme.TitanTheme

/**
 * The `↑ 18%` beside a hero figure: an arrow, a magnitude, and nothing else.
 *
 * @param direction which way it went.
 * @param value the magnitude, already formatted and unsigned: `18%`, `4.5 kg`.
 */
@Composable
fun ChangeChip(
    direction: ChangeDirection,
    value: String,
    modifier: Modifier = Modifier,
) {
    val text = when (direction) {
        ChangeDirection.UP -> stringResource(R.string.chart_change_up, value)
        ChangeDirection.DOWN -> stringResource(R.string.chart_change_down, value)
        ChangeDirection.NONE -> value
    }
    val spoken = when (direction) {
        ChangeDirection.UP -> stringResource(R.string.chart_change_up_description, value)
        ChangeDirection.DOWN -> stringResource(R.string.chart_change_down_description, value)
        ChangeDirection.NONE -> stringResource(R.string.chart_change_none_description, value)
    }

    StatChip(
        value = text,
        modifier = modifier,
        accented = direction == ChangeDirection.UP,
        description = spoken,
    )
}

/** The chip for a [ChartChange]. */
@Composable
fun ChangeChip(
    change: ChartChange,
    modifier: Modifier = Modifier,
) {
    ChangeChip(direction = change.direction, value = change.value, modifier = modifier)
}

/**
 * How far a hero figure moved against the period before it: the arrow, and the magnitude.
 *
 * @param value already formatted and unsigned: `18%`, `1.2 kg`.
 */
@Immutable
data class ChartChange(
    val direction: ChangeDirection,
    val value: String,
)

// Previews

@Preview(name = "Change chip", widthDp = 360)
@Composable
fun ChangeChipPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ChangeChipCatalogue()
    }
}

@Preview(name = "Change chip, dark", widthDp = 360)
@Composable
fun ChangeChipDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ChangeChipCatalogue()
    }
}

@Composable
private fun ChangeChipCatalogue() {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        ChangeChip(direction = ChangeDirection.UP, value = "18%")
        ChangeChip(direction = ChangeDirection.DOWN, value = "4%")
        ChangeChip(direction = ChangeDirection.NONE, value = "0%")
    }
}
