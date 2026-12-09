package com.titan.feature.settings.healthconnect

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/*
 * The Health Connect screen's previews of a grant made before Titan asked for everything it asks
 * for now: a user connected before the calories (#357, #362) or the heart rate (#363), and one who
 * refused them when asked. Each is a screenshot reference and an accessibility check (see
 * docs/ACCESSIBILITY.md). Their own file so the screen's stays under detekt's function count as
 * each permission adds its pair.
 */

/** The two calories permissions, which a user who connected before Titan asked for them lacks. */
private val CALORIES_ACCESS = setOf(
    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED,
    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
)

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

@Preview(name = "Health Connect - calories refused, dark", showBackground = true, heightDp = 1100)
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

@Preview(name = "Health Connect - connected before heart rate was read", showBackground = true, heightDp = 1000)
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

@Preview(name = "Health Connect - heart rate refused, dark", showBackground = true, heightDp = 1100)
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
