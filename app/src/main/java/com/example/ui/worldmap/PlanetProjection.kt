package com.example.ui.worldmap

import com.example.domain.world.GeographicAnchor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure math helpers for the interactive orthographic Planet Mobius globe.
 * Keeps texture slicing, marker projection, swipe-to-rotation mapping, and
 * nearest-marker hit testing strictly aligned and testable on the JVM.
 */
data class ProjectedMarker(
  val xPx: Float,
  val yPx: Float,
  val depthZ: Float,
  val isFrontFacing: Boolean,
  val scale: Float,
  val alpha: Float,
)

object PlanetProjection {

  private const val DEG_TO_RAD = (PI / 180.0).toFloat()

  /**
   * Normalizes any longitude angle to the half-open interval `[-180, 180)`.
   */
  fun normalizeLongitude(lonDeg: Float): Float {
    var v = lonDeg % 360f
    if (v >= 180f) v -= 360f
    if (v < -180f) v += 360f
    return v
  }

  /**
   * Converts a horizontal drag delta (in pixels) into a longitude rotation delta (in degrees).
   * Swiping right (positive `dragDeltaX`) rotates the front surface rightward, moving the
   * camera center westward (negative `centerLonDeg`).
   * Swiping left (negative `dragDeltaX`) rotates the front surface leftward, moving the
   * camera center eastward (positive `centerLonDeg`).
   */
  fun dragDeltaToLongitudeDelta(
    dragDeltaX: Float,
    globeRadiusPx: Float,
    sensitivity: Float = 1.0f,
  ): Float {
    val safeRadius = globeRadiusPx.coerceAtLeast(1f)
    val degPerPx = (180f / (PI.toFloat() * safeRadius)) * sensitivity
    return -dragDeltaX * degPerPx
  }

  /**
   * Projects a geographic `(lat, lon)` anchor onto a 2D orthographic sphere centered at
   * `(centerX, centerY)` with radius `radiusPx`, viewed from longitude `centerLonDeg`
   * and subtle camera tilt `centerLatDeg`.
   */
  fun project(
    anchor: GeographicAnchor,
    centerLonDeg: Float,
    centerLatDeg: Float,
    centerX: Float,
    centerY: Float,
    radiusPx: Float,
  ): ProjectedMarker {
    val lat = anchor.latitudeDeg * DEG_TO_RAD
    val lat0 = centerLatDeg * DEG_TO_RAD
    val deltaLon = normalizeLongitude(anchor.longitudeDeg - centerLonDeg) * DEG_TO_RAD

    val cosLat = cos(lat)
    val sinLat = sin(lat)
    val cosLat0 = cos(lat0)
    val sinLat0 = sin(lat0)
    val cosDLon = cos(deltaLon)
    val sinDLon = sin(deltaLon)

    val xNorm = cosLat * sinDLon
    val yNorm = cosLat0 * sinLat - sinLat0 * cosLat * cosDLon
    val zNorm = sinLat0 * sinLat + cosLat0 * cosLat * cosDLon

    val isVisible = zNorm > 0.04f
    val clampedZ = zNorm.coerceIn(0f, 1f)
    val scale = 0.72f + 0.34f * clampedZ
    val alpha = when {
      zNorm <= 0.04f -> 0f
      zNorm < 0.24f -> ((zNorm - 0.04f) / 0.20f).coerceIn(0f, 1f)
      else -> 1f
    }

    return ProjectedMarker(
      xPx = centerX + xNorm * radiusPx,
      yPx = centerY - yNorm * radiusPx,
      depthZ = zNorm,
      isFrontFacing = isVisible,
      scale = scale,
      alpha = alpha,
    )
  }

  /**
   * Shortest angular delta from `currentLonDeg` to `targetLonDeg` in `[-180, 180)`.
   */
  fun shortestLongitudeDelta(currentLonDeg: Float, targetLonDeg: Float): Float =
    normalizeLongitude(targetLonDeg - currentLonDeg)

  /**
   * Finds the closest visible marker within `hitRadiusPx` of `(tapX, tapY)`,
   * preferring front-most markers on ties so taps stay forgiving even while rotating.
   */
  fun findNearestMarker(
    tapX: Float,
    tapY: Float,
    projected: List<Pair<String, ProjectedMarker>>,
    hitRadiusPx: Float,
  ): String? {
    var bestId: String? = null
    var bestScore = Float.MAX_VALUE
    for ((id, marker) in projected) {
      if (!marker.isFrontFacing) continue
      val dist = hypot(tapX - marker.xPx, tapY - marker.yPx)
      if (dist <= hitRadiusPx) {
        // Light depth bias so front-facing markers win near-ties
        val score = dist - marker.depthZ * 6f
        if (score < bestScore) {
          bestScore = score
          bestId = id
        }
      }
    }
    return bestId
  }

  /**
   * Computes pixel-aligned vertical strip bounds for mapping an equirectangular map texture
   * onto a sphere of radius `radiusPx` so continents match [project] longitudes accurately.
   */
  fun textureSourceUForLongitude(lonDeg: Float): Float {
    val normalized = normalizeLongitude(lonDeg)
    return (normalized + 180f) / 360f
  }

  /**
   * Decides whether a pointer sequence qualifies as a tap rather than a swipe rotation.
   */
  fun isTapGesture(totalDragDistancePx: Float, tapSlopPx: Float): Boolean =
    abs(totalDragDistancePx) <= tapSlopPx
}
