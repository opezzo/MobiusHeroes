package com.example.domain.simulation

import com.example.domain.level.LevelDimensions

/**
 * Result of dispatching a lifecycle command ([SimulationLifecycleEvent]) to [SimulationFoundationState].
 */
data class SimulationCommandResult(
  val state: SimulationFoundationState,
  val transition: LifecycleTransitionResult,
) {
  val accepted: Boolean
    get() = transition is LifecycleTransitionResult.Transitioned
}

/**
 * Result of advancing [SimulationFoundationState] by an explicit elapsed frame duration.
 */
data class SimulationTickResult(
  val state: SimulationFoundationState,
  val stepsExecuted: Int,
  val droppedSteps: Int,
  val wasDeltaClamped: Boolean,
  val distanceAdvanced: Float,
  val ignoredBecauseNotRunning: Boolean,
)

/**
 * Cohesive, immutable, pure-Kotlin simulation foundation coordinating:
 * - [lifecycle] (`NOT_STARTED`, `RUNNING`, `PAUSED`, `STOPPED`)
 * - [clock] (deterministic fixed-timestep accumulator with bounded catch-up)
 * - [progression] (forward-only automatic scrolling)
 * - [camera] (world/screen projection and optional bounds clamping)
 *
 * Never reads system wall-clock time, never holds global mutable state, and never mutates
 * external level definitions.
 */
