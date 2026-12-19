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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.domain.model.EnvironmentBackdrop

/**
 * Biome family used to tint pixel dust puffs and gate dark-stage cool-violet rim bounce light.
 */
enum class EnvironmentBiomeKind {
  COAST_SAND,
  RUINS_STONE,
  INDUSTRIAL_METAL,
  FOREST_MOSS,
  CRYSTAL_DARK,
  NEUTRAL,
}

/**
 * Environmental FX parameters resolved directly from an [EnvironmentBackdrop].
 */
@Immutable
data class BiomeFxProfile(
  val biomeKind: EnvironmentBiomeKind,
  val dustColor: Color,
  val isDarkEnvironment: Boolean,
  val bounceRimColor: Color,
)

/**
 * Contact shadow geometry derived from sprite height above the ground baseline.
 */
@Immutable
data class ContactShadowMetrics(
  val widthFraction: Float,
  val alpha: Float,
)

/**
 * Horizontal arena boundary clamp result for knockback arcs.
 */
@Immutable
data class KnockbackClampResult(
  val clampedX: Float,
  val hitBoundary: Boolean,
  val bounceImpulse: Float,
)

object EnvironmentFxPalette {
  val ContactShadowNavy = Color(0xFF06102A)
  val SandRuinDust = Color(0xFFC9B393)
  val IceGlassDust = Color(0xFF7EC8E3)
  val MetalCityDust = Color(0xFF6C7A89)
  val ForestMossDust = Color(0xFF588B5A)
  val CoolVioletBounce = Color(0xFF8B6BFF)
}

/**
 * Maps any [EnvironmentBackdrop] to Stage 5 biome dust tint and conditional dark-stage rim lighting.
 * Cool-violet bounce lighting (#8B6BFF @ 16%) is strictly disabled on bright daylight environments.
 */
fun resolveBiomeFxProfile(environment: EnvironmentBackdrop?): BiomeFxProfile {
  if (environment == null) {
    return BiomeFxProfile(
      biomeKind = EnvironmentBiomeKind.NEUTRAL,
      dustColor = EnvironmentFxPalette.SandRuinDust,
      isDarkEnvironment = false,
      bounceRimColor = Color.Transparent,
    )
  }

  val key = "${environment.id} ${environment.name} ${environment.atmosphereLabel}".lowercase()
  val isDarkStage = key.contains("night") ||
    key.contains("dark") ||
    key.contains("crystal") ||
    key.contains("orbital") ||
    key.contains("cavern") ||
    key.contains("shadow")

  val biome = when {
    isDarkStage -> EnvironmentBiomeKind.CRYSTAL_DARK
    key.contains("industrial") || key.contains("factory") || key.contains("city") -> EnvironmentBiomeKind.INDUSTRIAL_METAL
    key.contains("forest") || key.contains("jungle") || key.contains("emerald") && key.contains("wood") -> EnvironmentBiomeKind.FOREST_MOSS
    key.contains("ruin") || key.contains("temple") || key.contains("stone") -> EnvironmentBiomeKind.RUINS_STONE
    key.contains("coast") || key.contains("beach") || key.contains("sand") -> EnvironmentBiomeKind.COAST_SAND
    else -> EnvironmentBiomeKind.NEUTRAL
  }

  val rawGround = Color(environment.groundTintHex)
  val baseDust = when (biome) {
    EnvironmentBiomeKind.COAST_SAND,
    EnvironmentBiomeKind.RUINS_STONE -> lerp(EnvironmentFxPalette.SandRuinDust, rawGround, 0.22f)
    EnvironmentBiomeKind.INDUSTRIAL_METAL -> lerp(EnvironmentFxPalette.MetalCityDust, rawGround, 0.20f)
    EnvironmentBiomeKind.FOREST_MOSS -> lerp(EnvironmentFxPalette.ForestMossDust, rawGround, 0.20f)
    EnvironmentBiomeKind.CRYSTAL_DARK -> lerp(EnvironmentFxPalette.IceGlassDust, rawGround, 0.20f)
    EnvironmentBiomeKind.NEUTRAL -> lerp(EnvironmentFxPalette.SandRuinDust, rawGround, 0.25f)
  }

  return BiomeFxProfile(
    biomeKind = biome,
    dustColor = baseDust,
    isDarkEnvironment = isDarkStage,
    bounceRimColor = if (isDarkStage) {
      EnvironmentFxPalette.CoolVioletBounce.copy(alpha = 0.16f)
    } else {
      Color.Transparent
    },
  )
}

/**
 * Computes Stage 5 contact shadow scale and opacity for a sprite at [elevationNormalized] (0 = grounded, 1 = apex).
 * Scales width smoothly from 1.0f down to 0.55f and alpha from 0.32f down to 0.14f.
 */
