package com.titan.app

import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint

/**
 * A bare activity that Hilt can inject through, for Compose tests that reach a screen with a `@HiltViewModel` behind
 * it.
 */
@AndroidEntryPoint
class HiltTestActivity : ComponentActivity()
