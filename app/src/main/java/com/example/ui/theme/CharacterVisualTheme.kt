package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.domain.model.HeroCharacter

/**
 * Decorative subtle geometric motif derived strictly from a character's
 * existing [HeroCharacter.visualStyle.silhouetteTag].
 */
enum class CharacterMotifKind {
  SPEED_STREAKS,
  WING_ARCS,
  IMPACT_CHEVRONS,
  GLIDE_LINES,
  GRID_CIRCUIT,
  AURA_DIAMONDS,
  CHAOS_SPARKS,
  DEFAULT_DOTS,
}

/**
 * Borderless white-foundation visual theme derived directly from a character's
 * existing placeholder palette (`primaryColorHex`, `secondaryColorHex`,
 * `accentColorHex`, `shoeColorHex`, and `silhouetteTag`).
 *
 * When a character is null or supplies unusable transparent/blank colors,
 * [resolveCharacterVisualTheme] applies a documented conservative fallback
 * using [MobiusLightPalette] rather than inventing canonical character colors.
 */
@Immutable
data class CharacterVisualTheme(
  val primaryAccent: Color,
  val secondaryAccent: Color,
  val highlightAccent: Color,
  val softWash: Color,
  val secondaryWash: Color,
  val tintedSurface: Color,
  val hairlineAccent: Color,
  val backdropGradient: Brush,
  val heroWashGradient: Brush,
  val motifKind: CharacterMotifKind,
  val isFallback: Boolean,
  val paletteSourceLabel: String,
)

private fun isUsablePaletteHex(hex: Long): Boolean {
  val alpha = (hex ushr 24) and 0xFFL
  return alpha >= 0x80L
}

private fun resolveMotifKind(silhouetteTag: String?): CharacterMotifKind =
  when (silhouetteTag?.trim()?.lowercase()) {
    "spiky" -> CharacterMotifKind.SPEED_STREAKS
    "twin-tail" -> CharacterMotifKind.WING_ARCS
    "heavy" -> CharacterMotifKind.IMPACT_CHEVRONS
    "agile" -> CharacterMotifKind.GLIDE_LINES
    "tech" -> CharacterMotifKind.GRID_CIRCUIT
    "mystic" -> CharacterMotifKind.AURA_DIAMONDS
    "chaos-spear" -> CharacterMotifKind.CHAOS_SPARKS
    else -> CharacterMotifKind.DEFAULT_DOTS
  }

/**
 * Resolves a character-specific visual accent palette anchored in the
 * Mobius Heroes White Foundation. Preserves high readability on white
 * while adapting gradients, washes, and decorative motifs per character.
 */
