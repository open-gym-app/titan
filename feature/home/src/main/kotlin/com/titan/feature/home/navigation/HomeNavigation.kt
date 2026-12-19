package com.titan.feature.home.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.titan.feature.home.HomeRoute
import kotlinx.serialization.Serializable

/** The Home tab's graph. */
@Serializable
data object HomeGraphDestination

/** The dashboard. */
@Serializable
data object HomeDestination

/**
 * The Home tab's navigation graph.
 *
 * @param onResumeSession the workout the app is holding open should be picked back up; the id is the session to open.
 * @param onStartEmptySession a workout with nothing planned in it: the user will pick the exercises as they go.
 * @param onStartFromTemplates the user wants to choose a template first.
 * @param onStartFromTemplate a template was chosen already, from the quick-start list.
 * @param onOpenSessions the user tapped the week card and wants the sessions behind the count.
 * @param onOpenRecords the user tapped the recent-PR card and wants every record it is the newest of.
 * @param onOpenStats the user tapped the volume chart and wants the figures behind the shape.
 * @param onOpenQuestLog the quest card was tapped and the user wants the whole board.
 */
fun NavGraphBuilder.homeGraph(
    onResumeSession: (sessionId: Long) -> Unit,
    onStartEmptySession: () -> Unit,
    onStartFromTemplates: () -> Unit,
    onStartFromTemplate: (templateId: Long) -> Unit,
    onOpenSessions: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenQuestLog: () -> Unit,
) {
    navigation<HomeGraphDestination>(startDestination = HomeDestination) {
        composable<HomeDestination> {
            HomeRoute(
                onResumeSession = onResumeSession,
                onStartEmptySession = onStartEmptySession,
                onStartFromTemplates = onStartFromTemplates,
                onStartFromTemplate = onStartFromTemplate,
                onOpenSessions = onOpenSessions,
                onOpenRecords = onOpenRecords,
                onOpenStats = onOpenStats,
                onOpenQuestLog = onOpenQuestLog,
            )
        }
    }
}
