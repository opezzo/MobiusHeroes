package com.example.domain.simulation

import kotlin.math.roundToLong

/**
 * Configuration for deterministic fixed-timestep simulation stepping.
 *
 * **Excessive Elapsed-Time & Spiral-of-Death Policy:**
 * 1. Incoming `elapsedSeconds` must be finite and `>= 0.0` (invalid deltas throw `IllegalArgumentException`).
 * 2. Any incoming delta larger than [maxFrameDeltaNanos] (default `250ms`) is clamped to
 *    [maxFrameDeltaNanos] before accumulation (`wasDeltaClamped = true`).
 * 3. Total accumulated time is divided by [fixedStepNanos] to compute `uncappedSteps`.
 * 4. Executed steps per advance call are strictly bounded by [maxCatchUpStepsPerAdvance] (default `5`).
 * 5. If `uncappedSteps > maxCatchUpStepsPerAdvance`, the excess backlog beyond the sub-step fractional
 *    remainder is dropped (`droppedSteps = uncappedSteps - stepsToExecute`) so subsequent frames
 *    recover cleanly without entering a spiral of death.
 *
 * Time is tracked internally in exact integer nanoseconds (`Long`) so repeated fractional steps
 * (such as 60 Hz or 120 Hz) never accumulate IEEE-754 floating-point drift.
 */
data class FixedTimestepConfig(
  val fixedStepNanos: Long = DEFAULT_STEP_NANOS_60HZ,
  val maxFrameDeltaNanos: Long = DEFAULT_MAX_FRAME_DELTA_NANOS,
  val maxCatchUpStepsPerAdvance: Int = DEFAULT_MAX_CATCH_UP_STEPS,
) {
  init {
    require(fixedStepNanos > 0L) {
      "fixedStepNanos must be > 0, got $fixedStepNanos."
    }
    require(maxFrameDeltaNanos >= fixedStepNanos) {
      "maxFrameDeltaNanos ($maxFrameDeltaNanos) must be >= fixedStepNanos ($fixedStepNanos)."
    }
    require(maxCatchUpStepsPerAdvance >= 1) {
      "maxCatchUpStepsPerAdvance must be >= 1, got $maxCatchUpStepsPerAdvance."
    }
  }

  val fixedStepSeconds: Double
    get() = fixedStepNanos / NANOS_PER_SECOND_DOUBLE

  val maxFrameDeltaSeconds: Double
    get() = maxFrameDeltaNanos / NANOS_PER_SECOND_DOUBLE

  companion object {
    const val NANOS_PER_SECOND: Long = 1_000_000_000L
    const val NANOS_PER_SECOND_DOUBLE: Double = 1_000_000_000.0
    const val DEFAULT_STEP_NANOS_60HZ: Long = 16_666_667L
    const val DEFAULT_MAX_FRAME_DELTA_NANOS: Long = 250_000_000L // 250 ms safety clamp
    const val DEFAULT_MAX_CATCH_UP_STEPS: Int = 5

    fun fromSeconds(
      fixedStepSeconds: Double,
      maxFrameDeltaSeconds: Double = 0.25,
      maxCatchUpStepsPerAdvance: Int = DEFAULT_MAX_CATCH_UP_STEPS,
    ): FixedTimestepConfig {
      require(fixedStepSeconds.isFinite() && fixedStepSeconds > 0.0) {
        "fixedStepSeconds must be finite and > 0, got $fixedStepSeconds."
      }
      require(maxFrameDeltaSeconds.isFinite() && maxFrameDeltaSeconds >= fixedStepSeconds) {
        "maxFrameDeltaSeconds ($maxFrameDeltaSeconds) must be finite and >= fixedStepSeconds ($fixedStepSeconds)."
      }
      val stepNanos = (fixedStepSeconds * NANOS_PER_SECOND_DOUBLE).roundToLong()
      val maxDeltaNanos = (maxFrameDeltaSeconds * NANOS_PER_SECOND_DOUBLE).roundToLong()
      return FixedTimestepConfig(
        fixedStepNanos = stepNanos,
        maxFrameDeltaNanos = maxDeltaNanos,
        maxCatchUpStepsPerAdvance = maxCatchUpStepsPerAdvance,
      )
    }

    fun fromHz(
      stepsPerSecond: Int,
      maxFrameDeltaSeconds: Double = 0.25,
      maxCatchUpStepsPerAdvance: Int = DEFAULT_MAX_CATCH_UP_STEPS,
    ): FixedTimestepConfig {
      require(stepsPerSecond > 0) {
        "stepsPerSecond must be > 0, got $stepsPerSecond."
      }
      return fromSeconds(
        fixedStepSeconds = 1.0 / stepsPerSecond.toDouble(),
        maxFrameDeltaSeconds = maxFrameDeltaSeconds,
        maxCatchUpStepsPerAdvance = maxCatchUpStepsPerAdvance,
      )
    }
  }
}

/**
 * Result of advancing a [FixedTimestepClockState] by an explicit elapsed duration.
 */
