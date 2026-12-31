package com.openwind.app.feature.record

import com.openwind.app.core.record.model.*
import com.openwind.app.core.record.repository.RecordRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecordsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeRecordRepository
    private lateinit var viewModel: RecordsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeRecordRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadRecords_success_updatesUiStateWithWorkflowsAndCounts() = runTest {
        val wf1 = WorkflowRecordItem(
            id = "wf-1",
            name = "Expense Approval",
            slug = "expense-approval",
            entityTypeId = "et-1",
            isActive = true,
            accessibleTicketCount = 3
        )
        val wf2 = WorkflowRecordItem(
            id = "wf-2",
            name = "Support Ticket Lifecycle",
            slug = "support-ticket-lifecycle",
            entityTypeId = "et-2",
            isActive = false,
            accessibleTicketCount = 0
        )
        fakeRepository.workflowsList = listOf(wf1, wf2)
        fakeRepository.myTickets = MyTicketsData(
            parentTickets = listOf(
                MyTicketParent(id = "p-1", workflowId = "wf-1", accessReason = AccessReason.ASSIGNED)
            )
        )

        viewModel = RecordsViewModel(fakeRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(2, state.allWorkflows.size)
        assertEquals(2, state.displayedWorkflows.size)
        assertEquals(2, state.totalWorkflowsCount)

        // Verify filter counts
        assertEquals(2, state.filterCounts["all"])
        assertEquals(1, state.filterCounts["active"])
        assertEquals(1, state.filterCounts["assigned"])
    }

    @Test
    fun onSearchQueryChanged_filtersDisplayedWorkflows() = runTest {
        val wf1 = WorkflowRecordItem(id = "wf-1", name = "Expense Approval", slug = "expense-approval", entityTypeId = "et-1")
        val wf2 = WorkflowRecordItem(id = "wf-2", name = "Order Fulfillment", slug = "order-fulfillment", entityTypeId = "et-2")
        fakeRepository.workflowsList = listOf(wf1, wf2)

        viewModel = RecordsViewModel(fakeRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onSearchQueryChanged("expense")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("expense", state.searchQuery)
        assertEquals(1, state.displayedWorkflows.size)
        assertEquals("Expense Approval", state.displayedWorkflows[0].name)

        // Clear search
        viewModel.onSearchQueryChanged("")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.displayedWorkflows.size)
    }

    @Test
    fun onFilterSelected_filtersByChip() = runTest {
        val wf1 = WorkflowRecordItem(id = "wf-1", name = "Expense Approval", slug = "expense", entityTypeId = "et-1", isActive = true)
        val wf2 = WorkflowRecordItem(id = "wf-2", name = "Old Archive", slug = "archive", entityTypeId = "et-2", isActive = false)
        fakeRepository.workflowsList = listOf(wf1, wf2)

        viewModel = RecordsViewModel(fakeRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        // Filter by "Active"
        viewModel.onFilterSelected("active")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("active", state.selectedFilter)
        assertEquals(1, state.displayedWorkflows.size)
        assertEquals("Expense Approval", state.displayedWorkflows[0].name)
    }

    @Test
    fun loadRecords_unauthorized_setsSessionExpiredError() = runTest {
        fakeRepository.resultOverride = RecordResult.Unauthorized

        viewModel = RecordsViewModel(fakeRepository)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.errorMessage)
        assertTrue(state.errorMessage!!.contains("session has expired", ignoreCase = true))
    }

    // ── Test Fakes ────────────────────────────────────────────────────────────

    private class FakeRecordRepository : RecordRepository {
        var workflowsList = listOf<WorkflowRecordItem>()
        var myTickets: MyTicketsData? = null
        var resultOverride: RecordResult<List<WorkflowRecordItem>>? = null

        override val workflows: StateFlow<List<WorkflowRecordItem>>
            get() = MutableStateFlow(workflowsList)

        override val myTicketsData: StateFlow<MyTicketsData?>
            get() = MutableStateFlow(myTickets)

        override val users: StateFlow<List<TenantUser>>
            get() = MutableStateFlow(emptyList())

        override suspend fun getRecords(forceRefresh: Boolean): RecordResult<List<WorkflowRecordItem>> {
            return resultOverride ?: RecordResult.Success(workflowsList)
        }

        override suspend fun getWorkflowRecords(
            workflowId: String,
            entityTypeId: String,
            forceRefresh: Boolean
        ): RecordResult<List<EntityRecordItem>> {
            return RecordResult.Success(emptyList())
        }

        override suspend fun executeTransition(
            entityId: String,
            transitionId: String,
            comment: String?
        ): RecordResult<Boolean> {
            return RecordResult.Success(true)
        }

        override suspend fun getUsers(forceRefresh: Boolean): RecordResult<List<TenantUser>> {
            return RecordResult.Success(emptyList())
        }

        override suspend fun getTicketDetails(entityId: String): RecordResult<EntityRecordItem> {
            return RecordResult.Success(EntityRecordItem(entityId))
        }

        override suspend fun createTicket(input: CreateTicketInput): RecordResult<EntityRecordItem> {
            return RecordResult.Success(EntityRecordItem("tick-1", title = input.title))
        }

        override suspend fun updateTicket(entityId: String, input: UpdateTicketInput): RecordResult<EntityRecordItem> {
            return RecordResult.Success(EntityRecordItem(entityId, title = input.title ?: "Ticket"))
        }

        override suspend fun getTicketTransitions(entityId: String): RecordResult<List<TicketTransition>> {
            return RecordResult.Success(emptyList())
        }

        override suspend fun getTicketComments(entityId: String): RecordResult<List<TicketComment>> {
            return RecordResult.Success(emptyList())
        }

        override suspend fun addTicketComment(entityId: String, text: String): RecordResult<TicketComment> {
            return RecordResult.Success(TicketComment("c-1", text))
        }

        override suspend fun getChildTickets(parentId: String, forceRefresh: Boolean): RecordResult<List<EntityRecordItem>> {
            return RecordResult.Success(emptyList())
        }

        override suspend fun createChildTicket(input: CreateChildTicketInput): RecordResult<EntityRecordItem> {
            return RecordResult.Success(EntityRecordItem("sub-1", title = input.title, parentId = input.parentId))
        }
    }
}
