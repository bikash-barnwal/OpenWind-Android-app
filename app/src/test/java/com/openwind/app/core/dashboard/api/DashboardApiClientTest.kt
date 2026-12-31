package com.openwind.app.core.dashboard.api

import com.openwind.app.core.dashboard.model.DashboardResult
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class DashboardApiClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var apiClient: DashboardApiClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()

        apiClient = DashboardApiClient(
            baseUrlProvider = { mockWebServer.url("/").toString() },
            client = okHttpClient
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun testGetMyView_200_returnsFullDashboardData() = runBlocking {
        val jsonPayload = """
            {
                "data": {
                    "workflows": [
                        {
                            "workflowId": "wf-1",
                            "workflowName": "Turbine Inspection",
                            "total": 5,
                            "counts": [
                                { "stateId": "st-1", "stateName": "Open", "count": 3 },
                                { "stateId": "st-2", "stateName": "In Progress", "count": 2 }
                            ]
                        }
                    ],
                    "tickets": {
                        "totalQualifying": 5,
                        "unavailable": false,
                        "items": [
                            {
                                "entityId": "ent-1",
                                "entityTypeId": "type-1",
                                "entityTypeName": "Blade Issue",
                                "workflowId": "wf-1",
                                "workflowName": "Turbine Inspection",
                                "stateName": "Open",
                                "title": "Check blade crack WTG-01",
                                "dueDate": "2026-11-01T12:00:00.000Z",
                                "isOverdue": false
                            }
                        ]
                    },
                    "dueDates": {
                        "totalQualifying": 2,
                        "unavailable": false,
                        "items": [
                            {
                                "entityId": "ent-1",
                                "entityTypeId": "type-1",
                                "entityTypeName": "Blade Issue",
                                "workflowId": "wf-1",
                                "title": "Check blade crack WTG-01",
                                "dueDate": "2026-11-01T12:00:00.000Z",
                                "isOverdue": false
                            },
                            {
                                "entityId": "ent-2",
                                "entityTypeId": "type-1",
                                "entityTypeName": "Blade Issue",
                                "workflowId": "wf-1",
                                "title": "Gearbox oil leak WTG-03",
                                "dueDate": "2026-10-20T12:00:00.000Z",
                                "isOverdue": true
                            }
                        ]
                    },
                    "slaRisk": {
                        "totalQualifying": 1,
                        "unavailable": false,
                        "items": [
                            {
                                "entityId": "ent-2",
                                "entityTypeId": "type-1",
                                "entityTypeName": "Blade Issue",
                                "title": "Gearbox oil leak WTG-03",
                                "workflowId": "wf-1",
                                "stateName": "In Progress",
                                "hoursOver": 14.5
                            }
                        ]
                    },
                    "adminWorkflows": [
                        {
                            "workflowId": "wf-admin-1",
                            "workflowName": "Windfarm Maintenance",
                            "entityTypeId": "type-1"
                        }
                    ],
                    "savedViews": [
                        {
                            "id": "view-1",
                            "name": "My Open Tasks",
                            "entityTypeId": "type-1",
                            "entityTypeName": "Blade Issue"
                        }
                    ],
                    "pendingApprovals": {
                        "totalQualifying": 1,
                        "unavailable": false,
                        "items": [
                            {
                                "requestId": "req-1",
                                "entityId": "ent-1",
                                "entityTypeId": "type-1",
                                "entityTypeName": "Blade Issue",
                                "title": "Check blade crack WTG-01",
                                "requesterId": "usr-9",
                                "workflowId": "wf-1",
                                "workflowName": "Turbine Inspection",
                                "requestedLevel": "read_write",
                                "createdAt": "2026-10-26T10:00:00.000Z"
                            }
                        ]
                    }
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(jsonPayload)
        )

        val result = apiClient.getMyView("valid-test-token")

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("Bearer valid-test-token", recordedRequest.getHeader("Authorization"))
        assertEquals("application/json", recordedRequest.getHeader("Accept"))
        assertEquals("GET", recordedRequest.method)

        assertTrue(result is DashboardResult.Success)
        val data = (result as DashboardResult.Success).data

        assertEquals(1, data.workflows.size)
        assertEquals("Turbine Inspection", data.workflows[0].workflowName)
        assertEquals(5, data.workflows[0].total)
        assertEquals(2, data.workflows[0].counts.size)

        assertEquals(1, data.tickets.items.size)
        assertEquals("Check blade crack WTG-01", data.tickets.items[0].title)

        assertEquals(2, data.dueDates.items.size)
        assertTrue(data.dueDates.items[1].isOverdue)

        assertEquals(1, data.slaRisk.totalQualifying)
        assertEquals(14.5, data.slaRisk.items[0].hoursOver, 0.001)

        assertEquals(1, data.adminWorkflows.size)
        assertEquals(1, data.savedViews.size)
        assertEquals(1, data.pendingApprovals.items.size)
    }

    @Test
    fun testGetMyView_401_returnsUnauthorized() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":"UNAUTHORIZED","message":"Access token expired"}""")
        )

        val result = apiClient.getMyView("expired-token")
        assertTrue(result is DashboardResult.Unauthorized)
    }

    @Test
    fun testGetMyView_403_returnsForbiddenError() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("""{"error":"FORBIDDEN","message":"Permission denied"}""")
        )

        val result = apiClient.getMyView("token")
        assertTrue(result is DashboardResult.Error)
        assertEquals("FORBIDDEN", (result as DashboardResult.Error).code)
    }

    @Test
    fun testGetMyView_500_returnsServerError() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setBody("""{"error":"INTERNAL_SERVER_ERROR"}""")
        )

        val result = apiClient.getMyView("token")
        assertTrue(result is DashboardResult.Error)
        assertEquals("SERVER_ERROR_500", (result as DashboardResult.Error).code)
    }
}
