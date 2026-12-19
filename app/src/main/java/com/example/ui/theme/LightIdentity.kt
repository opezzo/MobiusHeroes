package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.domain.model.EnvironmentBackdrop

/**
 * White Foundation / Living Color / DS Lite-inspired visual identity tokens.
 * Isolated from existing dark holographic tokens so Milestone 1 secondary screens
 * remain completely unaffected during this visual experiment.
 */
object MobiusLightPalette {
  val PureWhite = Color(0xFFFFFFFF)
  val PearlSurface = Color(0xFFF7FAFE)
  val SoftFrost = Color(0xFFEEF5FC)
  val SoftDivider = Color(0xFFDCE7F3)

  // High-contrast, friendly slate ink for excellent readability on white gradients
  val InkPrimary = Color(0xFF132238)
  val InkSecondary = Color(0xFF425A78)
  val InkMuted = Color(0xFF6B819E)

  // Vibrant Sonic-inspired accents
  val ElectricBlue = Color(0xFF0077FF)
  val SkyBlue = Color(0xFF28B5FF)
  val EmeraldGreen = Color(0xFF00B86B)
  val WarmGold = Color(0xFFE89B00)
  val VividGold = Color(0xFFFFC629)
  val EnergeticRed = Color(0xFFFF3B5C)
  val RichTurquoise = Color(0xFF00B4A6)
  val RichPurple = Color(0xFF7B4DFF)
  val SunsetOrange = Color(0xFFFF7A2E)

  // Subtle ambient shadow tint (never heavy black mud)
  val ShadowTint = Color(0xFF2B5B8A)
}

/**
 * Dynamically derived color atmosphere connecting any environment backdrop
 * smoothly to the white interface foundation without hardcoding a closed theme list.
 */
@Immutable
data class EnvironmentAtmosphere(
  val primaryAccent: Color,
  val secondaryAccent: Color,
  val deepAccent: Color,
  val topScrimColor: Color,
  val bottomDeckTop: Color,
  val bottomDeckBottom: Color,
  val surfaceTint: Color,
  val chipBorderTint: Color,
  val runwayTurfLight: Color,
  val runwayTurfDark: Color,
  val runwayCheckerLight: Color,
  val runwayCheckerDark: Color,
  val topAtmosphereBrush: Brush,
  val bottomAtmosphereBrush: Brush,
  val deckSurfaceBrush: Brush,
)

/**
 * Builds a luminous white-to-environment gradient atmosphere directly from
 * an [EnvironmentBackdrop]'s color metadata.
 */
fun resolveEnvironmentAtmosphere(env: EnvironmentBackdrop): EnvironmentAtmosphere {
  val rawAccent = Color(env.accentColorHex)
  val rawGround = Color(env.groundTintHex)

  // Deepen neon accents slightly for crisp readable contrast on white surfaces
  val primaryAccent = lerp(rawAccent, MobiusLightPalette.ElectricBlue, 0.28f)
    .let { lerp(it, Color(0xFF0057A8), 0.14f) }
  val secondaryAccent = lerp(rawGround, MobiusLightPalette.EmeraldGreen, 0.35f)
    .let { lerp(it, Color(0xFF0B6B46), 0.12f) }
  val deepAccent = lerp(rawAccent, MobiusLightPalette.InkPrimary, 0.45f)

  val skyTint = lerp(MobiusLightPalette.PureWhite, rawAccent, 0.22f)
  val horizonMist = lerp(MobiusLightPalette.PureWhite, rawGround, 0.16f)
  val surfaceTint = lerp(MobiusLightPalette.PureWhite, rawAccent, 0.09f)
  val chipBorderTint = lerp(MobiusLightPalette.SoftDivider, rawAccent, 0.42f)

  val bottomDeckTop = lerp(MobiusLightPalette.PureWhite, rawAccent, 0.08f)
  val bottomDeckBottom = lerp(MobiusLightPalette.PureWhite, rawGround, 0.12f)

  // Sunlit, richer DS-era Sonic checker runway adapted to environment hue
  val runwayTurfLight = lerp(rawGround, Color(0xFFFFFFFF), 0.18f)
  val runwayTurfDark = lerp(rawGround, Color(0xFF0F4C3A), 0.34f)
  val runwayCheckerLight = lerp(Color(0xFFF3F6FA), rawAccent, 0.16f)
  val runwayCheckerDark = lerp(Color(0xFFD5E1EE), rawAccent, 0.28f)

  val topAtmosphereBrush = Brush.verticalGradient(
    0.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.80f),
    0.35f to skyTint.copy(alpha = 0.42f),
    0.72f to rawAccent.copy(alpha = 0.08f),
    1.0f to Color.Transparent,
  )

  val bottomAtmosphereBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    0.45f to horizonMist.copy(alpha = 0.14f),
    0.78f to MobiusLightPalette.PureWhite.copy(alpha = 0.56f),
    1.0f to bottomDeckBottom.copy(alpha = 0.88f),
  )

  val deckSurfaceBrush = Brush.verticalGradient(
    0.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.96f),
    0.55f to bottomDeckTop.copy(alpha = 0.93f),
    1.0f to bottomDeckBottom.copy(alpha = 0.96f),
  )

  return EnvironmentAtmosphere(
    primaryAccent = primaryAccent,
    secondaryAccent = secondaryAccent,
    deepAccent = deepAccent,
    topScrimColor = skyTint,
    bottomDeckTop = bottomDeckTop,
    bottomDeckBottom = bottomDeckBottom,
    surfaceTint = surfaceTint,
    chipBorderTint = chipBorderTint,
    runwayTurfLight = runwayTurfLight,
    runwayTurfDark = runwayTurfDark,
    runwayCheckerLight = runwayCheckerLight,
    runwayCheckerDark = runwayCheckerDark,
    topAtmosphereBrush = topAtmosphereBrush,
    bottomAtmosphereBrush = bottomAtmosphereBrush,
    deckSurfaceBrush = deckSurfaceBrush,
  )
}

/**
 * Ensures any character accent color remains vibrant AND readable on white cards.
 */
fun readableAccentOnWhite(hexColor: Long): Color {
  val raw = Color(hexColor)
  val luminance = 0.2126f * raw.red + 0.7152f * raw.green + 0.0722f * raw.blue
  return if (luminance > 0.62f) lerp(raw, MobiusLightPalette.InkPrimary, 0.36f) else raw
}
