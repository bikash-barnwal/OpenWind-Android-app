package com.openwind.app.core.auth.repository

import android.content.Context
import android.content.Intent
import com.openwind.app.core.auth.api.OpenWindAccessApi
import com.openwind.app.core.auth.api.OpenWindAccessApiClient
import com.openwind.app.core.auth.model.AccessVerificationResult
import com.openwind.app.core.auth.model.LoginResult
import com.openwind.app.core.auth.service.AppAuthManager
import com.openwind.app.core.auth.service.AppAuthOperations
import com.openwind.app.core.auth.service.TokenExchangeResult
import com.openwind.app.core.auth.storage.EncryptedTokenStorage
import com.openwind.app.core.auth.storage.TokenStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository interface orchestrating Zitadel OIDC authentication and OpenWind access verification.
 */
interface AuthRepository {
    val isAuthenticated: StateFlow<Boolean>
    suspend fun prepareLoginIntent(): Intent
    fun getAuthorizationUrl(): String
    suspend fun handleAuthRedirect(intent: Intent?): LoginResult
    suspend fun getValidAccessToken(): String?
    fun getTenantId(): String?
    fun getRoles(): List<String>
    fun logout()

    companion object {
        @Volatile
        private var instance: AuthRepository? = null

        fun getInstance(context: Context): AuthRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    val storage = EncryptedTokenStorage(appContext)
                    val appAuth = AppAuthManager(appContext, storage)
                    val api = OpenWindAccessApiClient()
                    AuthRepositoryImpl(appAuth, api, storage).also { instance = it }
                }
            }
        }

        /**
         * For testing and custom configurations.
         */
        fun setInstance(repo: AuthRepository?) {
            instance = repo
        }
    }
}

class AuthRepositoryImpl(
    private val appAuth: AppAuthOperations,
    private val accessApi: OpenWindAccessApi,
    private val tokenStorage: TokenStorage
) : AuthRepository {

    private val _isAuthenticated = MutableStateFlow(tokenStorage.hasValidSession())
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    override suspend fun prepareLoginIntent(): Intent {
        return appAuth.createAuthorizationIntent()
    }

    override fun getAuthorizationUrl(): String {
        return appAuth.getAuthorizationUrl()
    }

    override suspend fun handleAuthRedirect(intent: Intent?): LoginResult {
        android.util.Log.d(TAG, "handleAuthRedirect: processing redirect intent: ${intent?.data}")
        // Step 1: Process AppAuth authorization response / code exchange
        val exchangeResult = appAuth.handleAuthorizationResponse(intent)
        android.util.Log.d(TAG, "Step 1: Token exchange result: $exchangeResult")

        return when (exchangeResult) {
            is TokenExchangeResult.UserCancelled -> {
                android.util.Log.d(TAG, "handleAuthRedirect: user cancelled")
                LoginResult.Cancelled
            }
            is TokenExchangeResult.Error -> {
                android.util.Log.e(TAG, "Step 1 FAILED: code=${exchangeResult.code}, message=${exchangeResult.message}", exchangeResult.cause)
                LoginResult.Error(
                    code = exchangeResult.code ?: "AUTH_FAILED",
                    message = exchangeResult.message,
                    cause = exchangeResult.cause
                )
            }
            is TokenExchangeResult.Success -> {
                val accessToken = exchangeResult.tokens.accessToken
                if (accessToken.isBlank()) {
                    android.util.Log.e(TAG, "Step 1 FAILED: Zitadel issued empty access token")
                    appAuth.clearLocalSession()
                    return LoginResult.Error(
                        code = "EMPTY_TOKEN",
                        message = "Zitadel issued an empty access token."
                    )
                }

                android.util.Log.d(TAG, "Step 2: Verifying access with OpenWind API (GET /auth/access)...")
                // Step 2: OpenWind Post-Login Gate verification (GET /auth/access)
                when (val verification = accessApi.verifyAccess(accessToken)) {
                    is AccessVerificationResult.Success -> {
                        android.util.Log.d(TAG, "Step 2 SUCCESS: Verified tenantId=${verification.tenantId}, roles=${verification.roles}")
                        tokenStorage.saveUserSession(verification.tenantId, verification.roles)
                        _isAuthenticated.value = true
                        LoginResult.Success(
                            tenantId = verification.tenantId,
                            roles = verification.roles
                        )
                    }
                    is AccessVerificationResult.Denied -> {
                        android.util.Log.e(TAG, "Step 2 DENIED: code=${verification.code.name}, message=${verification.message}")
                        appAuth.clearLocalSession()
                        _isAuthenticated.value = false
                        LoginResult.Error(
                            code = verification.code.name,
                            message = verification.message
                        )
                    }
                    is AccessVerificationResult.NetworkError -> {
                        android.util.Log.e(TAG, "Step 2 NETWORK_ERROR: message=${verification.message}", verification.cause)
                        appAuth.clearLocalSession()
                        _isAuthenticated.value = false
                        LoginResult.Error(
                            code = "NETWORK_ERROR",
                            message = verification.message,
                            cause = verification.cause
                        )
                    }
                    is AccessVerificationResult.ServerError -> {
                        android.util.Log.e(TAG, "Step 2 SERVER_ERROR_${verification.statusCode}: message=${verification.message}")
                        appAuth.clearLocalSession()
                        _isAuthenticated.value = false
                        LoginResult.Error(
                            code = "SERVER_ERROR_${verification.statusCode}",
                            message = verification.message
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "OpenWindAuth"
    }

    override suspend fun getValidAccessToken(): String? {
        return appAuth.getFreshAccessToken()
    }

    override fun getTenantId(): String? = tokenStorage.getTenantId()

    override fun getRoles(): List<String> = tokenStorage.getRoles()

    override fun logout() {
        appAuth.clearLocalSession()
        tokenStorage.clear()
        _isAuthenticated.value = false
    }
}
