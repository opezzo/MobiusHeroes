package com.example.ui.vfx

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen cinematic attack overlay layers designed to composite cleanly
 * with [GlassVfxStageContainer] for Ultimate and signature move immersion.
 *
 * Extensible as additional reference VFX clips are supplied.
 */
enum class FullscreenAttackEffectKind(val label: String) {
  NONE("FX Off"),
  ORBITAL_STARBURST_CAGE("Orbital Cage"),
  BOKEH_DUST_STREAM("Bokeh Dust"),
  COMET_PARTICLE_RIBBON("Comet Ribbon"),
  PLEXUS_GLASS_MESH("Plexus Mesh"),
  SPIRAL_VORTEX_GALAXY("Spiral Vortex"),
  STARDUST_ORB_SPHERE("Stardust Orb"),
  GOLDEN_SPARK_CASCADE("Spark Cascade"),
  ;

  fun next(): FullscreenAttackEffectKind {
    val all = entries
    return all[(ordinal + 1) % all.size]
  }
}

/**
 * Precomputed tilted 3D-projected ellipse descriptor for zero-allocation orbital drawing.
 */
private data class OrbitalRingSpec(
  val tiltRad: Float,
  val ySquash: Float,
  val speedMul: Float,
  val phaseOffsetRad: Float,
  val radiusScale: Float,
  val usesWarmTail: Boolean,
)

private val DefaultOrbitalRings = listOf(
  OrbitalRingSpec(tiltRad = 0.22f, ySquash = 0.42f, speedMul = 1.15f, phaseOffsetRad = 0.0f, radiusScale = 0.96f, usesWarmTail = true),
  OrbitalRingSpec(tiltRad = 1.12f, ySquash = 0.48f, speedMul = -1.25f, phaseOffsetRad = 1.05f, radiusScale = 0.92f, usesWarmTail = false),
  OrbitalRingSpec(tiltRad = 2.04f, ySquash = 0.36f, speedMul = 1.32f, phaseOffsetRad = 2.10f, radiusScale = 1.00f, usesWarmTail = true),
  OrbitalRingSpec(tiltRad = -0.68f, ySquash = 0.56f, speedMul = -1.10f, phaseOffsetRad = 3.15f, radiusScale = 0.88f, usesWarmTail = false),
  OrbitalRingSpec(tiltRad = 0.68f, ySquash = 0.30f, speedMul = 1.40f, phaseOffsetRad = 4.20f, radiusScale = 0.98f, usesWarmTail = true),
  OrbitalRingSpec(tiltRad = 1.58f, ySquash = 0.50f, speedMul = -1.18f, phaseOffsetRad = 5.25f, radiusScale = 0.90f, usesWarmTail = false),
)

/**
 * Full-screen cinematic attack layer that composites seamlessly beneath and over
 * the beveled-glass VFX stage without blocking touch controls.
 *
 * Supports all 7 reference-matched cinematic overlays:
 * - [FullscreenAttackEffectKind.ORBITAL_STARBURST_CAGE]: 3D gyroscopic orbital cage + starburst core
 * - [FullscreenAttackEffectKind.BOKEH_DUST_STREAM]: luminous horizontal spark river + soft bokeh orbs
 * - [FullscreenAttackEffectKind.COMET_PARTICLE_RIBBON]: S-curve white-hot comet + billowing ribbon
 * - [FullscreenAttackEffectKind.PLEXUS_GLASS_MESH]: 3D constellation wireframe + glass triangular facets
 * - [FullscreenAttackEffectKind.SPIRAL_VORTEX_GALAXY]: rotating twin-arm S-spiral particle vortex
 * - [FullscreenAttackEffectKind.STARDUST_ORB_SPHERE]: swirling 3D spherical stardust orb + rim arcs
 * - [FullscreenAttackEffectKind.GOLDEN_SPARK_CASCADE]: rising light spears + dotted parabolic arcs
 */
