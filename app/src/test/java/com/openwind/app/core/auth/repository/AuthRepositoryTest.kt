package com.openwind.app.core.auth.repository

import android.content.Intent
import com.openwind.app.core.auth.api.OpenWindAccessApi
import com.openwind.app.core.auth.model.AccessErrorCode
import com.openwind.app.core.auth.model.AccessVerificationResult
import com.openwind.app.core.auth.model.AuthTokens
import com.openwind.app.core.auth.model.LoginResult
import com.openwind.app.core.auth.service.AppAuthOperations
import com.openwind.app.core.auth.service.TokenExchangeResult
import com.openwind.app.core.auth.storage.InMemoryTokenStorage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthRepositoryTest {

    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeAppAuth: FakeAppAuthOperations
    private lateinit var fakeAccessApi: FakeOpenWindAccessApi
    private lateinit var repository: AuthRepositoryImpl

    @Before
    fun setUp() {
        tokenStorage = InMemoryTokenStorage()
        fakeAppAuth = FakeAppAuthOperations()
        fakeAccessApi = FakeOpenWindAccessApi()
        repository = AuthRepositoryImpl(fakeAppAuth, fakeAccessApi, tokenStorage)
    }

    @Test
    fun testLoginSuccess_BothZitadelAndOpenWindAllow() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens(
                accessToken = "valid_access_token",
                idToken = "valid_id_token",
                refreshToken = "valid_refresh_token",
                accessTokenExpirationTime = System.currentTimeMillis() + 3600000
            )
        )
        fakeAccessApi.verificationResult = AccessVerificationResult.Success(
            tenantId = "00000000-0000-0000-0000-000000000001",
            roles = listOf("user", "admin")
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue("Expected LoginResult.Success, got $result", result is LoginResult.Success)
        val success = result as LoginResult.Success
        assertEquals("00000000-0000-0000-0000-000000000001", success.tenantId)
        assertEquals(listOf("user", "admin"), success.roles)

        assertTrue(repository.isAuthenticated.value)
        assertEquals("00000000-0000-0000-0000-000000000001", tokenStorage.getTenantId())
        assertEquals(listOf("user", "admin"), tokenStorage.getRoles())
    }

    @Test
    fun testLoginUserCancelled() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.UserCancelled

        val result = repository.handleAuthRedirect(null)

        assertTrue("Expected LoginResult.Cancelled, got $result", result is LoginResult.Cancelled)
        assertFalse(repository.isAuthenticated.value)
        assertNull(tokenStorage.getTenantId())
    }

    @Test
    fun testLoginAuthErrorFromZitadel() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Error(
            code = "access_denied",
            message = "User declined consent"
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue("Expected LoginResult.Error, got $result", result is LoginResult.Error)
        val error = result as LoginResult.Error
        assertEquals("access_denied", error.code)
        assertEquals("User declined consent", error.message)
        assertFalse(repository.isAuthenticated.value)
    }

    @Test
    fun testLoginEmptyAccessTokenFromZitadel() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens(accessToken = "", idToken = null, refreshToken = null, accessTokenExpirationTime = null)
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue(result is LoginResult.Error)
        assertEquals("EMPTY_TOKEN", (result as LoginResult.Error).code)
        assertFalse(repository.isAuthenticated.value)
    }

    @Test
    fun testOpenWindAccessDenied_NoRole_RejectsAndClearsSession() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens("valid_token", null, null, null)
        )
        fakeAccessApi.verificationResult = AccessVerificationResult.Denied(
            code = AccessErrorCode.NO_ROLE,
            message = "Your account hasn't been given access to OpenWind. Ask your organisation's admin."
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue("Expected LoginResult.Error(NO_ROLE), got $result", result is LoginResult.Error)
        val error = result as LoginResult.Error
        assertEquals(AccessErrorCode.NO_ROLE.name, error.code)
        assertFalse("User must not be authenticated", repository.isAuthenticated.value)
        assertTrue("Local session must be cleared", fakeAppAuth.wasSessionCleared)
    }

    @Test
    fun testOpenWindAccessDenied_TenantSuspended_RejectsAndClearsSession() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens("valid_token", null, null, null)
        )
        fakeAccessApi.verificationResult = AccessVerificationResult.Denied(
            code = AccessErrorCode.TENANT_SUSPENDED,
            message = "This account has been suspended. Please contact support."
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue(result is LoginResult.Error)
        val error = result as LoginResult.Error
        assertEquals(AccessErrorCode.TENANT_SUSPENDED.name, error.code)
        assertFalse(repository.isAuthenticated.value)
        assertTrue(fakeAppAuth.wasSessionCleared)
    }

    @Test
    fun testOpenWindAccessDenied_TenantTrialExpired() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens("valid_token", null, null, null)
        )
        fakeAccessApi.verificationResult = AccessVerificationResult.Denied(
            code = AccessErrorCode.TENANT_TRIAL_EXPIRED,
            message = "Trial expired"
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue(result is LoginResult.Error)
        assertEquals(AccessErrorCode.TENANT_TRIAL_EXPIRED.name, (result as LoginResult.Error).code)
        assertFalse(repository.isAuthenticated.value)
    }

    @Test
    fun testOpenWindNetworkError_FailsLoginCleanly() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens("valid_token", null, null, null)
        )
        fakeAccessApi.verificationResult = AccessVerificationResult.NetworkError(
            message = "Network timeout"
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue(result is LoginResult.Error)
        assertEquals("NETWORK_ERROR", (result as LoginResult.Error).code)
        assertFalse(repository.isAuthenticated.value)
    }

    @Test
    fun testOpenWindServerError_500() = runBlocking {
        fakeAppAuth.exchangeResult = TokenExchangeResult.Success(
            AuthTokens("valid_token", null, null, null)
        )
        fakeAccessApi.verificationResult = AccessVerificationResult.ServerError(
            statusCode = 500,
            message = "Internal Server Error"
        )

        val result = repository.handleAuthRedirect(null)

        assertTrue(result is LoginResult.Error)
        assertEquals("SERVER_ERROR_500", (result as LoginResult.Error).code)
        assertFalse(repository.isAuthenticated.value)
    }

    @Test
    fun testTokenRefresh_returnsFreshToken() = runBlocking {
        fakeAppAuth.freshAccessToken = "refreshed_access_token_123"

        val token = repository.getValidAccessToken()

        assertEquals("refreshed_access_token_123", token)
    }

    @Test
    fun testLogout_ClearsStateAndSession() {
        tokenStorage.saveUserSession("tenant-1", listOf("user"))
        tokenStorage.saveAuthStateJson("existing_auth_state")

        repository.logout()

        assertFalse(repository.isAuthenticated.value)
        assertNull(tokenStorage.getTenantId())
        assertEquals(emptyList<String>(), tokenStorage.getRoles())
        assertTrue(fakeAppAuth.wasSessionCleared)
    }
}

// Fakes for testing
class FakeAppAuthOperations : AppAuthOperations {
    var exchangeResult: TokenExchangeResult = TokenExchangeResult.UserCancelled
    var freshAccessToken: String? = null
    var wasSessionCleared = false

    override suspend fun createAuthorizationIntent(): Intent {
        return Intent()
    }

    override fun getAuthorizationUrl(): String {
        return "https://owzitadel.rokkalabs.com/oauth/v2/authorize"
    }

    override suspend fun handleAuthorizationResponse(intent: Intent?): TokenExchangeResult {
        return exchangeResult
    }

    override suspend fun getFreshAccessToken(): String? {
        return freshAccessToken
    }

    override fun clearLocalSession() {
        wasSessionCleared = true
    }
}

class FakeOpenWindAccessApi : OpenWindAccessApi {
    var verificationResult: AccessVerificationResult = AccessVerificationResult.Success("default_tenant", listOf("user"))

    override suspend fun verifyAccess(accessToken: String): AccessVerificationResult {
        return verificationResult
    }
}
