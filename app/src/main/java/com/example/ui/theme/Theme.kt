package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MobiusLightColorScheme = lightColorScheme(
  primary = MobiusLightPalette.ElectricBlue,
  onPrimary = MobiusLightPalette.PureWhite,
  primaryContainer = MobiusLightPalette.SoftFrost,
  onPrimaryContainer = MobiusLightPalette.ElectricBlue,
  secondary = MobiusLightPalette.EmeraldGreen,
  onSecondary = MobiusLightPalette.PureWhite,
  secondaryContainer = MobiusLightPalette.EmeraldGreen.copy(alpha = 0.14f),
  onSecondaryContainer = MobiusLightPalette.InkPrimary,
  tertiary = MobiusLightPalette.WarmGold,
  onTertiary = MobiusLightPalette.PureWhite,
  tertiaryContainer = MobiusLightPalette.VividGold.copy(alpha = 0.22f),
  onTertiaryContainer = MobiusLightPalette.InkPrimary,
  background = MobiusLightPalette.PearlSurface,
  onBackground = MobiusLightPalette.InkPrimary,
  surface = MobiusLightPalette.PureWhite,
  onSurface = MobiusLightPalette.InkPrimary,
  surfaceVariant = MobiusLightPalette.SoftFrost,
  onSurfaceVariant = MobiusLightPalette.InkSecondary,
  surfaceContainerLowest = MobiusLightPalette.PureWhite,
  surfaceContainerLow = MobiusLightPalette.PearlSurface,
  surfaceContainer = MobiusLightPalette.SoftFrost,
  surfaceContainerHigh = MobiusLightPalette.SoftDivider,
  surfaceContainerHighest = MobiusLightPalette.SoftDivider,
  outline = MobiusLightPalette.SoftDivider,
  outlineVariant = MobiusLightPalette.SoftDivider.copy(alpha = 0.65f),
  error = MobiusLightPalette.EnergeticRed,
  onError = MobiusLightPalette.PureWhite,
)

val MobiusShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MobiusHeroesTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = MobiusLightColorScheme,
    typography = MobiusTypography,
    shapes = MobiusShapes,
    content = content,
  )
}
