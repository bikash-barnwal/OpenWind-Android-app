package com.openwind.app.core.dashboard.repository

import android.content.Intent
import com.openwind.app.core.auth.model.LoginResult
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.dashboard.api.DashboardApi
import com.openwind.app.core.dashboard.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DashboardRepositoryTest {

    private lateinit var fakeApi: FakeDashboardApi
    private lateinit var fakeAuthRepo: FakeAuthRepository
    private lateinit var repository: DashboardRepositoryImpl

    @Before
    fun setUp() {
        fakeApi = FakeDashboardApi()
        fakeAuthRepo = FakeAuthRepository()
        repository = DashboardRepositoryImpl(fakeApi, fakeAuthRepo)
    }

    @Test
    fun testGetDashboardData_withValidToken_returnsSuccessAndUpdatesStateFlow() = runBlocking {
        fakeAuthRepo.validToken = "valid-token-123"
        val sampleData = DashboardData(
            workflows = listOf(WorkflowBreakdown("wf-1", "Test Workflow", emptyList(), 3))
        )
        fakeApi.resultToReturn = DashboardResult.Success(sampleData)

        val result = repository.getDashboardData()

        assertTrue(result is DashboardResult.Success)
        assertEquals(sampleData, (result as DashboardResult.Success).data)
        assertEquals(sampleData, repository.dashboardData.value)
    }

    @Test
    fun testGetDashboardData_withoutToken_returnsUnauthorized() = runBlocking {
        fakeAuthRepo.validToken = null

        val result = repository.getDashboardData()

        assertTrue(result is DashboardResult.Unauthorized)
        assertNull(repository.dashboardData.value)
    }

    @Test
    fun testGetDashboardData_cachesResultUntilForceRefresh() = runBlocking {
        fakeAuthRepo.validToken = "valid-token"
        val sampleData1 = DashboardData(workflows = listOf(WorkflowBreakdown("1", "WF 1", emptyList(), 1)))
        val sampleData2 = DashboardData(workflows = listOf(WorkflowBreakdown("2", "WF 2", emptyList(), 2)))

        fakeApi.resultToReturn = DashboardResult.Success(sampleData1)
        repository.getDashboardData(forceRefresh = false)
        assertEquals(1, fakeApi.callCount)

        // Second call with forceRefresh = false should return cached data without calling API
        fakeApi.resultToReturn = DashboardResult.Success(sampleData2)
        val cachedResult = repository.getDashboardData(forceRefresh = false)
        assertEquals(1, fakeApi.callCount)
        assertEquals(sampleData1, (cachedResult as DashboardResult.Success).data)

        // Third call with forceRefresh = true should hit API
        val refreshedResult = repository.getDashboardData(forceRefresh = true)
        assertEquals(2, fakeApi.callCount)
        assertEquals(sampleData2, (refreshedResult as DashboardResult.Success).data)
    }

    // Fakes
    private class FakeDashboardApi : DashboardApi {
        var resultToReturn: DashboardResult = DashboardResult.Success(DashboardData())
        var callCount = 0

        override suspend fun getMyView(accessToken: String): DashboardResult {
            callCount++
            return resultToReturn
        }
    }

    private class FakeAuthRepository : AuthRepository {
        var validToken: String? = "test-token"
        override val isAuthenticated: StateFlow<Boolean> = MutableStateFlow(true)

        override suspend fun prepareLoginIntent(): Intent = Intent()
        override fun getAuthorizationUrl(): String = "http://test"
        override suspend fun handleAuthRedirect(intent: Intent?): LoginResult = LoginResult.Success("tenant-1", listOf("admin"))
        override suspend fun getValidAccessToken(): String? = validToken
        override fun getTenantId(): String? = "tenant-1"
        override fun getRoles(): List<String> = listOf("admin")
        override fun logout() {}
    }
}
