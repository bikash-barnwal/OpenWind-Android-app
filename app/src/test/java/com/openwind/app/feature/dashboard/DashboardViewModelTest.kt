package com.openwind.app.feature.dashboard

import android.content.Intent
import com.openwind.app.core.auth.model.LoginResult
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.dashboard.model.*
import com.openwind.app.core.dashboard.repository.DashboardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeDashboardRepository
    private lateinit var fakeAuthRepository: FakeAuthRepository
    private lateinit var viewModel: DashboardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeDashboardRepository()
        fakeAuthRepository = FakeAuthRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testInitialLoad_success_populatesUiStateMetrics() = runTest {
        val now = System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val in3Days = sdf.format(Date(now + 3 * 24 * 3600 * 1000L))
        val overdueDate = sdf.format(Date(now - 2 * 24 * 3600 * 1000L))

        val dashboardData = DashboardData(
            workflows = listOf(
                WorkflowBreakdown("wf-1", "Inspection", emptyList(), 4),
                WorkflowBreakdown("wf-2", "Maintenance", emptyList(), 3)
            ),
            tickets = TicketsSection(
                items = listOf(
                    TicketSummary("t-1", "tp-1", "Blade", "wf-1", "Inspection", "Open", "Ticket 1", in3Days, false),
                    TicketSummary("t-2", "tp-1", "Blade", "wf-1", "Inspection", "In Progress", "Ticket 2", overdueDate, true)
                ),
                totalQualifying = 2
            ),
            dueDates = DueDatesSection(
                items = listOf(
                    DueDateItem("t-1", "tp-1", "Blade", "wf-1", "Ticket 1", in3Days, false),
                    DueDateItem("t-2", "tp-1", "Blade", "wf-1", "Ticket 2", overdueDate, true)
                ),
                totalQualifying = 2
            ),
            slaRisk = SlaRiskSection(
                items = listOf(
                    SlaRiskItem("t-2", "tp-1", "Blade", "Ticket 2", "wf-1", "In Progress", 10.0)
                ),
                totalQualifying = 1
            )
        )
        fakeRepository.resultToReturn = DashboardResult.Success(dashboardData)

        viewModel = DashboardViewModel(fakeRepository, fakeAuthRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)

        // Workflows sum = 4 + 3 = 7
        assertEquals(7, state.myTicketsCount)
        assertEquals(1, state.overdueCount)
        assertEquals(1, state.dueThisWeekCount)
        assertEquals(1, state.atSlaRiskCount)
        assertEquals(2, state.tickets.size)
        assertEquals(7, state.workloadCount)
        assertEquals("Workflow executions", state.workloadLabel)
    }

    @Test
    fun testInitialLoad_error_setsErrorMessage() = runTest {
        fakeRepository.resultToReturn = DashboardResult.Error("Network failure", code = "IO_ERROR")

        viewModel = DashboardViewModel(fakeRepository, fakeAuthRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Network failure", state.errorMessage)
    }

    @Test
    fun testInitialLoad_unauthorized_setsSessionExpiredMessage() = runTest {
        fakeRepository.resultToReturn = DashboardResult.Unauthorized

        viewModel = DashboardViewModel(fakeRepository, fakeAuthRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Your session has expired. Please sign in again.", state.errorMessage)
    }

    @Test
    fun testRefresh_triggersReloadWithForceRefresh() = runTest {
        fakeRepository.resultToReturn = DashboardResult.Success(DashboardData())

        viewModel = DashboardViewModel(fakeRepository, fakeAuthRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, fakeRepository.callCount)
        assertFalse(fakeRepository.lastForceRefresh)

        viewModel.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, fakeRepository.callCount)
        assertTrue(fakeRepository.lastForceRefresh)
    }

    private class FakeDashboardRepository : DashboardRepository {
        var resultToReturn: DashboardResult = DashboardResult.Success(DashboardData())
        var callCount = 0
        var lastForceRefresh = false
        override val dashboardData: StateFlow<DashboardData?> = MutableStateFlow(null)

        override suspend fun getDashboardData(forceRefresh: Boolean): DashboardResult {
            callCount++
            lastForceRefresh = forceRefresh
            return resultToReturn
        }
    }

    private class FakeAuthRepository : AuthRepository {
        override val isAuthenticated: StateFlow<Boolean> = MutableStateFlow(true)
        override suspend fun prepareLoginIntent(): Intent = Intent()
        override fun getAuthorizationUrl(): String = ""
        override suspend fun handleAuthRedirect(intent: Intent?): LoginResult = LoginResult.Success("tenant-1", listOf("admin"))
        override suspend fun getValidAccessToken(): String? = "token"
        override fun getTenantId(): String? = "tenant-1"
        override fun getRoles(): List<String> = listOf("admin")
        override fun logout() {}
    }
}
