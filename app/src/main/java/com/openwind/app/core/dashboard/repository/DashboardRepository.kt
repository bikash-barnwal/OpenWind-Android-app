package com.openwind.app.core.dashboard.repository

import android.content.Context
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.dashboard.api.DashboardApi
import com.openwind.app.core.dashboard.api.DashboardApiClient
import com.openwind.app.core.dashboard.model.DashboardData
import com.openwind.app.core.dashboard.model.DashboardResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository interface for managing Dashboard operations, caching, and state.
 */
interface DashboardRepository {
    val dashboardData: StateFlow<DashboardData?>
    suspend fun getDashboardData(forceRefresh: Boolean = false): DashboardResult

    companion object {
        @Volatile
        private var instance: DashboardRepository? = null

        fun getInstance(context: Context): DashboardRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    val authRepo = AuthRepository.getInstance(appContext)
                    val api = DashboardApiClient()
                    DashboardRepositoryImpl(api, authRepo).also { instance = it }
                }
            }
        }

        fun setInstance(repository: DashboardRepository?) {
            instance = repository
        }
    }
}

/**
 * Production implementation of [DashboardRepository].
 */
class DashboardRepositoryImpl(
    private val dashboardApi: DashboardApi,
    private val authRepository: AuthRepository
) : DashboardRepository {

    private val _dashboardData = MutableStateFlow<DashboardData?>(null)
    override val dashboardData: StateFlow<DashboardData?> = _dashboardData.asStateFlow()

    override suspend fun getDashboardData(forceRefresh: Boolean): DashboardResult {
        // Return cached data if available and not forced to refresh
        if (!forceRefresh && _dashboardData.value != null) {
            return DashboardResult.Success(_dashboardData.value!!)
        }

        val token = authRepository.getValidAccessToken()
        if (token.isNullOrBlank()) {
            android.util.Log.w(TAG, "No valid access token available to fetch dashboard data.")
            return DashboardResult.Unauthorized
        }

        return when (val result = dashboardApi.getMyView(token)) {
            is DashboardResult.Success -> {
                android.util.Log.d(TAG, "Dashboard data successfully loaded. Workflows: ${result.data.workflows.size}, Tickets: ${result.data.tickets.items.size}")
                _dashboardData.value = result.data
                result
            }
            is DashboardResult.Unauthorized -> {
                android.util.Log.w(TAG, "Dashboard API returned 401 Unauthorized. Access token expired or revoked.")
                result
            }
            is DashboardResult.Error -> {
                android.util.Log.e(TAG, "Dashboard API returned error: [${result.code}] ${result.message}", result.cause)
                result
            }
        }
    }

    companion object {
        private const val TAG = "DashboardRepository"
    }
}
