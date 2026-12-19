package com.titan.feature.progression.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import com.titan.core.domain.navigation.DeepLinks
import com.titan.feature.progression.achievements.AchievementsRoute
import com.titan.feature.progression.body.BodyMeasurementsRoute
import com.titan.feature.progression.exercise.ExerciseProgressionRoute
import com.titan.feature.progression.photos.ProgressPhotosRoute
import com.titan.feature.progression.quests.QuestLogRoute
import com.titan.feature.progression.records.PersonalRecordsRoute
import com.titan.feature.progression.stats.StatsRoute
import com.titan.feature.progression.stats.component.StatsExploreActions
import kotlinx.serialization.Serializable

/** The Stats tab's graph. */
@Serializable
data object ProgressionGraphDestination

/** The stats overview — the hub every other progression screen is reached from. */
@Serializable
data object StatsDestination

/** The personal-record list. */
@Serializable
data object PersonalRecordsDestination

/**
 * Per-exercise progression, read over the timeframe the hub is set to.
 *
 * @param exerciseId the lift to open on, or [NO_EXERCISE] for none.
 */
@Serializable
data class ExerciseProgressionDestination(val exerciseId: Long = NO_EXERCISE)

/** "No lift was named", as a route argument. */
const val NO_EXERCISE: Long = 0L

/** The quest log: level, XP, the streak and the quest board. */
@Serializable
data object QuestLogDestination

/** The achievements grid, one push above the quest log. */
@Serializable
data object AchievementsDestination

/** Body measurements. */
@Serializable
data object BodyMeasurementsDestination

/** The progress photos, one push above the body measurements and reached only from them. */
@Serializable
data object ProgressPhotosDestination

/**
 * The Stats tab.
 *
 * @param actions where each explore row goes.
 */
fun NavGraphBuilder.progressionGraph(actions: StatsExploreActions) {
    navigation<ProgressionGraphDestination>(startDestination = StatsDestination) {
        composable<StatsDestination> {
            StatsRoute(actions = actions)
        }
    }
}

/**
 * The screens the hub drills into, registered outside the tab scaffold.
 *
 * @param onBack a step back out.
 * @param onOpenExerciseProgression a record's exercise, opened on its own drill-down.
 * @param onOpenAchievements the quest log's milestone row was tapped.
 * @param onOpenProgressPhotos the body screen's photos row was tapped.
 * @param onOpenHealthConnect the body screen's Health Connect row was tapped.
 */
fun NavGraphBuilder.progressionDetailGraph(
    onBack: () -> Unit,
    onOpenExerciseProgression: (Long) -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenProgressPhotos: () -> Unit,
    onOpenHealthConnect: () -> Unit,
) {
    composable<PersonalRecordsDestination> {
        PersonalRecordsRoute(onBack = onBack, onOpenExercise = onOpenExerciseProgression)
    }
    composable<ExerciseProgressionDestination> {
        ExerciseProgressionRoute(onBack = onBack)
    }
    composable<QuestLogDestination>(
        deepLinks = listOf(navDeepLink<QuestLogDestination>(basePath = DeepLinks.QUEST_LOG)),
    ) {
        QuestLogRoute(onBack = onBack, onOpenAchievements = onOpenAchievements)
    }
    composable<AchievementsDestination> {
        AchievementsRoute(onBack = onBack)
    }
    composable<BodyMeasurementsDestination> {
        BodyMeasurementsRoute(
            onBack = onBack,
            onOpenPhotos = onOpenProgressPhotos,
            onOpenHealthConnect = onOpenHealthConnect,
        )
    }
    composable<ProgressPhotosDestination> {
        ProgressPhotosRoute(onBack = onBack)
    }
}
