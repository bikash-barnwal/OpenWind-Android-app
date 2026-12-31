package com.openwind.app.feature.ticket

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openwind.app.core.record.model.*
import com.openwind.app.core.record.repository.RecordRepository
import com.openwind.app.core.theme.*
import com.openwind.app.core.ui.OpenWindDatePickerDialog
import com.openwind.app.core.ui.OpenWindDateUtils
import kotlinx.coroutines.launch

enum class TicketDetailTab(val title: String) {
    DETAILS("Details"),
    SUBTASKS("Sub-Tickets"),
    COMMENTS("Activity & Comments")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailsScreen(
    isDarkTheme: Boolean,
    onBackClick: () -> Unit,
    recordId: String? = null,
    initialRecord: EntityRecordItem? = null,
    onRecordUpdated: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { RecordRepository.getInstance(context) }
    val colors = if (isDarkTheme) darkColors else lightColors

    var record by remember { mutableStateOf(initialRecord) }
    var transitions by remember { mutableStateOf<List<TicketTransition>>(emptyList()) }
    var comments by remember { mutableStateOf<List<TicketComment>>(emptyList()) }
    var childTickets by remember { mutableStateOf<List<EntityRecordItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(recordId != null && initialRecord == null) }
    var isChildrenLoading by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableStateOf(TicketDetailTab.DETAILS) }
    var commentInput by remember { mutableStateOf("") }
    var isPostingComment by remember { mutableStateOf(false) }

    // Dialog states
    var showStateMenu by remember { mutableStateOf(false) }
    var showSeverityMenu by remember { mutableStateOf(false) }
    var showAssigneeMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showEditTicketDialog by remember { mutableStateOf(false) }
    var showCreateSubTicketDialog by remember { mutableStateOf(false) }

    // Active sub-ticket for inspection (if user clicks a sub-ticket)
    var inspectingSubTicket by remember { mutableStateOf<EntityRecordItem?>(null) }

    val users by repository.users.collectAsState()
    val currentRecordId = recordId ?: initialRecord?.id ?: ""

    fun loadAllData(forceRefresh: Boolean = false) {
        if (currentRecordId.isBlank()) return
        coroutineScope.launch {
            if (!forceRefresh) isLoading = true

            // 1. Ticket details
            val recRes = repository.getTicketDetails(currentRecordId)
            if (recRes is RecordResult.Success) {
                record = recRes.data
            }

            // 2. Transitions
            val transRes = repository.getTicketTransitions(currentRecordId)
            if (transRes is RecordResult.Success) {
                transitions = transRes.data
            }

            // 3. Comments
            val commRes = repository.getTicketComments(currentRecordId)
            if (commRes is RecordResult.Success) {
                comments = commRes.data
            }

            // 4. Sub-tickets / Child instances
            isChildrenLoading = true
            val childRes = repository.getChildTickets(currentRecordId, forceRefresh)
            if (childRes is RecordResult.Success) {
                childTickets = childRes.data
            }
            isChildrenLoading = false

            // 5. Ensure users are loaded
            if (users.isEmpty()) {
                repository.getUsers(forceRefresh = false)
            }
            isLoading = false
        }
    }

    LaunchedEffect(currentRecordId) {
        loadAllData(forceRefresh = false)
    }

