package com.example.domain.simulation

/**
 * Canonical character identifiers already established in Mobius Heroes
 * (`PlaceholderRepository.kt`, `MobiusViewModel.kt`, and `SonicAnimationCatalog.kt`).
 *
 * The squad simulation references these exact stable IDs rather than inventing parallel IDs.
 */
object SquadCharacterIds {
  const val SONIC: String = "hero_slot_01"
  const val TAILS: String = "hero_slot_02"
  const val KNUCKLES: String = "hero_slot_03"

  val DEFAULT_DEPLOYED_SQUAD: List<String> = listOf(SONIC, TAILS, KNUCKLES)
}

/**
 * Explicit lifecycle state for an individual character's aerial ability.
 */
enum class AerialAbilityLifecycleState {
  /** No aerial ability is registered for this character ID. */
  UNAVAILABLE,

  /** Registered and ready to activate once the character is airborne. */
  READY,

  /** Currently active and governing airborne physics/local offset behavior. */
  ACTIVE,

  /** Completed its bounded active window during this airborne phase; resets on landing. */
  COMPLETED,

  /** Depleted its finite energy/flight budget during this airborne phase; resets on landing. */
  EXHAUSTED,

  /** Explicitly cancelled during this airborne phase; resets on landing. */
  CANCELLED,
}

/**
 * Explicit reason why an active aerial ability terminated.
 */
enum class AerialAbilityTerminationReason {
  DURATION_EXPIRED,
  ENERGY_DEPLETED,
  LANDED,
  CANCELLED,
}

/**
 * Explicit reason why an aerial ability activation request was rejected for a character.
 */
enum class AerialAbilityRejectionReason {
  NO_ABILITY_REGISTERED,
  NOT_AIRBORNE,
  ALREADY_ACTIVE,
  ALREADY_USED_THIS_AIRBORNE_PHASE,
  INSUFFICIENT_ENERGY,
}

/**
 * Immutable runtime state for a character's aerial ability.
 * Implements Phase 3B-1's [AerialAbilityExtension] hook so it attaches cleanly onto
 * [VerticalPhysicsState.aerialExtension] while active without altering Phase 3B-1 code.
 */
data class AerialAbilityRuntimeState(
  override val abilityId: String,
  val characterId: String,
  val lifecycleState: AerialAbilityLifecycleState,
  val elapsedSeconds: Double = 0.0,
  val maxDurationSeconds: Double = 0.0,
  val remainingEnergy: Float = 1f,
  val usedInCurrentAirbornePhase: Boolean = false,
  val lastTerminationReason: AerialAbilityTerminationReason? = null,
) : AerialAbilityExtension {
  init {
    require(abilityId.isNotBlank()) { "abilityId must not be blank." }
    require(characterId.isNotBlank()) { "characterId must not be blank." }
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }
    require(maxDurationSeconds.isFinite() && maxDurationSeconds >= 0.0) {
      "maxDurationSeconds must be finite and >= 0.0, got $maxDurationSeconds."
    }
    require(remainingEnergy.isFinite() && remainingEnergy in 0f..1f) {
      "remainingEnergy must be finite and in 0f..1f, got $remainingEnergy."
    }
  }

  val isActive: Boolean
    get() = lifecycleState == AerialAbilityLifecycleState.ACTIVE

  val isAvailable: Boolean
    get() = lifecycleState != AerialAbilityLifecycleState.UNAVAILABLE

  val remainingDurationSeconds: Double
    get() = (maxDurationSeconds - elapsedSeconds).coerceAtLeast(0.0)

  companion object {
    const val NO_ABILITY_ID: String = "none"

    fun unavailable(characterId: String): AerialAbilityRuntimeState = AerialAbilityRuntimeState(
      abilityId = NO_ABILITY_ID,
      characterId = characterId,
      lifecycleState = AerialAbilityLifecycleState.UNAVAILABLE,
      elapsedSeconds = 0.0,
      maxDurationSeconds = 0.0,
      remainingEnergy = 0f,
      usedInCurrentAirbornePhase = false,
      lastTerminationReason = null,
    )
  }
}

/**
 * Deterministic outcome of attempting to activate a character's aerial ability.
 */
sealed interface AerialAbilityActivationResult {
  val characterId: String

  data class Activated(
    override val characterId: String,
    val abilityId: String,
    val abilityState: AerialAbilityRuntimeState,
  ) : AerialAbilityActivationResult

  data class Rejected(
    override val characterId: String,
    val abilityId: String?,
    val reason: AerialAbilityRejectionReason,
  ) : AerialAbilityActivationResult
}

