package com.titan.feature.settings.healthconnect

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/*
 * The Health Connect screen's previews: each is a screenshot reference and an accessibility check
 * (see docs/ACCESSIBILITY.md). One per state the screen draws — not connected, connected with each
 * grant the user can leave out, refused, not installed — plus the rationale, a dark variant and the
 * twice-the-font capture. Their own file so the screen's file stays about the screen.
 */

/** The two calories permissions, which a user who connected before Titan asked for them lacks. */
private val CALORIES_ACCESS = setOf(
    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED,
    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
)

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

@Preview(name = "Health Connect - connected", showBackground = true, heightDp = 1000)
@Composable
fun HealthConnectConnectedPreview() {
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

@Preview(name = "Health Connect - write only, dark", showBackground = true, heightDp = 1000)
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

@Preview(name = "Health Connect - connected, Android 14", showBackground = true, heightDp = 1000)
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

@Preview(name = "Health Connect - connected before calories", showBackground = true, heightDp = 1000)
@Composable
fun HealthConnectWithoutCaloriesPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - CALORIES_ACCESS,
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - connected before calories were read", showBackground = true, heightDp = 1000)
@Composable
fun HealthConnectWithoutCaloriesReadPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - calories refused, dark", showBackground = true, heightDp = 1000)
@Composable
fun HealthConnectCaloriesRefusedPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - CALORIES_ACCESS,
                caloriesRefused = true,
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - calories without workouts", showBackground = true, heightDp = 1000)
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

@Preview(name = "Health Connect - workouts only", showBackground = true, heightDp = 1000)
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

@Preview(name = "Health Connect - twice the font", showBackground = true, heightDp = 2300, fontScale = 2f)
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

@Preview(name = "Health Connect - rationale", showBackground = true)
@Composable
fun HealthConnectRationalePreview() {
    TitanTheme {
        HealthConnectRationaleDialog(onContinue = {}, onDismiss = {})
    }
}
