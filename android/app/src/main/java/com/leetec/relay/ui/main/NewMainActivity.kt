package com.leetec.relay.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.platform.LocalContext
import com.leetec.relay.helpers.DeviceDisconnect
import com.leetec.relay.helpers.Diagnostics
import com.leetec.relay.ui.dashboard.DashboardScreen
import com.leetec.relay.ui.messages.ComposeScreen
import com.leetec.relay.ui.messages.MessagesScreen
import com.leetec.relay.ui.onboarding.OnboardingActivity
import com.leetec.relay.ui.settings.DeviceHealthScreen
import com.leetec.relay.ui.settings.SMSFilterScreen
import com.leetec.relay.ui.settings.SettingsScreen
import com.leetec.relay.ui.theme.TextbeeTheme

enum class MainDestination(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    MESSAGES("Activity", Icons.Default.History),
    SETTINGS("Settings", Icons.Default.Settings)
}

class NewMainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TextbeeTheme {
                val navController = rememberNavController()
                MainScaffold(
                    navController = navController,
                    onDisconnect = {
                        DeviceDisconnect.start(this) { app ->
                            Diagnostics.identify(app)
                            app.startActivity(
                                Intent(app, OnboardingActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                }
                            )
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Diagnostics.onForeground(this)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainScaffold(
    navController: NavHostController,
    onDisconnect: () -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute != "compose" && currentRoute != "filters" && currentRoute != "health"
    val context = LocalContext.current
    var lastScreen by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != null && currentRoute != lastScreen) {
            lastScreen = currentRoute
            Diagnostics.screen(context, currentRoute.lowercase())
        }
    }

    // From Android 15 the app draws under the system bars. Each screen's top bar
    // takes the status bar, this frame only the navigation bar.
    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars
            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    MainDestination.values().forEach { dest ->
                        val selected = currentRoute == dest.name
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.name) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    dest.icon,
                                    contentDescription = dest.label,
                                    modifier = Modifier.size(24.dp)
                                )
                            },
                            label = {
                                Text(
                                    dest.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainDestination.DASHBOARD.name,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(MainDestination.DASHBOARD.name) {
                DashboardScreen(
                    onNavigateToHealth = { navController.navigate("health") { launchSingleTop = true } },
                    onNavigateToCompose = { navController.navigate("compose") },
                    onNavigateToMessages = { navController.navigate(MainDestination.MESSAGES.name) }
                )
            }
            composable(MainDestination.MESSAGES.name) {
                MessagesScreen(
                    onNavigateToCompose = { navController.navigate("compose") }
                )
            }
            composable(MainDestination.SETTINGS.name) {
                SettingsScreen(
                    onNavigateToFilters = { navController.navigate("filters") },
                    onNavigateToHealth = { navController.navigate("health") },
                    onDisconnect = onDisconnect
                )
            }
            composable("compose") {
                ComposeScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("filters") {
                SMSFilterScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("health") {
                DeviceHealthScreen(onNavigateBack = { navController.popBackStack() })
            }
        }
    }
}
