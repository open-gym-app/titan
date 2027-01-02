package com.titan.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.app.ui.DeletionFailedDialog
import com.titan.app.ui.TitanApp
import com.titan.core.ui.theme.TitanTheme
import com.titan.core.ui.theme.isDark
import dagger.hilt.android.AndroidEntryPoint

/** The single activity. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        intent = intent.forNavigation(keepLink = savedInstanceState == null)

        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        splashScreen.setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val hasDeletionFailed by viewModel.hasDeletionFailed.collectAsStateWithLifecycle()

            when (val state = uiState) {
                MainUiState.Loading -> Unit

                is MainUiState.Ready -> TitanTheme(
                    theme = state.preferences.theme,
                    unitSystem = state.preferences.unitSystem,
                ) {
                    SystemBars(isDark = state.preferences.theme.isDark())
                    TitanApp(startsOnOnboarding = state.startsOnOnboarding)
                    if (hasDeletionFailed) DeletionFailedDialog(onDismiss = viewModel::onDeletionFailureSeen)
                }
            }
        }
    }

    /** Hands a link that arrives while the app is running to `TitanNavHost`, cut down like the launch intent. */
    override fun onNewIntent(intent: Intent) {
        val incoming = intent.forNavigation(keepLink = true)
        setIntent(incoming)
        super.onNewIntent(incoming)
    }

    /** Keeps the system bars' icon colour in step with the rendered scheme. */
    @Composable
    private fun SystemBars(isDark: Boolean) {
        DisposableEffect(isDark) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(
                    lightScrim = android.graphics.Color.TRANSPARENT,
                    darkScrim = android.graphics.Color.TRANSPARENT,
                ) { isDark },
                navigationBarStyle = SystemBarStyle.auto(
                    lightScrim = NAVIGATION_BAR_SCRIM_LIGHT,
                    darkScrim = NAVIGATION_BAR_SCRIM_DARK,
                ) { isDark },
            )
            onDispose {}
        }
    }

    private companion object {
        const val NAVIGATION_BAR_SCRIM_LIGHT = 0xE6FFFFFF.toInt()
        const val NAVIGATION_BAR_SCRIM_DARK = 0x801B1B1B.toInt()
    }
}

/**
 * This intent as the navigation graph may read it: its action, and a `titan://` link only where the action is `VIEW`.
 *
 * @param keepLink false drops the link even under `VIEW`: for a recreated activity, whose launch link has been opened
 *   already.
 */
internal fun Intent.forNavigation(keepLink: Boolean): Intent =
    Intent(action, data?.takeIf { keepLink && action == Intent.ACTION_VIEW })
