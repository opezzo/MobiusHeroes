package com.example.ui.vfx

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.model.HeroCharacter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Character-calibrated beveled-glass palette rendered cleanly over and behind pixel sprites.
 * Zero blur shaders are used so performance stays locked at 60 FPS on minSdk 24 devices.
 */
@Immutable
data class GlassPalette(
  val corePane: Color,
  val rimSpecular: Color,
  val deepFacet: Color,
  val accentSpark: Color,
  val flashWhite: Color = Color(0xFFFFFFFF),
)

val SonicGlassPalette = GlassPalette(
  corePane = Color(SonicAnimationCatalog.SONIC_GLASS_CORE_HEX),
  rimSpecular = Color(SonicAnimationCatalog.SONIC_GLASS_RIM_HEX),
  deepFacet = Color(SonicAnimationCatalog.SONIC_GLASS_DEEP_HEX),
  accentSpark = Color(SonicAnimationCatalog.SONIC_GLASS_ACCENT_HEX),
)

/**
 * Resolves a [GlassPalette] from an approved [CharacterSpriteManifest], or derives one
 * conservatively from a placeholder [HeroCharacter]'s existing visual style.
 */
fun resolveGlassPalette(
  character: HeroCharacter?,
  manifest: CharacterSpriteManifest? = null,
): GlassPalette {
  if (manifest != null) {
    return GlassPalette(
      corePane = Color(manifest.glassCoreHex),
      rimSpecular = Color(manifest.glassRimHex),
      deepFacet = Color(manifest.glassDeepHex),
      accentSpark = Color(manifest.glassAccentHex),
    )
  }
  val style = character?.visualStyle ?: return SonicGlassPalette
  val primary = Color(style.primaryColorHex)
  val accent = Color(style.accentColorHex)
  return GlassPalette(
    corePane = primary,
    rimSpecular = lerp(accent, Color.White, 0.55f),
    deepFacet = lerp(primary, Color(0xFF06102A), 0.62f),
    accentSpark = accent,
  )
}

/**
 * Mutable pooled glass shard record to eliminate per-frame heap allocations during DrawScope passes.
 */
data class GlassShardSlot(
  var active: Boolean = false,
  var normX: Float = 0.5f,
  var normY: Float = 0.5f,
  var angleRad: Float = 0f,
  var radiusFrac: Float = 0.08f,
  var alpha: Float = 0f,
  var useAccentSpark: Boolean = false,
)

/**
 * Fixed-capacity pre-allocated shard pool enforcing Stage 4's mobile particle budget.
 */
class GlassShardPool(val capacity: Int = 32) {
  private val slots: Array<GlassShardSlot> = Array(capacity) { GlassShardSlot() }

  var activeCount: Int = 0
    private set

  fun slotAt(index: Int): GlassShardSlot = slots[index]

  fun clear() {
    for (i in 0 until capacity) {
      slots[i].active = false
    }
    activeCount = 0
  }

  /**
   * Deterministically populates up to [maxShards] (clamped to [capacity]) shards for [motif]
   * at normalized animation [progress] in 0f..1f without allocating any new objects.
   */
  fun populateForMotif(
    motif: GlassVfxMotif,
    maxShards: Int,
    progress: Float,
  ) {
    clear()
    if (motif == GlassVfxMotif.NONE || maxShards <= 0) return

    val clampedProgress = progress.coerceIn(0f, 1f)
    val count = maxShards.coerceAtMost(capacity)
    val fade = (1f - clampedProgress * 0.72f).coerceIn(0.15f, 1f)

    for (i in 0 until count) {
      val slot = slots[i]
      val frac = i.toFloat() / count.toFloat()
      val angle = frac * (PI * 2.0).toFloat() + clampedProgress * 1.4f
      val radial = when (motif) {
        GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> 0.16f + clampedProgress * 0.34f + (i % 3) * 0.04f
        GlassVfxMotif.S_RANK_PRISM_GLINT -> 0.18f + (i % 4) * 0.07f
        GlassVfxMotif.IMPACT_SHARD_LIGHT,
        GlassVfxMotif.IMPACT_SHARD_HEAVY,
        GlassVfxMotif.IMPACT_SHARD_POWERFUL -> 0.10f + clampedProgress * 0.36f
        GlassVfxMotif.STATUS_BURNED,
        GlassVfxMotif.STATUS_POISONED,
        GlassVfxMotif.STATUS_FROZEN -> 0.22f + (i % 3) * 0.05f
        GlassVfxMotif.SUPPORT_HALO -> 0.24f + sin((clampedProgress + frac) * PI * 2.0).toFloat() * 0.05f
        else -> 0.14f + clampedProgress * 0.26f
      }

      slot.active = true
      slot.normX = (0.5f + cos(angle) * radial).coerceIn(0.05f, 0.95f)
      slot.normY = when (motif) {
        GlassVfxMotif.SUPPORT_HALO -> (0.78f - ((clampedProgress + frac) % 1f) * 0.62f).coerceIn(0.08f, 0.92f)
        GlassVfxMotif.S_RANK_PRISM_GLINT -> (0.14f + ((clampedProgress + frac) % 1f) * 0.72f).coerceIn(0.08f, 0.92f)
        else -> (0.5f + sin(angle) * radial).coerceIn(0.06f, 0.94f)
      }
      slot.angleRad = angle
      slot.radiusFrac = 0.032f + (i % 3) * 0.014f
      slot.alpha = fade * (0.65f + (i % 2) * 0.35f)
      slot.useAccentSpark = (motif == GlassVfxMotif.S_RANK_PRISM_GLINT || motif == GlassVfxMotif.ORBIT_SHATTER_VOLLEY) && (i % 4 == 0)
    }
    activeCount = count
  }
}

