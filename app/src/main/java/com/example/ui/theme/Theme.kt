package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ApexTransparentBlackTextColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.Black,
    primaryContainer = Color.Transparent,
    onPrimaryContainer = Color.Black,
    secondary = Color.Black,
    onSecondary = Color.Black,
    secondaryContainer = Color.Transparent,
    onSecondaryContainer = Color.Black,
    tertiary = Color.Black,
    onTertiary = Color.Black,
    tertiaryContainer = Color.Transparent,
    onTertiaryContainer = Color.Black,
    error = ApexDangerRed,
    onError = Color.White,
    errorContainer = ApexDangerContainer,
    onErrorContainer = Color.Black,
    background = Color.Transparent,
    onBackground = Color.Black,
    surface = Color.Transparent,
    onSurface = Color.Black,
    surfaceVariant = Color.Transparent,
    onSurfaceVariant = Color(0xFF141414),
    surfaceContainerLowest = Color.Transparent,
    surfaceContainerLow = Color.Transparent,
    surfaceContainer = Color.Transparent,
    surfaceContainerHigh = Color.Transparent,
    surfaceContainerHighest = Color.Transparent,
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
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ApexTransparentBlackTextColorScheme,
        typography = Typography,
        shapes = ApexShapes,
        content = content
    )
}
