package com.openwind.app.core.navigation

sealed class NavRoutes(val route: String) {
    object Splash : NavRoutes("splash")
    object Login : NavRoutes("login")
    object Register : NavRoutes("register")
    object Dashboard : NavRoutes("dashboard")
    object Workflows : NavRoutes("workflows")
    object Records : NavRoutes("records")
    object Analytics : NavRoutes("analytics")
    object Settings : NavRoutes("settings")
    object MyTickets : NavRoutes("my_tickets")
}
