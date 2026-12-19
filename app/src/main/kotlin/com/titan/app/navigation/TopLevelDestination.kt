package com.titan.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.ui.graphics.vector.ImageVector
import com.titan.app.R
import com.titan.core.domain.navigation.DeepLinks
import com.titan.core.ui.component.titan.TitanIcons
import com.titan.feature.history.navigation.HistoryGraphDestination
import com.titan.feature.history.navigation.LibraryGraphDestination
import com.titan.feature.home.navigation.HomeGraphDestination
import com.titan.feature.progression.navigation.ProgressionGraphDestination
import com.titan.feature.titan.navigation.TitanGraphDestination
import kotlin.reflect.KClass

/** The bottom bar's five tabs. */
enum class TopLevelDestination(
    val graphDestination: Any,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    /** The link that opens this tab, if one does. */
    val deepLink: String? = null,
) {
    HOME(
        graphDestination = HomeGraphDestination,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    SESSIONS(
        graphDestination = HistoryGraphDestination,
        labelRes = R.string.nav_sessions,
        selectedIcon = Icons.Filled.FitnessCenter,
        unselectedIcon = Icons.Outlined.FitnessCenter,
    ),
    LIBRARY(
        graphDestination = LibraryGraphDestination,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
    ),
    STATS(
        graphDestination = ProgressionGraphDestination,
        labelRes = R.string.nav_stats,
        selectedIcon = Icons.Filled.Insights,
        unselectedIcon = Icons.Outlined.Insights,
    ),

    /** The companion: last, after Stats. */
    TITAN(
        graphDestination = TitanGraphDestination,
        labelRes = R.string.nav_titan,
        selectedIcon = TitanIcons.titan,
        unselectedIcon = TitanIcons.titan,
        deepLink = DeepLinks.TITANS,
    ),
    ;

    /** The route the bar matches against the current destination's hierarchy. */
    val graphRoute: KClass<*> get() = graphDestination::class
}
