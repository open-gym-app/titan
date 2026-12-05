package com.titan.feature.session.summary.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.validation.SessionEffortValidator
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R

/**
 * How the workout went, as a whole: a 1–5 star rating, the calories it burned and, when a watch
 * recorded it, its heart rate.
 *
 * ### Two figures, two ways of entering them
 *
 * The rating saves on the tap, the way the set row's RPE menu does: a star *is* the answer, and a
 * save button under five stars would be a second question about a choice already made. Tapping the
 * star that is already the rating clears it, which is the only way back to "not rated" and costs
 * no extra control.
 *
 * Calories are a number somebody types, so they get the note's shape instead — a read row with a
 * pencil, then a field with Cancel and Save — and a half-typed figure is never written.
 *
 * ### Quiet until used
 *
 * A workout nobody rated reads as five outline stars and "Not recorded", which is one row each and
 * the same height as a rated one: the card does not grow or reflow when a figure arrives.
 *
 * ### An estimate says so, and so does a measurement
 *
 * The figure the finish worked out is labelled "Estimate", on the same line as the figure, so a
 * user can tell it from one their watch measured, and the label goes when they type their own. A
 * figure read from Health Connect is labelled with its name instead: it replaced the estimate
 * without the user doing anything, and a number that changed on its own needs to say where it came
 * from. Either label is read out where it is drawn, between the name and the figure, so what is
 * spoken holds what is on screen in its order (WCAG 2.5.3).
 * Nothing else is labelled: a figure typed in, read from a file, or stored before the app kept
 * track of where figures came from is shown as it is.
 *
 * ### Heart rate, only when there is one
 *
 * The average and the highest heart rate are read from Health Connect, never typed, so they have
 * no pencil and no empty state: a workout with no heart rate recorded draws neither row, rather
 * than a "Not recorded" that would offer nothing to do about it. The rating and the calories keep
 * theirs because the user can fill them in. Each figure is its own row, named in full, so the
 * two never have to share a line with a label beside them at 360dp; and they carry no "Health
 * Connect" label as a measured calorie figure does, because a heart rate has no other source to be
 * told apart from.
 *
 * @param caloriesLabel what to say beside [calories] about where it came from, or null for nothing.
 * @param caloriesDraft the text being typed, or null when the calories row is not being edited.
 * @param heartRateAvg the average heart rate in beats per minute, or null to draw no row for it.
 * @param heartRateMax the highest heart rate in beats per minute, or null to draw no row for it.
 */
@Composable
fun EffortCard(
    rating: Int?,
    calories: Int?,
    caloriesLabel: CaloriesLabel?,
    caloriesDraft: String?,
    heartRateAvg: Int?,
    heartRateMax: Int?,
    isSaving: Boolean,
    onRate: (Int) -> Unit,
    onEditCalories: () -> Unit,
    onCaloriesDraftChange: (String) -> Unit,
    onSaveCalories: () -> Unit,
    onCancelCalories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        RatingRow(rating = rating, enabled = !isSaving, onRate = onRate)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (caloriesDraft == null) {
            CaloriesReadRow(calories = calories, label = caloriesLabel, onEdit = onEditCalories)
        } else {
            CaloriesEditor(
                draft = caloriesDraft,
                isSaving = isSaving,
                onDraftChange = onCaloriesDraftChange,
                onSave = onSaveCalories,
                onCancel = onCancelCalories,
            )
        }
        heartRateAvg?.let { bpm ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HeartRateRow(name = stringResource(R.string.summary_heart_rate_average), bpm = bpm)
        }
        heartRateMax?.let { bpm ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HeartRateRow(name = stringResource(R.string.summary_heart_rate_max), bpm = bpm)
        }
    }
}

/** Where a calorie figure came from, as far as the card says so beside it. */
enum class CaloriesLabel {

    /** Titan's estimate, labelled so it is not taken for a measurement. */
    ESTIMATE,

    /** Read from another app's records in Health Connect. */
    HEALTH_CONNECT,
}

/** The calories a draft would store: null for an empty field, the figure, or a refusal. */
sealed interface CaloriesInput {
    data object Empty : CaloriesInput

    data class Figure(val kilocalories: Int) : CaloriesInput

    data object Invalid : CaloriesInput

    companion object {

        /**
         * Reads [text] as whole kilocalories. Blank clears the figure; anything that is not a whole
         * number inside [SessionEffortValidator]'s bounds is refused, so the save button can be
         * dead rather than the save silently failing.
         */
        fun of(text: String): CaloriesInput {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return Empty
            val value = trimmed.toIntOrNull() ?: return Invalid
            return if (value in SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX) {
                Figure(
                    value,
                )
            } else {
                Invalid
            }
        }
    }
}

