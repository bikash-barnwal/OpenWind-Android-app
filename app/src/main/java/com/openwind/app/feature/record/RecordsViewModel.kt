package com.openwind.app.feature.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openwind.app.core.record.model.*
import com.openwind.app.core.record.repository.RecordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for the Records Screen.
 */
data class RecordsUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val allWorkflows: List<WorkflowRecordItem> = emptyList(),
    val displayedWorkflows: List<WorkflowRecordItem> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: String = "All",
    val availableFilters: List<Pair<String, String>> = listOf(
        "All" to "all",
        "Active" to "active",
        "Assigned to me" to "assigned",
        "Watching" to "watching",
        "I created" to "created",
        "Sub-tasks" to "subtasks"
    ),
    val filterCounts: Map<String, Int> = emptyMap()
) {
    val totalWorkflowsCount: Int
        get() = allWorkflows.size
}

/**
 * ViewModel orchestrating Records UI state and API data fetching.
 */
class RecordsViewModel(
    private val repository: RecordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordsUiState(isLoading = true))
    val uiState: StateFlow<RecordsUiState> = _uiState.asStateFlow()

    init {
        loadRecords(forceRefresh = false)
    }

    /**
     * Loads workflow records from repository and updates the UI state.
     */
    fun loadRecords(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { current ->
                if (forceRefresh) {
                    current.copy(isRefreshing = true, errorMessage = null)
                } else {
                    current.copy(isLoading = true, errorMessage = null)
                }
            }

            when (val result = repository.getRecords(forceRefresh)) {
                is RecordResult.Success -> {
                    val workflows = result.data
                    val myTickets = repository.myTicketsData.value
                    val counts = computeFilterCounts(workflows, myTickets)
                    val filtered = applyFilters(
                        workflows = workflows,
                        query = _uiState.value.searchQuery,
                        filterId = _uiState.value.selectedFilter,
                        myTickets = myTickets
                    )

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            allWorkflows = workflows,
                            displayedWorkflows = filtered,
                            filterCounts = counts,
                            errorMessage = null
                        )
                    }
                }
                is RecordResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = "Your session has expired. Please sign in again."
                        )
                    }
                }
                is RecordResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    /**
     * Handles search input query changes and filters workflows in real time.
     */
    fun onSearchQueryChanged(query: String) {
        _uiState.update { state ->
            val filtered = applyFilters(
                workflows = state.allWorkflows,
                query = query,
                filterId = state.selectedFilter,
                myTickets = repository.myTicketsData.value
            )
            state.copy(
                searchQuery = query,
                displayedWorkflows = filtered
            )
        }
    }

    /**
     * Handles filter chip selection (e.g. "All", "Active", "Assigned to me", etc.).
     */
    fun onFilterSelected(filterId: String) {
        _uiState.update { state ->
            val filtered = applyFilters(
                workflows = state.allWorkflows,
                query = state.searchQuery,
                filterId = filterId,
                myTickets = repository.myTicketsData.value
            )
            state.copy(
                selectedFilter = filterId,
                displayedWorkflows = filtered
            )
        }
    }

    /**
     * Refreshes data bypassing memory cache.
     */
    fun refresh() {
        loadRecords(forceRefresh = true)
    }

    /**
     * Dismisses the error message banner.
     */
    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun applyFilters(
        workflows: List<WorkflowRecordItem>,
        query: String,
        filterId: String,
        myTickets: MyTicketsData?
    ): List<WorkflowRecordItem> {
        val lowerQuery = query.trim().lowercase()

        return workflows.filter { wf ->
            // 1. Text Search Filter (name, states, slug)
            val matchesSearch = lowerQuery.isEmpty() ||
                    wf.name.lowercase().contains(lowerQuery) ||
                    wf.slug.lowercase().contains(lowerQuery) ||
                    wf.states.any { it.label.lowercase().contains(lowerQuery) || it.name.lowercase().contains(lowerQuery) }

            if (!matchesSearch) return@filter false

            // 2. Chip Filter logic matching OpenWind AdminRecords:
            when (filterId.lowercase()) {
                "all" -> true
                "active" -> wf.isActive
                "assigned" -> {
                    myTickets?.parentTickets?.any {
                        it.workflowId == wf.id && it.accessReason == AccessReason.ASSIGNED
                    } == true || wf.accessibleTicketCount > 0
                }
                "watching" -> {
                    myTickets?.parentTickets?.any {
                        it.workflowId == wf.id && it.accessReason == AccessReason.MENTION
                    } == true
                }
                "created" -> {
                    myTickets?.parentTickets?.any {
                        it.workflowId == wf.id && it.accessReason == AccessReason.CREATOR
                    } == true
                }
                "subtasks" -> {
                    myTickets?.childWorkflowIds?.contains(wf.id) == true
                }
                else -> true
            }
        }
    }

    private fun computeFilterCounts(
        workflows: List<WorkflowRecordItem>,
        myTickets: MyTicketsData?
    ): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        counts["all"] = workflows.size
        counts["active"] = workflows.count { it.isActive }

        counts["assigned"] = workflows.count { wf ->
            myTickets?.parentTickets?.any {
                it.workflowId == wf.id && it.accessReason == AccessReason.ASSIGNED
            } == true || wf.accessibleTicketCount > 0
        }

        counts["watching"] = workflows.count { wf ->
            myTickets?.parentTickets?.any {
                it.workflowId == wf.id && it.accessReason == AccessReason.MENTION
            } == true
        }

        counts["created"] = workflows.count { wf ->
            myTickets?.parentTickets?.any {
                it.workflowId == wf.id && it.accessReason == AccessReason.CREATOR
            } == true
        }

        counts["subtasks"] = workflows.count { wf ->
            myTickets?.childWorkflowIds?.contains(wf.id) == true
        }

        return counts
    }

    /**
     * Factory for creating instances of [RecordsViewModel].
     */
    class Factory(private val repository: RecordRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(RecordsViewModel::class.java)) {
                return RecordsViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
