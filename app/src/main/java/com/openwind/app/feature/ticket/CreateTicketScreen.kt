package com.openwind.app.feature.ticket

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openwind.app.core.record.model.*
import com.openwind.app.core.record.repository.RecordRepository
import com.openwind.app.core.theme.*
import com.openwind.app.core.ui.OpenWindDatePickerDialog
import com.openwind.app.core.ui.OpenWindDateUtils
import kotlinx.coroutines.launch

@Composable
fun CreateTicketScreen(
    isDarkTheme: Boolean,
    onClose: () -> Unit,
    workflowId: String? = null,
    workflowName: String? = null,
    entityTypeId: String? = null,
    onTicketCreated: (EntityRecordItem) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { RecordRepository.getInstance(context) }
    val colors = if (isDarkTheme) darkColors else lightColors

    // Form states
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var selectedSeverity by remember { mutableStateOf("medium") }
    var selectedUser by remember { mutableStateOf<TenantUser?>(null) }

    // Date picker states: default to +7 days
    val defaultMillis = remember { System.currentTimeMillis() + 7L * 24 * 3600 * 1000 }
    var dueDateMillis by remember { mutableStateOf(defaultMillis) }
    var dueDateIso by remember { mutableStateOf(OpenWindDateUtils.formatMillisToIso(defaultMillis)) }
    var dueDateDisplay by remember { mutableStateOf(OpenWindDateUtils.formatMillisToDisplay(defaultMillis)) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Dropdown states
    var isUserDropdownOpen by remember { mutableStateOf(false) }

    // Operation states
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Users list
    val users by repository.users.collectAsState()

    LaunchedEffect(Unit) {
        if (users.isEmpty()) {
            repository.getUsers(forceRefresh = false)
        }
    }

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

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Scaffold(
            containerColor = colors.background,
            topBar = {
                CreateTicketHeader(
                    workflowTitle = workflowName ?: "Record",
                    onClose = onClose
                )
            },
            bottomBar = {
                CreateTicketBottomBar(
                    isSubmitting = isSubmitting,
                    onCancel = onClose,
                    onCreate = {
                        if (title.isBlank()) {
                            errorMessage = "Please enter a ticket title"
                            return@CreateTicketBottomBar
                        }

                        isSubmitting = true
                        errorMessage = null

                        coroutineScope.launch {
                            val resolvedEntityTypeId = entityTypeId ?: ""
                            val finalDueDate = if (dueDateIso.isNotBlank()) {
                                dueDateIso
                            } else {
                                OpenWindDateUtils.formatMillisToIso(System.currentTimeMillis() + 7L * 24 * 3600 * 1000)
                            }

                            val fieldsMap = mutableMapOf<String, Any?>("title" to title.trim())
                            if (description.isNotBlank()) fieldsMap["description"] = description.trim()
                            if (amount.isNotBlank()) fieldsMap["amount"] = amount.trim()
                            if (category.isNotBlank()) fieldsMap["category"] = category.trim()

                            val input = CreateTicketInput(
                                entityTypeId = resolvedEntityTypeId,
                                workflowId = workflowId,
                                title = title.trim(),
                                dueDate = finalDueDate,
                                remark = if (remark.isNotBlank()) remark.trim() else "Created via OpenWind Mobile App",
                                assignedTo = selectedUser?.userId,
                                severity = selectedSeverity.lowercase(),
                                fields = fieldsMap
                            )

                            when (val result = repository.createTicket(input)) {
                                is RecordResult.Success -> {
                                    isSubmitting = false
                                    Toast.makeText(context, "Ticket created successfully", Toast.LENGTH_SHORT).show()
                                    onTicketCreated(result.data)
                                    onClose()
                                }
                                is RecordResult.Unauthorized -> {
                                    isSubmitting = false
                                    errorMessage = "Session expired. Please sign in again."
                                }
                                is RecordResult.Error -> {
                                    isSubmitting = false
                                    errorMessage = result.message
                                }
                            }
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Title section
                    Column {
                        Text(
                            text = "Create New Ticket",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF8B5CF6), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "In '${workflowName ?: "Default Workflow"}'",
                                fontSize = 13.sp,
                                color = colors.textSecondary
                            )
                        }
                    }

                    errorMessage?.let { error ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.1f)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = error,
                                    color = Color(0xFFEF4444),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // Ticket Card Details
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Title Field (Required)
                            FormField(label = "Ticket Title", isRequired = true) {
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    placeholder = { Text("e.g. Server Maintenance, Expense Claim", color = colors.textSecondary, fontSize = 14.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = outlinedTextFieldColors()
                                )
                            }

                            // Description Field
                            FormField(label = "Description") {
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    placeholder = { Text("Add business justification, context, or notes...", color = colors.textSecondary, fontSize = 14.sp) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = outlinedTextFieldColors()
                                )
                            }

                            // Severity Chips Selector
                            FormField(label = "Severity", isRequired = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("low", "medium", "high", "critical").forEach { sev ->
                                        val isSelected = selectedSeverity.equals(sev, ignoreCase = true)
                                        val sevColor = when (sev) {
                                            "critical" -> Color(0xFFEF4444)
                                            "high" -> Color(0xFFF97316)
                                            "low" -> Color(0xFF10B981)
                                            else -> Color(0xFFF59E0B)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) sevColor.copy(alpha = 0.2f) else colors.background)
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) sevColor else colors.border,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedSeverity = sev }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .background(sevColor, CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = sev.replaceFirstChar { it.uppercase() },
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) sevColor else colors.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Due Date Field with Interactive Calendar Picker & Presets
                            FormField(label = "Due Date", isRequired = true) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Clickable date picker box
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.background)
                                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                            .clickable { showDatePicker = true }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarMonth,
                                                    contentDescription = "Pick Due Date",
                                                    tint = Color(0xFF8B5CF6),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = dueDateDisplay.ifBlank { "Select due date..." },
                                                    color = colors.textPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            Text(
                                                text = "Change",
                                                color = Color(0xFF8B5CF6),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Quick date preset chips
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OpenWindDateUtils.getPresetDueDates().forEach { (label, millis) ->
                                            val isPresetActive = OpenWindDateUtils.formatMillisToDisplay(millis) == dueDateDisplay
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isPresetActive) Color(0xFF8B5CF6).copy(alpha = 0.15f) else colors.background)
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isPresetActive) Color(0xFF8B5CF6) else colors.border,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        dueDateMillis = millis
                                                        dueDateIso = OpenWindDateUtils.formatMillisToIso(millis)
                                                        dueDateDisplay = OpenWindDateUtils.formatMillisToDisplay(millis)
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isPresetActive) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isPresetActive) Color(0xFF8B5CF6) else colors.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Assigned To Field
                            FormField(label = "Assignee") {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = selectedUser?.displayLabel ?: "Unassigned (Tap to select user...)",
                                        onValueChange = {},
                                        readOnly = true,
                                        trailingIcon = {
                                            IconButton(onClick = { isUserDropdownOpen = !isUserDropdownOpen }) {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = colors.textSecondary)
                                            }
                                        },
                                        leadingIcon = {
                                            if (selectedUser != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .background(Color(0xFF8B5CF6), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(selectedUser!!.avatarInitial, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            } else {
                                                Icon(Icons.Default.PersonOutline, contentDescription = null, tint = colors.textSecondary)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { isUserDropdownOpen = true },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = outlinedTextFieldColors()
                                    )

                                    DropdownMenu(
                                        expanded = isUserDropdownOpen,
                                        onDismissRequest = { isUserDropdownOpen = false },
                                        modifier = Modifier
                                            .background(colors.surface)
                                            .width(280.dp)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Unassigned", color = colors.textSecondary) },
                                            onClick = {
                                                selectedUser = null
                                                isUserDropdownOpen = false
                                            }
                                        )
                                        users.forEach { user ->
                                            DropdownMenuItem(
                                                text = {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(26.dp)
                                                                .background(Color(0xFF8B5CF6), CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(user.avatarInitial, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Column {
                                                            Text(user.displayLabel, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                            user.email?.let {
                                                                Text(it, color = colors.textSecondary, fontSize = 11.sp)
                                                            }
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    selectedUser = user
                                                    isUserDropdownOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Optional Category & Amount section
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "ADDITIONAL INFORMATION",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary,
                                letterSpacing = 1.sp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Amount
                                Box(modifier = Modifier.weight(1f)) {
                                    FormField(label = "Amount") {
                                        OutlinedTextField(
                                            value = amount,
                                            onValueChange = { amount = it },
                                            placeholder = { Text("0.00", color = colors.textSecondary) },
                                            leadingIcon = {
                                                Text("$", color = colors.textSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
                                            },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = outlinedTextFieldColors()
                                        )
                                    }
                                }

                                // Category
                                Box(modifier = Modifier.weight(1f)) {
                                    FormField(label = "Category") {
                                        OutlinedTextField(
                                            value = category,
                                            onValueChange = { category = it },
                                            placeholder = { Text("e.g. Travel, IT", color = colors.textSecondary) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = outlinedTextFieldColors()
                                        )
                                    }
                                }
                            }

                            // Initial Remark
                            FormField(label = "Initial Remark / Notes") {
                                OutlinedTextField(
                                    value = remark,
                                    onValueChange = { remark = it },
                                    placeholder = { Text("Notes added on creation...", color = colors.textSecondary) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = outlinedTextFieldColors()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    isRequired: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            if (isRequired) {
                Text(
                    text = " *",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFEF4444)
                )
            }
        }
        content()
    }
}

@Composable
private fun outlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = LocalAnalyticsColors.current.border,
    focusedBorderColor = Color(0xFF8B5CF6),
    unfocusedContainerColor = LocalAnalyticsColors.current.background,
    focusedContainerColor = LocalAnalyticsColors.current.background,
    focusedTextColor = LocalAnalyticsColors.current.textPrimary,
    unfocusedTextColor = LocalAnalyticsColors.current.textPrimary
)

@Composable
private fun CreateTicketHeader(workflowTitle: String, onClose: () -> Unit) {
    val colors = LocalAnalyticsColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { onClose() }
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.textSecondary, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cancel", color = colors.textSecondary, fontSize = 14.sp)
            }

            Box(
                modifier = Modifier
                    .background(Color(0xFF8B5CF6).copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = workflowTitle,
                    color = Color(0xFF8B5CF6),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        HorizontalDivider(color = colors.border)
    }
}

@Composable
private fun CreateTicketBottomBar(
    isSubmitting: Boolean,
    onCancel: () -> Unit,
    onCreate: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Column {
        HorizontalDivider(color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !isSubmitting,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary)
            ) {
                Text("Cancel", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onCreate,
                enabled = !isSubmitting,
                modifier = Modifier
                    .weight(1.5f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Ticket", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
