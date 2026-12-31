package com.openwind.app.feature.dashboard

import com.openwind.app.core.dashboard.model.DashboardData
import com.openwind.app.core.model.Ticket

data class DashboardUiState(
    val myTicketsCount: Int = 0,
    val dueThisWeekCount: Int = 0,
    val overdueCount: Int = 0,
    val atSlaRiskCount: Int = 0,
    val tickets: List<Ticket> = emptyList(),
    val workloadLabel: String = "Workflow executions",
    val workloadCount: Int = 0,
    val userName: String = "Admin",
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val rawData: DashboardData? = null
)
