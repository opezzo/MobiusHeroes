package com.example.ui.idle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.domain.model.HeroCharacter
import com.example.domain.progression.ChaosEmeraldCatalog
import kotlin.math.cos
import kotlin.math.sin

enum class BannerFrameStyle {
  SPEED_STREAK_CHEVRON,
  AVIATION_BLUEPRINT,
  GUARDIAN_BASTION,
  CHAOS_CREST_DARK,
  PRISM_RIBBON,
  CIRCUIT_MATRIX,
  MYSTIC_RUNE,
}

/**
 * Character-specific visual theme driving frame silhouette, background artwork motif,
 * palette contrast, and typography contrast on Idle Operations banners.
 */
data class CharacterIdleBannerTheme(
  val themeId: String,
  val characterId: String,
  val bannerTitle: String,
  val motifLabel: String,
  val frameStyle: BannerFrameStyle,
  val backgroundStart: Color,
  val backgroundMid: Color,
  val backgroundEnd: Color,
  val spotlightColor: Color,
  val borderPrimary: Color,
  val borderSecondary: Color,
  val titleColor: Color,
  val subtitleColor: Color,
  val metricLabelColor: Color,
  val badgeFill: Color,
  val badgeText: Color,
  val actionPrimaryBg: Color,
  val actionPrimaryText: Color,
  val trackColor: Color,
  val isDarkSurface: Boolean,
  val cornerCutDp: Int = 20,
)

object CharacterIdleBannerThemes {

  fun resolve(character: HeroCharacter): CharacterIdleBannerTheme = when (character.id) {
    ChaosEmeraldCatalog.SONIC_CHARACTER_ID -> CharacterIdleBannerTheme(
      themeId = "theme_sonic_velocity",
      characterId = character.id,
      bannerTitle = "Sonic · Velocity Courier",
      motifLabel = "SUPERSONIC WIND",
      frameStyle = BannerFrameStyle.SPEED_STREAK_CHEVRON,
      backgroundStart = Color(0xFFE7F3FF),
      backgroundMid = Color(0xFFF4FAFF),
      backgroundEnd = Color(0xFFFFFFFF),
      spotlightColor = Color(0xFF0099FF),
      borderPrimary = Color(0xFF0066FF),
      borderSecondary = Color(0xFF00D4FF),
      titleColor = Color(0xFF0B1F44),
      subtitleColor = Color(0xFF285080),
      metricLabelColor = Color(0xFF0056CC),
      badgeFill = Color(0xFF0066FF),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFFFFC93C),
      actionPrimaryText = Color(0xFF141824),
      trackColor = Color(0xFFD6EAFF),
      isDarkSurface = false,
      cornerCutDp = 18,
    )

