package com.example.domain.simulation

import com.example.domain.level.LevelDimensions
import kotlin.math.abs
import kotlin.math.min

/**
 * Fixed deployed squad size for Mobius Heroes side-scrolling traversal.
 */
const val SQUAD_SIZE: Int = 3

/**
 * Explicit status describing a squad member's horizontal/vertical formation alignment
 * and bounded rejoining behavior.
 */
enum class FormationRejoinStatus {
  /** Member is aligned at its target formation offset within tolerance and safe separation bounds. */
  IN_FORMATION,

  /** Member is deterministically closing a bounded horizontal offset gap toward its target slot. */
  REJOINING,

  /** Rejoin is intentionally deferred because the member's aerial ability is currently active. */
  SUSPENDED_FOR_ABILITY,

  /** Separation exceeded configured safe bounds; member will NOT silently teleport back. */
  CANNOT_REJOIN_SEPARATION_EXCEEDED,
}

/**
 * Tunable formation spacing and bounded rejoining configuration for the 3-character squad.
 *
 * All offsets are expressed in logical world units relative to Phase 3A's shared horizontal
 * progression anchor (`foundation.progression.positionX`).
 */
data class SquadFormationConfig(
  val slotOffsetsX: List<Float> = DEFAULT_SLOT_OFFSETS_X,
  val minAllowedOffsetDeltaFromTarget: Float = DEFAULT_MIN_OFFSET_DELTA,
  val maxAllowedOffsetDeltaFromTarget: Float = DEFAULT_MAX_OFFSET_DELTA,
  val maxAcceptableHorizontalSeparation: Float = DEFAULT_MAX_HORIZONTAL_SEPARATION,
  val maxAcceptableVerticalSeparation: Float = DEFAULT_MAX_VERTICAL_SEPARATION,
  val rejoinHorizontalSpeedUnitsPerSec: Float = DEFAULT_REJOIN_SPEED_UNITS_PER_SEC,
  val inFormationToleranceUnits: Float = DEFAULT_IN_FORMATION_TOLERANCE,
) {
  init {
    require(slotOffsetsX.size == SQUAD_SIZE) {
      "SquadFormationConfig.slotOffsetsX must define exactly $SQUAD_SIZE offsets, got ${slotOffsetsX.size}."
    }
    slotOffsetsX.forEachIndexed { idx, offset ->
      require(offset.isFinite()) { "slotOffsetsX[$idx] must be finite, got $offset." }
    }
    require(minAllowedOffsetDeltaFromTarget.isFinite() && minAllowedOffsetDeltaFromTarget <= 0f) {
      "minAllowedOffsetDeltaFromTarget must be finite and <= 0, got $minAllowedOffsetDeltaFromTarget."
    }
    require(maxAllowedOffsetDeltaFromTarget.isFinite() && maxAllowedOffsetDeltaFromTarget >= 0f) {
      "maxAllowedOffsetDeltaFromTarget must be finite and >= 0, got $maxAllowedOffsetDeltaFromTarget."
    }
    require(maxAcceptableHorizontalSeparation.isFinite() && maxAcceptableHorizontalSeparation > 0f) {
      "maxAcceptableHorizontalSeparation must be finite and > 0, got $maxAcceptableHorizontalSeparation."
    }
    require(maxAcceptableVerticalSeparation.isFinite() && maxAcceptableVerticalSeparation > 0f) {
      "maxAcceptableVerticalSeparation must be finite and > 0, got $maxAcceptableVerticalSeparation."
    }
    require(rejoinHorizontalSpeedUnitsPerSec.isFinite() && rejoinHorizontalSpeedUnitsPerSec > 0f) {
      "rejoinHorizontalSpeedUnitsPerSec must be finite and > 0, got $rejoinHorizontalSpeedUnitsPerSec."
    }
    require(inFormationToleranceUnits.isFinite() && inFormationToleranceUnits >= 0f) {
      "inFormationToleranceUnits must be finite and >= 0, got $inFormationToleranceUnits."
    }
  }

  fun targetOffsetForSlot(slotIndex: Int): Float = slotOffsetsX[slotIndex]

  fun clampAbilityOffset(targetOffsetX: Float, candidateOffsetX: Float): Float {
    val minX = targetOffsetX + minAllowedOffsetDeltaFromTarget
    val maxX = targetOffsetX + maxAllowedOffsetDeltaFromTarget
    return candidateOffsetX.coerceIn(minX, maxX)
  }

  companion object {
    val DEFAULT_SLOT_OFFSETS_X: List<Float> = listOf(0f, -56f, -112f)
    const val DEFAULT_MIN_OFFSET_DELTA: Float = -120f
    const val DEFAULT_MAX_OFFSET_DELTA: Float = 96f
    const val DEFAULT_MAX_HORIZONTAL_SEPARATION: Float = 160f
    const val DEFAULT_MAX_VERTICAL_SEPARATION: Float = 420f
    const val DEFAULT_REJOIN_SPEED_UNITS_PER_SEC: Float = 140f
    const val DEFAULT_IN_FORMATION_TOLERANCE: Float = 0.01f
  }
}

