package com.example.domain.simulation

import kotlin.math.min

/**
 * Tunable configuration for Sonic's Air Burst aerial ability (`hero_slot_01`).
 *
 * Produces a crisp, bounded upward and forward aerial burst over a short window without
 * permitting infinite airborne travel or overriding automatic world scrolling.
 */
data class SonicAirBurstConfig(
  val burstDurationSeconds: Double = DEFAULT_BURST_DURATION_SECONDS,
  val burstMinUpwardVelocityUnitsPerSec: Float = DEFAULT_BURST_MIN_UPWARD_VELOCITY,
  val ascendingVelocityBonusUnitsPerSec: Float = DEFAULT_ASCENDING_BONUS,
  val maxBurstUpwardVelocityUnitsPerSec: Float = DEFAULT_MAX_BURST_VELOCITY,
  val burstGravityMultiplier: Float = DEFAULT_BURST_GRAVITY_MULTIPLIER,
  val forwardOffsetSurgeSpeedUnitsPerSec: Float = DEFAULT_FORWARD_SURGE_SPEED,
) {
  init {
    require(burstDurationSeconds.isFinite() && burstDurationSeconds > 0.0) {
      "burstDurationSeconds must be finite and > 0.0, got $burstDurationSeconds."
    }
    require(burstMinUpwardVelocityUnitsPerSec.isFinite() && burstMinUpwardVelocityUnitsPerSec > 0f) {
      "burstMinUpwardVelocityUnitsPerSec must be finite and > 0, got $burstMinUpwardVelocityUnitsPerSec."
    }
    require(ascendingVelocityBonusUnitsPerSec.isFinite() && ascendingVelocityBonusUnitsPerSec >= 0f) {
      "ascendingVelocityBonusUnitsPerSec must be finite and >= 0, got $ascendingVelocityBonusUnitsPerSec."
    }
    require(maxBurstUpwardVelocityUnitsPerSec.isFinite() && maxBurstUpwardVelocityUnitsPerSec >= burstMinUpwardVelocityUnitsPerSec) {
      "maxBurstUpwardVelocityUnitsPerSec must be >= burstMinUpwardVelocityUnitsPerSec."
    }
    require(burstGravityMultiplier.isFinite() && burstGravityMultiplier > 0f && burstGravityMultiplier <= 1f) {
      "burstGravityMultiplier must be finite and in (0, 1], got $burstGravityMultiplier."
    }
    require(forwardOffsetSurgeSpeedUnitsPerSec.isFinite() && forwardOffsetSurgeSpeedUnitsPerSec >= 0f) {
      "forwardOffsetSurgeSpeedUnitsPerSec must be finite and >= 0, got $forwardOffsetSurgeSpeedUnitsPerSec."
    }
  }

  companion object {
    const val DEFAULT_BURST_DURATION_SECONDS: Double = 0.22
    const val DEFAULT_BURST_MIN_UPWARD_VELOCITY: Float = 420f
    const val DEFAULT_ASCENDING_BONUS: Float = 140f
    const val DEFAULT_MAX_BURST_VELOCITY: Float = 760f
    const val DEFAULT_BURST_GRAVITY_MULTIPLIER: Float = 0.45f
    const val DEFAULT_FORWARD_SURGE_SPEED: Float = 200f
  }
}

/**
 * Tunable configuration for Tails' Flight / Hover aerial ability (`hero_slot_02`).
 *
 * Provides sustained, controlled aerial hover/lift bounded strictly by a finite flight energy
 * budget. Never freezes gravity permanently and transitions cleanly back to descending physics.
 */
data class TailsFlightConfig(
  val maxFlightDurationSeconds: Double = DEFAULT_MAX_FLIGHT_DURATION_SECONDS,
  val targetHoverVelocityY: Float = DEFAULT_TARGET_HOVER_VELOCITY_Y,
  val verticalVelocityBlendRatePerSec: Float = DEFAULT_VERTICAL_BLEND_RATE,
  val horizontalOffsetDriftUnitsPerSec: Float = DEFAULT_HORIZONTAL_DRIFT,
) {
  init {
    require(maxFlightDurationSeconds.isFinite() && maxFlightDurationSeconds > 0.0) {
      "maxFlightDurationSeconds must be finite and > 0.0, got $maxFlightDurationSeconds."
    }
    require(targetHoverVelocityY.isFinite()) {
      "targetHoverVelocityY must be finite, got $targetHoverVelocityY."
    }
    require(verticalVelocityBlendRatePerSec.isFinite() && verticalVelocityBlendRatePerSec > 0f) {
      "verticalVelocityBlendRatePerSec must be finite and > 0, got $verticalVelocityBlendRatePerSec."
    }
    require(horizontalOffsetDriftUnitsPerSec.isFinite()) {
      "horizontalOffsetDriftUnitsPerSec must be finite, got $horizontalOffsetDriftUnitsPerSec."
    }
  }

  companion object {
    const val DEFAULT_MAX_FLIGHT_DURATION_SECONDS: Double = 0.90
    const val DEFAULT_TARGET_HOVER_VELOCITY_Y: Float = 45f
    const val DEFAULT_VERTICAL_BLEND_RATE: Float = 9.0f
    const val DEFAULT_HORIZONTAL_DRIFT: Float = 0f
  }
}

