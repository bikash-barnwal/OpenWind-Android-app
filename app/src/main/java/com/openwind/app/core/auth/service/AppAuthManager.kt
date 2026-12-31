package com.openwind.app.core.auth.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.openwind.app.core.auth.config.AuthConfig
import com.openwind.app.core.auth.model.AuthTokens
import com.openwind.app.core.auth.storage.TokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.openid.appauth.AppAuthConfiguration
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.TokenRequest
import net.openid.appauth.TokenResponse
import net.openid.appauth.connectivity.ConnectionBuilder
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed class TokenExchangeResult {
    data class Success(val tokens: AuthTokens) : TokenExchangeResult()
    data object UserCancelled : TokenExchangeResult()
    data class Error(val code: String?, val message: String, val cause: Throwable? = null) : TokenExchangeResult()
}

/**
 * Interface abstracting AppAuth operations for testability and loose coupling.
 */
interface AppAuthOperations {
    suspend fun createAuthorizationIntent(): Intent
    fun getAuthorizationUrl(): String
    suspend fun handleAuthorizationResponse(intent: Intent?): TokenExchangeResult
    suspend fun getFreshAccessToken(): String?
    fun clearLocalSession()
}

/**
 * ConnectionBuilder supporting both HTTPS and HTTP connections.
 *
 * AppAuth's default builder (DefaultConnectionBuilder) strictly forbids HTTP connections,
 * throwing IllegalArgumentException ("only https connections are permitted") when testing
 * against local development instances (e.g., http://10.0.2.2:8080 or http://localhost:8080).
 */
object OpenWindConnectionBuilder : ConnectionBuilder {
    private val CONNECTION_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(15).toInt()
    private val READ_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(10).toInt()

    override fun openConnection(uri: Uri): HttpURLConnection {
        val scheme = uri.scheme
        require("https".equals(scheme, ignoreCase = true) || "http".equals(scheme, ignoreCase = true)) {
            "Only https or http connections are permitted, got: $scheme"
        }
        val conn = URL(uri.toString()).openConnection() as HttpURLConnection
        conn.connectTimeout = CONNECTION_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.instanceFollowRedirects = false
        return conn
    }
}

/**
 * Manager encapsulating AppAuth-Android operations:
 * - OIDC discovery document retrieval with manual fallback
 * - Authorization code request building with PKCE
 * - System browser / Chrome Custom Tabs intent generation
 * - Authorization response and exception parsing
 * - Token exchange request execution
 * - Concurrency-safe token refresh using Mutex
 * - AuthState persistence and restore
 */
