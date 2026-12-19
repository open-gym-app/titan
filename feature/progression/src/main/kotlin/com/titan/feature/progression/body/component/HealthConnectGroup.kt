package com.titan.feature.progression.body.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceRow
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/**
 * The Health Connect row: the way from the body screen to the screen that connects Health Connect, says which of weight
 * and body fat is shared, and imports what other apps saved.
 *
 * @param onOpen opens the Health Connect screen.
 */
@Composable
fun HealthConnectGroup(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceGroup(
        title = stringResource(R.string.body_health_connect_heading),
        modifier = modifier,
    ) {
        PreferenceRow(
            label = stringResource(R.string.body_health_connect_label),
            supporting = stringResource(R.string.body_health_connect_detail),
            leading = Icons.Outlined.MonitorHeart,
            onClick = onOpen,
        )
    }
}

// Previews

@Preview(name = "Health Connect", showBackground = true, widthDp = 360)
@Composable
fun HealthConnectGroupPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HealthConnectGroup(onOpen = {})
    }
}

@Preview(name = "Health Connect - dark", showBackground = true, widthDp = 360)
@Composable
fun HealthConnectGroupDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        HealthConnectGroup(onOpen = {})
    }
}
