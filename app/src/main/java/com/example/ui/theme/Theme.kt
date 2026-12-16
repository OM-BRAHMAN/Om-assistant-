package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisHudColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianSpace,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = IceWhite,
    secondary = HoloBlue,
    onSecondary = IceWhite,
    secondaryContainer = HudPanelElevated,
    onSecondaryContainer = IceWhite,
    tertiary = BatayoGold,
    onTertiary = ObsidianSpace,
    tertiaryContainer = ColorTokens.GoldContainer,
    onTertiaryContainer = BatayoGold,
    background = ObsidianSpace,
    onBackground = IceWhite,
    surface = CarbonNavy,
    onSurface = IceWhite,
    surfaceVariant = HudPanel,
    onSurfaceVariant = MutedSteel,
    outline = HudOutline,
    outlineVariant = HudOutlineSubtle,
    error = CrimsonAlert,
    onError = IceWhite,
    surfaceContainerLowest = ObsidianSpace,
    surfaceContainerLow = CarbonNavy,
    surfaceContainer = HudPanel,
    surfaceContainerHigh = HudPanelElevated
)

private object ColorTokens {
    val GoldContainer = androidx.compose.ui.graphics.Color(0xFF332400)
}

private val JarvisHudShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OmJarvisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisHudColorScheme,
        typography = OmTypography,
        shapes = JarvisHudShapes,
        content = content
    )
}
