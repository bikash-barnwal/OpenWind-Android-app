package com.openwind.app.core.dashboard.api

import com.openwind.app.core.auth.config.AuthConfig
import com.openwind.app.core.dashboard.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * API Contract for OpenWind Dashboard endpoints.
 * Reference: OpenWind routes/dashboard/index.ts & routes/dashboard/my-view.ts
 */
interface DashboardApi {
    suspend fun getMyView(accessToken: String): DashboardResult
}

/**
 * Production implementation of [DashboardApi] utilizing OkHttp and Android JSON parsing.
 */
class DashboardApiClient(
    private val baseUrlProvider: () -> String = { AuthConfig.current().openWindApiBaseUrl },
    private val client: OkHttpClient = defaultOkHttpClient()
) : DashboardApi {

    override suspend fun getMyView(accessToken: String): DashboardResult {
        return withContext(Dispatchers.IO) {
            val base = normalizeUrl(baseUrlProvider())
            val url = if (base.contains("rokkalabs.com") && !base.endsWith("/api")) {
                "$base/api/dashboard/my-view"
            } else {
                "$base/dashboard/my-view"
            }

            android.util.Log.d(TAG, "Fetching dashboard data from: $url")

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string()
                    android.util.Log.d(TAG, "Dashboard API returned HTTP ${response.code}")
                    handleResponse(response.code, bodyString)
                }
            } catch (e: SocketTimeoutException) {
                android.util.Log.e(TAG, "Network timeout calling $url", e)
                DashboardResult.Error(
                    message = "Network request timed out. Please check your connection and retry.",
                    code = "TIMEOUT",
                    cause = e
                )
            } catch (e: UnknownHostException) {
                android.util.Log.e(TAG, "Unknown host calling $url", e)
                DashboardResult.Error(
                    message = "Cannot resolve server host. Please verify network connectivity.",
                    code = "UNKNOWN_HOST",
                    cause = e
                )
            } catch (e: IOException) {
                android.util.Log.e(TAG, "IO error calling $url: ${e.message}", e)
                DashboardResult.Error(
                    message = "Network connection failure: ${e.localizedMessage ?: "Unknown error"}",
                    code = "IO_ERROR",
                    cause = e
                )
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Unexpected error calling $url: ${e.message}", e)
                DashboardResult.Error(
                    message = "Unexpected error fetching dashboard: ${e.localizedMessage ?: "Unknown error"}",
                    code = "UNEXPECTED",
                    cause = e
                )
            }
        }
    }

    internal fun handleResponse(statusCode: Int, bodyString: String?): DashboardResult {
        when (statusCode) {
            401 -> return DashboardResult.Unauthorized
            in 200..299 -> {
                if (bodyString.isNullOrBlank()) {
                    return DashboardResult.Error(
                        message = "Empty response from server",
                        code = "EMPTY_RESPONSE"
                    )
                }
                return try {
                    val root = JSONObject(bodyString)
                    val dataObj = root.optJSONObject("data") ?: root
                    val dashboardData = parseDashboardData(dataObj)
                    DashboardResult.Success(dashboardData)
                } catch (e: JSONException) {
                    android.util.Log.e(TAG, "Failed to parse dashboard JSON", e)
                    DashboardResult.Error(
                        message = "Malformed response format from server: ${e.message}",
                        code = "JSON_PARSE_ERROR",
                        cause = e
                    )
                }
            }
            403 -> return DashboardResult.Error(
                message = "Access forbidden. You do not have permission to view this dashboard.",
                code = "FORBIDDEN"
            )
            404 -> return DashboardResult.Error(
                message = "Dashboard endpoint not found on server.",
                code = "NOT_FOUND"
            )
            in 500..599 -> return DashboardResult.Error(
                message = "Server encountered an internal error (HTTP $statusCode).",
                code = "SERVER_ERROR_$statusCode"
            )
            else -> return DashboardResult.Error(
                message = "Unexpected server response (HTTP $statusCode).",
                code = "HTTP_$statusCode"
            )
        }
    }

    internal fun parseDashboardData(dataObj: JSONObject): DashboardData {
        // 1. Workflows
        val workflowsList = mutableListOf<WorkflowBreakdown>()
        val workflowsArray = dataObj.optJSONArray("workflows") ?: JSONArray()
        for (i in 0 until workflowsArray.length()) {
            val wObj = workflowsArray.optJSONObject(i) ?: continue
            val workflowId = wObj.optString("workflowId", "")
            val workflowName = wObj.optString("workflowName", "")
            val total = wObj.optInt("total", 0)

            val countsList = mutableListOf<WorkflowStateCount>()
            val countsArray = wObj.optJSONArray("counts") ?: JSONArray()
            for (j in 0 until countsArray.length()) {
                val cObj = countsArray.optJSONObject(j) ?: continue
                countsList.add(
                    WorkflowStateCount(
                        stateId = cObj.optString("stateId", ""),
                        stateName = cObj.optString("stateName", ""),
                        count = cObj.optInt("count", 0)
                    )
                )
            }
            workflowsList.add(
                WorkflowBreakdown(
                    workflowId = workflowId,
                    workflowName = workflowName,
                    counts = countsList,
                    total = total
                )
            )
        }

        // 2. Tickets
        val ticketsObj = dataObj.optJSONObject("tickets")
        val ticketItems = mutableListOf<TicketSummary>()
        var ticketsTotal = 0
        var ticketsUnavailable = false
        if (ticketsObj != null) {
            ticketsTotal = ticketsObj.optInt("totalQualifying", 0)
            ticketsUnavailable = ticketsObj.optBoolean("unavailable", false)
            val itemsArray = ticketsObj.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                val tObj = itemsArray.optJSONObject(i) ?: continue
                ticketItems.add(
                    TicketSummary(
                        entityId = tObj.optString("entityId", ""),
                        entityTypeId = tObj.optString("entityTypeId", ""),
                        entityTypeName = tObj.optString("entityTypeName", ""),
                        workflowId = tObj.optString("workflowId").takeIf { !tObj.isNull("workflowId") && it.isNotBlank() },
                        workflowName = tObj.optString("workflowName").takeIf { !tObj.isNull("workflowName") && it.isNotBlank() },
                        stateName = tObj.optString("stateName", ""),
                        title = tObj.optString("title", "Untitled Ticket"),
                        dueDate = tObj.optString("dueDate").takeIf { !tObj.isNull("dueDate") && it.isNotBlank() },
                        isOverdue = tObj.optBoolean("isOverdue", false),
                        assignedTo = tObj.optString("assignedTo").takeIf { !tObj.isNull("assignedTo") && it.isNotBlank() },
                        assignedToName = tObj.optString("assignedToName").takeIf { !tObj.isNull("assignedToName") && it.isNotBlank() }
                    )
                )
            }
        }

        // 3. DueDates
        val dueDatesObj = dataObj.optJSONObject("dueDates")
        val dueItems = mutableListOf<DueDateItem>()
        var dueTotal = 0
        var dueUnavailable = false
        if (dueDatesObj != null) {
            dueTotal = dueDatesObj.optInt("totalQualifying", 0)
            dueUnavailable = dueDatesObj.optBoolean("unavailable", false)
            val itemsArray = dueDatesObj.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                val dObj = itemsArray.optJSONObject(i) ?: continue
                dueItems.add(
                    DueDateItem(
                        entityId = dObj.optString("entityId", ""),
                        entityTypeId = dObj.optString("entityTypeId", ""),
                        entityTypeName = dObj.optString("entityTypeName", ""),
                        workflowId = dObj.optString("workflowId").takeIf { !dObj.isNull("workflowId") && it.isNotBlank() },
                        title = dObj.optString("title", "Untitled"),
                        dueDate = dObj.optString("dueDate", ""),
                        isOverdue = dObj.optBoolean("isOverdue", false)
                    )
                )
            }
        }

        // 4. SlaRisk
        val slaObj = dataObj.optJSONObject("slaRisk")
        val slaItems = mutableListOf<SlaRiskItem>()
        var slaTotal = 0
        var slaUnavailable = false
        if (slaObj != null) {
            slaTotal = slaObj.optInt("totalQualifying", 0)
            slaUnavailable = slaObj.optBoolean("unavailable", false)
            val itemsArray = slaObj.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                val sObj = itemsArray.optJSONObject(i) ?: continue
                slaItems.add(
                    SlaRiskItem(
                        entityId = sObj.optString("entityId", ""),
                        entityTypeId = sObj.optString("entityTypeId", ""),
                        entityTypeName = sObj.optString("entityTypeName", ""),
                        title = sObj.optString("title", ""),
                        workflowId = sObj.optString("workflowId", ""),
                        stateName = sObj.optString("stateName", ""),
                        hoursOver = sObj.optDouble("hoursOver", 0.0)
                    )
                )
            }
        }

        // 5. AdminWorkflows
        val adminWfsList = mutableListOf<AdminWorkflow>()
        val adminWfsArray = dataObj.optJSONArray("adminWorkflows") ?: JSONArray()
        for (i in 0 until adminWfsArray.length()) {
            val aObj = adminWfsArray.optJSONObject(i) ?: continue
            adminWfsList.add(
                AdminWorkflow(
                    workflowId = aObj.optString("workflowId", ""),
                    workflowName = aObj.optString("workflowName", ""),
                    entityTypeId = aObj.optString("entityTypeId", "")
                )
            )
        }

        // 6. SavedViews
        val savedViewsList = mutableListOf<SavedViewSummary>()
        val savedViewsArray = dataObj.optJSONArray("savedViews") ?: JSONArray()
        for (i in 0 until savedViewsArray.length()) {
            val vObj = savedViewsArray.optJSONObject(i) ?: continue
            savedViewsList.add(
                SavedViewSummary(
                    id = vObj.optString("id", ""),
                    name = vObj.optString("name", ""),
                    entityTypeId = vObj.optString("entityTypeId", ""),
                    entityTypeName = vObj.optString("entityTypeName", "")
                )
            )
        }

        // 7. PendingApprovals
        val pendingObj = dataObj.optJSONObject("pendingApprovals")
        val pendingItems = mutableListOf<PendingApprovalItem>()
        var pendingTotal = 0
        var pendingUnavailable = false
        if (pendingObj != null) {
            pendingTotal = pendingObj.optInt("totalQualifying", 0)
            pendingUnavailable = pendingObj.optBoolean("unavailable", false)
            val itemsArray = pendingObj.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                val pObj = itemsArray.optJSONObject(i) ?: continue
                pendingItems.add(
                    PendingApprovalItem(
                        requestId = pObj.optString("requestId", ""),
                        entityId = pObj.optString("entityId", ""),
                        entityTypeId = pObj.optString("entityTypeId", ""),
                        entityTypeName = pObj.optString("entityTypeName", ""),
                        title = pObj.optString("title", ""),
                        requesterId = pObj.optString("requesterId", ""),
                        workflowId = pObj.optString("workflowId", ""),
                        workflowName = pObj.optString("workflowName", ""),
                        requestedLevel = pObj.optString("requestedLevel", "read_only"),
                        createdAt = pObj.optString("createdAt", "")
                    )
                )
            }
        }

        return DashboardData(
            workflows = workflowsList,
            tickets = TicketsSection(
                items = ticketItems,
                totalQualifying = ticketsTotal,
                unavailable = ticketsUnavailable
            ),
            dueDates = DueDatesSection(
                items = dueItems,
                totalQualifying = dueTotal,
                unavailable = dueUnavailable
            ),
            slaRisk = SlaRiskSection(
                items = slaItems,
                totalQualifying = slaTotal,
                unavailable = slaUnavailable
            ),
            adminWorkflows = adminWfsList,
            savedViews = savedViewsList,
            pendingApprovals = PendingApprovalsSection(
                items = pendingItems,
                totalQualifying = pendingTotal,
                unavailable = pendingUnavailable
            )
        )
    }

    private fun normalizeUrl(url: String): String {
        return url.trim().trimEnd('/')
    }

    companion object {
        private const val TAG = "DashboardApiClient"

        private fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
    }
}