/**
 * Tunable configuration for Knuckles' Glide aerial ability (`hero_slot_03`).
 *
 * Provides a controlled reduced-gravity descent paired with a bounded forward glide offset
 * anchored to automatic world progression. Terminates cleanly on duration expiry, landing, or cancel.
 */
data class KnucklesGlideConfig(
  val maxGlideDurationSeconds: Double = DEFAULT_MAX_GLIDE_DURATION_SECONDS,
  val glideGravityMultiplier: Float = DEFAULT_GLIDE_GRAVITY_MULTIPLIER,
  val maxGlideDescentSpeedUnitsPerSec: Float = DEFAULT_MAX_GLIDE_DESCENT_SPEED,
  val entryUpwardVelocityDamping: Float = DEFAULT_ENTRY_UPWARD_DAMPING,
  val glideForwardOffsetSpeedUnitsPerSec: Float = DEFAULT_GLIDE_FORWARD_SPEED,
) {
  init {
    require(maxGlideDurationSeconds.isFinite() && maxGlideDurationSeconds > 0.0) {
      "maxGlideDurationSeconds must be finite and > 0.0, got $maxGlideDurationSeconds."
    }
    require(glideGravityMultiplier.isFinite() && glideGravityMultiplier > 0f && glideGravityMultiplier < 1f) {
      "glideGravityMultiplier must be finite and in (0, 1), got $glideGravityMultiplier."
    }
    require(maxGlideDescentSpeedUnitsPerSec.isFinite() && maxGlideDescentSpeedUnitsPerSec > 0f) {
      "maxGlideDescentSpeedUnitsPerSec must be finite and > 0, got $maxGlideDescentSpeedUnitsPerSec."
    }
    require(entryUpwardVelocityDamping.isFinite() && entryUpwardVelocityDamping in 0f..1f) {
      "entryUpwardVelocityDamping must be finite and in [0, 1], got $entryUpwardVelocityDamping."
    }
    require(glideForwardOffsetSpeedUnitsPerSec.isFinite() && glideForwardOffsetSpeedUnitsPerSec >= 0f) {
      "glideForwardOffsetSpeedUnitsPerSec must be finite and >= 0, got $glideForwardOffsetSpeedUnitsPerSec."
    }
  }

  companion object {
    const val DEFAULT_MAX_GLIDE_DURATION_SECONDS: Double = 1.10
    const val DEFAULT_GLIDE_GRAVITY_MULTIPLIER: Float = 0.18f
    const val DEFAULT_MAX_GLIDE_DESCENT_SPEED: Float = 135f
    const val DEFAULT_ENTRY_UPWARD_DAMPING: Float = 0.25f
    const val DEFAULT_GLIDE_FORWARD_SPEED: Float = 75f
  }
}

/**
 * Shared pure-Kotlin kinematics and lifecycle helpers for aerial ability handlers.
 */
private object AerialAbilityKinematics {

  fun validateCommonActivation(
    characterId: String,
    abilityId: String,
    currentAbilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): AerialAbilityRejectionReason? {
    if (!verticalPhysics.isAirborne) {
      return AerialAbilityRejectionReason.NOT_AIRBORNE
    }
    if (currentAbilityState.isActive) {
      return AerialAbilityRejectionReason.ALREADY_ACTIVE
    }
    if (currentAbilityState.usedInCurrentAirbornePhase) {
      return AerialAbilityRejectionReason.ALREADY_USED_THIS_AIRBORNE_PHASE
    }
    if (currentAbilityState.remainingEnergy <= 0f) {
      return AerialAbilityRejectionReason.INSUFFICIENT_ENERGY
    }
    return null
  }

