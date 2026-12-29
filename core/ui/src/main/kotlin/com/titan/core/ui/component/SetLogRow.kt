@file:Suppress("TooManyFunctions")

package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.IconToggleButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.SuggestionReason
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.ui.R
import com.titan.core.ui.format.DistanceUnit
import com.titan.core.ui.format.distanceEntryUnit
import com.titan.core.ui.format.formatRpe
import com.titan.core.ui.format.formatSet
import com.titan.core.ui.format.formatSetCompact
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme

/**
 * The entry row: `1 | 80×5 | [80] [5] | 8 | ✓`.
 *
 * @param setNumber the set's position under its exercise, from 1.
 * @param weight the weight field's contents, in the ambient [LocalUnitSystem]'s unit.
 * @param reps the rep field's contents.
 * @param setType what kind of set this is, drawn in the leading cell in place of the number.
 * @param onSetTypeChange the type picked from that cell's menu, or null for a row whose type cannot be changed.
 * @param rpe the stored RPE (x 10), or null.
 * @param onRpeChange the rating picked from the cell's own menu, or null for a row whose rating cannot be changed.
 * @param previous what was done on this set last time, or null for a row with no history.
 * @param showPrevious false drops the previous column entirely.
 * @param error the reason the row is refused, shown under it and announced on the fields it refused.
 * @param isActive marks the set the user is on.
 * @param enabled false makes the fields read-only without changing what they show.
 * @param canComplete whether the tick can be pressed, which is a narrower question than [enabled]: a row can be
 *   perfectly writable and still not hold a set yet — the dimension its exercise is logged in may not be filled in —
 *   and a tick that is live for a set the write path refuses is the one thing this row must not do.
 * @param target what the next-load engine says this set should be, or null for a row with nothing to suggest.
 * @param onFillTarget put [target]'s figures into the fields.
 * @param exerciseType how the exercise is logged, which decides the two value fields: weight and reps for
 *   [ExerciseType.STRENGTH], distance and time for [ExerciseType.ENDURANCE], time and an added weight for
 *   [ExerciseType.ISOMETRIC].
 * @param duration the time field's contents, `M:SS` or `H:MM:SS`.
 * @param distance the distance field's contents, in [distanceUnit].
 * @param distanceUnit the unit the distance field is typed in: the ambient system's `distanceEntryUnit`, the one the
 *   caller parses with, as [weight] is typed in its weight unit.
 * @param footer drawn under the row, below the target line.
 * @param menuAction one more item for the set-number menu, under the set types.
 * @param onCommit the fields have been left: focus has gone from the row altogether, or the keyboard's DONE was
 *   pressed.
 */