    // Interactive Date Picker Dialog for Due Date updates
    if (showDatePicker) {
        OpenWindDatePickerDialog(
            initialDateMillis = System.currentTimeMillis() + 7L * 24 * 3600 * 1000,
            onDateSelected = { _, isoString, displayString ->
                record = record?.copy(dueDate = isoString)
                showDatePicker = false
                coroutineScope.launch {
                    val updateResult = repository.updateTicket(
                        currentRecordId,
                        UpdateTicketInput(dueDate = isoString)
                    )
                    if (updateResult is RecordResult.Success) {
                        Toast.makeText(context, "Due date updated to $displayString", Toast.LENGTH_SHORT).show()
                        onRecordUpdated()
                    } else {
                        Toast.makeText(context, "Failed to update due date", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showDatePicker = false }
        )
    }

    // Edit Full Ticket Dialog
    if (showEditTicketDialog && record != null) {
        EditTicketDialog(
            record = record!!,
            users = users,
            onDismiss = { showEditTicketDialog = false },
            onSave = { updatedInput ->
                showEditTicketDialog = false
                coroutineScope.launch {
                    val res = repository.updateTicket(currentRecordId, updatedInput)
                    if (res is RecordResult.Success) {
                        record = res.data
                        Toast.makeText(context, "Ticket updated successfully", Toast.LENGTH_SHORT).show()
                        loadAllData(forceRefresh = true)
                        onRecordUpdated()
                    } else if (res is RecordResult.Error) {
                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // Create Sub-Ticket Dialog
    if (showCreateSubTicketDialog) {
        CreateSubTicketDialog(
            parentId = currentRecordId,
            entityTypeId = record?.entityTypeId ?: "",
            users = users,
            onDismiss = { showCreateSubTicketDialog = false },
            onCreated = { input ->
                showCreateSubTicketDialog = false
                coroutineScope.launch {
                    val res = repository.createChildTicket(input)
                    if (res is RecordResult.Success) {
                        Toast.makeText(context, "Sub-ticket created successfully", Toast.LENGTH_SHORT).show()
                        // Refresh child tickets
                        val refreshed = repository.getChildTickets(currentRecordId, forceRefresh = true)
                        if (refreshed is RecordResult.Success) {
                            childTickets = refreshed.data
                        }
                        onRecordUpdated()
                    } else if (res is RecordResult.Error) {
                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // Inspect Sub-Ticket Dialog / Sheet
    inspectingSubTicket?.let { subTicket ->
        SubTicketDetailDialog(
            subTicket = subTicket,
            users = users,
            onDismiss = { inspectingSubTicket = null }
        )
    }

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Scaffold(
            containerColor = colors.background,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = record?.displayId ?: "#${currentRecordId.take(8).ifBlank { "new" }}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF8B5CF6).copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = (record?.currentState ?: "Draft").replaceFirstChar { it.uppercase() },
                                        fontSize = 11.sp,
                                        color = Color(0xFF8B5CF6),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary)
                        }
                    },
                    actions = {
                        // Edit Ticket Button
                        IconButton(onClick = { showEditTicketDialog = true }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Ticket", tint = Color(0xFF8B5CF6))
                        }
                        // Refresh Button
                        IconButton(onClick = { loadAllData(forceRefresh = true) }) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh", tint = colors.textSecondary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
                )
            },
            bottomBar = {
                // Bottom bar for comments when on Comments tab or quick action
                if (selectedTab == TicketDetailTab.COMMENTS) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = commentInput,
                                onValueChange = { commentInput = it },
                                placeholder = { Text("Add comment or note...", fontSize = 13.sp, color = colors.textSecondary) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = colors.border,
                                    focusedBorderColor = Color(0xFF8B5CF6),
                                    unfocusedContainerColor = colors.background,
                                    focusedContainerColor = colors.background,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary
                                ),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (commentInput.isBlank() || currentRecordId.isBlank()) return@Button
                                    isPostingComment = true
                                    coroutineScope.launch {
                                        val text = commentInput.trim()
                                        val postResult = repository.addTicketComment(currentRecordId, text)
                                        if (postResult is RecordResult.Success) {
                                            comments = listOf(postResult.data) + comments
                                            commentInput = ""
                                            Toast.makeText(context, "Comment posted", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Failed to post comment", Toast.LENGTH_SHORT).show()
                                        }
                                        isPostingComment = false
                                    }
                                },
                                enabled = !isPostingComment && commentInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                if (isPostingComment) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Post", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        ) { paddingValues ->
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color(0xFF8B5CF6))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Loading record details...", color = colors.textSecondary, fontSize = 14.sp)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    // Modern Navigation Tabs: Details, Sub-Tickets, Activity & Comments
                    TicketDetailTabRow(
                        selectedTab = selectedTab,
                        subTasksCount = childTickets.size,
                        commentsCount = comments.size,
                        onTabSelected = { selectedTab = it }
                    )

                    // Tab Contents
                    when (selectedTab) {
                        TicketDetailTab.DETAILS -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Title and State Transition Bar
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                Text(
                                                    text = record?.title ?: "Untitled Record",
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.textPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )

                                                // Status Transition Action Button / Menu
                                                Box {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(Color(0xFF8B5CF6).copy(alpha = 0.15f))
                                                            .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                                            .clickable { showStateMenu = true }
                                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .background(Color(0xFF10B981), CircleShape)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = (record?.currentState ?: "Draft").replaceFirstChar { it.uppercase() },
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF8B5CF6)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(16.dp))
                                                    }

                                                    DropdownMenu(
                                                        expanded = showStateMenu,
                                                        onDismissRequest = { showStateMenu = false },
                                                        modifier = Modifier.background(colors.surface)
                                                    ) {
                                                        if (transitions.isEmpty()) {
                                                            DropdownMenuItem(
                                                                text = { Text("No transitions available", color = colors.textSecondary) },
                                                                onClick = { showStateMenu = false }
                                                            )
                                                        } else {
                                                            transitions.forEach { transition ->
                                                                DropdownMenuItem(
                                                                    text = {
                                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(16.dp))
                                                                            Spacer(modifier = Modifier.width(8.dp))
                                                                            Text(
                                                                                text = transition.label.ifBlank { "Move to ${transition.toState}" },
                                                                                color = colors.textPrimary,
                                                                                fontWeight = FontWeight.Medium
                                                                            )
                                                                        }
                                                                    },
                                                                    onClick = {
                                                                        showStateMenu = false
                                                                        coroutineScope.launch {
                                                                            when (val trRes = repository.executeTransition(currentRecordId, transition.id)) {
                                                                                is RecordResult.Success -> {
                                                                                    record = record?.copy(currentState = transition.toState)
                                                                                    Toast.makeText(context, "State changed to ${transition.toState}", Toast.LENGTH_SHORT).show()
                                                                                    loadAllData(forceRefresh = true)
                                                                                    onRecordUpdated()
                                                                                }
                                                                                is RecordResult.Error -> {
                                                                                    Toast.makeText(context, trRes.message, Toast.LENGTH_SHORT).show()
                                                                                }
                                                                                else -> {}
                                                                            }
                                                                        }
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            record?.description?.let { desc ->
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Text(
                                                    text = desc,
                                                    fontSize = 14.sp,
                                                    color = colors.textSecondary,
                                                    lineHeight = 20.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                // Key Property Grid: Severity, Due Date, Assignee, Created
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            // Severity Box (Clickable dropdown)
                                            Box(modifier = Modifier.weight(1f)) {
                                                val sev = (record?.severity ?: "medium").lowercase()
                                                val sevColor = when (sev) {
                                                    "critical" -> Color(0xFFEF4444)
                                                    "high" -> Color(0xFFF97316)
                                                    "low" -> Color(0xFF10B981)
                                                    else -> Color(0xFFF59E0B)
                                                }

                                                InteractivePropertyCard(
                                                    label = "SEVERITY",
                                                    labelColor = sevColor,
                                                    borderColor = sevColor.copy(alpha = 0.4f),
                                                    onClick = { showSeverityMenu = true }
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(sev.replaceFirstChar { it.uppercase() }, color = sevColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                                        Icon(Icons.Default.KeyboardArrowDown, null, tint = sevColor, modifier = Modifier.size(18.dp))
                                                    }
                                                }

                                                DropdownMenu(
                                                    expanded = showSeverityMenu,
                                                    onDismissRequest = { showSeverityMenu = false },
                                                    modifier = Modifier.background(colors.surface)
                                                ) {
                                                    listOf("Low", "Medium", "High", "Critical").forEach { s ->
                                                        DropdownMenuItem(
                                                            text = { Text(s, color = colors.textPrimary) },
                                                            onClick = {
                                                                showSeverityMenu = false
                                                                val newSev = s.lowercase()
                                                                record = record?.copy(severity = newSev)
                                                                coroutineScope.launch {
                                                                    repository.updateTicket(currentRecordId, UpdateTicketInput(severity = newSev))
                                                                    onRecordUpdated()
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            // Due Date Box (Interactive Date Picker on Click!)
                                            Box(modifier = Modifier.weight(1f)) {
                                                InteractivePropertyCard(
                                                    label = "DUE DATE",
                                                    onClick = { showDatePicker = true }
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = OpenWindDateUtils.formatIsoToDisplay(record?.dueDate),
                                                            color = colors.textPrimary,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Default.CalendarMonth,
                                                            contentDescription = "Change Date",
                                                            tint = Color(0xFF8B5CF6),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            // Assignee Box (Clickable Dropdown)
                                            Box(modifier = Modifier.weight(1f)) {
                                                val assignedUser = users.firstOrNull { it.userId == record?.assignedTo }
                                                val assignedName = record?.assignedToName
                                                    ?: assignedUser?.displayLabel
                                                    ?: if (!record?.assignedTo.isNullOrBlank()) record?.assignedTo!!.take(8) else "Unassigned"

                                                InteractivePropertyCard(
                                                    label = "ASSIGNED TO",
                                                    onClick = { showAssigneeMenu = true }
                                                ) {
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
                                                                    .size(24.dp)
                                                                    .background(Color(0xFF8B5CF6), CircleShape),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(assignedName.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = assignedName,
                                                                color = colors.textPrimary,
                                                                fontSize = 13.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Icon(Icons.Default.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                                    }
                                                }

                                                DropdownMenu(
                                                    expanded = showAssigneeMenu,
                                                    onDismissRequest = { showAssigneeMenu = false },
                                                    modifier = Modifier
                                                        .background(colors.surface)
                                                        .width(260.dp)
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Unassigned", color = colors.textSecondary) },
                                                        onClick = {
                                                            showAssigneeMenu = false
                                                            record = record?.copy(assignedTo = null, assignedToName = null)
                                                            coroutineScope.launch {
                                                                repository.updateTicket(currentRecordId, UpdateTicketInput(assignedTo = ""))
                                                                onRecordUpdated()
                                                            }
                                                        }
                                                    )
                                                    users.forEach { u ->
                                                        DropdownMenuItem(
                                                            text = { Text(u.displayLabel, color = colors.textPrimary) },
                                                            onClick = {
                                                                showAssigneeMenu = false
                                                                record = record?.copy(assignedTo = u.userId, assignedToName = u.displayLabel)
                                                                coroutineScope.launch {
                                                                    repository.updateTicket(currentRecordId, UpdateTicketInput(assignedTo = u.userId))
                                                                    onRecordUpdated()
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            // Created Date Box
                                            Box(modifier = Modifier.weight(1f)) {
                                                InteractivePropertyCard(
                                                    label = "CREATED",
                                                    onClick = {}
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = OpenWindDateUtils.formatIsoToDisplay(record?.createdAt),
                                                            color = colors.textPrimary,
                                                            fontSize = 13.sp
                                                        )
                                                        Icon(Icons.Default.AccessTime, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Additional Record Fields
                                if (record?.fields?.isNotEmpty() == true) {
                                    item {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = colors.surface),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "DYNAMIC FIELDS",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textSecondary,
                                                        letterSpacing = 1.sp
                                                    )
                                                    Text(
                                                        text = "Edit",
                                                        fontSize = 12.sp,
                                                        color = Color(0xFF8B5CF6),
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.clickable { showEditTicketDialog = true }
                                                    )
                                                }
                                                HorizontalDivider(color = colors.border.copy(alpha = 0.5f))

                                                record!!.fields.forEach { (key, value) ->
                                                    if (key != "title" && key != "description" && value != null && value.toString().isNotBlank()) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = key.replaceFirstChar { it.uppercase() },
                                                                color = colors.textSecondary,
                                                                fontSize = 13.sp
                                                            )
                                                            Text(
                                                                text = value.toString(),
                                                                color = colors.textPrimary,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Quick Sub-tickets Preview Card
                                item {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedTab = TicketDetailTab.SUBTASKS },
                                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.AccountTree, contentDescription = null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(20.dp))
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text("Sub-Tickets", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.textPrimary)
                                                    Text("${childTickets.size} child tasks", fontSize = 12.sp, color = colors.textSecondary)
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("View All", fontSize = 13.sp, color = Color(0xFF8B5CF6), fontWeight = FontWeight.Bold)
                                                Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF8B5CF6))
                                            }
                                        }
                                    }
                                }

                                item {
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }
                        }

                        TicketDetailTab.SUBTASKS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Sub-tickets Header with "+ Add Sub-Ticket" Button
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Sub-Tickets",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${childTickets.size} child tasks associated",
                                            fontSize = 12.sp,
                                            color = colors.textSecondary
                                        )
                                    }

                                    Button(
                                        onClick = { showCreateSubTicketDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Sub-Ticket", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (isChildrenLoading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = Color(0xFF8B5CF6))
                                    }
                                } else if (childTickets.isEmpty()) {
                                    // Empty State
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.PlaylistAddCheck,
                                                contentDescription = null,
                                                tint = colors.textSecondary.copy(alpha = 0.5f),
                                                modifier = Modifier.size(56.dp)
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "No sub-tickets yet",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = colors.textPrimary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Break down this ticket into smaller sub-tasks.",
                                                fontSize = 13.sp,
                                                color = colors.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(16.dp))
                                            OutlinedButton(
                                                onClick = { showCreateSubTicketDialog = true },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Add First Sub-Ticket")
                                            }
                                        }
                                    }
                                } else {
                                    // Child Tickets List
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(childTickets) { child ->
                                            SubTicketCard(
                                                subTicket = child,
                                                users = users,
                                                onClick = { inspectingSubTicket = child }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        TicketDetailTab.COMMENTS -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.AutoMirrored.Filled.Comment, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Activity Timeline (${comments.size})",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary
                                            )
                                        }
                                        IconButton(onClick = { loadAllData(forceRefresh = true) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                if (comments.isEmpty()) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("No comments or events yet. Post a comment below.", color = colors.textSecondary, fontSize = 13.sp)
                                        }
                                    }
                                } else {
                                    items(comments) { comment ->
                                        CommentItemCard(comment = comment)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketDetailTabRow(
    selectedTab: TicketDetailTab,
    subTasksCount: Int,
    commentsCount: Int,
    onTabSelected: (TicketDetailTab) -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            TicketDetailTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val badgeCount = when (tab) {
                    TicketDetailTab.SUBTASKS -> subTasksCount
                    TicketDetailTab.COMMENTS -> commentsCount
                    else -> null
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) Color(0xFF8B5CF6).copy(alpha = 0.15f) else Color.Transparent)
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tab.title,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color(0xFF8B5CF6) else colors.textSecondary
                        )
                        if (badgeCount != null && badgeCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(if (isSelected) Color(0xFF8B5CF6) else colors.border, CircleShape)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$badgeCount",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractivePropertyCard(
    modifier: Modifier = Modifier,
    label: String,
    labelColor: Color? = null,
    borderColor: Color? = null,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor ?: colors.border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = labelColor ?: colors.textSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SubTicketCard(
    subTicket: EntityRecordItem,
    users: List<TenantUser>,
    onClick: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    val sev = (subTicket.severity ?: "medium").lowercase()
    val sevColor = when (sev) {
        "critical" -> Color(0xFFEF4444)
        "high" -> Color(0xFFF97316)
        "low" -> Color(0xFF10B981)
        else -> Color(0xFFF59E0B)
    }

    val assigneeUser = users.firstOrNull { it.userId == subTicket.assignedTo }
    val assigneeName = subTicket.assignedToName
        ?: assigneeUser?.displayLabel
        ?: if (!subTicket.assignedTo.isNullOrBlank()) subTicket.assignedTo!!.take(8) else "Unassigned"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subTicket.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subTicket.displayId,
                        fontSize = 11.sp,
                        color = colors.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .background(sevColor.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = sev.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = sevColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(Color(0xFF8B5CF6).copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = (subTicket.currentState ?: "Draft").replaceFirstChar { it.uppercase() },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8B5CF6)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color(0xFF8B5CF6), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(assigneeName.take(1).uppercase(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(assigneeName, fontSize = 12.sp, color = colors.textPrimary)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = OpenWindDateUtils.formatIsoToDisplay(subTicket.dueDate),
                        fontSize = 11.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentItemCard(comment: TicketComment) {
    val colors = LocalAnalyticsColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFF8B5CF6), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(comment.actorName.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(comment.actorName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.textPrimary)
                }
                Text(OpenWindDateUtils.formatIsoToDisplay(comment.createdAt), fontSize = 11.sp, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(comment.text, fontSize = 13.sp, color = colors.textPrimary, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun CreateSubTicketDialog(
    parentId: String,
    entityTypeId: String,
    users: List<TenantUser>,
    onDismiss: () -> Unit,
    onCreated: (CreateChildTicketInput) -> Unit
) {
    val colors = LocalAnalyticsColors.current
    var title by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("Sub-task created via OpenWind Mobile") }
    var selectedSeverity by remember { mutableStateOf("medium") }
    var selectedUser by remember { mutableStateOf<TenantUser?>(null) }
    var isUserDropdownOpen by remember { mutableStateOf(false) }

    val defaultMillis = remember { System.currentTimeMillis() + 7L * 24 * 3600 * 1000 }
    var dueDateMillis by remember { mutableStateOf(defaultMillis) }
    var dueDateIso by remember { mutableStateOf(OpenWindDateUtils.formatMillisToIso(defaultMillis)) }
    var dueDateDisplay by remember { mutableStateOf(OpenWindDateUtils.formatMillisToDisplay(defaultMillis)) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        OpenWindDatePickerDialog(
            initialDateMillis = dueDateMillis,
            onDateSelected = { millis, isoString, displayString ->
                dueDateMillis = millis
                dueDateIso = isoString
                dueDateDisplay = displayString
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Add Sub-Ticket", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = colors.textPrimary)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sub-ticket Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Sub-ticket Title *") },
                    placeholder = { Text("e.g. Gather receipts, Review code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Interactive Due Date with Calendar Picker
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Due Date *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarMonth, null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(dueDateDisplay, fontSize = 13.sp, color = colors.textPrimary)
                            }
                            Text("Pick Date", fontSize = 12.sp, color = Color(0xFF8B5CF6), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Severity Selection
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Severity", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("low", "medium", "high", "critical").forEach { sev ->
                            val isSel = selectedSeverity == sev
                            val sColor = when (sev) {
                                "critical" -> Color(0xFFEF4444)
                                "high" -> Color(0xFFF97316)
                                "low" -> Color(0xFF10B981)
                                else -> Color(0xFFF59E0B)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) sColor.copy(alpha = 0.2f) else colors.surface)
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) sColor else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { selectedSeverity = sev }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(sev.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isSel) sColor else colors.textSecondary)
                            }
                        }
                    }
                }

                // Assignee
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Assignee", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedUser?.displayLabel ?: "Unassigned",
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = {
                                IconButton(onClick = { isUserDropdownOpen = !isUserDropdownOpen }) {
                                    Icon(Icons.Default.KeyboardArrowDown, null)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isUserDropdownOpen = true },
                            shape = RoundedCornerShape(12.dp)
                        )
                        DropdownMenu(
                            expanded = isUserDropdownOpen,
                            onDismissRequest = { isUserDropdownOpen = false },
                            modifier = Modifier.background(colors.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Unassigned") },
                                onClick = {
                                    selectedUser = null
                                    isUserDropdownOpen = false
                                }
                            )
                            users.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u.displayLabel) },
                                    onClick = {
                                        selectedUser = u
                                        isUserDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Remark
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    label = { Text("Initial Remark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) return@Button
                    val input = CreateChildTicketInput(
                        parentId = parentId,
                        entityTypeId = entityTypeId,
                        title = title.trim(),
                        dueDate = dueDateIso,
                        remark = remark.trim(),
                        assignedTo = selectedUser?.userId,
                        severity = selectedSeverity
                    )
                    onCreated(input)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
            ) {
                Text("Create Sub-Ticket", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun EditTicketDialog(
    record: EntityRecordItem,
    users: List<TenantUser>,
    onDismiss: () -> Unit,
    onSave: (UpdateTicketInput) -> Unit
) {
    val colors = LocalAnalyticsColors.current
    var editTitle by remember { mutableStateOf(record.title) }
    var editDescription by remember { mutableStateOf(record.description ?: "") }
    var editSeverity by remember { mutableStateOf(record.severity ?: "medium") }
    var selectedUser by remember { mutableStateOf(users.firstOrNull { it.userId == record.assignedTo }) }
    var isUserDropdownOpen by remember { mutableStateOf(false) }

    var dueDateIso by remember { mutableStateOf(record.dueDate ?: OpenWindDateUtils.formatMillisToIso(System.currentTimeMillis() + 7L * 24 * 3600 * 1000)) }
    var dueDateDisplay by remember { mutableStateOf(OpenWindDateUtils.formatIsoToDisplay(record.dueDate)) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        OpenWindDatePickerDialog(
            initialDateMillis = System.currentTimeMillis() + 7L * 24 * 3600 * 1000,
            onDateSelected = { _, iso, disp ->
                dueDateIso = iso
                dueDateDisplay = disp
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Ticket", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = colors.textPrimary)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = editDescription,
                    onValueChange = { editDescription = it },
                    label = { Text("Description") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp),
                    shape = RoundedCornerShape(12.dp)
                )

                // Interactive Due Date with Calendar Picker
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Due Date", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarMonth, null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(dueDateDisplay, fontSize = 13.sp, color = colors.textPrimary)
                            }
                            Text("Change", fontSize = 12.sp, color = Color(0xFF8B5CF6), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Severity
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Severity", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("low", "medium", "high", "critical").forEach { sev ->
                            val isSel = editSeverity.equals(sev, ignoreCase = true)
                            val sColor = when (sev) {
                                "critical" -> Color(0xFFEF4444)
                                "high" -> Color(0xFFF97316)
                                "low" -> Color(0xFF10B981)
                                else -> Color(0xFFF59E0B)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) sColor.copy(alpha = 0.2f) else colors.surface)
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) sColor else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { editSeverity = sev }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(sev.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isSel) sColor else colors.textSecondary)
                            }
                        }
                    }
                }

                // Assignee
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Assignee", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedUser?.displayLabel ?: "Unassigned",
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = {
                                IconButton(onClick = { isUserDropdownOpen = !isUserDropdownOpen }) {
                                    Icon(Icons.Default.KeyboardArrowDown, null)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isUserDropdownOpen = true },
                            shape = RoundedCornerShape(12.dp)
                        )
                        DropdownMenu(
                            expanded = isUserDropdownOpen,
                            onDismissRequest = { isUserDropdownOpen = false },
                            modifier = Modifier.background(colors.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Unassigned") },
                                onClick = {
                                    selectedUser = null
                                    isUserDropdownOpen = false
                                }
                            )
                            users.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u.displayLabel) },
                                    onClick = {
                                        selectedUser = u
                                        isUserDropdownOpen = false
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
                onClick = {
                    if (editTitle.isBlank()) return@Button
                    val input = UpdateTicketInput(
                        title = editTitle.trim(),
                        description = editDescription.trim(),
                        severity = editSeverity,
                        dueDate = dueDateIso,
                        assignedTo = selectedUser?.userId ?: ""
                    )
                    onSave(input)
                },
                enabled = editTitle.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SubTicketDetailDialog(
    subTicket: EntityRecordItem,
    users: List<TenantUser>,
    onDismiss: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    val assigneeUser = users.firstOrNull { it.userId == subTicket.assignedTo }
    val assigneeName = subTicket.assignedToName
        ?: assigneeUser?.displayLabel
        ?: if (!subTicket.assignedTo.isNullOrBlank()) subTicket.assignedTo!!.take(8) else "Unassigned"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TaskAlt, contentDescription = null, tint = Color(0xFF8B5CF6))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sub-Ticket Details", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = subTicket.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = subTicket.displayId,
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                HorizontalDivider(color = colors.border)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("State:", color = colors.textSecondary, fontSize = 13.sp)
                    Text(
                        text = (subTicket.currentState ?: "Draft").replaceFirstChar { it.uppercase() },
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF8B5CF6),
                        fontSize = 13.sp
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Severity:", color = colors.textSecondary, fontSize = 13.sp)
                    Text(
                        text = (subTicket.severity ?: "medium").uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Assignee:", color = colors.textSecondary, fontSize = 13.sp)
                    Text(text = assigneeName, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Due Date:", color = colors.textSecondary, fontSize = 13.sp)
                    Text(
                        text = OpenWindDateUtils.formatIsoToDisplay(subTicket.dueDate),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }

                subTicket.description?.let { desc ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Description:", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(desc, color = colors.textPrimary, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))) {
                Text("Close")
            }
        }
    )
}
