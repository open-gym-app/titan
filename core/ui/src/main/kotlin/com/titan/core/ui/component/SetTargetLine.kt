package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.SuggestionReason
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.ui.R
import com.titan.core.ui.format.formatSet
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme

/**
 * What the next set should be, and why, as one line a lifter can act on.
 *
 * @param target what the engine prescribes.
 * @param onFill put the target's figures into the fields.
 * @param color the ink.
 * @param enabled false leaves the line readable and inert.
 */
@Composable
fun SetTargetLine(
    target: LoadSuggestion,
    onFill: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
) {
    val headline = target.formattedTarget()
    val reason = target.reasonText()
    val spoken = stringResource(R.string.set_target_description, headline, reason)
    val fillAction = stringResource(R.string.set_target_fill_action)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(enabled = enabled, onClickLabel = fillAction, role = Role.Button, onClick = onFill)
            .clearAndSetSemantics { contentDescription = spoken }
            .heightIn(min = MIN_TOUCH_TARGET)
            .padding(horizontal = TitanTheme.spacing.xs, vertical = TitanTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Text(
                text = headline,
                style = TitanTheme.typography.numericSmall,
                color = color,
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
        }
        Icon(
            imageVector = Icons.Outlined.ArrowUpward,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(FILL_GLYPH_SIZE),
        )
    }
}

/** The prescription as a set reads anywhere else: `82.5 kg × 8`, or `9 reps` for a bodyweight movement. */
@Composable
fun LoadSuggestion.formattedFigures(): String =
    // `formatSet` returns a value for every suggestion, which has at least one rep.
    formatSet(weight, reps) ?: reps.toString()

/**
 * The target as its figures: `Target 82.5 kg × 8 · +2.5 kg`, or `Target 9 reps` for a bodyweight movement, or `Target
 * 72 kg × 3 · −8 kg` for a deload.
 */
@Composable
private fun LoadSuggestion.formattedTarget(): String {
    val line = stringResource(R.string.set_target_line, formattedFigures())
    val change = formattedChange() ?: return line
    return stringResource(R.string.set_target_with_change, line, change)
}

/** How far the weight moves, with its sign: `+2.5 kg`, `−8 kg` — or null for no move at all, either. */
@Composable
@ReadOnlyComposable
private fun LoadSuggestion.formattedChange(): String? {
    val change = weightChange?.takeIf { it != 0L } ?: return null
    return if (change > 0) {
        stringResource(R.string.set_target_gain, formatWeight(change))
    } else {
        stringResource(R.string.set_target_loss, formatWeight(-change))
    }
}

/** Why the target is what it is, as one line of advice: *"Hit the top of the range last time — add 2.5 kg"*. */
@Composable
@ReadOnlyComposable
fun LoadSuggestion.reasonText(): String =
    when (reason) {
        SuggestionReason.INCREASE ->
            stringResource(R.string.suggestion_reason_increase, formatWeight(checkNotNull(weightChange)))

        SuggestionReason.ADD_REP -> stringResource(R.string.suggestion_reason_add_rep)

        SuggestionReason.REPEAT -> stringResource(R.string.suggestion_reason_repeat)

        SuggestionReason.DELOAD -> {
            val step = weightChange?.takeIf { it < 0L }
            if (step != null) {
                stringResource(R.string.suggestion_reason_deload, formatWeight(-step))
            } else {
                stringResource(R.string.suggestion_reason_deload_bodyweight)
            }
        }
    }

/** The glyph's size: under the 24dp an icon button draws. */
private val FILL_GLYPH_SIZE: Dp = 18.dp

/** Five lines, each wrapped to three or four at 2x, with the card's padding around them. */
private const val LARGE_FONT_PREVIEW_HEIGHT_DP = 900

// Previews

@Preview(name = "Set target - the four reasons", widthDp = 360)
@Composable
fun SetTargetLinePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TargetLines()
    }
}

@Preview(name = "Set target - the four reasons, dark", widthDp = 360)
@Composable
fun SetTargetLineDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TargetLines()
    }
}

@Preview(name = "Set target - twice the font", widthDp = 320, heightDp = LARGE_FONT_PREVIEW_HEIGHT_DP, fontScale = 2f)
@Composable
fun SetTargetLineLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TargetLines()
    }
}

/** One of each reason, on the ground the entry row draws them on. */
@Composable
private fun TargetLines() {
    TitanCard(modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.screen)) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            previewTargets().forEach { target ->
                SetTargetLine(
                    target = target,
                    onFill = {},
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraSmall)
                        .padding(TitanTheme.spacing.xs),
                )
            }
        }
    }
}

/** An increase, an add-rep, a repeat and a deload, off one 80 kg × 6 × 3 bench session. */
private fun previewTargets(): List<LoadSuggestion> {
    val benched = PastPerformance(List(3) { index -> previewTargetSet(index + 1, 80_000_000L, 6) })
    val pressed = PastPerformance(List(3) { index -> previewTargetSet(index + 1, null, 8) })
    return listOf(
        LoadSuggestion(
            weight = 82_500_000L,
            reps = 3,
            reason = SuggestionReason.INCREASE,
            previousWeight = 80_000_000L,
            basis = benched,
        ),
        LoadSuggestion(
            weight = 80_000_000L,
            reps = 7,
            reason = SuggestionReason.ADD_REP,
            previousWeight = 80_000_000L,
            basis = benched,
        ),
        LoadSuggestion(
            weight = 80_000_000L,
            reps = 6,
            reason = SuggestionReason.REPEAT,
            previousWeight = 80_000_000L,
            basis = benched,
        ),
        LoadSuggestion(
            weight = 72_500_000L,
            reps = 3,
            reason = SuggestionReason.DELOAD,
            previousWeight = 80_000_000L,
            basis = benched,
        ),
        LoadSuggestion(
            weight = null,
            reps = 9,
            reason = SuggestionReason.ADD_REP,
            previousWeight = null,
            basis = pressed,
        ),
    )
}

private fun previewTargetSet(
    setNumber: Int,
    weight: Long?,
    reps: Int,
) = WorkoutSet(
    sessionExerciseId = 1,
    setNumber = setNumber,
    reps = reps,
    weight = weight,
    isCompleted = true,
    completedAt = 0,
    createdAt = 0,
    updatedAt = 0,
)
