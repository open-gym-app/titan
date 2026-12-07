package com.titan.feature.settings.healthconnect

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/*
 * The Health Connect screen's previews: each is a screenshot reference and an accessibility check
 * (see docs/ACCESSIBILITY.md). One per state the screen draws — not connected, connected with each
 * grant the user can leave out, refused, not installed — plus the rationale, a dark variant and the
 * twice-the-font capture. Their own file so the screen's file stays about the screen; a grant made
 * before Titan asked for the calories, a cardio set's distance, elevation and steps or the heart
 * rate is in `HealthConnectGrantPreviews.kt`.
 */

@Preview(name = "Health Connect - not connected", showBackground = true)
@Composable
fun HealthConnectNotConnectedPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = emptySet()),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - connected", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectConnectedPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = HealthConnectAccess.entries.toSet(), setsSupported = true),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - write only, dark", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectWriteOnlyPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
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

@Preview(name = "Health Connect - connected, Android 14", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectDisconnectInSettingsPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = HealthConnectAccess.entries.toSet(), canDisconnect = false),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - calories without workouts", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectCaloriesWithoutWorkoutsPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED),
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - workouts only", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectWorkoutsOnlyPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_EXERCISE),
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - refused", showBackground = true)
@Composable
fun HealthConnectRefusedPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = emptySet(), refused = true),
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

@Preview(name = "Health Connect - not installed", showBackground = true)
@Composable
fun HealthConnectNotInstalledPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(availability = HealthConnectAvailability.NOT_INSTALLED),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

/** Tall enough for the whole rationale, so every sentence of the consent is in a screenshot. */
@Preview(name = "Health Connect - rationale", showBackground = true, heightDp = 1500)
@Composable
fun HealthConnectRationalePreview() {
    TitanTheme {
        HealthConnectRationaleDialog(onContinue = {}, onDismiss = {})
    }
}

@Preview(name = "Health Connect - sharing past workouts", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectBackfillRunningPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet(),
                backfill = HealthConnectBackfillRun.Running(done = 75, total = 212, waiting = true),
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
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
