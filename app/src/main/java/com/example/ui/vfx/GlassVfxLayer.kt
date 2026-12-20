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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.model.HeroCharacter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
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

    val t = progress.coerceIn(0f, 1f)
    val count = maxShards.coerceAtMost(capacity)
    val fade = (1f - t * 0.68f).coerceIn(0.18f, 1f)

    for (i in 0 until count) {
      val slot = slots[i]
      val frac = i.toFloat() / count.toFloat()
      val angle = frac * (PI * 2.0).toFloat() + t * 2.1f

      when (motif) {
        GlassVfxMotif.SLASH_CRESCENT -> {
          val sweep = -0.95f + frac * 1.9f + t * 0.65f
          val r = 0.24f + (i % 3) * 0.065f + t * 0.14f
          slot.normX = (0.50f + cos(sweep) * r).coerceIn(0.06f, 0.94f)
          slot.normY = (0.48f + sin(sweep) * r * 0.85f).coerceIn(0.06f, 0.94f)
          slot.angleRad = sweep + 0.5f
          slot.radiusFrac = 0.036f + (i % 3) * 0.014f
          slot.alpha = fade * (0.72f + (i % 2) * 0.28f)
          slot.useAccentSpark = (i % 5 == 0)
        }

        GlassVfxMotif.CHEVRON_SURGE -> {
          val streamT = (t + frac) % 1f
          val lane = (i % 5) - 2
          slot.normX = (0.14f + streamT * 0.78f).coerceIn(0.06f, 0.94f)
          slot.normY = (0.50f + lane * 0.12f).coerceIn(0.10f, 0.90f)
          slot.angleRad = 0f
          slot.radiusFrac = 0.032f + (i % 3) * 0.012f
          slot.alpha = (1f - streamT * 0.7f).coerceIn(0.18f, 0.95f)
          slot.useAccentSpark = (i % 6 == 0)
        }

        GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> {
          val shatterT = ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)
          val r = if (shatterT <= 0f) {
            0.22f + (i % 3) * 0.045f
          } else {
            0.22f + shatterT * 0.30f + (i % 4) * 0.035f
          }
          slot.normX = (0.50f + cos(angle) * r).coerceIn(0.05f, 0.95f)
          slot.normY = (0.50f + sin(angle) * r).coerceIn(0.05f, 0.95f)
          slot.angleRad = angle
          slot.radiusFrac = 0.038f + (i % 3) * 0.016f
          slot.alpha = if (shatterT <= 0f) 0.88f else (1f - shatterT * 0.78f).coerceIn(0.14f, 0.96f)
          slot.useAccentSpark = (i % 4 == 0)
        }

        GlassVfxMotif.S_RANK_PRISM_GLINT -> {
          val fallT = (t + frac) % 1f
          slot.normX = (0.14f + frac * 0.72f + sin(fallT * PI * 2.0).toFloat() * 0.05f).coerceIn(0.06f, 0.94f)
          slot.normY = (0.10f + fallT * 0.80f).coerceIn(0.06f, 0.94f)
          slot.angleRad = fallT * 4.2f + i
          slot.radiusFrac = 0.030f + (i % 3) * 0.012f
          slot.alpha = (0.92f - fallT * 0.48f).coerceIn(0.25f, 0.95f)
          slot.useAccentSpark = (i % 3 == 0)
        }

        GlassVfxMotif.IMPACT_SHARD_LIGHT,
        GlassVfxMotif.IMPACT_SHARD_HEAVY,
        GlassVfxMotif.IMPACT_SHARD_POWERFUL -> {
          val spread = when (motif) {
            GlassVfxMotif.IMPACT_SHARD_LIGHT -> 0.24f
            GlassVfxMotif.IMPACT_SHARD_HEAVY -> 0.34f
            else -> 0.42f
          }
          val radial = 0.08f + t * spread + (i % 3) * 0.04f
          slot.normX = (0.52f + cos(angle) * radial).coerceIn(0.05f, 0.95f)
          slot.normY = (0.48f + sin(angle) * radial).coerceIn(0.05f, 0.95f)
          slot.angleRad = angle
          slot.radiusFrac = 0.032f + (i % 3) * 0.016f
          slot.alpha = fade
          slot.useAccentSpark = motif == GlassVfxMotif.IMPACT_SHARD_POWERFUL && (i % 4 == 0)
        }

        GlassVfxMotif.STATUS_BURNED -> {
          val riseT = (t + frac) % 1f
          slot.normX = (0.24f + frac * 0.52f + sin((riseT + frac) * PI * 2.0).toFloat() * 0.05f).coerceIn(0.08f, 0.92f)
          slot.normY = (0.86f - riseT * 0.72f).coerceIn(0.08f, 0.92f)
          slot.angleRad = -PI.toFloat() / 2f + sin(riseT * 4f) * 0.3f
          slot.radiusFrac = 0.032f + (i % 3) * 0.012f
          slot.alpha = (0.95f - riseT * 0.70f).coerceIn(0.20f, 0.95f)
          slot.useAccentSpark = (i % 2 == 0)
        }

        GlassVfxMotif.STATUS_POISONED -> {
          val floatT = (t + frac) % 1f
          slot.normX = (0.22f + frac * 0.56f + cos((floatT + frac) * PI * 2.0).toFloat() * 0.06f).coerceIn(0.08f, 0.92f)
          slot.normY = (0.84f - floatT * 0.64f).coerceIn(0.08f, 0.92f)
          slot.angleRad = floatT * 3.1f
          slot.radiusFrac = 0.030f + (i % 3) * 0.013f
          slot.alpha = (0.90f - floatT * 0.55f).coerceIn(0.22f, 0.90f)
          slot.useAccentSpark = false
        }

        GlassVfxMotif.STATUS_FROZEN -> {
          val r = 0.24f + (i % 3) * 0.06f
          slot.normX = (0.50f + cos(angle * 0.5f) * r).coerceIn(0.08f, 0.92f)
          slot.normY = (0.50f + sin(angle * 0.5f) * r).coerceIn(0.08f, 0.92f)
          slot.angleRad = frac * PI.toFloat()
          slot.radiusFrac = 0.030f + (i % 2) * 0.014f
          slot.alpha = 0.85f
          slot.useAccentSpark = false
        }

        GlassVfxMotif.SUPPORT_HALO -> {
          val riseT = (t + frac) % 1f
          val r = 0.24f + sin((riseT + frac) * PI * 2.0).toFloat() * 0.05f
          slot.normX = (0.50f + cos(angle) * r).coerceIn(0.08f, 0.92f)
          slot.normY = (0.84f - riseT * 0.70f).coerceIn(0.08f, 0.92f)
          slot.angleRad = -PI.toFloat() / 2f
          slot.radiusFrac = 0.030f + (i % 3) * 0.012f
          slot.alpha = (0.94f - riseT * 0.62f).coerceIn(0.20f, 0.94f)
          slot.useAccentSpark = (i % 4 == 0)
        }

        else -> {
          val radial = 0.16f + t * 0.24f
          slot.normX = (0.50f + cos(angle) * radial).coerceIn(0.06f, 0.94f)
          slot.normY = (0.50f + sin(angle) * radial).coerceIn(0.06f, 0.94f)
          slot.angleRad = angle
          slot.radiusFrac = 0.030f + (i % 3) * 0.012f
          slot.alpha = fade
          slot.useAccentSpark = false
        }
      }
      slot.active = true
    }
    activeCount = count
  }
}

