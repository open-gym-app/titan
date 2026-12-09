package com.titan.feature.settings.healthconnect.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceInfoRow
import com.titan.core.ui.component.PreferenceRow
import com.titan.feature.settings.R
import com.titan.feature.settings.healthconnect.HealthConnectEvent
import com.titan.feature.settings.healthconnect.HealthConnectUiState

/**
 * What is shared and what can be brought in, each saying what is missing when its half of the
 * grant is — a user can allow writing and not reading, and the row that cannot work says why
 * rather than disappearing.
 *
 * The calories have two rows of their own, sharing them and reading them back, because each has a
 * switch of its own in Health Connect's dialog. Without one, its row is where it is asked for, as
 * [BodyGroup] asks for the body figures: a user who connected before Titan could share calories, or
 * read them, has no "Connect" to tap. A cardio set's distance, elevation and steps have a row each
 * after the calories shared, and the heart rate one after the calories read, for the same reason,
 * and each asks the same way.
 *
 * With neither half of the workouts allowed, the line about writing asks for them, through the
 * rationale and the dialog, the same way: "Connect" is not drawn once anything is granted, and a
 * user who connected for their weight alone would otherwise have no way to it here but "Manage
 * access".
 */
@Composable
internal fun WorkoutsGroup(
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.health_connect_group_workouts)) {
        ExerciseWriteRow(state = state, onEvent = onEvent)
        if (state.setsSupported && state.canWriteExercise) {
            HairlineDivider()
            SetsRow(shared = state.setsShared, onEvent = onEvent)
        }
        HairlineDivider()
        CaloriesRow(
            canWrite = state.canWriteCalories,
            canWriteExercise = state.canWriteExercise,
            refused = state.caloriesRefused,
            onEvent = onEvent,
            onManageAccess = onManageAccess,
        )
        HealthConnectSetMetric.entries.forEach { metric ->
            HairlineDivider()
            SetFigureRow(
                text = SetFigureText.of(metric),
                canWrite = metric in state.writableSetFigures,
                canWriteExercise = state.canWriteExercise,
                refused = state.setFiguresRefused,
                onEvent = onEvent,
                onManageAccess = onManageAccess,
            )
        }
        // One "Connect" under the cardio figures after a refusal, for CaloriesRow's reason, unless
        // the calories sharing row above, refused too, already ends with one.
        val setFiguresAskAgain = state.setFiguresRefused && state.lacksSetFigureAccess
        if (setFiguresAskAgain && !(state.caloriesRefused && !state.canWriteCalories)) {
            HairlineDivider()
            PreferenceRow(
                label = stringResource(R.string.health_connect_connect),
                supporting = stringResource(R.string.health_connect_connect_detail),
                onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
            )
        }
        HairlineDivider()
        CaloriesReadRow(
            canRead = state.canReadCalories,
            refused = state.caloriesRefused,
            askedAbove = !state.canWriteCalories || setFiguresAskAgain,
            onEvent = onEvent,
            onManageAccess = onManageAccess,
        )
        HairlineDivider()
        HeartRateRow(
            canRead = state.canReadHeartRate,
            refused = state.heartRateRefused,
            askedAbove = (state.caloriesRefused && state.lacksCaloriesAccess) || setFiguresAskAgain,
            onEvent = onEvent,
            onManageAccess = onManageAccess,
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.health_connect_import),
            supporting = when {
                state.isImporting -> stringResource(R.string.health_connect_importing)
                state.canReadExercise -> stringResource(R.string.health_connect_import_detail)
                else -> stringResource(R.string.health_connect_import_blocked_detail)
            },
            enabled = state.canReadExercise && !state.isImporting,
            onClick = { onEvent(HealthConnectEvent.WorkoutsImportRequested) },
        )
    }
}

/**
 * Whether each workout's sets go with it. Its own consent rather than a permission, so the row is
 * where it is given and taken back.
 */
