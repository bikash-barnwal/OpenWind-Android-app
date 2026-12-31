package com.openwind.app.feature.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.dashboard.model.DashboardData
import com.openwind.app.core.dashboard.model.DashboardResult
import com.openwind.app.core.dashboard.repository.DashboardRepository
import com.openwind.app.core.di.DashboardDiContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * ViewModel orchestrating Dashboard UI state and API data fetching.
 * Conforms to MVVM architecture and clean error/loading state handling.
 */
class DashboardViewModel(
    private val repository: DashboardRepository,
    private val authRepository: AuthRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState(isLoading = true))
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboard(forceRefresh = false)
    }

    /**
     * Loads dashboard data from the repository and transforms DTO into UI state.
     */
    fun loadDashboard(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { current ->
                if (forceRefresh) {
                    current.copy(isRefreshing = true, errorMessage = null)
                } else {
                    current.copy(isLoading = true, errorMessage = null)
                }
            }

            when (val result = repository.getDashboardData(forceRefresh)) {
                is DashboardResult.Success -> {
                    updateUiStateWithData(result.data)
                }
                is DashboardResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = "Your session has expired. Please sign in again."
                        )
                    }
                }
                is DashboardResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    /**
     * Refreshes the dashboard data bypasses local memory cache.
     */
    fun refresh() {
        loadDashboard(forceRefresh = true)
    }

    /**
     * Dismisses the current error message.
     */
    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun updateUiStateWithData(data: DashboardData) {
        // Derive KPI counts using identical business logic as OpenWind Web Portal:
        // 1. Total tickets: sum of all workflow breakdown totals, or totalQualifying in tickets
        val workflowTicketsSum = data.workflows.sumOf { it.total }
        val myTicketsCount = if (workflowTicketsSum > 0) {
            workflowTicketsSum
        } else {
            data.tickets.totalQualifying.coerceAtLeast(data.tickets.items.size)
        }

        // 2. Overdue count: items flagged as isOverdue in dueDates section
        val overdueCount = data.dueDates.items.count { it.isOverdue }

        // 3. Due this week: not overdue and due within 7 days
        val dueThisWeekCount = data.dueDates.items.count { item ->
            !item.isOverdue && isDueWithinDays(item.dueDate, 7)
        }

        // 4. At SLA Risk count: total qualifying in slaRisk section
        val atSlaRiskCount = data.slaRisk.totalQualifying.coerceAtLeast(data.slaRisk.items.size)

        // 5. Workload count & label
        val workloadCount = if (workflowTicketsSum > 0) workflowTicketsSum else data.workflows.size
        val workloadLabel = if (data.workflows.isNotEmpty()) {
            "Workflow executions"
        } else {
            "No assigned workflows"
        }

        // 6. Tickets list: mapped to domain Ticket model
        val tickets = data.tickets.items.map { it.toTicket() }

        // 7. Determine user name
        val roles = authRepository?.getRoles().orEmpty()
        val userRoleLabel = if (roles.isNotEmpty()) {
            roles.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "User"
        } else {
            "Admin"
        }

        _uiState.update {
            it.copy(
                myTicketsCount = myTicketsCount,
                dueThisWeekCount = dueThisWeekCount,
                overdueCount = overdueCount,
                atSlaRiskCount = atSlaRiskCount,
                tickets = tickets,
                workloadLabel = workloadLabel,
                workloadCount = workloadCount,
                userName = userRoleLabel,
                isLoading = false,
                isRefreshing = false,
                errorMessage = null,
                rawData = data
            )
        }
    }

    internal fun isDueWithinDays(dueDateString: String, maxDays: Int): Boolean {
        if (dueDateString.isBlank()) return false
        val dueDate = parseIsoDate(dueDateString) ?: return false
        val now = System.currentTimeMillis()
        val diffMillis = dueDate.time - now
        if (diffMillis < 0) return false // Already overdue
        val days = diffMillis / (1000 * 60 * 60 * 24)
        return days <= maxDays
    }

    private fun parseIsoDate(dateStr: String): Date? {
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd"
        )
        for (format in formats) {
            try {
                val sdf = SimpleDateFormat(format, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                return sdf.parse(dateStr)
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return null
    }

    /**
     * Factory for constructing [DashboardViewModel] with injected dependencies.
     */
    class Factory(
        private val repository: DashboardRepository,
        private val authRepository: AuthRepository? = null
    ) : ViewModelProvider.Factory {

        constructor(context: Context) : this(
            repository = DashboardDiContainer.provideDashboardRepository(context),
            authRepository = AuthRepository.getInstance(context)
        )

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
                return DashboardViewModel(repository, authRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
