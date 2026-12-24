package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SnapWakeDarkColorScheme = darkColorScheme(
    primary = EmberPrimary,
    onPrimary = OnEmber,
    primaryContainer = EmberPrimarySoft,
    onPrimaryContainer = EmberGlow,
    secondary = SignalTeal,
    onSecondary = OnTeal,
    secondaryContainer = SignalTealSoft,
    onSecondaryContainer = SignalTeal,
    tertiary = IndigoMission,
    onTertiary = VoidBackground,
    tertiaryContainer = IndigoMissionSoft,
    onTertiaryContainer = IndigoMission,
    background = VoidBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    surfaceContainerHighest = ColorBridge.ElevatedHighest,
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle,
    error = AlertCrimson,
    onError = OnCrimson,
    errorContainer = AlertCrimsonSoft,
    onErrorContainer = AlertCrimson,
)

private object ColorBridge {
    val ElevatedHighest = androidx.compose.ui.graphics.Color(0xFF273044)
}

val SnapWakeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    // Intentionally dark-mode-first for nightstand & groggy morning eye comfort
    MaterialTheme(
        colorScheme = SnapWakeDarkColorScheme,
        typography = SnapWakeTypography,
        shapes = SnapWakeShapes,
        content = content,
    )
}
