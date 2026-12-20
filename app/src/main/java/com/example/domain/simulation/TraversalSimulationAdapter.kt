package com.example.domain.simulation

import com.example.domain.level.LevelDimensions

/**
 * Result of routing a raw [TouchEvent] through [CharacterTraversalSimulationState].
 */
data class TraversalTouchResult(
  val state: CharacterTraversalSimulationState,
  val emittedCommands: List<TraversalGestureCommand> = emptyList(),
  val stateTransitions: List<MovementStateTransition> = emptyList(),
  val aerialAbilityRequests: List<AerialAbilityRequestRecord> = emptyList(),
  val rejection: GestureInputRejection? = null,
  val ignoredBecauseNotRunning: Boolean = false,
)

/**
 * Result of advancing [CharacterTraversalSimulationState] by an explicit elapsed duration.
 */
data class TraversalSimulationTickResult(
  val state: CharacterTraversalSimulationState,
  val foundationTick: SimulationTickResult,
  val emittedCommands: List<TraversalGestureCommand> = emptyList(),
  val stateTransitions: List<MovementStateTransition> = emptyList(),
  val aerialAbilityRequests: List<AerialAbilityRequestRecord> = emptyList(),
  val reachedApex: Boolean = false,
  val landed: Boolean = false,
)

/**
 * Result of dispatching a lifecycle command on [CharacterTraversalSimulationState].
 */
data class TraversalLifecycleResult(
  val state: CharacterTraversalSimulationState,
  val commandResult: SimulationCommandResult,
) {
  val accepted: Boolean get() = commandResult.accepted
}

/**
 * Isolated immutable adapter connecting Phase 3B-1 gesture recognition and vertical jump physics
 * to Phase 3A's [SimulationFoundationState] without modifying or duplicating any Phase 3A code.
 *
 * - Horizontal progression remains exclusively governed by Phase 3A [AutoScrollState].
 * - Vertical jump physics advances strictly inside Phase 3A's fixed simulation steps.
 * - Paused or stopped lifecycles freeze both horizontal progression and vertical physics.
 */
