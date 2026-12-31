package com.openwind.app.feature.login

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openwind.app.core.auth.model.LoginResult
import com.openwind.app.core.auth.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LoginUiState(
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val errorMessage: String? = null,
    val errorCode: String? = null,
    val isLoginInProgress: Boolean = false,
    val isAuthenticated: Boolean = false
)

class LoginViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        if (authRepository.isAuthenticated.value) {
            _uiState.value = _uiState.value.copy(isAuthenticated = true)
        }
    }

    /**
     * Retrieves the authorization URL for direct in-app WebView authentication.
     */
    fun getAuthorizationUrl(): String {
        val url = authRepository.getAuthorizationUrl()
        android.util.Log.d(TAG, "getAuthorizationUrl returned: $url")
        return url
    }

    /**
     * Prepares and launches the Zitadel OAuth 2.0 PKCE login flow via AppAuth.
     * Prevents duplicate launches if an authorization attempt is already active.
     */
    fun startLogin(launchIntent: (Intent) -> Unit) {
        if (_uiState.value.isLoginInProgress || _uiState.value.isLoading) {
            return
        }

        // Set state synchronously to prevent concurrent duplicate launches
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            isLoginInProgress = true,
            loadingMessage = "Connecting to Zitadel Identity Provider...",
            errorMessage = null,
            errorCode = null
        )

        viewModelScope.launch {
            try {
                val intent = authRepository.prepareLoginIntent()
                _uiState.value = _uiState.value.copy(
                    loadingMessage = "Waiting for user authentication..."
                )
                try {
                    launchIntent(intent)
                } catch (e: android.content.ActivityNotFoundException) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoginInProgress = false,
                        loadingMessage = "",
                        errorMessage = "No web browser found on this device to open Zitadel login page. Please install Chrome or a supported browser.",
                        errorCode = "NO_BROWSER"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoginInProgress = false,
                    loadingMessage = "",
                    errorMessage = "Failed to launch authentication: ${e.localizedMessage ?: "Unknown error"}",
                    errorCode = "LAUNCH_ERROR"
                )
            }
        }
    }

    /**
     * Checks if a given Zitadel endpoint is reachable from the current network environment.
     */
    fun testEndpoint(url: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val target = url.trimEnd('/') + "/.well-known/openid-configuration"
            try {
                val client = okhttp3.OkHttpClient.Builder()
                    .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                val request = okhttp3.Request.Builder()
                    .url(target)
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        if (response.isSuccessful) {
                            onResult(true, "Reachable! Zitadel returned HTTP ${response.code}.")
                        } else {
                            onResult(false, "Zitadel reached but returned HTTP ${response.code}.")
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(false, "Failed to connect: ${e.localizedMessage ?: "Connection refused / timeout"}")
                }
            }
        }
    }

    /**
     * Processes the authorization response or cancellation returned from the Custom Tab / browser.
     * Exchanges code for tokens and executes GET /auth/access gate verification.
     */
    fun handleAuthResult(intent: Intent?, onSuccess: () -> Unit) {
        val uri = intent?.data
        android.util.Log.d(TAG, "handleAuthResult started with uri: $uri")
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                loadingMessage = "Verifying OpenWind access..."
            )

            when (val result = authRepository.handleAuthRedirect(intent)) {
                is LoginResult.Success -> {
                    android.util.Log.i(TAG, "handleAuthResult SUCCESS! tenant=${result.tenantId}, roles=${result.roles}")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoginInProgress = false,
                        loadingMessage = "",
                        isAuthenticated = true,
                        errorMessage = null,
                        errorCode = null
                    )
                    onSuccess()
                }
                is LoginResult.Cancelled -> {
                    android.util.Log.d(TAG, "handleAuthResult: user cancelled login flow")
                    // User cancelled the browser tab; reset cleanly without noisy error banner
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoginInProgress = false,
                        loadingMessage = "",
                        errorMessage = null,
                        errorCode = null
                    )
                }
                is LoginResult.Error -> {
                    android.util.Log.e(TAG, "handleAuthResult ERROR: [${result.code}] ${result.message}", result.cause)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoginInProgress = false,
                        loadingMessage = "",
                        isAuthenticated = false,
                        errorCode = result.code,
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            errorCode = null
        )
    }

    companion object {
        private const val TAG = "OpenWindAuth"
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val repo = AuthRepository.getInstance(context)
            return LoginViewModel(repo) as T
        }
    }
}
