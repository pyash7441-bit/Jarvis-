package com.jarvis.assistant.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jarvis.assistant.core.speech.SpeechManager
import com.jarvis.assistant.ui.screens.history.HistoryScreen
import com.jarvis.assistant.ui.screens.history.HistoryViewModel
import com.jarvis.assistant.ui.screens.home.HomeScreen
import com.jarvis.assistant.ui.screens.home.HomeViewModel
import com.jarvis.assistant.ui.screens.life.LifeScreen
import com.jarvis.assistant.ui.screens.life.LifeViewModel
import com.jarvis.assistant.ui.screens.memory.MemoryScreen
import com.jarvis.assistant.ui.screens.memory.MemoryViewModel
import com.jarvis.assistant.ui.screens.routines.RoutinesScreen
import com.jarvis.assistant.ui.screens.routines.RoutinesViewModel
import com.jarvis.assistant.ui.screens.safety.SafetyHubScreen
import com.jarvis.assistant.ui.screens.safety.SafetyHubViewModel
import com.jarvis.assistant.ui.screens.settings.SettingsScreen
import com.jarvis.assistant.ui.screens.settings.SettingsViewModel
import com.jarvis.assistant.ui.screens.studio.StudioScreen
import com.jarvis.assistant.ui.screens.studio.StudioViewModel
import com.jarvis.assistant.ui.screens.wellness.WellnessFunScreen
import com.jarvis.assistant.ui.screens.wellness.WellnessFunViewModel

private const val ROUTE_LIFE_HUB = "life"
private const val ROUTE_STUDIO = "studio"
private const val ROUTE_WELLNESS = "wellness"
private const val ROUTE_SAFETY = "safety"

enum class JarvisTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Jarvis", Icons.Rounded.AutoAwesome),
    ROUTINES("routines", "Routines", Icons.Rounded.Bolt),
    HISTORY("history", "History", Icons.Rounded.History),
    MEMORY("memory", "Memory", Icons.Rounded.Psychology),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun JarvisNavGraph(
    homeViewModel: HomeViewModel,
    lifeViewModel: LifeViewModel,
    studioViewModel: StudioViewModel,
    wellnessFunViewModel: WellnessFunViewModel,
    safetyHubViewModel: SafetyHubViewModel,
    onRequestBiometric: (String, () -> Unit) -> Unit,
    speechManager: SpeechManager,
    routinesViewModel: RoutinesViewModel,
    historyViewModel: HistoryViewModel,
    memoryViewModel: MemoryViewModel,
    settingsViewModel: SettingsViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                JarvisTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = JarvisTab.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(JarvisTab.HOME.route) {
                HomeScreen(
                    viewModel = homeViewModel,
                    onOpenLifeHub = { navController.navigate(ROUTE_LIFE_HUB) },
                    onOpenStudio = { navController.navigate(ROUTE_STUDIO) },
                    onOpenWellness = { navController.navigate(ROUTE_WELLNESS) },
                    onOpenSafety = { navController.navigate(ROUTE_SAFETY) }
                )
            }
            composable(ROUTE_LIFE_HUB) {
                LifeScreen(
                    viewModel = lifeViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_STUDIO) {
                StudioScreen(
                    viewModel = studioViewModel,
                    speechManager = speechManager,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_WELLNESS) {
                WellnessFunScreen(
                    viewModel = wellnessFunViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_SAFETY) {
                SafetyHubScreen(
                    viewModel = safetyHubViewModel,
                    onRequestBiometric = onRequestBiometric,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(JarvisTab.ROUTINES.route) {
                RoutinesScreen(viewModel = routinesViewModel)
            }
            composable(JarvisTab.HISTORY.route) {
                HistoryScreen(
                    viewModel = historyViewModel,
                    onOpenConversation = { conversationId ->
                        homeViewModel.openConversation(conversationId)
                        navController.navigate(JarvisTab.HOME.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(JarvisTab.MEMORY.route) {
                MemoryScreen(viewModel = memoryViewModel)
            }
            composable(JarvisTab.SETTINGS.route) {
                SettingsScreen(viewModel = settingsViewModel)
            }
        }
    }
}