/**
 * 3-pass Stage 4 Glass VFX container:
 * 1. Back-layer wake canvas (swept beveled ribbons / directional wedges behind sprite)
 * 2. Crisp character sprite content slot
 * 3. Front-layer specular canvas (faceted glass shards, hex guard panes, glint sweeps)
 */
@Composable
fun GlassVfxStageContainer(
  motif: GlassVfxMotif,
  palette: GlassPalette = SonicGlassPalette,
  progress: Float = 0f,
  maxShards: Int = 12,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val shardPool = remember { GlassShardPool(capacity = 32) }
  val reusablePath = remember { Path() }

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    if (motif != GlassVfxMotif.NONE) {
      Canvas(modifier = Modifier.matchParentSize()) {
        drawBackGlassWake(
          motif = motif,
          palette = palette,
          progress = progress.coerceIn(0f, 1f),
          reusablePath = reusablePath,
        )
      }
    }

    content()

    if (motif != GlassVfxMotif.NONE) {
      Canvas(modifier = Modifier.matchParentSize()) {
        shardPool.populateForMotif(
          motif = motif,
          maxShards = maxShards,
          progress = progress,
        )
        drawFrontGlassSpecular(
          motif = motif,
          palette = palette,
          progress = progress.coerceIn(0f, 1f),
          shardPool = shardPool,
          reusablePath = reusablePath,
        )
      }
    }
  }
}

private fun DrawScope.drawBackGlassWake(
  motif: GlassVfxMotif,
  palette: GlassPalette,
  progress: Float,
  reusablePath: Path,
) {
  val w = size.width
  val h = size.height
  val sweepAlpha = (0.34f * (1f - progress * 0.35f)).coerceIn(0.10f, 0.38f)

  when (motif) {
    GlassVfxMotif.SLASH_CRESCENT,
    GlassVfxMotif.CHEVRON_SURGE,
    GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> {
      reusablePath.reset()
      reusablePath.moveTo(w * 0.12f, h * 0.68f)
      reusablePath.lineTo(w * (0.48f + progress * 0.28f), h * 0.24f)
      reusablePath.lineTo(w * (0.64f + progress * 0.24f), h * 0.36f)
      reusablePath.lineTo(w * 0.24f, h * 0.80f)
      reusablePath.close()

      drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
          colors = listOf(
            palette.deepFacet.copy(alpha = sweepAlpha),
            palette.corePane.copy(alpha = sweepAlpha * 0.95f),
            palette.rimSpecular.copy(alpha = sweepAlpha * 0.6f),
          ),
          start = Offset(w * 0.1f, h * 0.8f),
          end = Offset(w * 0.9f, h * 0.2f),
        ),
      )
      drawPath(
        path = reusablePath,
        color = palette.rimSpecular.copy(alpha = 0.78f * (1f - progress * 0.4f)),
        style = Stroke(width = (w * 0.018f).coerceAtLeast(1.2f)),
      )
    }

    GlassVfxMotif.REFRACTION_GHOST -> {
      val offset = w * 0.14f * (1f - progress * 0.4f)
      drawOval(
        color = palette.corePane.copy(alpha = 0.24f * (1f - progress * 0.5f)),
        topLeft = Offset(w * 0.22f - offset, h * 0.18f),
        size = Size(w * 0.46f, h * 0.64f),
      )
      drawOval(
        color = palette.rimSpecular.copy(alpha = 0.55f * (1f - progress * 0.5f)),
        topLeft = Offset(w * 0.22f - offset, h * 0.18f),
        size = Size(w * 0.46f, h * 0.64f),
        style = Stroke(width = (w * 0.016f).coerceAtLeast(1f)),
      )
    }

    GlassVfxMotif.SUPPORT_HALO -> {
      drawOval(
        color = palette.corePane.copy(alpha = 0.24f),
        topLeft = Offset(w * 0.14f, h * 0.72f),
        size = Size(w * 0.72f, h * 0.18f),
      )
      drawOval(
        color = palette.rimSpecular.copy(alpha = 0.72f),
        topLeft = Offset(w * 0.14f, h * 0.72f),
        size = Size(w * 0.72f, h * 0.18f),
        style = Stroke(width = (w * 0.02f).coerceAtLeast(1.2f)),
      )
    }

    else -> {
      // Subtle cool refraction halo behind sprite for status / impact clips
      drawCircle(
        color = palette.corePane.copy(alpha = 0.16f),
        radius = minOf(w, h) * 0.36f,
        center = Offset(w * 0.5f, h * 0.52f),
      )
    }
  }
}

