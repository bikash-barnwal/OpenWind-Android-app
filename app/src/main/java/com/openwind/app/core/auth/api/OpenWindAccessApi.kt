package com.openwind.app.core.auth.api

import com.openwind.app.core.auth.config.AuthConfig
import com.openwind.app.core.auth.model.AccessErrorCode
import com.openwind.app.core.auth.model.AccessVerificationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * Contract for verifying Zitadel access tokens with OpenWind's GET /auth/access gate.
 */
interface OpenWindAccessApi {
    suspend fun verifyAccess(accessToken: String): AccessVerificationResult
}

/**
 * Production implementation of [OpenWindAccessApi] using OkHttp.
 *
 * Calls:
 *   GET {baseUrl}/auth/access
 *   Authorization: Bearer <accessToken>
 *   Accept: application/json
 */
class OpenWindAccessApiClient(
    private val baseUrlProvider: () -> String = { AuthConfig.current().openWindApiBaseUrl },
    private val client: OkHttpClient = defaultOkHttpClient()
) : OpenWindAccessApi {

    override suspend fun verifyAccess(accessToken: String): AccessVerificationResult {
        return withContext(Dispatchers.IO) {
            val base = normalizeUrl(baseUrlProvider())
            val url = if (base.contains("rokkalabs.com") && !base.endsWith("/api")) {
                "$base/api/auth/access"
            } else {
                "$base/auth/access"
            }
            android.util.Log.d(TAG, "Calling OpenWind access verification at URL: $url with token: ${accessToken.take(15)}...")
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    android.util.Log.d(TAG, "OpenWind API returned HTTP ${response.code}: $body")
                    handleResponse(response.code, body)
                }
            } catch (e: SocketTimeoutException) {
                android.util.Log.e(TAG, "Network timeout calling $url", e)
                AccessVerificationResult.NetworkError("Network request timed out. Please check your connection and retry.", e)
            } catch (e: UnknownHostException) {
                android.util.Log.e(TAG, "Unknown host calling $url", e)
                AccessVerificationResult.NetworkError("Cannot resolve server host. Verify backend URL and network connectivity.", e)
            } catch (e: IOException) {
                android.util.Log.e(TAG, "IO error calling $url: ${e.message}", e)
                AccessVerificationResult.NetworkError("Network connection failure: ${e.localizedMessage ?: "Unknown network error"}", e)
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Unexpected error calling $url: ${e.message}", e)
                AccessVerificationResult.ServerError(-1, "Unexpected error verifying access: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    internal fun handleResponse(statusCode: Int, bodyString: String?): AccessVerificationResult {
        if (bodyString.isNullOrBlank()) {
            return if (statusCode in 200..299) {
                AccessVerificationResult.ServerError(statusCode, "Empty response received from OpenWind server.")
            } else {
                AccessVerificationResult.ServerError(statusCode, "Server returned HTTP $statusCode with empty body.")
            }
        }

        val json = try {
            JSONObject(bodyString)
        } catch (e: JSONException) {
            return AccessVerificationResult.ServerError(statusCode, "Malformed JSON response from OpenWind server.")
        }

        return when (statusCode) {
            200 -> {
                val dataObj = json.optJSONObject("data")
                if (dataObj == null) {
                    return AccessVerificationResult.ServerError(200, "Response missing data object.")
                }
                val allowed = dataObj.optBoolean("allowed", false)
                val tenantId = dataObj.optString("tenantId", "")
                val rolesJson = dataObj.optJSONArray("roles")
                val roles = mutableListOf<String>()
                if (rolesJson != null) {
                    for (i in 0 until rolesJson.length()) {
                        roles.add(rolesJson.optString(i))
                    }
                }

                if (allowed) {
                    AccessVerificationResult.Success(tenantId = tenantId, roles = roles)
                } else {
                    AccessVerificationResult.Denied(
                        code = AccessErrorCode.ACCESS_NOT_ALLOWED,
                        message = json.optString("message", "Access to OpenWind is not permitted for this account.")
                    )
                }
            }
            401 -> {
                val message = json.optString("message", "Session is invalid or expired. Please sign in again.")
                AccessVerificationResult.Denied(
                    code = AccessErrorCode.UNAUTHORIZED,
                    message = message
                )
            }
            403 -> {
                val errorCodeStr = json.optString("error", "")
                val message = json.optString("message", "Access forbidden.")
                when (errorCodeStr) {
                    "NO_ROLE" -> AccessVerificationResult.Denied(
                        code = AccessErrorCode.NO_ROLE,
                        message = if (message.isNotBlank()) message else "Your account hasn't been given access to OpenWind. Ask your organisation's admin."
                    )
                    "TENANT_SUSPENDED" -> AccessVerificationResult.Denied(
                        code = AccessErrorCode.TENANT_SUSPENDED,
                        message = if (message.isNotBlank()) message else "This account has been suspended. Please contact support."
                    )
                    "TENANT_TRIAL_EXPIRED" -> AccessVerificationResult.Denied(
                        code = AccessErrorCode.TENANT_TRIAL_EXPIRED,
                        message = if (message.isNotBlank()) message else "Your organization's trial has expired."
                    )
                    else -> AccessVerificationResult.Denied(
                        code = AccessErrorCode.ACCESS_NOT_ALLOWED,
                        message = message
                    )
                }
            }
            404 -> {
                val errorCodeStr = json.optString("error", "")
                val message = json.optString("message", "Account or organisation not found.")
                if (errorCodeStr == "TENANT_NOT_FOUND") {
                    AccessVerificationResult.Denied(
                        code = AccessErrorCode.TENANT_NOT_FOUND,
                        message = message
                    )
                } else {
                    AccessVerificationResult.ServerError(404, message)
                }
            }
            429 -> {
                val message = json.optString("message", "Too many requests. Please wait and try again shortly.")
                AccessVerificationResult.Denied(
                    code = AccessErrorCode.RATE_LIMITED,
                    message = message
                )
            }
            in 500..599 -> {
                val message = json.optString("message", "OpenWind server encountered an internal error (HTTP $statusCode).")
                AccessVerificationResult.ServerError(statusCode, message)
            }
            else -> {
                val message = json.optString("message", "Unexpected server response code: $statusCode")
                AccessVerificationResult.ServerError(statusCode, message)
            }
        }
    }

    private fun normalizeUrl(url: String): String {
        return url.trimEnd('/')
    }

    companion object {
        private const val TAG = "OpenWindAuth"

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
        }
    }
}