@Composable
private fun RatingRow(
    rating: Int?,
    enabled: Boolean,
    onRate: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.card, vertical = TitanTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.summary_rating),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        for (star in SessionEffortValidator.RATING_MIN..SessionEffortValidator.RATING_MAX) {
            val lit = rating != null && star <= rating
            IconToggleButton(
                checked = star == rating,
                onCheckedChange = { onRate(star) },
                enabled = enabled,
            ) {
                Icon(
                    imageVector = if (lit) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(
                        R.string.summary_rating_star,
                        star,
                        SessionEffortValidator.RATING_MAX,
                    ),
                    tint = if (lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The figure as stored, with a pencil; the whole row is the target, as on the notes card. An
 * estimate, or a figure from Health Connect, carries its label beside the figure and in what is
 * read out.
 */
@Composable
private fun CaloriesReadRow(
    calories: Int?,
    label: CaloriesLabel?,
    onEdit: () -> Unit,
) {
    val value = calories?.let { stringResource(R.string.summary_calories_value, formatCount(it)) }
        ?: stringResource(R.string.summary_calories_empty)
    val name = stringResource(R.string.summary_calories)
    val shown = label.takeIf { calories != null }
    val spoken = when (shown) {
        CaloriesLabel.ESTIMATE -> stringResource(R.string.summary_calories_estimate_description, name, value)

        CaloriesLabel.HEALTH_CONNECT -> stringResource(
            R.string.summary_calories_health_connect_description,
            name,
            value,
        )

        null -> stringResource(R.string.summary_calories_description, name, value)
    }
    val action = stringResource(R.string.summary_calories_edit)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = action, onClick = onEdit)
            .padding(TitanTheme.spacing.card),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (shown != null) {
                Text(
                    text = when (shown) {
                        CaloriesLabel.ESTIMATE -> stringResource(R.string.summary_calories_estimate)
                        CaloriesLabel.HEALTH_CONNECT -> stringResource(R.string.summary_calories_health_connect)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = TitanTheme.typography.numeric,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = action,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** One heart rate figure, read-only: its name and the figure, read out together. */
@Composable
private fun HeartRateRow(
    name: String,
    bpm: Int,
) {
    val value = stringResource(R.string.summary_heart_rate_value, formatCount(bpm))
    val spoken = stringResource(R.string.summary_heart_rate_description, name, value)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(TitanTheme.spacing.card),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CaloriesEditor(
    draft: String,
    isSaving: Boolean,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val input = CaloriesInput.of(draft)

    Column(
        modifier = Modifier.padding(TitanTheme.spacing.card),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
            label = { Text(stringResource(R.string.summary_calories_label)) },
            isError = input == CaloriesInput.Invalid,
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            enabled = !isSaving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            TextButton(onClick = onCancel, enabled = !isSaving, modifier = Modifier.weight(1f)) {
                Text(text = stringResource(R.string.summary_effort_cancel), style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = onSave,
                // Enabled on an empty field, which clears the figure, for the note's reason.
                enabled = !isSaving && input != CaloriesInput.Invalid,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(R.string.summary_effort_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ─── Previews ───────────────────────────────────────────────────────────────────────────

@Preview(name = "Effort card", widthDp = 360, heightDp = 960)
@Composable
fun EffortCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        EffortCatalogue()
    }
}

@Preview(name = "Effort card, dark", widthDp = 360, heightDp = 960)
@Composable
fun EffortCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        EffortCatalogue()
    }
}

@Composable
private fun EffortCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        PreviewEffortCard(rating = 4, calories = 520, draft = null, label = CaloriesLabel.ESTIMATE)
        PreviewEffortCard(rating = 5, calories = 610, draft = null)
        PreviewEffortCard(
            rating = 3,
            calories = 548,
            draft = null,
            label = CaloriesLabel.HEALTH_CONNECT,
            heartRateAvg = 142,
            heartRateMax = 171,
        )
        PreviewEffortCard(rating = null, calories = null, draft = null)
        PreviewEffortCard(rating = 2, calories = 520, draft = "61O")
    }
}

@Composable
private fun PreviewEffortCard(
    rating: Int?,
    calories: Int?,
    draft: String?,
    label: CaloriesLabel? = null,
    heartRateAvg: Int? = null,
    heartRateMax: Int? = null,
) {
    EffortCard(
        rating = rating,
        calories = calories,
        caloriesLabel = label,
        caloriesDraft = draft,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        isSaving = false,
        onRate = {},
        onEditCalories = {},
        onCaloriesDraftChange = {},
        onSaveCalories = {},
        onCancelCalories = {},
    )
}