  fun integrateReducedGravityStep(
    verticalPhysics: VerticalPhysicsState,
    dt: Double,
    effectiveGravity: Double,
    maxFallSpeed: Double,
    groundContact: GroundContactInput,
  ): VerticalPhysicsStepResult {
    val startY = verticalPhysics.positionY.toDouble()
    val startV = verticalPhysics.velocityY.toDouble()
    val previousState = verticalPhysics.movementState
    val minV = -maxFallSpeed

    val rawEndV = startV - effectiveGravity * dt
    val endV: Double
    val endY: Double
    if (rawEndV >= minV) {
      endV = rawEndV
      endY = startY + startV * dt - 0.5 * effectiveGravity * dt * dt
    } else if (startV <= minV) {
      endV = minV
      endY = startY + minV * dt
    } else {
      val tToTerminal = ((startV - minV) / effectiveGravity).coerceIn(0.0, dt)
      val tRemaining = dt - tToTerminal
      endV = minV
      endY = startY +
        (startV * tToTerminal - 0.5 * effectiveGravity * tToTerminal * tToTerminal) +
        (minV * tRemaining)
    }

    val reachedApex = previousState == CharacterMovementState.JUMP_ASCENDING && endV <= 0.0

    if (groundContact is GroundContactInput.GroundedAt && endV <= 0.0 && endY <= groundContact.surfaceY.toDouble()) {
      return VerticalPhysicsStepResult(
        state = verticalPhysics.copy(
          positionY = groundContact.surfaceY,
          velocityY = 0f,
          movementState = CharacterMovementState.GROUNDED,
          activeJumpKind = null,
          aerialExtension = null,
        ),
        stateTransition = MovementStateTransition(from = previousState, to = CharacterMovementState.GROUNDED),
        reachedApex = reachedApex,
        landed = true,
      )
    }

    val nextMovementState = if (endV > 0.0) {
      CharacterMovementState.JUMP_ASCENDING
    } else {
      CharacterMovementState.JUMP_DESCENDING
    }
    val transition = if (nextMovementState != previousState) {
      MovementStateTransition(from = previousState, to = nextMovementState)
    } else {
      null
    }

    return VerticalPhysicsStepResult(
      state = verticalPhysics.copy(
        positionY = endY.toFloat(),
        velocityY = endV.toFloat(),
        movementState = nextMovementState,
      ),
      stateTransition = transition,
      reachedApex = reachedApex,
      landed = false,
    )
  }

  fun resetOnLanding(
    abilityState: AerialAbilityRuntimeState,
    maxDurationSeconds: Double,
  ): AerialAbilityRuntimeState = abilityState.copy(
    lifecycleState = AerialAbilityLifecycleState.READY,
    elapsedSeconds = 0.0,
    maxDurationSeconds = maxDurationSeconds,
    remainingEnergy = 1f,
    usedInCurrentAirbornePhase = false,
    lastTerminationReason = if (abilityState.isActive) {
      AerialAbilityTerminationReason.LANDED
    } else {
      abilityState.lastTerminationReason
    },
  )

  fun cancelActive(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): Pair<AerialAbilityRuntimeState, VerticalPhysicsState> {
    if (!abilityState.isActive) {
      return abilityState to verticalPhysics
    }
    val cancelled = abilityState.copy(
      lifecycleState = AerialAbilityLifecycleState.CANCELLED,
      lastTerminationReason = AerialAbilityTerminationReason.CANCELLED,
    )
    return cancelled to verticalPhysics.copy(aerialExtension = null)
  }
}

/**
 * Sonic's Air Burst aerial ability (`hero_slot_01`).
 */
