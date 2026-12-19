package com.titan.feature.settings.healthconnect

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.ui.preview.NamedStates
import com.titan.core.ui.theme.TitanTheme

internal class HealthConnectUnconnectedStates :
    NamedStates<HealthConnectUiState>(
        "not connected" to HealthConnectUiState(granted = emptySet()),
        "refused" to HealthConnectUiState(granted = emptySet(), refused = true),
        "not installed" to HealthConnectUiState(availability = HealthConnectAvailability.NOT_INSTALLED),
    )

@Preview(name = "Health Connect", showBackground = true)
@Composable
fun HealthConnectUnconnectedStatesPreview(
    @PreviewParameter(HealthConnectUnconnectedStates::class) state: HealthConnectUiState,
) {
    TitanTheme {
        HealthConnectScreen(state = state, onEvent = {}, onBack = {}, onManageAccess = {}, onInstall = {})
    }
}

internal class HealthConnectConnectedStates :
    NamedStates<HealthConnectUiState>(
        "connected" to HealthConnectUiState(granted = HealthConnectAccess.entries.toSet(), setsSupported = true),
        "connected, Android 14" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet(),
            canDisconnect = false,
        ),
        "calories without workouts" to HealthConnectUiState(
            granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED),
        ),
        "workouts only" to HealthConnectUiState(
            granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_EXERCISE),
        ),
        "sharing past workouts" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet(),
            backfill = HealthConnectBackfillRun.Running(done = 75, total = 212, waiting = true),
        ),
    )

@Preview(name = "Health Connect", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectConnectedStatesPreview(
    @PreviewParameter(HealthConnectConnectedStates::class) state: HealthConnectUiState,
) {
    TitanTheme {
        HealthConnectScreen(state = state, onEvent = {}, onBack = {}, onManageAccess = {}, onInstall = {})
    }
}

@Preview(name = "Health Connect - write only, dark", showBackground = true, heightDp = 1600, uiMode = UI_MODE_NIGHT_YES)
@Composable
fun HealthConnectWriteOnlyPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = setOf(HealthConnectAccess.WRITE_EXERCISE, HealthConnectAccess.WRITE_WEIGHT),
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - twice the font", showBackground = true, heightDp = 3900, fontScale = 2f)
@Composable
fun HealthConnectLargeFontPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = HealthConnectAccess.entries.toSet()),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

/** Tall enough for the whole rationale. */
@Preview(name = "Health Connect - rationale", showBackground = true, heightDp = 1500)
@Composable
fun HealthConnectRationalePreview() {
    TitanTheme {
        HealthConnectRationaleDialog(onContinue = {}, onDismiss = {})
    }
}

/** Tall enough for the dialog to hold the file imports' box and its warning without scrolling. */
@Preview(name = "Health Connect - share past workouts dialog", showBackground = true, heightDp = 900)
@Composable
fun HealthConnectBackfillDialogPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet(),
                backfillDialog = HealthConnectBackfillDialog(
                    range = HealthConnectBackfillRange.LAST_YEAR,
                    counts = mapOf(
                        HealthConnectBackfillRange.LAST_30_DAYS to
                            HealthConnectBackfillCount(workouts = 12, workoutsFromFiles = 0, measurements = 4),
                        HealthConnectBackfillRange.LAST_YEAR to
                            HealthConnectBackfillCount(workouts = 140, workoutsFromFiles = 38, measurements = 52),
                        HealthConnectBackfillRange.EVERYTHING to
                            HealthConnectBackfillCount(workouts = 212, workoutsFromFiles = 380, measurements = 75),
                    ),
                ),
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}
