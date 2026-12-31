package com.openwind.app.core.di

import android.content.Context
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.record.api.RecordApi
import com.openwind.app.core.record.api.RecordApiClient
import com.openwind.app.core.record.repository.RecordRepository
import com.openwind.app.core.record.repository.RecordRepositoryImpl
import com.openwind.app.feature.record.RecordsViewModel

/**
 * Dependency Injection container for Records components.
 * Follows service locator / manual DI pattern allowing decoupling, testability, and mock overrides.
 */
object RecordDiContainer {

    @Volatile
    private var customRecordApi: RecordApi? = null

    @Volatile
    private var customRecordRepository: RecordRepository? = null

    /**
     * Set a custom [RecordApi] (useful for testing or mocking).
     */
    fun setCustomApi(api: RecordApi?) {
        customRecordApi = api
    }

    /**
     * Set a custom [RecordRepository] (useful for unit/UI testing).
     */
    fun setCustomRepository(repository: RecordRepository?) {
        customRecordRepository = repository
    }

    /**
     * Resolves the [RecordApi] dependency.
     */
    fun provideRecordApi(): RecordApi {
        return customRecordApi ?: RecordApiClient()
    }

    /**
     * Resolves the [RecordRepository] dependency.
     */
    fun provideRecordRepository(context: Context): RecordRepository {
        return customRecordRepository ?: synchronized(this) {
            customRecordRepository ?: run {
                val authRepo = AuthRepository.getInstance(context)
                val api = provideRecordApi()
                RecordRepositoryImpl(api, authRepo).also { customRecordRepository = it }
            }
        }
    }

    /**
     * Resolves the [RecordsViewModel.Factory] for ViewModel injection in Jetpack Compose.
     */
    fun provideViewModelFactory(context: Context): RecordsViewModel.Factory {
        val repo = provideRecordRepository(context)
        return RecordsViewModel.Factory(repo)
    }

    /**
     * Reset container state for testing isolation.
     */
    fun reset() {
        customRecordApi = null
        customRecordRepository = null
    }
}
