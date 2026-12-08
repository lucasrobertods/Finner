package com.lrds.finner.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.lrds.finner.R
import com.lrds.finner.core.designsystem.component.FloatingNavBarItem
import com.lrds.finner.core.model.TransactionType
import com.lrds.finner.feature.dashboard.MonthDetailsFilter
import kotlinx.serialization.Serializable

/**
 * Type-safe, serializable Navigation 3 route keys for Finner.
 */
@Serializable
sealed interface FinnerRoute : NavKey {

    @Serializable
    data object Dashboard : FinnerRoute

    @Serializable
    data class MonthDetails(
        val year: Int,
        val month: Int,
        val initialType: TransactionType? = null,
        val initialBucket: String? = null,
    ) : FinnerRoute {
        fun toFilter(): MonthDetailsFilter = MonthDetailsFilter(
            initialType = initialType,
            initialBucket = initialBucket,
        )
    }

    @Serializable
    data object Goals : FinnerRoute

    @Serializable
    data object History : FinnerRoute

    @Serializable
    data object Profile : FinnerRoute
}

/**
 * Metadata for primary bottom-bar destinations in Finner.
 */
data class TopLevelDestination(
    val route: FinnerRoute,
    val testTagKey: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    val tabIndex: Int,
)

val TOP_LEVEL_DESTINATIONS: List<TopLevelDestination> = listOf(
    TopLevelDestination(
        route = FinnerRoute.Dashboard,
        testTagKey = "months",
        labelRes = R.string.nav_months,
        icon = Icons.Default.CalendarMonth,
        tabIndex = 0,
    ),
    TopLevelDestination(
        route = FinnerRoute.Goals,
        testTagKey = "goals",
        labelRes = R.string.nav_goals,
        icon = Icons.Default.TrackChanges,
        tabIndex = 1,
    ),
    TopLevelDestination(
        route = FinnerRoute.History,
        testTagKey = "history",
        labelRes = R.string.nav_history,
        icon = Icons.Default.History,
        tabIndex = 2,
    ),
    TopLevelDestination(
        route = FinnerRoute.Profile,
        testTagKey = "profile",
        labelRes = R.string.nav_profile,
        icon = Icons.Default.Person,
        tabIndex = 3,
    ),
)

val TOP_LEVEL_NAV_ITEMS: List<FloatingNavBarItem<NavKey>> = TOP_LEVEL_DESTINATIONS.map { destination ->
    FloatingNavBarItem(
        key = destination.route,
        testTagKey = destination.testTagKey,
        labelRes = destination.labelRes,
        icon = destination.icon,
    )
}

val TOP_LEVEL_ROUTES: Set<NavKey> = TOP_LEVEL_DESTINATIONS.mapTo(linkedSetOf()) { it.route }

fun NavKey.isTopLevelRoute(): Boolean = this in TOP_LEVEL_ROUTES
