package com.openwind.app.core.dashboard.model

import com.openwind.app.core.model.Ticket

/**
 * Domain & DTO models corresponding to OpenWind's GET /dashboard/my-view endpoint.
 * Reference: OPENWIND/OpenWind/apps/api/src/routes/dashboard/schemas.ts
 */

data class WorkflowStateCount(
    val stateId: String,
    val stateName: String,
    val count: Int
)

data class WorkflowBreakdown(
    val workflowId: String,
    val workflowName: String,
    val counts: List<WorkflowStateCount> = emptyList(),
    val total: Int = 0
)

data class TicketSummary(
    val entityId: String,
    val entityTypeId: String,
    val entityTypeName: String,
    val workflowId: String?,
    val workflowName: String?,
    val stateName: String,
    val title: String,
    val dueDate: String?,
    val isOverdue: Boolean,
    val assignedTo: String? = null,
    val assignedToName: String? = null
) {
    fun toTicket(): Ticket {
        return Ticket(
            id = entityId,
            title = title,
            workflow = workflowName ?: entityTypeName,
            status = stateName.ifBlank { if (isOverdue) "Overdue" else "Open" }
        )
    }
}

data class TicketsSection(
    val items: List<TicketSummary> = emptyList(),
    val totalQualifying: Int = 0,
    val unavailable: Boolean = false
)

data class DueDateItem(
    val entityId: String,
    val entityTypeId: String,
    val entityTypeName: String,
    val workflowId: String?,
    val title: String,
    val dueDate: String,
    val isOverdue: Boolean
)

data class DueDatesSection(
    val items: List<DueDateItem> = emptyList(),
    val totalQualifying: Int = 0,
    val unavailable: Boolean = false
)

data class SlaRiskItem(
    val entityId: String,
    val entityTypeId: String,
    val entityTypeName: String,
    val title: String,
    val workflowId: String,
    val stateName: String,
    val hoursOver: Double
)

data class SlaRiskSection(
    val items: List<SlaRiskItem> = emptyList(),
    val totalQualifying: Int = 0,
    val unavailable: Boolean = false
)

data class AdminWorkflow(
    val workflowId: String,
    val workflowName: String,
    val entityTypeId: String
)

data class SavedViewSummary(
    val id: String,
    val name: String,
    val entityTypeId: String,
    val entityTypeName: String
)

data class PendingApprovalItem(
    val requestId: String,
    val entityId: String,
    val entityTypeId: String,
    val entityTypeName: String,
    val title: String,
    val requesterId: String,
    val workflowId: String,
    val workflowName: String,
    val requestedLevel: String,
    val createdAt: String
)

data class PendingApprovalsSection(
    val items: List<PendingApprovalItem> = emptyList(),
    val totalQualifying: Int = 0,
    val unavailable: Boolean = false
)

data class DashboardData(
    val workflows: List<WorkflowBreakdown> = emptyList(),
    val tickets: TicketsSection = TicketsSection(),
    val dueDates: DueDatesSection = DueDatesSection(),
    val slaRisk: SlaRiskSection = SlaRiskSection(),
    val adminWorkflows: List<AdminWorkflow> = emptyList(),
    val savedViews: List<SavedViewSummary> = emptyList(),
    val pendingApprovals: PendingApprovalsSection = PendingApprovalsSection()
)

/**
 * Result wrapper for Dashboard API and Repository calls.
 */
sealed interface DashboardResult {
    data class Success(val data: DashboardData) : DashboardResult
    data class Error(
        val message: String,
        val code: String? = null,
        val cause: Throwable? = null
    ) : DashboardResult
    data object Unauthorized : DashboardResult
}
