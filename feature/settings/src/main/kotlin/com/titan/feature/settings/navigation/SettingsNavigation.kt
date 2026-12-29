@file:Suppress("MatchingDeclarationName")

package com.titan.feature.settings.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import com.titan.core.domain.navigation.DeepLinks
import com.titan.feature.settings.SettingsRoute
import com.titan.feature.settings.backup.BackupRoute
import com.titan.feature.settings.healthconnect.HealthConnectRoute
import com.titan.feature.settings.importer.ImportRoute
import com.titan.feature.settings.licences.OpenSourceLicencesRoute
import com.titan.feature.settings.reminder.ReminderRoute
import kotlinx.serialization.Serializable

/** Settings, reached from the gear in the tab scaffold's top app bar. */
@Serializable
data object SettingsDestination

/** Backup and restore, reached from the Data & privacy row of the same name. */
@Serializable
data object BackupDestination

/**
 * The import from another app, reached from the Data & privacy row under backup, from the last onboarding step, and
 * from the import's own notifications (`titan://settings/import`).
 */
@Serializable
data object ImportDestination

/** The workout reminder's schedule, one push above settings. */
@Serializable
data object ReminderDestination

/** The runtime dependency graph and its licences, one push above settings. */
@Serializable
data object OpenSourceLicencesDestination

/** Health Connect, one push above settings, from the Data & privacy row of the same name. */
@Serializable
data object HealthConnectDestination

/**
 * @param appVersion the running build's version name, from `:app`.
 * @param onBack leave the current screen.
 * @param onOpenBackup open [BackupDestination].
 * @param onOpenImport open [ImportDestination].
 * @param onOpenExerciseLibrary open the Library tab, where an import's new custom exercises are reviewed.
 * @param onOpenReminders open [ReminderDestination].
 * @param onOpenLicences open [OpenSourceLicencesDestination].
 * @param onOpenHealthConnect open [HealthConnectDestination].
 */
fun NavGraphBuilder.settingsGraph(
    appVersion: String,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenExerciseLibrary: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenHealthConnect: () -> Unit,
) {
    composable<SettingsDestination> {
        SettingsRoute(
            appVersion = appVersion,
            onBack = onBack,
            onOpenBackup = onOpenBackup,
            onOpenImport = onOpenImport,
            onOpenReminders = onOpenReminders,
            onOpenLicences = onOpenLicences,
            onOpenHealthConnect = onOpenHealthConnect,
        )
    }
    composable<BackupDestination> {
        BackupRoute(appVersion = appVersion, onBack = onBack)
    }
    composable<ImportDestination>(
        deepLinks = listOf(navDeepLink<ImportDestination>(basePath = DeepLinks.HISTORY_IMPORT)),
    ) {
        ImportRoute(onBack = onBack, onOpenExerciseLibrary = onOpenExerciseLibrary)
    }
    composable<ReminderDestination> {
        ReminderRoute(onBack = onBack)
    }
    composable<HealthConnectDestination> {
        HealthConnectRoute(onBack = onBack)
    }
    composable<OpenSourceLicencesDestination> {
        OpenSourceLicencesRoute(onBack = onBack)
    }
}