@Composable
private fun SetsRow(
    shared: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
) {
    PreferenceRow(
        label = stringResource(if (shared) R.string.health_connect_sets_on else R.string.health_connect_sets_off),
        supporting = stringResource(
            if (shared) R.string.health_connect_sets_on_detail else R.string.health_connect_sets_off_detail,
        ),
        onClick = {
            onEvent(if (shared) HealthConnectEvent.SetSharingStopped else HealthConnectEvent.SetSharingRequested)
        },
    )
}

/**
 * Whether finished workouts are written: said when they are, asked for when neither half of the
 * workouts is allowed (see [WorkoutsGroup]), and said to be off when only the reading half is.
 */
@Composable
private fun ExerciseWriteRow(
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
) {
    if (state.canWriteExercise) {
        PreferenceInfoRow(
            label = stringResource(R.string.health_connect_write_on),
            supporting = stringResource(R.string.health_connect_write_on_detail),
        )
    } else if (state.lacksExerciseAccess) {
        PreferenceRow(
            label = stringResource(R.string.health_connect_write_off),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    } else {
        PreferenceInfoRow(
            label = stringResource(R.string.health_connect_write_off),
            supporting = stringResource(R.string.health_connect_write_off_detail),
        )
    }
}

/**
 * Whether each workout's calories go with it. Not granted, the row asks — through the rationale and
 * the dialog, and after a refusal the way to Health Connect's settings above it.
 *
 * Both after a refusal rather than one in place of the other, for the "Connect" group's reason: an
 * empty answer is also what a dialog the user only backed out of returns, and that dialog will
 * still show.
 *
 * Granted without the exercise write, the calories are not shared either, since a figure is only
 * ever written with its workout, and the row says so rather than claiming they are.
 */
@Composable
private fun CaloriesRow(
    canWrite: Boolean,
    canWriteExercise: Boolean,
    refused: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    when {
        canWrite && canWriteExercise -> PreferenceInfoRow(
            label = stringResource(R.string.health_connect_calories_on),
            supporting = stringResource(R.string.health_connect_calories_on_detail),
        )

        canWrite -> PreferenceInfoRow(
            label = stringResource(R.string.health_connect_calories_off),
            supporting = stringResource(R.string.health_connect_calories_without_workouts_detail),
        )

        refused -> {
            PreferenceRow(
                label = stringResource(R.string.health_connect_calories_off),
                supporting = stringResource(R.string.health_connect_calories_off_detail),
                external = true,
                onClick = onManageAccess,
            )
            HairlineDivider()
            PreferenceRow(
                label = stringResource(R.string.health_connect_connect),
                supporting = stringResource(R.string.health_connect_connect_detail),
                onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
            )
        }

        else -> PreferenceRow(
            label = stringResource(R.string.health_connect_calories_off),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    }
}

/** The words of one cardio set figure's row, which differ by figure and by nothing else. */
private data class SetFigureText(
    @param:StringRes val on: Int,
    @param:StringRes val onDetail: Int,
    @param:StringRes val off: Int,
    @param:StringRes val offDetail: Int,
) {
    companion object {
        fun of(metric: HealthConnectSetMetric): SetFigureText =
            when (metric) {
                HealthConnectSetMetric.DISTANCE -> SetFigureText(
                    on = R.string.health_connect_distance_on,
                    onDetail = R.string.health_connect_distance_on_detail,
                    off = R.string.health_connect_distance_off,
                    offDetail = R.string.health_connect_distance_off_detail,
                )

                HealthConnectSetMetric.ELEVATION_GAINED -> SetFigureText(
                    on = R.string.health_connect_elevation_on,
                    onDetail = R.string.health_connect_elevation_on_detail,
                    off = R.string.health_connect_elevation_off,
                    offDetail = R.string.health_connect_elevation_off_detail,
                )

                HealthConnectSetMetric.STEPS -> SetFigureText(
                    on = R.string.health_connect_steps_on,
                    onDetail = R.string.health_connect_steps_on_detail,
                    off = R.string.health_connect_steps_off,
                    offDetail = R.string.health_connect_steps_off_detail,
                )
            }
    }
}

/**
 * Whether one figure of each cardio set — its distance, its climb or its steps — goes with its
 * workout, as [CaloriesRow] says for the calories and asks the same way when it is not granted.
 * Granted without the exercise write, the figure is not shared either, since it is only ever
 * written with its workout, and the row says so.
 *
 * After a refusal the row points at Health Connect's settings and leaves the "Connect" that asks
 * again to [WorkoutsGroup], which draws one under the three rather than one per figure: the dialog
 * asks for every figure still missing at once.
 */
@Composable
private fun SetFigureRow(
    text: SetFigureText,
    canWrite: Boolean,
    canWriteExercise: Boolean,
    refused: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    when {
        canWrite && canWriteExercise -> PreferenceInfoRow(
            label = stringResource(text.on),
            supporting = stringResource(text.onDetail),
        )

        canWrite -> PreferenceInfoRow(
            label = stringResource(text.off),
            supporting = stringResource(R.string.health_connect_set_figures_without_workouts_detail),
        )

        refused -> PreferenceRow(
            label = stringResource(text.off),
            supporting = stringResource(text.offDetail),
            external = true,
            onClick = onManageAccess,
        )

        else -> PreferenceRow(
            label = stringResource(text.off),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    }
}

/**
 * Whether a workout's calories are read from the apps that measured them. Not granted, the row asks,
 * as [CaloriesRow] does — through the rationale and the dialog, and after a refusal the way to Health
 * Connect's settings above it.
 *
 * After a refusal the "Connect" stays for [CaloriesRow]'s reason, but only one is drawn: with
 * [askedAbove], the sharing row is missing its permission too, or a cardio figure was refused
 * too, and one already ends above, which asks for everything missing. Otherwise this row is the
 * only one left to ask again.
 */
@Composable
private fun CaloriesReadRow(
    canRead: Boolean,
    refused: Boolean,
    askedAbove: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    when {
        canRead -> PreferenceInfoRow(
            label = stringResource(R.string.health_connect_calories_read_on),
            supporting = stringResource(R.string.health_connect_calories_read_on_detail),
        )

        refused -> {
            PreferenceRow(
                label = stringResource(R.string.health_connect_calories_read_off),
                supporting = stringResource(R.string.health_connect_calories_read_off_detail),
                external = true,
                onClick = onManageAccess,
            )
            if (!askedAbove) {
                HairlineDivider()
                PreferenceRow(
                    label = stringResource(R.string.health_connect_connect),
                    supporting = stringResource(R.string.health_connect_connect_detail),
                    onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
                )
            }
        }

        else -> PreferenceRow(
            label = stringResource(R.string.health_connect_calories_read_off),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    }
}

/**
 * Whether a workout's heart rate is read from what a watch recorded. Not granted, the row asks, as
 * [CaloriesReadRow] does — through the rationale and the dialog, and after a refusal the way to
 * Health Connect's settings above it.
 *
 * After a refusal the "Connect" stays for [CaloriesRow]'s reason, but only one is drawn: with
 * [askedAbove], a calories row or a cardio figure refused too already ends with one, which asks for
 * everything missing at once.
 */
@Composable
private fun HeartRateRow(
    canRead: Boolean,
    refused: Boolean,
    askedAbove: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    when {
        canRead -> PreferenceInfoRow(
            label = stringResource(R.string.health_connect_heart_rate_on),
            supporting = stringResource(R.string.health_connect_heart_rate_on_detail),
        )

        refused -> {
            PreferenceRow(
                label = stringResource(R.string.health_connect_heart_rate_off),
                supporting = stringResource(R.string.health_connect_heart_rate_off_detail),
                external = true,
                onClick = onManageAccess,
            )
            if (!askedAbove) {
                HairlineDivider()
                PreferenceRow(
                    label = stringResource(R.string.health_connect_connect),
                    supporting = stringResource(R.string.health_connect_connect_detail),
                    onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
                )
            }
        }

        else -> PreferenceRow(
            label = stringResource(R.string.health_connect_heart_rate_off),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    }
}
