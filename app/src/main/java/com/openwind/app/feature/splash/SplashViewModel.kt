package com.openwind.app.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * State representing the UI of the Splash Screen.
 */
data class SplashUiState(val isLoading: Boolean = true)

/**
 * ViewModel for the Splash Screen.
 * Handles the initial startup logic and timer before navigating to the next screen.
 */
class SplashViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    /**
     * Starts a timer for 1500ms to simulate app bootstrap or session checks.
     * Updates the UI state to loading = false when finished and triggers the callback.
     */
    fun startSplashTimer(onFinished: () -> Unit) {
        viewModelScope.launch {
            delay(1500)
            _uiState.value = _uiState.value.copy(isLoading = false)
            onFinished()
        }
    }
}
