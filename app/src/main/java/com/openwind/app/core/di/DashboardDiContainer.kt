package com.openwind.app.core.di

import android.content.Context
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.dashboard.api.DashboardApi
import com.openwind.app.core.dashboard.api.DashboardApiClient
import com.openwind.app.core.dashboard.repository.DashboardRepository
import com.openwind.app.core.dashboard.repository.DashboardRepositoryImpl
import com.openwind.app.feature.dashboard.DashboardViewModel

/**
 * Dependency Injection container for Dashboard components.
 * Follows service locator / manual DI pattern allowing decoupling, testability, and mock overrides.
 */
object DashboardDiContainer {

    @Volatile
    private var customDashboardApi: DashboardApi? = null

    @Volatile
    private var customDashboardRepository: DashboardRepository? = null

    /**
     * Set a custom [DashboardApi] (useful for testing or mocking).
     */
    fun setCustomApi(api: DashboardApi?) {
        customDashboardApi = api
    }

    /**
     * Set a custom [DashboardRepository] (useful for unit/UI testing).
     */
    fun setCustomRepository(repository: DashboardRepository?) {
        customDashboardRepository = repository
    }

    /**
     * Resolves the [DashboardApi] dependency.
     */
    fun provideDashboardApi(): DashboardApi {
        return customDashboardApi ?: DashboardApiClient()
    }

    /**
     * Resolves the [DashboardRepository] dependency.
     */
    fun provideDashboardRepository(context: Context): DashboardRepository {
        return customDashboardRepository ?: synchronized(this) {
            customDashboardRepository ?: run {
                val authRepo = AuthRepository.getInstance(context)
                val api = provideDashboardApi()
                DashboardRepositoryImpl(api, authRepo)
            }
        }
    }

    /**
     * Resolves the [DashboardViewModel.Factory] for ViewModel injection in Jetpack Compose.
     */
    fun provideViewModelFactory(context: Context): DashboardViewModel.Factory {
        val repo = provideDashboardRepository(context)
        val authRepo = AuthRepository.getInstance(context)
        return DashboardViewModel.Factory(repo, authRepo)
    }

    /**
     * Reset container state for testing isolation.
     */
    fun reset() {
        customDashboardApi = null
        customDashboardRepository = null
    }
}