@Composable
fun FullscreenAttackOverlay(
  effectKind: FullscreenAttackEffectKind,
  palette: GlassPalette = SonicGlassPalette,
  progress: Float,
  focalYFraction: Float = 0.42f,
  modifier: Modifier = Modifier,
) {
  if (effectKind == FullscreenAttackEffectKind.NONE) return
  val reusablePath = remember { Path() }

  Canvas(modifier = modifier) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val focalCenter = Offset(size.width * 0.50f, size.height * focalYFraction)
    when (effectKind) {
      FullscreenAttackEffectKind.ORBITAL_STARBURST_CAGE -> {
        drawOrbitalStarburstCage(
          palette = palette,
          progress = clampedProgress,
          focalCenter = focalCenter,
          reusablePath = reusablePath,
        )
      }
      FullscreenAttackEffectKind.BOKEH_DUST_STREAM -> {
        drawBokehDustStream(
          palette = palette,
          progress = clampedProgress,
          focalCenter = focalCenter,
        )
      }
      FullscreenAttackEffectKind.COMET_PARTICLE_RIBBON -> {
        drawCometParticleRibbon(
          palette = palette,
          progress = clampedProgress,
          reusablePath = reusablePath,
        )
      }
      FullscreenAttackEffectKind.PLEXUS_GLASS_MESH -> {
        drawPlexusGlassMesh(
          palette = palette,
          progress = clampedProgress,
          reusablePath = reusablePath,
        )
      }
      FullscreenAttackEffectKind.SPIRAL_VORTEX_GALAXY -> {
        drawSpiralVortexGalaxy(
          palette = palette,
          progress = clampedProgress,
          focalCenter = focalCenter,
        )
      }
      FullscreenAttackEffectKind.STARDUST_ORB_SPHERE -> {
        drawStardustOrbSphere(
          palette = palette,
          progress = clampedProgress,
          focalCenter = focalCenter,
          reusablePath = reusablePath,
        )
      }
      FullscreenAttackEffectKind.GOLDEN_SPARK_CASCADE -> {
        drawGoldenSparkCascade(
          palette = palette,
          progress = clampedProgress,
          reusablePath = reusablePath,
        )
      }
      FullscreenAttackEffectKind.NONE -> Unit
    }
  }
}