@Composable
fun SetLogRow(
    setNumber: Int,
    weight: String,
    reps: String,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onCompletedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    exerciseType: ExerciseType = ExerciseType.STRENGTH,
    duration: String = "",
    onDurationChange: (String) -> Unit = {},
    distance: String = "",
    onDistanceChange: (String) -> Unit = {},
    distanceUnit: DistanceUnit = LocalUnitSystem.current.distanceEntryUnit,
    setType: SetType = SetType.NORMAL,
    onSetTypeChange: ((SetType) -> Unit)? = null,
    rpe: Int? = null,
    onRpeChange: ((Int?) -> Unit)? = null,
    previous: PreviousSet? = null,
    showPrevious: Boolean = true,
    isCompleted: Boolean = false,
    isActive: Boolean = false,
    error: String? = null,
    enabled: Boolean = true,
    canComplete: Boolean = true,
    target: LoadSuggestion? = null,
    onFillTarget: (() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    onCommit: (() -> Unit)? = null,
    menuAction: SetMenuAction? = null,
) {
    val focusManager = LocalFocusManager.current
    val onDone = onCommit?.let { { focusManager.clearFocus() } }

    SetRowFrame(
        modifier = modifier.commitOnFocusLoss(onCommit),
        isActive = isActive,
        isCompleted = isCompleted,
        error = error,
        footer = if (target == null && footer == null) {
            null
        } else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
                    if (target != null) {
                        SetTargetLine(
                            target = target,
                            onFill = onFillTarget ?: {},
                            color = if (isActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            enabled = enabled && onFillTarget != null,
                        )
                    }
                    footer?.invoke()
                }
            }
        },
    ) {
        SetTypeCell(
            setNumber = setNumber,
            setType = setType,
            onSetTypeChange = onSetTypeChange,
            isActive = isActive,
            enabled = enabled,
            extraAction = menuAction,
        )
        PreviousCell(previous = previous, showPrevious = showPrevious)

        SetValueFields(
            exerciseType = exerciseType,
            setNumber = setNumber,
            values = SetFieldValues(weight = weight, reps = reps, duration = duration, distance = distance),
            onWeightChange = onWeightChange,
            onRepsChange = onRepsChange,
            onDurationChange = onDurationChange,
            onDistanceChange = onDistanceChange,
            distanceUnit = distanceUnit,
            enabled = enabled,
            error = error,
            weightPlaceholder = target?.weight?.let { formatWeightValue(it) },
            repsPlaceholder = target?.reps?.toString(),
            onDone = onDone,
        )

        RpeValueCell(
            setNumber = setNumber,
            rpe = rpe,
            onRpeChange = onRpeChange,
            enabled = enabled,
        )
        CompletionToggle(
            setNumber = setNumber,
            isCompleted = isCompleted,
            onCompletedChange = onCompletedChange,
            enabled = enabled && canComplete,
        )
    }
}

/**
 * A logged set as a read-only row.
 *
 * @param onCompletedChange takes the tick off the set, or puts it back.
 */
@Composable
fun LoggedSetRow(
    setNumber: Int,
    set: WorkoutSet,
    modifier: Modifier = Modifier,
    previous: PreviousSet? = null,
    showPrevious: Boolean = true,
    onCompletedChange: ((Boolean) -> Unit)? = null,
) {
    LoggedSetRow(
        setNumber = setNumber,
        setType = set.setType,
        performed = formatSet(set.weight, set.reps, set.duration, set.distance),
        rpe = set.rpe,
        isCompleted = set.isCompleted,
        previous = previous,
        showPrevious = showPrevious,
        onCompletedChange = onCompletedChange,
        modifier = modifier,
    )
}

/** The same, for a set of a session still in progress. */
@Composable
fun LoggedSetRow(
    setNumber: Int,
    set: ActiveSet,
    modifier: Modifier = Modifier,
    previous: PreviousSet? = null,
    showPrevious: Boolean = true,
    onCompletedChange: ((Boolean) -> Unit)? = null,
) {
    LoggedSetRow(
        setNumber = setNumber,
        setType = set.setType,
        performed = formatSet(set.weight, set.reps, set.duration, set.distance),
        rpe = set.rpe,
        isCompleted = set.isCompleted,
        previous = previous,
        showPrevious = showPrevious,
        onCompletedChange = onCompletedChange,
        modifier = modifier,
    )
}

/**
 * The column labels: `SET`, `PREV`, `KG`, `REPS`, `RPE`.
 *
 * @param showPrevious must match what the rows under it were given.
 * @param exerciseType and [distanceUnit] must match the rows'.
 */
@Composable
fun SetLogHeader(
    modifier: Modifier = Modifier,
    showPrevious: Boolean = true,
    exerciseType: ExerciseType = ExerciseType.STRENGTH,
    distanceUnit: DistanceUnit = LocalUnitSystem.current.distanceEntryUnit,
) {
    val weightUnit = LocalUnitSystem.current.weightSuffix

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { }
            .padding(horizontal = TitanTheme.spacing.xs, vertical = TitanTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(
            text = stringResource(R.string.set_log_column_set),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(end = INDEX_CLEARANCE)
                .width(INDEX_COLUMN_WIDTH),
        )
        if (showPrevious) {
            Eyebrow(
                text = stringResource(R.string.set_log_column_previous),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(PREVIOUS_COLUMN_WIDTH),
            )
        }
        SetValueLabels(exerciseType = exerciseType, weightUnit = weightUnit, distanceUnit = distanceUnit)
        Eyebrow(
            text = stringResource(R.string.set_log_column_rpe),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(end = TOGGLE_CLEARANCE)
                .width(RPE_COLUMN_WIDTH),
        )
        Box(modifier = Modifier.width(TOGGLE_SIZE))
    }
}

