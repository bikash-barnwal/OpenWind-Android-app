package com.openwind.app.core.record.repository

import android.content.Context
import android.util.Log
import com.openwind.app.core.auth.repository.AuthRepository
import com.openwind.app.core.record.api.RecordApi
import com.openwind.app.core.record.api.RecordApiClient
import com.openwind.app.core.record.model.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository interface for managing OpenWind Records, Workflows, caching, and state.
 */
interface RecordRepository {
    val workflows: StateFlow<List<WorkflowRecordItem>>
    val myTicketsData: StateFlow<MyTicketsData?>
    val users: StateFlow<List<TenantUser>>

    suspend fun getRecords(forceRefresh: Boolean = false): RecordResult<List<WorkflowRecordItem>>
    suspend fun getWorkflowRecords(workflowId: String, entityTypeId: String, forceRefresh: Boolean = false): RecordResult<List<EntityRecordItem>>
    suspend fun executeTransition(entityId: String, transitionId: String, comment: String? = null): RecordResult<Boolean>
    suspend fun getUsers(forceRefresh: Boolean = false): RecordResult<List<TenantUser>>
    suspend fun getTicketDetails(entityId: String): RecordResult<EntityRecordItem>
    suspend fun createTicket(input: CreateTicketInput): RecordResult<EntityRecordItem>
    suspend fun updateTicket(entityId: String, input: UpdateTicketInput): RecordResult<EntityRecordItem>
    suspend fun getTicketTransitions(entityId: String): RecordResult<List<TicketTransition>>
    suspend fun getTicketComments(entityId: String): RecordResult<List<TicketComment>>
    suspend fun addTicketComment(entityId: String, text: String): RecordResult<TicketComment>
    suspend fun getChildTickets(parentId: String, forceRefresh: Boolean = false): RecordResult<List<EntityRecordItem>>
    suspend fun createChildTicket(input: CreateChildTicketInput): RecordResult<EntityRecordItem>

    companion object {
        @Volatile
        private var instance: RecordRepository? = null

        fun getInstance(context: Context): RecordRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    val authRepo = AuthRepository.getInstance(appContext)
                    val api = RecordApiClient()
                    RecordRepositoryImpl(api, authRepo).also { instance = it }
                }
            }
        }

        fun setInstance(repository: RecordRepository?) {
            instance = repository
        }
    }
}

/**
 * Production implementation of [RecordRepository].
 */
