package com.openwind.app.core.record.api

import android.util.Log
import com.openwind.app.core.auth.config.AuthConfig
import com.openwind.app.core.record.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * API Contract for OpenWind Records endpoints.
 * Reference:
 * - OPENWIND/OpenWind/apps/api/src/routes/workflows/list.ts
 * - OPENWIND/OpenWind/apps/api/src/routes/workflows/get.ts
 * - OPENWIND/OpenWind/apps/api/src/routes/entities/my-tickets.ts
 * - OPENWIND/OpenWind/apps/api/src/routes/entities/list.ts
 * - OPENWIND/OpenWind/apps/api/src/routes/entities/transitions.ts
 */
interface RecordApi {
    suspend fun getWorkflows(accessToken: String): RecordResult<List<WorkflowRecordItem>>
    suspend fun getMyTickets(accessToken: String, workflowId: String? = null): RecordResult<MyTicketsData>
    suspend fun getWorkflowById(accessToken: String, workflowId: String): RecordResult<WorkflowRecordItem>
    suspend fun getWorkflowRecords(accessToken: String, workflowId: String, entityTypeId: String): RecordResult<List<EntityRecordItem>>
    suspend fun executeTransition(accessToken: String, entityId: String, transitionId: String, comment: String? = null): RecordResult<Boolean>
    suspend fun getUsers(accessToken: String): RecordResult<List<TenantUser>>
    suspend fun getTicketDetails(accessToken: String, entityId: String): RecordResult<EntityRecordItem>
    suspend fun createTicket(accessToken: String, input: CreateTicketInput): RecordResult<EntityRecordItem>
    suspend fun updateTicket(accessToken: String, entityId: String, input: UpdateTicketInput): RecordResult<EntityRecordItem>
    suspend fun getTicketTransitions(accessToken: String, entityId: String): RecordResult<List<TicketTransition>>
    suspend fun getTicketComments(accessToken: String, entityId: String): RecordResult<List<TicketComment>>
    suspend fun addTicketComment(accessToken: String, entityId: String, text: String): RecordResult<TicketComment>
    suspend fun getChildTickets(accessToken: String, parentId: String): RecordResult<List<EntityRecordItem>>
    suspend fun createChildTicket(accessToken: String, input: CreateChildTicketInput): RecordResult<EntityRecordItem>
}

/**
 * Production implementation of [RecordApi] utilizing OkHttp and Android JSON parsing.
 */
