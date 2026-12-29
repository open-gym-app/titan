@file:Suppress("MatchingDeclarationName")

package com.titan.feature.onboarding.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.titan.feature.onboarding.OnboardingRoute
import kotlinx.serialization.Serializable

/** The first-run flow, and where the app opens on a fresh install. */
@Serializable
data object OnboardingDestination

/**
 * @param onFinished onboarding is over and recorded.
 * @param onFinishedIntoImport the same, from the last step's "Import my history": `:app` opens the import from another
 *   app, which lives in `:feature:settings`.
 */
fun NavGraphBuilder.onboardingGraph(
    onFinished: () -> Unit,
    onFinishedIntoImport: () -> Unit,
) {
    composable<OnboardingDestination> {
        OnboardingRoute(onFinished = onFinished, onFinishedIntoImport = onFinishedIntoImport)
    }
}
