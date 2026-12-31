package com.openwind.app.feature.workflow

import com.openwind.app.core.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WorkflowDetailsScreen(
    isDarkTheme: Boolean,
    onBackClick: () -> Unit,
    onViewRecordsClick: () -> Unit = {}
) {
    val colors = if (isDarkTheme) darkColors else lightColors

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Surface(
            modifier = Modifier.fillMaxSize(), color = colors.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp)
            ) {
                TopNavigationBar(onBackClick, onViewRecordsClick)
                Spacer(modifier = Modifier.height(16.dp))
                
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { HeaderCard() }
                    item { TabsRow() }
                    item { SectionAdmins() }
                    item { SectionDetails() }
                    item { SectionStepColors() }
                    item { SectionSubTaskLimits() }
                    item { SectionThirdParty() }
                    item { SectionWorkflowStatus() }
                    item { SectionDangerZone() }
                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TopNavigationBar(onBackClick: () -> Unit, onViewRecordsClick: () -> Unit) {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.clickable { onBackClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Workflows / ",
                color = colors.textSecondary,
                fontSize = 14.sp
            )
            Text(
                text = "Expense Approval test",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onViewRecordsClick() }
        ) {
            Text(
                text = "View Records",
                color = colors.accentPurple,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = "View Records",
                tint = colors.accentPurple,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun HeaderCard() {
    val colors = LocalAnalyticsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(colors.accentPurple.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardDoubleArrowRight,
                    contentDescription = null,
                    tint = colors.accentPurple
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Expense Approval test",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(colors.accentGreen.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(6.dp).background(colors.accentGreen, CircleShape))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Active", color = colors.accentGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "â€¢", color = colors.textSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Created 6/23/2026", color = colors.textSecondary, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Starting step:", color = colors.textSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .background(colors.background, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(text = "draft", color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatBox(value = "5", label = "STEPS", modifier = Modifier.weight(1f))
            StatBox(value = "5", label = "ACTIONS", modifier = Modifier.weight(1f))
            StatBox(value = "6", label = "COLLECT", modifier = Modifier.weight(1f))
            StatBox(value = "0", label = "DEADLINES", modifier = Modifier.weight(1f), valueColor = colors.accentOrange)
        }
    }
}

@Composable
private fun StatBox(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color? = null) {
    val colors = LocalAnalyticsColors.current
    Column(
        modifier = modifier
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor ?: colors.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = colors.textSecondary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TabsRow() {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TabItem("Settings", isSelected = true, modifier = Modifier.weight(1f))
        TabItem("Canvas", isSelected = false, modifier = Modifier.weight(1f))
        TabItem("Steps", count = "5", isSelected = false, modifier = Modifier.weight(1f))
        TabItem("Actions", count = "5", isSelected = false, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TabItem(title: String, count: String? = null, isSelected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalAnalyticsColors.current
    val borderColor = if (isSelected) colors.accentPurple else colors.border
    val textColor = if (isSelected) colors.accentPurple else colors.textSecondary
    val bgColor = colors.surface

    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(20.dp))
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            if (count != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .background(colors.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = count,
                        color = colors.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionContainer(title: String, content: @Composable () -> Unit) {
    val colors = LocalAnalyticsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

data class AdminUser(val id: String, val initials: String, val name: String, val email: String, val color: Color, val textColor: Color = Color.White)

@Composable
private fun SectionAdmins() {
    val colors = LocalAnalyticsColors.current
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    
    val allUsers = remember {
        listOf(
            AdminUser("1", "AT", "Alice Tester", "testUser1@openwind.local", colors.accentPurple),
            AdminUser("2", "BT", "Bob Tester", "testUser2@openwind.local", colors.border, colors.textPrimary),
            AdminUser("3", "CT", "Carol Tester", "testUser3@openwind.local", colors.border, colors.textPrimary),
            AdminUser("4", "DT", "David Tester", "testUser4@openwind.local", colors.border, colors.textPrimary),
            AdminUser("5", "PU", "Portal User", "owUser@openwind.local", colors.border, colors.textPrimary)
        )
    }
    
    val filteredUsers = allUsers.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.email.contains(searchQuery, ignoreCase = true)
    }

    SectionContainer(title = "WORKFLOW ADMINS") {
        Text(
            text = "Admins have full access over this workflow â€” they can manage steps, actions, and details to collect.",
            fontSize = 13.sp,
            color = colors.textSecondary,
            lineHeight = 18.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        
        Row(
            modifier = Modifier
                .background(colors.background, RoundedCornerShape(20.dp))
                .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                .padding(4.dp)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(24.dp).background(colors.accentPurple, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("AT", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Alice Tester", fontSize = 12.sp, color = colors.textPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.background(colors.border.copy(alpha=0.5f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("Admin", fontSize = 10.sp, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(12.dp), tint = colors.textSecondary)
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background, RoundedCornerShape(8.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clickable { isDropdownExpanded = true },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.background(colors.border.copy(alpha=0.5f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Alice Tester", fontSize = 12.sp, color = colors.textPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(10.dp), tint = colors.textSecondary)
                        }
                    }
                }
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
            
            DropdownMenu(
                expanded = isDropdownExpanded,
                onDismissRequest = { isDropdownExpanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search users...", color = colors.textSecondary, fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .height(50.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = colors.border,
                        focusedBorderColor = colors.accentPurple,
                        unfocusedContainerColor = colors.background,
                        focusedContainerColor = colors.background
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
                
                filteredUsers.forEach { user ->
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(32.dp).background(user.color, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(user.initials, color = user.textColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(user.name, fontSize = 14.sp, color = colors.textPrimary)
                                        Text(user.email, fontSize = 12.sp, color = colors.textSecondary)
                                    }
                                }
                                if (user.name == "Alice Tester") {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = colors.accentPurple, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        onClick = { isDropdownExpanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionDetails() {
    val colors = LocalAnalyticsColors.current
    SectionContainer(title = "WORKFLOW DETAILS") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Text("WORKFLOW ID", fontSize = 10.sp, color = colors.textSecondary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(8.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("4b18cf28-3f22-4bd8-aa6a-65c97b8f4c58", fontSize = 12.sp, color = colors.textSecondary, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = colors.accentPurple, modifier = Modifier.size(16.dp))
                }
            }
            
            DetailRow("Starting Step", {
                Box(modifier = Modifier.background(colors.background, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("draft", fontSize = 12.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                }
            })
            Divider(color = colors.border)
            DetailRow("Final Steps", { Text("Paid, Rejected", fontSize = 12.sp, color = colors.textPrimary) })
            Divider(color = colors.border)
            DetailRow("Steps with Deadlines", { Text("No deadlines set", fontSize = 12.sp, color = colors.textSecondary, fontStyle = FontStyle.Italic) })
            Divider(color = colors.border)
            DetailRow("Status", {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).background(colors.accentGreen, CircleShape))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Active", fontSize = 12.sp, color = colors.accentGreen, fontWeight = FontWeight.Medium)
                }
            })
            Divider(color = colors.border)
            DetailRow("Created", { Text("June 23, 2026", fontSize = 12.sp, color = colors.textPrimary) })
        }
    }
}

@Composable
private fun DetailRow(label: String, content: @Composable () -> Unit) {
    val colors = LocalAnalyticsColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, color = colors.textSecondary)
        content()
    }
}

@Composable
private fun SectionStepColors() {
    val colors = LocalAnalyticsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("STEP COLORS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary, letterSpacing = 0.5.sp)
            Text("5 steps configured", fontSize = 11.sp, color = colors.textSecondary)
        }
        Spacer(modifier = Modifier.height(16.dp))
        
        StepColorRow("Draft", Color(0xFF64728B), "#64728B", "START", true)
        Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
        StepColorRow("Submitted", Color(0xFF6366F1), "#6366F1", null, false)
        Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
        StepColorRow("Approved", Color(0xFF10B981), "#10B981", null, false)
        Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
        StepColorRow("Paid", Color(0xFF3B82F6), "#3B82F6", "END", false)
        Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
        StepColorRow("Rejected", Color(0xFFEF4444), "#EF4444", "END", false)
    }
}

@Composable
private fun StepColorRow(name: String, dotColor: Color, hex: String, tag: String?, isStart: Boolean) {
    val colors = LocalAnalyticsColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(12.dp).background(dotColor, CircleShape))
            Spacer(modifier = Modifier.width(12.dp))
            Text(name, fontSize = 13.sp, color = colors.textPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.background(colors.background, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text(hex, fontSize = 11.sp, color = colors.textSecondary, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
            if (tag != null) {
                Spacer(modifier = Modifier.width(8.dp))
                val tagBg = if (isStart) colors.accentPurple.copy(alpha = 0.1f) else colors.border.copy(alpha = 0.5f)
                val tagText = if (isStart) colors.accentPurple else colors.textSecondary
                Box(modifier = Modifier.background(tagBg, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text(tag, fontSize = 10.sp, color = tagText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NumericInputField(
    value: Int,
    minValue: Int = 0,
    onValueChange: (Int) -> Unit
) {
    val colors = LocalAnalyticsColors.current
    
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { 
            val filtered = it.filter { char -> char.isDigit() }
            if (filtered.isNotEmpty()) {
                val parsed = filtered.toInt()
                if (parsed >= minValue) {
                    onValueChange(parsed)
                }
            } else {
                onValueChange(minValue)
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = colors.textPrimary),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = colors.border,
            focusedBorderColor = colors.accentPurple,
            unfocusedContainerColor = colors.surface,
            focusedContainerColor = colors.surface
        ),
        trailingIcon = {
            Column(
                modifier = Modifier.fillMaxHeight().padding(end = 8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Increase",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onValueChange(value + 1) }
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Decrease",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { if (value > minValue) onValueChange(value - 1) }
                )
            }
        }
    )
}

@Composable
private fun SectionSubTaskLimits() {
    val colors = LocalAnalyticsColors.current
    SectionContainer("SUB-TASK LIMITS") {
        var nestingDepth by remember { mutableStateOf(1) }
        var maxSubTasks by remember { mutableStateOf(10) }

        Text("Control how deeply tickets can be nested and how many sub-tasks a single ticket can have.", fontSize = 13.sp, color = colors.textSecondary, lineHeight = 18.sp)
        Spacer(modifier = Modifier.height(16.dp))
        
        Text("MAX NESTING DEPTH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        NumericInputField(
            value = nestingDepth,
            minValue = 1,
            onValueChange = { nestingDepth = it }
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text("How many levels deep sub-tasks can go (default: 1)", fontSize = 11.sp, color = colors.textSecondary)
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text("MAX SUB-TASKS PER TICKET", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        NumericInputField(
            value = maxSubTasks,
            minValue = 10,
            onValueChange = { maxSubTasks = it }
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text("Maximum number of direct sub-tasks (default: 10)", fontSize = 11.sp, color = colors.textSecondary)
        
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {},
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.border.copy(alpha=0.5f), contentColor = colors.textPrimary)
        ) {
            Text("Save limits", fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SectionThirdParty() {
    val colors = LocalAnalyticsColors.current
    var isChecked by remember { mutableStateOf(false) }

    SectionContainer("THIRD-PARTY API MENTIONS") {
        Text("When a comment posted via the third-party API @mentions someone who has access to this workflow but not the specific ticket, choose what happens.", fontSize = 13.sp, color = colors.textSecondary, lineHeight = 18.sp)
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .clickable { isChecked = !isChecked }
                .padding(vertical = 4.dp)
        ) {
            Checkbox(
                checked = isChecked, 
                onCheckedChange = { isChecked = it },
                modifier = Modifier.size(20.dp).padding(top = 2.dp),
                colors = CheckboxDefaults.colors(uncheckedColor = colors.border)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text("Automatically grant read-only access on mention (off by default â€” otherwise an access request is created for the ticket's creator, assignee, or a workflow admin to approve)", fontSize = 12.sp, color = colors.textSecondary, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun SectionWorkflowStatus() {
    val colors = LocalAnalyticsColors.current
    SectionContainer("WORKFLOW STATUS") {
        Text("This workflow is currently active. Deactivating it will prevent new records from being created.", fontSize = 13.sp, color = colors.textSecondary, lineHeight = 18.sp)
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {},
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.border.copy(alpha=0.5f), contentColor = colors.textPrimary)
        ) {
            Text("Deactivate Workflow", fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SectionDangerZone() {
    val colors = LocalAnalyticsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.accentRed.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
            .border(1.dp, colors.accentRed.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = colors.accentRed, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("DANGER ZONE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.accentRed, letterSpacing = 0.5.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text("Permanently delete this workflow and all its states and transitions. This cannot be undone.", fontSize = 13.sp, color = colors.accentRed.copy(alpha = 0.8f), lineHeight = 18.sp)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = {},
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentRed),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.accentRed.copy(alpha = 0.3f))
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Delete Workflow", fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}