/**
 * Per-slot external ground contact inputs supplied by a caller or future collision layer.
 * Phase 3B-2 does not implement terrain, platform, or slope collision.
 */
data class SquadGroundContactInput(
  val contactsBySlot: List<GroundContactInput>,
) {
  init {
    require(contactsBySlot.size == SQUAD_SIZE) {
      "SquadGroundContactInput must provide exactly $SQUAD_SIZE entries, got ${contactsBySlot.size}."
    }
  }

  operator fun get(slotIndex: Int): GroundContactInput = contactsBySlot[slotIndex]

  companion object {
    fun uniform(contact: GroundContactInput): SquadGroundContactInput =
      SquadGroundContactInput(List(SQUAD_SIZE) { contact })
  }
}

/**
 * Per-character jump command dispatch outcome.
 */
data class SquadMemberJumpOutcome(
  val slotIndex: Int,
  val characterId: String,
  val jumpKind: JumpKind,
  val accepted: Boolean,
  val stateTransition: MovementStateTransition? = null,
)

/**
 * Per-character aerial ability activation dispatch outcome.
 */
data class SquadMemberAbilityOutcome(
  val slotIndex: Int,
  val characterId: String,
  val result: AerialAbilityActivationResult,
)

/**
 * Per-character summary produced for a simulation tick.
 */
data class SquadMemberStepSummary(
  val slotIndex: Int,
  val characterId: String,
  val transitions: List<MovementStateTransition> = emptyList(),
  val reachedApex: Boolean = false,
  val landed: Boolean = false,
  val abilityTerminations: List<AerialAbilityTerminationReason> = emptyList(),
  val rejoinStatus: FormationRejoinStatus,
)

/**
 * Immutable simulation state for one deployed member of the 3-character squad.
 */
data class SquadMemberState(
  val slotIndex: Int,
  val characterId: String,
  val targetFormationOffsetX: Float,
  val currentFormationOffsetX: Float = targetFormationOffsetX,
  val verticalPhysics: VerticalPhysicsState = VerticalPhysicsState(),
  val abilityState: AerialAbilityRuntimeState,
  val rejoinStatus: FormationRejoinStatus = FormationRejoinStatus.IN_FORMATION,
) {
  init {
    require(slotIndex in 0 until SQUAD_SIZE) {
      "SquadMemberState.slotIndex must be in 0 until $SQUAD_SIZE, got $slotIndex."
    }
    require(characterId.isNotBlank()) { "SquadMemberState.characterId must not be blank." }
    require(targetFormationOffsetX.isFinite()) {
      "targetFormationOffsetX must be finite, got $targetFormationOffsetX."
    }
    require(currentFormationOffsetX.isFinite()) {
      "currentFormationOffsetX must be finite, got $currentFormationOffsetX."
    }
  }

  val horizontalFormationError: Float
    get() = currentFormationOffsetX - targetFormationOffsetX

  fun worldPosition(sharedProgressionX: Float): WorldPoint = WorldPoint(
    x = sharedProgressionX + currentFormationOffsetX,
    y = verticalPhysics.positionY,
  )
}

/**
 * Result of routing a [TouchEvent] into [SquadTraversalSimulationState].
 */