private fun DrawScope.drawFrontGlassSpecular(
  motif: GlassVfxMotif,
  palette: GlassPalette,
  progress: Float,
  shardPool: GlassShardPool,
  reusablePath: Path,
) {
  val w = size.width
  val h = size.height
  val minDim = minOf(w, h)

  when (motif) {
    GlassVfxMotif.HEX_GUARD_PANE -> {
      val cx = w * 0.62f
      val cy = h * 0.50f
      val r = minDim * 0.30f
      reusablePath.reset()
      for (i in 0 until 6) {
        val a = (PI / 3.0 * i - PI / 6.0).toFloat()
        val px = cx + cos(a) * r
        val py = cy + sin(a) * r
        if (i == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
      }
      reusablePath.close()
      drawPath(reusablePath, color = palette.corePane.copy(alpha = 0.30f))
      drawPath(
        reusablePath,
        color = palette.rimSpecular.copy(alpha = 0.90f),
        style = Stroke(width = (minDim * 0.024f).coerceAtLeast(1.5f)),
      )
      // Diagonal glass glint sweep across the hex shield
      drawLine(
        color = palette.flashWhite.copy(alpha = 0.72f),
        start = Offset(cx - r * 0.45f, cy - r * 0.55f),
        end = Offset(cx + r * 0.45f, cy + r * 0.35f),
        strokeWidth = (minDim * 0.02f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
      )
    }

    GlassVfxMotif.STATUS_FROZEN -> {
      reusablePath.reset()
      reusablePath.moveTo(w * 0.50f, h * 0.10f)
      reusablePath.lineTo(w * 0.82f, h * 0.36f)
      reusablePath.lineTo(w * 0.74f, h * 0.88f)
      reusablePath.lineTo(w * 0.26f, h * 0.88f)
      reusablePath.lineTo(w * 0.18f, h * 0.36f)
      reusablePath.close()
      drawPath(reusablePath, color = palette.rimSpecular.copy(alpha = 0.28f))
      drawPath(
        reusablePath,
        color = palette.flashWhite.copy(alpha = 0.86f),
        style = Stroke(width = (minDim * 0.022f).coerceAtLeast(1.4f)),
      )
    }

    else -> Unit
  }

  // Draw pooled beveled diamond prism shards (zero per-frame heap allocations)
  val strokeWidth = (minDim * 0.014f).coerceAtLeast(1f)
  for (i in 0 until shardPool.activeCount) {
    val slot = shardPool.slotAt(i)
    if (!slot.active) continue

    val cx = slot.normX * w
    val cy = slot.normY * h
    val r = slot.radiusFrac * minDim
    val cosA = cos(slot.angleRad)
    val sinA = sin(slot.angleRad)

    reusablePath.reset()
    reusablePath.moveTo(cx + cosA * r * 1.4f, cy + sinA * r * 1.4f)
    reusablePath.lineTo(cx - sinA * r * 0.7f, cy + cosA * r * 0.7f)
    reusablePath.lineTo(cx - cosA * r * 1.1f, cy - sinA * r * 1.1f)
    reusablePath.lineTo(cx + sinA * r * 0.7f, cy - cosA * r * 0.7f)
    reusablePath.close()

    val fillColor = when {
      slot.useAccentSpark -> palette.accentSpark
      motif == GlassVfxMotif.STATUS_BURNED -> Color(0xFFFF7A2E)
      motif == GlassVfxMotif.STATUS_POISONED -> Color(0xFF8B5CFF)
      else -> palette.corePane
    }

    drawPath(reusablePath, color = fillColor.copy(alpha = (slot.alpha * 0.38f).coerceIn(0f, 1f)))
    drawPath(
      reusablePath,
      color = palette.rimSpecular.copy(alpha = (slot.alpha * 0.92f).coerceIn(0f, 1f)),
      style = Stroke(width = strokeWidth),
    )
  }

  // Crisp 1-2 frame white impact flash cut at the start of impact motifs
  if (
    progress < 0.16f &&
    (motif == GlassVfxMotif.IMPACT_SHARD_LIGHT ||
      motif == GlassVfxMotif.IMPACT_SHARD_HEAVY ||
      motif == GlassVfxMotif.IMPACT_SHARD_POWERFUL)
  ) {
    drawLine(
      color = palette.flashWhite.copy(alpha = 0.88f),
      start = Offset(w * 0.25f, h * 0.30f),
      end = Offset(w * 0.78f, h * 0.66f),
      strokeWidth = (minDim * 0.025f).coerceAtLeast(1.5f),
      cap = StrokeCap.Round,
    )
  }
}
