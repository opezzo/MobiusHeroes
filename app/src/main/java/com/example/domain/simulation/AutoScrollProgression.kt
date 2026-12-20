package com.example.domain.simulation

import com.example.domain.level.LevelDimensions

/**
 * Configuration for Mobius Heroes' automatic forward-only horizontal progression.
 *
 * - Forward speed is configured per level (no direct player speed control, no backtracking).
 * - Optional [maxPositionX] clamps progression at a level's end boundary.
 */
data class AutoScrollConfig(
  val scrollSpeedUnitsPerSec: Float,
  val startX: Float = 0f,
  val maxPositionX: Float? = null,
) {
  init {
    require(scrollSpeedUnitsPerSec.isFinite() && scrollSpeedUnitsPerSec > 0f) {
      "scrollSpeedUnitsPerSec must be finite and > 0, got $scrollSpeedUnitsPerSec."
    }
    require(startX.isFinite() && startX >= 0f) {
      "startX must be finite and >= 0, got $startX."
    }
    if (maxPositionX != null) {
      require(maxPositionX.isFinite() && maxPositionX >= startX) {
        "maxPositionX ($maxPositionX) must be finite and >= startX ($startX)."
      }
    }
  }

  companion object {
    /**
     * Derives an [AutoScrollConfig] directly from any Phase 2 [LevelDimensions] definition.
     */
    fun fromLevelDimensions(
      dimensions: LevelDimensions,
      startX: Float = 0f,
    ): AutoScrollConfig = AutoScrollConfig(
      scrollSpeedUnitsPerSec = dimensions.defaultScrollSpeedUnitsPerSec,
      startX = startX,
      maxPositionX = dimensions.lengthUnits,
    )
  }
}

/**
 * Immutable forward-only horizontal progression state.
 * Guarantees monotonic non-decreasing [positionX] (never backtracks).
 */
data class AutoScrollState(
  val config: AutoScrollConfig,
  val positionX: Float = config.startX,
  val distanceTraveled: Float = 0f,
) {
  init {
    require(positionX.isFinite() && positionX >= config.startX) {
      "positionX ($positionX) must be finite and >= startX (${config.startX})."
    }
    require(distanceTraveled.isFinite() && distanceTraveled >= 0f) {
      "distanceTraveled must be finite and >= 0, got $distanceTraveled."
    }
    val max = config.maxPositionX
    if (max != null) {
      require(positionX <= max) {
        "positionX ($positionX) must not exceed maxPositionX ($max)."
      }
    }
  }

  val hasReachedEnd: Boolean
    get() = config.maxPositionX != null && positionX >= config.maxPositionX

  /**
   * Advances forward by one explicit non-negative simulation duration [stepSeconds].
   * Uses `Double` intermediate arithmetic to avoid per-step single-precision drift.
   */
  fun advanceStep(stepSeconds: Double): AutoScrollState {
    require(stepSeconds.isFinite() && stepSeconds >= 0.0) {
      "stepSeconds must be finite and >= 0.0, got $stepSeconds."
    }
    if (stepSeconds == 0.0 || hasReachedEnd) {
      return this
    }
    val rawNextX = (positionX.toDouble() + config.scrollSpeedUnitsPerSec.toDouble() * stepSeconds).toFloat()
    val max = config.maxPositionX
    val clampedNextX = if (max != null) rawNextX.coerceAtMost(max) else rawNextX
    // Enforce strict forward-only invariant (no backtracking under any floating-point condition)
    val safeNextX = clampedNextX.coerceAtLeast(positionX)
    val deltaDistance = (safeNextX - positionX).coerceAtLeast(0f)

    return copy(
      positionX = safeNextX,
      distanceTraveled = distanceTraveled + deltaDistance,
    )
  }

  /**
   * Resets progression back to [AutoScrollConfig.startX] for an explicit restart.
   */
  fun reset(): AutoScrollState = AutoScrollState(
    config = config,
    positionX = config.startX,
    distanceTraveled = 0f,
  )
}