fun resolveCharacterVisualTheme(character: HeroCharacter?): CharacterVisualTheme {
  val style = character?.visualStyle
  val hasValidPalette = style != null &&
    isUsablePaletteHex(style.primaryColorHex) &&
    isUsablePaletteHex(style.accentColorHex)

  val rawPrimary: Color
  val rawAccent: Color
  val rawHighlight: Color
  val motif: CharacterMotifKind
  val isFallback: Boolean
  val sourceLabel: String

  if (hasValidPalette && style != null) {
    rawPrimary = Color(style.primaryColorHex)
    rawAccent = Color(style.accentColorHex)
    rawHighlight = if (isUsablePaletteHex(style.shoeColorHex)) {
      Color(style.shoeColorHex)
    } else {
      rawAccent
    }
    motif = resolveMotifKind(style.silhouetteTag)
    isFallback = false
    sourceLabel = if (character.isPlaceholder) {
      "Placeholder Palette · ${style.silhouetteTag}"
    } else {
      "Character Palette · ${style.silhouetteTag}"
    }
  } else {
    // Conservative fallback when no character-specific palette exists
    rawPrimary = MobiusLightPalette.ElectricBlue
    rawAccent = MobiusLightPalette.SkyBlue
    rawHighlight = MobiusLightPalette.InkSecondary
    motif = CharacterMotifKind.DEFAULT_DOTS
    isFallback = true
    sourceLabel = "Conservative Fallback Palette"
  }

  val primaryAccent = readableAccentOnWhite(rawPrimary.toArgbLongCompat())
  val secondaryAccent = readableAccentOnWhite(rawAccent.toArgbLongCompat())
  val highlightAccent = readableAccentOnWhite(rawHighlight.toArgbLongCompat())

  val softWash = lerp(MobiusLightPalette.PureWhite, primaryAccent, 0.085f)
  val secondaryWash = lerp(MobiusLightPalette.PureWhite, secondaryAccent, 0.095f)
  val tintedSurface = lerp(MobiusLightPalette.PureWhite, primaryAccent, 0.055f)
  val hairlineAccent = primaryAccent.copy(alpha = 0.22f)

  val backdropGradient = Brush.verticalGradient(
    0.0f to MobiusLightPalette.PureWhite,
    0.26f to lerp(MobiusLightPalette.PureWhite, primaryAccent, 0.07f),
    0.68f to lerp(MobiusLightPalette.PearlSurface, secondaryAccent, 0.055f),
    1.0f to MobiusLightPalette.PearlSurface,
  )

  val heroWashGradient = Brush.linearGradient(
    colors = listOf(
      lerp(MobiusLightPalette.PureWhite, primaryAccent, 0.14f),
      lerp(MobiusLightPalette.PureWhite, secondaryAccent, 0.08f),
      MobiusLightPalette.PureWhite.copy(alpha = 0.0f),
    ),
    start = Offset.Zero,
    end = Offset(900f, 520f),
  )

  return CharacterVisualTheme(
    primaryAccent = primaryAccent,
    secondaryAccent = secondaryAccent,
    highlightAccent = highlightAccent,
    softWash = softWash,
    secondaryWash = secondaryWash,
    tintedSurface = tintedSurface,
    hairlineAccent = hairlineAccent,
    backdropGradient = backdropGradient,
    heroWashGradient = heroWashGradient,
    motifKind = motif,
    isFallback = isFallback,
    paletteSourceLabel = sourceLabel,
  )
}

