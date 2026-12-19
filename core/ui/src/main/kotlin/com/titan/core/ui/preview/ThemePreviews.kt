package com.titan.core.ui.preview

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.ui.tooling.preview.Preview

/** A component on a 360dp wide phone, in the light theme and in the dark one. */
@Preview(name = "Light", widthDp = 360)
@Preview(name = "Dark", widthDp = 360, uiMode = UI_MODE_NIGHT_YES)
annotation class ThemePreviews