data class SquadTouchResult(
  val state: SquadTraversalSimulationState,
  val emittedCommands: List<TraversalGestureCommand> = emptyList(),
  val jumpOutcomes: List<SquadMemberJumpOutcome> = emptyList(),
  val abilityOutcomes: List<SquadMemberAbilityOutcome> = emptyList(),
  val rejection: GestureInputRejection? = null,
  val ignoredBecauseNotRunning: Boolean = false,
)

/**
 * Result of advancing [SquadTraversalSimulationState] by an explicit elapsed duration.
 */
data class SquadSimulationTickResult(
  val state: SquadTraversalSimulationState,
  val foundationTick: SimulationTickResult,
  val emittedCommands: List<TraversalGestureCommand> = emptyList(),
  val jumpOutcomes: List<SquadMemberJumpOutcome> = emptyList(),
  val abilityOutcomes: List<SquadMemberAbilityOutcome> = emptyList(),
  val memberSummaries: List<SquadMemberStepSummary>,
)

/**
 * Result of dispatching a lifecycle event to [SquadTraversalSimulationState].
 */
data class SquadLifecycleResult(
  val state: SquadTraversalSimulationState,
  val commandResult: SimulationCommandResult,
) {
  val accepted: Boolean get() = commandResult.accepted
}

/**
 * Deterministic, pure-Kotlin three-character squad traversal simulation extending Phase 3A's
 * [SimulationFoundationState] and Phase 3B-1's [TraversalGestureState] & [VerticalPhysicsState]
 * without modifying or duplicating either layer.
 *
 * Key invariants:
 * - Exactly 3 deployed character slots with unique stable character IDs.
 * - Shared forward-only automatic horizontal world progression (`foundation.progression`).
 * - Independent per-character vertical positions, velocities, movement states, and aerial abilities.
 * - Extensible character-to-ability dispatch via [AerialAbilityRegistry] (no hardcoded per-hero branches).
 * - Bounded, monotonic horizontal formation rejoining with explicit separation-exceeded diagnostics.
 */