private fun Color.toArgbLongCompat(): Long {
  val a = (alpha * 255f + 0.5f).toLong().coerceIn(0L, 255L)
  val r = (red * 255f + 0.5f).toLong().coerceIn(0L, 255L)
  val g = (green * 255f + 0.5f).toLong().coerceIn(0L, 255L)
  val b = (blue * 255f + 0.5f).toLong().coerceIn(0L, 255L)
  return (a shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * Draws delicate, low-alpha decorative accents reflecting the character's
 * silhouette style so white remains the dominant foundation.
 */
fun DrawScope.drawCharacterMotif(theme: CharacterVisualTheme) {
  val w = size.width
  val h = size.height
  val p = theme.primaryAccent.copy(alpha = 0.085f)
  val s = theme.secondaryAccent.copy(alpha = 0.075f)
  val hi = theme.highlightAccent.copy(alpha = 0.06f)

  when (theme.motifKind) {
    CharacterMotifKind.SPEED_STREAKS -> {
      drawLine(p, Offset(w * 0.42f, h * 0.14f), Offset(w * 1.02f, h * 0.02f), strokeWidth = 10f, cap = StrokeCap.Round)
      drawLine(s, Offset(w * 0.50f, h * 0.30f), Offset(w * 1.02f, h * 0.20f), strokeWidth = 6f, cap = StrokeCap.Round)
      drawLine(p, Offset(w * 0.62f, h * 0.46f), Offset(w * 1.02f, h * 0.38f), strokeWidth = 4f, cap = StrokeCap.Round)
    }

    CharacterMotifKind.WING_ARCS -> {
      val path1 = Path().apply {
        moveTo(w * 0.48f, h * 0.85f)
        quadraticTo(w * 0.72f, h * 0.18f, w * 1.04f, h * 0.24f)
      }
      val path2 = Path().apply {
        moveTo(w * 0.60f, h * 0.92f)
        quadraticTo(w * 0.80f, h * 0.36f, w * 1.04f, h * 0.44f)
      }
      drawPath(path1, color = p, style = Stroke(width = 8f, cap = StrokeCap.Round))
      drawPath(path2, color = s, style = Stroke(width = 5f, cap = StrokeCap.Round))
    }

    CharacterMotifKind.IMPACT_CHEVRONS -> {
      for (i in 0..2) {
        val x = w * (0.64f + i * 0.11f)
        val chevron = Path().apply {
          moveTo(x, h * 0.12f)
          lineTo(x + w * 0.08f, h * 0.46f)
          lineTo(x, h * 0.80f)
        }
        drawPath(
          chevron,
          color = if (i % 2 == 0) p else hi,
          style = Stroke(width = 7f, cap = StrokeCap.Round),
        )
      }
    }

    CharacterMotifKind.GLIDE_LINES -> {
      val arc = Path().apply {
        moveTo(w * 0.40f, h * 0.76f)
        cubicTo(w * 0.62f, h * 0.64f, w * 0.78f, h * 0.24f, w * 1.02f, h * 0.12f)
      }
      drawPath(arc, color = p, style = Stroke(width = 8f, cap = StrokeCap.Round))
      drawCircle(color = s, radius = w * 0.12f, center = Offset(w * 0.90f, h * 0.22f))
    }

    CharacterMotifKind.GRID_CIRCUIT -> {
      val stroke = Stroke(width = 3f)
      drawLine(p, Offset(w * 0.60f, h * 0.18f), Offset(w * 0.84f, h * 0.18f), strokeWidth = 3f)
      drawLine(p, Offset(w * 0.84f, h * 0.18f), Offset(w * 0.96f, h * 0.38f), strokeWidth = 3f)
      drawLine(s, Offset(w * 0.68f, h * 0.44f), Offset(w * 0.96f, h * 0.44f), strokeWidth = 3f)
      drawCircle(color = p, radius = 8f, center = Offset(w * 0.60f, h * 0.18f), style = stroke)
      drawCircle(color = s, radius = 6f, center = Offset(w * 0.68f, h * 0.44f))
      drawCircle(color = p, radius = 9f, center = Offset(w * 0.84f, h * 0.18f), style = stroke)
    }

    CharacterMotifKind.AURA_DIAMONDS -> {
      fun diamond(cx: Float, cy: Float, r: Float, color: Color) {
        val path = Path().apply {
          moveTo(cx, cy - r)
          lineTo(cx + r, cy)
          lineTo(cx, cy + r)
          lineTo(cx - r, cy)
          close()
        }
        drawPath(path, color = color, style = Stroke(width = 3.5f))
      }
      diamond(w * 0.82f, h * 0.28f, minOf(w, h) * 0.24f, p)
      diamond(w * 0.90f, h * 0.56f, minOf(w, h) * 0.16f, s)
      diamond(w * 0.66f, h * 0.18f, minOf(w, h) * 0.08f, hi)
    }

    CharacterMotifKind.CHAOS_SPARKS -> {
      val lance1 = Path().apply {
        moveTo(w * 0.56f, h * 0.28f)
        lineTo(w * 0.88f, h * 0.14f)
        lineTo(w * 0.78f, h * 0.36f)
        lineTo(w * 1.00f, h * 0.26f)
      }
      val lance2 = Path().apply {
        moveTo(w * 0.64f, h * 0.64f)
        lineTo(w * 0.94f, h * 0.50f)
        lineTo(w * 0.84f, h * 0.74f)
      }
      drawPath(lance1, color = hi, style = Stroke(width = 6f, cap = StrokeCap.Round))
      drawPath(lance2, color = s, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
    }

    CharacterMotifKind.DEFAULT_DOTS -> {
      val spacing = (minOf(w, h) * 0.16f).coerceAtLeast(18f)
      var row = 0
      var y = h * 0.14f
      while (y < h * 0.88f) {
        var x = w * 0.66f + (if (row % 2 == 0) 0f else spacing * 0.5f)
        while (x < w * 0.98f) {
          drawCircle(color = if (row % 2 == 0) p else s, radius = 3.5f, center = Offset(x, y))
          x += spacing
        }
        y += spacing
        row++
      }
    }
  }
}
