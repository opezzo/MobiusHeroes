package com.example.domain.simulation

/**
 * Explicit character vertical movement states suitable for future animation routing.
 * Phase 3B-1 reports transitions cleanly without mutating or coupling to animation catalogs.
 */
enum class CharacterMovementState {
  GROUNDED,
  JUMP_ASCENDING,
  JUMP_DESCENDING,
}

/**
 * Extension hook allowing future phases to attach character-specific aerial ability state
 * (e.g., Sonic air-dash, Tails flight, Knuckles glide) without altering generic jump physics now.
 */
interface AerialAbilityExtension {
  val abilityId: String
}

/**
 * Observational record emitted when a double-tap requests an aerial ability.
 */
data class AerialAbilityRequestRecord(
  val timestampMs: Long,
  val worldY: Float,
  val velocityY: Float,
  val wasAirborne: Boolean,
)

/**
 * Generic jump profiles supported by Mobius Heroes' tap vs. press-and-hold controls.
 */
enum class JumpKind {
  SHORT,
  LONG,
}

/**
 * Configurable vertical launch profile in logical world units (`+Y` upward).
 */
data class JumpProfile(
  val name: String,
  val initialImpulseUnitsPerSec: Float,
) {
  init {
    require(name.isNotBlank()) { "JumpProfile.name must not be blank." }
    require(initialImpulseUnitsPerSec.isFinite() && initialImpulseUnitsPerSec > 0f) {
      "JumpProfile.initialImpulseUnitsPerSec must be finite and > 0, got $initialImpulseUnitsPerSec."
    }
  }
}

/**
 * Configurable generic vertical physics parameters (resolution-independent logical world units).
 *
 * Defaults (`gravity = 2200 u/s²`, `short = 660 u/s`, `long = 960 u/s`, `maxFallSpeed = 1400 u/s`):
 * - Short jump theoretical apex: `~99.0` world units, theoretical flat-ground airtime `~0.60 s`.
 * - Long jump theoretical apex: `~209.5` world units, theoretical flat-ground airtime `~0.873 s`.
 */
data class JumpPhysicsConfig(
  val gravityUnitsPerSecSq: Float = DEFAULT_GRAVITY_UNITS_PER_SEC_SQ,
  val shortJumpProfile: JumpProfile = DEFAULT_SHORT_JUMP_PROFILE,
  val longJumpProfile: JumpProfile = DEFAULT_LONG_JUMP_PROFILE,
  val maxFallSpeedUnitsPerSec: Float = DEFAULT_MAX_FALL_SPEED_UNITS_PER_SEC,
) {
  init {
    require(gravityUnitsPerSecSq.isFinite() && gravityUnitsPerSecSq > 0f) {
      "gravityUnitsPerSecSq must be finite and > 0, got $gravityUnitsPerSecSq."
    }
    require(maxFallSpeedUnitsPerSec.isFinite() && maxFallSpeedUnitsPerSec > 0f) {
      "maxFallSpeedUnitsPerSec must be finite and > 0, got $maxFallSpeedUnitsPerSec."
    }
    require(longJumpProfile.initialImpulseUnitsPerSec > shortJumpProfile.initialImpulseUnitsPerSec) {
      "longJumpProfile impulse (${longJumpProfile.initialImpulseUnitsPerSec}) must exceed shortJumpProfile impulse (${shortJumpProfile.initialImpulseUnitsPerSec})."
    }
  }

  fun profileFor(kind: JumpKind): JumpProfile = when (kind) {
    JumpKind.SHORT -> shortJumpProfile
    JumpKind.LONG -> longJumpProfile
  }

  companion object {
    const val DEFAULT_GRAVITY_UNITS_PER_SEC_SQ: Float = 2200f
    const val DEFAULT_MAX_FALL_SPEED_UNITS_PER_SEC: Float = 1400f
    val DEFAULT_SHORT_JUMP_PROFILE: JumpProfile = JumpProfile(
      name = "short_jump",
      initialImpulseUnitsPerSec = 660f,
    )
    val DEFAULT_LONG_JUMP_PROFILE: JumpProfile = JumpProfile(
      name = "long_jump",
      initialImpulseUnitsPerSec = 960f,
    )
  }
}

/**
 * Explicit ground-contact input supplied externally by a future terrain/collision system.
 * Phase 3B-1 does not perform terrain or slope collision resolution.
 */
sealed interface GroundContactInput {
  data object Airborne : GroundContactInput

  data class GroundedAt(val surfaceY: Float) : GroundContactInput {
    init {
      require(surfaceY.isFinite()) { "GroundContactInput.GroundedAt.surfaceY must be finite, got $surfaceY." }
    }
  }
}

data class MovementStateTransition(
  val from: CharacterMovementState,
  val to: CharacterMovementState,
)

data class VerticalJumpCommandResult(
  val state: VerticalPhysicsState,
  val accepted: Boolean,
  val stateTransition: MovementStateTransition? = null,
)

data class VerticalPhysicsStepResult(
  val state: VerticalPhysicsState,
  val stateTransition: MovementStateTransition? = null,
  val reachedApex: Boolean = false,
  val landed: Boolean = false,
)

/**
 * Immutable pure-Kotlin vertical movement & gravity model (`+Y` upward in logical world units).
 * Advances strictly via explicit fixed simulation step durations.
 */
