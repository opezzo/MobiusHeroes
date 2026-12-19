package com.example.ui.vfx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class VortexParticleSeed(
  val armIndex: Int, // 0 or 1 (twin S-spiral arms)
  val radialU: Float, // 0.02..1.0
  val angularSpread: Float,
  val sizeScale: Float,
  val speedOffset: Float,
)

private val SpiralVortexSeeds: List<VortexParticleSeed> = List(164) { i ->
  val arm = i % 2
  val h1 = ((i * 59 + 17) % 101) / 101f
  val h2 = ((i * 31 + 23) % 89) / 89f
  val h3 = ((i * 47 + 7) % 79) / 79f
  // Bias slightly denser toward inner converging throat while sweeping out to full edges
  val radialU = 0.03f + (h1 * h1 * 0.65f + h1 * 0.35f) * 0.97f
  VortexParticleSeed(
    armIndex = arm,
    radialU = radialU,
    angularSpread = (h2 - 0.5f) * 0.62f,
    sizeScale = 0.0020f + h3 * 0.0036f,
    speedOffset = h3,
  )
}

private data class SphereDustSeed(
  val phi0: Float, // polar angle 0..PI
  val theta0: Float, // azimuth 0..2PI
  val swirlSpeed: Float,
  val sizeScale: Float,
  val brightness: Float,
)

private val StardustSphereSeeds: List<SphereDustSeed> = List(156) { i ->
  // Fibonacci sphere distribution for smooth, clumping-free 3D stardust coverage
  val goldenAngle = 2.3999632f
  val y = 1f - (i + 0.5f) / 156f * 2f
  val phi = kotlin.math.acos(y.coerceIn(-1f, 1f))
  val theta = (i * goldenAngle) % (PI * 2.0).toFloat()
  val h = ((i * 43 + 11) % 83) / 83f
  SphereDustSeed(
    phi0 = phi,
    theta0 = theta,
    swirlSpeed = 0.85f + h * 0.70f,
    sizeScale = 0.0024f + h * 0.0042f,
    brightness = 0.45f + h * 0.55f,
  )
}

private data class CascadePillarSeed(
  val xNorm: Float,
  val phaseOffset: Float,
  val heightScale: Float,
  val widthScale: Float,
  val speedMul: Float,
)

private val CascadePillarSeeds: List<CascadePillarSeed> = List(34) { i ->
  val h1 = ((i * 61 + 13) % 97) / 97f
  val h2 = ((i * 37 + 19) % 89) / 89f
  CascadePillarSeed(
    xNorm = (i + 0.5f) / 34f + (h1 - 0.5f) * 0.025f,
    phaseOffset = h1,
    heightScale = 0.16f + h2 * 0.24f,
    widthScale = 0.0045f + (i % 4) * 0.0022f,
    speedMul = 0.75f + h2 * 0.65f,
  )
}

private data class CascadeArcSeed(
  val startX: Float,
  val ctrlX: Float,
  val ctrlY: Float,
  val endX: Float,
  val phase: Float,
)

private val CascadeArcSeeds: List<CascadeArcSeed> = List(14) { i ->
  val h1 = ((i * 29 + 7) % 19) / 19f
  val h2 = ((i * 41 + 11) % 23) / 23f
  CascadeArcSeed(
    startX = -0.05f + h1 * 0.55f,
    ctrlX = 0.20f + h2 * 0.60f,
    ctrlY = 0.06f + (i % 5) * 0.14f,
    endX = 0.45f + h2 * 0.62f,
    phase = i * 0.47f,
  )
}

/**
 * Full-screen Effect #5 — Spiral Vortex Galaxy.
 * Rotating twin-arm S-spiral particle vortex converging into a bright central singularity point.
 */