class SonicAirBurstAbility(
  val config: SonicAirBurstConfig = SonicAirBurstConfig(),
) : AerialAbilityHandler {
  override val abilityId: String = ABILITY_ID
  override val displayLabel: String = "Air Burst"
  override val maxDurationSeconds: Double = config.burstDurationSeconds

  override fun initialState(characterId: String): AerialAbilityRuntimeState =
    AerialAbilityRuntimeState(
      abilityId = abilityId,
      characterId = characterId,
      lifecycleState = AerialAbilityLifecycleState.READY,
      elapsedSeconds = 0.0,
      maxDurationSeconds = maxDurationSeconds,
      remainingEnergy = 1f,
      usedInCurrentAirbornePhase = false,
    )

  override fun tryActivate(
    characterId: String,
    currentAbilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): AerialAbilityActivationOutcome {
    val rejection = AerialAbilityKinematics.validateCommonActivation(
      characterId = characterId,
      abilityId = abilityId,
      currentAbilityState = currentAbilityState,
      verticalPhysics = verticalPhysics,
    )
    if (rejection != null) {
      return AerialAbilityActivationOutcome(
        result = AerialAbilityActivationResult.Rejected(characterId, abilityId, rejection),
        abilityState = currentAbilityState,
        verticalPhysics = verticalPhysics,
      )
    }

    val burstVelocityY = if (verticalPhysics.velocityY < config.burstMinUpwardVelocityUnitsPerSec) {
      config.burstMinUpwardVelocityUnitsPerSec
    } else {
      (verticalPhysics.velocityY + config.ascendingVelocityBonusUnitsPerSec)
        .coerceAtMost(config.maxBurstUpwardVelocityUnitsPerSec)
    }

    val activeState = currentAbilityState.copy(
      abilityId = abilityId,
      lifecycleState = AerialAbilityLifecycleState.ACTIVE,
      elapsedSeconds = 0.0,
      maxDurationSeconds = maxDurationSeconds,
      remainingEnergy = 1f,
      usedInCurrentAirbornePhase = true,
      lastTerminationReason = null,
    )

    val previousMoveState = verticalPhysics.movementState
    val updatedPhysics = verticalPhysics.copy(
      velocityY = burstVelocityY,
      movementState = CharacterMovementState.JUMP_ASCENDING,
      aerialExtension = activeState,
    )
    val transition = if (previousMoveState != CharacterMovementState.JUMP_ASCENDING) {
      MovementStateTransition(from = previousMoveState, to = CharacterMovementState.JUMP_ASCENDING)
    } else {
      null
    }

    return AerialAbilityActivationOutcome(
      result = AerialAbilityActivationResult.Activated(characterId, abilityId, activeState),
      abilityState = activeState,
      verticalPhysics = updatedPhysics,
      stateTransition = transition,
    )
  }

  override fun advanceActiveStep(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
    stepSeconds: Double,
    groundContact: GroundContactInput,
  ): AerialAbilityStepOutcome {
    require(stepSeconds.isFinite() && stepSeconds >= 0.0) {
      "stepSeconds must be finite and >= 0.0, got $stepSeconds."
    }
    if (!abilityState.isActive || stepSeconds == 0.0) {
      return AerialAbilityStepOutcome(abilityState = abilityState, verticalPhysics = verticalPhysics)
    }

    val remaining = abilityState.remainingDurationSeconds
    val activeDt = min(stepSeconds, remaining)
    val postDt = (stepSeconds - activeDt).coerceAtLeast(0.0)

    val burstStep = AerialAbilityKinematics.integrateReducedGravityStep(
      verticalPhysics = verticalPhysics,
      dt = activeDt,
      effectiveGravity = verticalPhysics.config.gravityUnitsPerSecSq.toDouble() * config.burstGravityMultiplier.toDouble(),
      maxFallSpeed = verticalPhysics.config.maxFallSpeedUnitsPerSec.toDouble(),
      groundContact = groundContact,
    )
    val offsetDelta = (config.forwardOffsetSurgeSpeedUnitsPerSec.toDouble() * activeDt).toFloat()

    if (burstStep.landed) {
      val landedAbility = onLanded(abilityState)
      return AerialAbilityStepOutcome(
        abilityState = landedAbility,
        verticalPhysics = burstStep.state,
        stateTransition = burstStep.stateTransition,
        reachedApex = burstStep.reachedApex,
        landed = true,
        horizontalOffsetDelta = offsetDelta,
        terminatedReason = AerialAbilityTerminationReason.LANDED,
      )
    }

    val newElapsed = (abilityState.elapsedSeconds + activeDt).coerceAtMost(maxDurationSeconds)
    val expired = newElapsed >= maxDurationSeconds - DURATION_EPSILON_SECONDS

    if (!expired) {
      val nextEnergy = ((maxDurationSeconds - newElapsed) / maxDurationSeconds).coerceIn(0.0, 1.0).toFloat()
      val nextAbility = abilityState.copy(
        elapsedSeconds = newElapsed,
        remainingEnergy = nextEnergy,
      )
      return AerialAbilityStepOutcome(
        abilityState = nextAbility,
        verticalPhysics = burstStep.state.copy(aerialExtension = nextAbility),
        stateTransition = burstStep.stateTransition,
        reachedApex = burstStep.reachedApex,
        landed = false,
        horizontalOffsetDelta = offsetDelta,
      )
    }

    val completedAbility = abilityState.copy(
      lifecycleState = AerialAbilityLifecycleState.COMPLETED,
      elapsedSeconds = maxDurationSeconds,
      remainingEnergy = 0f,
      lastTerminationReason = AerialAbilityTerminationReason.DURATION_EXPIRED,
    )
    var postPhysics = burstStep.state.copy(aerialExtension = null)
    var transition = burstStep.stateTransition
    var reachedApex = burstStep.reachedApex
    var landed = false
    var finalAbility = completedAbility
    var terminatedReason = AerialAbilityTerminationReason.DURATION_EXPIRED

    if (postDt > 0.0) {
      val remainderStep = postPhysics.advanceStep(postDt, groundContact)
      postPhysics = remainderStep.state
      if (remainderStep.stateTransition != null) {
        transition = remainderStep.stateTransition
      }
      reachedApex = reachedApex || remainderStep.reachedApex
      if (remainderStep.landed) {
        landed = true
        finalAbility = onLanded(completedAbility)
        terminatedReason = AerialAbilityTerminationReason.LANDED
      }
    }

    return AerialAbilityStepOutcome(
      abilityState = finalAbility,
      verticalPhysics = postPhysics,
      stateTransition = transition,
      reachedApex = reachedApex,
      landed = landed,
      horizontalOffsetDelta = offsetDelta,
      terminatedReason = terminatedReason,
    )
  }

  override fun onLanded(abilityState: AerialAbilityRuntimeState): AerialAbilityRuntimeState =
    AerialAbilityKinematics.resetOnLanding(abilityState, maxDurationSeconds)

  override fun cancel(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): Pair<AerialAbilityRuntimeState, VerticalPhysicsState> =
    AerialAbilityKinematics.cancelActive(abilityState, verticalPhysics)

  companion object {
    const val ABILITY_ID: String = "sonic_air_burst"
    private const val DURATION_EPSILON_SECONDS: Double = 1e-9
  }
}