class AppAuthManager(
    private val context: Context,
    private val tokenStorage: TokenStorage,
    private val configProvider: () -> AuthConfig = { AuthConfig.current() }
) : AppAuthOperations {

    private val authService: AuthorizationService by lazy {
        val appAuthConfig = AppAuthConfiguration.Builder()
            .setConnectionBuilder(OpenWindConnectionBuilder)
            .build()
        AuthorizationService(context.applicationContext, appAuthConfig)
    }

    private val refreshMutex = Mutex()

    @Volatile
    private var authState: AuthState = restoreAuthState()

    private fun restoreAuthState(): AuthState {
        val json = tokenStorage.getAuthStateJson()
        return if (!json.isNullOrBlank()) {
            try {
                AuthState.jsonDeserialize(json)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to deserialize persisted AuthState, resetting", e)
                AuthState()
            }
        } else {
            AuthState()
        }
    }

    private fun persistAuthState() {
        tokenStorage.saveAuthStateJson(authState.jsonSerializeString())
    }

    /**
     * Resolves Zitadel OIDC service configuration using discovery document,
     * falling back to Zitadel's standard OAuth2 endpoints if discovery fails.
     */
    /**
     * Resolves Zitadel OIDC service configuration.
     * Uses Zitadel's standard OAuth2 endpoints directly to ensure instantaneous,
     * non-blocking Intent generation without pre-flight network delays.
     */
    fun buildServiceConfiguration(config: AuthConfig): AuthorizationServiceConfiguration {
        val base = config.issuerUrl.trimEnd('/')
        return AuthorizationServiceConfiguration(
            Uri.parse("$base/oauth/v2/authorize"),
            Uri.parse("$base/oauth/v2/token")
        )
    }

    /**
     * Optional discovery document fetcher for environments requiring dynamic discovery.
     */
    suspend fun fetchServiceConfiguration(): AuthorizationServiceConfiguration {
        val config = configProvider()
        val issuerUri = Uri.parse(config.issuerUrl)

        if (!config.useDiscovery) {
            return buildServiceConfiguration(config)
        }

        return suspendCancellableCoroutine { continuation ->
            try {
                AuthorizationServiceConfiguration.fetchFromIssuer(
                    issuerUri,
                    { serviceConfig, ex ->
                        if (serviceConfig != null) {
                            continuation.resume(serviceConfig)
                        } else {
                            Log.w(TAG, "Discovery from ${config.issuerUrl} failed (${ex?.message}), using standard endpoints")
                            continuation.resume(buildServiceConfiguration(config))
                        }
                    },
                    OpenWindConnectionBuilder
                )
            } catch (e: Exception) {
                Log.w(TAG, "Exception during discovery fetch from ${config.issuerUrl}: ${e.message}, using standard endpoints", e)
                continuation.resume(buildServiceConfiguration(config))
            }
        }
    }

    @Volatile
    private var lastAuthRequest: AuthorizationRequest? = null

    /**
     * Prepares and caches the AuthorizationRequest with PKCE verifier.
     */
    fun prepareAuthorizationRequest(): AuthorizationRequest {
        val config = configProvider()
        val serviceConfig = buildServiceConfiguration(config)

        val authRequestBuilder = AuthorizationRequest.Builder(
            serviceConfig,
            config.clientId,
            ResponseTypeValues.CODE,
            Uri.parse(config.redirectUri)
        ).setScopes(config.scopes)
         .setPrompt("login") // Matches web app userManager.signinRedirect({ prompt: "login" })

        // Add audience parameter if configured for Zitadel API access
        if (!config.audience.isNullOrBlank()) {
            authRequestBuilder.setAdditionalParameters(mapOf("audience" to config.audience))
        }

        // AppAuth automatically generates PKCE code verifier and code challenge (RFC 7636 S256)
        val authRequest = authRequestBuilder.build()
        lastAuthRequest = authRequest
        return authRequest
    }

    /**
     * Returns the full Zitadel authorization URL with PKCE parameters for in-app WebView authentication.
     */
    override fun getAuthorizationUrl(): String {
        return prepareAuthorizationRequest().toUri().toString()
    }

    /**
     * Creates an Intent to launch the Zitadel login page in Custom Tabs or system browser with PKCE.
     */
    override suspend fun createAuthorizationIntent(): Intent {
        val authRequest = prepareAuthorizationRequest()

        return withContext(Dispatchers.Main) {
            authService.getAuthorizationRequestIntent(authRequest)
        }
    }

    /**
     * Handles the callback intent from either the in-app WebView, Chrome Custom Tabs, or system deep-link.
     */
    override suspend fun handleAuthorizationResponse(intent: Intent?): TokenExchangeResult {
        if (intent == null) {
            Log.d(TAG, "handleAuthorizationResponse: received null intent (user cancelled or closed)")
            return TokenExchangeResult.UserCancelled
        }

        val uri = intent.data
        Log.d(TAG, "handleAuthorizationResponse: received intent with data=$uri, extras=${intent.extras?.keySet()}")
        if (uri != null) {
            val queryParams = try {
                uri.queryParameterNames.joinToString(", ") { "$it=${uri.getQueryParameter(it)}" }
            } catch (e: Exception) {
                uri.query ?: "none"
            }
            Log.d(TAG, "handleAuthorizationResponse: URI query parameters: $queryParams")
        }

        // 1. Parse exception from extras or directly from redirect URI if error parameter is present
        val exception = if (intent.hasExtra(AuthorizationException.EXTRA_EXCEPTION)) {
            AuthorizationException.fromIntent(intent)
        } else if (uri != null && uri.getQueryParameter("error") != null) {
            AuthorizationException.fromOAuthRedirect(uri)
        } else {
            null
        }

        if (exception != null) {
            Log.e(TAG, "handleAuthorizationResponse exception: type=${exception.type}, code=${exception.code}, error=${exception.error}, desc=${exception.errorDescription}", exception)
            return if (exception.type == AuthorizationException.TYPE_GENERAL_ERROR &&
                exception.code == AuthorizationException.GeneralErrors.USER_CANCELED_AUTH_FLOW.code
            ) {
                TokenExchangeResult.UserCancelled
            } else {
                TokenExchangeResult.Error(
                    code = exception.error ?: "AUTH_EXCEPTION",
                    message = exception.errorDescription ?: exception.message ?: "Authentication failed",
                    cause = exception
                )
            }
        }

        // 2. Parse response from EXTRA_RESPONSE or build from URI using cached lastAuthRequest (containing PKCE verifier)
        val response = if (intent.hasExtra(AuthorizationResponse.EXTRA_RESPONSE)) {
            AuthorizationResponse.fromIntent(intent)
        } else if (uri != null && lastAuthRequest != null) {
            try {
                AuthorizationResponse.Builder(lastAuthRequest!!).fromUri(uri).build()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse authorization response from URI: $uri", e)
                null
            }
        } else {
            null
        }

        if (response == null) {
            Log.e(TAG, "handleAuthorizationResponse: response is null (uri=$uri, lastAuthRequest=${lastAuthRequest != null})")
            return if (uri == null) {
                TokenExchangeResult.UserCancelled
            } else if (lastAuthRequest == null) {
                TokenExchangeResult.Error(
                    code = "MISSING_AUTH_REQUEST",
                    message = "Authorization request state was lost. Please retry sign in."
                )
            } else {
                TokenExchangeResult.Error(
                    code = "INVALID_RESPONSE",
                    message = "Failed to parse authorization response from: $uri"
                )
            }
        }

        Log.d(TAG, "handleAuthorizationResponse: parsed auth code successfully (state=${response.state}, code=${response.authorizationCode?.take(8)}...)")

        // Update authState with the authorization response
        authState.update(response, null)
        persistAuthState()

        // Exchange authorization code for tokens
        return exchangeAuthorizationCode(response)
    }

    private suspend fun exchangeAuthorizationCode(response: AuthorizationResponse): TokenExchangeResult {
        val tokenRequest = response.createTokenExchangeRequest()
        Log.d(TAG, "exchangeAuthorizationCode: calling token endpoint ${tokenRequest.configuration.tokenEndpoint} for client ${tokenRequest.clientId}")

        return suspendCancellableCoroutine { continuation ->
            authService.performTokenRequest(tokenRequest) { tokenResponse, authException ->
                authState.update(tokenResponse, authException)
                persistAuthState()

                if (tokenResponse != null) {
                    Log.d(TAG, "exchangeAuthorizationCode SUCCESS: accessToken received (${tokenResponse.accessToken?.take(15)}...), idToken=${tokenResponse.idToken != null}, refreshToken=${tokenResponse.refreshToken != null}")
                    val tokens = AuthTokens(
                        accessToken = tokenResponse.accessToken.orEmpty(),
                        idToken = tokenResponse.idToken,
                        refreshToken = tokenResponse.refreshToken,
                        accessTokenExpirationTime = tokenResponse.accessTokenExpirationTime
                    )
                    continuation.resume(TokenExchangeResult.Success(tokens))
                } else {
                    Log.e(TAG, "exchangeAuthorizationCode FAILED: error=${authException?.error}, desc=${authException?.errorDescription}, message=${authException?.message}", authException)
                    continuation.resume(
                        TokenExchangeResult.Error(
                            code = authException?.error,
                            message = authException?.errorDescription
                                ?: authException?.message
                                ?: "Token exchange failed",
                            cause = authException
                        )
                    )
                }
            }
        }
    }

    /**
     * Concurrency-safe access token retrieval with automatic token refresh.
     */
    override suspend fun getFreshAccessToken(): String? = refreshMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!authState.isAuthorized) {
                return@withContext null
            }

            if (!authState.needsTokenRefresh && !authState.accessToken.isNullOrBlank()) {
                return@withContext authState.accessToken
            }

            val refreshToken = authState.refreshToken
            if (refreshToken.isNullOrBlank()) {
                Log.w(TAG, "Access token expired and no refresh token is available")
                return@withContext null
            }

            suspendCancellableCoroutine { continuation ->
                val refreshRequest = authState.createTokenRefreshRequest()
                authService.performTokenRequest(refreshRequest) { tokenResponse, authException ->
                    authState.update(tokenResponse, authException)
                    persistAuthState()

                    if (tokenResponse != null && !tokenResponse.accessToken.isNullOrBlank()) {
                        continuation.resume(tokenResponse.accessToken)
                    } else {
                        Log.e(TAG, "Token refresh failed: ${authException?.message}")
                        continuation.resume(null)
                    }
                }
            }
        }
    }

    fun getAccessToken(): String? = authState.accessToken

    fun getIdToken(): String? = authState.idToken

    fun getRefreshToken(): String? = authState.refreshToken

    fun isAuthorized(): Boolean = authState.isAuthorized

    override fun clearLocalSession() {
        authState = AuthState()
        tokenStorage.clear()
    }

    fun dispose() {
        authService.dispose()
    }

    companion object {
        private const val TAG = "OpenWindAuth"
    }
}
