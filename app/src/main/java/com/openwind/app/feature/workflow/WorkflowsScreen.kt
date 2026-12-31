package com.openwind.app.feature.workflow

import com.openwind.app.core.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


@Composable
fun WorkflowsScreen(isDarkTheme: Boolean, onWorkflowClick: () -> Unit = {}) {
    val colors = if (isDarkTheme) darkColors else lightColors

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Surface(
            modifier = Modifier.fillMaxSize(), color = colors.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, top = 0.dp)
            ) {
                HeaderSection()
                Spacer(modifier = Modifier.height(16.dp))
                StatsSection()
                Spacer(modifier = Modifier.height(16.dp))
                SearchSection()
                Spacer(modifier = Modifier.height(16.dp))
                
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(getMockWorkflows()) { workflow ->
                        WorkflowCard(workflow, onWorkflowClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderSection() {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "MONDAY, 21 SEPTEMBER 2026",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Welcome back",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipItem(
                text = "5 active",
                textColor = colors.accentGreen,
                bgColor = colors.accentGreen.copy(alpha = 0.1f),
                borderColor = colors.accentGreen.copy(alpha = 0.3f)
            )
            ChipItem(
                text = "5 total",
                textColor = colors.textSecondary,
                bgColor = colors.border.copy(alpha = 0.3f),
                borderColor = colors.border
            )
        }
    }
}

@Composable
private fun StatsSection() {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        StatItem("5", "WORKFLOWS")
        Divider(
            color = colors.border,
            modifier = Modifier
                .height(40.dp)
                .width(1.dp)
        )
        StatItem("13", "STEPS")
        Divider(
            color = colors.border,
            modifier = Modifier
                .height(40.dp)
                .width(1.dp)
        )
        StatItem("10", "ACTIONS")
        Divider(
            color = colors.border,
            modifier = Modifier
                .height(40.dp)
                .width(1.dp)
        )
        StatItem("305", "RECORDS")
    }
}

@Composable
private fun StatItem(value: String, label: String) {
    val colors = LocalAnalyticsColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun SearchSection() {
    val colors = LocalAnalyticsColors.current
    OutlinedTextField(
        value = "",
        onValueChange = {},
        placeholder = { Text("Search workflows...", color = colors.textSecondary, fontSize = 14.sp) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = colors.border,
            focusedBorderColor = colors.primary,
            unfocusedContainerColor = colors.surface,
            focusedContainerColor = colors.surface
        )
    )
}

data class WorkflowData(
    val title: String,
    val icon: ImageVector,
    val iconBgColor: Color,
    val leftBorderColor: Color,
    val steps: Int,
    val actions: Int,
    val records: Int,
    val date: String,
    val needsSetup: Boolean = false,
    val pipelineNodes: List<Color>
)

fun getMockWorkflows(): List<WorkflowData> {
    return listOf(
        WorkflowData(
            title = "Reimbursement",
            icon = Icons.Default.Description,
            iconBgColor = Color(0xFFE0E7FF), // light indigo
            leftBorderColor = Color(0xFF6366F1), // indigo
            steps = 3,
            actions = 0,
            records = 2,
            date = "Aug 14, 2026",
            needsSetup = true,
            pipelineNodes = listOf(Color(0xFF6366F1), Color(0xFF6366F1), Color(0xFFD946EF))
        ),
        WorkflowData(
            title = "Purchase Approval",
            icon = Icons.Default.ShoppingCart,
            iconBgColor = Color(0xFFCCFBF1), // light teal
            leftBorderColor = Color(0xFF06B6D4), // cyan
            steps = 6,
            actions = 6,
            records = 1,
            date = "Sep 8, 2026",
            pipelineNodes = listOf(Color(0xFF6366F1), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFF0EA5E9), Color(0xFF8B5CF6), Color(0xFFEF4444))
        ),
        WorkflowData(
            title = "Free travel",
            icon = Icons.Default.Description,
            iconBgColor = Color(0xFFF3E8FF), // light purple
            leftBorderColor = Color(0xFF8B5CF6), // purple
            steps = 0,
            actions = 0,
            records = 1,
            date = "Sep 8, 2026",
            pipelineNodes = emptyList()
        ),
        WorkflowData(
            title = "Vaccination for Covid",
            icon = Icons.Default.Description,
            iconBgColor = Color(0xFFFFE4E6), // light rose
            leftBorderColor = Color(0xFFF43F5E), // rose
            steps = 0,
            actions = 0,
            records = 1,
            date = "Sep 8, 2026",
            pipelineNodes = emptyList()
        ),
        WorkflowData(
            title = "Helpdesk",
            icon = Icons.Default.Build,
            iconBgColor = Color(0xFFFEF3C7), // light amber
            leftBorderColor = Color(0xFFF59E0B), // amber
            steps = 4,
            actions = 4,
            records = 300,
            date = "Sep 9, 2026",
            pipelineNodes = listOf(Color(0xFF94A3B8), Color(0xFF0EA5E9), Color(0xFFF59E0B), Color(0xFF10B981))
        )
    )
}

@Composable
private fun WorkflowCard(workflow: WorkflowData, onClick: () -> Unit = {}) {
    val colors = LocalAnalyticsColors.current
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(colors.surface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        // Left color border indicator
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(workflow.leftBorderColor)
        )
        
        Column(
            modifier = Modifier
                .padding(16.dp)
                .weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    // Icon Box
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (colors.isDark) workflow.iconBgColor.copy(alpha = 0.2f) else workflow.iconBgColor,
                                RoundedCornerShape(8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = workflow.icon,
                            contentDescription = null,
                            tint = workflow.leftBorderColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    // Title and Chips
                    Column {
                        Text(
                            text = workflow.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ChipItem(
                                text = "â€¢ Active",
                                textColor = colors.accentGreen,
                                bgColor = colors.accentGreen.copy(alpha = 0.1f),
                                borderColor = colors.accentGreen.copy(alpha = 0.3f)
                            )
                            ChipItem(
                                text = "${workflow.records} record${if(workflow.records != 1) "s" else ""}",
                                textColor = colors.accentBlue,
                                bgColor = colors.accentBlue.copy(alpha = 0.1f),
                                borderColor = colors.accentBlue.copy(alpha = 0.3f)
                            )
                        }
                        if (workflow.needsSetup) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ChipItem(
                                text = "â€¢ Needs setup",
                                textColor = colors.accentOrange,
                                bgColor = colors.accentOrange.copy(alpha = 0.1f),
                                borderColor = colors.accentOrange.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
                
                // Right Stats
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${workflow.steps} steps â€¢ ${workflow.actions} actions",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = workflow.date,
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
            
            // Flow Pipeline
            if (workflow.pipelineNodes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (colors.isDark) Color(0xFF2A2A2A) else Color(0xFFF9FAFB), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Flow Pipeline",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        workflow.pipelineNodes.forEachIndexed { index, nodeColor ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .border(2.dp, nodeColor, CircleShape)
                                    .background(colors.surface, CircleShape)
                            )
                            if (index < workflow.pipelineNodes.size - 1) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(2.dp)
                                        .background(colors.border)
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
private fun ChipItem(text: String, textColor: Color, bgColor: Color, borderColor: Color) {
    Box(
        modifier = Modifier
            .background(bgColor, RoundedCornerShape(4.dp))
            .border(1.dp, borderColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}