data class CharacterTraversalSimulationState(
  val foundation: SimulationFoundationState,
  val gesture: TraversalGestureState = TraversalGestureState(),
  val verticalPhysics: VerticalPhysicsState = VerticalPhysicsState(),
  val initialGroundY: Float = verticalPhysics.positionY,
  val gestureClockNanos: Long = 0L,
) {
  init {
    require(initialGroundY.isFinite()) { "initialGroundY must be finite, got $initialGroundY." }
    require(gestureClockNanos >= 0L) { "gestureClockNanos must be >= 0, got $gestureClockNanos." }
  }

  /**
   * Current world-space position combining Phase 3A horizontal progression (`+X`) and
   * Phase 3B-1 vertical elevation (`+Y`).
   */
  val worldPosition: WorldPoint
    get() = WorldPoint(
      x = foundation.progression.positionX,
      y = verticalPhysics.positionY,
    )

  fun start(): TraversalLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.START)

  fun pause(): TraversalLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.PAUSE)

  fun resume(): TraversalLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.RESUME)

  fun stop(): TraversalLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.STOP)

  fun restart(): TraversalLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.RESTART)

  fun applyLifecycleEvent(event: SimulationLifecycleEvent): TraversalLifecycleResult {
    val cmd = foundation.applyLifecycleEvent(event)
    if (!cmd.accepted) {
      return TraversalLifecycleResult(state = this, commandResult = cmd)
    }
    val nextState = when (event) {
      SimulationLifecycleEvent.START,
      SimulationLifecycleEvent.RESUME,
      -> copy(foundation = cmd.state)

      SimulationLifecycleEvent.PAUSE,
      SimulationLifecycleEvent.STOP,
      -> copy(
        foundation = cmd.state,
        gesture = gesture.clearPending(resetTimestampHistory = false),
      )

      SimulationLifecycleEvent.RESTART -> copy(
        foundation = cmd.state,
        gesture = gesture.clearPending(resetTimestampHistory = true),
        verticalPhysics = verticalPhysics.resetGrounded(initialGroundY),
        gestureClockNanos = 0L,
      )
    }
    return TraversalLifecycleResult(state = nextState, commandResult = cmd)
  }

  /**
   * Feeds an explicit [TouchEvent] into the gesture recognizer.
   * When [foundation] is not [SimulationLifecycleState.RUNNING], touch input is ignored cleanly.
   */
  fun onTouchEvent(event: TouchEvent): TraversalTouchResult {
    if (foundation.lifecycle != SimulationLifecycleState.RUNNING) {
      return TraversalTouchResult(state = this, ignoredBecauseNotRunning = true)
    }

    val gestureRes = gesture.onTouchEvent(event)
    if (gestureRes.wasRejected) {
      return TraversalTouchResult(
        state = this,
        rejection = gestureRes.rejection,
      )
    }

    val eventNanos = event.timestampMs * NANOS_PER_MS
    val updatedClockNanos = maxOf(gestureClockNanos, eventNanos)
    val (updatedPhysics, transitions, aerialRequests) = applyGestureCommands(
      currentPhysics = verticalPhysics,
      commands = gestureRes.commands,
    )

    return TraversalTouchResult(
      state = copy(
        gesture = gestureRes.state,
        verticalPhysics = updatedPhysics,
        gestureClockNanos = updatedClockNanos,
      ),
      emittedCommands = gestureRes.commands,
      stateTransitions = transitions,
      aerialAbilityRequests = aerialRequests,
    )
  }

  /**
   * Advances both Phase 3A foundation progression and Phase 3B-1 gesture/vertical physics using
   * Phase 3A's exact fixed-timestep clock and lifecycle rules.
   */
  fun advance(
    elapsedSeconds: Double,
    groundContact: GroundContactInput = GroundContactInput.Airborne,
  ): TraversalSimulationTickResult {
    val foundationTick = foundation.advance(elapsedSeconds)
    if (foundationTick.ignoredBecauseNotRunning) {
      return TraversalSimulationTickResult(
        state = copy(foundation = foundationTick.state),
        foundationTick = foundationTick,
      )
    }

    val stepNanos = foundation.clock.config.fixedStepNanos
    val stepSeconds = foundation.clock.config.fixedStepSeconds

    var currentGesture = gesture
    var currentPhysics = verticalPhysics
    var currentClockNanos = gestureClockNanos
    val allCommands = mutableListOf<TraversalGestureCommand>()
    val allTransitions = mutableListOf<MovementStateTransition>()
    val allAerialRequests = mutableListOf<AerialAbilityRequestRecord>()
    var anyApex = false
    var anyLanded = false

    repeat(foundationTick.stepsExecuted) {
      currentClockNanos += stepNanos
      val clockMs = currentClockNanos / NANOS_PER_MS
      val gestureTick = currentGesture.advanceTime(clockMs)
      currentGesture = gestureTick.state

      if (gestureTick.commands.isNotEmpty()) {
        allCommands.addAll(gestureTick.commands)
        val (postCmdPhysics, cmdTransitions, cmdAerials) = applyGestureCommands(
          currentPhysics = currentPhysics,
          commands = gestureTick.commands,
        )
        currentPhysics = postCmdPhysics
        allTransitions.addAll(cmdTransitions)
        allAerialRequests.addAll(cmdAerials)
      }

      val physicsStep = currentPhysics.advanceStep(stepSeconds, groundContact)
      currentPhysics = physicsStep.state
      physicsStep.stateTransition?.let { allTransitions.add(it) }
      if (physicsStep.reachedApex) anyApex = true
      if (physicsStep.landed) anyLanded = true
    }

    return TraversalSimulationTickResult(
      state = copy(
        foundation = foundationTick.state,
        gesture = currentGesture,
        verticalPhysics = currentPhysics,
        gestureClockNanos = currentClockNanos,
      ),
      foundationTick = foundationTick,
      emittedCommands = allCommands.toList(),
      stateTransitions = allTransitions.toList(),
      aerialAbilityRequests = allAerialRequests.toList(),
      reachedApex = anyApex,
      landed = anyLanded,
    )
  }

  private fun applyGestureCommands(
    currentPhysics: VerticalPhysicsState,
    commands: List<TraversalGestureCommand>,
  ): Triple<VerticalPhysicsState, List<MovementStateTransition>, List<AerialAbilityRequestRecord>> {
    var physics = currentPhysics
    val transitions = mutableListOf<MovementStateTransition>()
    val aerials = mutableListOf<AerialAbilityRequestRecord>()

    for (cmd in commands) {
      when (cmd) {
        is TraversalGestureCommand.ShortJump -> {
          val res = physics.requestJump(JumpKind.SHORT)
          physics = res.state
          res.stateTransition?.let { transitions.add(it) }
        }
        is TraversalGestureCommand.LongJump -> {
          val res = physics.requestJump(JumpKind.LONG)
          physics = res.state
          res.stateTransition?.let { transitions.add(it) }
        }
        is TraversalGestureCommand.RequestAerialAbility -> {
          aerials.add(
            AerialAbilityRequestRecord(
              timestampMs = cmd.timestampMs,
              worldY = physics.positionY,
              velocityY = physics.velocityY,
              wasAirborne = physics.isAirborne,
            ),
          )
        }
      }
    }
    return Triple(physics, transitions, aerials)
  }

  companion object {
    private const val NANOS_PER_MS: Long = 1_000_000L

    fun forLevelDimensions(
      dimensions: LevelDimensions,
      viewport: ViewportDimensions,
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      gestureConfig: TraversalGestureConfig = TraversalGestureConfig(),
      jumpPhysicsConfig: JumpPhysicsConfig = JumpPhysicsConfig(),
    ): CharacterTraversalSimulationState {
      val foundation = SimulationFoundationState.forLevelDimensions(
        dimensions = dimensions,
        viewport = viewport,
        clockConfig = clockConfig,
      )
      return CharacterTraversalSimulationState(
        foundation = foundation,
        gesture = TraversalGestureState(config = gestureConfig),
        verticalPhysics = VerticalPhysicsState(
          config = jumpPhysicsConfig,
          positionY = dimensions.baselineGroundY,
          velocityY = 0f,
          movementState = CharacterMovementState.GROUNDED,
        ),
        initialGroundY = dimensions.baselineGroundY,
      )
    }
  }
}