internal fun DrawScope.drawSpiralVortexGalaxy(
  palette: GlassPalette,
  progress: Float,
  focalCenter: Offset,
) {
  val minDim = minOf(size.width, size.height).coerceAtLeast(1f)
  val maxDim = maxOf(size.width, size.height).coerceAtLeast(1f)
  val baseRotation = progress * (PI * 1.65).toFloat()
  val envelope = (0.55f + 0.45f * sin(progress * PI).toFloat()).coerceIn(0.42f, 1f)
  val maxArmRadius = maxDim * 0.68f

  // Twin-arm S-spiral particle stream flowing into/around the central pinch
  for (seed in SpiralVortexSeeds) {
    // Animate radial inward/outward shimmer smoothly while keeping full S-shape alive
    val flowU = (seed.radialU - progress * 0.35f + 1f) % 1f
    val r = flowU * maxArmRadius
    // Tight logarithmic twist near center opening into broad curved S-arms
    val armBase = if (seed.armIndex == 0) 0f else PI.toFloat()
    val twist = 2.65f * sqrt(flowU)
    val bandWidth = (0.14f + flowU * 0.85f) * seed.angularSpread
    val theta = armBase + baseRotation + twist + bandWidth

    val px = focalCenter.x + cos(theta) * r
    val py = focalCenter.y + sin(theta) * r
    val nearCoreBoost = (1f - flowU).coerceIn(0f, 1f)
    val alpha = (0.28f + nearCoreBoost * 0.72f) * envelope
    val dotR = (minDim * seed.sizeScale * (0.7f + nearCoreBoost * 0.8f)).coerceAtLeast(1.1f)
    val dotColor = when {
      flowU < 0.22f -> palette.flashWhite
      flowU < 0.56f -> palette.rimSpecular
      else -> palette.corePane
    }

    drawCircle(
      color = dotColor.copy(alpha = alpha.coerceIn(0f, 1f)),
      radius = dotR,
      center = Offset(px, py),
      blendMode = BlendMode.Screen,
    )
  }

  // Blazing twin-pinched central singularity core
  val coreR = (minDim * (0.065f + 0.025f * sin(progress * (PI * 4.0).toFloat()))).coerceAtLeast(10f)
  drawCircle(
    brush = Brush.radialGradient(
      0.0f to palette.flashWhite.copy(alpha = 0.98f * envelope),
      0.28f to palette.rimSpecular.copy(alpha = 0.72f * envelope),
      0.65f to palette.corePane.copy(alpha = 0.28f * envelope),
      1.0f to Color.Transparent,
      center = focalCenter,
      radius = coreR,
    ),
    radius = coreR,
    center = focalCenter,
    blendMode = BlendMode.Screen,
  )
}

/**
 * Full-screen Effect #6 — Stardust Orb Sphere.
 * A mesmerizing 3D spherical swarm of icy cyan-white stardust particles swirling rapidly over
 * a luminous glass sphere, accented by gliding white-hot crescent rim arcs and inner caustic wisps.
 */
