package com.novastream.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NovaColors {
    val Background = Color(0xFF0B0E14)
    val Surface = Color(0xFF131823)
    val SurfaceElevated = Color(0xFF1B2332)
    val SurfaceHighlight = Color(0xFF253045)
    val Primary = Color(0xFF38BDF8)       // Electric Cyan
    val PrimaryDark = Color(0xFF0284C7)
    val AccentGold = Color(0xFFF59E0B)    // Premium Gold
    val AccentGreen = Color(0xFF10B981)   // Live / Active / Prayer
    val AccentRed = Color(0xFFEF4444)     // LIVE badge / YouTube / Error
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val BorderSubtle = Color(0xFF263145)
}

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaColors.Primary,
    onPrimary = Color(0xFF041421),
    secondary = NovaColors.AccentGold,
    onSecondary = Color(0xFF1F1300),
    tertiary = NovaColors.AccentGreen,
    background = NovaColors.Background,
    onBackground = NovaColors.TextPrimary,
    surface = NovaColors.Surface,
    onSurface = NovaColors.TextPrimary,
    surfaceVariant = NovaColors.SurfaceElevated,
    onSurfaceVariant = NovaColors.TextSecondary,
    error = NovaColors.AccentRed,
    onError = Color.White,
    outline = NovaColors.BorderSubtle
)

private val NovaTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = NovaColors.TextPrimary),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = NovaColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = NovaColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = NovaColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, color = NovaColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, color = NovaColors.TextSecondary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = NovaColors.TextSecondary)
)

@Composable
fun NovaStreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaDarkColorScheme,
        typography = NovaTypography,
        content = content
    )
}