data class VerticalPhysicsState(
  val config: JumpPhysicsConfig = JumpPhysicsConfig(),
  val positionY: Float = 0f,
  val velocityY: Float = 0f,
  val movementState: CharacterMovementState = CharacterMovementState.GROUNDED,
  val activeJumpKind: JumpKind? = null,
  val aerialExtension: AerialAbilityExtension? = null,
) {
  init {
    require(positionY.isFinite()) { "VerticalPhysicsState.positionY must be finite, got $positionY." }
    require(velocityY.isFinite()) { "VerticalPhysicsState.velocityY must be finite, got $velocityY." }
  }

  val isGrounded: Boolean get() = movementState == CharacterMovementState.GROUNDED
  val isAirborne: Boolean get() = !isGrounded
  val isAscending: Boolean get() = movementState == CharacterMovementState.JUMP_ASCENDING
  val isDescending: Boolean get() = movementState == CharacterMovementState.JUMP_DESCENDING

  /**
   * Attempts to launch a [JumpKind.SHORT] or [JumpKind.LONG] jump.
   * Succeeds only while [isGrounded]; airborne jump requests are rejected cleanly without
   * inventing artificial mid-air double-jumps.
   */
  fun requestJump(kind: JumpKind): VerticalJumpCommandResult {
    if (!isGrounded) {
      return VerticalJumpCommandResult(state = this, accepted = false)
    }
    val impulse = config.profileFor(kind).initialImpulseUnitsPerSec
    val nextState = copy(
      velocityY = impulse,
      movementState = CharacterMovementState.JUMP_ASCENDING,
      activeJumpKind = kind,
    )
    return VerticalJumpCommandResult(
      state = nextState,
      accepted = true,
      stateTransition = MovementStateTransition(
        from = CharacterMovementState.GROUNDED,
        to = CharacterMovementState.JUMP_ASCENDING,
      ),
    )
  }

  /**
   * Advances vertical physics by one deterministic fixed step [stepSeconds] using exact
   * constant-acceleration integration (`+Y` upward, gravity pulling downward) and explicit
   * [groundContact] supplied by a caller or future collision layer.
   */
  fun advanceStep(
    stepSeconds: Double,
    groundContact: GroundContactInput = GroundContactInput.Airborne,
  ): VerticalPhysicsStepResult {
    require(stepSeconds.isFinite() && stepSeconds >= 0.0) {
      "stepSeconds must be finite and >= 0.0, got $stepSeconds."
    }
    if (stepSeconds == 0.0) {
      return VerticalPhysicsStepResult(state = this)
    }

    if (isGrounded) {
      return when (groundContact) {
        is GroundContactInput.GroundedAt -> {
          VerticalPhysicsStepResult(
            state = copy(
              positionY = groundContact.surfaceY,
              velocityY = 0f,
              movementState = CharacterMovementState.GROUNDED,
            ),
          )
        }
        GroundContactInput.Airborne -> {
          // Ground support removed (e.g., stepped off ledge): enter falling state and integrate gravity.
          val stepped = integrateAirborne(
            startY = positionY.toDouble(),
            startV = 0.0,
            dt = stepSeconds,
            previousState = CharacterMovementState.GROUNDED,
            groundContact = GroundContactInput.Airborne,
          )
          stepped
        }
      }
    }

    return integrateAirborne(
      startY = positionY.toDouble(),
      startV = velocityY.toDouble(),
      dt = stepSeconds,
      previousState = movementState,
      groundContact = groundContact,
    )
  }

  /**
   * Resets vertical state to a grounded resting position at [groundY].
   */
  fun resetGrounded(groundY: Float = 0f): VerticalPhysicsState {
    require(groundY.isFinite()) { "groundY must be finite, got $groundY." }
    return VerticalPhysicsState(
      config = config,
      positionY = groundY,
      velocityY = 0f,
      movementState = CharacterMovementState.GROUNDED,
      activeJumpKind = null,
      aerialExtension = null,
    )
  }

  private fun integrateAirborne(
    startY: Double,
    startV: Double,
    dt: Double,
    previousState: CharacterMovementState,
    groundContact: GroundContactInput,
  ): VerticalPhysicsStepResult {
    val g = config.gravityUnitsPerSecSq.toDouble()
    val minV = -config.maxFallSpeedUnitsPerSec.toDouble()

    val rawEndV = startV - g * dt
    val endV: Double
    val endY: Double
    if (rawEndV >= minV) {
      // Exact kinematics for constant downward acceleration across fixed timestep dt.
      endV = rawEndV
      endY = startY + startV * dt - 0.5 * g * dt * dt
    } else if (startV <= minV) {
      // Already at terminal fall speed for the entire step.
      endV = minV
      endY = startY + minV * dt
    } else {
      // Reaches terminal fall speed mid-step: split into accelerating phase + constant-speed phase.
      val tToTerminal = ((startV - minV) / g).coerceIn(0.0, dt)
      val tRemaining = dt - tToTerminal
      endV = minV
      endY = startY +
        (startV * tToTerminal - 0.5 * g * tToTerminal * tToTerminal) +
        (minV * tRemaining)
    }

    val reachedApex = previousState == CharacterMovementState.JUMP_ASCENDING && endV <= 0.0

    // Landing occurs only on explicit GroundedAt contact while descending or at apex at/below surfaceY.
    if (groundContact is GroundContactInput.GroundedAt && endV <= 0.0 && endY <= groundContact.surfaceY.toDouble()) {
      val landedState = copy(
        positionY = groundContact.surfaceY,
        velocityY = 0f,
        movementState = CharacterMovementState.GROUNDED,
        activeJumpKind = null,
        aerialExtension = null,
      )
      return VerticalPhysicsStepResult(
        state = landedState,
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
      state = copy(
        positionY = endY.toFloat(),
        velocityY = endV.toFloat(),
        movementState = nextMovementState,
      ),
      stateTransition = transition,
      reachedApex = reachedApex,
      landed = false,
    )
  }
}