class RecordApiClient(
    private val baseUrlProvider: () -> String = { AuthConfig.current().openWindApiBaseUrl },
    private val client: OkHttpClient = defaultOkHttpClient()
) : RecordApi {

    override suspend fun getWorkflows(accessToken: String): RecordResult<List<WorkflowRecordItem>> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/workflows")
            Log.d(TAG, "Fetching workflows from: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                handleWorkflowsResponse(statusCode, bodyString)
            }
        }
    }

    override suspend fun getMyTickets(accessToken: String, workflowId: String?): RecordResult<MyTicketsData> {
        return withContext(Dispatchers.IO) {
            val path = if (!workflowId.isNullOrBlank()) {
                "/entities/my-tickets?workflowId=$workflowId"
            } else {
                "/entities/my-tickets"
            }
            val endpoint = buildUrl(path)
            Log.d(TAG, "Fetching my-tickets from: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                handleMyTicketsResponse(statusCode, bodyString)
            }
        }
    }

    override suspend fun getWorkflowById(accessToken: String, workflowId: String): RecordResult<WorkflowRecordItem> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/workflows/$workflowId")
            Log.d(TAG, "Fetching workflow by id from: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                handleSingleWorkflowResponse(statusCode, bodyString)
            }
        }
    }

    override suspend fun getWorkflowRecords(
        accessToken: String,
        workflowId: String,
        entityTypeId: String
    ): RecordResult<List<EntityRecordItem>> {
        return withContext(Dispatchers.IO) {
            // First attempt: /entities/my-tickets?workflowId=xxx (preferred user-facing route)
            val myTicketsUrl = buildUrl("/entities/my-tickets?workflowId=$workflowId")
            Log.d(TAG, "Fetching workflow records from my-tickets: $myTicketsUrl")

            val myTicketsRequest = Request.Builder()
                .url(myTicketsUrl)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            val primaryResult = executeCall(myTicketsRequest) { statusCode, bodyString ->
                handleRecordsFromMyTickets(statusCode, bodyString)
            }

            if (primaryResult is RecordResult.Success && primaryResult.data.isNotEmpty()) {
                return@withContext primaryResult
            }

            // Fallback for admin or unassigned records: /entities?entityTypeId=xxx&rootOnly=true
            if (entityTypeId.isNotBlank()) {
                val listUrl = buildUrl("/entities?entityTypeId=$entityTypeId&rootOnly=true")
                Log.d(TAG, "Attempting fallback entities listing from: $listUrl")

                val listRequest = Request.Builder()
                    .url(listUrl)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                val fallbackResult = executeCall(listRequest) { statusCode, bodyString ->
                    handleRecordsFromEntitiesList(statusCode, bodyString)
                }

                if (fallbackResult is RecordResult.Success) {
                    return@withContext fallbackResult
                }
            }

            primaryResult
        }
    }

    override suspend fun executeTransition(
        accessToken: String,
        entityId: String,
        transitionId: String,
        comment: String?
    ): RecordResult<Boolean> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$entityId/transitions")
            Log.d(TAG, "Executing transition on: $endpoint")

            val payload = JSONObject().apply {
                put("transitionId", transitionId)
                if (!comment.isNullOrBlank()) {
                    put("comment", comment.trim())
                }
            }

            val requestBody = payload.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(requestBody)
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> RecordResult.Success(true)
                    else -> RecordResult.Error("Transition failed with HTTP $statusCode: $bodyString", "TRANSITION_FAILED")
                }
            }
        }
    }

    override suspend fun getUsers(accessToken: String): RecordResult<List<TenantUser>> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/users")
            Log.d(TAG, "Fetching users from: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) return@executeCall RecordResult.Success(emptyList())
                        try {
                            val root = JSONObject(bodyString)
                            val array = root.optJSONArray("data") ?: JSONArray()
                            val users = mutableListOf<TenantUser>()
                            for (i in 0 until array.length()) {
                                val obj = array.optJSONObject(i) ?: continue
                                val userId = obj.optString("userId", obj.optString("id", ""))
                                val email = obj.optString("email").takeIf { !obj.isNull("email") && it.isNotBlank() }
                                val displayName = obj.optString("displayName").takeIf { !obj.isNull("displayName") && it.isNotBlank() }
                                if (userId.isNotBlank()) {
                                    users.add(TenantUser(userId, email, displayName))
                                }
                            }
                            RecordResult.Success(users)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse users: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("HTTP $statusCode loading users", "HTTP_$statusCode")
                }
            }
        }
    }

    override suspend fun getTicketDetails(accessToken: String, entityId: String): RecordResult<EntityRecordItem> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$entityId")
            Log.d(TAG, "Fetching ticket details: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    404 -> RecordResult.Error("Record not found", "NOT_FOUND")
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) return@executeCall RecordResult.Error("Empty response", "EMPTY_RESPONSE")
                        try {
                            val root = JSONObject(bodyString)
                            val dataObj = root.optJSONObject("data") ?: root
                            val item = parseEntityRecordItem(dataObj)
                            RecordResult.Success(item)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse ticket details: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("HTTP $statusCode fetching ticket", "HTTP_$statusCode")
                }
            }
        }
    }

    override suspend fun createTicket(accessToken: String, input: CreateTicketInput): RecordResult<EntityRecordItem> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities")
            Log.d(TAG, "Creating entity on: $endpoint")

            val payload = JSONObject().apply {
                put("entityTypeId", input.entityTypeId)
                if (!input.workflowId.isNullOrBlank()) {
                    put("workflowId", input.workflowId)
                }
                if (!input.currentState.isNullOrBlank()) {
                    put("currentState", input.currentState)
                }
                if (!input.assignedTo.isNullOrBlank()) {
                    put("assignedTo", input.assignedTo)
                }
                put("dueDate", input.dueDate)
                put("remark", input.remark.ifBlank { "Ticket created via Android App" })
                put("severity", input.severity)

                val fieldsObj = JSONObject()
                input.fields.forEach { (k, v) ->
                    if (v != null) fieldsObj.put(k, v)
                }
                if (!fieldsObj.has("title")) {
                    fieldsObj.put("title", input.title)
                }
                put("fields", fieldsObj)
            }

            val requestBody = payload.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(requestBody)
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) {
                            return@executeCall RecordResult.Success(
                                EntityRecordItem(id = "", title = input.title, currentState = input.currentState)
                            )
                        }
                        try {
                            val root = JSONObject(bodyString)
                            val dataObj = root.optJSONObject("data") ?: root
                            val item = parseEntityRecordItem(dataObj)
                            RecordResult.Success(item)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse created ticket: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("Failed to create ticket (HTTP $statusCode): $bodyString", "CREATE_FAILED")
                }
            }
        }
    }

    override suspend fun updateTicket(accessToken: String, entityId: String, input: UpdateTicketInput): RecordResult<EntityRecordItem> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$entityId")
            Log.d(TAG, "Updating entity on: $endpoint")

            val payload = JSONObject().apply {
                if (input.assignedTo != null) {
                    if (input.assignedTo.isBlank()) {
                        put("assignedTo", JSONObject.NULL)
                    } else {
                        put("assignedTo", input.assignedTo)
                    }
                }
                if (!input.dueDate.isNullOrBlank()) {
                    put("dueDate", input.dueDate)
                }
                if (!input.currentState.isNullOrBlank()) {
                    put("currentState", input.currentState)
                }
                if (input.fields != null || !input.title.isNullOrBlank() || !input.description.isNullOrBlank() || !input.remark.isNullOrBlank()) {
                    val fieldsObj = JSONObject()
                    input.fields?.forEach { (k, v) ->
                        if (v != null) fieldsObj.put(k, v)
                    }
                    if (!input.title.isNullOrBlank()) {
                        fieldsObj.put("title", input.title)
                    }
                    if (!input.description.isNullOrBlank()) {
                        fieldsObj.put("description", input.description)
                    }
                    if (!input.remark.isNullOrBlank()) {
                        fieldsObj.put("remark", input.remark)
                    }
                    put("fields", fieldsObj)
                }
            }

            val requestBody = payload.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .patch(requestBody)
                .build()

            val updateResult = executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        try {
                            val root = if (bodyString.isNullOrBlank()) JSONObject() else JSONObject(bodyString)
                            val dataObj = root.optJSONObject("data") ?: root
                            RecordResult.Success(parseEntityRecordItem(dataObj))
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse update result: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("Update failed with HTTP $statusCode: $bodyString", "UPDATE_FAILED")
                }
            }

            // If severity was also specified, update severity via /entities/{id}/severity
            if (updateResult is RecordResult.Success && !input.severity.isNullOrBlank()) {
                val severityUrl = buildUrl("/entities/$entityId/severity")
                val sevPayload = JSONObject().apply { put("severity", input.severity) }
                val sevRequest = Request.Builder()
                    .url(severityUrl)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .patch(sevPayload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(sevRequest).execute().close()
            }

            updateResult
        }
    }

    override suspend fun getTicketTransitions(accessToken: String, entityId: String): RecordResult<List<TicketTransition>> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$entityId/transitions")
            Log.d(TAG, "Fetching transitions: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) return@executeCall RecordResult.Success(emptyList())
                        try {
                            val root = JSONObject(bodyString)
                            val array = root.optJSONArray("data") ?: JSONArray()
                            val transitions = mutableListOf<TicketTransition>()
                            for (i in 0 until array.length()) {
                                val obj = array.optJSONObject(i) ?: continue
                                transitions.add(
                                    TicketTransition(
                                        id = obj.optString("id", ""),
                                        fromState = obj.optString("fromState", ""),
                                        toState = obj.optString("toState", ""),
                                        label = obj.optString("label", "Move to ${obj.optString("toState")}"),
                                        requiresComment = obj.optBoolean("requiresComment", false)
                                    )
                                )
                            }
                            RecordResult.Success(transitions)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse transitions: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("HTTP $statusCode fetching transitions", "HTTP_$statusCode")
                }
            }
        }
    }

    override suspend fun getTicketComments(accessToken: String, entityId: String): RecordResult<List<TicketComment>> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$entityId/transitions/history?eventType=comment")
            Log.d(TAG, "Fetching comments from: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) return@executeCall RecordResult.Success(emptyList())
                        try {
                            val root = JSONObject(bodyString)
                            val array = root.optJSONArray("data") ?: JSONArray()
                            val comments = mutableListOf<TicketComment>()
                            for (i in 0 until array.length()) {
                                val obj = array.optJSONObject(i) ?: continue
                                val id = obj.optString("id", "")
                                val text = obj.optString("comment", obj.optString("text", ""))
                                val actorId = obj.optString("actorId", "")
                                val actorName = obj.optString("actorDisplayName").takeIf { !obj.isNull("actorDisplayName") && it.isNotBlank() } ?: "User"
                                val createdAt = obj.optString("triggeredAt", obj.optString("createdAt", ""))
                                val fromState = obj.optString("fromState").takeIf { !obj.isNull("fromState") && it.isNotBlank() }
                                val toState = obj.optString("toState").takeIf { !obj.isNull("toState") && it.isNotBlank() }
                                if (text.isNotBlank()) {
                                    comments.add(TicketComment(id, text, actorId, actorName, createdAt, fromState, toState))
                                }
                            }
                            RecordResult.Success(comments)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse comments: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("HTTP $statusCode fetching comments", "HTTP_$statusCode")
                }
            }
        }
    }

    override suspend fun addTicketComment(accessToken: String, entityId: String, text: String): RecordResult<TicketComment> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$entityId/comments")
            Log.d(TAG, "Posting comment to: $endpoint")

            val payload = JSONObject().apply {
                put("text", text.trim())
                put("mentions", JSONArray())
                put("replyTo", JSONObject.NULL)
                put("fileIds", JSONArray())
            }

            val requestBody = payload.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(requestBody)
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        val comment = TicketComment(
                            id = System.currentTimeMillis().toString(),
                            text = text.trim(),
                            actorName = "You",
                            createdAt = "Just now"
                        )
                        RecordResult.Success(comment)
                    }
                    else -> RecordResult.Error("Failed to post comment (HTTP $statusCode): $bodyString", "COMMENT_FAILED")
                }
            }
        }
    }

    override suspend fun getChildTickets(accessToken: String, parentId: String): RecordResult<List<EntityRecordItem>> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/$parentId/children")
            Log.d(TAG, "Fetching child tickets from: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) return@executeCall RecordResult.Success(emptyList())
                        try {
                            val root = JSONObject(bodyString)
                            val array = root.optJSONArray("data") ?: JSONArray()
                            val children = mutableListOf<EntityRecordItem>()
                            for (i in 0 until array.length()) {
                                val obj = array.optJSONObject(i) ?: continue
                                val item = parseEntityRecordItem(obj).copy(parentId = parentId)
                                children.add(item)
                            }
                            RecordResult.Success(children)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse child tickets: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("HTTP $statusCode fetching child tickets: $bodyString", "HTTP_$statusCode")
                }
            }
        }
    }

    override suspend fun createChildTicket(accessToken: String, input: CreateChildTicketInput): RecordResult<EntityRecordItem> {
        return withContext(Dispatchers.IO) {
            val endpoint = buildUrl("/entities/${input.parentId}/children")
            Log.d(TAG, "Creating child ticket on: $endpoint")

            val payload = JSONObject().apply {
                if (input.entityTypeId.isNotBlank()) {
                    put("entityTypeId", input.entityTypeId)
                }
                if (!input.assignedTo.isNullOrBlank()) {
                    put("assignedTo", input.assignedTo)
                }
                put("dueDate", input.dueDate)
                put("remark", input.remark.ifBlank { "Sub-ticket created via OpenWind Mobile" })
                put("severity", input.severity)

                val fieldsObj = JSONObject()
                input.fields.forEach { (k, v) ->
                    if (v != null) fieldsObj.put(k, v)
                }
                if (!fieldsObj.has("title")) {
                    fieldsObj.put("title", input.title)
                }
                put("fields", fieldsObj)
            }

            val requestBody = payload.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(requestBody)
                .build()

            executeCall(request) { statusCode, bodyString ->
                when (statusCode) {
                    401 -> RecordResult.Unauthorized
                    in 200..299 -> {
                        if (bodyString.isNullOrBlank()) {
                            return@executeCall RecordResult.Success(
                                EntityRecordItem(id = "", title = input.title, parentId = input.parentId)
                            )
                        }
                        try {
                            val root = JSONObject(bodyString)
                            val dataObj = root.optJSONObject("data") ?: root
                            val instanceObj = dataObj.optJSONObject("instance") ?: dataObj
                            val item = parseEntityRecordItem(instanceObj).copy(parentId = input.parentId)
                            RecordResult.Success(item)
                        } catch (e: JSONException) {
                            RecordResult.Error("Failed to parse created child ticket: ${e.message}", "JSON_PARSE_ERROR", e)
                        }
                    }
                    else -> RecordResult.Error("Failed to create child ticket (HTTP $statusCode): $bodyString", "CREATE_CHILD_FAILED")
                }
            }
        }
    }

    // ── Internal Helpers & JSON Parsers ───────────────────────────────────────

    internal fun buildUrl(path: String): String {
        val base = normalizeUrl(baseUrlProvider())
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return if (base.contains("rokkalabs.com") && !base.endsWith("/api")) {
            "$base/api$cleanPath"
        } else {
            "$base$cleanPath"
        }
    }

    private inline fun <T> executeCall(
        request: Request,
        parser: (statusCode: Int, bodyString: String?) -> RecordResult<T>
    ): RecordResult<T> {
        return try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string()
                Log.d(TAG, "API ${request.url} returned HTTP ${response.code}")
                parser(response.code, bodyString)
            }
        } catch (e: SocketTimeoutException) {
            Log.e(TAG, "Network timeout calling ${request.url}", e)
            RecordResult.Error(
                message = "Network request timed out. Please check your connection and retry.",
                code = "TIMEOUT",
                cause = e
            )
        } catch (e: UnknownHostException) {
            Log.e(TAG, "Unknown host calling ${request.url}", e)
            RecordResult.Error(
                message = "Cannot resolve server host. Please verify network connectivity.",
                code = "UNKNOWN_HOST",
                cause = e
            )
        } catch (e: IOException) {
            Log.e(TAG, "IO error calling ${request.url}: ${e.message}", e)
            RecordResult.Error(
                message = "Network connection failure: ${e.localizedMessage ?: "Unknown error"}",
                code = "IO_ERROR",
                cause = e
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error calling ${request.url}: ${e.message}", e)
            RecordResult.Error(
                message = "Unexpected error: ${e.localizedMessage ?: "Unknown error"}",
                code = "UNEXPECTED",
                cause = e
            )
        }
    }

    internal fun handleWorkflowsResponse(statusCode: Int, bodyString: String?): RecordResult<List<WorkflowRecordItem>> {
        when (statusCode) {
            401 -> return RecordResult.Unauthorized
            403 -> return RecordResult.Error("Access forbidden to workflows.", "FORBIDDEN")
            404 -> return RecordResult.Error("Workflows endpoint not found.", "NOT_FOUND")
            in 500..599 -> return RecordResult.Error("Server error ($statusCode) while fetching workflows.", "SERVER_ERROR_$statusCode")
            in 200..299 -> {
                if (bodyString.isNullOrBlank()) {
                    return RecordResult.Success(emptyList())
                }
                return try {
                    val root = JSONObject(bodyString)
                    val dataArray = root.optJSONArray("data") ?: JSONArray()
                    val workflows = mutableListOf<WorkflowRecordItem>()
                    for (i in 0 until dataArray.length()) {
                        val wObj = dataArray.optJSONObject(i) ?: continue
                        workflows.add(parseWorkflowRecordItem(wObj, i))
                    }
                    RecordResult.Success(workflows)
                } catch (e: JSONException) {
                    Log.e(TAG, "Failed to parse workflows JSON", e)
                    RecordResult.Error("Malformed response format from server: ${e.message}", "JSON_PARSE_ERROR", e)
                }
            }
            else -> return RecordResult.Error("Unexpected response (HTTP $statusCode).", "HTTP_$statusCode")
        }
    }

    internal fun handleSingleWorkflowResponse(statusCode: Int, bodyString: String?): RecordResult<WorkflowRecordItem> {
        when (statusCode) {
            401 -> return RecordResult.Unauthorized
            404 -> return RecordResult.Error("Workflow not found.", "NOT_FOUND")
            in 200..299 -> {
                if (bodyString.isNullOrBlank()) {
                    return RecordResult.Error("Empty response from server", "EMPTY_RESPONSE")
                }
                return try {
                    val root = JSONObject(bodyString)
                    val dataObj = root.optJSONObject("data") ?: root
                    val item = parseWorkflowRecordItem(dataObj, 0)
                    RecordResult.Success(item)
                } catch (e: JSONException) {
                    RecordResult.Error("Failed to parse workflow details: ${e.message}", "JSON_PARSE_ERROR", e)
                }
            }
            else -> return RecordResult.Error("Server error (HTTP $statusCode)", "HTTP_$statusCode")
        }
    }

    internal fun handleMyTicketsResponse(statusCode: Int, bodyString: String?): RecordResult<MyTicketsData> {
        when (statusCode) {
            401 -> return RecordResult.Unauthorized
            in 200..299 -> {
                if (bodyString.isNullOrBlank()) {
                    return RecordResult.Success(MyTicketsData())
                }
                return try {
                    val root = JSONObject(bodyString)
                    val dataObj = root.optJSONObject("data") ?: root

                    // 1. Workflows
                    val wfList = mutableListOf<WorkflowRecordItem>()
                    val wfArray = dataObj.optJSONArray("workflows") ?: JSONArray()
                    for (i in 0 until wfArray.length()) {
                        val obj = wfArray.optJSONObject(i) ?: continue
                        val wfId = obj.optString("workflowId", obj.optString("id", ""))
                        val wfName = obj.optString("workflowName", obj.optString("name", "Unnamed Workflow"))
                        val slug = obj.optString("workflowSlug", WorkflowRecordItem.toWorkflowSlug(wfName))
                        val entityTypeId = obj.optString("entityTypeId", "")
                        val accessibleTicketCount = obj.optInt("accessibleTicketCount", 0)
                        val transitionCount = obj.optInt("transitionCount", 0)

                        val statesList = mutableListOf<WorkflowRecordState>()
                        val statesArray = obj.optJSONArray("states") ?: JSONArray()
                        for (s in 0 until statesArray.length()) {
                            val sObj = statesArray.optJSONObject(s) ?: continue
                            statesList.add(parseWorkflowRecordState(sObj, s))
                        }

                        wfList.add(
                            WorkflowRecordItem(
                                id = wfId,
                                name = wfName,
                                slug = slug,
                                entityTypeId = entityTypeId,
                                accessibleTicketCount = accessibleTicketCount,
                                recordCount = accessibleTicketCount,
                                states = statesList,
                                transitionCount = transitionCount,
                                gradientIndex = i
                            )
                        )
                    }

                    // 2. Parent Tickets
                    val parentList = mutableListOf<MyTicketParent>()
                    val parentArray = dataObj.optJSONArray("parentTickets") ?: JSONArray()
                    for (i in 0 until parentArray.length()) {
                        val pObj = parentArray.optJSONObject(i) ?: continue
                        val id = pObj.optString("id", "")
                        val workflowId = pObj.optString("workflowId", "")
                        val reason = AccessReason.fromString(pObj.optString("accessReason"))
                        parentList.add(MyTicketParent(id, workflowId, reason))
                    }

                    // 3. Child Tickets
                    val childWfIds = mutableSetOf<String>()
                    val childArray = dataObj.optJSONArray("childTickets") ?: JSONArray()
                    for (i in 0 until childArray.length()) {
                        val cObj = childArray.optJSONObject(i) ?: continue
                        val wfId = cObj.optString("workflowId", "")
                        if (wfId.isNotBlank()) {
                            childWfIds.add(wfId)
                        }
                    }

                    RecordResult.Success(MyTicketsData(wfList, parentList, childWfIds))
                } catch (e: JSONException) {
                    Log.e(TAG, "Failed to parse my-tickets JSON", e)
                    RecordResult.Error("Malformed my-tickets response: ${e.message}", "JSON_PARSE_ERROR", e)
                }
            }
            else -> return RecordResult.Error("Server error ($statusCode)", "HTTP_$statusCode")
        }
    }

    internal fun handleRecordsFromMyTickets(statusCode: Int, bodyString: String?): RecordResult<List<EntityRecordItem>> {
        when (statusCode) {
            401 -> return RecordResult.Unauthorized
            in 200..299 -> {
                if (bodyString.isNullOrBlank()) return RecordResult.Success(emptyList())
                return try {
                    val root = JSONObject(bodyString)
                    val dataObj = root.optJSONObject("data") ?: root
                    val parentArray = dataObj.optJSONArray("parentTickets") ?: JSONArray()
                    val records = mutableListOf<EntityRecordItem>()

                    for (i in 0 until parentArray.length()) {
                        val obj = parentArray.optJSONObject(i) ?: continue
                        records.add(parseEntityRecordItem(obj))
                    }
                    RecordResult.Success(records)
                } catch (e: JSONException) {
                    RecordResult.Error("Malformed tickets data: ${e.message}", "JSON_PARSE_ERROR", e)
                }
            }
            else -> return RecordResult.Error("HTTP $statusCode fetching records", "HTTP_$statusCode")
        }
    }

    internal fun handleRecordsFromEntitiesList(statusCode: Int, bodyString: String?): RecordResult<List<EntityRecordItem>> {
        when (statusCode) {
            401 -> return RecordResult.Unauthorized
            in 200..299 -> {
                if (bodyString.isNullOrBlank()) return RecordResult.Success(emptyList())
                return try {
                    val root = JSONObject(bodyString)
                    val dataArray = root.optJSONArray("data") ?: JSONArray()
                    val records = mutableListOf<EntityRecordItem>()
                    for (i in 0 until dataArray.length()) {
                        val obj = dataArray.optJSONObject(i) ?: continue
                        records.add(parseEntityRecordItem(obj))
                    }
                    RecordResult.Success(records)
                } catch (e: JSONException) {
                    RecordResult.Error("Malformed entities data: ${e.message}", "JSON_PARSE_ERROR", e)
                }
            }
            else -> return RecordResult.Error("HTTP $statusCode fetching entities", "HTTP_$statusCode")
        }
    }

    internal fun parseWorkflowRecordItem(obj: JSONObject, index: Int): WorkflowRecordItem {
        val id = obj.optString("id", "")
        val name = obj.optString("name", "Unnamed Workflow")
        val slug = WorkflowRecordItem.toWorkflowSlug(name)
        val entityTypeId = obj.optString("entityTypeId", "")
        val initialState = obj.optString("initialState", "")
        val recordCount = obj.optInt("recordCount", 0)
        val createdBy = obj.optString("createdBy").takeIf { !obj.isNull("createdBy") && it.isNotBlank() }
        val isActive = obj.optBoolean("isActive", true)

        val assignedToList = mutableListOf<String>()
        val assignedArray = obj.optJSONArray("assignedTo")
        if (assignedArray != null) {
            for (j in 0 until assignedArray.length()) {
                val user = assignedArray.optString(j, "")
                if (user.isNotBlank()) assignedToList.add(user)
            }
        }

        val statesList = mutableListOf<WorkflowRecordState>()
        val statesArray = obj.optJSONArray("states") ?: JSONArray()
        for (j in 0 until statesArray.length()) {
            val sObj = statesArray.optJSONObject(j) ?: continue
            statesList.add(parseWorkflowRecordState(sObj, j))
        }

        val transitionsArray = obj.optJSONArray("transitions")
        val transitionCount = transitionsArray?.length() ?: obj.optInt("transitionCount", 0)

        return WorkflowRecordItem(
            id = id,
            name = name,
            slug = slug,
            entityTypeId = entityTypeId,
            initialState = initialState,
            recordCount = recordCount,
            accessibleTicketCount = recordCount,
            states = statesList,
            transitionCount = transitionCount,
            createdBy = createdBy,
            assignedTo = assignedToList,
            isActive = isActive,
            gradientIndex = index
        )
    }

    internal fun parseWorkflowRecordState(sObj: JSONObject, sortOrder: Int): WorkflowRecordState {
        val sId = sObj.optString("id", "")
        val sName = sObj.optString("name", "")
        val sLabel = sObj.optString("label", sName.ifBlank { "State" })
        val sColor = sObj.optString("color").takeIf { !sObj.isNull("color") && it.isNotBlank() }
        val isTerminal = sObj.optBoolean("isTerminal", false)
        val order = sObj.optInt("sortOrder", sortOrder)
        return WorkflowRecordState(
            id = sId,
            name = sName,
            label = sLabel,
            color = sColor,
            isTerminal = isTerminal,
            sortOrder = order
        )
    }

    internal fun parseEntityRecordItem(obj: JSONObject): EntityRecordItem {
        val id = obj.optString("id", "")
        val workflowId = obj.optString("workflowId").takeIf { !obj.isNull("workflowId") && it.isNotBlank() }
        val entityTypeId = obj.optString("entityTypeId").takeIf { !obj.isNull("entityTypeId") && it.isNotBlank() }
        val currentState = obj.optString("currentState").takeIf { !obj.isNull("currentState") && it.isNotBlank() }
        val assignedTo = obj.optString("assignedTo").takeIf { !obj.isNull("assignedTo") && it.isNotBlank() }
        val createdAt = obj.optString("createdAt").takeIf { !obj.isNull("createdAt") && it.isNotBlank() }
        val dueDate = obj.optString("dueDate").takeIf { !obj.isNull("dueDate") && it.isNotBlank() }
        val accessReason = AccessReason.fromString(obj.optString("accessReason"))
        val severity = obj.optString("severity").takeIf { !obj.isNull("severity") && it.isNotBlank() }
        val parentId = obj.optString("parentId").takeIf { !obj.isNull("parentId") && it.isNotBlank() }
        val childCount = obj.optInt("childCount", 0)

        val fieldsObj = obj.optJSONObject("fields")
        val fieldsMap = mutableMapOf<String, Any?>()
        var extractedTitle: String? = null

        if (fieldsObj != null) {
            val keys = fieldsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = fieldsObj.opt(key)
                fieldsMap[key] = value
                if (key.equals("title", ignoreCase = true) || key.equals("name", ignoreCase = true)) {
                    extractedTitle = value?.toString()
                }
            }
        }

        val resolvedTitle = extractedTitle?.takeIf { it.isNotBlank() }
            ?: obj.optString("title").takeIf { it.isNotBlank() }
            ?: "Record #${id.take(8)}"

        return EntityRecordItem(
            id = id,
            workflowId = workflowId,
            entityTypeId = entityTypeId,
            currentState = currentState,
            fields = fieldsMap,
            title = resolvedTitle,
            assignedTo = assignedTo,
            dueDate = dueDate,
            createdAt = createdAt,
            accessReason = accessReason,
            severity = severity,
            parentId = parentId,
            childCount = childCount
        )
    }

    companion object {
        private const val TAG = "RecordApiClient"

        private fun normalizeUrl(url: String): String {
            return url.trim().removeSuffix("/")
        }

        private fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
        }
    }
}
