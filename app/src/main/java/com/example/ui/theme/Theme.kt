package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ApexVipDarkColorScheme = darkColorScheme(
    primary = ApexPrimaryEmerald,
    onPrimary = Color(0xFF032116),
    primaryContainer = ApexEmeraldContainer,
    onPrimaryContainer = ApexOnEmeraldContainer,
    secondary = ApexChampagneGold,
    onSecondary = Color(0xFF221A07),
    secondaryContainer = ApexGoldContainer,
    onSecondaryContainer = ApexChampagneGold,
    tertiary = ApexCyanAccent,
    onTertiary = Color(0xFF042228),
    tertiaryContainer = ApexCyanContainer,
    onTertiaryContainer = ApexCyanAccent,
    error = ApexDangerRed,
    onError = Color(0xFF2E080D),
    errorContainer = ApexDangerContainer,
    onErrorContainer = Color(0xFFFFB8BE),
    background = ApexMainBg,
    onBackground = ApexTextPrimary,
    surface = ApexSecondaryBg,
    onSurface = ApexTextPrimary,
    surfaceVariant = ApexCardBg,
    onSurfaceVariant = ApexTextSecondary,
    outline = ApexBorder,
    outlineVariant = ApexGoldBorder
)

val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ApexVipDarkColorScheme,
        typography = Typography,
        shapes = ApexShapes,
        content = content
    )
}
