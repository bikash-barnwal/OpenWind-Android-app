package com.openwind.app.feature.record

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openwind.app.core.record.model.EntityRecordItem
import com.openwind.app.core.record.model.TenantUser
import com.openwind.app.core.record.repository.RecordRepository
import com.openwind.app.core.theme.*
import com.openwind.app.core.ui.OpenWindDateUtils
import com.openwind.app.feature.ticket.CreateTicketScreen
import com.openwind.app.feature.ticket.TicketDetailsScreen

@Composable
fun RecordDetailsScreen(
    isDarkTheme: Boolean,
    onBackClick: () -> Unit,
    workflowId: String? = null,
    workflowTitle: String? = null,
    entityTypeId: String? = null
) {
    val colors = if (isDarkTheme) darkColors else lightColors
    val context = LocalContext.current
    val repository = remember { RecordRepository.getInstance(context) }
    val viewModel: RecordDetailsViewModel = viewModel(
        factory = RecordDetailsViewModel.Factory(repository, workflowId, entityTypeId),
        key = workflowId ?: "default"
    )
    val uiState by viewModel.uiState.collectAsState()

    var showFilterDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var showCreateTicket by remember { mutableStateOf(false) }
    var selectedRecord by remember { mutableStateOf<EntityRecordItem?>(null) }
    var showTicketDetails by remember { mutableStateOf(false) }

    val headerTitle = workflowTitle ?: uiState.workflowTitle

    if (showCreateTicket) {
        CreateTicketScreen(
            isDarkTheme = isDarkTheme,
            onClose = { showCreateTicket = false },
            workflowId = workflowId,
            workflowName = headerTitle,
            entityTypeId = entityTypeId,
            onTicketCreated = {
                viewModel.refresh()
            }
        )
        return
    }

    if (showTicketDetails && selectedRecord != null) {
        TicketDetailsScreen(
            isDarkTheme = isDarkTheme,
            onBackClick = {
                showTicketDetails = false
                selectedRecord = null
            },
            recordId = selectedRecord?.id,
            initialRecord = selectedRecord,
            onRecordUpdated = {
                viewModel.refresh()
            }
        )
        return
    }

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Scaffold(
            containerColor = colors.background,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showCreateTicket = true },
                    containerColor = Color(0xFF8B5CF6),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    icon = { Icon(imageVector = Icons.Default.Add, contentDescription = "Create Ticket") },
                    text = { Text("New Ticket", fontWeight = FontWeight.Bold) }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding())
            ) {
                // Header Section
                DetailsHeaderSection(
                    title = headerTitle,
                    searchQuery = searchQuery,
                    totalRecords = uiState.records.size,
                    hasActiveFilters = uiState.filterAssignee != null || uiState.filterSeverity != null,
                    onSearchChange = {
                        searchQuery = it
                        viewModel.onSearchQueryChanged(it)
                    },
                    onBackClick = onBackClick,
                    onFilterClick = { showFilterDialog = true },
                    onRefreshClick = { viewModel.refresh() }
                )

                // State Tabs Section (includes ALL + individual columns)
                DetailsTabsSection(
                    tabs = uiState.availableTabs,
                    selectedTab = uiState.selectedTab,
                    onTabSelected = { viewModel.selectTab(it) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Records Content
                if (uiState.isLoading && uiState.displayedRecords.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color(0xFF8B5CF6))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Loading records...", color = colors.textSecondary, fontSize = 13.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ViewColumn,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${uiState.selectedTab} RECORDS",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.textSecondary,
                                        letterSpacing = 1.sp
                                    )
                                }
                                Text(
                                    text = "Showing ${uiState.displayedRecords.size} of ${uiState.records.size}",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        if (uiState.displayedRecords.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Inbox,
                                            contentDescription = null,
                                            tint = colors.textSecondary.copy(alpha = 0.4f),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "No records found in this view",
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Try clearing your filters or create a new ticket below.",
                                            color = colors.textSecondary,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Button(
                                            onClick = { showCreateTicket = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Create Ticket", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            items(
                                items = uiState.displayedRecords,
                                key = { it.id.ifBlank { it.title } }
                            ) { recordItem ->
                                val assigneeUser = uiState.users.firstOrNull { it.userId == recordItem.assignedTo }
                                val assigneeName = recordItem.assignedToName
                                    ?: assigneeUser?.displayLabel
                                    ?: if (!recordItem.assignedTo.isNullOrBlank()) recordItem.assignedTo!!.take(8) else "Unassigned"

                                ClaimCard(
                                    record = recordItem,
                                    assigneeName = assigneeName,
                                    onClick = {
                                        selectedRecord = recordItem
                                        showTicketDetails = true
                                    }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp)) // Floating button clearance
                        }
                    }
                }
            }

            if (showFilterDialog) {
                RecordFilterDialog(
                    users = uiState.users,
                    selectedAssignee = uiState.filterAssignee,
                    selectedSeverity = uiState.filterSeverity,
                    onApply = { assignee, severity ->
                        viewModel.applyFilters(assignee, severity)
                        showFilterDialog = false
                    },
                    onReset = {
                        viewModel.clearFilters()
                        showFilterDialog = false
                    },
                    onDismiss = { showFilterDialog = false }
                )
            }
        }
    }
}

