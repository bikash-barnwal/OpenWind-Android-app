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

data class StateTabItem(
    val name: String,
    val label: String,
    val count: Int,
    val color: String? = null
)

data class RecordDetailsUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val workflow: WorkflowRecordItem? = null,
    val workflowTitle: String = "Expense Claims",
    val records: List<EntityRecordItem> = emptyList(),
    val displayedRecords: List<EntityRecordItem> = emptyList(),
    val selectedTab: String = "DRAFT",
    val searchQuery: String = "",
    val availableTabs: List<StateTabItem> = emptyList(),
    val users: List<TenantUser> = emptyList(),
    val filterAssignee: String? = null,
    val filterSeverity: String? = null
)

class RecordDetailsViewModel(
    private val repository: RecordRepository,
    private val workflowId: String? = null,
    private val entityTypeId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordDetailsUiState(isLoading = !workflowId.isNullOrBlank()))
    val uiState: StateFlow<RecordDetailsUiState> = _uiState.asStateFlow()

    init {
        loadUsers()
        if (!workflowId.isNullOrBlank()) {
            loadRecords(forceRefresh = false)
        }
    }

    fun loadUsers() {
        viewModelScope.launch {
            when (val userRes = repository.getUsers(forceRefresh = false)) {
                is RecordResult.Success -> {
                    _uiState.update { it.copy(users = userRes.data) }
                }
                else -> { /* Ignore or keep current */ }
            }
        }
    }

    fun loadRecords(forceRefresh: Boolean = false) {
        val wfId = workflowId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = !forceRefresh, isRefreshing = forceRefresh, errorMessage = null) }

            // Find workflow metadata from repository state
            val cachedWf = repository.workflows.value.firstOrNull { it.id == wfId }
            val resolvedEntityTypeId = entityTypeId?.takeIf { it.isNotBlank() } ?: cachedWf?.entityTypeId ?: ""

            when (val result = repository.getWorkflowRecords(wfId, resolvedEntityTypeId, forceRefresh)) {
                is RecordResult.Success -> {
                    val allRecords = result.data
                    val states = cachedWf?.states ?: emptyList()

                    val stateTabs = if (states.isNotEmpty()) {
                        states.map { s ->
                            val count = allRecords.count { (it.currentState ?: "").equals(s.name, ignoreCase = true) }
                            StateTabItem(name = s.name.uppercase(), label = s.label, count = count, color = s.color)
                        }
                    } else {
                        listOf("DRAFT", "SUBMITTED", "APPROVED", "PAID").map { stateName ->
                            val count = allRecords.count { (it.currentState ?: "").equals(stateName, ignoreCase = true) }
                            StateTabItem(name = stateName, label = stateName, count = count, color = null)
                        }
                    }

                    val tabs = listOf(
                        StateTabItem(name = "ALL", label = "All", count = allRecords.size, color = null)
                    ) + stateTabs

                    val currentTab = if (tabs.any { it.name.equals(_uiState.value.selectedTab, ignoreCase = true) }) {
                        _uiState.value.selectedTab
                    } else {
                        "ALL"
                    }

                    val filtered = filterRecords(
                        records = allRecords,
                        tab = currentTab,
                        query = _uiState.value.searchQuery,
                        assignee = _uiState.value.filterAssignee,
                        severity = _uiState.value.filterSeverity
                    )

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            workflow = cachedWf,
                            workflowTitle = cachedWf?.name ?: it.workflowTitle,
                            records = allRecords,
                            displayedRecords = filtered,
                            selectedTab = currentTab,
                            availableTabs = tabs,
                            errorMessage = null
                        )
                    }
                }
                is RecordResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = "Session expired. Please sign in again."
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

    fun selectTab(tab: String) {
        _uiState.update { state ->
            val filtered = filterRecords(
                records = state.records,
                tab = tab,
                query = state.searchQuery,
                assignee = state.filterAssignee,
                severity = state.filterSeverity
            )
            state.copy(selectedTab = tab, displayedRecords = filtered)
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { state ->
            val filtered = filterRecords(
                records = state.records,
                tab = state.selectedTab,
                query = query,
                assignee = state.filterAssignee,
                severity = state.filterSeverity
            )
            state.copy(searchQuery = query, displayedRecords = filtered)
        }
    }

    fun applyFilters(assignee: String?, severity: String?) {
        _uiState.update { state ->
            val filtered = filterRecords(
                records = state.records,
                tab = state.selectedTab,
                query = state.searchQuery,
                assignee = assignee,
                severity = severity
            )
            state.copy(
                filterAssignee = assignee,
                filterSeverity = severity,
                displayedRecords = filtered
            )
        }
    }

    fun clearFilters() {
        applyFilters(assignee = null, severity = null)
    }

    fun refresh() {
        loadRecords(forceRefresh = true)
        loadUsers()
    }

    private fun filterRecords(
        records: List<EntityRecordItem>,
        tab: String,
        query: String,
        assignee: String?,
        severity: String?
    ): List<EntityRecordItem> {
        val cleanQuery = query.trim().lowercase()
        return records.filter { rec ->
            val matchesTab = tab.equals("ALL", ignoreCase = true) ||
                    (rec.currentState ?: "DRAFT").equals(tab, ignoreCase = true)

            val matchesQuery = cleanQuery.isEmpty() ||
                    rec.title.lowercase().contains(cleanQuery) ||
                    rec.id.lowercase().contains(cleanQuery) ||
                    (rec.assignedToName?.lowercase()?.contains(cleanQuery) == true) ||
                    (rec.assignedTo?.lowercase()?.contains(cleanQuery) == true)

            val matchesAssignee = assignee == null ||
                    (assignee == "__unassigned__" && rec.assignedTo.isNullOrBlank()) ||
                    rec.assignedTo == assignee

            val matchesSeverity = severity == null ||
                    rec.severity.equals(severity, ignoreCase = true)

            matchesTab && matchesQuery && matchesAssignee && matchesSeverity
        }
    }

    class Factory(
        private val repository: RecordRepository,
        private val workflowId: String?,
        private val entityTypeId: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecordDetailsViewModel(repository, workflowId, entityTypeId) as T
        }
    }
}
