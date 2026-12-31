package com.openwind.app.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openwind.app.core.theme.PurplePrimary
import com.openwind.app.core.theme.PurpleSecondary
import com.openwind.app.core.theme.StatusInfo
import com.openwind.app.core.theme.StatusWarning
import com.openwind.app.core.theme.StatusDanger
import com.openwind.app.core.theme.StatusRisk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onLogout: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val authRepo = remember { com.openwind.app.core.auth.repository.AuthRepository.getInstance(context) }
    var selectedTabIndex by remember { mutableStateOf(0) }
    val tabs = listOf("Appearance", "Notifications", "Account & Security")
    
    val systemIsDark = isSystemInDarkTheme()
    var isDarkTheme by remember { mutableStateOf(systemIsDark) }
    
    val accentColors = listOf(
        Color(0xFF0D9488), // Teal
        PurplePrimary,
        StatusInfo,
        Color(0xFF10B981), // Emerald
        StatusWarning,
        StatusDanger,
        Color(0xFFD946EF), // Fuchsia
        Color(0xFF14B8A6)  // Light Teal
    )
    var selectedAccentColor by remember { mutableStateOf(accentColors[0]) }
    
    var outboundNotificationsEnabled by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDarkTheme) Color(0xFF121212) else Color(0xFFF9FAFB))
    ) {
        // Top App Bar like Header
        TopAppBar(
            title = { Text("Settings", fontWeight = FontWeight.Bold, fontSize = 24.sp) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (isDarkTheme) Color(0xFF1E1E1E) else Color.White,
                titleContentColor = if (isDarkTheme) Color.White else Color.Black
            )
        )

        // Custom TabRow to match the UI
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = if (isDarkTheme) Color(0xFF1E1E1E) else Color.White,
            contentColor = if (isDarkTheme) Color.White else Color.Black,
            edgePadding = 16.dp,
            indicator = { tabPositions ->
                if (selectedTabIndex < tabPositions.size) {
                    TabRowDefaults.Indicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = selectedAccentColor
                    )
                }
            },
            divider = {
                Divider(color = if (isDarkTheme) Color(0xFF333333) else Color(0xFFE5E7EB))
            }
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = selectedTabIndex == index
                Tab(
                    selected = selected,
                    onClick = { selectedTabIndex = index },
                    text = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (index == 0) Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            if (index == 1) Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            if (index == 2) Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            Text(
                                title, 
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) selectedAccentColor else (if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280))
                            ) 
                        }
                    }
                )
            }
        }

        // Content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = if (isDarkTheme) Color(0xFF1E1E1E) else Color.White,
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF333333) else Color(0xFFE5E7EB))
            ) {
                when (selectedTabIndex) {
                    0 -> AppearanceTabContent(
                        isDarkTheme = isDarkTheme,
                        onThemeChange = { isDarkTheme = it },
                        accentColors = accentColors,
                        selectedColor = selectedAccentColor,
                        onColorSelect = { selectedAccentColor = it }
                    )
                    1 -> NotificationsTabContent(
                        isDarkTheme = isDarkTheme,
                        isEnabled = outboundNotificationsEnabled,
                        onEnabledChange = { outboundNotificationsEnabled = it },
                        selectedAccentColor = selectedAccentColor
                    )
                    2 -> AccountSecurityTabContent(
                        isDarkTheme = isDarkTheme,
                        tenantId = authRepo.getTenantId() ?: "Unknown",
                        roles = authRepo.getRoles(),
                        selectedAccentColor = selectedAccentColor,
                        onLogout = onLogout
                    )
                }
            }
        }
    }
}

