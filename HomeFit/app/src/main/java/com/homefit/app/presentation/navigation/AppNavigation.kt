package com.homefit.app.presentation.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import com.homefit.app.presentation.onboarding.OnboardingScreen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.homefit.app.R
import com.homefit.app.domain.ThemeMode
import com.homefit.app.presentation.common.PlaceholderScreen
import com.homefit.app.presentation.plan.PlanScreen
import com.homefit.app.presentation.plan.TodayScreen
import com.homefit.app.presentation.workout.WorkoutScreen
import com.homefit.app.presentation.stats.StatsScreen
import com.homefit.app.presentation.profile.ProfileScreen

private enum class Tab(val route: String, val title: Int, val icon: ImageVector) {
    TODAY("today", R.string.tab_today, Icons.Filled.Today),
    PLAN("plan", R.string.tab_plan, Icons.Filled.CalendarMonth),
    WORKOUT("workout", R.string.tab_workout, Icons.Filled.FitnessCenter),
    STATS("stats", R.string.tab_stats, Icons.Filled.BarChart),
    PROFILE("profile", R.string.tab_profile, Icons.Filled.Person),
}

@Composable
fun AppNavigation(themeMode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = entry?.destination?.route == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        // Подпись озвучивается TalkBack, поэтому у иконки описания нет
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.title), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.TODAY.route, modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable(Tab.TODAY.route) { TodayScreen(
                    onStart = { nav.navigate(Tab.WORKOUT.route) },
                    onPlan = { nav.navigate(Tab.PLAN.route) },
                    onStats = { nav.navigate(Tab.STATS.route) },
                )
            }
            composable(Tab.PLAN.route) { PlanScreen() }
            composable(Tab.WORKOUT.route) { WorkoutScreen() }
            composable(Tab.STATS.route) { StatsScreen() }
            composable(Tab.PROFILE.route) { ProfileScreen(themeMode, onThemeChange, onEdit = { nav.navigate("edit") }) }
            composable("edit") { OnboardingScreen(onDone = { nav.popBackStack() }) }
        }
    }
}