// Cells

/** The ground a set row sits on, its padding, and what goes under it: the error, and the [footer] a row may carry. */
@Composable
internal fun SetRowFrame(
    modifier: Modifier,
    isActive: Boolean,
    isCompleted: Boolean,
    error: String?,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val background: Color = when {
        isActive -> MaterialTheme.colorScheme.primaryContainer
        isCompleted -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = PENDING_ROW_ALPHA)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .padding(horizontal = TitanTheme.spacing.xs, vertical = TitanTheme.spacing.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MIN_TOUCH_TARGET - TitanTheme.spacing.sm * 2),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = TitanTheme.spacing.xs),
            )
        }
        if (footer != null) {
            Box(modifier = Modifier.padding(top = TitanTheme.spacing.xs)) {
                footer()
            }
        }
    }
}

/** The leading cell, as a label: the set's number, or the initial of its type. */
@Composable
internal fun SetIndexCell(
    setNumber: Int,
    setType: SetType,
    isActive: Boolean,
) {
    val spoken = stringResource(R.string.set_log_position, setType.label(), setNumber)

    SetMarker(
        setNumber = setNumber,
        setType = setType,
        isActive = isActive,
        modifier = Modifier
            .padding(end = INDEX_CLEARANCE)
            .width(INDEX_COLUMN_WIDTH)
            .clearAndSetSemantics { contentDescription = spoken },
    )
}

/** The leading cell of a row whose type can be changed, or of one whose cannot. */
@Composable
internal fun SetTypeCell(
    setNumber: Int,
    setType: SetType,
    onSetTypeChange: ((SetType) -> Unit)?,
    isActive: Boolean,
    enabled: Boolean,
    extraAction: SetMenuAction? = null,
) {
    if (onSetTypeChange == null) {
        SetIndexCell(setNumber = setNumber, setType = setType, isActive = isActive)
        return
    }

    SetTypePicker(
        setNumber = setNumber,
        selected = setType,
        onSelect = onSetTypeChange,
        isActive = isActive,
        enabled = enabled,
        modifier = Modifier.padding(end = INDEX_CLEARANCE),
        extraAction = extraAction,
    )
}

/** The rating cell of a row that can be rated, or of one that can only be read. */
@Composable
internal fun RpeValueCell(
    setNumber: Int,
    rpe: Int?,
    onRpeChange: ((Int?) -> Unit)?,
    enabled: Boolean,
) {
    if (onRpeChange == null) {
        RpeCell(setNumber = setNumber, rpe = rpe)
        return
    }

    RpePicker(
        setNumber = setNumber,
        rpe = rpe,
        onRpeChange = onRpeChange,
        enabled = enabled,
        modifier = Modifier.padding(end = TOGGLE_CLEARANCE),
    )
}

/** What was done last time, or a dash holding the column open. */
@Composable
internal fun PreviousCell(
    previous: PreviousSet?,
    showPrevious: Boolean,
) {
    if (!showPrevious) return
    val placeholder = stringResource(R.string.set_log_previous_none)
    val compact = previous?.let { formatSetCompact(it.weight, it.reps, it.duration, it.distance) }
    val spoken = previous
        ?.let { formatSet(it.weight, it.reps, it.duration, it.distance) }
        ?.let { stringResource(R.string.set_log_previous_value, it) }

    Text(
        text = compact ?: placeholder,
        style = TitanTheme.typography.numericSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(PREVIOUS_COLUMN_WIDTH)
            .clearAndSetSemantics { if (spoken != null) contentDescription = spoken },
    )
}

