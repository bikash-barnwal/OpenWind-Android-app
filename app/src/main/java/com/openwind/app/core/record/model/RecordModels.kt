package com.openwind.app.core.record.model

import androidx.compose.ui.graphics.Color

/**
 * Domain and DTO models for OpenWind Records Screen.
 * Reference implementation:
 * - OPENWIND/OpenWind/apps/admin-ui/src/pages/records/index.tsx
 * - OPENWIND/OpenWind/apps/admin-ui/src/pages/records/workflow-records.tsx
 * - OPENWIND/OpenWind/apps/api/src/routes/workflows/list.ts
 * - OPENWIND/OpenWind/apps/api/src/routes/entities/my-tickets.ts
 */

/**
 * Workflow State definition with visual metadata.
 */
data class WorkflowRecordState(
    val id: String = "",
    val name: String,
    val label: String,
    val color: String? = null,
    val isTerminal: Boolean = false,
    val sortOrder: Int = 0
) {
    /**
     * Parse hex color string (e.g. "#6366F1", "#10B981") or provide fallback.
     */
    fun resolvedColor(fallback: Color = Color(0xFF6366F1)): Color {
        val hex = color?.trim() ?: return fallback
        return try {
            val cleanHex = if (hex.startsWith("#")) hex.substring(1) else hex
            when (cleanHex.length) {
                6 -> Color(android.graphics.Color.parseColor("#$cleanHex"))
                8 -> Color(android.graphics.Color.parseColor("#$cleanHex"))
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}

/**
 * Domain model representing a Workflow card on the Records Screen.
 */
data class WorkflowRecordItem(
    val id: String,
    val name: String,
    val slug: String,
    val entityTypeId: String,
    val initialState: String = "",
    val recordCount: Int = 0,
    val accessibleTicketCount: Int = 0,
    val states: List<WorkflowRecordState> = emptyList(),
    val transitionCount: Int = 0,
    val createdBy: String? = null,
    val assignedTo: List<String> = emptyList(),
    val isActive: Boolean = true,
    val iconKey: String = resolveIconKey(name),
    val gradientIndex: Int = 0
) {
    val statsText: String
        get() = "${states.size} states • $transitionCount transitions"

    val badgeText: String
        get() = when {
            accessibleTicketCount > 0 -> "$accessibleTicketCount records"
            recordCount > 0 -> "$recordCount records"
            isActive -> "Active"
            else -> "0 records"
        }

    companion object {
        fun resolveIconKey(name: String): String {
            val lower = name.lowercase()
            return when {
                lower.contains("expense") || lower.contains("reimburse") || lower.contains("pay") || lower.contains("cost") -> "money"
                lower.contains("ticket") || lower.contains("support") || lower.contains("help") || lower.contains("issue") -> "support"
                lower.contains("tender") || lower.contains("bid") || lower.contains("boq") || lower.contains("contract") -> "assignment"
                lower.contains("order") || lower.contains("shipping") || lower.contains("fulfill") || lower.contains("logistic") -> "shipping"
                lower.contains("sale") || lower.contains("lead") || lower.contains("crm") || lower.contains("deal") -> "sales"
                else -> "default"
            }
        }

        fun toWorkflowSlug(name: String): String {
            return name.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
        }
    }
}

/**
 * Access reason for records in /entities/my-tickets.
 */
enum class AccessReason(val rawValue: String) {
    CREATOR("creator"),
    ASSIGNED("assigned"),
    MENTION("mention"),
    MANUAL("manual"),
    UNKNOWN("unknown");

    companion object {
        fun fromString(value: String?): AccessReason {
            return when (value?.lowercase()?.trim()) {
                "creator" -> CREATOR
                "assigned" -> ASSIGNED
                "mention" -> MENTION
                "manual" -> MANUAL
                else -> UNKNOWN
            }
        }
    }
}

/**
 * Parent ticket reference returned by /entities/my-tickets.
 */
data class MyTicketParent(
    val id: String,
    val workflowId: String,
    val accessReason: AccessReason = AccessReason.UNKNOWN
)

/**
 * Aggregated data returned by /entities/my-tickets.
 */
data class MyTicketsData(
    val workflows: List<WorkflowRecordItem> = emptyList(),
    val parentTickets: List<MyTicketParent> = emptyList(),
    val childWorkflowIds: Set<String> = emptySet()
)

/**
 * Represents an individual Record / Ticket within a workflow.
 */
data class EntityRecordItem(
    val id: String,
    val workflowId: String? = null,
    val entityTypeId: String? = null,
    val currentState: String? = null,
    val fields: Map<String, Any?> = emptyMap(),
    val title: String = "Untitled Record",
    val assignedTo: String? = null,
    val assignedToName: String? = null,
    val dueDate: String? = null,
    val createdAt: String? = null,
    val accessReason: AccessReason = AccessReason.UNKNOWN,
    val severity: String? = null,
    val origin: String? = null,
    val parentId: String? = null,
    val childCount: Int = 0
) {
    val displayId: String
        get() = "#${id.take(8).ifBlank { "new" }}"

    val description: String?
        get() = fields["description"]?.toString()?.takeIf { it.isNotBlank() }
            ?: fields["remark"]?.toString()?.takeIf { it.isNotBlank() }
}

/**
 * Filter Chip definition for Records Screen.
 */
enum class RecordFilter(val label: String, val chipId: String) {
    ALL("All", "all"),
    ASSIGNED("Assigned to me", "assigned"),
    WATCHING("Watching", "watching"),
    CREATED("I created", "created"),
    SUBTASKS("Sub-tasks", "subtasks");

    companion object {
        fun fromChipId(id: String): RecordFilter {
            return entries.firstOrNull { it.chipId.equals(id, ignoreCase = true) } ?: ALL
        }
    }
}

/**
 * User definition from /api/users used for assignment pickers and author display.
 */
data class TenantUser(
    val userId: String,
    val email: String? = null,
    val displayName: String? = null
) {
    val displayLabel: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: email ?: userId.take(8)

    val avatarInitial: String
        get() = (displayName ?: email ?: "U").trim().take(1).uppercase()
}

/**
 * Available workflow transition for an entity instance.
 */
data class TicketTransition(
    val id: String,
    val fromState: String,
    val toState: String,
    val label: String,
    val requiresComment: Boolean = false
)

/**
 * Comment or timeline event on a ticket.
 */
data class TicketComment(
    val id: String,
    val text: String,
    val actorId: String = "",
    val actorName: String = "User",
    val createdAt: String = "",
    val fromState: String? = null,
    val toState: String? = null
)

/**
 * Payload for POST /entities to create a new ticket/record.
 */
data class CreateTicketInput(
    val entityTypeId: String,
    val workflowId: String? = null,
    val title: String,
    val dueDate: String = "",
    val remark: String = "Ticket created via Android App",
    val assignedTo: String? = null,
    val severity: String = "medium",
    val currentState: String? = null,
    val fields: Map<String, Any?> = emptyMap()
)

/**
 * Payload for POST /entities/{id}/children to create a sub-ticket (child task).
 */
data class CreateChildTicketInput(
    val parentId: String,
    val entityTypeId: String = "",
    val title: String,
    val dueDate: String = "",
    val remark: String = "Sub-ticket created via OpenWind Mobile",
    val assignedTo: String? = null,
    val severity: String = "medium",
    val fields: Map<String, Any?> = emptyMap()
)

/**
 * Payload for PATCH /entities/{id} to update ticket fields.
 */
data class UpdateTicketInput(
    val title: String? = null,
    val description: String? = null,
    val remark: String? = null,
    val assignedTo: String? = null,
    val dueDate: String? = null,
    val severity: String? = null,
    val currentState: String? = null,
    val fields: Map<String, Any?>? = null
)

/**
 * Generic result wrapper for Record API and Repository calls.
 */
sealed interface RecordResult<out T> {
    data class Success<out T>(val data: T) : RecordResult<T>
    data class Error(
        val message: String,
        val code: String? = null,
        val cause: Throwable? = null
    ) : RecordResult<Nothing>
    data object Unauthorized : RecordResult<Nothing>
}