data class SimulationFoundationState(
  val lifecycle: SimulationLifecycleState = SimulationLifecycleState.NOT_STARTED,
  val clock: FixedTimestepClockState = FixedTimestepClockState(),
  val progression: AutoScrollState,
  val camera: SimulationCamera,
  val cameraLeadOffsetX: Float = 0f,
) {
  init {
    require(cameraLeadOffsetX.isFinite()) {
      "cameraLeadOffsetX must be finite, got $cameraLeadOffsetX."
    }
  }

  fun start(): SimulationCommandResult = applyLifecycleEvent(SimulationLifecycleEvent.START)

  fun pause(): SimulationCommandResult = applyLifecycleEvent(SimulationLifecycleEvent.PAUSE)

  fun resume(): SimulationCommandResult = applyLifecycleEvent(SimulationLifecycleEvent.RESUME)

  fun stop(): SimulationCommandResult = applyLifecycleEvent(SimulationLifecycleEvent.STOP)

  fun restart(): SimulationCommandResult = applyLifecycleEvent(SimulationLifecycleEvent.RESTART)

  /**
   * Applies an explicit [SimulationLifecycleEvent] according to [SimulationLifecycleMachine].
   *
   * - `PAUSE` freezes progression without advancing time.
   * - `RESUME` clears any stale accumulator remainder so foreground resume never causes a time jump.
   * - `STOP` blocks all updates until an explicit `RESTART`.
   * - `RESTART` resets clock, progression, and camera X back to initial positions and enters `RUNNING`.
   */
  fun applyLifecycleEvent(event: SimulationLifecycleEvent): SimulationCommandResult {
    val transition = SimulationLifecycleMachine.transition(lifecycle, event)
    if (transition is LifecycleTransitionResult.Rejected) {
      return SimulationCommandResult(state = this, transition = transition)
    }
    val nextLifecycle = transition.currentState
    val nextState = when (event) {
      SimulationLifecycleEvent.START -> copy(lifecycle = nextLifecycle)
      SimulationLifecycleEvent.PAUSE -> copy(lifecycle = nextLifecycle)
      SimulationLifecycleEvent.RESUME -> copy(
        lifecycle = nextLifecycle,
        clock = clock.clearAccumulator(),
      )
      SimulationLifecycleEvent.STOP -> copy(
        lifecycle = nextLifecycle,
        clock = clock.clearAccumulator(),
      )
      SimulationLifecycleEvent.RESTART -> {
        val resetProgression = progression.reset()
        val resetCamera = camera.movedTo(
          WorldPoint(
            x = resetProgression.positionX + cameraLeadOffsetX,
            y = camera.position.y,
          ),
        )
        copy(
          lifecycle = nextLifecycle,
          clock = clock.reset(),
          progression = resetProgression,
          camera = resetCamera,
        )
      }
    }
    return SimulationCommandResult(state = nextState, transition = transition)
  }

  /**
   * Advances the simulation by explicit [elapsedSeconds].
   *
   * - If [lifecycle] is not [SimulationLifecycleState.RUNNING], returns unchanged state with
   *   `stepsExecuted = 0` and `ignoredBecauseNotRunning = true` (paused/stopped time is never accumulated).
   * - Otherwise advances [clock] and executes `stepsToExecute` deterministic fixed steps of
   *   [progression], updating [camera] horizontally to track `progression.positionX + cameraLeadOffsetX`.
   */
  fun advance(elapsedSeconds: Double): SimulationTickResult {
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }
    if (lifecycle != SimulationLifecycleState.RUNNING) {
      return SimulationTickResult(
        state = this,
        stepsExecuted = 0,
        droppedSteps = 0,
        wasDeltaClamped = false,
        distanceAdvanced = 0f,
        ignoredBecauseNotRunning = true,
      )
    }

    val clockResult = clock.advanceSeconds(elapsedSeconds)
    val startPosX = progression.positionX
    var updatedProgression = progression
    val stepSeconds = clock.config.fixedStepSeconds
    repeat(clockResult.stepsToExecute) {
      updatedProgression = updatedProgression.advanceStep(stepSeconds)
    }

    val updatedCamera = if (clockResult.stepsToExecute > 0) {
      camera.movedTo(
        WorldPoint(
          x = updatedProgression.positionX + cameraLeadOffsetX,
          y = camera.position.y,
        ),
      )
    } else {
      camera
    }

    val nextState = copy(
      clock = clockResult.nextState,
      progression = updatedProgression,
      camera = updatedCamera,
    )
    return SimulationTickResult(
      state = nextState,
      stepsExecuted = clockResult.stepsToExecute,
      droppedSteps = clockResult.droppedSteps,
      wasDeltaClamped = clockResult.wasDeltaClamped,
      distanceAdvanced = (updatedProgression.positionX - startPosX).coerceAtLeast(0f),
      ignoredBecauseNotRunning = false,
    )
  }

  /**
   * Updates viewport dimensions (for example, on rotation or foldable resize) without disturbing
   * progression or clock state.
   */
  fun withViewport(newViewport: ViewportDimensions): SimulationFoundationState =
    copy(camera = camera.withViewport(newViewport))

  companion object {
    /**
     * Constructs a [SimulationFoundationState] configured from any Phase 2 [LevelDimensions]
     * without hardcoding a specific Zone or Act.
     */
    fun forLevelDimensions(
      dimensions: LevelDimensions,
      viewport: ViewportDimensions,
      visibleWorldHeightUnits: Float = dimensions.worldHeightUnits,
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      cameraLeadOffsetX: Float = 0f,
      initialCameraY: Float = dimensions.worldHeightUnits * 0.5f,
      clampCameraToLevelBounds: Boolean = true,
    ): SimulationFoundationState {
      val autoScroll = AutoScrollState(
        config = AutoScrollConfig.fromLevelDimensions(dimensions),
      )
      val levelBounds = if (clampCameraToLevelBounds) {
        WorldBounds(
          minX = 0f,
          maxX = dimensions.lengthUnits,
          minY = 0f,
          maxY = dimensions.worldHeightUnits,
        )
      } else {
        null
      }
      val camera = SimulationCamera.createForVisibleHeight(
        position = WorldPoint(x = autoScroll.positionX + cameraLeadOffsetX, y = initialCameraY),
        viewport = viewport,
        visibleWorldHeightUnits = visibleWorldHeightUnits,
        bounds = levelBounds,
      )
      return SimulationFoundationState(
        lifecycle = SimulationLifecycleState.NOT_STARTED,
        clock = FixedTimestepClockState(config = clockConfig),
        progression = autoScroll,
        camera = camera,
        cameraLeadOffsetX = cameraLeadOffsetX,
      )
    }
  }
}