/** The RPE as a figure, or a dash for one that was never given. */
@Composable
internal fun RpeCell(
    setNumber: Int,
    rpe: Int?,
) {
    val unset = stringResource(R.string.set_log_rpe_unset)
    val spoken = if (rpe != null) {
        stringResource(R.string.set_log_rpe_value, setNumber, formatRpe(rpe))
    } else {
        stringResource(R.string.set_log_rpe_none, setNumber)
    }

    Text(
        text = rpe?.let(::formatRpe) ?: unset,
        style = TitanTheme.typography.numericSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .padding(end = TOGGLE_CLEARANCE)
            .width(RPE_COLUMN_WIDTH)
            .semantics { contentDescription = spoken },
    )
}

/** The tick. */
@Composable
internal fun CompletionToggle(
    setNumber: Int,
    isCompleted: Boolean,
    onCompletedChange: (Boolean) -> Unit,
    enabled: Boolean,
) {
    val spoken = stringResource(R.string.set_log_completion, setNumber)
    val state = stringResource(if (isCompleted) R.string.set_log_completed else R.string.set_log_not_completed)

    IconToggleButton(
        checked = isCompleted,
        onCheckedChange = onCompletedChange,
        enabled = enabled,
        colors = IconToggleButtonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.outline,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.outlineVariant,
            checkedContainerColor = Color.Transparent,
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier
            .size(TOGGLE_SIZE)
            .semantics {
                contentDescription = spoken
                stateDescription = state
            },
    ) {
        Icon(imageVector = Icons.Filled.Check, contentDescription = null)
    }
}

@Composable
@Suppress("LongParameterList")
private fun LoggedSetRow(
    setNumber: Int,
    setType: SetType,
    performed: String?,
    rpe: Int?,
    isCompleted: Boolean,
    previous: PreviousSet?,
    showPrevious: Boolean,
    onCompletedChange: ((Boolean) -> Unit)?,
    modifier: Modifier,
) {
    val shown = performed ?: stringResource(R.string.set_log_rpe_unset)

    SetRowFrame(
        modifier = modifier,
        isActive = false,
        isCompleted = isCompleted,
        error = null,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SetIndexCell(setNumber = setNumber, setType = setType, isActive = false)
            PreviousCell(previous = previous, showPrevious = showPrevious)
            Text(
                text = shown,
                style = TitanTheme.typography.numeric,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            RpeCell(setNumber = setNumber, rpe = rpe)
        }

        if (onCompletedChange != null) {
            CompletionToggle(
                setNumber = setNumber,
                isCompleted = isCompleted,
                onCompletedChange = onCompletedChange,
                enabled = true,
            )
        } else {
            Box(modifier = Modifier.size(TOGGLE_SIZE), contentAlignment = Alignment.Center) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** Calls [onCommit] when focus leaves the subtree this is applied to, and not before. */
@Composable
private fun Modifier.commitOnFocusLoss(onCommit: (() -> Unit)?): Modifier {
    var wasFocused by remember { mutableStateOf(false) }
    if (onCommit == null) return this

    return onFocusChanged { state ->
        if (wasFocused && !state.hasFocus) onCommit()
        wasFocused = state.hasFocus
    }.focusGroup()
}

/**
 * What was done on one set of one exercise the last time it was performed.
 *
 * @param weight in milligrams, the canonical unit.
 * @param reps how many, or null for a set that recorded none.
 * @param duration in seconds, or null for a set that was not timed.
 * @param distance in centimetres, or null for a set that covered no ground.
 */
@Immutable
data class PreviousSet(
    val weight: Long?,
    val reps: Int?,
    val duration: Long? = null,
    val distance: Long? = null,
)

// The grid

internal val INDEX_COLUMN_WIDTH: Dp = 28.dp
internal val PREVIOUS_COLUMN_WIDTH: Dp = 52.dp
internal val RPE_COLUMN_WIDTH: Dp = 32.dp
internal val TOGGLE_SIZE: Dp = 32.dp

/** Room after the leading cell, on top of the grid's gap. */
internal val INDEX_CLEARANCE: Dp = 6.dp

/** Room between the rating cell and the tick, on top of the grid's gap. */
internal val TOGGLE_CLEARANCE: Dp = 12.dp

/** The two fields' shares of what the fixed columns leave. */
internal const val WEIGHT_COLUMN_WEIGHT = 1.1f
internal const val REPS_COLUMN_WEIGHT = 1f

/**
 * Whether a set table [tableWidth] wide can carry the previous-set column and still give both fields a 48dp tap target
 * — the one answer a table passes to its header and every row as `showPrevious`.
 */
@Composable
fun setTableFitsPrevious(tableWidth: Dp): Boolean {
    val gap = TitanTheme.spacing.xs
    val fixed = TitanTheme.spacing.xs * 2 +
        INDEX_COLUMN_WIDTH + INDEX_CLEARANCE +
        PREVIOUS_COLUMN_WIDTH +
        RPE_COLUMN_WIDTH + TOGGLE_CLEARANCE +
        TOGGLE_SIZE +
        gap * 6
    val fieldsNeeded = MIN_TOUCH_TARGET * ((WEIGHT_COLUMN_WEIGHT + REPS_COLUMN_WEIGHT) / REPS_COLUMN_WEIGHT)
    return tableWidth - fixed >= fieldsNeeded
}

/** How much of the fill tone an unlogged row keeps. */
private const val PENDING_ROW_ALPHA = 0.5f

// Previews

@Preview(name = "Set log - logging a set", widthDp = 360)
@Composable
fun SetLogRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SetLogTable()
    }
}

@Preview(name = "Set log - logging a set, dark", widthDp = 360)
@Composable
fun SetLogRowDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        SetLogTable()
    }
}