fun computeContactShadowMetrics(elevationNormalized: Float): ContactShadowMetrics {
  val t = elevationNormalized.coerceIn(0f, 1f)
  return ContactShadowMetrics(
    widthFraction = 1.0f - (0.45f * t),
    alpha = 0.32f - (0.18f * t),
  )
}

/**
 * Clamps a player-side knockback X coordinate within the battlefield boundary so sprites never clip off-screen.
 */
fun clampKnockbackOffset(
  rawNormalizedX: Float,
  minX: Float = 0.06f,
  maxX: Float = 0.46f,
): KnockbackClampResult {
  val clamped = rawNormalizedX.coerceIn(minX, maxX)
  val hitBoundary = rawNormalizedX < minX || rawNormalizedX > maxX
  val bounce = if (hitBoundary) 0.18f else 0f
  return KnockbackClampResult(
    clampedX = clamped,
    hitBoundary = hitBoundary,
    bounceImpulse = bounce,
  )
}

/**
 * Reusable pixel dust puff slot to avoid DrawScope allocations.
 */
private data class DustPuffSlot(
  var normX: Float = 0f,
  var normY: Float = 0f,
  var sizeFrac: Float = 0.05f,
  var alpha: Float = 0f,
)

/**
 * Fixed-capacity biome pixel dust puff pool.
 */
class BiomeDustPool(val capacity: Int = 8) {
  private val slots = Array(capacity) { DustPuffSlot() }

  internal fun populate(phase: Float, count: Int = 4): Int {
    val active = count.coerceIn(0, capacity)
    val t = ((phase % 1f) + 1f) % 1f
    for (i in 0 until active) {
      val localT = (t + i * (1f / active.toFloat())) % 1f
      val slot = slots[i]
      slot.normX = (0.34f - localT * 0.28f).coerceIn(0.04f, 0.45f)
      slot.normY = (0.90f - localT * 0.12f - (i % 2) * 0.03f).coerceIn(0.68f, 0.94f)
      slot.sizeFrac = (0.065f - localT * 0.03f).coerceAtLeast(0.025f)
      slot.alpha = (0.76f * (1f - localT)).coerceIn(0f, 0.76f)
    }
    return active
  }

  internal fun drawInto(scope: androidx.compose.ui.graphics.drawscope.DrawScope, color: Color, active: Int) {
    val w = scope.size.width
    val h = scope.size.height
    for (i in 0 until active) {
      val slot = slots[i]
      val pxSize = slot.sizeFrac * minOf(w, h)
      scope.drawRect(
        color = color.copy(alpha = slot.alpha),
        topLeft = Offset(slot.normX * w, slot.normY * h),
        size = Size(pxSize, pxSize),
      )
    }
  }
}

/**
 * Stage 5 Environmental FX wrapper rendering:
 * - Grounded navy elliptical contact shadow (#06102A) scaling with elevation
 * - Dynamic biome-tinted pixel dust puffs (replacing baked-in preview dust)
 * - Conditional dark-stage-only #8B6BFF cool-violet bounce rim highlight
 */
@Composable
fun EnvironmentFxSpriteUnderlay(
  environment: EnvironmentBackdrop?,
  elevationNormalized: Float = 0f,
  dustPhase: Float = 0f,
  dustPhaseProvider: (() -> Float)? = null,
  showDust: Boolean = false,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val biomeProfile = remember(environment?.id, environment?.groundTintHex, environment?.atmosphereLabel) {
    resolveBiomeFxProfile(environment)
  }
  val shadow = remember(elevationNormalized) {
    computeContactShadowMetrics(elevationNormalized)
  }
  val dustPool = remember { BiomeDustPool(capacity = 8) }

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      val w = size.width
      val h = size.height
      val shadowW = w * 0.62f * shadow.widthFraction
      val shadowH = h * 0.10f
      drawOval(
        color = EnvironmentFxPalette.ContactShadowNavy.copy(alpha = shadow.alpha),
        topLeft = Offset((w - shadowW) * 0.5f, h * 0.87f),
        size = Size(shadowW, shadowH),
      )

      if (showDust) {
        val resolvedPhase = dustPhaseProvider?.invoke() ?: dustPhase
        val active = dustPool.populate(phase = resolvedPhase, count = 4)
        dustPool.drawInto(this, biomeProfile.dustColor, active)
      }
    }

    content()

    if (biomeProfile.isDarkEnvironment && biomeProfile.bounceRimColor != Color.Transparent) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val minDim = minOf(size.width, size.height)
        drawOval(
          color = biomeProfile.bounceRimColor,
          topLeft = Offset(size.width * 0.18f, size.height * 0.14f),
          size = Size(size.width * 0.64f, size.height * 0.72f),
          style = Stroke(width = (minDim * 0.03f).coerceAtLeast(1.5f)),
        )
      }
    }
  }
}
