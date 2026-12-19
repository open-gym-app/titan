package com.titan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.LocalUriHandler
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.healthconnect.HealthConnectPrivacyScreen

/** What Titan does with Health Connect data, for Health Connect to open. */
class HealthConnectPrivacyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uriHandler = LocalUriHandler.current
            TitanTheme {
                HealthConnectPrivacyScreen(
                    onBack = ::finish,
                    onOpenPolicy = { url -> runCatching { uriHandler.openUri(url) } },
                )
            }
        }
    }
}
