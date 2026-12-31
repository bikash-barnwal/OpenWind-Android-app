package com.openwind.app.core.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Design token palette for analytics, workflows, records, and ticket management surfaces.
 */
data class AnalyticsColors(
    val background: Color,
    val surface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val primary: Color,
    val accentBlue: Color,
    val accentGreen: Color,
    val accentPurple: Color,
    val accentOrange: Color,
    val accentRed: Color,
    val isDark: Boolean
)

val darkColors = AnalyticsColors(
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    border = Color(0xFF333333),
    textPrimary = Color.White,
    textSecondary = Color(0xFFA0A0A0),
    primary = Color(0xFF0D9488),
    accentBlue = Color(0xFF3B82F6),
    accentGreen = Color(0xFF10B981),
    accentPurple = Color(0xFF8B5CF6),
    accentOrange = Color(0xFFF59E0B),
    accentRed = Color(0xFFEF4444),
    isDark = true
)

val lightColors = AnalyticsColors(
    background = Color(0xFFF9FAFB),
    surface = Color.White,
    border = Color(0xFFE5E7EB),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF6B7280),
    primary = Color(0xFF0D9488),
    accentBlue = Color(0xFF2563EB),
    accentGreen = Color(0xFF059669),
    accentPurple = Color(0xFF7C3AED),
    accentOrange = Color(0xFFD97706),
    accentRed = Color(0xFFDC2626),
    isDark = false
)

val LocalAnalyticsColors = staticCompositionLocalOf<AnalyticsColors> {
    error("No AnalyticsColors provided")
}
