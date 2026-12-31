package com.openwind.app.core.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.openwind.app.feature.splash.SplashScreen
import com.openwind.app.feature.login.LoginScreen
import com.openwind.app.feature.register.RegisterScreen
import com.openwind.app.feature.dashboard.DashboardScreen
import com.openwind.app.feature.workflow.WorkflowsScreen
import com.openwind.app.feature.workflow.WorkflowDetailsScreen
import com.openwind.app.feature.record.RecordsScreen
import com.openwind.app.feature.record.RecordDetailsScreen
import com.openwind.app.feature.analytics.AnalyticsScreen
import com.openwind.app.feature.settings.SettingsScreen
import com.openwind.app.feature.ticket.MyTicketsScreen

@Composable
fun OpenWindNavHost(navController: NavHostController = rememberNavController()) {
    val context = androidx.compose.ui.platform.LocalContext.current

    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.openwind.app.core.auth.config.AuthConfig.initFromContext(context)
    }

    NavHost(navController = navController, startDestination = NavRoutes.Splash.route) {
        composable(NavRoutes.Splash.route) {
            SplashScreen(
                onSplashFinished = {
                    val authRepo = com.openwind.app.core.auth.repository.AuthRepository.getInstance(context)
                    val nextRoute = if (authRepo.isAuthenticated.value) NavRoutes.Dashboard.route else NavRoutes.Login.route
                    navController.navigate(nextRoute) {
                        popUpTo(NavRoutes.Splash.route) { inclusive = true }
                    }
                }
            )
        }
        composable(NavRoutes.Login.route) {
            LoginScreen(
                onRegisterClick = {
                    navController.navigate(NavRoutes.Register.route)
                },
                onSignInSuccess = {
                    navController.navigate(NavRoutes.Dashboard.route) {
                        popUpTo(NavRoutes.Login.route) { inclusive = true }
                    }
                }
            )
        }
        composable(NavRoutes.Register.route) {
            RegisterScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onRegistrationComplete = {
                    navController.popBackStack(route = NavRoutes.Login.route, inclusive = false)
                }
            )
        }
        composable(NavRoutes.Dashboard.route) {
            OpenWindBottomNavScaffold(
                onLogout = {
                    val authRepo = com.openwind.app.core.auth.repository.AuthRepository.getInstance(context)
                    authRepo.logout()
                    navController.navigate(NavRoutes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}

data class BottomNavItem(
    val route: String,
    val title: String,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector
)

@Composable
fun OpenWindBottomNavScaffold(onLogout: () -> Unit = {}) {
    val bottomNavController = rememberNavController()

    val items = listOf(
        BottomNavItem(NavRoutes.Dashboard.route, "Dashboard", Icons.Outlined.Home, Icons.Filled.Home),
        BottomNavItem(NavRoutes.Workflows.route, "Workflows", Icons.Outlined.AccountTree, Icons.Filled.AccountTree),
        BottomNavItem(NavRoutes.Records.route, "Records", Icons.Outlined.Folder, Icons.Filled.Folder),
        BottomNavItem(NavRoutes.Analytics.route, "Analytics", Icons.Outlined.Analytics, Icons.Filled.Analytics),
        BottomNavItem(NavRoutes.Settings.route, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings)
    )

    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF0A0A0F) else Color(0xFFF7F7FA)

    Scaffold(
        containerColor = bgColor,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                val navBackStackEntry by bottomNavController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                items.forEach { item ->
                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                    NavigationBarItem(
                        icon = { Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.title) },
                        label = { Text(item.title, fontSize = 11.sp) },
                        selected = selected,
                        onClick = {
                            bottomNavController.navigate(item.route) {
                                popUpTo(bottomNavController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF7C3AED),
                            selectedTextColor = Color(0xFF7C3AED),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }
        }

    ) { innerPadding ->
        NavHost(
            navController = bottomNavController,
            startDestination = NavRoutes.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(NavRoutes.Dashboard.route) { 
                DashboardScreen(
                    onSeeAllTicketsClick = {
                        bottomNavController.navigate(NavRoutes.MyTickets.route)
                    }
                ) 
            }
            composable(NavRoutes.MyTickets.route) {
                MyTicketsScreen(
                    onBackClick = {
                        bottomNavController.popBackStack()
                    }
                )
            }
            composable(NavRoutes.Workflows.route) { 
                val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                WorkflowsScreen(
                    isDarkTheme = isDark,
                    onWorkflowClick = {
                        bottomNavController.navigate("workflow_details")
                    }
                )
            }
            composable("workflow_details") {
                val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                WorkflowDetailsScreen(
                    isDarkTheme = isDark,
                    onBackClick = { bottomNavController.popBackStack() },
                    onViewRecordsClick = { bottomNavController.navigate("record_details") }
                )
            }
            composable(NavRoutes.Records.route) { 
                val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                RecordsScreen(
                    isDarkTheme = isDark,
                    onWorkflowSelect = { workflow ->
                        val encodedTitle = java.net.URLEncoder.encode(workflow.name, "UTF-8")
                        bottomNavController.navigate("record_details?workflowId=${workflow.id}&workflowTitle=$encodedTitle&entityTypeId=${workflow.entityTypeId}")
                    }
                )
            }
            composable(
                route = "record_details?workflowId={workflowId}&workflowTitle={workflowTitle}&entityTypeId={entityTypeId}",
                arguments = listOf(
                    androidx.navigation.navArgument("workflowId") { nullable = true; defaultValue = null },
                    androidx.navigation.navArgument("workflowTitle") { nullable = true; defaultValue = null },
                    androidx.navigation.navArgument("entityTypeId") { nullable = true; defaultValue = null }
                )
            ) { backStackEntry ->
                val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                val workflowId = backStackEntry.arguments?.getString("workflowId")
                val rawTitle = backStackEntry.arguments?.getString("workflowTitle")
                val workflowTitle = rawTitle?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                val entityTypeId = backStackEntry.arguments?.getString("entityTypeId")
                RecordDetailsScreen(
                    isDarkTheme = isDark,
                    onBackClick = { bottomNavController.popBackStack() },
                    workflowId = workflowId,
                    workflowTitle = workflowTitle,
                    entityTypeId = entityTypeId
                )
            }
            composable("record_details") {
                val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                RecordDetailsScreen(
                    isDarkTheme = isDark,
                    onBackClick = { bottomNavController.popBackStack() }
                )
            }
            composable(NavRoutes.Analytics.route) { 
                val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                AnalyticsScreen(isDarkTheme = isDark)
            }
            composable(NavRoutes.Settings.route) { SettingsScreen(onLogout = onLogout) }
        }
    }
}
