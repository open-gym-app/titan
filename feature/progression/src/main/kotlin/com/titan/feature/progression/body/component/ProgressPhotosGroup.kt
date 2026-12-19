package com.titan.feature.progression.body.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceRow
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/** The way into the progress photos, as one row on the body screen. */
@Composable
fun ProgressPhotosGroup(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceGroup(
        title = stringResource(R.string.body_photos_heading),
        modifier = modifier,
    ) {
        PreferenceRow(
            label = stringResource(R.string.body_photos_label),
            supporting = stringResource(R.string.body_photos_detail),
            onClick = onOpen,
        )
    }
}

// Previews

@Preview(name = "Progress photos row", showBackground = true, widthDp = 360)
@Composable
fun ProgressPhotosGroupPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ProgressPhotosGroup(onOpen = {})
    }
}
