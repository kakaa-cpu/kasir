package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
  primary = ChiliPrimary,
  onPrimary = Color.White,
  primaryContainer = ChiliContainer,
  onPrimaryContainer = OnChiliContainer,
  secondary = TangerineAccent,
  onSecondary = Color.White,
  secondaryContainer = TangerineContainer,
  onSecondaryContainer = OnTangerineContainer,
  tertiary = AmberGold,
  onTertiary = Color.White,
  tertiaryContainer = AmberContainer,
  onTertiaryContainer = OnAmberContainer,
  background = WarmBackground,
  onBackground = InkMain,
  surface = WarmSurface,
  onSurface = InkMain,
  surfaceVariant = WarmSurfaceVariant,
  onSurfaceVariant = InkMuted,
  outline = WarmOutline,
  error = Color(0xFFDC2626),
  onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
  primary = DarkChiliPrimary,
  onPrimary = Color(0xFF450A0A),
  primaryContainer = DarkChiliContainer,
  onPrimaryContainer = DarkOnChiliContainer,
  secondary = DarkTangerine,
  onSecondary = Color(0xFF431407),
  secondaryContainer = Color(0xFF7C2D12),
  onSecondaryContainer = Color(0xFFFFEDD5),
  tertiary = AmberGold,
  onTertiary = Color(0xFF451A03),
  background = DarkBackground,
  onBackground = DarkInkMain,
  surface = DarkSurface,
  onSurface = DarkInkMain,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = DarkInkMuted,
  outline = DarkOutline,
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A),
)

val AppShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
)

@Composable
fun SeblakPosTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
