package com.openwind.app.core.auth.api

import com.openwind.app.core.auth.model.AccessErrorCode
import com.openwind.app.core.auth.model.AccessVerificationResult
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class OpenWindAccessApiClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var apiClient: OpenWindAccessApiClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()

        apiClient = OpenWindAccessApiClient(
            baseUrlProvider = { mockWebServer.url("/").toString() },
            client = okHttpClient
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun testAccessAllowed_200_returnsSuccess() = runBlocking {
        val successJson = """
            {
                "data": {
                    "allowed": true,
                    "tenantId": "00000000-0000-0000-0000-000000000001",
                    "roles": ["user", "admin"]
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(successJson)
        )

        val result = apiClient.verifyAccess("valid_jwt_token")

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("/auth/access", recordedRequest.path)
        assertEquals("Bearer valid_jwt_token", recordedRequest.getHeader("Authorization"))
        assertEquals("application/json", recordedRequest.getHeader("Accept"))

        assertTrue("Expected Success result, got $result", result is AccessVerificationResult.Success)
        val success = result as AccessVerificationResult.Success
        assertEquals("00000000-0000-0000-0000-000000000001", success.tenantId)
        assertEquals(listOf("user", "admin"), success.roles)
    }

    @Test
    fun testAccessDisallowed_200_returnsDenied() = runBlocking {
        val disallowedJson = """
            {
                "data": {
                    "allowed": false,
                    "tenantId": "00000000-0000-0000-0000-000000000001",
                    "roles": []
                },
                "message": "User access has been revoked."
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(disallowedJson)
        )

        val result = apiClient.verifyAccess("valid_jwt_token")

        assertTrue("Expected Denied result, got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.ACCESS_NOT_ALLOWED, denied.code)
        assertEquals("User access has been revoked.", denied.message)
    }

    @Test
    fun testMissingOrInvalidToken_401_returnsUnauthorized() = runBlocking {
        val unauthorizedJson = """
            {
                "error": "UNAUTHORIZED",
                "message": "Missing token"
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody(unauthorizedJson)
        )

        val result = apiClient.verifyAccess("invalid_or_expired_token")

        assertTrue("Expected Denied(UNAUTHORIZED), got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.UNAUTHORIZED, denied.code)
        assertEquals("Missing token", denied.message)
    }

    @Test
    fun testNoRole_403_returnsNoRole() = runBlocking {
        val noRoleJson = """
            {
                "error": "NO_ROLE",
                "message": "Your account hasn't been given access to OpenWind. Ask your organisation's admin."
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/json")
                .setBody(noRoleJson)
        )

        val result = apiClient.verifyAccess("jwt_with_no_roles")

        assertTrue("Expected Denied(NO_ROLE), got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.NO_ROLE, denied.code)
        assertEquals("Your account hasn't been given access to OpenWind. Ask your organisation's admin.", denied.message)
    }

    @Test
    fun testTenantSuspended_403_returnsTenantSuspended() = runBlocking {
        val suspendedJson = """
            {
                "error": "TENANT_SUSPENDED",
                "message": "This account has been suspended. Please contact support."
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/json")
                .setBody(suspendedJson)
        )

        val result = apiClient.verifyAccess("jwt_suspended_tenant")

        assertTrue("Expected Denied(TENANT_SUSPENDED), got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.TENANT_SUSPENDED, denied.code)
        assertEquals("This account has been suspended. Please contact support.", denied.message)
    }

    @Test
    fun testTenantTrialExpired_403_returnsTenantTrialExpired() = runBlocking {
        val expiredJson = """
            {
                "error": "TENANT_TRIAL_EXPIRED",
                "message": "Your sandbox trial has expired."
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/json")
                .setBody(expiredJson)
        )

        val result = apiClient.verifyAccess("jwt_expired_trial")

        assertTrue("Expected Denied(TENANT_TRIAL_EXPIRED), got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.TENANT_TRIAL_EXPIRED, denied.code)
    }

    @Test
    fun testTenantNotFound_404_returnsTenantNotFound() = runBlocking {
        val notFoundJson = """
            {
                "error": "TENANT_NOT_FOUND",
                "message": "Not found"
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setHeader("Content-Type", "application/json")
                .setBody(notFoundJson)
        )

        val result = apiClient.verifyAccess("jwt_unmapped_org")

        assertTrue("Expected Denied(TENANT_NOT_FOUND), got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.TENANT_NOT_FOUND, denied.code)
    }

    @Test
    fun testRateLimited_429_returnsRateLimited() = runBlocking {
        val rateLimitedJson = """
            {
                "error": "RATE_LIMITED",
                "message": "Too many requests"
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Content-Type", "application/json")
                .setBody(rateLimitedJson)
        )

        val result = apiClient.verifyAccess("jwt_spammer")

        assertTrue("Expected Denied(RATE_LIMITED), got $result", result is AccessVerificationResult.Denied)
        val denied = result as AccessVerificationResult.Denied
        assertEquals(AccessErrorCode.RATE_LIMITED, denied.code)
    }

    @Test
    fun testInternalServerError_500_returnsServerError() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"INTERNAL_SERVER_ERROR","message":"Database failure"}""")
        )

        val result = apiClient.verifyAccess("jwt_test")

        assertTrue("Expected ServerError(500), got $result", result is AccessVerificationResult.ServerError)
        val serverError = result as AccessVerificationResult.ServerError
        assertEquals(500, serverError.statusCode)
    }

    @Test
    fun testMalformedJson_returnsServerError() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("not-a-json-payload")
        )

        val result = apiClient.verifyAccess("jwt_test")

        assertTrue("Expected ServerError on malformed json, got $result", result is AccessVerificationResult.ServerError)
    }
}