class RecordRepositoryImpl(
    private val recordApi: RecordApi,
    private val authRepository: AuthRepository
) : RecordRepository {

    private val _workflows = MutableStateFlow<List<WorkflowRecordItem>>(emptyList())
    override val workflows: StateFlow<List<WorkflowRecordItem>> = _workflows.asStateFlow()

    private val _myTicketsData = MutableStateFlow<MyTicketsData?>(null)
    override val myTicketsData: StateFlow<MyTicketsData?> = _myTicketsData.asStateFlow()

    private val _users = MutableStateFlow<List<TenantUser>>(emptyList())
    override val users: StateFlow<List<TenantUser>> = _users.asStateFlow()

    // In-memory cache for specific workflow records: workflowId -> records
    private val recordsCache = mutableMapOf<String, List<EntityRecordItem>>()
    private val childTicketsCache = mutableMapOf<String, List<EntityRecordItem>>()

    override suspend fun getRecords(forceRefresh: Boolean): RecordResult<List<WorkflowRecordItem>> {
        if (!forceRefresh && _workflows.value.isNotEmpty()) {
            return RecordResult.Success(_workflows.value)
        }

        val token = authRepository.getValidAccessToken()
        if (token.isNullOrBlank()) {
            Log.w(TAG, "No valid access token available to fetch records.")
            return RecordResult.Unauthorized
        }

        return coroutineScope {
            val workflowsDeferred = async { recordApi.getWorkflows(token) }
            val myTicketsDeferred = async { recordApi.getMyTickets(token) }

            val workflowsResult = workflowsDeferred.await()
            val myTicketsResult = myTicketsDeferred.await()

            if (workflowsResult is RecordResult.Unauthorized || myTicketsResult is RecordResult.Unauthorized) {
                Log.w(TAG, "Records API returned 401 Unauthorized.")
                return@coroutineScope RecordResult.Unauthorized
            }

            val allWorkflows = when (workflowsResult) {
                is RecordResult.Success -> workflowsResult.data
                else -> emptyList()
            }

            val myTickets = when (myTicketsResult) {
                is RecordResult.Success -> myTicketsResult.data
                else -> null
            }

            if (allWorkflows.isEmpty() && myTickets == null) {
                val errorMsg = (workflowsResult as? RecordResult.Error)?.message
                    ?: (myTicketsResult as? RecordResult.Error)?.message
                    ?: "Failed to load workflows and records."
                return@coroutineScope RecordResult.Error(errorMsg)
            }

            _myTicketsData.value = myTickets

            // Merge workflows with myTickets exactly as OpenWind Web Portal (AdminRecords) does:
            // 1. Map workflows from myTickets by workflowId
            val myWorkflowsMap = myTickets?.workflows?.associateBy { it.id } ?: emptyMap()

            // 2. Combine with allWorkflows so untouched workflows still appear
            val mergedWorkflows = if (allWorkflows.isNotEmpty()) {
                allWorkflows.mapIndexed { index, wf ->
                    val myWf = myWorkflowsMap[wf.id]
                    if (myWf != null) {
                        wf.copy(
                            accessibleTicketCount = myWf.accessibleTicketCount,
                            gradientIndex = index
                        )
                    } else {
                        wf.copy(gradientIndex = index)
                    }
                }
            } else {
                myTickets?.workflows ?: emptyList()
            }

            Log.d(TAG, "Successfully loaded ${mergedWorkflows.size} record workflows.")
            _workflows.value = mergedWorkflows
            RecordResult.Success(mergedWorkflows)
        }
    }

    override suspend fun getWorkflowRecords(
        workflowId: String,
        entityTypeId: String,
        forceRefresh: Boolean
    ): RecordResult<List<EntityRecordItem>> {
        if (!forceRefresh && recordsCache.containsKey(workflowId)) {
            return RecordResult.Success(recordsCache[workflowId] ?: emptyList())
        }

        val token = authRepository.getValidAccessToken()
        if (token.isNullOrBlank()) {
            return RecordResult.Unauthorized
        }

        val result = recordApi.getWorkflowRecords(token, workflowId, entityTypeId)
        if (result is RecordResult.Success) {
            recordsCache[workflowId] = result.data
        }
        return result
    }

    override suspend fun executeTransition(
        entityId: String,
        transitionId: String,
        comment: String?
    ): RecordResult<Boolean> {
        val token = authRepository.getValidAccessToken()
        if (token.isNullOrBlank()) {
            return RecordResult.Unauthorized
        }
        val result = recordApi.executeTransition(token, entityId, transitionId, comment)
        if (result is RecordResult.Success) {
            // Evict records cache to refresh updated states
            recordsCache.clear()
        }
        return result
    }

    override suspend fun getUsers(forceRefresh: Boolean): RecordResult<List<TenantUser>> {
        if (!forceRefresh && _users.value.isNotEmpty()) {
            return RecordResult.Success(_users.value)
        }
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        val result = recordApi.getUsers(token)
        if (result is RecordResult.Success) {
            _users.value = result.data
        }
        return result
    }

    override suspend fun getTicketDetails(entityId: String): RecordResult<EntityRecordItem> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        return recordApi.getTicketDetails(token, entityId)
    }

    override suspend fun createTicket(input: CreateTicketInput): RecordResult<EntityRecordItem> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        val result = recordApi.createTicket(token, input)
        if (result is RecordResult.Success) {
            // Clear cache so newly created ticket appears on records screen
            recordsCache.clear()
        }
        return result
    }

    override suspend fun updateTicket(entityId: String, input: UpdateTicketInput): RecordResult<EntityRecordItem> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        val result = recordApi.updateTicket(token, entityId, input)
        if (result is RecordResult.Success) {
            recordsCache.clear()
        }
        return result
    }

    override suspend fun getTicketTransitions(entityId: String): RecordResult<List<TicketTransition>> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        return recordApi.getTicketTransitions(token, entityId)
    }

    override suspend fun getTicketComments(entityId: String): RecordResult<List<TicketComment>> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        return recordApi.getTicketComments(token, entityId)
    }

    override suspend fun addTicketComment(entityId: String, text: String): RecordResult<TicketComment> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        return recordApi.addTicketComment(token, entityId, text)
    }

    override suspend fun getChildTickets(parentId: String, forceRefresh: Boolean): RecordResult<List<EntityRecordItem>> {
        if (!forceRefresh && childTicketsCache.containsKey(parentId)) {
            return RecordResult.Success(childTicketsCache[parentId] ?: emptyList())
        }
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        val result = recordApi.getChildTickets(token, parentId)
        if (result is RecordResult.Success) {
            childTicketsCache[parentId] = result.data
        }
        return result
    }

    override suspend fun createChildTicket(input: CreateChildTicketInput): RecordResult<EntityRecordItem> {
        val token = authRepository.getValidAccessToken() ?: return RecordResult.Unauthorized
        val result = recordApi.createChildTicket(token, input)
        if (result is RecordResult.Success) {
            childTicketsCache.remove(input.parentId)
            recordsCache.clear()
        }
        return result
    }

    companion object {
        private const val TAG = "RecordRepository"
    }
}