@Preview(name = "Set log - a refused set", widthDp = 360)
@Composable
fun SetLogRowInvalidPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TitanCard(modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.screen)) {
            SetLogHeader()
            HairlineDivider()
            SetLogRow(
                setNumber = 4,
                weight = "80",
                reps = "0",
                onWeightChange = {},
                onRepsChange = {},
                onCompletedChange = {},
                onSetTypeChange = {},
                onRpeChange = {},
                previous = PreviousSet(weight = 75_000_000, reps = 6),
                isActive = true,
                error = "reps must be within 1..10,000, was 0",
            )
        }
    }
}

@Preview(name = "Set log - a table being corrected", widthDp = 360)
@Composable
fun SetLogCorrectionPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        CorrectableTable()
    }
}

@Preview(name = "Set log - a table being corrected, dark", widthDp = 360)
@Composable
fun SetLogCorrectionDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        CorrectableTable()
    }
}

@Preview(name = "Set log - a hold", widthDp = 360)
@Composable
fun SetLogHoldPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TimedTable(exerciseType = ExerciseType.ISOMETRIC)
    }
}

@Preview(name = "Set log - a run, dark", widthDp = 360)
@Composable
fun SetLogRunDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TimedTable(exerciseType = ExerciseType.ENDURANCE)
    }
}

/**
 * A timed exercise's table: a logged set, then the row being typed — a hold's time and its added weight, or a run's
 * distance and time — with the stopwatch under a hold's.
 */
@Composable
private fun TimedTable(exerciseType: ExerciseType) {
    val isHold = exerciseType == ExerciseType.ISOMETRIC
    TitanCard(modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.screen)) {
        SetLogHeader(exerciseType = exerciseType)
        HairlineDivider()
        LoggedSetRow(
            setNumber = 1,
            set = if (isHold) {
                ActiveSet(duration = 90, weight = 10_000_000, isCompleted = true, completedAt = 1)
            } else {
                ActiveSet(duration = 1_634, distance = 500_000, rpe = 70, isCompleted = true, completedAt = 1)
            },
            previous = if (isHold) PreviousSet(weight = null, reps = null, duration = 75) else null,
            onCompletedChange = {},
        )
        HairlineDivider()
        SetLogRow(
            setNumber = 2,
            weight = "",
            reps = "",
            onWeightChange = {},
            onRepsChange = {},
            onCompletedChange = {},
            exerciseType = exerciseType,
            duration = if (isHold) "" else "26:50",
            distance = if (isHold) "" else "5",
            onSetTypeChange = {},
            onRpeChange = {},
            previous = if (isHold) PreviousSet(weight = null, reps = null, duration = 80) else null,
            isActive = true,
            canComplete = !isHold,
            footer = if (isHold) {
                { HoldStopwatch(setNumber = 2, elapsed = null, onStart = {}, onStop = {}) }
            } else {
                null
            },
        )
    }
}