internal fun DrawScope.drawStardustOrbSphere(
  palette: GlassPalette,
  progress: Float,
  focalCenter: Offset,
  reusablePath: Path,
) {
  val minDim = minOf(size.width, size.height).coerceAtLeast(1f)
  val introScale = (progress / 0.16f).coerceIn(0.25f, 1f)
  val orbRadius = (minDim * 0.37f * introScale).coerceAtLeast(16f)
  val envelope = (sin(progress * PI).toFloat() * 1.35f).coerceIn(0.35f, 1f)

  // Subtle spherical outer atmospheric aura
  drawCircle(
    brush = Brush.radialGradient(
      0.0f to palette.corePane.copy(alpha = 0.10f * envelope),
      0.72f to palette.rimSpecular.copy(alpha = 0.24f * envelope),
      0.92f to palette.flashWhite.copy(alpha = 0.18f * envelope),
      1.0f to Color.Transparent,
      center = focalCenter,
      radius = orbRadius * 1.18f,
    ),
    radius = orbRadius * 1.18f,
    center = focalCenter,
    blendMode = BlendMode.Screen,
  )

  // 3D-projected swirling stardust particles over spherical shell
  val rotY = progress * (PI * 2.4).toFloat()
  val tiltX = 0.35f + sin(progress * (PI * 2.0).toFloat()) * 0.25f
  val cosTilt = cos(tiltX)
  val sinTilt = sin(tiltX)

  for (seed in StardustSphereSeeds) {
    val theta = seed.theta0 + rotY * seed.swirlSpeed
    val phi = seed.phi0 + sin(progress * (PI * 2.0).toFloat() + seed.theta0) * 0.14f
    val sinPhi = sin(phi)
    val sx = sinPhi * cos(theta)
    val sy = cos(phi)
    val sz = sinPhi * sin(theta)

    // Apply subtle X-axis tilt
    val ry = sy * cosTilt - sz * sinTilt
    val rz = sy * sinTilt + sz * cosTilt // -1 (back) .. +1 (front)

    val depthFactor = ((rz + 1f) * 0.5f).coerceIn(0f, 1f)
    val px = focalCenter.x + sx * orbRadius
    val py = focalCenter.y + ry * orbRadius

    // Highlight particles along a moving diagonal glowing band across the sphere
    val bandGlow = abs(sin((sx + ry) * 2.8f + progress * 8f))
    val isRimEdge = (sx * sx + ry * ry) > 0.78f
    val dotColor = when {
      isRimEdge && depthFactor > 0.45f -> palette.flashWhite
      bandGlow > 0.78f -> palette.flashWhite
      depthFactor > 0.45f -> palette.rimSpecular
      else -> palette.corePane
    }
    val dotAlpha = (0.18f + depthFactor * 0.68f + if (isRimEdge) 0.18f else 0f).coerceIn(0f, 1f) * seed.brightness * envelope
    val dotR = (minDim * seed.sizeScale * (0.65f + depthFactor * 0.85f)).coerceAtLeast(1.1f)

    drawCircle(
      color = dotColor.copy(alpha = dotAlpha),
      radius = dotR,
      center = Offset(px, py),
      blendMode = BlendMode.Screen,
    )
  }

  // Gliding white-hot crescent rim arcs around the sphere's outer edge (matching reference 00:01..00:14)
  val arcBaseAngle = progress * (PI * 3.0).toFloat()
  val arcStroke = (minDim * 0.015f).coerceAtLeast(3.2f)
  for (arcIdx in 0 until 2) {
    val startA = arcBaseAngle + arcIdx * 2.85f
    val spanA = 0.85f + arcIdx * 0.35f
    reusablePath.reset()
    for (s in 0..14) {
      val a = startA + spanA * (s / 14f)
      val ax = focalCenter.x + cos(a) * orbRadius
      val ay = focalCenter.y + sin(a) * orbRadius
      if (s == 0) reusablePath.moveTo(ax, ay) else reusablePath.lineTo(ax, ay)
    }
    drawPath(
      path = reusablePath,
      color = palette.rimSpecular.copy(alpha = 0.62f * envelope),
      style = Stroke(width = arcStroke * 2.1f, cap = StrokeCap.Round),
      blendMode = BlendMode.Screen,
    )
    drawPath(
      path = reusablePath,
      color = palette.flashWhite.copy(alpha = 0.96f * envelope),
      style = Stroke(width = arcStroke, cap = StrokeCap.Round),
    )
  }

  // Swirling luminous inner flare wisp inside the orb
  val wispAngle = progress * (PI * 2.6).toFloat()
  val wispCenter = Offset(
    focalCenter.x + cos(wispAngle) * orbRadius * 0.34f,
    focalCenter.y + sin(wispAngle * 1.3f) * orbRadius * 0.28f,
  )
  val wispR = (orbRadius * 0.42f).coerceAtLeast(8f)
  drawCircle(
    brush = Brush.radialGradient(
      0.0f to palette.flashWhite.copy(alpha = 0.72f * envelope),
      0.42f to palette.rimSpecular.copy(alpha = 0.35f * envelope),
      1.0f to Color.Transparent,
      center = wispCenter,
      radius = wispR,
    ),
    radius = wispR,
    center = wispCenter,
    blendMode = BlendMode.Screen,
  )
}

/**
 * Full-screen Effect #7 — Golden Spark Cascade.
 * Rising glowing vertical light spears surging upward across the screen, interwoven with
 * delicate dotted parabolic spark trajectories and crisp 4-point diamond star glints.
 */
