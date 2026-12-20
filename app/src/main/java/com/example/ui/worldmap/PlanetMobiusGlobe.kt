package com.example.ui.worldmap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusLocationCatalog
import com.example.domain.world.ResolvedMobiusLocation
import com.example.ui.theme.MobiusLightPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Interactive rotatable Planet Mobius centerpiece rendered with:
 * - True-orthographic vertical strip projection of `img_planet_mobius_map` (HD pixel-art)
 *   aligned mathematically with every marker's geographic `(lat, lon)` anchor.
 * - Atmospheric halo, directional sunlit shading, subtle drifting cloud bands, and
 *   holographic orbital boundary ring separating off-world exclusions.
 * - Smooth horizontal swipe rotation with exponential decay settling, while keeping
 *   marker selection forgiving (`48.dp` accessible nodes) and decoupled from drag gestures.
 */
@Composable
fun PlanetMobiusGlobe(
  locations: List<ResolvedMobiusLocation>,
  selectedLocationId: String?,
  centerLonDeg: Float,
  onRotationSettled: (Float) -> Unit,
  onSelectLocation: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val mapTexture = ImageBitmap.imageResource(id = R.drawable.img_planet_mobius_map)
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val rotationAnim = remember { Animatable(centerLonDeg) }
  var isDragging by remember { mutableStateOf(false) }
  var lastExternallySetLon by remember { mutableFloatStateOf(centerLonDeg) }

  // Sync external focus requests (e.g., tapping a location chip/row below the globe)
  LaunchedEffect(centerLonDeg) {
    if (!isDragging && abs(PlanetProjection.shortestLongitudeDelta(lastExternallySetLon, centerLonDeg)) > 0.5f) {
      lastExternallySetLon = centerLonDeg
      val delta = PlanetProjection.shortestLongitudeDelta(rotationAnim.value, centerLonDeg)
      rotationAnim.animateTo(
        targetValue = rotationAnim.value + delta,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.85f),
      )
    }
  }

  val currentLonDeg = PlanetProjection.normalizeLongitude(rotationAnim.value)
  val currentLocations by rememberUpdatedState(locations)
  val currentOnSelect by rememberUpdatedState(onSelectLocation)
  val currentOnSettled by rememberUpdatedState(onRotationSettled)

  // Subtle living atmosphere pulse and slow cloud drift
  val infinite = rememberInfiniteTransition(label = "planet_atmosphere")
  val cloudPhase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 28000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "cloud_drift",
  )
  val pulsePhase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2400, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "selected_pulse",
  )

  val tapSlopPx = with(density) { 12.dp.toPx() }
  val hitRadiusPx = with(density) { 38.dp.toPx() }

  BoxWithConstraints(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .background(
        Brush.radialGradient(
          colors = listOf(Color(0xFFCDEEFF), Color(0xFFEAF7FF), Color(0xFFF6FBFF)),
        ),
      )
      .border(1.25.dp, MobiusLightPalette.SkyBlue.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
      .testTag("planet_mobius_globe"),
  ) {
    val wPx = constraints.maxWidth.toFloat()
    val hPx = constraints.maxHeight.toFloat()
    val centerX = wPx * 0.5f
    val centerY = hPx * 0.51f
    val radiusPx = (minOf(wPx, hPx) * 0.42f).coerceAtLeast(48f)

    // Precompute marker projections for both rendering and forgiving tap hit testing
    val projectedMarkers = remember(locations, currentLonDeg, centerX, centerY, radiusPx) {
      locations.map { loc ->
        loc to PlanetProjection.project(
          anchor = loc.definition.anchor,
          centerLonDeg = currentLonDeg,
          centerLatDeg = MobiusLocationCatalog.DEFAULT_CENTER_LAT_DEG,
          centerX = centerX,
          centerY = centerY,
          radiusPx = radiusPx,
        )
      }
    }
    val currentProjected by rememberUpdatedState(projectedMarkers)

    // Single unified gesture layer: horizontal drag rotates globe + exponential settle;
    // short tap selects the nearest visible marker with generous hit radius.
    Box(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(radiusPx) {
          val decay = exponentialDecay<Float>(frictionMultiplier = 1.65f)
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            scope.launch { rotationAnim.stop() }
            val startPos = down.position
            var totalDragX = 0f
            var totalDist = 0f
            var draggingHorizontally = false
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)

            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              tracker.addPosition(change.uptimeMillis, change.position)
              val delta = change.positionChange()
              totalDragX += delta.x
              totalDist += hypot(delta.x, delta.y)

              if (!draggingHorizontally && abs(totalDragX) > tapSlopPx) {
                val verticalTravel = abs(change.position.y - startPos.y)
                if (abs(totalDragX) >= verticalTravel * 0.7f) {
                  draggingHorizontally = true
                  isDragging = true
                }
              }

              if (draggingHorizontally) {
                change.consume()
                val lonDelta = PlanetProjection.dragDeltaToLongitudeDelta(
                  dragDeltaX = delta.x,
                  globeRadiusPx = radiusPx,
                  sensitivity = 1.05f,
                )
                val target = rotationAnim.value + lonDelta
                scope.launch {
                  rotationAnim.snapTo(target)
                }
              }

              if (!change.pressed) {
                break
              }
            }

            if (draggingHorizontally) {
              val velocityPxPerSec = tracker.calculateVelocity().x
              val velocityDegPerSec = PlanetProjection.dragDeltaToLongitudeDelta(
                dragDeltaX = velocityPxPerSec,
                globeRadiusPx = radiusPx,
                sensitivity = 0.85f,
              ).coerceIn(-280f, 280f)
              scope.launch {
                try {
                  rotationAnim.animateDecay(velocityDegPerSec, decay)
                } finally {
                  isDragging = false
                  val settled = PlanetProjection.normalizeLongitude(rotationAnim.value)
                  lastExternallySetLon = settled
                  currentOnSettled(settled)
                }
              }
            } else if (PlanetProjection.isTapGesture(totalDist, tapSlopPx)) {
              val hitId = PlanetProjection.findNearestMarker(
                tapX = startPos.x,
                tapY = startPos.y,
                projected = currentProjected.map { it.first.id to it.second },
                hitRadiusPx = hitRadiusPx,
              )
              if (hitId != null && currentLocations.any { it.id == hitId }) {
                currentOnSelect(hitId)
              }
            }
          }
        },
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        // Subtle holographic grid backdrop
        val gridStep = 40f
        var gx = 0f
        while (gx < size.width) {
          drawLine(
            color = MobiusLightPalette.SkyBlue.copy(alpha = 0.14f),
            start = Offset(gx, 0f),
            end = Offset(gx, size.height),
            strokeWidth = 1f,
          )
          gx += gridStep
        }
        var gy = 0f
        while (gy < size.height) {
          drawLine(
            color = MobiusLightPalette.SkyBlue.copy(alpha = 0.14f),
            start = Offset(0f, gy),
            end = Offset(size.width, gy),
            strokeWidth = 1f,
          )
          gy += gridStep
        }

        // Outer soft atmospheric aura
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              Color(0xFF4CC9FF).copy(alpha = 0.42f),
              Color(0xFF9BE7FF).copy(alpha = 0.16f),
              Color.Transparent,
            ),
            center = Offset(centerX, centerY),
            radius = radiusPx * 1.38f,
          ),
          radius = radiusPx * 1.38f,
          center = Offset(centerX, centerY),
        )

        // Subtle orbital ring signifying off-world destinations are excluded from this globe
        drawCircle(
          color = MobiusLightPalette.ElectricBlue.copy(alpha = 0.22f),
          radius = radiusPx * 1.15f,
          center = Offset(centerX, centerY),
          style = Stroke(
            width = 1.6f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
          ),
        )

        // Clip interior to the Planet Mobius sphere
        val spherePath = Path().apply {
          addOval(
            androidx.compose.ui.geometry.Rect(
              left = centerX - radiusPx,
              top = centerY - radiusPx,
              right = centerX + radiusPx,
              bottom = centerY + radiusPx,
            ),
          )
        }

        clipPath(spherePath) {
          // Deep ocean base fallback behind texture slices
          drawCircle(
            color = Color(0xFF0E6BD8),
            radius = radiusPx,
            center = Offset(centerX, centerY),
          )

          // Orthographic vertical-slice mapping of the equirectangular HD pixel-art texture
          // Matches PlanetProjection longitude math (x = cx + R * sin(deltaLon))
          val sliceCount = 48
          val texW = mapTexture.width
          val texH = mapTexture.height
          val halfPi = (PI / 2.0).toFloat()
          for (i in 0 until sliceCount) {
            val a0 = -halfPi + (i.toFloat() / sliceCount) * PI.toFloat()
            val a1 = -halfPi + ((i + 1).toFloat() / sliceCount) * PI.toFloat()
            val dstLeft = centerX + sin(a0) * radiusPx
            val dstRight = centerX + sin(a1) * radiusPx
            val dstWidth = (dstRight - dstLeft).coerceAtLeast(1f) + 1.1f

            val midDeg = ((a0 + a1) * 0.5f) * (180f / PI.toFloat())
            val srcU = PlanetProjection.textureSourceUForLongitude(currentLonDeg + midDeg)
            val srcLeft = (srcU * texW).toInt().coerceIn(0, texW - 1)
            val sliceSrcW = ((texW / 2f) / sliceCount).roundToInt().coerceAtLeast(2)
            val clampedSrcW = sliceSrcW.coerceAtMost(texW - srcLeft)

            // Spherical vertical pinch gives realistic globe curvature toward the edges
            val srcYInset = (texH * 0.04f).roundToInt()
            drawImage(
              image = mapTexture,
              srcOffset = IntOffset(srcLeft, srcYInset),
              srcSize = IntSize(clampedSrcW, (texH - srcYInset * 2).coerceAtLeast(1)),
              dstOffset = IntOffset(dstLeft.roundToInt(), (centerY - radiusPx).roundToInt()),
              dstSize = IntSize(dstWidth.roundToInt().coerceAtLeast(1), (radiusPx * 2f).roundToInt()),
              filterQuality = FilterQuality.Medium,
            )
          }

          // Translucent drifting atmospheric cloud bands
          val cloudShift = ((cloudPhase * radiusPx * 2.2f) - radiusPx * 1.1f)
          for (band in 0..3) {
            val bandY = centerY - radiusPx * 0.58f + band * radiusPx * 0.38f
            val bandX = centerX + ((cloudShift + band * radiusPx * 0.65f) % (radiusPx * 2.6f)) - radiusPx * 1.3f
            drawOval(
              color = Color.White.copy(alpha = 0.22f),
              topLeft = Offset(bandX - radiusPx * 0.28f, bandY),
              size = Size(radiusPx * 0.56f, radiusPx * 0.10f),
            )
          }

          // Thin subtle latitude lines matching holographic Mobius aesthetic
          for (latFrac in listOf(-0.42f, 0f, 0.42f)) {
            drawOval(
              color = Color.White.copy(alpha = 0.20f),
              topLeft = Offset(centerX - radiusPx, centerY + radiusPx * latFrac - radiusPx * 0.12f),
              size = Size(radiusPx * 2f, radiusPx * 0.24f),
              style = Stroke(width = 1.2f),
            )
          }

          // Sunlit highlight & spherical limb shading (terminator) for genuine 3D depth
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.28f),
                Color.Transparent,
                Color(0xFF001C47).copy(alpha = 0.46f),
              ),
              center = Offset(centerX - radiusPx * 0.32f, centerY - radiusPx * 0.32f),
              radius = radiusPx * 1.42f,
            ),
            radius = radiusPx,
            center = Offset(centerX, centerY),
          )
        }

        // Crisp atmospheric Fresnel rim
        drawCircle(
          color = Color(0xFFA9EEFF).copy(alpha = 0.88f),
          radius = radiusPx,
          center = Offset(centerX, centerY),
          style = Stroke(width = 3.5f),
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.72f),
          radius = radiusPx - 2f,
          center = Offset(centerX, centerY),
          style = Stroke(width = 1.2f),
        )
      }

      // Accessible semantic markers locked to their geographic anchors
      val markerHalfPx = with(density) { 24.dp.toPx() }
      val visibleSorted = projectedMarkers
        .filter { it.second.isFrontFacing }
        .sortedBy { if (it.first.id == selectedLocationId) 999f else it.second.depthZ }

      visibleSorted.forEach { (location, marker) ->
        val isSelected = location.id == selectedLocationId
        val status = location.displayStatus
        val markerColor = markerColorForStatus(status, location.definition.regionGroup.accentColorHex)
        val showLabel = isSelected ||
          status == LocationImplementationStatus.IMPLEMENTED ||
          status == LocationImplementationStatus.COMPLETED ||
          status == LocationImplementationStatus.PLANNED ||
          marker.depthZ > 0.82f

        val dotVisualSize = when {
          isSelected -> 20.dp
          status == LocationImplementationStatus.IMPLEMENTED ||
            status == LocationImplementationStatus.COMPLETED ||
            status == LocationImplementationStatus.PLANNED -> 16.dp
          else -> 11.dp
        }
        val ringScale = if (isSelected) 1.0f + 0.35f * pulsePhase else 1f

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .offset {
              IntOffset(
                (marker.xPx - markerHalfPx).roundToInt(),
                (marker.yPx - markerHalfPx).roundToInt(),
              )
            }
            .size(48.dp)
            .zIndex(if (isSelected) 10f else marker.depthZ)
            .alpha(if (isSelected) 1f else marker.alpha)
            .scale(if (isSelected) 1.06f else marker.scale)
            .testTag("planet_marker_${location.id}")
            .semantics {
              role = Role.Button
              contentDescription = "${location.displayName}, ${status.displayLabel}"
              onClick(label = "Select ${location.displayName}") {
                currentOnSelect(location.id)
                true
              }
            },
        ) {
          if (isSelected) {
            Box(
              modifier = Modifier
                .size(28.dp)
                .scale(ringScale)
                .clip(CircleShape)
                .background(markerColor.copy(alpha = 0.28f * (1.1f - pulsePhase * 0.5f)))
                .border(1.5.dp, Color.White, CircleShape),
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(dotVisualSize)
              .shadow(if (isSelected) 5.dp else 2.dp, CircleShape)
              .clip(CircleShape)
              .background(markerColor)
              .border(
                width = if (isSelected) 2.dp else 1.5.dp,
                color = Color.White,
                shape = CircleShape,
              ),
          ) {
            when (status) {
              LocationImplementationStatus.COMPLETED -> Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(10.dp),
              )
              LocationImplementationStatus.PLANNED -> Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(9.dp),
              )
              LocationImplementationStatus.LOCKED -> Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(9.dp),
              )
              else -> Unit
            }
          }

          if (showLabel) {
            Surface(
              color = if (isSelected) Color.White else Color.White.copy(alpha = 0.90f),
              shape = RoundedCornerShape(6.dp),
              shadowElevation = if (isSelected) 3.dp else 1.dp,
              modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-8).dp),
            ) {
              Text(
                text = location.displayName.removeSuffix(" Zone"),
                fontSize = if (isSelected) 9.sp else 7.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) markerColor else MobiusLightPalette.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
              )
            }
          }
        }
      }

      // Subtle swipe hint pill anchored at bottom of the globe card
      Surface(
        color = MobiusLightPalette.PureWhite.copy(alpha = 0.86f),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 8.dp),
      ) {
        Text(
          text = "Swipe to rotate · Tap a beacon to inspect",
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium,
          color = MobiusLightPalette.InkSecondary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
      }
    }
  }
}

internal fun markerColorForStatus(
  status: LocationImplementationStatus,
  groupAccentHex: Long,
): Color = when (status) {
  LocationImplementationStatus.COMPLETED -> MobiusLightPalette.EmeraldGreen
  LocationImplementationStatus.IMPLEMENTED -> MobiusLightPalette.ElectricBlue
  LocationImplementationStatus.PLANNED -> Color(0xFFE65100)
  LocationImplementationStatus.LOCKED -> Color(0xFF6B7280)
  LocationImplementationStatus.PLACEHOLDER -> Color(groupAccentHex).copy(alpha = 0.88f)
}
