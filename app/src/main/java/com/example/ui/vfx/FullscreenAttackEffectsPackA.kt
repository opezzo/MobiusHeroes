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
import kotlin.math.hypot
import kotlin.math.sin

private data class BokehSparkSeed(
  val xNorm: Float,
  val yOffsetNorm: Float,
  val radiusScale: Float,
  val driftSpeed: Float,
  val twinklePhase: Float,
  val isLargeOrb: Boolean,
)

private val BokehDustSeeds: List<BokehSparkSeed> = List(74) { i ->
  val hash1 = ((i * 73 + 19) % 101) / 101f
  val hash2 = ((i * 41 + 7) % 97) / 97f
  val hash3 = ((i * 29 + 53) % 89) / 89f
  val isOrb = i < 14
  // Concentrate micro-sparks into a dense horizontal stream; let large bokeh orbs float wider
  val centered = (hash2 - 0.5f) * 2f
  val ySpread = if (isOrb) centered * 0.42f else centered * abs(centered) * 0.24f
  BokehSparkSeed(
    xNorm = hash1,
    yOffsetNorm = ySpread,
    radiusScale = if (isOrb) 0.032f + hash3 * 0.068f else 0.0028f + hash3 * 0.0055f,
    driftSpeed = if (isOrb) 0.14f + hash3 * 0.18f else 0.08f + hash3 * 0.14f,
    twinklePhase = (i * 1.17f),
    isLargeOrb = isOrb,
  )
}

private data class RibbonParticleSeed(
  val trailOffset: Float,
  val lateralSpread: Float,
  val driftAngle: Float,
  val sizeScale: Float,
  val colorBucket: Int,
)

private val CometRibbonSeeds: List<RibbonParticleSeed> = List(148) { i ->
  val u = i / 148f
  val h1 = ((i * 67 + 13) % 97) / 97f
  val h2 = ((i * 37 + 29) % 89) / 89f
  RibbonParticleSeed(
    trailOffset = u * 0.72f,
    lateralSpread = (h1 - 0.5f) * 2f,
    driftAngle = h2 * (PI * 2.0).toFloat(),
    sizeScale = 0.0026f + h2 * 0.0044f,
    colorBucket = i % 3,
  )
}

private data class PlexusNodeSeed(
  val baseX: Float,
  val baseY: Float,
  val orbitRx: Float,
  val orbitRy: Float,
  val phase: Float,
  val speedMul: Float,
  val depth: Float, // 0.35 (far) .. 1.0 (near)
)

private val PlexusNodeSeeds: List<PlexusNodeSeed> = List(20) { i ->
  val col = i % 5
  val row = i / 5
  val jx = (((i * 53 + 11) % 31) / 31f - 0.5f) * 0.16f
  val jy = (((i * 37 + 17) % 29) / 29f - 0.5f) * 0.16f
  val depth = 0.40f + ((i * 19 + 5) % 11) / 11f * 0.60f
  PlexusNodeSeed(
    baseX = (0.10f + col * 0.20f + jx).coerceIn(0.04f, 0.96f),
    baseY = (0.12f + row * 0.25f + jy).coerceIn(0.05f, 0.94f),
    orbitRx = 0.045f + (i % 4) * 0.015f,
    orbitRy = 0.040f + (i % 3) * 0.016f,
    phase = i * 0.92f,
    speedMul = if (i % 2 == 0) 1f else -1f,
    depth = depth,
  )
}

// Reusable scratch arrays for zero-allocation Plexus 2D node projection
private val PlexusPosX = FloatArray(PlexusNodeSeeds.size)
private val PlexusPosY = FloatArray(PlexusNodeSeeds.size)

/**
 * Full-screen Effect #2 — Bokeh Dust Stream.
 * Horizontal luminous river of shimmering golden micro-sparks layered with large
 * soft-focus depth-of-field bokeh orbs drifting smoothly across the viewport.
 */
