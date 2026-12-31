package com.openwind.app.core.record.api

import com.openwind.app.core.record.model.AccessReason
import com.openwind.app.core.record.model.RecordResult
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.test.runTest

class RecordApiClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var apiClient: RecordApiClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val baseUrl = mockWebServer.url("/").toString()
        apiClient = RecordApiClient(
            baseUrlProvider = { baseUrl },
            client = OkHttpClient.Builder().build()
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun getWorkflows_success_parsesJsonCorrectly() = runTest {
        val json = """
            {
              "data": [
                {
                  "id": "wf-101",
                  "name": "Expense Approval",
                  "entityTypeId": "et-201",
                  "initialState": "Draft",
                  "recordCount": 5,
                  "isActive": true,
                  "states": [
                    { "id": "st-1", "name": "Draft", "label": "Draft", "color": "#6366F1", "isTerminal": false, "sortOrder": 0 },
                    { "id": "st-2", "name": "Approved", "label": "Approved", "color": "#10B981", "isTerminal": true, "sortOrder": 1 }
                  ],
                  "transitions": [
                    { "id": "tr-1", "fromState": "Draft", "toState": "Approved", "label": "Approve" }
                  ]
                }
              ]
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val result = apiClient.getWorkflows("test-token")
        assertTrue(result is RecordResult.Success)

        val workflows = (result as RecordResult.Success).data
        assertEquals(1, workflows.size)
        val wf = workflows[0]
        assertEquals("wf-101", wf.id)
        assertEquals("Expense Approval", wf.name)
        assertEquals("expense-approval", wf.slug)
        assertEquals("et-201", wf.entityTypeId)
        assertEquals(5, wf.recordCount)
        assertEquals(2, wf.states.size)
        assertEquals(1, wf.transitionCount)
        assertEquals("money", wf.iconKey)
    }

    @Test
    fun getMyTickets_success_parsesAggregatedData() = runTest {
        val json = """
            {
              "data": {
                "workflows": [
                  {
                    "workflowId": "wf-101",
                    "workflowName": "Expense Approval",
                    "workflowSlug": "expense-approval",
                    "entityTypeId": "et-201",
                    "accessibleTicketCount": 7,
                    "transitionCount": 3,
                    "states": [
                      { "name": "Draft", "label": "Draft", "color": "#6366F1" }
                    ]
                  }
                ],
                "parentTickets": [
                  {
                    "id": "ticket-1",
                    "workflowId": "wf-101",
                    "accessReason": "assigned"
                  },
                  {
                    "id": "ticket-2",
                    "workflowId": "wf-101",
                    "accessReason": "creator"
                  }
                ],
                "childTickets": [
                  { "workflowId": "wf-101" }
                ]
              }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val result = apiClient.getMyTickets("test-token")
        assertTrue(result is RecordResult.Success)

        val data = (result as RecordResult.Success).data
        assertEquals(1, data.workflows.size)
        assertEquals(7, data.workflows[0].accessibleTicketCount)
        assertEquals(2, data.parentTickets.size)
        assertEquals(AccessReason.ASSIGNED, data.parentTickets[0].accessReason)
        assertEquals(AccessReason.CREATOR, data.parentTickets[1].accessReason)
        assertTrue(data.childWorkflowIds.contains("wf-101"))
    }

    @Test
    fun getWorkflows_unauthorized_returnsUnauthorized() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        val result = apiClient.getWorkflows("expired-token")
        assertTrue(result is RecordResult.Unauthorized)
    }

    @Test
    fun getWorkflows_serverError_returnsErrorWithCode() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(500).setBody("Server failure"))

        val result = apiClient.getWorkflows("test-token")
        assertTrue(result is RecordResult.Error)
        val error = result as RecordResult.Error
        assertEquals("SERVER_ERROR_500", error.code)
    }

    @Test
    fun executeTransition_success_returnsTrue() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"data": {"success": true}}""")
        )

        val result = apiClient.executeTransition("test-token", "rec-1", "tr-1", "Done")
        assertTrue(result is RecordResult.Success)
        assertTrue((result as RecordResult.Success).data)

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("POST", recordedRequest.method)
        assertTrue(recordedRequest.path!!.contains("/entities/rec-1/transitions"))
    }

    @Test
    fun getUsers_success_parsesJsonCorrectly() = runTest {
        val json = """
            {
              "data": [
                {
                  "userId": "usr-1",
                  "email": "user1@example.com",
                  "displayName": "User One"
                },
                {
                  "userId": "usr-2",
                  "email": "user2@example.com",
                  "displayName": "User Two"
                }
              ]
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val result = apiClient.getUsers("test-token")
        assertTrue(result is RecordResult.Success)

        val users = (result as RecordResult.Success).data
        assertEquals(2, users.size)
        assertEquals("usr-1", users[0].userId)
        assertEquals("User One", users[0].displayName)
        assertEquals("user1@example.com", users[0].email)
    }

    @Test
    fun createTicket_success_sendsCorrectPayload() = runTest {
        val json = """
            {
              "data": {
                "id": "new-ticket-1",
                "title": "Fix hydraulic pressure",
                "currentState": "Pending",
                "severity": "high"
              }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val input = com.openwind.app.core.record.model.CreateTicketInput(
            title = "Fix hydraulic pressure",
            entityTypeId = "et-1",
            workflowId = "wf-1",
            currentState = "Pending",
            assignedTo = "usr-1",
            severity = "high",
            dueDate = "2026-11-01T12:00:00.000Z",
            remark = "Priority task"
        )

        val result = apiClient.createTicket("test-token", input)
        assertTrue(result is RecordResult.Success)
        val created = (result as RecordResult.Success).data
        assertEquals("new-ticket-1", created.id)
        assertEquals("Fix hydraulic pressure", created.title)

        val request = mockWebServer.takeRequest()
        assertEquals("POST", request.method)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"entityTypeId\":\"et-1\""))
        assertTrue(body.contains("\"severity\":\"high\""))
    }

    @Test
    fun getTicketTransitions_success_parsesData() = runTest {
        val json = """
            {
              "data": [
                {
                  "id": "tr-10",
                  "fromState": "Draft",
                  "toState": "In Review",
                  "label": "Submit for Review",
                  "requiresComment": false
                }
              ]
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val result = apiClient.getTicketTransitions("test-token", "rec-1")
        assertTrue(result is RecordResult.Success)
        val transitions = (result as RecordResult.Success).data
        assertEquals(1, transitions.size)
        assertEquals("tr-10", transitions[0].id)
        assertEquals("Submit for Review", transitions[0].label)
    }

    @Test
    fun getChildTickets_success_parsesData() = runTest {
        val json = """
            {
              "data": [
                {
                  "id": "child-1",
                  "parentId": "parent-1",
                  "currentState": "Open",
                  "severity": "medium",
                  "fields": { "title": "Subtask Alpha" }
                }
              ]
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val result = apiClient.getChildTickets("test-token", "parent-1")
        assertTrue(result is RecordResult.Success)
        val children = (result as RecordResult.Success).data
        assertEquals(1, children.size)
        assertEquals("child-1", children[0].id)
        assertEquals("Subtask Alpha", children[0].title)
        assertEquals("parent-1", children[0].parentId)
    }

    @Test
    fun createChildTicket_success_sendsPayloadAndParsesResponse() = runTest {
        val json = """
            {
              "data": {
                "instance": {
                  "id": "child-2",
                  "currentState": "Draft",
                  "severity": "low",
                  "fields": { "title": "Subtask Beta" }
                }
              }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody(json)
        )

        val input = com.openwind.app.core.record.model.CreateChildTicketInput(
            parentId = "parent-1",
            entityTypeId = "et-1",
            title = "Subtask Beta",
            dueDate = "2026-11-15T23:59:59.000Z",
            severity = "low"
        )

        val result = apiClient.createChildTicket("test-token", input)
        assertTrue(result is RecordResult.Success)
        val child = (result as RecordResult.Success).data
        assertEquals("child-2", child.id)
        assertEquals("Subtask Beta", child.title)
        assertEquals("parent-1", child.parentId)

        val request = mockWebServer.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/entities/parent-1/children", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"title\":\"Subtask Beta\""))
    }
}
