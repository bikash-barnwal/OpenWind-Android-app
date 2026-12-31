package com.openwind.app.feature.login

import android.content.Intent
import com.openwind.app.core.auth.model.LoginResult
import com.openwind.app.core.auth.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeAuthRepository
    private lateinit var viewModel: LoginViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeAuthRepository()
        viewModel = LoginViewModel(fakeRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testInitialState() {
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isLoginInProgress)
        assertFalse(state.isAuthenticated)
        assertNull(state.errorMessage)
        assertNull(state.errorCode)
    }

    @Test
    fun testStartLogin_SetsLoadingAndLaunchesIntent() = runTest {
        var launchedIntent: Intent? = null

        viewModel.startLogin { intent ->
            launchedIntent = intent
        }

        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(launchedIntent != null)
        val state = viewModel.uiState.value
        assertTrue(state.isLoginInProgress)
        assertEquals("Waiting for user authentication...", state.loadingMessage)
    }

    @Test
    fun testPreventDuplicateLoginLaunch() = runTest {
        var launchCount = 0

        viewModel.startLogin { launchCount++ }
        // Second call while first is in progress
        viewModel.startLogin { launchCount++ }

        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, launchCount)
    }

    @Test
    fun testHandleAuthSuccess_TriggersOnSuccessAndUpdatesState() = runTest {
        fakeRepository.loginResult = LoginResult.Success(
            tenantId = "00000000-0000-0000-0000-000000000001",
            roles = listOf("user")
        )

        var successCallbackCalled = false

        viewModel.handleAuthResult(null) {
            successCallbackCalled = true
        }

        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(successCallbackCalled)
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isLoginInProgress)
        assertTrue(state.isAuthenticated)
        assertNull(state.errorMessage)
    }

    @Test
    fun testHandleAuthCancelled_ResetsCleanlyWithoutError() = runTest {
        fakeRepository.loginResult = LoginResult.Cancelled

        var successCallbackCalled = false

        viewModel.handleAuthResult(null) {
            successCallbackCalled = true
        }

        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(successCallbackCalled)
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isLoginInProgress)
        assertFalse(state.isAuthenticated)
        assertNull(state.errorMessage)
        assertNull(state.errorCode)
    }

    @Test
    fun testHandleAuthError_SetsErrorMessageAndCode() = runTest {
        fakeRepository.loginResult = LoginResult.Error(
            code = "NO_ROLE",
            message = "Your account hasn't been given access to OpenWind."
        )

        viewModel.handleAuthResult(null) {}

        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isLoginInProgress)
        assertFalse(state.isAuthenticated)
        assertEquals("NO_ROLE", state.errorCode)
        assertEquals("Your account hasn't been given access to OpenWind.", state.errorMessage)
    }

    @Test
    fun testClearError_ResetsErrorFields() = runTest {
        fakeRepository.loginResult = LoginResult.Error(
            code = "TENANT_SUSPENDED",
            message = "Account suspended"
        )
        viewModel.handleAuthResult(null) {}
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.clearError()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertNull(state.errorCode)
    }
}

class FakeAuthRepository : AuthRepository {
    private val _isAuthenticated = MutableStateFlow(false)
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated

    var loginResult: LoginResult = LoginResult.Cancelled
    var intentToReturn: Intent = Intent()

    override suspend fun prepareLoginIntent(): Intent = intentToReturn

    override fun getAuthorizationUrl(): String = "https://owzitadel.rokkalabs.com/oauth/v2/authorize"

    override suspend fun handleAuthRedirect(intent: Intent?): LoginResult = loginResult

    override suspend fun getValidAccessToken(): String? = "fake_access_token"

    override fun getTenantId(): String? = "fake_tenant_id"

    override fun getRoles(): List<String> = listOf("user")

    override fun logout() {
        _isAuthenticated.value = false
    }
}