internal fun DrawScope.drawBokehDustStream(
  palette: GlassPalette,
  progress: Float,
  focalCenter: Offset,
) {
  val minDim = minOf(size.width, size.height).coerceAtLeast(1f)
  val envelope = (sin(progress * PI).toFloat() * 1.15f).coerceIn(0.25f, 1f)
  val warmGold = palette.accentSpark
  val deepAmber = Color(0xFFB35400)

  // Soft horizontal golden atmospheric band glow centered near the hero focal height
  val bandHalfH = (size.height * 0.28f).coerceAtLeast(1f)
  drawRect(
    brush = Brush.verticalGradient(
      0.0f to Color.Transparent,
      0.35f to deepAmber.copy(alpha = 0.14f * envelope),
      0.50f to warmGold.copy(alpha = 0.20f * envelope),
      0.65f to deepAmber.copy(alpha = 0.12f * envelope),
      1.0f to Color.Transparent,
      startY = (focalCenter.y - bandHalfH).coerceAtLeast(0f),
      endY = (focalCenter.y + bandHalfH).coerceAtMost(size.height),
    ),
    blendMode = BlendMode.Screen,
  )

  // Pass 1: Large out-of-focus depth-of-field bokeh orbs drifting smoothly
  for (seed in BokehDustSeeds) {
    if (!seed.isLargeOrb) continue
    val wrappedX = ((seed.xNorm + progress * seed.driftSpeed) % 1.20f) - 0.10f
    val bobY = sin(progress * (PI * 2.0).toFloat() + seed.twinklePhase) * size.height * 0.025f
    val cx = wrappedX * size.width
    val cy = focalCenter.y + seed.yOffsetNorm * size.height + bobY
    val r = (minDim * seed.radiusScale).coerceAtLeast(8f)
    val pulse = 0.55f + 0.45f * sin(progress * (PI * 4.0).toFloat() + seed.twinklePhase)
    val orbColor = if (seed.twinklePhase.toInt() % 3 == 0) palette.rimSpecular else warmGold

    drawCircle(
      brush = Brush.radialGradient(
        0.0f to orbColor.copy(alpha = 0.30f * pulse * envelope),
        0.55f to orbColor.copy(alpha = 0.16f * pulse * envelope),
        0.86f to orbColor.copy(alpha = 0.08f * pulse * envelope),
        1.0f to Color.Transparent,
        center = Offset(cx, cy),
        radius = r,
      ),
      radius = r,
      center = Offset(cx, cy),
      blendMode = BlendMode.Screen,
    )
  }

  // Pass 2: Dense shimmering micro-spark river
  for (seed in BokehDustSeeds) {
    if (seed.isLargeOrb) continue
    val wrappedX = ((seed.xNorm + progress * seed.driftSpeed) % 1.08f) - 0.04f
    val waveY = sin(wrappedX * 7f + progress * 6f + seed.twinklePhase) * size.height * 0.016f
    val cx = wrappedX * size.width
    val cy = focalCenter.y + seed.yOffsetNorm * size.height + waveY
    val r = (minDim * seed.radiusScale).coerceAtLeast(1.2f)
    val twinkle = 0.35f + 0.65f * abs(sin(progress * (PI * 6.0).toFloat() + seed.twinklePhase))
    val sparkColor = when ((seed.twinklePhase * 10f).toInt() % 4) {
      0 -> palette.flashWhite
      1 -> palette.rimSpecular
      else -> warmGold
    }

    drawCircle(
      color = sparkColor.copy(alpha = 0.90f * twinkle * envelope),
      radius = r,
      center = Offset(cx, cy),
      blendMode = BlendMode.Screen,
    )
  }
}

/**
 * Full-screen Effect #3 — Comet Particle Ribbon.
 * Deep twinkling starfield + aerodynamic white-hot comet carving a sweeping S-curve from
 * bottom-right through center to top-left while trailing a billowing cyan-to-sapphire
 * particle ribbon that widens and disperses.
 */
