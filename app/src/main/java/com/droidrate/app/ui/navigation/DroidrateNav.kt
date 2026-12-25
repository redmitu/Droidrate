package com.droidrate.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.droidrate.app.data.repository.AppState
import com.droidrate.app.ui.screens.BreakdownScreen
import com.droidrate.app.ui.screens.CatalogScreen
import com.droidrate.app.ui.screens.DashboardScreen
import com.droidrate.app.ui.screens.SettingsScreen
import com.droidrate.app.ui.screens.SpecsScreen
import com.droidrate.app.viewmodel.DroidrateViewModel

enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Rate", Icons.Rounded.Dashboard),
    BREAKDOWN("breakdown", "Breakdown", Icons.Rounded.BarChart),
    SPECS("specs", "Specs", Icons.AutoMirrored.Rounded.ListAlt),
    CATALOG("catalog", "Catalog", Icons.Rounded.Search),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DroidrateNav(state: AppState, viewModel: DroidrateViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val currentDest = Destination.entries.firstOrNull { it.route == currentRoute } ?: Destination.DASHBOARD

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = if (currentDest == Destination.DASHBOARD) "Droidrate" else currentDest.label,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentRoute == dest.route,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.DASHBOARD.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.DASHBOARD.route) {
                DashboardScreen(
                    state = state,
                    onRefresh = viewModel::refresh,
                    onOpenBreakdown = {
                        navController.navigate(Destination.BREAKDOWN.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenSpecs = { navController.navigate(Destination.SPECS.route) },
                )
            }
            composable(Destination.BREAKDOWN.route) {
                BreakdownScreen(rating = state.rating)
            }
            composable(Destination.SPECS.route) {
                SpecsScreen(rating = state.rating, stateSource = state.sourceLabel)
            }
            composable(Destination.CATALOG.route) {
                CatalogScreen(
                    state = state,
                    onSelectDevice = viewModel::selectDevice,
                    onRateMyPhone = viewModel::rateMyPhone,
                )
            }
            composable(Destination.SETTINGS.route) {
                SettingsScreen(
                    state = state,
                    onToggleOnline = viewModel::setOnlineEnabled,
                    onToggleWikipedia = viewModel::setWikipediaEnabled,
                    onThemeChange = viewModel::setTheme,
                    onCatalogUrlChange = viewModel::setCatalogUrl,
                    onRefresh = viewModel::refresh,
                    onClearCache = viewModel::clearCache,
                )
            }
        }
    }
}
