package com.openwind.app.feature.record

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openwind.app.core.di.RecordDiContainer
import com.openwind.app.core.record.model.WorkflowRecordItem
import com.openwind.app.core.record.model.WorkflowRecordState
import com.openwind.app.core.theme.*

/**
 * Gradient pairs matching OpenWind Web Portal CARD_GRADIENTS.
 */
private val GRADIENT_PALETTES = listOf(
    listOf(Color(0xFF8B5CF6), Color(0xFF6366F1)), // Violet - Indigo
    listOf(Color(0xFFF43F5E), Color(0xFFD946EF)), // Rose - Fuchsia
    listOf(Color(0xFF0EA5E9), Color(0xFF3B82F6)), // Sky - Blue
    listOf(Color(0xFF10B981), Color(0xFF059669)), // Emerald - Teal
    listOf(Color(0xFFEF4444), Color(0xFFF59E0B)), // Red - Amber
    listOf(Color(0xFF8B5CF6), Color(0xFFC084FC)), // Purple - Orchid
    listOf(Color(0xFFF59E0B), Color(0xFFEC4899))  // Amber - Pink
)

@Composable
fun RecordsScreen(
    isDarkTheme: Boolean,
    onWorkflowClick: () -> Unit = {}
) {
    RecordsScreen(
        isDarkTheme = isDarkTheme,
        viewModel = null,
        onWorkflowSelect = { onWorkflowClick() }
    )
}

@Composable
fun RecordsScreen(
    isDarkTheme: Boolean,
    viewModel: RecordsViewModel? = null,
    onWorkflowSelect: (WorkflowRecordItem) -> Unit = {}
) {
    val context = LocalContext.current
    val actualViewModel: RecordsViewModel = viewModel ?: viewModel(
        factory = RecordDiContainer.provideViewModelFactory(context)
    )

    val uiState by actualViewModel.uiState.collectAsState()
    val colors = if (isDarkTheme) darkColors else lightColors

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Fixed Header Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    RecordsHeaderSection(
                        totalWorkflows = uiState.totalWorkflowsCount,
                        isLoading = uiState.isLoading || uiState.isRefreshing,
                        onRefreshClick = { actualViewModel.refresh() }
                    )

                    RecordsSearchSection(
                        query = uiState.searchQuery,
                        onQueryChange = { actualViewModel.onSearchQueryChanged(it) }
                    )

                    FilterChipsSection(
                        availableFilters = uiState.availableFilters,
                        selectedFilter = uiState.selectedFilter,
                        filterCounts = uiState.filterCounts,
                        onFilterSelect = { actualViewModel.onFilterSelected(it) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Error Banner with Retry
                AnimatedVisibility(
                    visible = uiState.errorMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    uiState.errorMessage?.let { error ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFFEF4444).copy(alpha = 0.1f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Error",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = error,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp
                                    )
                                }
                                TextButton(
                                    onClick = { actualViewModel.refresh() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF6366F1))
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                // Main Content: Loading, Empty, or List
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        uiState.isLoading && uiState.displayedWorkflows.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        color = Color(0xFF8B5CF6),
                                        modifier = Modifier.size(40.dp),
                                        strokeWidth = 3.dp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Loading records…",
                                        fontSize = 14.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                        uiState.displayedWorkflows.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = "No workflows",
                                        tint = colors.textSecondary.copy(alpha = 0.5f),
                                        modifier = Modifier.size(56.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (uiState.searchQuery.isNotBlank()) "No workflows matching \"${uiState.searchQuery}\"" else "No record workflows found",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Try adjusting your search query or filter chip",
                                        fontSize = 13.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(
                                    items = uiState.displayedWorkflows,
                                    key = { it.id.ifBlank { it.name } }
                                ) { workflow ->
                                    RecordWorkflowCard(
                                        workflow = workflow,
                                        onClick = { onWorkflowSelect(workflow) }
                                    )
                                }
                                item {
                                    Spacer(modifier = Modifier.height(80.dp)) // Bottom padding for nav bar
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
private fun RecordsHeaderSection(
    totalWorkflows: Int,
    isLoading: Boolean,
    onRefreshClick: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Records",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .background(Color(0xFFE0E7FF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$totalWorkflows workflows",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF6366F1)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Browse and manage workflow record types",
                fontSize = 14.sp,
                color = colors.textSecondary
            )
        }

        IconButton(
            onClick = onRefreshClick,
            enabled = !isLoading,
            modifier = Modifier
                .size(40.dp)
                .background(colors.surface, RoundedCornerShape(12.dp))
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF8B5CF6)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun RecordsSearchSection(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search workflows by name...", color = colors.textSecondary, fontSize = 14.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = colors.border,
                focusedBorderColor = colors.primary,
                unfocusedContainerColor = colors.surface,
                focusedContainerColor = colors.surface,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            )
        )

        Box(
            modifier = Modifier
                .size(50.dp)
                .background(colors.surface, RoundedCornerShape(12.dp))
                .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = "Filter",
                tint = colors.textSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun FilterChipsSection(
    availableFilters: List<Pair<String, String>>,
    selectedFilter: String,
    filterCounts: Map<String, Int>,
    onFilterSelect: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(availableFilters) { (label, filterId) ->
            val isSelected = selectedFilter.equals(filterId, ignoreCase = true) ||
                    selectedFilter.equals(label, ignoreCase = true)
            val count = filterCounts[filterId.lowercase()]
            val displayLabel = if (count != null && count > 0) "$label ($count)" else label

            val bgColor = if (isSelected) Color(0xFF8B5CF6) else LocalAnalyticsColors.current.surface
            val textColor = if (isSelected) Color.White else LocalAnalyticsColors.current.textSecondary
            val borderColor = if (isSelected) Color.Transparent else LocalAnalyticsColors.current.border

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgColor, RoundedCornerShape(20.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                    .clickable { onFilterSelect(filterId) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = displayLabel,
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordWorkflowCard(
    workflow: WorkflowRecordItem,
    onClick: () -> Unit
) {
    val colors = LocalAnalyticsColors.current
    val palette = GRADIENT_PALETTES[workflow.gradientIndex % GRADIENT_PALETTES.size]
    val icon = resolveWorkflowIcon(workflow.iconKey)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        // Top Gradient Section
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(palette))
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = workflow.badgeText,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = workflow.name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = workflow.statsText,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }
        }

        // Bottom Content Section: Workflow States & View Records Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            if (workflow.states.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workflow.states.forEach { state ->
                        StateChip(state = state)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Text(
                    text = "View Records",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StateChip(state: WorkflowRecordState) {
    val colors = LocalAnalyticsColors.current
    val dotColor = state.resolvedColor()

    Row(
        modifier = Modifier
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .background(colors.surface, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dotColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = state.label,
            fontSize = 11.sp,
            color = colors.textSecondary,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun resolveWorkflowIcon(iconKey: String): ImageVector {
    return when (iconKey) {
        "money" -> Icons.Default.MoneyOff
        "support" -> Icons.Default.ConfirmationNumber
        "assignment" -> Icons.AutoMirrored.Filled.Assignment
        "shipping" -> Icons.Default.LocalShipping
        "sales" -> Icons.Default.Description
        else -> Icons.Default.Folder
    }
}