internal fun DrawScope.drawCometParticleRibbon(
  palette: GlassPalette,
  progress: Float,
  reusablePath: Path,
) {
  val minDim = minOf(size.width, size.height).coerceAtLeast(1f)
  val w = size.width.coerceAtLeast(1f)
  val h = size.height.coerceAtLeast(1f)

  // Twinkling background starfield across entire screen
  for (i in 0 until 44) {
    val sx = (((i * 71 + 19) % 101) / 101f) * w
    val sy = (((i * 43 + 11) % 97) / 97f) * h
    val twinkle = 0.25f + 0.75f * abs(sin(progress * (PI * 4.0).toFloat() + i * 1.3f))
    val sr = (minDim * (0.0020f + (i % 3) * 0.0011f)).coerceAtLeast(1f)
    drawCircle(
      color = palette.flashWhite.copy(alpha = 0.52f * twinkle),
      radius = sr,
      center = Offset(sx, sy),
    )
  }

  // Comet head traverses S-curve over 0.04..0.72, ribbon lingers & disperses through 1.00
  val headT = ((progress - 0.03f) / 0.68f).coerceIn(0f, 1.35f)
  val disperseT = ((progress - 0.62f) / 0.38f).coerceIn(0f, 1f)
  val ribbonFade = (1f - disperseT * 0.86f).coerceIn(0f, 1f)

  // Trailing billowing particle ribbon
  for (seed in CometRibbonSeeds) {
    val sampleT = headT - seed.trailOffset
    if (sampleT < 0f || sampleT > 1.05f) continue

    val age = (headT - sampleT).coerceIn(0f, 1f)
    val curvePos = evaluateCometSCurve(sampleT.coerceIn(0f, 1f), w, h)
    val tangent = evaluateCometSCurve((sampleT + 0.02f).coerceIn(0f, 1f), w, h) - curvePos
    val tLen = hypot(tangent.x, tangent.y).coerceAtLeast(0.001f)
    val nx = -tangent.y / tLen
    val ny = tangent.x / tLen

    // Ribbon starts razor-tight behind the comet tip and billows outward as it ages
    val widthFactor = (0.006f + age * 0.105f + disperseT * 0.07f) * minDim
    val drift = age * minDim * 0.028f
    val px = curvePos.x + nx * seed.lateralSpread * widthFactor + cos(seed.driftAngle) * drift
    val py = curvePos.y + ny * seed.lateralSpread * widthFactor + sin(seed.driftAngle) * drift

    val particleColor = when {
      age < 0.10f -> palette.flashWhite
      age < 0.32f -> palette.rimSpecular
      age < 0.58f -> palette.corePane
      else -> palette.deepFacet
    }
    val ageAlpha = (1f - age * 0.82f).coerceIn(0.08f, 1f) * ribbonFade
    val pr = (minDim * seed.sizeScale * (1f + age * 0.5f)).coerceAtLeast(1.3f)

    drawCircle(
      color = particleColor.copy(alpha = 0.88f * ageAlpha),
      radius = pr,
      center = Offset(px, py),
      blendMode = BlendMode.Screen,
    )
  }

  // Razor-sharp white-hot curved comet lance at the leading tip while on-screen
  if (headT in 0.01f..1.04f) {
    val tipTailStart = (headT - 0.16f).coerceAtLeast(0f)
    reusablePath.reset()
    for (step in 0..10) {
      val st = (tipTailStart + (headT - tipTailStart) * (step / 10f)).coerceIn(0f, 1f)
      val pt = evaluateCometSCurve(st, w, h)
      if (step == 0) reusablePath.moveTo(pt.x, pt.y) else reusablePath.lineTo(pt.x, pt.y)
    }
    drawPath(
      path = reusablePath,
      color = palette.rimSpecular.copy(alpha = 0.55f),
      style = Stroke(width = (minDim * 0.022f).coerceAtLeast(4f), cap = StrokeCap.Round),
      blendMode = BlendMode.Screen,
    )
    drawPath(
      path = reusablePath,
      color = palette.flashWhite.copy(alpha = 0.96f),
      style = Stroke(width = (minDim * 0.0085f).coerceAtLeast(2f), cap = StrokeCap.Round),
    )

    val tipPos = evaluateCometSCurve(headT.coerceIn(0f, 1f), w, h)
    val glowR = (minDim * 0.045f).coerceAtLeast(10f)
    drawCircle(
      brush = Brush.radialGradient(
        0.0f to palette.flashWhite,
        0.4f to palette.rimSpecular.copy(alpha = 0.72f),
        1.0f to Color.Transparent,
        center = tipPos,
        radius = glowR,
      ),
      radius = glowR,
      center = tipPos,
      blendMode = BlendMode.Screen,
    )
  }
}

private fun evaluateCometSCurve(t: Float, w: Float, h: Float): Offset {
  // Cubic Bezier sweeping bottom-right -> high center-right -> dipping mid-left -> shooting top-left
  val p0x = w * 1.06f
  val p0y = h * 0.94f
  val p1x = w * 0.68f
  val p1y = h * 0.24f
  val p2x = w * 0.34f
  val p2y = h * 0.66f
  val p3x = -w * 0.06f
  val p3y = -h * 0.04f

  val u = 1f - t
  val uu = u * u
  val tt = t * t
  val x = uu * u * p0x + 3f * uu * t * p1x + 3f * u * tt * p2x + tt * t * p3x
  val y = uu * u * p0y + 3f * uu * t * p1y + 3f * u * tt * p2y + tt * t * p3y
  return Offset(x, y)
}

/**
 * Full-screen Effect #4 — Plexus Glass Mesh.
 * 3D-depth floating constellation of glowing vertex nodes linked by crisp thin wireframe edges
 * and translucent triangular glass facet panes beneath a soft top radial light source.
 */