@Composable
fun AppearanceTabContent(
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    accentColors: List<Color>,
    selectedColor: Color,
    onColorSelect: (Color) -> Unit
) {
    Column(
        modifier = Modifier.padding(24.dp)
    ) {
        Text(
            "Color mode",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = if (isDarkTheme) Color.White else Color(0xFF111827)
        )
        Text(
            "Switch between dark and light interface",
            fontSize = 12.sp,
            color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280),
            modifier = Modifier.padding(bottom = 16.dp, top = 2.dp)
        )
        
        Row(
            modifier = Modifier
                .background(if (isDarkTheme) Color(0xFF2D2D2D) else Color(0xFFF3F4F6), RoundedCornerShape(24.dp))
                .padding(4.dp)
        ) {
            ThemeToggleButton(
                text = "Dark",
                icon = Icons.Default.DarkMode,
                isSelected = isDarkTheme,
                onClick = { onThemeChange(true) },
                isDark = isDarkTheme,
                activeColor = selectedColor
            )
            Spacer(modifier = Modifier.width(4.dp))
            ThemeToggleButton(
                text = "Light",
                icon = Icons.Default.LightMode,
                isSelected = !isDarkTheme,
                onClick = { onThemeChange(false) },
                isDark = isDarkTheme,
                activeColor = selectedColor
            )
        }

        Divider(
            modifier = Modifier.padding(vertical = 24.dp),
            color = if (isDarkTheme) Color(0xFF333333) else Color(0xFFE5E7EB)
        )

        Text(
            "Accent color",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = if (isDarkTheme) Color.White else Color(0xFF111827)
        )
        Text(
            "Sets the primary highlight color across the UI",
            fontSize = 12.sp,
            color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280),
            modifier = Modifier.padding(bottom = 16.dp, top = 2.dp)
        )
        
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(accentColors) { color ->
                ColorOption(
                    color = color,
                    isSelected = color == selectedColor,
                    onClick = { onColorSelect(color) },
                    isDark = isDarkTheme
                )
            }
        }
    }
}

@Composable
fun ThemeToggleButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    isDark: Boolean,
    activeColor: Color
) {
    val bgColor = if (isSelected) {
        if (isDark) Color(0xFF404040) else Color.White
    } else {
        Color.Transparent
    }
    
    val contentColor = if (isSelected) activeColor else (if (isDark) Color(0xFFA0A0A0) else Color(0xFF6B7280))
    val borderColor = if (isSelected) activeColor else Color.Transparent

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = text, modifier = Modifier.size(16.dp), tint = contentColor)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal, color = contentColor)
    }
}

@Composable
fun ColorOption(color: Color, isSelected: Boolean, onClick: () -> Unit, isDark: Boolean) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick)
            .then(
                if (isSelected) Modifier.border(3.dp, if (isDark) Color.White else Color(0xFF111827), CircleShape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF111827) else Color.White)
            )
        }
    }
}

@Composable
fun NotificationsTabContent(
    isDarkTheme: Boolean,
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    selectedAccentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Outbound notifications",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (isDarkTheme) Color.White else Color(0xFF111827)
            )
            Text(
                if (isEnabled) "Outbound handoff is enabled - notifications will be sent externally" 
                else "Outbound handoff is disabled - in-app notifications keep working normally",
                fontSize = 12.sp,
                color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        
        Switch(
            checked = isEnabled,
            onCheckedChange = onEnabledChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = selectedAccentColor,
                uncheckedThumbColor = if (isDarkTheme) Color(0xFFA0A0A0) else Color.White,
                uncheckedTrackColor = if (isDarkTheme) Color(0xFF333333) else Color(0xFFE5E7EB),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}


@Composable
fun AccountSecurityTabContent(
    isDarkTheme: Boolean,
    tenantId: String,
    roles: List<String>,
    selectedAccentColor: Color,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier.padding(24.dp)
    ) {
        Text(
            "Authentication & Security",
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            color = if (isDarkTheme) Color.White else Color(0xFF111827)
        )
        Text(
            "Active session verified via Zitadel OIDC and OpenWind Tenant Gate",
            fontSize = 12.sp,
            color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280),
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        HorizontalDivider(color = if (isDarkTheme) Color(0xFF333333) else Color(0xFFE5E7EB))
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Verified Tenant ID",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280)
        )
        Text(
            tenantId,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isDarkTheme) Color.White else Color(0xFF111827),
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
        )

        Text(
            "Assigned OpenWind Roles",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280)
        )
        Text(
            if (roles.isNotEmpty()) roles.joinToString(", ") else "user",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = selectedAccentColor,
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
        )

        Text(
            "Token Persistence",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDarkTheme) Color(0xFFA0A0A0) else Color(0xFF6B7280)
        )
        Text(
            "Android Keystore • EncryptedSharedPreferences (AES-256)",
            fontSize = 13.sp,
            color = if (isDarkTheme) Color.LightGray else Color(0xFF374151),
            modifier = Modifier.padding(top = 2.dp, bottom = 24.dp)
        )

        Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Text("Sign Out", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