/**
 * 3-pass Stage 4 Glass VFX container:
 * 1. Back-layer wake canvas (swept beveled ribbons / chevron tunnels / ghosts behind sprite)
 * 2. Crisp character sprite content slot
 * 3. Front-layer specular canvas (faceted glass shards, hex guard panes, crack webs, glint sweeps)
 */
@Composable
fun GlassVfxStageContainer(
  motif: GlassVfxMotif,
  palette: GlassPalette = SonicGlassPalette,
  progress: Float = 0f,
  progressProvider: (() -> Float)? = null,
  maxShards: Int = 12,
  pngAssetBank: GlassPngAssetBank? = null,
  preferPngAssets: Boolean = true,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val loadedBank = when {
    pngAssetBank != null -> pngAssetBank
    motif != GlassVfxMotif.NONE && preferPngAssets -> rememberGlassPngAssetBank()
    else -> GlassPngAssetBank()
  }
  val activeBank = if (preferPngAssets && !loadedBank.isEmpty) loadedBank else null
  val shardPool = remember { GlassShardPool(capacity = 32) }
  val reusablePath = remember { Path() }

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    if (motif != GlassVfxMotif.NONE) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val resolvedProgress = (progressProvider?.invoke() ?: progress).coerceIn(0f, 1f)
        drawBackGlassWake(
          motif = motif,
          palette = palette,
          progress = resolvedProgress,
          reusablePath = reusablePath,
        )
      }
    }

    content()

    if (motif != GlassVfxMotif.NONE) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val resolvedProgress = (progressProvider?.invoke() ?: progress).coerceIn(0f, 1f)
        shardPool.populateForMotif(
          motif = motif,
          maxShards = maxShards,
          progress = resolvedProgress,
        )
        drawFrontGlassSpecular(
          motif = motif,
          palette = palette,
          progress = resolvedProgress,
          shardPool = shardPool,
          reusablePath = reusablePath,
          pngAssetBank = activeBank,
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
  val minDim = minOf(w, h)
  val rimStroke = (minDim * 0.018f).coerceAtLeast(1.4f)
  val sweepAlpha = (0.36f * (1f - progress * 0.30f)).coerceIn(0.12f, 0.40f)

  when (motif) {
    GlassVfxMotif.SLASH_CRESCENT -> {
      // Swept deep sapphire wake ribbon behind character
      reusablePath.reset()
      reusablePath.moveTo(w * 0.08f, h * 0.72f)
      reusablePath.quadraticTo(w * 0.46f, h * 0.14f, w * (0.74f + progress * 0.20f), h * 0.22f)
      reusablePath.quadraticTo(w * 0.50f, h * 0.36f, w * 0.18f, h * 0.80f)
      reusablePath.close()
      drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
          colors = listOf(
            palette.deepFacet.copy(alpha = sweepAlpha),
            palette.corePane.copy(alpha = sweepAlpha * 1.05f),
            palette.rimSpecular.copy(alpha = sweepAlpha * 0.75f),
          ),
          start = Offset(w * 0.08f, h * 0.78f),
          end = Offset(w * 0.92f, h * 0.20f),
        ),
      )
      drawPath(
        path = reusablePath,
        color = palette.rimSpecular.copy(alpha = 0.82f * (1f - progress * 0.35f)),
        style = Stroke(width = rimStroke, join = StrokeJoin.Miter),
      )
    }

    GlassVfxMotif.CHEVRON_SURGE -> {
      // 3 layered forward-rushing beveled glass chevrons forming a speed tunnel
      for (idx in 0 until 3) {
        val localT = (progress + idx * 0.33f) % 1f
        val xApex = w * (0.34f + localT * 0.56f)
        val halfH = h * (0.22f + localT * 0.16f)
        val thickness = w * 0.085f
        val alpha = (0.42f * (1f - localT * 0.65f)).coerceIn(0.10f, 0.42f)

        reusablePath.reset()
        reusablePath.moveTo(xApex - thickness * 1.8f, h * 0.50f - halfH)
        reusablePath.lineTo(xApex, h * 0.50f)
        reusablePath.lineTo(xApex - thickness * 1.8f, h * 0.50f + halfH)
        reusablePath.lineTo(xApex - thickness * 2.5f, h * 0.50f + halfH)
        reusablePath.lineTo(xApex - thickness * 0.8f, h * 0.50f)
        reusablePath.lineTo(xApex - thickness * 2.5f, h * 0.50f - halfH)
        reusablePath.close()

        drawPath(reusablePath, color = palette.corePane.copy(alpha = alpha))
        drawPath(
          reusablePath,
          color = palette.rimSpecular.copy(alpha = (alpha * 2.1f).coerceAtMost(0.95f)),
          style = Stroke(width = rimStroke),
        )
      }
    }

    GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> {
      // Orbiting faceted sapphire crystal octagon expanding into shatter ring
      val radius = minDim * (0.28f + progress * 0.18f)
      val cx = w * 0.50f
      val cy = h * 0.50f
      reusablePath.reset()
      for (i in 0 until 8) {
        val a = (PI / 4.0 * i + progress * 2.4).toFloat()
        val px = cx + cos(a) * radius
        val py = cy + sin(a) * radius
        if (i == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
      }
      reusablePath.close()
      drawPath(reusablePath, color = palette.corePane.copy(alpha = 0.28f * (1f - progress * 0.45f)))
      drawPath(
        reusablePath,
        color = palette.rimSpecular.copy(alpha = 0.90f * (1f - progress * 0.40f)),
        style = Stroke(width = rimStroke * 1.25f),
      )
    }

    GlassVfxMotif.S_RANK_PRISM_GLINT -> {
      // Radiant faceted sapphire diamond backdrop behind victory pose
      val r = minDim * (0.34f + sin(progress * PI).toFloat() * 0.04f)
      val cx = w * 0.50f
      val cy = h * 0.48f
      reusablePath.reset()
      reusablePath.moveTo(cx, cy - r)
      reusablePath.lineTo(cx + r * 0.82f, cy)
      reusablePath.lineTo(cx, cy + r)
      reusablePath.lineTo(cx - r * 0.82f, cy)
      reusablePath.close()
      drawPath(reusablePath, color = palette.corePane.copy(alpha = 0.22f))
      drawPath(reusablePath, color = palette.rimSpecular.copy(alpha = 0.78f), style = Stroke(width = rimStroke))
    }

    GlassVfxMotif.REFRACTION_GHOST -> {
      // Double-pane translucent refraction silhouettes trailing behind dodge departure
      for (pane in 1..2) {
        val lag = w * (0.11f * pane) * (1f - progress * 0.35f)
        val paneAlpha = (0.30f / pane) * (1f - progress * 0.45f)
        val left = w * 0.27f - lag
        val top = h * 0.20f + pane * h * 0.02f
        val paneW = w * 0.40f
        val paneH = h * 0.58f

        drawOval(
          color = palette.corePane.copy(alpha = paneAlpha),
          topLeft = Offset(left, top),
          size = Size(paneW, paneH),
        )
        drawOval(
          color = palette.rimSpecular.copy(alpha = (paneAlpha * 2.4f).coerceAtMost(0.88f)),
          topLeft = Offset(left, top),
          size = Size(paneW, paneH),
          style = Stroke(width = rimStroke),
        )
        // Sharp horizontal glass refraction slice lines
        drawLine(
          color = palette.flashWhite.copy(alpha = (paneAlpha * 2.0f).coerceAtMost(0.75f)),
          start = Offset(left - w * 0.04f, top + paneH * 0.35f),
          end = Offset(left + paneW * 0.85f, top + paneH * 0.35f),
          strokeWidth = rimStroke * 0.8f,
        )
      }
    }

    GlassVfxMotif.SUPPORT_HALO -> {
      val pulse = 1f + sin(progress * PI * 2.0).toFloat() * 0.06f
      val rw = w * 0.74f * pulse
      val rh = h * 0.18f * pulse
      val left = (w - rw) * 0.5f
      val top = h * 0.74f
      drawOval(
        color = palette.corePane.copy(alpha = 0.26f),
        topLeft = Offset(left, top),
        size = Size(rw, rh),
      )
      drawOval(
        color = palette.rimSpecular.copy(alpha = 0.86f),
        topLeft = Offset(left, top),
        size = Size(rw, rh),
        style = Stroke(width = rimStroke * 1.15f),
      )
      // Soft vertical refraction pillars rising behind hero
      for (col in -1..1) {
        val x = w * (0.50f + col * 0.18f)
        drawLine(
          color = palette.rimSpecular.copy(alpha = 0.30f),
          start = Offset(x, h * 0.80f),
          end = Offset(x, h * 0.16f),
          strokeWidth = rimStroke * 1.5f,
          cap = StrokeCap.Round,
        )
      }
    }

    GlassVfxMotif.STATUS_BURNED -> {
      drawCircle(
        color = Color(0xFFFF7A2E).copy(alpha = 0.22f),
        radius = minDim * 0.34f,
        center = Offset(w * 0.50f, h * 0.54f),
      )
    }

    GlassVfxMotif.STATUS_POISONED -> {
      drawCircle(
        color = Color(0xFF9E5CFF).copy(alpha = 0.22f),
        radius = minDim * 0.34f,
        center = Offset(w * 0.50f, h * 0.54f),
      )
    }

    else -> {
      drawCircle(
        color = palette.corePane.copy(alpha = 0.18f),
        radius = minDim * 0.34f,
        center = Offset(w * 0.50f, h * 0.52f),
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
  pngAssetBank: GlassPngAssetBank?,
) {
  val w = size.width
  val h = size.height
  val minDim = minOf(w, h)
  val rimStroke = (minDim * 0.020f).coerceAtLeast(1.4f)
  val pngTextures = pngAssetBank?.texturesFor(motif).orEmpty()
  val heroPng = pngAssetBank?.heroOverlayFor(motif)

  if (heroPng != null) {
    val overlayRimColor = resolveMotifRimTint(motif, palette, useAccent = false)
    val overlaySizePx = (minDim * when (motif) {
      GlassVfxMotif.HEX_GUARD_PANE -> 0.62f
      GlassVfxMotif.STATUS_FROZEN -> 0.78f
      GlassVfxMotif.IMPACT_SHARD_POWERFUL,
      GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> 0.74f + progress * 0.14f
      else -> 0.58f + progress * 0.10f
    }).roundToInt().coerceAtLeast(16)
    val centerX = if (motif == GlassVfxMotif.HEX_GUARD_PANE) w * 0.60f else w * 0.50f
    val centerY = h * 0.50f
    val overlayAlpha = when (motif) {
      GlassVfxMotif.HEX_GUARD_PANE,
      GlassVfxMotif.STATUS_FROZEN,
      GlassVfxMotif.SUPPORT_HALO -> 0.90f
      else -> (0.94f - progress * 0.52f).coerceIn(0.24f, 0.94f)
    }
    drawRimTintedGlassPng(
      texture = heroPng,
      center = Offset(centerX, centerY),
      drawWidthPx = overlaySizePx,
      drawHeightPx = overlaySizePx,
      rotationDeg = if (motif == GlassVfxMotif.ORBIT_SHATTER_VOLLEY) progress * 75f else 0f,
      bodyTint = palette.corePane,
      rimTint = overlayRimColor,
      alpha = overlayAlpha,
    )
  }

  when (motif) {
    GlassVfxMotif.SLASH_CRESCENT -> {
      // Razor-sharp front beveled glass crescent + 4-point tip glint
      val tipX = w * (0.72f + progress * 0.18f)
      val tipY = h * (0.28f - progress * 0.08f)
      reusablePath.reset()
      reusablePath.moveTo(w * 0.18f, h * 0.78f)
      reusablePath.quadraticTo(w * 0.62f, h * 0.56f, tipX, tipY)
      reusablePath.quadraticTo(w * 0.54f, h * 0.44f, w * 0.18f, h * 0.78f)
      reusablePath.close()

      drawPath(reusablePath, color = palette.corePane.copy(alpha = 0.34f))
      drawPath(reusablePath, color = palette.rimSpecular.copy(alpha = 0.96f), style = Stroke(width = rimStroke))
      drawFourPointGlint(Offset(tipX, tipY), minDim * 0.09f, palette.flashWhite.copy(alpha = 0.94f), reusablePath)
    }

    GlassVfxMotif.CHEVRON_SURGE -> {
      // Crisp horizontal refraction speed streaks slicing across the foreground
      for (i in 0 until 4) {
        val y = h * (0.24f + i * 0.17f)
        val startX = w * ((progress * 1.4f + i * 0.21f) % 0.80f)
        val len = w * (0.20f + (i % 2) * 0.12f)
        drawLine(
          color = if (i % 2 == 0) palette.rimSpecular.copy(alpha = 0.90f) else palette.flashWhite.copy(alpha = 0.76f),
          start = Offset(startX, y),
          end = Offset((startX + len).coerceAtMost(w * 0.96f), y),
          strokeWidth = rimStroke * 0.85f,
          cap = StrokeCap.Round,
        )
      }
    }

    GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> {
      // Expanding shockwave prism ring + flash burst when volley shatters
      val burstT = ((progress - 0.42f) / 0.58f).coerceIn(0f, 1f)
      if (burstT > 0f) {
        val ringR = minDim * (0.18f + burstT * 0.34f)
        drawCircle(
          color = palette.rimSpecular.copy(alpha = (1f - burstT) * 0.95f),
          radius = ringR,
          center = Offset(w * 0.50f, h * 0.50f),
          style = Stroke(width = rimStroke * 1.4f),
        )
        drawCircle(
          color = palette.accentSpark.copy(alpha = (1f - burstT) * 0.80f),
          radius = ringR * 0.78f,
          center = Offset(w * 0.50f, h * 0.50f),
          style = Stroke(width = rimStroke * 0.9f),
        )
        if (pngTextures.isNotEmpty()) {
          val burstSide = (minDim * (0.24f + burstT * 0.12f)).roundToInt().coerceAtLeast(18)
          val burstAlpha = ((1f - burstT * 0.75f) * 0.92f).coerceIn(0f, 1f)
          for (sIdx in 0 until 6) {
            val sa = (sIdx * (PI / 3.0) + burstT * 1.4).toFloat()
            val sr = minDim * (0.20f + burstT * 0.28f)
            drawRimTintedGlassPng(
              texture = pngTextures[sIdx % pngTextures.size],
              center = Offset(w * 0.50f + cos(sa) * sr, h * 0.50f + sin(sa) * sr),
              drawWidthPx = burstSide,
              drawHeightPx = burstSide,
              rotationDeg = sa * (180f / PI.toFloat()) + 35f,
              bodyTint = palette.corePane,
              rimTint = if (sIdx % 2 == 0) palette.rimSpecular else palette.accentSpark,
              alpha = burstAlpha,
              mirrorX = (sIdx % 2 == 1),
            )
          }
        }
      }
    }

    GlassVfxMotif.S_RANK_PRISM_GLINT -> {
      // Diagonal sweeping glass glint flare across Sonic
      val gx = w * (0.22f + progress * 0.56f)
      val gy = h * (0.30f + sin(progress * PI).toFloat() * 0.12f)
      drawFourPointGlint(
        center = Offset(gx, gy),
        radius = minDim * (0.11f + sin(progress * PI).toFloat() * 0.05f),
        color = palette.flashWhite.copy(alpha = 0.95f),
        reusablePath = reusablePath,
      )
    }

    GlassVfxMotif.HEX_GUARD_PANE -> {
      val cx = w * 0.62f
      val cy = h * 0.50f
      val r = minDim * 0.31f
      reusablePath.reset()
      for (i in 0 until 6) {
        val a = (PI / 3.0 * i - PI / 6.0).toFloat()
        val px = cx + cos(a) * r
        val py = cy + sin(a) * r
        if (i == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
      }
      reusablePath.close()
      drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
          colors = listOf(
            palette.rimSpecular.copy(alpha = 0.38f),
            palette.corePane.copy(alpha = 0.28f),
            palette.deepFacet.copy(alpha = 0.36f),
          ),
          start = Offset(cx - r, cy - r),
          end = Offset(cx + r, cy + r),
        ),
      )
      drawPath(
        reusablePath,
        color = palette.rimSpecular.copy(alpha = 0.94f),
        style = Stroke(width = rimStroke * 1.3f),
      )
      if (pngTextures.isNotEmpty()) {
        val paneSide = (r * 1.45f).roundToInt().coerceAtLeast(18)
        drawRimTintedGlassPng(
          texture = pngTextures[0],
          center = Offset(cx, cy),
          drawWidthPx = paneSide,
          drawHeightPx = paneSide,
          rotationDeg = 22f + sin(progress * PI).toFloat() * 10f,
          bodyTint = palette.corePane,
          rimTint = palette.rimSpecular,
          alpha = 0.62f,
        )
      }
      // Moving diagonal glass sheen sweep across the hex pane
      val sweepOffset = (progress - 0.5f) * r * 0.8f
      drawLine(
        color = palette.flashWhite.copy(alpha = 0.80f),
        start = Offset(cx - r * 0.45f + sweepOffset, cy - r * 0.55f),
        end = Offset(cx + r * 0.45f + sweepOffset, cy + r * 0.35f),
        strokeWidth = rimStroke * 1.1f,
        cap = StrokeCap.Round,
      )
      // Hairline impact fracture lines pulsing briefly on hit beat
      if (progress in 0.28f..0.56f) {
        val crackAlpha = (1f - kotlin.math.abs(progress - 0.42f) / 0.14f).coerceIn(0f, 1f)
        drawGlassCrackWeb(
          origin = Offset(cx + r * 0.08f, cy - r * 0.06f),
          radius = r * 0.65f,
          spokes = 5,
          color = palette.flashWhite.copy(alpha = crackAlpha * 0.90f),
          strokeWidth = rimStroke * 0.7f,
        )
      }
    }

    GlassVfxMotif.IMPACT_SHARD_LIGHT,
    GlassVfxMotif.IMPACT_SHARD_HEAVY,
    GlassVfxMotif.IMPACT_SHARD_POWERFUL -> {
      val crackScale = when (motif) {
        GlassVfxMotif.IMPACT_SHARD_LIGHT -> 0.20f
        GlassVfxMotif.IMPACT_SHARD_HEAVY -> 0.30f
        else -> 0.40f
      }
      val spokes = when (motif) {
        GlassVfxMotif.IMPACT_SHARD_LIGHT -> 4
        GlassVfxMotif.IMPACT_SHARD_HEAVY -> 6
        else -> 8
      }
      val origin = Offset(w * 0.54f, h * 0.46f)
      val webAlpha = (1f - progress * 0.85f).coerceIn(0f, 1f)
      if (webAlpha > 0.05f) {
        drawGlassCrackWeb(
          origin = origin,
          radius = minDim * crackScale * (0.65f + progress * 0.55f),
          spokes = spokes,
          color = palette.rimSpecular.copy(alpha = webAlpha),
          strokeWidth = rimStroke * 0.9f,
        )
      }
      // Crisp 1-2 frame white impact flash cut at start
      if (progress < 0.18f) {
        drawFourPointGlint(
          center = origin,
          radius = minDim * crackScale * 0.72f,
          color = palette.flashWhite.copy(alpha = 0.96f),
          reusablePath = reusablePath,
        )
      }
    }

    GlassVfxMotif.STATUS_FROZEN -> {
      // Multi-faceted crystalline ice-glass prison shell
      reusablePath.reset()
      reusablePath.moveTo(w * 0.50f, h * 0.08f)
      reusablePath.lineTo(w * 0.84f, h * 0.34f)
      reusablePath.lineTo(w * 0.75f, h * 0.88f)
      reusablePath.lineTo(w * 0.25f, h * 0.88f)
      reusablePath.lineTo(w * 0.16f, h * 0.34f)
      reusablePath.close()
      drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
          colors = listOf(
            palette.flashWhite.copy(alpha = 0.38f),
            palette.rimSpecular.copy(alpha = 0.28f),
            palette.corePane.copy(alpha = 0.34f),
          ),
          start = Offset(w * 0.2f, h * 0.1f),
          end = Offset(w * 0.8f, h * 0.9f),
        ),
      )
      drawPath(
        reusablePath,
        color = palette.flashWhite.copy(alpha = 0.92f),
        style = Stroke(width = rimStroke * 1.25f),
      )
      // Internal crystal facet split ridges
      drawLine(palette.flashWhite.copy(alpha = 0.65f), Offset(w * 0.50f, h * 0.08f), Offset(w * 0.42f, h * 0.88f), rimStroke * 0.8f)
      drawLine(palette.rimSpecular.copy(alpha = 0.70f), Offset(w * 0.16f, h * 0.34f), Offset(w * 0.75f, h * 0.88f), rimStroke * 0.7f)
    }

    else -> Unit
  }

  // Draw pooled shards: realistic rim-tinted PNGs when supplied, procedural prism fallback otherwise
  val shardStroke = (minDim * 0.015f).coerceAtLeast(1.1f)
  for (i in 0 until shardPool.activeCount) {
    val slot = shardPool.slotAt(i)
    if (!slot.active) continue

    val cx = slot.normX * w
    val cy = slot.normY * h
    val r = slot.radiusFrac * minDim
    val rimColor = resolveMotifRimTint(motif, palette, useAccent = slot.useAccentSpark, index = i)

    if (pngTextures.isNotEmpty()) {
      val texture = pngTextures[i % pngTextures.size]
      val drawSide = (r * 4.8f).roundToInt().coerceAtLeast(16)
      drawRimTintedGlassPng(
        texture = texture,
        center = Offset(cx, cy),
        drawWidthPx = drawSide,
        drawHeightPx = drawSide,
        rotationDeg = (slot.angleRad * (180f / PI.toFloat())) + (i * 47f),
        bodyTint = palette.corePane,
        rimTint = rimColor,
        alpha = slot.alpha.coerceIn(0f, 1f),
        mirrorX = (i % 2 == 1),
        mirrorY = ((i / 2) % 2 == 1),
      )
      continue
    }

    val cosA = cos(slot.angleRad)
    val sinA = sin(slot.angleRad)

    reusablePath.reset()
    reusablePath.moveTo(cx + cosA * r * 1.55f, cy + sinA * r * 1.55f)
    reusablePath.lineTo(cx - sinA * r * 0.68f, cy + cosA * r * 0.68f)
    reusablePath.lineTo(cx - cosA * r * 1.15f, cy - sinA * r * 1.15f)
    reusablePath.lineTo(cx + sinA * r * 0.68f, cy - cosA * r * 0.68f)
    reusablePath.close()

    val fillColor = when {
      slot.useAccentSpark -> palette.accentSpark
      motif == GlassVfxMotif.STATUS_BURNED -> Color(0xFFFF7A2E)
      motif == GlassVfxMotif.STATUS_POISONED -> if (i % 2 == 0) Color(0xFF9E5CFF) else Color(0xFF2AF598)
      motif == GlassVfxMotif.STATUS_FROZEN -> palette.rimSpecular
      else -> palette.corePane
    }

    drawPath(reusablePath, color = fillColor.copy(alpha = (slot.alpha * 0.44f).coerceIn(0f, 1f)))
    drawPath(
      reusablePath,
      color = rimColor.copy(alpha = (slot.alpha * 0.96f).coerceIn(0f, 1f)),
      style = Stroke(width = shardStroke),
    )
  }
}

