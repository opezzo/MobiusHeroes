package com.example.domain.simulation

/**
 * Pure-Kotlin coordinate types establishing Mobius Heroes' simulation coordinate conventions:
 *
 * **World Space ([WorldPoint], [WorldBounds]):**
 * - Measured in resolution-independent logical world units (matching `LevelDimensions`).
 * - `+X` moves forward through the level (left-to-right).
 * - `+Y` moves upward from the world floor (`0f` = bottom floor, increasing upward).
 *
 * **Screen / Viewport Space ([ScreenPoint], [ViewportDimensions]):**
 * - Measured in viewport pixels derived from camera projection.
 * - `+X` moves rightward (`0f` = left viewport edge, `widthPx` = right edge).
 * - `+Y` moves downward (`0f` = top viewport edge, `heightPx` = bottom edge).
 *
 * Separate value types prevent accidental implicit mixing of world-space and screen-space values.
 */
data class WorldPoint(
  val x: Float,
  val y: Float,
) {
  init {
    require(x.isFinite()) { "WorldPoint.x must be finite, got $x." }
    require(y.isFinite()) { "WorldPoint.y must be finite, got $y." }
  }

  fun translatedBy(deltaX: Float, deltaY: Float): WorldPoint =
    WorldPoint(x = x + deltaX, y = y + deltaY)
}

/**
 * Screen-space pixel position inside a viewport (`+X` right, `+Y` down).
 */
data class ScreenPoint(
  val xPx: Float,
  val yPx: Float,
) {
  init {
    require(xPx.isFinite()) { "ScreenPoint.xPx must be finite, got $xPx." }
    require(yPx.isFinite()) { "ScreenPoint.yPx must be finite, got $yPx." }
  }
}

/**
 * Axis-aligned world-space bounds (`minX < maxX`, `minY < maxY`) in logical world units.
 */
data class WorldBounds(
  val minX: Float,
  val maxX: Float,
  val minY: Float,
  val maxY: Float,
) {
  init {
    require(minX.isFinite() && maxX.isFinite() && minX < maxX) {
      "WorldBounds requires finite minX ($minX) < maxX ($maxX)."
    }
    require(minY.isFinite() && maxY.isFinite() && minY < maxY) {
      "WorldBounds requires finite minY ($minY) < maxY ($maxY)."
    }
  }

  val width: Float get() = maxX - minX
  val height: Float get() = maxY - minY
  val centerX: Float get() = (minX + maxX) * 0.5f
  val centerY: Float get() = (minY + maxY) * 0.5f

  fun contains(point: WorldPoint): Boolean =
    point.x in minX..maxX && point.y in minY..maxY
}

/**
 * Immutable viewport dimensions in pixels used by camera projection.
 * Strictly rejects zero, negative, or non-finite dimensions.
 */
data class ViewportDimensions(
  val widthPx: Float,
  val heightPx: Float,
) {
  init {
    require(widthPx.isFinite() && widthPx > 0f) {
      "ViewportDimensions.widthPx must be finite and > 0, got $widthPx."
    }
    require(heightPx.isFinite() && heightPx > 0f) {
      "ViewportDimensions.heightPx must be finite and > 0, got $heightPx."
    }
  }

  val aspectRatio: Float get() = widthPx / heightPx

  companion object {
    fun isValid(widthPx: Float, heightPx: Float): Boolean =
      widthPx.isFinite() && widthPx > 0f && heightPx.isFinite() && heightPx > 0f

    fun tryCreate(widthPx: Float, heightPx: Float): ViewportDimensions? =
      if (isValid(widthPx, heightPx)) ViewportDimensions(widthPx, heightPx) else null
  }
}
