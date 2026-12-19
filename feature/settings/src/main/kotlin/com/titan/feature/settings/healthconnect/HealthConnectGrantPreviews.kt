package com.titan.feature.settings.healthconnect

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/** The two calories permissions, which a user who connected before Titan asked for them lacks. */
private val CALORIES_ACCESS = setOf(
    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED,
    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
)

/** The three cardio set figures' permissions, which a user who connected before Titan asked for them lacks. */
private val SET_FIGURE_ACCESS = HealthConnectSetMetric.entries.map { it.writeAccess }.toSet()

@Preview(name = "Health Connect - connected before calories", showBackground = true, heightDp = 1600)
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

@Preview(name = "Health Connect - connected before calories were read", showBackground = true, heightDp = 1600)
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

@Preview(name = "Health Connect - calories refused, dark", showBackground = true, heightDp = 1600)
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

@Preview(name = "Health Connect - connected before heart rate was read", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectWithoutHeartRatePreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE,
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - heart rate refused, dark", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectHeartRateRefusedPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE,
                heartRateRefused = true,
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(
    name = "Health Connect - connected before distance, elevation and steps",
    showBackground = true,
    heightDp = 1600,
)
@Composable
fun HealthConnectWithoutSetFiguresPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = HealthConnectAccess.entries.toSet() - SET_FIGURE_ACCESS),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

/** A cardio set's figures granted without the exercise write: each row says why nothing is shared. */
@Preview(name = "Health Connect - cardio figures without workouts", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectSetFiguresWithoutWorkoutsPreview() {
    TitanTheme {
        HealthConnectScreen(
            state = HealthConnectUiState(granted = SET_FIGURE_ACCESS + HealthConnectAccess.READ_EXERCISE),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}

@Preview(name = "Health Connect - steps refused, dark", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectStepsRefusedPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        HealthConnectScreen(
            state = HealthConnectUiState(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_STEPS,
                setFiguresRefused = true,
            ),
            onEvent = {},
            onBack = {},
            onManageAccess = {},
            onInstall = {},
        )
    }
}
