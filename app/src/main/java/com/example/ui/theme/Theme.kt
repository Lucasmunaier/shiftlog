package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ShiftLogDarkColorScheme = darkColorScheme(
    primary = ElectricAzure,
    onPrimary = Color.White,
    primaryContainer = ElectricAzureContainer,
    onPrimaryContainer = SoftAzure,
    secondary = EmeraldMint,
    onSecondary = Color(0xFF042419),
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldMint,
    tertiary = BreakAmber,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = BreakAmberContainer,
    onTertiaryContainer = BreakAmber,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighlight,
    outline = SlateOutline,
    outlineVariant = Color(0xFF1F2733),
    error = DangerRose,
    onError = Color(0xFF3F090D),
    errorContainer = DangerContainer,
    onErrorContainer = DangerRose
)

private val ShiftLogLightColorScheme = lightColorScheme(
    primary = ElectricAzure,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF092A66),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun ShiftLogTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ShiftLogDarkColorScheme else ShiftLogLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