/**
 * Tails' Flight / Hover aerial ability (`hero_slot_02`).
 */
class TailsFlightHoverAbility(
  val config: TailsFlightConfig = TailsFlightConfig(),
) : AerialAbilityHandler {
  override val abilityId: String = ABILITY_ID
  override val displayLabel: String = "Flight / Hover"
  override val maxDurationSeconds: Double = config.maxFlightDurationSeconds

  override fun initialState(characterId: String): AerialAbilityRuntimeState =
    AerialAbilityRuntimeState(
      abilityId = abilityId,
      characterId = characterId,
      lifecycleState = AerialAbilityLifecycleState.READY,
      elapsedSeconds = 0.0,
      maxDurationSeconds = maxDurationSeconds,
      remainingEnergy = 1f,
      usedInCurrentAirbornePhase = false,
    )

  override fun tryActivate(
    characterId: String,
    currentAbilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): AerialAbilityActivationOutcome {
    val rejection = AerialAbilityKinematics.validateCommonActivation(
      characterId = characterId,
      abilityId = abilityId,
      currentAbilityState = currentAbilityState,
      verticalPhysics = verticalPhysics,
    )
    if (rejection != null) {
      return AerialAbilityActivationOutcome(
        result = AerialAbilityActivationResult.Rejected(characterId, abilityId, rejection),
        abilityState = currentAbilityState,
        verticalPhysics = verticalPhysics,
      )
    }

    val activeState = currentAbilityState.copy(
      abilityId = abilityId,
      lifecycleState = AerialAbilityLifecycleState.ACTIVE,
      elapsedSeconds = 0.0,
      maxDurationSeconds = maxDurationSeconds,
      remainingEnergy = 1f,
      usedInCurrentAirbornePhase = true,
      lastTerminationReason = null,
    )

    // Arrest sharp downward fall cleanly on flight engagement while letting velocity blend smoothly
    // toward targetHoverVelocityY during subsequent fixed steps.
    val engagedVelocityY = maxOf(verticalPhysics.velocityY, 0f)
    val nextMoveState = if (engagedVelocityY > 0f || config.targetHoverVelocityY > 0f) {
      CharacterMovementState.JUMP_ASCENDING
    } else {
      CharacterMovementState.JUMP_DESCENDING
    }
    val transition = if (verticalPhysics.movementState != nextMoveState) {
      MovementStateTransition(from = verticalPhysics.movementState, to = nextMoveState)
    } else {
      null
    }

    val updatedPhysics = verticalPhysics.copy(
      velocityY = engagedVelocityY,
      movementState = nextMoveState,
      aerialExtension = activeState,
    )

    return AerialAbilityActivationOutcome(
      result = AerialAbilityActivationResult.Activated(characterId, abilityId, activeState),
      abilityState = activeState,
      verticalPhysics = updatedPhysics,
      stateTransition = transition,
    )
  }

  override fun advanceActiveStep(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
    stepSeconds: Double,
    groundContact: GroundContactInput,
  ): AerialAbilityStepOutcome {
    require(stepSeconds.isFinite() && stepSeconds >= 0.0) {
      "stepSeconds must be finite and >= 0.0, got $stepSeconds."
    }
    if (!abilityState.isActive || stepSeconds == 0.0) {
      return AerialAbilityStepOutcome(abilityState = abilityState, verticalPhysics = verticalPhysics)
    }

    val remaining = abilityState.remainingDurationSeconds
    val activeDt = min(stepSeconds, remaining)
    val postDt = (stepSeconds - activeDt).coerceAtLeast(0.0)

    val startY = verticalPhysics.positionY.toDouble()
    val startV = verticalPhysics.velocityY.toDouble()
    val previousMoveState = verticalPhysics.movementState

    // Smoothly regulate vertical velocity toward targetHoverVelocityY (trapezoidal integration).
    val blendFactor = (config.verticalVelocityBlendRatePerSec.toDouble() * activeDt).coerceIn(0.0, 1.0)
    val endV = startV + (config.targetHoverVelocityY.toDouble() - startV) * blendFactor
    val endY = startY + 0.5 * (startV + endV) * activeDt
    val offsetDelta = (config.horizontalOffsetDriftUnitsPerSec.toDouble() * activeDt).toFloat()
    val reachedApex = previousMoveState == CharacterMovementState.JUMP_ASCENDING && endV <= 0.0

    if (groundContact is GroundContactInput.GroundedAt && endV <= 0.0 && endY <= groundContact.surfaceY.toDouble()) {
      val landedPhysics = verticalPhysics.copy(
        positionY = groundContact.surfaceY,
        velocityY = 0f,
        movementState = CharacterMovementState.GROUNDED,
        activeJumpKind = null,
        aerialExtension = null,
      )
      return AerialAbilityStepOutcome(
        abilityState = onLanded(abilityState),
        verticalPhysics = landedPhysics,
        stateTransition = MovementStateTransition(from = previousMoveState, to = CharacterMovementState.GROUNDED),
        reachedApex = reachedApex,
        landed = true,
        horizontalOffsetDelta = offsetDelta,
        terminatedReason = AerialAbilityTerminationReason.LANDED,
      )
    }

    val hoverMoveState = if (endV > 0.0) {
      CharacterMovementState.JUMP_ASCENDING
    } else {
      CharacterMovementState.JUMP_DESCENDING
    }
    var transition = if (hoverMoveState != previousMoveState) {
      MovementStateTransition(from = previousMoveState, to = hoverMoveState)
    } else {
      null
    }

    val newElapsed = (abilityState.elapsedSeconds + activeDt).coerceAtMost(maxDurationSeconds)
    val depleted = newElapsed >= maxDurationSeconds - DURATION_EPSILON_SECONDS

    if (!depleted) {
      val nextEnergy = ((maxDurationSeconds - newElapsed) / maxDurationSeconds).coerceIn(0.0, 1.0).toFloat()
      val nextAbility = abilityState.copy(
        elapsedSeconds = newElapsed,
        remainingEnergy = nextEnergy,
      )
      val nextPhysics = verticalPhysics.copy(
        positionY = endY.toFloat(),
        velocityY = endV.toFloat(),
        movementState = hoverMoveState,
        aerialExtension = nextAbility,
      )
      return AerialAbilityStepOutcome(
        abilityState = nextAbility,
        verticalPhysics = nextPhysics,
        stateTransition = transition,
        reachedApex = reachedApex,
        landed = false,
        horizontalOffsetDelta = offsetDelta,
      )
    }

    // Flight energy budget depleted: transition cleanly to EXHAUSTED and release to normal gravity.
    val exhaustedAbility = abilityState.copy(
      lifecycleState = AerialAbilityLifecycleState.EXHAUSTED,
      elapsedSeconds = maxDurationSeconds,
      remainingEnergy = 0f,
      lastTerminationReason = AerialAbilityTerminationReason.ENERGY_DEPLETED,
    )
    var postPhysics = verticalPhysics.copy(
      positionY = endY.toFloat(),
      velocityY = endV.toFloat(),
      movementState = hoverMoveState,
      aerialExtension = null,
    )
    var anyApex = reachedApex
    var landed = false
    var finalAbility = exhaustedAbility
    var terminatedReason = AerialAbilityTerminationReason.ENERGY_DEPLETED

    if (postDt > 0.0) {
      val remainderStep = postPhysics.advanceStep(postDt, groundContact)
      postPhysics = remainderStep.state
      if (remainderStep.stateTransition != null) {
        transition = remainderStep.stateTransition
      }
      anyApex = anyApex || remainderStep.reachedApex
      if (remainderStep.landed) {
        landed = true
        finalAbility = onLanded(exhaustedAbility)
        terminatedReason = AerialAbilityTerminationReason.LANDED
      }
    }

    return AerialAbilityStepOutcome(
      abilityState = finalAbility,
      verticalPhysics = postPhysics,
      stateTransition = transition,
      reachedApex = anyApex,
      landed = landed,
      horizontalOffsetDelta = offsetDelta,
      terminatedReason = terminatedReason,
    )
  }

  override fun onLanded(abilityState: AerialAbilityRuntimeState): AerialAbilityRuntimeState =
    AerialAbilityKinematics.resetOnLanding(abilityState, maxDurationSeconds)

  override fun cancel(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): Pair<AerialAbilityRuntimeState, VerticalPhysicsState> =
    AerialAbilityKinematics.cancelActive(abilityState, verticalPhysics)

  companion object {
    const val ABILITY_ID: String = "tails_flight_hover"
    private const val DURATION_EPSILON_SECONDS: Double = 1e-9
  }
}

