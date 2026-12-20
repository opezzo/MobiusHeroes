package com.example.domain.simulation

/**
 * Pure-Kotlin simulation lifecycle states independent of Android Activity/Compose lifecycles.
 * Future app background/foreground callbacks can map cleanly onto [SimulationLifecycleEvent.PAUSE]
 * and [SimulationLifecycleEvent.RESUME].
 */
enum class SimulationLifecycleState {
  NOT_STARTED,
  RUNNING,
  PAUSED,
  STOPPED,
}

enum class SimulationLifecycleEvent {
  START,
  PAUSE,
  RESUME,
  STOP,
  RESTART,
}

sealed interface LifecycleTransitionResult {
  val currentState: SimulationLifecycleState

  data class Transitioned(
    val previousState: SimulationLifecycleState,
    override val currentState: SimulationLifecycleState,
    val event: SimulationLifecycleEvent,
  ) : LifecycleTransitionResult

  data class Rejected(
    override val currentState: SimulationLifecycleState,
    val event: SimulationLifecycleEvent,
    val reason: String,
  ) : LifecycleTransitionResult
}

/**
 * Explicit deterministic state machine enforcing legal simulation lifecycle transitions:
 *
 * - `NOT_STARTED` + `START`   -> `RUNNING`
 * - `NOT_STARTED` + `STOP`    -> `STOPPED`
 * - `RUNNING`     + `PAUSE`   -> `PAUSED`
 * - `RUNNING`     + `STOP`    -> `STOPPED`
 * - `RUNNING`     + `RESTART` -> `RUNNING`
 * - `PAUSED`      + `RESUME`  -> `RUNNING`
 * - `PAUSED`      + `STOP`    -> `STOPPED`
 * - `PAUSED`      + `RESTART` -> `RUNNING`
 * - `STOPPED`     + `RESTART` -> `RUNNING`
 *
 * All other combinations are explicitly rejected without mutating state.
 */
object SimulationLifecycleMachine {

  fun transition(
    current: SimulationLifecycleState,
    event: SimulationLifecycleEvent,
  ): LifecycleTransitionResult {
    val next = when (current) {
      SimulationLifecycleState.NOT_STARTED -> when (event) {
        SimulationLifecycleEvent.START -> SimulationLifecycleState.RUNNING
        SimulationLifecycleEvent.STOP -> SimulationLifecycleState.STOPPED
        SimulationLifecycleEvent.PAUSE,
        SimulationLifecycleEvent.RESUME,
        SimulationLifecycleEvent.RESTART,
        -> null
      }
      SimulationLifecycleState.RUNNING -> when (event) {
        SimulationLifecycleEvent.PAUSE -> SimulationLifecycleState.PAUSED
        SimulationLifecycleEvent.STOP -> SimulationLifecycleState.STOPPED
        SimulationLifecycleEvent.RESTART -> SimulationLifecycleState.RUNNING
        SimulationLifecycleEvent.START,
        SimulationLifecycleEvent.RESUME,
        -> null
      }
      SimulationLifecycleState.PAUSED -> when (event) {
        SimulationLifecycleEvent.RESUME -> SimulationLifecycleState.RUNNING
        SimulationLifecycleEvent.STOP -> SimulationLifecycleState.STOPPED
        SimulationLifecycleEvent.RESTART -> SimulationLifecycleState.RUNNING
        SimulationLifecycleEvent.START,
        SimulationLifecycleEvent.PAUSE,
        -> null
      }
      SimulationLifecycleState.STOPPED -> when (event) {
        SimulationLifecycleEvent.RESTART -> SimulationLifecycleState.RUNNING
        SimulationLifecycleEvent.START,
        SimulationLifecycleEvent.PAUSE,
        SimulationLifecycleEvent.RESUME,
        SimulationLifecycleEvent.STOP,
        -> null
      }
    }

    return if (next != null) {
      LifecycleTransitionResult.Transitioned(
        previousState = current,
        currentState = next,
        event = event,
      )
    } else {
      LifecycleTransitionResult.Rejected(
        currentState = current,
        event = event,
        reason = "Cannot apply $event while simulation lifecycle is $current.",
      )
    }
  }
}
