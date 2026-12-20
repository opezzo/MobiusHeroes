package com.example.domain.simulation

/**
 * Future extension hook for vertical camera tracking policy without introducing live
 * character-follow physics, camera shake, or cinematic scripting in Phase 3A.
 */
sealed interface VerticalCameraAnchor {
  /**
   * Resolves the desired world-space camera center Y given the current camera Y and an
   * external reference Y (such as future squad/baseline elevation).
   */
  fun resolveTargetY(currentCameraY: Float, referenceWorldY: Float): Float

  /**
   * Holds the camera at a fixed world-space vertical baseline.
   */
  data class Fixed(val worldY: Float) : VerticalCameraAnchor {
    init {
      require(worldY.isFinite()) { "VerticalCameraAnchor.Fixed.worldY must be finite, got $worldY." }
    }

    override fun resolveTargetY(currentCameraY: Float, referenceWorldY: Float): Float = worldY
  }

  /**
   * Extension point for future dead-zone vertical tracking. Returns the adjusted target Y
   * only when [referenceWorldY] moves outside `[currentCameraY - deadZoneHalfHeight, currentCameraY + deadZoneHalfHeight]`.
   */
  data class DeadZone(
    val deadZoneHalfHeight: Float,
    val verticalOffset: Float = 0f,
  ) : VerticalCameraAnchor {
    init {
      require(deadZoneHalfHeight.isFinite() && deadZoneHalfHeight >= 0f) {
        "deadZoneHalfHeight must be finite and >= 0, got $deadZoneHalfHeight."
      }
      require(verticalOffset.isFinite()) {
        "verticalOffset must be finite, got $verticalOffset."
      }
    }

    override fun resolveTargetY(currentCameraY: Float, referenceWorldY: Float): Float {
      val desired = referenceWorldY + verticalOffset
      val minY = currentCameraY - deadZoneHalfHeight
      val maxY = currentCameraY + deadZoneHalfHeight
      return when {
        desired < minY -> desired + deadZoneHalfHeight
        desired > maxY -> desired - deadZoneHalfHeight
        else -> currentCameraY
      }
    }
  }
}

/**
 * Immutable pure-Kotlin 2D side-scrolling camera model.
 *
 * - [position] represents the world-space center of the camera (`+X` forward, `+Y` upward).
 * - [pixelsPerWorldUnit] defines the base world-to-viewport density scale.
 * - [zoom] multiplies [pixelsPerWorldUnit] (`1.0f` = neutral, `> 1.0f` = zoomed in, `< 1.0f` = zoomed out).
 * - Optional [bounds] clamps the visible frustum inside world limits without modifying level data.
 */