/**
 * Knuckles' Glide aerial ability (`hero_slot_03`).
 */
class KnucklesGlideAbility(
  val config: KnucklesGlideConfig = KnucklesGlideConfig(),
) : AerialAbilityHandler {
  override val abilityId: String = ABILITY_ID
  override val displayLabel: String = "Glide"
  override val maxDurationSeconds: Double = config.maxGlideDurationSeconds

  override fun initialState(characterId: String): AerialAbilityRuntimeState =
    AerialAbilityRuntimeState(
      abilityId = abilityId,
      characterId = characterId,
      lifecycleState = AerialAbilityLifecycleState.READY,
      elapsedSeconds = 0.0,
      maxDurationSeconds = maxDurationSeconds,
      remainingEnergy = 1f,
      usedInCurrentAirbornePhase = false,
    )

  override fun tryActivate(
    characterId: String,
    currentAbilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): AerialAbilityActivationOutcome {
    val rejection = AerialAbilityKinematics.validateCommonActivation(
      characterId = characterId,
      abilityId = abilityId,
      currentAbilityState = currentAbilityState,
      verticalPhysics = verticalPhysics,
    )
    if (rejection != null) {
      return AerialAbilityActivationOutcome(
        result = AerialAbilityActivationResult.Rejected(characterId, abilityId, rejection),
        abilityState = currentAbilityState,
        verticalPhysics = verticalPhysics,
      )
    }

    val activeState = currentAbilityState.copy(
      abilityId = abilityId,
      lifecycleState = AerialAbilityLifecycleState.ACTIVE,
      elapsedSeconds = 0.0,
      maxDurationSeconds = maxDurationSeconds,
      remainingEnergy = 1f,
      usedInCurrentAirbornePhase = true,
      lastTerminationReason = null,
    )

    // Smoothly transition into glide posture: damp excess upward velocity or arrest fast fall
    // to the glide descent speed cap.
    val glideEntryVelocityY = if (verticalPhysics.velocityY > 0f) {
      verticalPhysics.velocityY * config.entryUpwardVelocityDamping
    } else {
      verticalPhysics.velocityY.coerceAtLeast(-config.maxGlideDescentSpeedUnitsPerSec)
    }
    val nextMoveState = if (glideEntryVelocityY > 0f) {
      CharacterMovementState.JUMP_ASCENDING
    } else {
      CharacterMovementState.JUMP_DESCENDING
    }
    val transition = if (verticalPhysics.movementState != nextMoveState) {
      MovementStateTransition(from = verticalPhysics.movementState, to = nextMoveState)
    } else {
      null
    }

    val updatedPhysics = verticalPhysics.copy(
      velocityY = glideEntryVelocityY,
      movementState = nextMoveState,
      aerialExtension = activeState,
    )

    return AerialAbilityActivationOutcome(
      result = AerialAbilityActivationResult.Activated(characterId, abilityId, activeState),
      abilityState = activeState,
      verticalPhysics = updatedPhysics,
      stateTransition = transition,
    )
  }

  override fun advanceActiveStep(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
    stepSeconds: Double,
    groundContact: GroundContactInput,
  ): AerialAbilityStepOutcome {
    require(stepSeconds.isFinite() && stepSeconds >= 0.0) {
      "stepSeconds must be finite and >= 0.0, got $stepSeconds."
    }
    if (!abilityState.isActive || stepSeconds == 0.0) {
      return AerialAbilityStepOutcome(abilityState = abilityState, verticalPhysics = verticalPhysics)
    }

    val remaining = abilityState.remainingDurationSeconds
    val activeDt = min(stepSeconds, remaining)
    val postDt = (stepSeconds - activeDt).coerceAtLeast(0.0)

    val glideStep = AerialAbilityKinematics.integrateReducedGravityStep(
      verticalPhysics = verticalPhysics,
      dt = activeDt,
      effectiveGravity = verticalPhysics.config.gravityUnitsPerSecSq.toDouble() * config.glideGravityMultiplier.toDouble(),
      maxFallSpeed = config.maxGlideDescentSpeedUnitsPerSec.toDouble(),
      groundContact = groundContact,
    )
    val offsetDelta = (config.glideForwardOffsetSpeedUnitsPerSec.toDouble() * activeDt).toFloat()

    if (glideStep.landed) {
      return AerialAbilityStepOutcome(
        abilityState = onLanded(abilityState),
        verticalPhysics = glideStep.state,
        stateTransition = glideStep.stateTransition,
        reachedApex = glideStep.reachedApex,
        landed = true,
        horizontalOffsetDelta = offsetDelta,
        terminatedReason = AerialAbilityTerminationReason.LANDED,
      )
    }

    val newElapsed = (abilityState.elapsedSeconds + activeDt).coerceAtMost(maxDurationSeconds)
    val expired = newElapsed >= maxDurationSeconds - DURATION_EPSILON_SECONDS

    if (!expired) {
      val nextEnergy = ((maxDurationSeconds - newElapsed) / maxDurationSeconds).coerceIn(0.0, 1.0).toFloat()
      val nextAbility = abilityState.copy(
        elapsedSeconds = newElapsed,
        remainingEnergy = nextEnergy,
      )
      return AerialAbilityStepOutcome(
        abilityState = nextAbility,
        verticalPhysics = glideStep.state.copy(aerialExtension = nextAbility),
        stateTransition = glideStep.stateTransition,
        reachedApex = glideStep.reachedApex,
        landed = false,
        horizontalOffsetDelta = offsetDelta,
      )
    }

    val completedAbility = abilityState.copy(
      lifecycleState = AerialAbilityLifecycleState.COMPLETED,
      elapsedSeconds = maxDurationSeconds,
      remainingEnergy = 0f,
      lastTerminationReason = AerialAbilityTerminationReason.DURATION_EXPIRED,
    )
    var postPhysics = glideStep.state.copy(aerialExtension = null)
    var transition = glideStep.stateTransition
    var reachedApex = glideStep.reachedApex
    var landed = false
    var finalAbility = completedAbility
    var terminatedReason = AerialAbilityTerminationReason.DURATION_EXPIRED

    if (postDt > 0.0) {
      val remainderStep = postPhysics.advanceStep(postDt, groundContact)
      postPhysics = remainderStep.state
      if (remainderStep.stateTransition != null) {
        transition = remainderStep.stateTransition
      }
      reachedApex = reachedApex || remainderStep.reachedApex
      if (remainderStep.landed) {
        landed = true
        finalAbility = onLanded(completedAbility)
        terminatedReason = AerialAbilityTerminationReason.LANDED
      }
    }

    return AerialAbilityStepOutcome(
      abilityState = finalAbility,
      verticalPhysics = postPhysics,
      stateTransition = transition,
      reachedApex = reachedApex,
      landed = landed,
      horizontalOffsetDelta = offsetDelta,
      terminatedReason = terminatedReason,
    )
  }

  override fun onLanded(abilityState: AerialAbilityRuntimeState): AerialAbilityRuntimeState =
    AerialAbilityKinematics.resetOnLanding(abilityState, maxDurationSeconds)

  override fun cancel(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): Pair<AerialAbilityRuntimeState, VerticalPhysicsState> =
    AerialAbilityKinematics.cancelActive(abilityState, verticalPhysics)

  companion object {
    const val ABILITY_ID: String = "knuckles_glide"
    private const val DURATION_EPSILON_SECONDS: Double = 1e-9
  }
}