private fun DrawScope.drawOrbitalStarburstCage(
  palette: GlassPalette,
  progress: Float,
  focalCenter: Offset,
  reusablePath: Path,
) {
  val minDim = minOf(size.width, size.height)
  val maxDim = maxOf(size.width, size.height)
  val baseRadius = minDim * 0.36f
  val warmTrailColor = Color(0xFFFF4D38)
  val solarCoreColor = palette.accentSpark

  // Subtle cinematic vignette deepening so bright orbital trails & glass rims pop across the whole screen
  val vignetteAlpha = (sin(progress * PI).toFloat() * 0.36f).coerceIn(0f, 0.36f)
  if (vignetteAlpha > 0.01f) {
    drawRect(
      brush = Brush.radialGradient(
        0.0f to Color.Transparent,
        0.55f to palette.deepFacet.copy(alpha = vignetteAlpha * 0.45f),
        1.0f to Color(0xFF040814).copy(alpha = vignetteAlpha),
        center = focalCenter,
        radius = maxDim * 0.72f,
      ),
    )
  }

  // Beat 1: Full-screen curved comet entry arcs streaking from outer edges toward center (0.00..0.30)
  if (progress < 0.34f) {
    val entryT = (progress / 0.34f).coerceIn(0f, 1f)
    val entryAlpha = (1f - entryT * 0.65f).coerceIn(0f, 1f)
    for (i in DefaultOrbitalRings.indices) {
      val angle = (i * (PI * 2.0 / DefaultOrbitalRings.size) + 0.4).toFloat()
      val startPt = Offset(
        focalCenter.x + cos(angle) * maxDim * 0.78f,
        focalCenter.y + sin(angle) * maxDim * 0.78f,
      )
      val ctrlPt = Offset(
        focalCenter.x + cos(angle + 0.55f) * minDim * 0.48f,
        focalCenter.y + sin(angle + 0.55f) * minDim * 0.48f,
      )
      val endPt = Offset(
        focalCenter.x + cos(angle + 1.15f) * baseRadius * (1.25f - entryT * 0.35f),
        focalCenter.y + sin(angle + 1.15f) * baseRadius * (1.25f - entryT * 0.35f),
      )

      val headX = quadBezier(startPt.x, ctrlPt.x, endPt.x, entryT)
      val headY = quadBezier(startPt.y, ctrlPt.y, endPt.y, entryT)
      val tailStart = (entryT - 0.35f).coerceAtLeast(0f)

      reusablePath.reset()
      for (step in 0..8) {
        val st = tailStart + (entryT - tailStart) * (step / 8f)
        val px = quadBezier(startPt.x, ctrlPt.x, endPt.x, st)
        val py = quadBezier(startPt.y, ctrlPt.y, endPt.y, st)
        if (step == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
      }

      val glowColor = if (i % 2 == 0) warmTrailColor else palette.rimSpecular
      drawPath(
        path = reusablePath,
        color = glowColor.copy(alpha = 0.48f * entryAlpha),
        style = Stroke(width = (minDim * 0.016f).coerceAtLeast(3f), cap = StrokeCap.Round),
      )
      drawPath(
        path = reusablePath,
        color = palette.flashWhite.copy(alpha = 0.92f * entryAlpha),
        style = Stroke(width = (minDim * 0.006f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
      )
      drawCircle(
        color = glowColor.copy(alpha = 0.65f * entryAlpha),
        radius = (minDim * 0.022f).coerceAtLeast(5f),
        center = Offset(headX, headY),
      )
      drawCircle(
        color = palette.flashWhite.copy(alpha = entryAlpha),
        radius = (minDim * 0.010f).coerceAtLeast(2.5f),
        center = Offset(headX, headY),
      )
    }
  }

  // Beat 2: 3D-Tilted Gyroscopic Orbital Energy Cage (0.18..0.78)
  if (progress in 0.16f..0.80f) {
    val cageBuild = ((progress - 0.16f) / 0.24f).coerceIn(0f, 1f)
    val cageFade = if (progress > 0.66f) (1f - (progress - 0.66f) / 0.14f).coerceIn(0f, 1f) else 1f
    val cageExpand = if (progress > 0.64f) 1f + ((progress - 0.64f) / 0.16f) * 0.28f else 0.72f + cageBuild * 0.28f
    val cageAlpha = cageBuild * cageFade

    val ringStroke = (minDim * 0.0055f).coerceAtLeast(1.4f)
    val glowStroke = ringStroke * 3.0f

    for (ring in DefaultOrbitalRings) {
      val rx = baseRadius * ring.radiusScale * cageExpand
      val ry = rx * ring.ySquash
      val cosT = cos(ring.tiltRad)
      val sinT = sin(ring.tiltRad)

      // Draw complete crisp tilted orbital ring
      reusablePath.reset()
      val segments = 36
      for (s in 0..segments) {
        val theta = (s.toFloat() / segments.toFloat()) * (PI * 2.0).toFloat()
        val lx = cos(theta) * rx
        val ly = sin(theta) * ry
        val px = focalCenter.x + lx * cosT - ly * sinT
        val py = focalCenter.y + lx * sinT + ly * cosT
        if (s == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
      }
      reusablePath.close()

      val trailTint = if (ring.usesWarmTail) warmTrailColor else palette.rimSpecular
      drawPath(
        path = reusablePath,
        color = trailTint.copy(alpha = 0.24f * cageAlpha),
        style = Stroke(width = glowStroke),
      )
      drawPath(
        path = reusablePath,
        color = palette.flashWhite.copy(alpha = 0.80f * cageAlpha),
        style = Stroke(width = ringStroke),
      )

      // High-speed glowing comet node orbiting along this tilted ring
      val cometAngle = ring.phaseOffsetRad + progress * ring.speedMul * (PI * 4.5).toFloat()
      val clx = cos(cometAngle) * rx
      val cly = sin(cometAngle) * ry
      val cometPos = Offset(
        focalCenter.x + clx * cosT - cly * sinT,
        focalCenter.y + clx * sinT + cly * cosT,
      )
      drawCircle(
        color = trailTint.copy(alpha = 0.56f * cageAlpha),
        radius = (minDim * 0.026f).coerceAtLeast(6f),
        center = cometPos,
        blendMode = BlendMode.Screen,
      )
      drawCircle(
        color = palette.flashWhite.copy(alpha = 0.96f * cageAlpha),
        radius = (minDim * 0.012f).coerceAtLeast(3f),
        center = cometPos,
      )
    }
  }

  // Beat 3 & 4: Blazing Starburst Core Ignition + Lens Flare + Starfield Detonation (0.48..1.00)
  if (progress >= 0.46f) {
    val flareT = ((progress - 0.46f) / 0.54f).coerceIn(0f, 1f)
    val peakCurve = if (flareT < 0.36f) {
      (flareT / 0.36f)
    } else {
      (1f - (flareT - 0.36f) / 0.64f * 0.72f).coerceIn(0.18f, 1f)
    }

    // Soft radial golden/accent core halo
    val haloRadius = minDim * (0.14f + peakCurve * 0.34f)
    drawCircle(
      brush = Brush.radialGradient(
        0.0f to palette.flashWhite.copy(alpha = 0.95f * peakCurve),
        0.22f to solarCoreColor.copy(alpha = 0.82f * peakCurve),
        0.55f to warmTrailColor.copy(alpha = 0.34f * peakCurve),
        1.0f to Color.Transparent,
        center = focalCenter,
        radius = haloRadius,
      ),
      radius = haloRadius,
      center = focalCenter,
      blendMode = BlendMode.Screen,
    )

    // 10-ray anisotropic starburst spikes
    val rayCount = 10
    val rayStroke = (minDim * 0.008f).coerceAtLeast(1.8f)
    for (r in 0 until rayCount) {
      val a = (r * (PI * 2.0 / rayCount) + flareT * 0.35).toFloat()
      val rayLen = minDim * (if (r % 2 == 0) 0.42f else 0.24f) * peakCurve
      val end = Offset(focalCenter.x + cos(a) * rayLen, focalCenter.y + sin(a) * rayLen)
      drawLine(
        brush = Brush.linearGradient(
          colors = listOf(
            palette.flashWhite.copy(alpha = 0.90f * peakCurve),
            solarCoreColor.copy(alpha = 0.55f * peakCurve),
            Color.Transparent,
          ),
          start = focalCenter,
          end = end,
        ),
        start = focalCenter,
        end = end,
        strokeWidth = rayStroke,
        cap = StrokeCap.Round,
        blendMode = BlendMode.Screen,
      )
    }

    // Subtle horizontal anamorphic lens-flare ring artifact on left/right axis (matching reference 00:08–00:13)
    val lensOffset = minDim * (0.28f + flareT * 0.08f)
    drawCircle(
      color = solarCoreColor.copy(alpha = 0.26f * peakCurve),
      radius = minDim * 0.055f,
      center = Offset(focalCenter.x - lensOffset, focalCenter.y + minDim * 0.015f),
      style = Stroke(width = (minDim * 0.012f).coerceAtLeast(2f)),
      blendMode = BlendMode.Screen,
    )
    drawCircle(
      color = palette.rimSpecular.copy(alpha = 0.22f * peakCurve),
      radius = minDim * 0.032f,
      center = Offset(focalCenter.x + lensOffset * 0.72f, focalCenter.y - minDim * 0.01f),
      blendMode = BlendMode.Screen,
    )

    // Beat 4: Starfield spark burst dispersing across the full screen after detonation (0.64..1.00)
    if (progress >= 0.62f) {
      val starT = ((progress - 0.62f) / 0.38f).coerceIn(0f, 1f)
      val starAlpha = (1f - starT * 0.75f).coerceIn(0f, 1f)
      val starCount = 24
      for (s in 0 until starCount) {
        val a = (s * 2.39996f) + starT * 0.4f // Golden-angle distribution across full screen
        val dist = minDim * (0.12f + ((s % 7) * 0.075f) + starT * 0.44f)
        val sx = focalCenter.x + cos(a) * dist
        val sy = focalCenter.y + sin(a) * dist * 1.15f
        val sr = (minDim * (0.004f + (s % 3) * 0.002f)).coerceAtLeast(1.4f)
        val starColor = when (s % 3) {
          0 -> palette.flashWhite
          1 -> palette.rimSpecular
          else -> solarCoreColor
        }
        drawCircle(
          color = starColor.copy(alpha = starAlpha * 0.85f),
          radius = sr,
          center = Offset(sx, sy),
        )
      }
    }
  }
}

private fun quadBezier(p0: Float, p1: Float, p2: Float, t: Float): Float {
  val inv = 1f - t
  return inv * inv * p0 + 2f * inv * t * p1 + t * t * p2
}