data class FixedTimestepAdvanceResult(
  val nextState: FixedTimestepClockState,
  val stepsToExecute: Int,
  val droppedSteps: Int,
  val wasDeltaClamped: Boolean,
  val appliedDeltaNanos: Long,
) {
  val appliedDeltaSeconds: Double
    get() = appliedDeltaNanos / FixedTimestepConfig.NANOS_PER_SECOND_DOUBLE
}

/**
 * Immutable pure-Kotlin fixed-timestep accumulator.
 * Never reads system wall-clock time; all elapsed durations are passed explicitly.
 */
data class FixedTimestepClockState(
  val config: FixedTimestepConfig = FixedTimestepConfig(),
  val accumulatorNanos: Long = 0L,
  val totalStepsExecuted: Long = 0L,
  val totalSimulatedNanos: Long = 0L,
) {
  init {
    require(accumulatorNanos >= 0L) {
      "accumulatorNanos must be >= 0, got $accumulatorNanos."
    }
    require(totalStepsExecuted >= 0L) {
      "totalStepsExecuted must be >= 0, got $totalStepsExecuted."
    }
    require(totalSimulatedNanos >= 0L) {
      "totalSimulatedNanos must be >= 0, got $totalSimulatedNanos."
    }
  }

  val accumulatorSeconds: Double
    get() = accumulatorNanos / FixedTimestepConfig.NANOS_PER_SECOND_DOUBLE

  val totalSimulatedSeconds: Double
    get() = totalSimulatedNanos / FixedTimestepConfig.NANOS_PER_SECOND_DOUBLE

  /**
   * Normalized remainder fraction in `[0f, 1f)` useful for future render interpolation.
   */
  val interpolationAlpha: Float
    get() = (accumulatorNanos.toDouble() / config.fixedStepNanos.toDouble())
      .toFloat()
      .coerceIn(0f, 1f)

  /**
   * Advances the accumulator by explicit [elapsedSeconds], clamping huge frame deltas BEFORE
   * nanosecond conversion so arbitrarily large finite inputs cannot overflow `Long`.
   */
  fun advanceSeconds(elapsedSeconds: Double): FixedTimestepAdvanceResult {
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }
    val maxSeconds = config.maxFrameDeltaSeconds
    val wasClamped = elapsedSeconds > maxSeconds
    val clampedSeconds = if (wasClamped) maxSeconds else elapsedSeconds
    val deltaNanos = if (wasClamped) {
      config.maxFrameDeltaNanos
    } else {
      (clampedSeconds * FixedTimestepConfig.NANOS_PER_SECOND_DOUBLE).roundToLong()
    }
    return advanceClampedNanos(appliedDeltaNanos = deltaNanos, wasDeltaClamped = wasClamped)
  }

  /**
   * Advances the accumulator by explicit [elapsedNanos].
   */
  fun advanceNanos(elapsedNanos: Long): FixedTimestepAdvanceResult {
    require(elapsedNanos >= 0L) {
      "elapsedNanos must be >= 0, got $elapsedNanos."
    }
    val wasClamped = elapsedNanos > config.maxFrameDeltaNanos
    val applied = if (wasClamped) config.maxFrameDeltaNanos else elapsedNanos
    return advanceClampedNanos(appliedDeltaNanos = applied, wasDeltaClamped = wasClamped)
  }

  /**
   * Discards any fractional accumulated remainder without altering [totalStepsExecuted].
   * Used when resuming from a paused state so stale frame residue cannot trigger a time jump.
   */
  fun clearAccumulator(): FixedTimestepClockState = copy(accumulatorNanos = 0L)

  /**
   * Resets accumulator and counters back to zero for an explicit restart.
   */
  fun reset(): FixedTimestepClockState = FixedTimestepClockState(config = config)

  private fun advanceClampedNanos(
    appliedDeltaNanos: Long,
    wasDeltaClamped: Boolean,
  ): FixedTimestepAdvanceResult {
    val totalAvailableNanos = accumulatorNanos + appliedDeltaNanos
    val uncappedStepsLong = totalAvailableNanos / config.fixedStepNanos
    val maxSteps = config.maxCatchUpStepsPerAdvance
    val stepsToExecute = uncappedStepsLong.coerceAtMost(maxSteps.toLong()).toInt()
    val droppedSteps = (uncappedStepsLong - stepsToExecute.toLong()).coerceAtLeast(0L).toInt()

    // Preserve sub-step remainder; if catch-up cap was hit, shed excess backlog so recovery is immediate.
    val remainingNanos = totalAvailableNanos % config.fixedStepNanos

    val nextState = copy(
      accumulatorNanos = remainingNanos,
      totalStepsExecuted = totalStepsExecuted + stepsToExecute.toLong(),
      totalSimulatedNanos = totalSimulatedNanos + stepsToExecute.toLong() * config.fixedStepNanos,
    )
    return FixedTimestepAdvanceResult(
      nextState = nextState,
      stepsToExecute = stepsToExecute,
      droppedSteps = droppedSteps,
      wasDeltaClamped = wasDeltaClamped,
      appliedDeltaNanos = appliedDeltaNanos,
    )
  }
}
