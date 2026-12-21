package com.titan.feature.settings.healthconnect

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.ui.preview.NamedStates
import com.titan.core.ui.theme.TitanTheme

/** The two calories permissions, which a user who connected before Titan asked for them lacks. */
private val CALORIES_ACCESS = setOf(
    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED,
    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
)

/** The three cardio set figures' permissions, which a user who connected before Titan asked for them lacks. */
private val SET_FIGURE_ACCESS = HealthConnectSetMetric.entries.map { it.writeAccess }.toSet()

internal class HealthConnectPartialGrantStates :
    NamedStates<HealthConnectUiState>(
        "connected before calories" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - CALORIES_ACCESS,
        ),
        "connected before calories were read" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
        ),
        "connected before heart rate was read" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE,
        ),
        "connected before distance, elevation and steps" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - SET_FIGURE_ACCESS,
        ),
        // A cardio set's figures granted without the exercise write: each row says why nothing is shared.
        "cardio figures without workouts" to HealthConnectUiState(
            granted = SET_FIGURE_ACCESS + HealthConnectAccess.READ_EXERCISE,
        ),
    )

@Preview(name = "Health Connect", showBackground = true, heightDp = 1600)
@Composable
fun HealthConnectPartialGrantStatesPreview(
    @PreviewParameter(HealthConnectPartialGrantStates::class) state: HealthConnectUiState,
) {
    TitanTheme {
        HealthConnectScreen(state = state, onEvent = {}, onBack = {}, onManageAccess = {}, onInstall = {})
    }
}

internal class HealthConnectRefusedGrantStates :
    NamedStates<HealthConnectUiState>(
        "calories refused" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - CALORIES_ACCESS,
            caloriesRefused = true,
        ),
        "heart rate refused" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE,
            heartRateRefused = true,
        ),
        "steps refused" to HealthConnectUiState(
            granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_STEPS,
            setFiguresRefused = true,
        ),
    )

@Preview(name = "Health Connect", showBackground = true, heightDp = 1600, uiMode = UI_MODE_NIGHT_YES)
@Composable
fun HealthConnectRefusedGrantStatesPreview(
    @PreviewParameter(HealthConnectRefusedGrantStates::class) state: HealthConnectUiState,
) {
    TitanTheme {
        HealthConnectScreen(state = state, onEvent = {}, onBack = {}, onManageAccess = {}, onInstall = {})
    }
}
