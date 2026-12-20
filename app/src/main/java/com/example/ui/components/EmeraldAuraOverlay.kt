package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.ui.animation.rememberSpriteAtlas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Chaos Emerald aura overlay rendered behind/around character sprites across gameplay,
 * roster, progression, and idle showcases.
 *
 * Combines radial energy pulse, orbital refraction rings, Crimson Chaos Control warp arcs,
 * and an orbiting HD optical glass Chaos Emerald rendered from [ChaosEmeraldGlassAtlas].
 * Never alters sprite clipping frames, simulation hitboxes, collision, or camera framing.
 */
@Composable
fun EmeraldAuraOverlay(
  aura: EmeraldAuraSpec?,
  spriteSize: Dp,
  characterId: String,
  modifier: Modifier = Modifier,
  animate: Boolean = true,
) {
  if (aura == null) return

  val primary = Color(aura.primaryColorHex)
  val secondary = Color(aura.secondaryColorHex)
  val isCrimsonChaosControl = aura.auraEffectId == ChaosEmeraldCatalog.AURA_EFFECT_SHADOW_CHAOS_CONTROL
  val isSonicGreenResonance = aura.auraEffectId == ChaosEmeraldCatalog.AURA_EFFECT_SONIC_GREEN
  val emeraldColor = aura.emeraldColor
  val loadedEmeraldAtlas = if (emeraldColor != null) {
    rememberSpriteAtlas(ChaosEmeraldGlassAtlas.ATLAS_RESOURCE_NAME)
  } else {
    null
  }
  val emeraldAtlasBitmap = loadedEmeraldAtlas?.bitmap?.takeIf {
    ChaosEmeraldGlassAtlas.isValidAtlasBitmap(it)
  }

  val orbitPhase: Float
  val pulse: Float
  if (animate) {
    val infiniteTransition = rememberInfiniteTransition(label = "emerald_aura_$characterId")
    val animatedOrbit by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = if (isCrimsonChaosControl) 1350 else 1900, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "emerald_aura_orbit_$characterId",
    )
    val animatedPulse by infiniteTransition.animateFloat(
      initialValue = 0.85f,
      targetValue = 1.12f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = if (isCrimsonChaosControl) 720 else 1050, easing = LinearEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "emerald_aura_pulse_$characterId",
    )
    orbitPhase = animatedOrbit
    pulse = animatedPulse
  } else {
    orbitPhase = 0.86f
    pulse = 0.96f
  }

  val colorTag = emeraldColor?.name?.lowercase() ?: "custom"
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(spriteSize)
      .testTag("emerald_aura_${characterId}_$colorTag")
      .semantics {
        contentDescription = buildString {
          append("${emeraldColor?.colorName ?: "Chaos"} Emerald procedural aura")
          if (isCrimsonChaosControl) append(" (Chaos Control Crimson)")
          else if (isSonicGreenResonance) append(" (Sonic Resonance)")
        }
      },
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.52f
      val baseRadius = size.minDimension * 0.44f * pulse * aura.intensity.coerceIn(0.85f, 1.4f)

      // Soft translucent glow halo
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            secondary.copy(alpha = if (isCrimsonChaosControl) 0.34f else 0.24f),
            primary.copy(alpha = 0.14f),
            Color.Transparent,
          ),
          center = Offset(cx, cy),
          radius = baseRadius,
        ),
        radius = baseRadius,
        center = Offset(cx, cy),
      )

      // Inner orbital energy ring
      drawCircle(
        color = primary.copy(alpha = if (isCrimsonChaosControl) 0.65f else 0.48f),
        radius = baseRadius * 0.72f,
        center = Offset(cx, cy),
        style = Stroke(width = if (isCrimsonChaosControl) 2.4f else 1.8f),
      )

      // Crimson Chaos Control distinct spatial distortion arcs around Shadow
      if (isCrimsonChaosControl) {
        drawCircle(
          color = Color(0xFFFF1744).copy(alpha = 0.55f),
          radius = baseRadius * 0.90f,
          center = Offset(cx, cy),
          style = Stroke(width = 2.0f),
        )
        for (arcIdx in 0..2) {
          val theta = ((orbitPhase + arcIdx / 3f) * 2f * PI).toFloat()
          val r1 = baseRadius * 0.58f
          val r2 = baseRadius * 0.96f
          val x1 = cx + cos(theta) * r1
          val y1 = cy + sin(theta) * r1
          val x2 = cx + cos(theta + 0.35f) * r2
          val y2 = cy + sin(theta + 0.35f) * r2
          drawLine(
            color = Color(0xFFFF4057).copy(alpha = 0.78f),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round,
          )
        }
      }

      // Orbiting Chaos Emerald diamond motes
      val moteCount = if (isCrimsonChaosControl || isSonicGreenResonance) 4 else 3
      for (i in 0 until moteCount) {
        val angle = ((orbitPhase + i.toFloat() / moteCount.toFloat()) * 2f * PI).toFloat()
        val rx = cx + cos(angle) * baseRadius * 0.78f
        val ry = cy + sin(angle) * baseRadius * 0.52f
        val d = (size.minDimension * 0.065f).coerceAtLeast(3f)
        val diamond = Path().apply {
          moveTo(rx, ry - d)
          lineTo(rx + d * 0.75f, ry)
          lineTo(rx, ry + d)
          lineTo(rx - d * 0.75f, ry)
          close()
        }
        drawPath(diamond, color = secondary.copy(alpha = 0.88f))
      }

      // Orbiting HD optical glass Chaos Emerald satellite
      if (emeraldColor != null) {
        val gemAngle = (orbitPhase * 2f * PI).toFloat()
        val gemOrbitX = cx + cos(gemAngle) * baseRadius * 0.82f
        val gemOrbitY = cy + sin(gemAngle) * baseRadius * 0.50f - size.minDimension * 0.06f
        val gemSize = (size.minDimension * 0.30f).coerceIn(14f, 44f)
        drawHdGlassChaosEmerald(
          color = emeraldColor,
          atlasBitmap = emeraldAtlasBitmap,
          center = Offset(gemOrbitX, gemOrbitY),
          drawSize = gemSize,
          showGlow = true,
          sheenProgress = if (animate) orbitPhase else -1f,
          alpha = 0.96f,
        )
      }
    }
  }
}