    ChaosEmeraldCatalog.TAILS_CHARACTER_ID -> CharacterIdleBannerTheme(
      themeId = "theme_tails_blueprint",
      characterId = character.id,
      bannerTitle = "Tails · Workshop Telemetry",
      motifLabel = "SKYLAB BLUEPRINT",
      frameStyle = BannerFrameStyle.AVIATION_BLUEPRINT,
      backgroundStart = Color(0xFFFFF5DE),
      backgroundMid = Color(0xFFFFFBF0),
      backgroundEnd = Color(0xFFF5FAFF),
      spotlightColor = Color(0xFFFF9F1C),
      borderPrimary = Color(0xFFE07A00),
      borderSecondary = Color(0xFF2980B9),
      titleColor = Color(0xFF3A2306),
      subtitleColor = Color(0xFF6B4818),
      metricLabelColor = Color(0xFFB45309),
      badgeFill = Color(0xFFE07A00),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFFFFB703),
      actionPrimaryText = Color(0xFF2B1B05),
      trackColor = Color(0xFFFFE4B5),
      isDarkSurface = false,
      cornerCutDp = 14,
    )

    ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID -> CharacterIdleBannerTheme(
      themeId = "theme_knuckles_bastion",
      characterId = character.id,
      bannerTitle = "Knuckles · Guardian Bastion",
      motifLabel = "SHRINE STONEWORK",
      frameStyle = BannerFrameStyle.GUARDIAN_BASTION,
      backgroundStart = Color(0xFFFFE8EA),
      backgroundMid = Color(0xFFFFF5F5),
      backgroundEnd = Color(0xFFF2FFF8),
      spotlightColor = Color(0xFFE11D48),
      borderPrimary = Color(0xFFBE123C),
      borderSecondary = Color(0xFF10B981),
      titleColor = Color(0xFF3B0D18),
      subtitleColor = Color(0xFF6E2535),
      metricLabelColor = Color(0xFF9F1239),
      badgeFill = Color(0xFFBE123C),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFF10B981),
      actionPrimaryText = Color(0xFFFFFFFF),
      trackColor = Color(0xFFFFD1D9),
      isDarkSurface = false,
      cornerCutDp = 12,
    )

    ChaosEmeraldCatalog.SHADOW_CHARACTER_ID -> CharacterIdleBannerTheme(
      themeId = "theme_shadow_chaos_crest",
      characterId = character.id,
      bannerTitle = "Shadow · Chaos Spear Unit",
      motifLabel = "CHAOS CONTROL",
      frameStyle = BannerFrameStyle.CHAOS_CREST_DARK,
      backgroundStart = Color(0xFF11151E),
      backgroundMid = Color(0xFF1C1824),
      backgroundEnd = Color(0xFF26121C),
      spotlightColor = Color(0xFFFF2E4C),
      borderPrimary = Color(0xFFFF2E4C),
      borderSecondary = Color(0xFFFFB703),
      titleColor = Color(0xFFF8FAFC),
      subtitleColor = Color(0xFFD6C7CE),
      metricLabelColor = Color(0xFFFFC93C),
      badgeFill = Color(0xFFFF2E4C),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFFFF2E4C),
      actionPrimaryText = Color(0xFFFFFFFF),
      trackColor = Color(0xFF3A1D28),
      isDarkSurface = true,
      cornerCutDp = 22,
    )

    "hero_slot_04" -> CharacterIdleBannerTheme(
      themeId = "theme_striker_prism",
      characterId = character.id,
      bannerTitle = "${character.displayName.substringBefore("[").trim()} · Prism Runner",
      motifLabel = "ARC RIBBON",
      frameStyle = BannerFrameStyle.PRISM_RIBBON,
      backgroundStart = Color(0xFFFFEBF3),
      backgroundMid = Color(0xFFFFF6FA),
      backgroundEnd = Color(0xFFFFFFFF),
      spotlightColor = Color(0xFFEC4899),
      borderPrimary = Color(0xFFDB2777),
      borderSecondary = Color(0xFF38BDF8),
      titleColor = Color(0xFF3D0C26),
      subtitleColor = Color(0xFF7A2E56),
      metricLabelColor = Color(0xFFBE185D),
      badgeFill = Color(0xFFDB2777),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFFFFC93C),
      actionPrimaryText = Color(0xFF221420),
      trackColor = Color(0xFFFBCFE8),
      isDarkSurface = false,
      cornerCutDp = 20,
    )

    "hero_slot_05" -> CharacterIdleBannerTheme(
      themeId = "theme_tactician_circuit",
      characterId = character.id,
      bannerTitle = "${character.displayName.substringBefore("[").trim()} · Relay Matrix",
      motifLabel = "CIRCUIT TELEMETRY",
      frameStyle = BannerFrameStyle.CIRCUIT_MATRIX,
      backgroundStart = Color(0xFFE4FFF9),
      backgroundMid = Color(0xFFF2FFFC),
      backgroundEnd = Color(0xFFFFFFFF),
      spotlightColor = Color(0xFF06B6D4),
      borderPrimary = Color(0xFF0891B2),
      borderSecondary = Color(0xFF10B981),
      titleColor = Color(0xFF082F3B),
      subtitleColor = Color(0xFF155E75),
      metricLabelColor = Color(0xFF0E7490),
      badgeFill = Color(0xFF0891B2),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFF10B981),
      actionPrimaryText = Color(0xFFFFFFFF),
      trackColor = Color(0xFFCFFAFE),
      isDarkSurface = false,
      cornerCutDp = 16,
    )

    "hero_slot_06" -> CharacterIdleBannerTheme(
      themeId = "theme_mystic_rune",
      characterId = character.id,
      bannerTitle = "${character.displayName.substringBefore("[").trim()} · Arcane Conduit",
      motifLabel = "HARMONIC SEAL",
      frameStyle = BannerFrameStyle.MYSTIC_RUNE,
      backgroundStart = Color(0xFFF1EBFF),
      backgroundMid = Color(0xFFF8F5FF),
      backgroundEnd = Color(0xFFFFFFFF),
      spotlightColor = Color(0xFF7C3AED),
      borderPrimary = Color(0xFF6D28D9),
      borderSecondary = Color(0xFF22D3EE),
      titleColor = Color(0xFF24104B),
      subtitleColor = Color(0xFF513485),
      metricLabelColor = Color(0xFF6D28D9),
      badgeFill = Color(0xFF6D28D9),
      badgeText = Color(0xFFFFFFFF),
      actionPrimaryBg = Color(0xFF7C3AED),
      actionPrimaryText = Color(0xFFFFFFFF),
      trackColor = Color(0xFFDDD6FE),
      isDarkSurface = false,
      cornerCutDp = 24,
    )

    else -> {
      val primary = Color(character.visualStyle.primaryColorHex)
      val accent = Color(character.visualStyle.accentColorHex)
      CharacterIdleBannerTheme(
        themeId = "theme_custom_${character.id}",
        characterId = character.id,
        bannerTitle = character.displayName.substringBefore("[").trim(),
        motifLabel = character.archetype.label.uppercase(),
        frameStyle = BannerFrameStyle.SPEED_STREAK_CHEVRON,
        backgroundStart = primary.copy(alpha = 0.14f),
        backgroundMid = Color(0xFFFDFEFF),
        backgroundEnd = Color(0xFFFFFFFF),
        spotlightColor = accent,
        borderPrimary = primary,
        borderSecondary = accent,
        titleColor = Color(0xFF161D2C),
        subtitleColor = Color(0xFF475569),
        metricLabelColor = primary,
        badgeFill = primary,
        badgeText = Color(0xFFFFFFFF),
        actionPrimaryBg = Color(0xFFFFC93C),
        actionPrimaryText = Color(0xFF161D2C),
        trackColor = primary.copy(alpha = 0.18f),
        isDarkSurface = false,
        cornerCutDp = 18,
      )
    }
  }
}

