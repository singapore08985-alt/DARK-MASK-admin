package com.darkmask.store

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val StoreBg = Color(0xFF05050A)
val StoreSurface = Color(0xFF0E0E1C)
val StoreCard = Color(0xFF141428)
val StorePurple = Color(0xFFB026FF)
val StoreBlue = Color(0xFF00D4FF)
val StoreEmerald = Color(0xFF10B981)
val StoreAmber = Color(0xFFF59E0B)
val StoreCrimson = Color(0xFFFF3B6B)
val StoreText = Color(0xFFF4F6FB)
val StoreTextMuted = Color(0xFF9BA3BE)
val StoreBorder = Color(0xFF2B2B4A)

private val DisplayFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Bold)
)
private val BodyFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.SemiBold)
)
private val MonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

private val StoreColors = darkColorScheme(
    primary = StorePurple,
    secondary = StoreBlue,
    background = StoreBg,
    surface = StoreSurface,
    onPrimary = StoreText,
    onSecondary = StoreBg,
    onBackground = StoreText,
    onSurface = StoreText,
    surfaceVariant = StoreCard,
    onSurfaceVariant = StoreTextMuted,
    outline = StoreBorder,
    error = StoreCrimson
)

private val StoreTypography = Typography(
    headlineLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    headlineMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 21.sp),
    titleLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Medium, fontSize = 10.sp)
)

@Composable
fun DarkMaskStoreTheme(content: @Composable () -> Unit) {
  MaterialTheme(
      colorScheme = StoreColors,
      typography = StoreTypography,
      content = content
  )
}
