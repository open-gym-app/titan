package com.titan.core.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** Whether the user has asked the system to stop animating. */
val LocalReducedMotion = compositionLocalOf { false }

/** The system's current answer — [TitanTheme]'s default for its `reducedMotion` parameter. */
@Composable
@ReadOnlyComposable
internal fun systemReducedMotion(): Boolean = LocalContext.current.animatorDurationScale() == 0f

/** The scale, or `1f` when it cannot be read. */
private fun Context.animatorDurationScale(): Float =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