internal fun DrawScope.drawPlexusGlassMesh(
  palette: GlassPalette,
  progress: Float,
  reusablePath: Path,
) {
  val w = size.width.coerceAtLeast(1f)
  val h = size.height.coerceAtLeast(1f)
  val minDim = minOf(w, h)
  val angleBase = progress * (PI * 2.0).toFloat()
  val envelope = (0.55f + 0.45f * sin(progress * PI).toFloat()).coerceIn(0.45f, 1f)

  // Soft top-center radial spotlight matching the monochrome glass-plexus reference
  val spotCenter = Offset(w * 0.50f, h * 0.02f)
  val spotRadius = (minDim * 0.68f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      0.0f to palette.flashWhite.copy(alpha = 0.26f * envelope),
      0.42f to palette.rimSpecular.copy(alpha = 0.12f * envelope),
      1.0f to Color.Transparent,
      center = spotCenter,
      radius = spotRadius,
    ),
    radius = spotRadius,
    center = spotCenter,
    blendMode = BlendMode.Screen,
  )

  // Compute current 2D projected positions into scratch arrays (zero allocation)
  val count = PlexusNodeSeeds.size
  for (i in 0 until count) {
    val node = PlexusNodeSeeds[i]
    val a = angleBase * node.speedMul + node.phase
    PlexusPosX[i] = (node.baseX + cos(a) * node.orbitRx) * w
    PlexusPosY[i] = (node.baseY + sin(a) * node.orbitRy) * h
  }

  val maxLinkDist = minDim * 0.44f
  val maxTriDist = minDim * 0.36f
  val edgeStroke = (minDim * 0.0022f).coerceAtLeast(0.9f)

  // Pass 1: Translucent glass triangular facet panes between nearby triples
  var triangleCount = 0
  for (i in 0 until count) {
    if (triangleCount >= 18) break
    val xi = PlexusPosX[i]
    val yi = PlexusPosY[i]
    for (j in i + 1 until count) {
      if (triangleCount >= 18) break
      val dij = hypot(PlexusPosX[j] - xi, PlexusPosY[j] - yi)
      if (dij > maxTriDist) continue
      for (k in j + 1 until count) {
        if (triangleCount >= 18) break
        val dik = hypot(PlexusPosX[k] - xi, PlexusPosY[k] - yi)
        if (dik > maxTriDist) continue
        val djk = hypot(PlexusPosX[k] - PlexusPosX[j], PlexusPosY[k] - PlexusPosY[j])
        if (djk > maxTriDist) continue

        val avgDepth = (PlexusNodeSeeds[i].depth + PlexusNodeSeeds[j].depth + PlexusNodeSeeds[k].depth) / 3f
        val proximity = 1f - (maxOf(dij, maxOf(dik, djk)) / maxTriDist)
        val facetAlpha = (0.08f + proximity * 0.22f) * avgDepth * envelope
        val facetColor = if ((i + j + k) % 2 == 0) palette.rimSpecular else palette.flashWhite

        reusablePath.reset()
        reusablePath.moveTo(xi, yi)
        reusablePath.lineTo(PlexusPosX[j], PlexusPosY[j])
        reusablePath.lineTo(PlexusPosX[k], PlexusPosY[k])
        reusablePath.close()

        drawPath(
          path = reusablePath,
          color = facetColor.copy(alpha = facetAlpha),
          blendMode = BlendMode.Screen,
        )
        triangleCount++
      }
    }
  }

  // Pass 2: Crisp wireframe lattice edges
  for (i in 0 until count) {
    val xi = PlexusPosX[i]
    val yi = PlexusPosY[i]
    val di = PlexusNodeSeeds[i].depth
    for (j in i + 1 until count) {
      val dist = hypot(PlexusPosX[j] - xi, PlexusPosY[j] - yi)
      if (dist > maxLinkDist) continue
      val proximity = 1f - (dist / maxLinkDist)
      val depthFactor = (di + PlexusNodeSeeds[j].depth) * 0.5f
      drawLine(
        color = palette.rimSpecular.copy(alpha = (0.48f * proximity * depthFactor * envelope).coerceIn(0f, 1f)),
        start = Offset(xi, yi),
        end = Offset(PlexusPosX[j], PlexusPosY[j]),
        strokeWidth = edgeStroke * (0.6f + depthFactor * 0.7f),
        blendMode = BlendMode.Screen,
      )
    }
  }

  // Pass 3: Luminous vertex nodes (depth-scaled soft halo + sharp white core)
  for (i in 0 until count) {
    val depth = PlexusNodeSeeds[i].depth
    val center = Offset(PlexusPosX[i], PlexusPosY[i])
    val haloR = (minDim * (0.008f + depth * 0.014f)).coerceAtLeast(3f)
    val coreR = (minDim * (0.0028f + depth * 0.0038f)).coerceAtLeast(1.4f)
    drawCircle(
      color = palette.rimSpecular.copy(alpha = 0.34f * depth * envelope),
      radius = haloR,
      center = center,
      blendMode = BlendMode.Screen,
    )
    drawCircle(
      color = palette.flashWhite.copy(alpha = 0.92f * depth * envelope),
      radius = coreR,
      center = center,
    )
  }
}