private fun resolveMotifRimTint(
  motif: GlassVfxMotif,
  palette: GlassPalette,
  useAccent: Boolean,
  index: Int = 0,
): Color = when {
  useAccent -> palette.accentSpark
  motif == GlassVfxMotif.STATUS_BURNED -> Color(0xFFFF8A3D)
  motif == GlassVfxMotif.STATUS_POISONED -> if (index % 2 == 0) Color(0xFFB388FF) else Color(0xFF2AF598)
  motif == GlassVfxMotif.STATUS_FROZEN -> Color(0xFFB8F2FF)
  motif == GlassVfxMotif.SUPPORT_HALO -> Color(0xFF5CF2B8)
  else -> palette.rimSpecular
}

internal fun DrawScope.drawRimTintedGlassPng(
  texture: GlassPngTexture,
  center: Offset,
  drawWidthPx: Int,
  drawHeightPx: Int,
  rotationDeg: Float,
  bodyTint: Color,
  rimTint: Color,
  alpha: Float,
  mirrorX: Boolean = false,
  mirrorY: Boolean = false,
) {
  val dstOffset = IntOffset(
    x = (center.x - drawWidthPx * 0.5f).roundToInt(),
    y = (center.y - drawHeightPx * 0.5f).roundToInt(),
  )
  val dstSize = IntSize(drawWidthPx, drawHeightPx)
  val srcSize = IntSize(texture.width, texture.height)

  withTransform({
    rotate(degrees = rotationDeg, pivot = center)
    if (mirrorX || mirrorY) {
      scale(
        scaleX = if (mirrorX) -1f else 1f,
        scaleY = if (mirrorY) -1f else 1f,
        pivot = center,
      )
    }
  }) {
    // Pass 1: Realistic glass interior preserving transparency & specular highlights
    drawImage(
      image = texture.baseBitmap,
      srcOffset = IntOffset.Zero,
      srcSize = srcSize,
      dstOffset = dstOffset,
      dstSize = dstSize,
      alpha = alpha,
      colorFilter = buildGlassBodyColorFilter(bodyTint, strength = 0.28f),
    )
    // Pass 2A: Crisp pigmented bevel rim so glass shards remain sharp on sunlit stages too
    drawImage(
      image = texture.rimMaskBitmap,
      srcOffset = IntOffset.Zero,
      srcSize = srcSize,
      dstOffset = dstOffset,
      dstSize = dstSize,
      alpha = (alpha * 0.56f).coerceIn(0f, 1f),
      colorFilter = ColorFilter.tint(rimTint, BlendMode.SrcIn),
    )
    // Pass 2B: Additive specular glint so beveled crystal edges pop on dark crystal stages
    drawImage(
      image = texture.rimMaskBitmap,
      srcOffset = IntOffset.Zero,
      srcSize = srcSize,
      dstOffset = dstOffset,
      dstSize = dstSize,
      alpha = (alpha * 0.72f).coerceIn(0f, 1f),
      colorFilter = ColorFilter.tint(rimTint, BlendMode.SrcIn),
      blendMode = BlendMode.Screen,
    )
  }
}

