package com.titan.feature.settings.healthconnect.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceInfoRow
import com.titan.core.ui.component.PreferenceRow
import com.titan.feature.settings.R
import com.titan.feature.settings.healthconnect.HealthConnectEvent
import com.titan.feature.settings.healthconnect.HealthConnectUiState

/**
 * The body measurements' half of the Health Connect screen, in the workouts group's shape. Weight
 * and body fat are two switches in Health Connect's dialog, so the line about writing says which
 * of them is shared when only one is, and what to allow for the other.
 *
 * With neither figure allowed either way, that line is where they are asked for — through the
 * rationale and the dialog, as "Connect" does, and after a refusal through Health Connect's
 * settings as well, as the screen's "Connect" group does. A user who connected for workouts alone
 * would otherwise have no way to it on this screen but "Manage access".
 *
 * Its own file because the screen's is at detekt's limit on functions.
 */
@Composable
internal fun HealthConnectBodyGroup(
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.health_connect_group_body)) {
        if (state.lacksBodyAccess) {
            BodyAccessRow(refused = state.bodyRefused, onEvent = onEvent, onManageAccess = onManageAccess)
        } else {
            BodyWriteRow(writable = state.writableBody)
        }
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.health_connect_import),
            supporting = when {
                state.isImportingBody -> stringResource(R.string.health_connect_importing)
                state.canReadBody -> stringResource(R.string.health_connect_body_import_detail)
                else -> stringResource(R.string.health_connect_body_import_blocked_detail)
            },
            enabled = state.canReadBody && !state.isImportingBody,
            onClick = { onEvent(HealthConnectEvent.BodyImportRequested) },
        )
    }
}

/**
 * The body figures asked for from a screen already connected without them: the rationale and the
 * dialog, and after a refusal the way to Health Connect's settings above them.
 *
 * Both after a refusal rather than one in place of the other, for the "Connect" group's reason: an
 * empty answer is also what a dialog the user only backed out of returns, and that dialog will
 * still show.
 */
@Composable
private fun BodyAccessRow(
    refused: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    if (refused) {
        PreferenceRow(
            label = stringResource(R.string.health_connect_body_write_off),
            supporting = stringResource(R.string.health_connect_body_write_off_detail),
            external = true,
            onClick = onManageAccess,
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.health_connect_connect),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    } else {
        PreferenceRow(
            label = stringResource(R.string.health_connect_body_write_off),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    }
}

/** Which of the body figures are shared, and what to allow for the rest. */
@Composable
private fun BodyWriteRow(writable: Set<HealthConnectBodyMetric>) {
    val (label, supporting) = when {
        writable.size == HealthConnectBodyMetric.entries.size ->
            R.string.health_connect_body_write_on to R.string.health_connect_body_write_on_detail

        HealthConnectBodyMetric.WEIGHT in writable ->
            R.string.health_connect_body_write_weight to R.string.health_connect_body_write_weight_detail

        HealthConnectBodyMetric.BODY_FAT in writable ->
            R.string.health_connect_body_write_body_fat to R.string.health_connect_body_write_body_fat_detail

        else -> R.string.health_connect_body_write_off to R.string.health_connect_body_write_off_detail
    }
    PreferenceInfoRow(label = stringResource(label), supporting = stringResource(supporting))
}