/** What an exercise of a running workout looks like: every row live, the next one accented. */
@Composable
private fun CorrectableTable() {
    TitanCard(modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.screen)) {
        SetLogHeader()
        HairlineDivider()
        LiveRow(setNumber = 1, weight = "60", reps = "10", rpe = 60, setType = SetType.WARMUP)
        HairlineDivider()
        LiveRow(setNumber = 2, weight = "72.5", reps = "8", rpe = 75)
        HairlineDivider()
        LiveRow(setNumber = 3, weight = "75", reps = "6", rpe = 85)
        HairlineDivider()
        SetLogRow(
            setNumber = 4,
            weight = "",
            reps = "",
            onWeightChange = {},
            onRepsChange = {},
            onCompletedChange = {},
            onSetTypeChange = {},
            onRpeChange = {},
            previous = PreviousSet(weight = 75_000_000, reps = 6),
            isActive = true,
            target = LoadSuggestion(
                weight = 77_500_000,
                reps = 3,
                reason = SuggestionReason.INCREASE,
                previousWeight = 75_000_000,
                basis = PastPerformance(
                    listOf(
                        WorkoutSet(
                            sessionExerciseId = 1,
                            setNumber = 1,
                            reps = 6,
                            weight = 75_000_000,
                            isCompleted = true,
                            completedAt = 0,
                            createdAt = 0,
                            updatedAt = 0,
                        ),
                    ),
                ),
            ),
            onFillTarget = {},
        )
    }
}

/** One set already logged, still typeable. */
@Composable
private fun LiveRow(
    setNumber: Int,
    weight: String,
    reps: String,
    rpe: Int,
    setType: SetType = SetType.NORMAL,
) {
    SetLogRow(
        setNumber = setNumber,
        weight = weight,
        reps = reps,
        onWeightChange = {},
        onRepsChange = {},
        onCompletedChange = {},
        setType = setType,
        onSetTypeChange = {},
        rpe = rpe,
        onRpeChange = {},
        previous = null,
        isCompleted = true,
        onCommit = {},
    )
}

@Composable
private fun SetLogTable() {
    TitanCard(modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.screen)) {
        SetLogHeader()
        HairlineDivider()
        LoggedSetRow(
            setNumber = 1,
            set = ActiveSet(
                reps = 10,
                weight = 60_000_000,
                rpe = 60,
                setType = SetType.WARMUP,
                isCompleted = true,
                completedAt = 1,
            ),
            previous = PreviousSet(weight = 60_000_000, reps = 10),
            onCompletedChange = {},
        )
        HairlineDivider()
        LoggedSetRow(
            setNumber = 2,
            set = ActiveSet(reps = 8, weight = 70_000_000, rpe = 75, isCompleted = false),
            previous = PreviousSet(weight = 70_000_000, reps = 8),
            onCompletedChange = {},
        )
        HairlineDivider()
        SetLogRow(
            setNumber = 3,
            weight = "80",
            reps = "5",
            onWeightChange = {},
            onRepsChange = {},
            onCompletedChange = {},
            onSetTypeChange = {},
            rpe = 85,
            onRpeChange = {},
            previous = PreviousSet(weight = 75_000_000, reps = 6),
            isActive = true,
        )
        HairlineDivider()
        SetLogRow(
            setNumber = 4,
            weight = "",
            reps = "",
            onWeightChange = {},
            onRepsChange = {},
            onCompletedChange = {},
            setType = SetType.DROP_SET,
            onSetTypeChange = {},
            onRpeChange = {},
            previous = null,
        )
    }
}