data class SquadTraversalSimulationState(
  val foundation: SimulationFoundationState,
  val gesture: TraversalGestureState = TraversalGestureState(),
  val members: List<SquadMemberState>,
  val formationConfig: SquadFormationConfig = SquadFormationConfig(),
  val abilityRegistry: AerialAbilityRegistry = AerialAbilityRegistry.default(),
  val initialGroundY: Float = 0f,
  val gestureClockNanos: Long = 0L,
) {
  init {
    require(members.size == SQUAD_SIZE) {
      "SquadTraversalSimulationState requires exactly $SQUAD_SIZE deployed members, got ${members.size}."
    }
    members.forEachIndexed { index, member ->
      require(member.slotIndex == index) {
        "Member at list index $index has mismatched slotIndex ${member.slotIndex}."
      }
    }
    val uniqueIds = members.map { it.characterId }.toSet()
    require(uniqueIds.size == SQUAD_SIZE) {
      "Deployed squad character IDs must be unique, got ${members.map { it.characterId }}."
    }
    require(initialGroundY.isFinite()) { "initialGroundY must be finite, got $initialGroundY." }
    require(gestureClockNanos >= 0L) { "gestureClockNanos must be >= 0, got $gestureClockNanos." }
  }

  fun memberAt(slotIndex: Int): SquadMemberState = members[slotIndex]

  fun memberById(characterId: String): SquadMemberState? =
    members.firstOrNull { it.characterId == characterId }

  fun worldPositionOf(slotIndex: Int): WorldPoint =
    members[slotIndex].worldPosition(foundation.progression.positionX)

  fun start(): SquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.START)

  fun pause(): SquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.PAUSE)

  fun resume(): SquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.RESUME)

  fun stop(): SquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.STOP)

  fun restart(): SquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.RESTART)

  /**
   * Applies an explicit [SimulationLifecycleEvent] to the squad simulation.
   *
   * - `PAUSE` / `STOP` freeze all 3 members' vertical physics, ability timers, and formation offsets.
   * - `RESUME` clears stale clock remainder via Phase 3A so there is zero time jump.
   * - `RESTART` cleanly resets progression, clock, gesture state, and all 3 squad members.
   */
  fun applyLifecycleEvent(event: SimulationLifecycleEvent): SquadLifecycleResult {
    val cmd = foundation.applyLifecycleEvent(event)
    if (!cmd.accepted) {
      return SquadLifecycleResult(state = this, commandResult = cmd)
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

      SimulationLifecycleEvent.RESTART -> {
        val resetMembers = members.map { member ->
          val targetOffset = formationConfig.targetOffsetForSlot(member.slotIndex)
          member.copy(
            targetFormationOffsetX = targetOffset,
            currentFormationOffsetX = targetOffset,
            verticalPhysics = member.verticalPhysics.resetGrounded(initialGroundY),
            abilityState = abilityRegistry.initialStateFor(member.characterId),
            rejoinStatus = FormationRejoinStatus.IN_FORMATION,
          )
        }
        copy(
          foundation = cmd.state,
          gesture = gesture.clearPending(resetTimestampHistory = true),
          members = resetMembers,
          gestureClockNanos = 0L,
        )
      }
    }
    return SquadLifecycleResult(state = nextState, commandResult = cmd)
  }

  /**
   * Explicitly cancels an active aerial ability for the member at [slotIndex], returning
   * ordinary gravity control cleanly while keeping all other squad members untouched.
   */
  fun cancelMemberAbility(slotIndex: Int): SquadTraversalSimulationState {
    require(slotIndex in 0 until SQUAD_SIZE) { "Invalid slotIndex $slotIndex." }
    val member = members[slotIndex]
    val handler = abilityRegistry.handlerFor(member.characterId) ?: return this
    if (!member.abilityState.isActive) return this

    val (cancelledAbility, updatedPhysics) = handler.cancel(member.abilityState, member.verticalPhysics)
    val updatedMembers = members.toMutableList()
    updatedMembers[slotIndex] = member.copy(
      abilityState = cancelledAbility,
      verticalPhysics = updatedPhysics,
    )
    return copy(members = updatedMembers.toList())
  }

  /**
   * Feeds a raw [TouchEvent] into Phase 3B-1's shared [TraversalGestureState] and distributes
   * any emitted command independently to all 3 deployed characters.
   */
  fun onTouchEvent(event: TouchEvent): SquadTouchResult {
    if (foundation.lifecycle != SimulationLifecycleState.RUNNING) {
      return SquadTouchResult(state = this, ignoredBecauseNotRunning = true)
    }

    val gestureRes = gesture.onTouchEvent(event)
    if (gestureRes.wasRejected) {
      return SquadTouchResult(state = this, rejection = gestureRes.rejection)
    }

    val eventNanos = event.timestampMs * NANOS_PER_MS
    val updatedClockNanos = maxOf(gestureClockNanos, eventNanos)
    val dispatch = dispatchCommands(members, gestureRes.commands)

    return SquadTouchResult(
      state = copy(
        gesture = gestureRes.state,
        members = dispatch.members,
        gestureClockNanos = updatedClockNanos,
      ),
      emittedCommands = gestureRes.commands,
      jumpOutcomes = dispatch.jumpOutcomes,
      abilityOutcomes = dispatch.abilityOutcomes,
    )
  }

  /**
   * Advances the entire 3-character squad simulation by [elapsedSeconds] using Phase 3A's
   * exact fixed-timestep clock and automatic horizontal progression.
   */
  fun advance(
    elapsedSeconds: Double,
    groundContacts: SquadGroundContactInput = SquadGroundContactInput.uniform(GroundContactInput.Airborne),
  ): SquadSimulationTickResult {
    val foundationTick = foundation.advance(elapsedSeconds)
    if (foundationTick.ignoredBecauseNotRunning) {
      return SquadSimulationTickResult(
        state = copy(foundation = foundationTick.state),
        foundationTick = foundationTick,
        memberSummaries = members.map {
          SquadMemberStepSummary(
            slotIndex = it.slotIndex,
            characterId = it.characterId,
            rejoinStatus = it.rejoinStatus,
          )
        },
      )
    }

    val stepNanos = foundation.clock.config.fixedStepNanos
    val stepSeconds = foundation.clock.config.fixedStepSeconds

    var currentGesture = gesture
    var currentMembers = members
    var currentClockNanos = gestureClockNanos

    val allCommands = mutableListOf<TraversalGestureCommand>()
    val allJumpOutcomes = mutableListOf<SquadMemberJumpOutcome>()
    val allAbilityOutcomes = mutableListOf<SquadMemberAbilityOutcome>()

    val transitionsPerSlot = List(SQUAD_SIZE) { mutableListOf<MovementStateTransition>() }
    val apexPerSlot = BooleanArray(SQUAD_SIZE)
    val landedPerSlot = BooleanArray(SQUAD_SIZE)
    val terminationsPerSlot = List(SQUAD_SIZE) { mutableListOf<AerialAbilityTerminationReason>() }

    repeat(foundationTick.stepsExecuted) {
      currentClockNanos += stepNanos
      val clockMs = currentClockNanos / NANOS_PER_MS
      val gestureTick = currentGesture.advanceTime(clockMs)
      currentGesture = gestureTick.state

      if (gestureTick.commands.isNotEmpty()) {
        allCommands.addAll(gestureTick.commands)
        val dispatch = dispatchCommands(currentMembers, gestureTick.commands)
        currentMembers = dispatch.members
        allJumpOutcomes.addAll(dispatch.jumpOutcomes)
        allAbilityOutcomes.addAll(dispatch.abilityOutcomes)
        dispatch.jumpOutcomes.forEach { outcome ->
          outcome.stateTransition?.let { transitionsPerSlot[outcome.slotIndex].add(it) }
        }
        dispatch.abilityTransitions.forEach { (slot, transition) ->
          transitionsPerSlot[slot].add(transition)
        }
      }

      // Step vertical physics & active aerial abilities independently per slot.
      val steppedMembers = currentMembers.map { member ->
        val slotContact = groundContacts[member.slotIndex]
        val handler = abilityRegistry.handlerFor(member.characterId)

        if (member.abilityState.isActive && handler != null) {
          val abilityStep = handler.advanceActiveStep(
            abilityState = member.abilityState,
            verticalPhysics = member.verticalPhysics,
            stepSeconds = stepSeconds,
            groundContact = slotContact,
          )
          abilityStep.stateTransition?.let { transitionsPerSlot[member.slotIndex].add(it) }
          if (abilityStep.reachedApex) apexPerSlot[member.slotIndex] = true
          if (abilityStep.landed) landedPerSlot[member.slotIndex] = true
          abilityStep.terminatedReason?.let { terminationsPerSlot[member.slotIndex].add(it) }

          val nextOffsetX = if (abilityStep.horizontalOffsetDelta != 0f) {
            formationConfig.clampAbilityOffset(
              targetOffsetX = member.targetFormationOffsetX,
              candidateOffsetX = member.currentFormationOffsetX + abilityStep.horizontalOffsetDelta,
            )
          } else {
            member.currentFormationOffsetX
          }

          member.copy(
            currentFormationOffsetX = nextOffsetX,
            verticalPhysics = abilityStep.verticalPhysics,
            abilityState = abilityStep.abilityState,
          )
        } else {
          val physicsStep = member.verticalPhysics.advanceStep(stepSeconds, slotContact)
          physicsStep.stateTransition?.let { transitionsPerSlot[member.slotIndex].add(it) }
          if (physicsStep.reachedApex) apexPerSlot[member.slotIndex] = true
          val updatedAbility = if (physicsStep.landed) {
            landedPerSlot[member.slotIndex] = true
            handler?.onLanded(member.abilityState) ?: member.abilityState
          } else {
            member.abilityState
          }
          member.copy(
            verticalPhysics = physicsStep.state,
            abilityState = updatedAbility,
          )
        }
      }

      // Apply bounded, non-oscillating, non-teleporting formation rejoin across the squad.
      currentMembers = applyBoundedFormationRejoin(steppedMembers, stepSeconds)
    }

    val summaries = currentMembers.map { member ->
      SquadMemberStepSummary(
        slotIndex = member.slotIndex,
        characterId = member.characterId,
        transitions = transitionsPerSlot[member.slotIndex].toList(),
        reachedApex = apexPerSlot[member.slotIndex],
        landed = landedPerSlot[member.slotIndex],
        abilityTerminations = terminationsPerSlot[member.slotIndex].toList(),
        rejoinStatus = member.rejoinStatus,
      )
    }

    return SquadSimulationTickResult(
      state = copy(
        foundation = foundationTick.state,
        gesture = currentGesture,
        members = currentMembers,
        gestureClockNanos = currentClockNanos,
      ),
      foundationTick = foundationTick,
      emittedCommands = allCommands.toList(),
      jumpOutcomes = allJumpOutcomes.toList(),
      abilityOutcomes = allAbilityOutcomes.toList(),
      memberSummaries = summaries,
    )
  }

  private fun applyBoundedFormationRejoin(
    steppedMembers: List<SquadMemberState>,
    stepSeconds: Double,
  ): List<SquadMemberState> {
    // Median Y of the 3 members serves as a robust vertical anchor: if 1 member is far out of
    // vertical bounds while the other 2 remain together, only the separated member is flagged.
    val sortedY = steppedMembers.map { it.verticalPhysics.positionY }.sorted()
    val medianY = sortedY[1]
    val maxStepMove = (formationConfig.rejoinHorizontalSpeedUnitsPerSec.toDouble() * stepSeconds).toFloat()

    return steppedMembers.map { member ->
      if (member.abilityState.isActive) {
        // Never override, cancel, or fight an active aerial ability's movement behavior.
        member.copy(rejoinStatus = FormationRejoinStatus.SUSPENDED_FOR_ABILITY)
      } else {
        val horizontalError = member.currentFormationOffsetX - member.targetFormationOffsetX
        val absHorizontalError = abs(horizontalError)
        val absVerticalDelta = abs(member.verticalPhysics.positionY - medianY)

        if (absHorizontalError > formationConfig.maxAcceptableHorizontalSeparation ||
          absVerticalDelta > formationConfig.maxAcceptableVerticalSeparation
        ) {
          // Explicit safe-separation failure: do NOT silently teleport back into formation.
          member.copy(rejoinStatus = FormationRejoinStatus.CANNOT_REJOIN_SEPARATION_EXCEEDED)
        } else if (absHorizontalError <= formationConfig.inFormationToleranceUnits) {
          member.copy(
            currentFormationOffsetX = member.targetFormationOffsetX,
            rejoinStatus = FormationRejoinStatus.IN_FORMATION,
          )
        } else {
          val moveMagnitude = min(absHorizontalError, maxStepMove)
          val nextOffset = if (horizontalError > 0f) {
            member.currentFormationOffsetX - moveMagnitude
          } else {
            member.currentFormationOffsetX + moveMagnitude
          }
          val remainingError = abs(nextOffset - member.targetFormationOffsetX)
          val aligned = remainingError <= formationConfig.inFormationToleranceUnits
          member.copy(
            currentFormationOffsetX = if (aligned) member.targetFormationOffsetX else nextOffset,
            rejoinStatus = if (aligned) {
              FormationRejoinStatus.IN_FORMATION
            } else {
              FormationRejoinStatus.REJOINING
            },
          )
        }
      }
    }
  }

  private data class CommandDispatchResult(
    val members: List<SquadMemberState>,
    val jumpOutcomes: List<SquadMemberJumpOutcome>,
    val abilityOutcomes: List<SquadMemberAbilityOutcome>,
    val abilityTransitions: List<Pair<Int, MovementStateTransition>>,
  )

  private fun dispatchCommands(
    currentMembers: List<SquadMemberState>,
    commands: List<TraversalGestureCommand>,
  ): CommandDispatchResult {
    var workingMembers = currentMembers
    val jumpOutcomes = mutableListOf<SquadMemberJumpOutcome>()
    val abilityOutcomes = mutableListOf<SquadMemberAbilityOutcome>()
    val abilityTransitions = mutableListOf<Pair<Int, MovementStateTransition>>()

    for (cmd in commands) {
      when (cmd) {
        is TraversalGestureCommand.ShortJump -> {
          workingMembers = workingMembers.map { member ->
            val res = member.verticalPhysics.requestJump(JumpKind.SHORT)
            jumpOutcomes.add(
              SquadMemberJumpOutcome(
                slotIndex = member.slotIndex,
                characterId = member.characterId,
                jumpKind = JumpKind.SHORT,
                accepted = res.accepted,
                stateTransition = res.stateTransition,
              ),
            )
            member.copy(verticalPhysics = res.state)
          }
        }

        is TraversalGestureCommand.LongJump -> {
          workingMembers = workingMembers.map { member ->
            val res = member.verticalPhysics.requestJump(JumpKind.LONG)
            jumpOutcomes.add(
              SquadMemberJumpOutcome(
                slotIndex = member.slotIndex,
                characterId = member.characterId,
                jumpKind = JumpKind.LONG,
                accepted = res.accepted,
                stateTransition = res.stateTransition,
              ),
            )
            member.copy(verticalPhysics = res.state)
          }
        }

        is TraversalGestureCommand.RequestAerialAbility -> {
          workingMembers = workingMembers.map { member ->
            val handler = abilityRegistry.handlerFor(member.characterId)
            if (handler == null) {
              abilityOutcomes.add(
                SquadMemberAbilityOutcome(
                  slotIndex = member.slotIndex,
                  characterId = member.characterId,
                  result = AerialAbilityActivationResult.Rejected(
                    characterId = member.characterId,
                    abilityId = null,
                    reason = AerialAbilityRejectionReason.NO_ABILITY_REGISTERED,
                  ),
                ),
              )
              member
            } else {
              val activation = handler.tryActivate(
                characterId = member.characterId,
                currentAbilityState = member.abilityState,
                verticalPhysics = member.verticalPhysics,
              )
              abilityOutcomes.add(
                SquadMemberAbilityOutcome(
                  slotIndex = member.slotIndex,
                  characterId = member.characterId,
                  result = activation.result,
                ),
              )
              activation.stateTransition?.let { abilityTransitions.add(member.slotIndex to it) }
              member.copy(
                verticalPhysics = activation.verticalPhysics,
                abilityState = activation.abilityState,
                rejoinStatus = if (activation.abilityState.isActive) {
                  FormationRejoinStatus.SUSPENDED_FOR_ABILITY
                } else {
                  member.rejoinStatus
                },
              )
            }
          }
        }
      }
    }

    return CommandDispatchResult(
      members = workingMembers,
      jumpOutcomes = jumpOutcomes,
      abilityOutcomes = abilityOutcomes,
      abilityTransitions = abilityTransitions,
    )
  }

  companion object {
    private const val NANOS_PER_MS: Long = 1_000_000L

    /**
     * Constructs a 3-character [SquadTraversalSimulationState] bound to any Phase 2 [LevelDimensions].
     */
    fun forLevelDimensions(
      dimensions: LevelDimensions,
      viewport: ViewportDimensions,
      deployedCharacterIds: List<String> = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      gestureConfig: TraversalGestureConfig = TraversalGestureConfig(),
      jumpPhysicsConfig: JumpPhysicsConfig = JumpPhysicsConfig(),
      formationConfig: SquadFormationConfig = SquadFormationConfig(),
      abilityRegistry: AerialAbilityRegistry = AerialAbilityRegistry.default(),
    ): SquadTraversalSimulationState {
      require(deployedCharacterIds.size == SQUAD_SIZE) {
        "deployedCharacterIds must contain exactly $SQUAD_SIZE character IDs, got ${deployedCharacterIds.size}."
      }
      val foundation = SimulationFoundationState.forLevelDimensions(
        dimensions = dimensions,
        viewport = viewport,
        clockConfig = clockConfig,
      )
      val initialMembers = deployedCharacterIds.mapIndexed { slotIndex, characterId ->
        val offsetX = formationConfig.targetOffsetForSlot(slotIndex)
        SquadMemberState(
          slotIndex = slotIndex,
          characterId = characterId,
          targetFormationOffsetX = offsetX,
          currentFormationOffsetX = offsetX,
          verticalPhysics = VerticalPhysicsState(
            config = jumpPhysicsConfig,
            positionY = dimensions.baselineGroundY,
            velocityY = 0f,
            movementState = CharacterMovementState.GROUNDED,
          ),
          abilityState = abilityRegistry.initialStateFor(characterId),
          rejoinStatus = FormationRejoinStatus.IN_FORMATION,
        )
      }
      return SquadTraversalSimulationState(
        foundation = foundation,
        gesture = TraversalGestureState(config = gestureConfig),
        members = initialMembers,
        formationConfig = formationConfig,
        abilityRegistry = abilityRegistry,
        initialGroundY = dimensions.baselineGroundY,
      )
    }
  }
}
