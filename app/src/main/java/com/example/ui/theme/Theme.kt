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

private val DarkColorScheme = darkColorScheme(
  primary = DarkNavyPrimary,
  onPrimary = Color(0xFF04253D),
  primaryContainer = DarkNavyPrimaryContainer,
  onPrimaryContainer = Color(0xFFE0F2FE),
  secondary = DarkTealSecondary,
  onSecondary = Color(0xFF042F2E),
  secondaryContainer = DarkTealContainer,
  onSecondaryContainer = Color(0xFFCCFBF1),
  tertiary = DarkAmberTertiary,
  onTertiary = Color(0xFF451A03),
  background = DarkBackground,
  onBackground = Color(0xFFF1F5F9),
  surface = DarkSurface,
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = Color(0xFFCBD5E1),
  outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
  primary = NavyPrimary,
  onPrimary = Color.White,
  primaryContainer = NavyPrimaryContainer,
  onPrimaryContainer = NavyOnPrimaryContainer,
  secondary = TealSecondary,
  onSecondary = Color.White,
  secondaryContainer = TealSecondaryContainer,
  onSecondaryContainer = TealOnSecondaryContainer,
  tertiary = AmberTertiary,
  onTertiary = Color.White,
  tertiaryContainer = AmberTertiaryContainer,
  onTertiaryContainer = AmberOnTertiaryContainer,
  background = SlateBackground,
  onBackground = SlateOnSurface,
  surface = SlateSurface,
  onSurface = SlateOnSurface,
  surfaceVariant = SlateSurfaceVariant,
  onSurfaceVariant = SlateOnSurfaceVariant,
  outline = SlateOutline
)

val PortalShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp)
)

@Composable
fun WorkerPortalTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = PortalShapes,
    content = content
  )
}