internal fun DrawScope.drawGoldenSparkCascade(
  palette: GlassPalette,
  progress: Float,
  reusablePath: Path,
) {
  val w = size.width.coerceAtLeast(1f)
  val h = size.height.coerceAtLeast(1f)
  val minDim = minOf(w, h)
  val envelope = (0.55f + 0.45f * sin(progress * PI).toFloat()).coerceIn(0.45f, 1f)
  val goldPrimary = palette.accentSpark
  val goldCopper = Color(0xFFD97925)

  // Pass 1: Woven dotted parabolic trajectories arching across the full viewport
  val dotRadius = (minDim * 0.0022f).coerceAtLeast(1.0f)
  for (arc in CascadeArcSeeds) {
    val p0x = arc.startX * w
    val p0y = h * 0.98f
    val p1x = arc.ctrlX * w
    val p1y = (arc.ctrlY + sin(progress * (PI * 2.0).toFloat() + arc.phase) * 0.04f) * h
    val p2x = arc.endX * w
    val p2y = h * 1.02f

    val dotsOnArc = 22
    for (d in 0..dotsOnArc) {
      val t = ((d.toFloat() / dotsOnArc) + progress * 0.25f) % 1f
      val inv = 1f - t
      val dx = inv * inv * p0x + 2f * inv * t * p1x + t * t * p2x
      val dy = inv * inv * p0y + 2f * inv * t * p1y + t * t * p2y
      val arcAlpha = (sin(t * PI).toFloat() * 0.46f * envelope).coerceIn(0f, 1f)
      drawCircle(
        color = goldCopper.copy(alpha = arcAlpha),
        radius = dotRadius,
        center = Offset(dx, dy),
        blendMode = BlendMode.Screen,
      )
    }
  }

  // Pass 2: Rising vertical golden light spears with hot luminous tips
  for (pillar in CascadePillarSeeds) {
    val cycle = (pillar.phaseOffset + progress * pillar.speedMul) % 1f
    val headY = h * (1.08f - cycle * 1.18f)
    val len = (h * pillar.heightScale).coerceAtLeast(16f)
    val tailY = headY + len
    val x = pillar.xNorm * w
    val strokeW = (minDim * pillar.widthScale).coerceAtLeast(2.2f)
    val alpha = (sin(cycle * PI).toFloat() * 0.95f * envelope).coerceIn(0f, 1f)
    if (alpha <= 0.02f) continue

    drawLine(
      brush = Brush.verticalGradient(
        0.0f to palette.flashWhite.copy(alpha = alpha),
        0.18f to goldPrimary.copy(alpha = alpha * 0.85f),
        0.65f to goldCopper.copy(alpha = alpha * 0.35f),
        1.0f to Color.Transparent,
        startY = headY,
        endY = tailY,
      ),
      start = Offset(x, headY),
      end = Offset(x, tailY),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
      blendMode = BlendMode.Screen,
    )

    // Bright spearhead tip flare
    drawCircle(
      color = palette.flashWhite.copy(alpha = alpha),
      radius = (strokeW * 0.85f).coerceAtLeast(1.8f),
      center = Offset(x, headY),
      blendMode = BlendMode.Screen,
    )
  }

  // Pass 3: Crisp 4-point star glints twinkling across the upper & mid screen
  for (s in 0 until 12) {
    val sx = (((s * 67 + 23) % 97) / 97f) * w
    val sy = (0.10f + ((s * 43 + 7) % 79) / 79f * 0.72f) * h
    val twinkle = abs(sin(progress * (PI * 4.0).toFloat() + s * 1.1f))
    if (twinkle < 0.25f) continue
    val starLen = (minDim * (0.014f + (s % 3) * 0.008f) * twinkle).coerceAtLeast(4f)
    val starColor = if (s % 3 == 0) palette.rimSpecular else goldPrimary

    reusablePath.reset()
    reusablePath.moveTo(sx, sy - starLen)
    reusablePath.lineTo(sx + starLen * 0.22f, sy - starLen * 0.22f)
    reusablePath.lineTo(sx + starLen, sy)
    reusablePath.lineTo(sx + starLen * 0.22f, sy + starLen * 0.22f)
    reusablePath.lineTo(sx, sy + starLen)
    reusablePath.lineTo(sx - starLen * 0.22f, sy + starLen * 0.22f)
    reusablePath.lineTo(sx - starLen, sy)
    reusablePath.lineTo(sx - starLen * 0.22f, sy - starLen * 0.22f)
    reusablePath.close()

    drawPath(
      path = reusablePath,
      color = starColor.copy(alpha = 0.88f * twinkle * envelope),
      blendMode = BlendMode.Screen,
    )
    drawCircle(
      color = palette.flashWhite.copy(alpha = 0.92f * twinkle * envelope),
      radius = (starLen * 0.20f).coerceAtLeast(1.2f),
      center = Offset(sx, sy),
    )
  }
}
