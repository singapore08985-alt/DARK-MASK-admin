package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkMaskColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = TextPrimary,
    primaryContainer = IndigoAura,
    onPrimaryContainer = NeonPurpleSoft,
    secondary = ElectricBlue,
    onSecondary = ObsidianVoid,
    secondaryContainer = CyanAura,
    onSecondaryContainer = ElectricBlueSoft,
    tertiary = EmeraldGlow,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassCardBase,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = GlassCardBase,
    surfaceContainerHigh = GlassCardElevated,
    outline = GlassBorderSubtle,
    error = CrimsonGlow,
    onError = TextPrimary
)

val DarkMaskShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DarkMaskAdminTheme(content: @Composable () -> Unit) {
  MaterialTheme(
      colorScheme = DarkMaskColorScheme,
      typography = DarkMaskTypography,
      shapes = DarkMaskShapes,
      content = content
  )
}