/**
 * Result of executing an activation attempt against a handler, yielding both the activation
 * outcome and the updated [VerticalPhysicsState] (unchanged on rejection).
 */
data class AerialAbilityActivationOutcome(
  val result: AerialAbilityActivationResult,
  val abilityState: AerialAbilityRuntimeState,
  val verticalPhysics: VerticalPhysicsState,
  val stateTransition: MovementStateTransition? = null,
)

/**
 * Deterministic result of advancing an active aerial ability by one fixed simulation step.
 *
 * [horizontalOffsetDelta] expresses a bounded local formation offset adjustment relative to
 * Phase 3A's shared automatic horizontal scroll — abilities NEVER mutate [AutoScrollState].
 */
data class AerialAbilityStepOutcome(
  val abilityState: AerialAbilityRuntimeState,
  val verticalPhysics: VerticalPhysicsState,
  val stateTransition: MovementStateTransition? = null,
  val reachedApex: Boolean = false,
  val landed: Boolean = false,
  val horizontalOffsetDelta: Float = 0f,
  val terminatedReason: AerialAbilityTerminationReason? = null,
) {
  init {
    require(horizontalOffsetDelta.isFinite()) {
      "horizontalOffsetDelta must be finite, got $horizontalOffsetDelta."
    }
  }
}

/**
 * Extensible pure-Kotlin contract for character-specific aerial abilities.
 * Future characters can register new handlers via [AerialAbilityRegistry] without adding
 * character-specific conditional branches inside the squad simulation loop.
 */
interface AerialAbilityHandler {
  val abilityId: String
  val displayLabel: String
  val maxDurationSeconds: Double

  fun initialState(characterId: String): AerialAbilityRuntimeState

  fun tryActivate(
    characterId: String,
    currentAbilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): AerialAbilityActivationOutcome

  fun advanceActiveStep(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
    stepSeconds: Double,
    groundContact: GroundContactInput,
  ): AerialAbilityStepOutcome

  fun onLanded(abilityState: AerialAbilityRuntimeState): AerialAbilityRuntimeState

  fun cancel(
    abilityState: AerialAbilityRuntimeState,
    verticalPhysics: VerticalPhysicsState,
  ): Pair<AerialAbilityRuntimeState, VerticalPhysicsState>
}

/**
 * Immutable registry mapping stable character IDs to their [AerialAbilityHandler].
 *
 * Characters without a registered entry return `null` from [handlerFor] and are handled
 * safely with [AerialAbilityRejectionReason.NO_ABILITY_REGISTERED] — never by silently
 * substituting another character's ability.
 */
class AerialAbilityRegistry(
  handlersByCharacterId: Map<String, AerialAbilityHandler>,
) {
  private val handlers: Map<String, AerialAbilityHandler> = handlersByCharacterId.toMap()

  init {
    handlers.forEach { (characterId, _) ->
      require(characterId.isNotBlank()) { "Registered characterId must not be blank." }
    }
  }

  fun handlerFor(characterId: String): AerialAbilityHandler? = handlers[characterId]

  fun hasAbility(characterId: String): Boolean = handlers.containsKey(characterId)

  fun registeredCharacterIds(): Set<String> = handlers.keys

  fun initialStateFor(characterId: String): AerialAbilityRuntimeState {
    val handler = handlers[characterId] ?: return AerialAbilityRuntimeState.unavailable(characterId)
    return handler.initialState(characterId)
  }

  /**
   * Returns a new registry with [handler] registered for [characterId] without mutating this registry.
   */
  fun withHandler(
    characterId: String,
    handler: AerialAbilityHandler,
  ): AerialAbilityRegistry {
    require(characterId.isNotBlank()) { "characterId must not be blank." }
    val updated = handlers.toMutableMap()
    updated[characterId] = handler
    return AerialAbilityRegistry(updated)
  }

  companion object {
    /**
     * Default Mobius Heroes Phase 3B-2 registry mapping the three initial deployed characters
     * to their mechanically distinct aerial abilities.
     */
    fun default(
      sonicConfig: SonicAirBurstConfig = SonicAirBurstConfig(),
      tailsConfig: TailsFlightConfig = TailsFlightConfig(),
      knucklesConfig: KnucklesGlideConfig = KnucklesGlideConfig(),
    ): AerialAbilityRegistry = AerialAbilityRegistry(
      mapOf(
        SquadCharacterIds.SONIC to SonicAirBurstAbility(sonicConfig),
        SquadCharacterIds.TAILS to TailsFlightHoverAbility(tailsConfig),
        SquadCharacterIds.KNUCKLES to KnucklesGlideAbility(knucklesConfig),
      ),
    )
  }
}