private fun DrawScope.drawFourPointGlint(
  center: Offset,
  radius: Float,
  color: Color,
  reusablePath: Path,
) {
  val inner = radius * 0.22f
  reusablePath.reset()
  reusablePath.moveTo(center.x, center.y - radius)
  reusablePath.lineTo(center.x + inner, center.y - inner)
  reusablePath.lineTo(center.x + radius, center.y)
  reusablePath.lineTo(center.x + inner, center.y + inner)
  reusablePath.lineTo(center.x, center.y + radius)
  reusablePath.lineTo(center.x - inner, center.y + inner)
  reusablePath.lineTo(center.x - radius, center.y)
  reusablePath.lineTo(center.x - inner, center.y - inner)
  reusablePath.close()
  drawPath(reusablePath, color = color)
}

private fun DrawScope.drawGlassCrackWeb(
  origin: Offset,
  radius: Float,
  spokes: Int,
  color: Color,
  strokeWidth: Float,
) {
  for (i in 0 until spokes) {
    val angle = (PI * 2.0 / spokes * i + 0.32).toFloat()
    val midAngle = angle + (if (i % 2 == 0) 0.14f else -0.14f)
    val mid = Offset(
      origin.x + cos(midAngle) * radius * 0.55f,
      origin.y + sin(midAngle) * radius * 0.55f,
    )
    val tip = Offset(
      origin.x + cos(angle) * radius,
      origin.y + sin(angle) * radius,
    )
    drawLine(color = color, start = origin, end = mid, strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawLine(color = color, start = mid, end = tip, strokeWidth = strokeWidth * 0.72f, cap = StrokeCap.Round)
  }
}
