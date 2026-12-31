package com.openwind.app.feature.analytics

import com.openwind.app.core.theme.*

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AnalyticsScreen(isDarkTheme: Boolean) {
    val colors = if (isDarkTheme) darkColors else lightColors

    CompositionLocalProvider(LocalAnalyticsColors provides colors) {
        Surface(
            modifier = Modifier.fillMaxSize(), color = colors.background
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                item { HeaderSection() }
                item { PlatformOverviewSection() }
                item { WorkflowPerformanceSection() }
                item { RecordsByStateSection() }
                item { SystemSummarySection() }
                item { RecentRecordsSection() }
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Welcome back, Admin",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .border(1.dp, colors.accentGreen, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "PROD",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accentGreen
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notifications",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(colors.accentRed, CircleShape)
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(Color(0xFF1E293B), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("AD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, actionText: String? = null) {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            letterSpacing = 1.sp
        )
        if (actionText != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = actionText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PlatformOverviewSection() {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("PLATFORM OVERVIEW", "Live sync")
        Row(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OverviewCard(
                modifier = Modifier.weight(1f),
                title = "TOTAL\nWORKFLOWS",
                value = "5",
                subtitle = "5 active",
                subtitleColor = colors.accentBlue,
                icon = Icons.Default.Sync,
                iconTint = colors.accentBlue,
                bgColor = if (colors.isDark) colors.surface else Color(0xFFEFF6FF)
            )
            OverviewCard(
                modifier = Modifier.weight(1f),
                title = "TOTAL\nRECORDS",
                value = "55",
                subtitle = "across all",
                subtitleColor = colors.accentPurple,
                icon = Icons.Default.InsertDriveFile,
                iconTint = colors.accentPurple,
                bgColor = if (colors.isDark) colors.surface else Color(0xFFF5F3FF),
                showChart = true
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OverviewCard(
                modifier = Modifier.weight(1f),
                title = "OPEN /\nIN-PROGRESS",
                value = "35",
                subtitle = "20 resolved",
                subtitleColor = colors.accentOrange,
                icon = Icons.Default.Loop,
                iconTint = colors.accentOrange,
                bgColor = if (colors.isDark) colors.surface else Color(0xFFFFFBEB)
            )
            OverviewCard(
                modifier = Modifier.weight(1f),
                title = "INSTALLED\nMODULES",
                value = "2",
                subtitle = "of 8 available",
                subtitleColor = colors.accentGreen,
                icon = Icons.Default.Extension,
                iconTint = colors.accentGreen,
                bgColor = if (colors.isDark) colors.surface else Color(0xFFECFDF5)
            )
        }
    }
}

@Composable
private fun OverviewCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtitle: String,
    subtitleColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    bgColor: Color,
    showChart: Boolean = false
) {
    val colors = LocalAnalyticsColors.current
    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(
                1.dp,
                if (colors.isDark) iconTint.copy(alpha = 0.3f) else Color.Transparent,
                RoundedCornerShape(12.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = title,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    lineHeight = 14.sp
                )
                Box(
                    modifier = Modifier
                        .background(
                            iconTint.copy(alpha = 0.1f), RoundedCornerShape(8.dp)
                        )
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = subtitleColor
                )
                if (showChart) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = subtitleColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowPerformanceSection() {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("WORKFLOW PERFORMANCE", "View all")

        Column(
            modifier = Modifier
                .background(colors.surface, RoundedCornerShape(16.dp))
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            PerformanceItem(
                name = "Reimbursement",
                status = "ACTIVE",
                dotColor = colors.accentBlue,
                tags = listOf("open" to colors.accentBlue, "in progress" to colors.accentBlue),
                total = 2,
                open = 2,
                done = 0,
                percent = 0
            )
            Divider(color = colors.border)
            PerformanceItem(
                name = "Purchase Approval",
                status = "ACTIVE",
                dotColor = colors.accentPurple,
                tags = listOf(
                    "Requested" to colors.accentPurple,
                    "Under Review" to colors.accentOrange,
                    "Approved" to colors.accentGreen,
                    "Ordered" to colors.accentBlue
                ),
                total = 1,
                open = 0,
                done = 1,
                percent = 100
            )
            Divider(color = colors.border)
            PerformanceItem(
                name = "Free travel",
                status = "ACTIVE",
                dotColor = colors.accentGreen,
                tags = listOf("initial" to colors.textSecondary),
                total = 1,
                open = 1,
                done = 0,
                percent = 0
            )
            Divider(color = colors.border)
            PerformanceItem(
                name = "Helpdesk", status = "ACTIVE", dotColor = colors.accentRed, tags = listOf(
                    "Open" to colors.accentBlue,
                    "In Progress" to colors.accentBlue,
                    "Pending" to colors.accentOrange
                ), total = 50, open = 31, done = 19, percent = 38
            )
        }
    }
}

@Composable
private fun PerformanceItem(
    name: String,
    status: String,
    dotColor: Color,
    tags: List<Pair<String, Color>>,
    total: Int,
    open: Int,
    done: Int,
    percent: Int
) {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(dotColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .background(
                        colors.accentGreen.copy(alpha = 0.1f), RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = status,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accentGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()
        ) {
            tags.forEach { (tagText, tagColor) ->
                Box(
                    modifier = Modifier
                        .border(
                            1.dp, tagColor.copy(alpha = 0.3f), RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tagText,
                        fontSize = 10.sp,
                        color = tagColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(text = "Total: $total", fontSize = 11.sp, color = colors.textSecondary)
                Text(
                    text = "Open: $open",
                    fontSize = 11.sp,
                    color = colors.accentOrange,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Done: $done",
                    fontSize = 11.sp,
                    color = colors.accentGreen,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "$percent%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = dotColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(colors.border, RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = percent / 100f)
                    .height(4.dp)
                    .background(dotColor, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun RecordsByStateSection() {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("RECORDS BY STATE")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, RoundedCornerShape(16.dp))
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(80.dp), contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = colors.accentBlue,
                        startAngle = -90f,
                        sweepAngle = 220f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = colors.accentOrange,
                        startAngle = 140f,
                        sweepAngle = 120f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "31",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        "RECORDS",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.width(32.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(colors.accentBlue, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("In Progress", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Text(
                        "19",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(colors.accentOrange, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pending", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Text(
                        "12",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = colors.accentGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "All records within SLA",
                        fontSize = 11.sp,
                        color = colors.accentGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemSummarySection() {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("SYSTEM SUMMARY")

        Column(
            modifier = Modifier
                .background(colors.surface, RoundedCornerShape(16.dp))
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            SummaryRow(Icons.Default.Sync, "Workflows", "5")
            Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
            SummaryRow(Icons.Default.InsertDriveFile, "Total Records", "55")
            Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
            SummaryRow(Icons.Default.Extension, "Modules Available / Installed", "8 / 2")
            Divider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Your Role", fontSize = 14.sp, color = colors.textSecondary)
                Box(
                    modifier = Modifier
                        .background(
                            colors.primary.copy(alpha = 0.1f), RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "ADMINISTRATOR",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String
) {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(label, fontSize = 14.sp, color = colors.textSecondary)
        }
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
    }
}

@Composable
private fun RecentRecordsSection() {
    val colors = LocalAnalyticsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("RECENT RECORDS", "View all")

        Column(
            modifier = Modifier
                .background(colors.surface, RoundedCornerShape(16.dp))
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RecentRecordItem("82e0263d", "Free travel", "A", "initial", "4d ago", colors.accentBlue)
            Divider(color = colors.border)
            RecentRecordItem(
                "1faab77", "Reimbursement", "A", "initial", "6d ago", colors.accentBlue
            )
            Divider(color = colors.border)
            RecentRecordItem(
                "eb0e0f62", "Vaccination for Covid", "B", "initial", "13d ago", colors.accentGreen
            )
            Divider(color = colors.border)
            RecentRecordItem(
                "Order: Macbook M5 pro chip",
                "Purchase Approval",
                "B",
                "received",
                "13d ago",
                colors.accentPurple
            )
            Divider(color = colors.border)
            RecentRecordItem(
                "2292e3e0", "Reimbursement", "U", "initial", "30d ago", colors.accentBlue
            )
            Divider(color = colors.border)
            RecentRecordItem(
                "Access to reporting dashboard (#23)",
                "Helpdesk",
                "A",
                "in_progress",
                "77d ago",
                colors.accentOrange
            )
        }
    }
}

@Composable
private fun RecentRecordItem(
    id: String, category: String, avatar: String, status: String, timeAgo: String, dotColor: Color
) {
    val colors = LocalAnalyticsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = if (id.startsWith("Order") || id.startsWith("Access")) id else "#$id",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = category, fontSize = 11.sp, color = colors.textSecondary
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(colors.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    avatar,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .background(colors.border, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(status, fontSize = 10.sp, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                timeAgo,
                fontSize = 11.sp,
                color = colors.textSecondary,
                modifier = Modifier.width(45.dp)
            )
        }
    }
}