@Composable
private fun DetailsHeaderSection(
    title: String,
    searchQuery: String,
    totalRecords: Int,
    hasActiveFilters: Boolean,
    onSearchChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onFilterClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
    ) {
        // Line 1: Back Icon, Title, and Action Buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(colors.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .clickable { onBackClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$totalRecords total records",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }

            IconButton(
                onClick = onRefreshClick,
                modifier = Modifier
                    .size(38.dp)
                    .background(colors.surface, RoundedCornerShape(12.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Line 2: Search Bar and Filter Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search by title, ID, assignee...", color = colors.textSecondary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = colors.border,
                    focusedBorderColor = Color(0xFF8B5CF6),
                    unfocusedContainerColor = colors.surface,
                    focusedContainerColor = colors.surface,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
            Spacer(modifier = Modifier.width(10.dp))
            IconButtonBox(
                icon = Icons.Default.FilterList,
                isPrimary = hasActiveFilters,
                onClick = onFilterClick
            )
        }
    }
}

@Composable
private fun IconButtonBox(icon: ImageVector, isPrimary: Boolean = false, onClick: () -> Unit) {
    val colors = LocalAnalyticsColors.current
    val tint = if (isPrimary) Color(0xFF8B5CF6) else colors.textSecondary
    val borderColor = if (isPrimary) Color(0xFF8B5CF6) else colors.border
    val bgColor = if (isPrimary) Color(0xFF8B5CF6).copy(alpha = 0.15f) else colors.surface

    Box(
        modifier = Modifier
            .size(48.dp)
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DetailsTabsSection(
    tabs: List<StateTabItem>,
    selectedTab: String,
    onTabSelected: (String) -> Unit
) {
    val colors = LocalAnalyticsColors.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(tabs) { tab ->
            val isSelected = selectedTab.equals(tab.name, ignoreCase = true)
            val dotColor = tab.color?.let {
                try { Color(android.graphics.Color.parseColor(if (it.startsWith("#")) it else "#$it")) } catch (_: Exception) { Color(0xFF6366F1) }
            } ?: Color(0xFF6366F1)

            TabChip(
                title = tab.label.ifBlank { tab.name },
                count = tab.count.toString(),
                isSelected = isSelected,
                dotColor = dotColor,
                onClick = { onTabSelected(tab.name) }
            )
        }
    }
}

@Composable
private fun TabChip(
    title: String,
    count: String,
    isSelected: Boolean,
    dotColor: Color,
    onClick: () -> Unit = {}
) {
    val colors = LocalAnalyticsColors.current
    val bgColor = if (isSelected) Color(0xFF8B5CF6) else colors.surface
    val textColor = if (isSelected) Color.White else colors.textSecondary
    val borderColor = if (isSelected) Color.Transparent else colors.border

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!title.equals("All", ignoreCase = true)) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (isSelected) Color.White else dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .background(if (isSelected) Color.White.copy(alpha = 0.25f) else colors.border.copy(alpha = 0.5f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            Text(
                text = count,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

@Composable
private fun ClaimCard(
    record: EntityRecordItem,
    assigneeName: String,
    onClick: () -> Unit = {}
) {
    val colors = LocalAnalyticsColors.current
    val sev = (record.severity ?: "medium").lowercase()
    val sevColor = when (sev) {
        "critical" -> Color(0xFFEF4444)
        "high" -> Color(0xFFF97316)
        "low" -> Color(0xFF10B981)
        else -> Color(0xFFF59E0B)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = record.displayId,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF8B5CF6).copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = (record.currentState ?: "Draft").replaceFirstChar { it.uppercase() },
                                fontSize = 10.sp,
                                color = Color(0xFF8B5CF6),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .background(sevColor.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = sev.uppercase(),
                        color = sevColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Assignee Info
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFF8B5CF6), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = assigneeName.take(1).uppercase(),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = assigneeName,
                        fontSize = 13.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Due Date with Calendar Icon
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Due Date",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = OpenWindDateUtils.formatIsoToDisplay(record.dueDate),
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordFilterDialog(
    users: List<TenantUser>,
    selectedAssignee: String?,
    selectedSeverity: String?,
    onApply: (assignee: String?, severity: String?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    var assigneeChoice by remember { mutableStateOf(selectedAssignee) }
    var severityChoice by remember { mutableStateOf(selectedSeverity) }
    var isAssigneeMenuOpen by remember { mutableStateOf(false) }

    val chosenUser = users.firstOrNull { it.userId == assigneeChoice }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Filter Records", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = colors.textPrimary)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Severity Filter
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SEVERITY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary, letterSpacing = 1.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(null to "All", "low" to "Low", "medium" to "Med", "high" to "High", "critical" to "Crit").forEach { (sevValue, label) ->
                            val isSel = severityChoice.equals(sevValue, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) Color(0xFF8B5CF6).copy(alpha = 0.2f) else colors.surface)
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) Color(0xFF8B5CF6) else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { severityChoice = sevValue }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) Color(0xFF8B5CF6) else colors.textPrimary
                                )
                            }
                        }
                    }
                }

                // Assignee Filter
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ASSIGNEE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary, letterSpacing = 1.sp)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = when (assigneeChoice) {
                                null -> "All Assignees"
                                "__unassigned__" -> "Unassigned"
                                else -> chosenUser?.displayLabel ?: assigneeChoice!!.take(8)
                            },
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = {
                                IconButton(onClick = { isAssigneeMenuOpen = !isAssigneeMenuOpen }) {
                                    Icon(Icons.Default.KeyboardArrowDown, null)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isAssigneeMenuOpen = true },
                            shape = RoundedCornerShape(12.dp)
                        )

                        DropdownMenu(
                            expanded = isAssigneeMenuOpen,
                            onDismissRequest = { isAssigneeMenuOpen = false },
                            modifier = Modifier.background(colors.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Assignees") },
                                onClick = {
                                    assigneeChoice = null
                                    isAssigneeMenuOpen = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Unassigned") },
                                onClick = {
                                    assigneeChoice = "__unassigned__"
                                    isAssigneeMenuOpen = false
                                }
                            )
                            users.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u.displayLabel) },
                                    onClick = {
                                        assigneeChoice = u.userId
                                        isAssigneeMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(assigneeChoice, severityChoice) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) {
                Text("Reset Filters", color = Color(0xFFEF4444))
            }
        }
    )
}