data class SimulationCamera(
  val position: WorldPoint,
  val viewport: ViewportDimensions,
  val pixelsPerWorldUnit: Float = 1.0f,
  val zoom: Float = 1.0f,
  val bounds: WorldBounds? = null,
  val verticalAnchor: VerticalCameraAnchor = VerticalCameraAnchor.Fixed(position.y),
) {
  init {
    require(pixelsPerWorldUnit.isFinite() && pixelsPerWorldUnit > 0f) {
      "SimulationCamera.pixelsPerWorldUnit must be finite and > 0, got $pixelsPerWorldUnit."
    }
    require(zoom.isFinite() && zoom in MIN_ZOOM..MAX_ZOOM) {
      "SimulationCamera.zoom must be finite within [$MIN_ZOOM, $MAX_ZOOM], got $zoom."
    }
  }

  /**
   * Combined world-to-screen scale factor (screen pixels per 1 world unit).
   */
  val effectivePixelsPerWorldUnit: Float
    get() = pixelsPerWorldUnit * zoom

  /**
   * Width of the visible world area in logical world units.
   */
  val visibleWorldWidth: Float
    get() = viewport.widthPx / effectivePixelsPerWorldUnit

  /**
   * Height of the visible world area in logical world units.
   */
  val visibleWorldHeight: Float
    get() = viewport.heightPx / effectivePixelsPerWorldUnit

  /**
   * Projects a world-space point (`+X` forward, `+Y` up) into viewport pixels (`+X` right, `+Y` down).
   */
  fun worldToScreen(worldPoint: WorldPoint): ScreenPoint {
    val scale = effectivePixelsPerWorldUnit
    val screenX = (worldPoint.x - position.x) * scale + viewport.widthPx * 0.5f
    val screenY = viewport.heightPx * 0.5f - (worldPoint.y - position.y) * scale
    return ScreenPoint(xPx = screenX, yPx = screenY)
  }

  /**
   * Unprojects a viewport pixel coordinate (`+X` right, `+Y` down) back into world space (`+X` forward, `+Y` up).
   */
  fun screenToWorld(screenPoint: ScreenPoint): WorldPoint {
    val scale = effectivePixelsPerWorldUnit
    val worldX = position.x + (screenPoint.xPx - viewport.widthPx * 0.5f) / scale
    val worldY = position.y - (screenPoint.yPx - viewport.heightPx * 0.5f) / scale
    return WorldPoint(x = worldX, y = worldY)
  }

  /**
   * Returns the world-space rectangle currently visible inside [viewport].
   */
  fun visibleWorldBounds(): WorldBounds {
    val halfW = visibleWorldWidth * 0.5f
    val halfH = visibleWorldHeight * 0.5f
    return WorldBounds(
      minX = position.x - halfW,
      maxX = position.x + halfW,
      minY = position.y - halfH,
      maxY = position.y + halfH,
    )
  }

  /**
   * Returns a new camera centered at [targetPosition], clamped within [bounds] when configured.
   */
  fun movedTo(targetPosition: WorldPoint): SimulationCamera =
    copy(position = clampPositionToBounds(targetPosition))

  /**
   * Returns a new camera shifted by `(deltaX, deltaY)` in world units, clamped within [bounds].
   */
  fun translatedBy(deltaX: Float, deltaY: Float = 0f): SimulationCamera {
    require(deltaX.isFinite() && deltaY.isFinite()) {
      "Camera translation deltas must be finite, got ($deltaX, $deltaY)."
    }
    return movedTo(position.translatedBy(deltaX, deltaY))
  }

  /**
   * Returns a new camera configured for [newViewport], re-clamped within [bounds].
   */
  fun withViewport(newViewport: ViewportDimensions): SimulationCamera {
    val updated = copy(viewport = newViewport)
    return updated.copy(position = updated.clampPositionToBounds(updated.position))
  }

  /**
   * Returns a new camera configured with [newZoom], re-clamped within [bounds].
   */
  fun withZoom(newZoom: Float): SimulationCamera {
    val updated = copy(zoom = newZoom)
    return updated.copy(position = updated.clampPositionToBounds(updated.position))
  }

  /**
   * Applies [verticalAnchor] against [referenceWorldY] without mutating external world state.
   */
  fun withVerticalReference(referenceWorldY: Float): SimulationCamera {
    require(referenceWorldY.isFinite()) {
      "referenceWorldY must be finite, got $referenceWorldY."
    }
    val nextY = verticalAnchor.resolveTargetY(position.y, referenceWorldY)
    return movedTo(WorldPoint(position.x, nextY))
  }

  /**
   * Clamps [candidate] so the visible frustum remains inside [bounds] whenever [bounds] is wider
   * or taller than the visible area; if [bounds] is smaller along an axis, centers on that axis.
   */
  fun clampPositionToBounds(candidate: WorldPoint): WorldPoint {
    val worldBounds = bounds ?: return candidate
    val halfW = visibleWorldWidth * 0.5f
    val halfH = visibleWorldHeight * 0.5f

    val clampedX = if (worldBounds.width <= visibleWorldWidth) {
      worldBounds.centerX
    } else {
      candidate.x.coerceIn(worldBounds.minX + halfW, worldBounds.maxX - halfW)
    }

    val clampedY = if (worldBounds.height <= visibleWorldHeight) {
      worldBounds.centerY
    } else {
      candidate.y.coerceIn(worldBounds.minY + halfH, worldBounds.maxY - halfH)
    }

    return WorldPoint(x = clampedX, y = clampedY)
  }

  companion object {
    const val MIN_ZOOM: Float = 0.1f
    const val MAX_ZOOM: Float = 10.0f

    /**
     * Creates a camera whose [pixelsPerWorldUnit] is derived so [visibleWorldHeightUnits] spans
     * the full viewport height at `zoom = 1.0f`, guaranteeing consistent vertical framing across
     * phones, foldables, and tablets.
     */
    fun createForVisibleHeight(
      position: WorldPoint,
      viewport: ViewportDimensions,
      visibleWorldHeightUnits: Float,
      zoom: Float = 1.0f,
      bounds: WorldBounds? = null,
      verticalAnchor: VerticalCameraAnchor = VerticalCameraAnchor.Fixed(position.y),
    ): SimulationCamera {
      require(visibleWorldHeightUnits.isFinite() && visibleWorldHeightUnits > 0f) {
        "visibleWorldHeightUnits must be finite and > 0, got $visibleWorldHeightUnits."
      }
      val baseScale = viewport.heightPx / visibleWorldHeightUnits
      val raw = SimulationCamera(
        position = position,
        viewport = viewport,
        pixelsPerWorldUnit = baseScale,
        zoom = zoom,
        bounds = bounds,
        verticalAnchor = verticalAnchor,
      )
      return raw.movedTo(position)
    }
  }
}
