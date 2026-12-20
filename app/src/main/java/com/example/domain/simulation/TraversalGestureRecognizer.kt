package com.example.domain.simulation

/**
 * Pure-Kotlin touch event primitives decoupled from Android MotionEvent and Compose PointerInput.
 * All timing is supplied explicitly via monotonic millisecond timestamps ([timestampMs]).
 */
enum class TouchEventType {
  DOWN,
  UP,
  CANCEL,
}

data class TouchEvent(
  val type: TouchEventType,
  val timestampMs: Long,
) {
  init {
    require(timestampMs >= 0L) { "TouchEvent.timestampMs must be >= 0, got $timestampMs." }
  }
}

/**
 * High-level traversal commands emitted by [TraversalGestureState].
 */
sealed interface TraversalGestureCommand {
  val timestampMs: Long

  data class ShortJump(override val timestampMs: Long) : TraversalGestureCommand

  data class LongJump(override val timestampMs: Long) : TraversalGestureCommand

  data class RequestAerialAbility(override val timestampMs: Long) : TraversalGestureCommand
}

/**
 * Explicit diagnostics for rejected or inconsistent input events.
 */
sealed interface GestureInputRejection {
  val message: String

  data class OutOfOrderTimestamp(
    val receivedTimestampMs: Long,
    val lastTimestampMs: Long,
  ) : GestureInputRejection {
    override val message: String =
      "Timestamp $receivedTimestampMs ms is earlier than last processed timestamp $lastTimestampMs ms."
  }

  data class UnexpectedEvent(
    val eventType: TouchEventType,
    val phaseName: String,
  ) : GestureInputRejection {
    override val message: String =
      "Event $eventType is not valid during gesture phase $phaseName."
  }
}

/**
 * Tunable thresholds governing Mobius Heroes touch gesture disambiguation.
 *
 * **Tap Delay & Disambiguation Policy:**
 * - When a pointer is released quickly (`pressDuration < holdDurationMs`), the recognizer enters
 *   `AwaitingDoubleTap` rather than immediately firing `ShortJump`.
 * - If a second `DOWN` arrives within `doubleTapWindowMs` of the first `UP` (inclusive:
 *   `secondDownMs - firstUpMs <= doubleTapWindowMs`) and releases quickly, the gesture resolves
 *   solely as [TraversalGestureCommand.RequestAerialAbility] — never emitting two `ShortJump`s.
 * - Once explicit time advances strictly past `firstUpMs + doubleTapWindowMs` without a second
 *   press, the pending first tap resolves as a single [TraversalGestureCommand.ShortJump].
 * - If a continuous press reaches `holdDurationMs` (`elapsed >= holdDurationMs`), it emits
 *   [TraversalGestureCommand.LongJump] exactly once and transitions to `HoldConsumed` so neither
 *   continued holding nor pointer release can emit another command.
 */
data class TraversalGestureConfig(
  val holdDurationMs: Long = DEFAULT_HOLD_DURATION_MS,
  val doubleTapWindowMs: Long = DEFAULT_DOUBLE_TAP_WINDOW_MS,
  val maxTapDurationMs: Long = DEFAULT_MAX_TAP_DURATION_MS,
) {
  init {
    require(holdDurationMs > 0L) {
      "holdDurationMs must be > 0, got $holdDurationMs."
    }
    require(doubleTapWindowMs > 0L) {
      "doubleTapWindowMs must be > 0, got $doubleTapWindowMs."
    }
    require(maxTapDurationMs > 0L && maxTapDurationMs < holdDurationMs) {
      "maxTapDurationMs ($maxTapDurationMs) must be > 0 and < holdDurationMs ($holdDurationMs)."
    }
  }

  companion object {
    const val DEFAULT_HOLD_DURATION_MS: Long = 220L
    const val DEFAULT_DOUBLE_TAP_WINDOW_MS: Long = 200L
    const val DEFAULT_MAX_TAP_DURATION_MS: Long = 219L
  }
}

/**
 * Internal finite-state phase of [TraversalGestureState].
 */
sealed interface GestureRecognitionPhase {
  data object Idle : GestureRecognitionPhase

  data class Pressing(
    val pressStartMs: Long,
  ) : GestureRecognitionPhase

  data class HoldConsumed(
    val pressStartMs: Long,
  ) : GestureRecognitionPhase

