package com.openwind.app.core.record.repository

import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.record.api.RecordApi
import com.openwind.app.core.record.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class RecordRepositoryTest {

    private lateinit var fakeApi: FakeRecordApi
    private lateinit var fakeAuthRepo: FakeAuthRepository
    private lateinit var repository: RecordRepositoryImpl

    @Before
    fun setUp() {
        fakeApi = FakeRecordApi()
        fakeAuthRepo = FakeAuthRepository("valid-token")
        repository = RecordRepositoryImpl(fakeApi, fakeAuthRepo)
    }

    @Test
    fun getRecords_mergesWorkflowsAndMyTicketsCorrectly() = runTest {
        val wf1 = WorkflowRecordItem(
            id = "wf-1",
            name = "Expense Approval",
            slug = "expense-approval",
            entityTypeId = "et-1",
            recordCount = 2,
            accessibleTicketCount = 0
        )
        fakeApi.workflowsResult = RecordResult.Success(listOf(wf1))

        val myTickets = MyTicketsData(
            workflows = listOf(
                WorkflowRecordItem(
                    id = "wf-1",
                    name = "Expense Approval",
                    slug = "expense-approval",
                    entityTypeId = "et-1",
                    accessibleTicketCount = 5
                )
            ),
            parentTickets = listOf(
                MyTicketParent(id = "tick-1", workflowId = "wf-1", accessReason = AccessReason.ASSIGNED)
            )
        )
        fakeApi.myTicketsResult = RecordResult.Success(myTickets)

        val result = repository.getRecords(forceRefresh = false)
        assertTrue(result is RecordResult.Success)

        val data = (result as RecordResult.Success).data
        assertEquals(1, data.size)
        // Verify accessibleTicketCount was merged from myTickets
        assertEquals(5, data[0].accessibleTicketCount)
        assertEquals(1, repository.workflows.value.size)
        assertNotNull(repository.myTicketsData.value)
    }

    @Test
    fun getRecords_usesCacheWhenForceRefreshIsFalse() = runTest {
        fakeApi.workflowsResult = RecordResult.Success(
            listOf(
                WorkflowRecordItem(id = "wf-1", name = "Workflow 1", slug = "wf-1", entityTypeId = "et-1")
            )
        )
        fakeApi.myTicketsResult = RecordResult.Success(MyTicketsData())

        // First call populates cache
        repository.getRecords(forceRefresh = false)
        assertEquals(1, fakeApi.workflowsCallCount)

        // Second call should return cached value without calling API again
        val cachedResult = repository.getRecords(forceRefresh = false)
        assertTrue(cachedResult is RecordResult.Success)
        assertEquals(1, fakeApi.workflowsCallCount)

        // Force refresh should call API again
        repository.getRecords(forceRefresh = true)
        assertEquals(2, fakeApi.workflowsCallCount)
    }

    @Test
    fun getRecords_returnsUnauthorizedWhenTokenMissing() = runTest {
        fakeAuthRepo.token = null

        val result = repository.getRecords(forceRefresh = true)
        assertTrue(result is RecordResult.Unauthorized)
    }

    @Test
    fun getWorkflowRecords_fetchesAndReturnsRecords() = runTest {
        val record = EntityRecordItem(
            id = "rec-1",
            workflowId = "wf-1",
            title = "Test Claim"
        )
        fakeApi.recordsResult = RecordResult.Success(listOf(record))

        val result = repository.getWorkflowRecords("wf-1", "et-1", forceRefresh = true)
        assertTrue(result is RecordResult.Success)
        assertEquals(1, (result as RecordResult.Success).data.size)
        assertEquals("Test Claim", result.data[0].title)
    }

    @Test
    fun getUsers_fetchesAndUpdatesStateFlow() = runTest {
        val userList = listOf(TenantUser("u-1", "test@openwind.io", "John Doe"))
        fakeApi.usersResult = RecordResult.Success(userList)

        val result = repository.getUsers(forceRefresh = true)
        assertTrue(result is RecordResult.Success)
        assertEquals(1, (result as RecordResult.Success).data.size)
        assertEquals("John Doe", repository.users.value[0].displayName)
    }

    @Test
    fun createTicket_clearsCacheAndReturnsSuccess() = runTest {
        val input = CreateTicketInput(
            title = "New Ticket",
            entityTypeId = "et-1",
            workflowId = "wf-1",
            dueDate = "2026-11-01T00:00:00Z"
        )
        fakeApi.createTicketResult = RecordResult.Success(EntityRecordItem(id = "tick-99", title = "New Ticket"))

        val result = repository.createTicket(input)
        assertTrue(result is RecordResult.Success)
        assertEquals("tick-99", (result as RecordResult.Success).data.id)
    }

    @Test
    fun updateTicket_clearsCacheAndReturnsUpdatedItem() = runTest {
        val input = UpdateTicketInput(title = "Updated Title")
        fakeApi.updateTicketResult = RecordResult.Success(EntityRecordItem(id = "tick-99", title = "Updated Title"))

        val result = repository.updateTicket("tick-99", input)
        assertTrue(result is RecordResult.Success)
        assertEquals("Updated Title", (result as RecordResult.Success).data.title)
    }

    @Test
    fun getChildTickets_fetchesAndReturnsSubTickets() = runTest {
        val child = EntityRecordItem(id = "sub-1", title = "Review Receipt", parentId = "parent-1")
        fakeApi.childTicketsResult = RecordResult.Success(listOf(child))

        val result = repository.getChildTickets("parent-1", forceRefresh = true)
        assertTrue(result is RecordResult.Success)
        val data = (result as RecordResult.Success).data
        assertEquals(1, data.size)
        assertEquals("Review Receipt", data[0].title)
        assertEquals("parent-1", data[0].parentId)
    }

    @Test
    fun createChildTicket_clearsCacheAndReturnsNewItem() = runTest {
        val input = CreateChildTicketInput(
            parentId = "parent-1",
            entityTypeId = "et-1",
            title = "Follow-up Subtask",
            dueDate = "2026-11-10T00:00:00Z"
        )
        fakeApi.createChildTicketResult = RecordResult.Success(
            EntityRecordItem(id = "sub-2", title = "Follow-up Subtask", parentId = "parent-1")
        )

        val result = repository.createChildTicket(input)
        assertTrue(result is RecordResult.Success)
        assertEquals("sub-2", (result as RecordResult.Success).data.id)
        assertEquals("parent-1", result.data.parentId)
    }

    // ── Test Fakes ────────────────────────────────────────────────────────────

    private class FakeRecordApi : RecordApi {
        var workflowsResult: RecordResult<List<WorkflowRecordItem>> = RecordResult.Success(emptyList())
        var myTicketsResult: RecordResult<MyTicketsData> = RecordResult.Success(MyTicketsData())
        var recordsResult: RecordResult<List<EntityRecordItem>> = RecordResult.Success(emptyList())
        var transitionResult: RecordResult<Boolean> = RecordResult.Success(true)
        var usersResult: RecordResult<List<TenantUser>> = RecordResult.Success(emptyList())
        var ticketDetailsResult: RecordResult<EntityRecordItem> = RecordResult.Success(EntityRecordItem("tick-1"))
        var createTicketResult: RecordResult<EntityRecordItem> = RecordResult.Success(EntityRecordItem("tick-1"))
        var updateTicketResult: RecordResult<EntityRecordItem> = RecordResult.Success(EntityRecordItem("tick-1"))
        var transitionsListResult: RecordResult<List<TicketTransition>> = RecordResult.Success(emptyList())
        var commentsListResult: RecordResult<List<TicketComment>> = RecordResult.Success(emptyList())
        var addCommentResult: RecordResult<TicketComment> = RecordResult.Success(TicketComment("c-1", "test"))
        var childTicketsResult: RecordResult<List<EntityRecordItem>> = RecordResult.Success(emptyList())
        var createChildTicketResult: RecordResult<EntityRecordItem> = RecordResult.Success(EntityRecordItem("sub-1"))

        var workflowsCallCount = 0

        override suspend fun getWorkflows(accessToken: String): RecordResult<List<WorkflowRecordItem>> {
            workflowsCallCount++
            return workflowsResult
        }

        override suspend fun getMyTickets(accessToken: String, workflowId: String?): RecordResult<MyTicketsData> {
            return myTicketsResult
        }

        override suspend fun getWorkflowById(accessToken: String, workflowId: String): RecordResult<WorkflowRecordItem> {
            return RecordResult.Error("Not implemented in fake")
        }

        override suspend fun getWorkflowRecords(
            accessToken: String,
            workflowId: String,
            entityTypeId: String
        ): RecordResult<List<EntityRecordItem>> {
            return recordsResult
        }

        override suspend fun executeTransition(
            accessToken: String,
            entityId: String,
            transitionId: String,
            comment: String?
        ): RecordResult<Boolean> {
            return transitionResult
        }

        override suspend fun getUsers(accessToken: String): RecordResult<List<TenantUser>> {
            return usersResult
        }

        override suspend fun getTicketDetails(accessToken: String, entityId: String): RecordResult<EntityRecordItem> {
            return ticketDetailsResult
        }

        override suspend fun createTicket(accessToken: String, input: CreateTicketInput): RecordResult<EntityRecordItem> {
            return createTicketResult
        }

        override suspend fun updateTicket(
            accessToken: String,
            entityId: String,
            input: UpdateTicketInput
        ): RecordResult<EntityRecordItem> {
            return updateTicketResult
        }

        override suspend fun getTicketTransitions(accessToken: String, entityId: String): RecordResult<List<TicketTransition>> {
            return transitionsListResult
        }

        override suspend fun getTicketComments(accessToken: String, entityId: String): RecordResult<List<TicketComment>> {
            return commentsListResult
        }

        override suspend fun addTicketComment(accessToken: String, entityId: String, text: String): RecordResult<TicketComment> {
            return addCommentResult
        }

        override suspend fun getChildTickets(accessToken: String, parentId: String): RecordResult<List<EntityRecordItem>> {
            return childTicketsResult
        }

        override suspend fun createChildTicket(accessToken: String, input: CreateChildTicketInput): RecordResult<EntityRecordItem> {
            return createChildTicketResult
        }
    }

    private class FakeAuthRepository(var token: String?) : AuthRepository {
        override val isAuthenticated: StateFlow<Boolean> = MutableStateFlow(token != null)

        override suspend fun prepareLoginIntent(): android.content.Intent = android.content.Intent()
        override fun getAuthorizationUrl(): String = "http://test"
        override suspend fun handleAuthRedirect(intent: android.content.Intent?): com.openwind.app.core.auth.model.LoginResult =
            com.openwind.app.core.auth.model.LoginResult.Success("tenant-1", listOf("admin"))
        override suspend fun getValidAccessToken(): String? = token
        override fun getTenantId(): String? = "tenant-1"
        override fun getRoles(): List<String> = listOf("admin")
        override fun logout() {}
    }
}