/**
 * Draws the character-specific Canvas artwork backdrop, geometric emblem motifs,
 * and structural frame geometry so each hero's idle banner has unmistakable identity.
 */
fun DrawScope.drawCharacterBannerFrameAndMotif(
  theme: CharacterIdleBannerTheme,
  essenceColor: Color,
  isAssigned: Boolean,
) {
  val w = size.width
  val h = size.height

  // Base gradient wash
  drawRect(
    brush = Brush.linearGradient(
      colors = listOf(theme.backgroundStart, theme.backgroundMid, theme.backgroundEnd),
      start = Offset(0f, 0f),
      end = Offset(w, h),
    ),
  )

  // Left character hero aura spotlight
  val spotlightRadius = h * 0.85f
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        theme.spotlightColor.copy(alpha = if (isAssigned) 0.24f else 0.10f),
        essenceColor.copy(alpha = if (isAssigned) 0.10f else 0.03f),
        Color.Transparent,
      ),
      center = Offset(w * 0.18f, h * 0.58f),
      radius = spotlightRadius,
    ),
    center = Offset(w * 0.18f, h * 0.58f),
    radius = spotlightRadius,
  )

  // Character-specific architectural & motion motifs
  when (theme.frameStyle) {
    BannerFrameStyle.SPEED_STREAK_CHEVRON -> {
      // Sweeping diagonal speed streaks & twin forward velocity chevrons
      for (i in 0..3) {
        val y = h * (0.18f + i * 0.21f)
        drawLine(
          color = theme.borderSecondary.copy(alpha = 0.26f - i * 0.04f),
          start = Offset(w * (0.04f + i * 0.03f), y),
          end = Offset(w * (0.48f + i * 0.06f), y - h * 0.12f),
          strokeWidth = (5f - i).coerceAtLeast(2f),
        )
      }
      val chevron = Path().apply {
        moveTo(w * 0.29f, h * 0.16f)
        lineTo(w * 0.37f, h * 0.50f)
        lineTo(w * 0.29f, h * 0.84f)
      }
      drawPath(
        path = chevron,
        color = theme.borderPrimary.copy(alpha = 0.14f),
        style = Stroke(width = 8f),
      )
      // Sharp outer speed corners
      drawLine(theme.borderPrimary, Offset(10f, 10f), Offset(62f, 10f), strokeWidth = 4f)
      drawLine(theme.borderSecondary, Offset(10f, 10f), Offset(10f, 44f), strokeWidth = 4f)
    }

    BannerFrameStyle.AVIATION_BLUEPRINT -> {
      // Engineering drafting grid + twin-propeller compass ring + calibration ticks
      val step = 28f
      var x = step
      while (x < w * 0.52f) {
        drawLine(
          color = theme.borderSecondary.copy(alpha = 0.09f),
          start = Offset(x, 0f),
          end = Offset(x, h),
          strokeWidth = 1f,
        )
        x += step
      }
      var y = step
      while (y < h) {
        drawLine(
          color = theme.borderSecondary.copy(alpha = 0.09f),
          start = Offset(0f, y),
          end = Offset(w * 0.52f, y),
          strokeWidth = 1f,
        )
        y += step
      }
      val cx = w * 0.20f
      val cy = h * 0.55f
      drawCircle(
        color = theme.borderPrimary.copy(alpha = 0.22f),
        radius = h * 0.34f,
        center = Offset(cx, cy),
        style = Stroke(
          width = 2.5f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f),
        ),
      )
      // Calibration ruler along bottom-left
      for (t in 0..8) {
        val tx = 18f + t * 18f
        val tickH = if (t % 2 == 0) 10f else 6f
        drawLine(
          color = theme.borderSecondary.copy(alpha = 0.45f),
          start = Offset(tx, h - 4f),
          end = Offset(tx, h - 4f - tickH),
          strokeWidth = 2f,
        )
      }
    }

    BannerFrameStyle.GUARDIAN_BASTION -> {
      // Heavy chamfered stone-shrine pillars + emerald diamond emblem
      val blockW = 24f
      val blockH = 12f
      for (c in 0..4) {
        drawRect(
          color = theme.borderPrimary.copy(alpha = 0.14f),
          topLeft = Offset(14f + c * (blockW + 8f), h - blockH - 4f),
          size = Size(blockW, blockH),
        )
      }
      val gemCenter = Offset(w * 0.26f, h * 0.26f)
      val gemPath = Path().apply {
        moveTo(gemCenter.x, gemCenter.y - 16f)
        lineTo(gemCenter.x + 12f, gemCenter.y)
        lineTo(gemCenter.x, gemCenter.y + 16f)
        lineTo(gemCenter.x - 12f, gemCenter.y)
        close()
      }
      drawPath(gemPath, color = theme.borderSecondary.copy(alpha = 0.24f))
      drawPath(gemPath, color = theme.borderSecondary.copy(alpha = 0.65f), style = Stroke(2f))
    }

    BannerFrameStyle.CHAOS_CREST_DARK -> {
      // Dark obsidian Chaos Energy grid + crimson spear rays + golden inhibitor ring accent
      for (i in 0..5) {
        val angle = (-28f + i * 11f) * (Math.PI / 180.0)
        val sx = w * 0.04f
        val sy = h * 0.85f
        val ex = sx + (cos(angle) * w * 0.46f).toFloat()
        val ey = sy - (sin(angle) * h * 0.72f).toFloat()
        drawLine(
          color = theme.borderPrimary.copy(alpha = 0.28f),
          start = Offset(sx, sy),
          end = Offset(ex, ey),
          strokeWidth = if (i % 2 == 0) 3.5f else 1.5f,
        )
      }
      // Gold inhibitor accent arc around sprite
      drawCircle(
        color = theme.borderSecondary.copy(alpha = 0.45f),
        radius = h * 0.31f,
        center = Offset(w * 0.17f, h * 0.60f),
        style = Stroke(width = 3f),
      )
      // Crimson top-right & bottom-left razor frame brackets
      drawLine(theme.borderPrimary, Offset(w - 64f, 6f), Offset(w - 10f, 6f), strokeWidth = 4f)
      drawLine(theme.borderPrimary, Offset(w - 10f, 6f), Offset(w - 10f, 44f), strokeWidth = 4f)
    }

    BannerFrameStyle.PRISM_RIBBON -> {
      // Flowing ribbon arcs
      val arc1 = Path().apply {
        moveTo(0f, h * 0.82f)
        cubicTo(w * 0.14f, h * 0.40f, w * 0.28f, h * 0.90f, w * 0.46f, h * 0.24f)
      }
      drawPath(arc1, color = theme.borderPrimary.copy(alpha = 0.22f), style = Stroke(width = 10f))
      drawPath(arc1, color = theme.borderSecondary.copy(alpha = 0.32f), style = Stroke(width = 3f))
    }

    BannerFrameStyle.CIRCUIT_MATRIX -> {
      // Circuit board traces & glowing solder nodes
      val traces = listOf(
        listOf(Offset(14f, h * 0.24f), Offset(w * 0.14f, h * 0.24f), Offset(w * 0.20f, h * 0.38f)),
        listOf(Offset(14f, h * 0.72f), Offset(w * 0.18f, h * 0.72f), Offset(w * 0.26f, h * 0.56f)),
      )
      traces.forEach { pts ->
        val p = Path().apply {
          moveTo(pts.first().x, pts.first().y)
          pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(p, color = theme.borderPrimary.copy(alpha = 0.30f), style = Stroke(2.5f))
        drawCircle(color = theme.borderSecondary, radius = 4f, center = pts.last())
      }
    }

    BannerFrameStyle.MYSTIC_RUNE -> {
      // Concentric arcane seal rings
      val c = Offset(w * 0.18f, h * 0.58f)
      drawCircle(color = theme.borderPrimary.copy(alpha = 0.22f), radius = h * 0.36f, center = c, style = Stroke(2.5f))
      drawCircle(
        color = theme.borderSecondary.copy(alpha = 0.35f),
        radius = h * 0.26f,
        center = c,
        style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)),
      )
    }
  }
}