  data class AwaitingDoubleTap(
    val firstTapDownMs: Long,
    val firstTapUpMs: Long,
  ) : GestureRecognitionPhase

  data class SecondPressing(
    val firstTapUpMs: Long,
    val secondPressStartMs: Long,
  ) : GestureRecognitionPhase
}

/**
 * Deterministic result returned after processing a [TouchEvent] or explicit time tick.
 */
data class GestureStepResult(
  val state: TraversalGestureState,
  val commands: List<TraversalGestureCommand> = emptyList(),
  val rejection: GestureInputRejection? = null,
) {
  val wasRejected: Boolean get() = rejection != null
}

/**
 * Immutable pure-Kotlin deterministic gesture recognizer for Mobius Heroes traversal controls.
 * Never accesses wall-clock APIs or holds global mutable state.
 */
data class TraversalGestureState(
  val config: TraversalGestureConfig = TraversalGestureConfig(),
  val phase: GestureRecognitionPhase = GestureRecognitionPhase.Idle,
  val lastProcessedTimestampMs: Long? = null,
) {

  /**
   * Advances deterministic gesture timers to [currentTimestampMs] (resolving held long-jumps
   * or expired single-tap windows without requiring another touch event).
   */
  fun advanceTime(currentTimestampMs: Long): GestureStepResult {
    require(currentTimestampMs >= 0L) {
      "currentTimestampMs must be >= 0, got $currentTimestampMs."
    }
    val last = lastProcessedTimestampMs
    if (last != null && currentTimestampMs < last) {
      return GestureStepResult(
        state = this,
        rejection = GestureInputRejection.OutOfOrderTimestamp(currentTimestampMs, last),
      )
    }

    return when (val current = phase) {
      GestureRecognitionPhase.Idle,
      is GestureRecognitionPhase.HoldConsumed,
      -> GestureStepResult(
        state = copy(lastProcessedTimestampMs = currentTimestampMs),
      )

      is GestureRecognitionPhase.Pressing -> {
        if (currentTimestampMs - current.pressStartMs >= config.holdDurationMs) {
          GestureStepResult(
            state = copy(
              phase = GestureRecognitionPhase.HoldConsumed(current.pressStartMs),
              lastProcessedTimestampMs = currentTimestampMs,
            ),
            commands = listOf(TraversalGestureCommand.LongJump(currentTimestampMs)),
          )
        } else {
          GestureStepResult(
            state = copy(lastProcessedTimestampMs = currentTimestampMs),
          )
        }
      }

      is GestureRecognitionPhase.AwaitingDoubleTap -> {
        if (currentTimestampMs - current.firstTapUpMs > config.doubleTapWindowMs) {
          GestureStepResult(
            state = copy(
              phase = GestureRecognitionPhase.Idle,
              lastProcessedTimestampMs = currentTimestampMs,
            ),
            commands = listOf(TraversalGestureCommand.ShortJump(currentTimestampMs)),
          )
        } else {
          GestureStepResult(
            state = copy(lastProcessedTimestampMs = currentTimestampMs),
          )
        }
      }

      is GestureRecognitionPhase.SecondPressing -> {
        if (currentTimestampMs - current.secondPressStartMs >= config.holdDurationMs) {
          GestureStepResult(
            state = copy(
              phase = GestureRecognitionPhase.HoldConsumed(current.secondPressStartMs),
              lastProcessedTimestampMs = currentTimestampMs,
            ),
            commands = listOf(TraversalGestureCommand.LongJump(currentTimestampMs)),
          )
        } else {
          GestureStepResult(
            state = copy(lastProcessedTimestampMs = currentTimestampMs),
          )
        }
      }
    }
  }

  /**
   * Processes one explicit [TouchEvent] deterministically.
   */
  fun onTouchEvent(event: TouchEvent): GestureStepResult {
    val last = lastProcessedTimestampMs
    if (last != null && event.timestampMs < last) {
      return GestureStepResult(
        state = this,
        rejection = GestureInputRejection.OutOfOrderTimestamp(event.timestampMs, last),
      )
    }

    return when (event.type) {
      TouchEventType.DOWN -> handleDown(event.timestampMs)
      TouchEventType.UP -> handleUp(event.timestampMs)
      TouchEventType.CANCEL -> handleCancel(event.timestampMs)
    }
  }

  /**
   * Resets any active or pending gesture phase (e.g., on simulation pause/stop/restart)
   * while preserving [config] and optionally clearing timestamp history on full reset.
   */
  fun clearPending(resetTimestampHistory: Boolean = false): TraversalGestureState =
    copy(
      phase = GestureRecognitionPhase.Idle,
      lastProcessedTimestampMs = if (resetTimestampHistory) null else lastProcessedTimestampMs,
    )

  private fun handleDown(timestampMs: Long): GestureStepResult = when (val current = phase) {
    GestureRecognitionPhase.Idle -> GestureStepResult(
      state = copy(
        phase = GestureRecognitionPhase.Pressing(pressStartMs = timestampMs),
        lastProcessedTimestampMs = timestampMs,
      ),
    )

    is GestureRecognitionPhase.AwaitingDoubleTap -> {
      val gapMs = timestampMs - current.firstTapUpMs
      if (gapMs <= config.doubleTapWindowMs) {
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.SecondPressing(
              firstTapUpMs = current.firstTapUpMs,
              secondPressStartMs = timestampMs,
            ),
            lastProcessedTimestampMs = timestampMs,
          ),
        )
      } else {
        // First tap's double-tap window already expired; flush first ShortJump and start fresh press.
        val resolvedAtMs = current.firstTapUpMs + config.doubleTapWindowMs
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.Pressing(pressStartMs = timestampMs),
            lastProcessedTimestampMs = timestampMs,
          ),
          commands = listOf(TraversalGestureCommand.ShortJump(resolvedAtMs)),
        )
      }
    }

    is GestureRecognitionPhase.Pressing,
    is GestureRecognitionPhase.HoldConsumed,
    is GestureRecognitionPhase.SecondPressing,
    -> GestureStepResult(
      state = this,
      rejection = GestureInputRejection.UnexpectedEvent(TouchEventType.DOWN, current::class.simpleName ?: "Active"),
    )
  }

  private fun handleUp(timestampMs: Long): GestureStepResult = when (val current = phase) {
    is GestureRecognitionPhase.Pressing -> {
      val durationMs = timestampMs - current.pressStartMs
      if (durationMs >= config.holdDurationMs) {
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.Idle,
            lastProcessedTimestampMs = timestampMs,
          ),
          commands = listOf(TraversalGestureCommand.LongJump(timestampMs)),
        )
      } else if (durationMs <= config.maxTapDurationMs) {
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.AwaitingDoubleTap(
              firstTapDownMs = current.pressStartMs,
              firstTapUpMs = timestampMs,
            ),
            lastProcessedTimestampMs = timestampMs,
          ),
        )
      } else {
        // Duration falls between maxTapDurationMs and holdDurationMs (deadband) -> cancel cleanly.
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.Idle,
            lastProcessedTimestampMs = timestampMs,
          ),
        )
      }
    }

    is GestureRecognitionPhase.HoldConsumed -> GestureStepResult(
      state = copy(
        phase = GestureRecognitionPhase.Idle,
        lastProcessedTimestampMs = timestampMs,
      ),
    )

    is GestureRecognitionPhase.SecondPressing -> {
      val durationMs = timestampMs - current.secondPressStartMs
      if (durationMs >= config.holdDurationMs) {
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.Idle,
            lastProcessedTimestampMs = timestampMs,
          ),
          commands = listOf(TraversalGestureCommand.LongJump(timestampMs)),
        )
      } else if (durationMs <= config.maxTapDurationMs) {
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.Idle,
            lastProcessedTimestampMs = timestampMs,
          ),
          commands = listOf(TraversalGestureCommand.RequestAerialAbility(timestampMs)),
        )
      } else {
        GestureStepResult(
          state = copy(
            phase = GestureRecognitionPhase.Idle,
            lastProcessedTimestampMs = timestampMs,
          ),
        )
      }
    }

    GestureRecognitionPhase.Idle,
    is GestureRecognitionPhase.AwaitingDoubleTap,
    -> GestureStepResult(
      state = this,
      rejection = GestureInputRejection.UnexpectedEvent(TouchEventType.UP, current::class.simpleName ?: "Idle"),
    )
  }

  private fun handleCancel(timestampMs: Long): GestureStepResult = GestureStepResult(
    state = copy(
      phase = GestureRecognitionPhase.Idle,
      lastProcessedTimestampMs = timestampMs,
    ),
  )
}
