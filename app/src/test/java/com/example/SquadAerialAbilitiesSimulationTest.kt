package com.example

import com.example.domain.level.LevelDimensions
import com.example.domain.simulation.AerialAbilityActivationOutcome
import com.example.domain.simulation.AerialAbilityActivationResult
import com.example.domain.simulation.AerialAbilityHandler
import com.example.domain.simulation.AerialAbilityLifecycleState
import com.example.domain.simulation.AerialAbilityRegistry
import com.example.domain.simulation.AerialAbilityRejectionReason
import com.example.domain.simulation.AerialAbilityRuntimeState
import com.example.domain.simulation.AerialAbilityStepOutcome
import com.example.domain.simulation.AerialAbilityTerminationReason
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.FormationRejoinStatus
import com.example.domain.simulation.GroundContactInput
import com.example.domain.simulation.JumpKind
import com.example.domain.simulation.JumpPhysicsConfig
import com.example.domain.simulation.KnucklesGlideAbility
import com.example.domain.simulation.KnucklesGlideConfig
import com.example.domain.simulation.SimulationLifecycleState
import com.example.domain.simulation.SonicAirBurstAbility
import com.example.domain.simulation.SonicAirBurstConfig
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.SquadFormationConfig
import com.example.domain.simulation.SquadGroundContactInput
import com.example.domain.simulation.SquadTraversalSimulationState
import com.example.domain.simulation.TailsFlightConfig
import com.example.domain.simulation.TailsFlightHoverAbility
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.TraversalGestureCommand
import com.example.domain.simulation.VerticalPhysicsState
import com.example.domain.simulation.ViewportDimensions
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic pure-JVM unit tests for Phase 3B-2:
 * - Character-specific aerial abilities (Sonic Air Burst, Tails Flight/Hover, Knuckles Glide)
 * - Extensible AerialAbilityRegistry and safe handling of unregistered characters
 * - Three-character squad simulation, independent vertical physics, and bounded formation rejoining
 * - Shared tap / press-and-hold / double-tap routing without duplicate activations
 * - Phase 3A fixed-timestep determinism and lifecycle integration (pause, resume, stop, restart)
 */
class SquadAerialAbilitiesSimulationTest {

  private val sampleDimensions = LevelDimensions(
    lengthUnits = 12_000f,
    worldHeightUnits = 900f,
    baselineGroundY = 0f,
    defaultScrollSpeedUnitsPerSec = 320f,
  )

  private val sampleViewport = ViewportDimensions(
    widthPx = 1280f,
    heightPx = 720f,
  )

  private val fixed60HzConfig = FixedTimestepConfig(
    fixedStepNanos = 16_666_667L,
    maxFrameDeltaNanos = 250_000_000L,
    maxCatchUpStepsPerAdvance = 5,
  )

  private val flatGround = SquadGroundContactInput.uniform(GroundContactInput.GroundedAt(0f))
  private val allAirborne = SquadGroundContactInput.uniform(GroundContactInput.Airborne)

  private fun createRunningSquad(
    deployedIds: List<String> = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
    formationConfig: SquadFormationConfig = SquadFormationConfig(),
    registry: AerialAbilityRegistry = AerialAbilityRegistry.default(),
  ): SquadTraversalSimulationState = SquadTraversalSimulationState.forLevelDimensions(
    dimensions = sampleDimensions,
    viewport = sampleViewport,
    deployedCharacterIds = deployedIds,
    clockConfig = fixed60HzConfig,
    formationConfig = formationConfig,
    abilityRegistry = registry,
  ).start().state

  private fun triggerShortJumpAndLaunch(
    initial: SquadTraversalSimulationState,
    downMs: Long = 0L,
  ): SquadTraversalSimulationState {
    var s = initial
    s = s.onTouchEvent(TouchEvent(TouchEventType.DOWN, downMs)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.UP, downMs + 50L)).state
    // Advance past doubleTapWindowMs (200ms) so ShortJump resolves deterministically.
    repeat(18) {
      s = s.advance(fixed60HzConfig.fixedStepSeconds, flatGround).state
    }
    return s
  }

  private fun triggerDoubleTap(
    initial: SquadTraversalSimulationState,
    startMs: Long,
  ): Pair<SquadTraversalSimulationState, List<AerialAbilityActivationResult>> {
    var s = initial
    s = s.onTouchEvent(TouchEvent(TouchEventType.DOWN, startMs)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.UP, startMs + 40L)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.DOWN, startMs + 100L)).state
    val res = s.onTouchEvent(TouchEvent(TouchEventType.UP, startMs + 140L))
    return res.state to res.abilityOutcomes.map { it.result }
  }

  // ---------------------------------------------------------------------------
  // 1. Character-Specific Aerial Ability Behavior & Differentiation
  // ---------------------------------------------------------------------------

  @Test
  fun identicalInitialConditions_produceMeasurablyDifferentOutcomesForSonicTailsAndKnuckles() {
    val registry = AerialAbilityRegistry.default()
    val sonicHandler = registry.handlerFor(SquadCharacterIds.SONIC)!!
    val tailsHandler = registry.handlerFor(SquadCharacterIds.TAILS)!!
    val knucklesHandler = registry.handlerFor(SquadCharacterIds.KNUCKLES)!!

    // Identical initial airborne state: mid-jump, descending slightly at y = 120, vy = -120 u/s.
    val initialPhysics = VerticalPhysicsState(
      config = JumpPhysicsConfig(),
      positionY = 120f,
      velocityY = -120f,
      movementState = CharacterMovementState.JUMP_DESCENDING,
      activeJumpKind = JumpKind.SHORT,
    )

    val sonicAct = sonicHandler.tryActivate(
      SquadCharacterIds.SONIC,
      sonicHandler.initialState(SquadCharacterIds.SONIC),
      initialPhysics,
    )
    val tailsAct = tailsHandler.tryActivate(
      SquadCharacterIds.TAILS,
      tailsHandler.initialState(SquadCharacterIds.TAILS),
      initialPhysics,
    )
    val knucklesAct = knucklesHandler.tryActivate(
      SquadCharacterIds.KNUCKLES,
      knucklesHandler.initialState(SquadCharacterIds.KNUCKLES),
      initialPhysics,
    )

    assertTrue(sonicAct.result is AerialAbilityActivationResult.Activated)
    assertTrue(tailsAct.result is AerialAbilityActivationResult.Activated)
    assertTrue(knucklesAct.result is AerialAbilityActivationResult.Activated)

    val dt = fixed60HzConfig.fixedStepSeconds
    var sAb = sonicAct.abilityState
    var sPh = sonicAct.verticalPhysics
    var sOffset = 0f

    var tAb = tailsAct.abilityState
    var tPh = tailsAct.verticalPhysics
    var tOffset = 0f

    var kAb = knucklesAct.abilityState
    var kPh = knucklesAct.verticalPhysics
    var kOffset = 0f

    // Advance 30 fixed steps (~0.50s) from identical starting state.
    repeat(30) {
      if (sAb.isActive) {
        val out = sonicHandler.advanceActiveStep(sAb, sPh, dt, GroundContactInput.Airborne)
        sAb = out.abilityState
        sPh = out.verticalPhysics
        sOffset += out.horizontalOffsetDelta
      } else {
        sPh = sPh.advanceStep(dt, GroundContactInput.Airborne).state
      }

      if (tAb.isActive) {
        val out = tailsHandler.advanceActiveStep(tAb, tPh, dt, GroundContactInput.Airborne)
        tAb = out.abilityState
        tPh = out.verticalPhysics
        tOffset += out.horizontalOffsetDelta
      } else {
        tPh = tPh.advanceStep(dt, GroundContactInput.Airborne).state
      }

      if (kAb.isActive) {
        val out = knucklesHandler.advanceActiveStep(kAb, kPh, dt, GroundContactInput.Airborne)
        kAb = out.abilityState
        kPh = out.verticalPhysics
        kOffset += out.horizontalOffsetDelta
      } else {
        kPh = kPh.advanceStep(dt, GroundContactInput.Airborne).state
      }
    }

    // Sonic completed short 0.22s burst and is now falling rapidly under full gravity, with a strong forward surge.
    assertEquals(AerialAbilityLifecycleState.COMPLETED, sAb.lifecycleState)
    assertTrue("Sonic Air Burst should produce positive forward surge", sOffset > 40f)

    // Tails is still actively hovering with gentle upward velocity and zero horizontal surge.
    assertEquals(AerialAbilityLifecycleState.ACTIVE, tAb.lifecycleState)
    assertTrue("Tails Flight should hold positive hover velocity", tPh.velocityY > 20f)
    assertEquals(0f, tOffset, 0.001f)

    // Knuckles is still actively gliding downward slowly with moderate forward glide offset.
    assertEquals(AerialAbilityLifecycleState.ACTIVE, kAb.lifecycleState)
    assertTrue("Knuckles Glide should descend slowly", kPh.velocityY < 0f)
    assertTrue(
      "Knuckles Glide descent speed should remain bounded by glide cap",
      kPh.velocityY >= -KnucklesGlideConfig.DEFAULT_MAX_GLIDE_DESCENT_SPEED - 0.1f,
    )
    assertTrue("Knuckles Glide should produce forward glide offset", kOffset > 30f)

    // All three Y positions, vertical velocities, and horizontal offsets are clearly distinct.
    assertTrue("Tails Y (${tPh.positionY}) should be higher than Knuckles Y (${kPh.positionY})", tPh.positionY > kPh.positionY + 50f)
    assertTrue("Sonic burst Y (${sPh.positionY}) should differ meaningfully from Knuckles Y (${kPh.positionY})", abs(sPh.positionY - kPh.positionY) > 15f)
    assertNotEquals(sPh.velocityY, tPh.velocityY, 50f)
    assertNotEquals(tPh.velocityY, kPh.velocityY, 50f)
    assertNotEquals(sPh.velocityY, kPh.velocityY, 50f)
  }

  @Test
  fun sonicAirBurst_completesAfterBoundedDuration_resumesNormalGravity_andRejectsInfiniteUse() {
    val sonic = SonicAirBurstAbility()
    val airborne = VerticalPhysicsState(
      positionY = 80f,
      velocityY = -200f,
      movementState = CharacterMovementState.JUMP_DESCENDING,
      activeJumpKind = JumpKind.SHORT,
    )

    val act = sonic.tryActivate(SquadCharacterIds.SONIC, sonic.initialState(SquadCharacterIds.SONIC), airborne)
    assertTrue(act.result is AerialAbilityActivationResult.Activated)
    assertEquals(SonicAirBurstConfig.DEFAULT_BURST_MIN_UPWARD_VELOCITY, act.verticalPhysics.velocityY, 0.01f)
    assertEquals(CharacterMovementState.JUMP_ASCENDING, act.verticalPhysics.movementState)
    assertEquals(SonicAirBurstAbility.ABILITY_ID, act.verticalPhysics.aerialExtension?.abilityId)

    // Duplicate activation while active is rejected.
    val dupWhileActive = sonic.tryActivate(SquadCharacterIds.SONIC, act.abilityState, act.verticalPhysics)
    assertTrue(dupWhileActive.result is AerialAbilityActivationResult.Rejected)
    assertEquals(
      AerialAbilityRejectionReason.ALREADY_ACTIVE,
      (dupWhileActive.result as AerialAbilityActivationResult.Rejected).reason,
    )

    var ability = act.abilityState
    var physics = act.verticalPhysics
    val dt = fixed60HzConfig.fixedStepSeconds
    var terminationReason: AerialAbilityTerminationReason? = null

    repeat(20) {
      if (ability.isActive) {
        val step = sonic.advanceActiveStep(ability, physics, dt, GroundContactInput.Airborne)
        ability = step.abilityState
        physics = step.verticalPhysics
        if (step.terminatedReason != null) terminationReason = step.terminatedReason
      }
    }

    assertEquals(AerialAbilityLifecycleState.COMPLETED, ability.lifecycleState)
    assertEquals(AerialAbilityTerminationReason.DURATION_EXPIRED, terminationReason)
    assertNull("Aerial extension hook must detach once burst finishes", physics.aerialExtension)

    // Re-activation before landing must be rejected (no indefinite airborne flight).
    val secondMidAir = sonic.tryActivate(SquadCharacterIds.SONIC, ability, physics)
    assertTrue(secondMidAir.result is AerialAbilityActivationResult.Rejected)
    assertEquals(
      AerialAbilityRejectionReason.ALREADY_USED_THIS_AIRBORNE_PHASE,
      (secondMidAir.result as AerialAbilityActivationResult.Rejected).reason,
    )

    // Ordinary gravity pulls Sonic downward cleanly after completion.
    val vyBefore = physics.velocityY
    val afterNormalStep = physics.advanceStep(dt, GroundContactInput.Airborne).state
    val expectedDrop = (JumpPhysicsConfig.DEFAULT_GRAVITY_UNITS_PER_SEC_SQ * dt).toFloat()
    assertEquals(vyBefore - expectedDrop, afterNormalStep.velocityY, 0.1f)
  }

  @Test
  fun tailsFlightHover_depletesFiniteEnergyBudget_transitionsToDescendingGravity_andResetsOnLanding() {
    val tails = TailsFlightHoverAbility(TailsFlightConfig(maxFlightDurationSeconds = 0.50))
    val airborne = VerticalPhysicsState(
      positionY = 140f,
      velocityY = -300f,
      movementState = CharacterMovementState.JUMP_DESCENDING,
      activeJumpKind = JumpKind.LONG,
    )

    val act = tails.tryActivate(SquadCharacterIds.TAILS, tails.initialState(SquadCharacterIds.TAILS), airborne)
    assertTrue(act.result is AerialAbilityActivationResult.Activated)

    var ability = act.abilityState
    var physics = act.verticalPhysics
    val dt = 0.02
    var prevEnergy = ability.remainingEnergy
    var terminatedReason: AerialAbilityTerminationReason? = null

    // Advance 25 steps of 0.02s = 0.50s exact flight budget.
    repeat(25) {
      val step = tails.advanceActiveStep(ability, physics, dt, GroundContactInput.Airborne)
      ability = step.abilityState
      physics = step.verticalPhysics
      assertTrue("Energy must monotonically decrease", ability.remainingEnergy < prevEnergy)
      prevEnergy = ability.remainingEnergy
      if (step.terminatedReason != null) terminatedReason = step.terminatedReason
    }

    assertEquals(AerialAbilityLifecycleState.EXHAUSTED, ability.lifecycleState)
    assertEquals(AerialAbilityTerminationReason.ENERGY_DEPLETED, terminatedReason)
    assertEquals(0f, ability.remainingEnergy, 0.0001f)
    assertNull(physics.aerialExtension)

    // Subsequent steps apply normal full gravity until landing.
    var landed = false
    repeat(120) {
      if (!landed) {
        val step = physics.advanceStep(dt, GroundContactInput.GroundedAt(0f))
        physics = step.state
        if (step.landed) {
          landed = true
          ability = tails.onLanded(ability)
        }
      }
    }

    assertTrue("Tails must descend cleanly and land after energy depletion", landed)
    assertEquals(CharacterMovementState.GROUNDED, physics.movementState)
    assertEquals(AerialAbilityLifecycleState.READY, ability.lifecycleState)
    assertEquals(1f, ability.remainingEnergy, 0.0001f)
    assertFalse(ability.usedInCurrentAirbornePhase)
  }

  @Test
  fun knucklesGlide_terminatesOnDurationLandingAndCancellation_andResumesOrdinaryGravity() {
    val knuckles = KnucklesGlideAbility(KnucklesGlideConfig(maxGlideDurationSeconds = 0.60))
    val airborneHigh = VerticalPhysicsState(
      positionY = 260f,
      velocityY = -400f,
      movementState = CharacterMovementState.JUMP_DESCENDING,
      activeJumpKind = JumpKind.LONG,
    )

    // Case A: Terminates cleanly via duration expiration.
    val actA = knuckles.tryActivate(SquadCharacterIds.KNUCKLES, knuckles.initialState(SquadCharacterIds.KNUCKLES), airborneHigh)
    assertTrue(actA.result is AerialAbilityActivationResult.Activated)
    var abA = actA.abilityState
    var phA = actA.verticalPhysics
    var termA: AerialAbilityTerminationReason? = null
    repeat(35) {
      if (abA.isActive) {
        val step = knuckles.advanceActiveStep(abA, phA, 0.02, GroundContactInput.Airborne)
        abA = step.abilityState
        phA = step.verticalPhysics
        if (step.terminatedReason != null) termA = step.terminatedReason
      }
    }
    assertEquals(AerialAbilityLifecycleState.COMPLETED, abA.lifecycleState)
    assertEquals(AerialAbilityTerminationReason.DURATION_EXPIRED, termA)

    // Case B: Terminates cleanly upon landing while still gliding.
    val airborneLow = VerticalPhysicsState(
      positionY = 12f,
      velocityY = -120f,
      movementState = CharacterMovementState.JUMP_DESCENDING,
      activeJumpKind = JumpKind.SHORT,
    )
    val actB = knuckles.tryActivate(SquadCharacterIds.KNUCKLES, knuckles.initialState(SquadCharacterIds.KNUCKLES), airborneLow)
    var abB = actB.abilityState
    var phB = actB.verticalPhysics
    var landedTerm: AerialAbilityTerminationReason? = null
    repeat(15) {
      if (abB.isActive) {
        val step = knuckles.advanceActiveStep(abB, phB, 0.02, GroundContactInput.GroundedAt(0f))
        abB = step.abilityState
        phB = step.verticalPhysics
        if (step.terminatedReason != null) landedTerm = step.terminatedReason
      }
    }
    assertEquals(CharacterMovementState.GROUNDED, phB.movementState)
    assertEquals(AerialAbilityTerminationReason.LANDED, landedTerm)
    assertEquals(AerialAbilityLifecycleState.READY, abB.lifecycleState)

    // Case C: Terminates cleanly on explicit cancellation and immediately resumes full gravity.
    val actC = knuckles.tryActivate(SquadCharacterIds.KNUCKLES, knuckles.initialState(SquadCharacterIds.KNUCKLES), airborneHigh)
    val (cancelledAbility, postCancelPhysics) = knuckles.cancel(actC.abilityState, actC.verticalPhysics)
    assertEquals(AerialAbilityLifecycleState.CANCELLED, cancelledAbility.lifecycleState)
    assertEquals(AerialAbilityTerminationReason.CANCELLED, cancelledAbility.lastTerminationReason)
    assertNull(postCancelPhysics.aerialExtension)

    val vyBefore = postCancelPhysics.velocityY
    val dt = 0.02
    val afterStep = postCancelPhysics.advanceStep(dt, GroundContactInput.Airborne).state
    assertEquals(vyBefore - (JumpPhysicsConfig.DEFAULT_GRAVITY_UNITS_PER_SEC_SQ * dt).toFloat(), afterStep.velocityY, 0.2f)
  }

  @Test
  fun groundedAerialAbilityRequest_isRejectedSafely() {
    val squad = createRunningSquad()
    val (afterDoubleTap, results) = triggerDoubleTap(squad, startMs = 10L)

    assertEquals(3, results.size)
    results.forEach { result ->
      assertTrue(result is AerialAbilityActivationResult.Rejected)
      assertEquals(
        AerialAbilityRejectionReason.NOT_AIRBORNE,
        (result as AerialAbilityActivationResult.Rejected).reason,
      )
    }
    afterDoubleTap.members.forEach { member ->
      assertEquals(AerialAbilityLifecycleState.READY, member.abilityState.lifecycleState)
      assertTrue(member.verticalPhysics.isGrounded)
    }
  }

  // ---------------------------------------------------------------------------
  // 2. Squad Simulation, Extensibility & Isolated Per-Member Failure Handling
  // ---------------------------------------------------------------------------

  @Test
  fun squadInitialization_requiresExactlyThreeUniqueSlots_andEstablishesStableFormationOffsets() {
    val squad = createRunningSquad()
    assertEquals(3, squad.members.size)
    assertEquals(SquadCharacterIds.SONIC, squad.memberAt(0).characterId)
    assertEquals(SquadCharacterIds.TAILS, squad.memberAt(1).characterId)
    assertEquals(SquadCharacterIds.KNUCKLES, squad.memberAt(2).characterId)
    assertEquals(0f, squad.memberAt(0).targetFormationOffsetX, 0.001f)
    assertEquals(-56f, squad.memberAt(1).targetFormationOffsetX, 0.001f)
    assertEquals(-112f, squad.memberAt(2).targetFormationOffsetX, 0.001f)

    var rejectedWrongCount = false
    try {
      SquadTraversalSimulationState.forLevelDimensions(
        dimensions = sampleDimensions,
        viewport = sampleViewport,
        deployedCharacterIds = listOf(SquadCharacterIds.SONIC, SquadCharacterIds.TAILS),
      )
    } catch (_: IllegalArgumentException) {
      rejectedWrongCount = true
    }
    assertTrue("Squad with != 3 characters must fail fast", rejectedWrongCount)

    var rejectedDuplicates = false
    try {
      SquadTraversalSimulationState.forLevelDimensions(
        dimensions = sampleDimensions,
        viewport = sampleViewport,
        deployedCharacterIds = listOf(SquadCharacterIds.SONIC, SquadCharacterIds.SONIC, SquadCharacterIds.KNUCKLES),
      )
    } catch (_: IllegalArgumentException) {
      rejectedDuplicates = true
    }
    assertTrue("Squad with duplicate character IDs must fail fast", rejectedDuplicates)
  }

  @Test
  fun unregisteredCharacter_receivesSafeRejectionWithoutSubstitutingAbilityOrCancellingSquadmates() {
    // Deploy hero_slot_04 (no registered aerial ability) alongside Sonic and Tails.
    var squad = createRunningSquad(
      deployedIds = listOf(SquadCharacterIds.SONIC, SquadCharacterIds.TAILS, "hero_slot_04"),
    )
    assertEquals(AerialAbilityLifecycleState.UNAVAILABLE, squad.memberAt(2).abilityState.lifecycleState)

    squad = triggerShortJumpAndLaunch(squad)
    val nowMs = squad.gestureClockNanos / 1_000_000L
    val (afterDoubleTap, results) = triggerDoubleTap(squad, startMs = nowMs + 10L)

    assertEquals(3, results.size)
    assertTrue(results[0] is AerialAbilityActivationResult.Activated)
    assertEquals(SonicAirBurstAbility.ABILITY_ID, (results[0] as AerialAbilityActivationResult.Activated).abilityId)

    assertTrue(results[1] is AerialAbilityActivationResult.Activated)
    assertEquals(TailsFlightHoverAbility.ABILITY_ID, (results[1] as AerialAbilityActivationResult.Activated).abilityId)

    assertTrue(results[2] is AerialAbilityActivationResult.Rejected)
    val slot2Rejection = results[2] as AerialAbilityActivationResult.Rejected
    assertEquals("hero_slot_04", slot2Rejection.characterId)
    assertNull(slot2Rejection.abilityId)
    assertEquals(AerialAbilityRejectionReason.NO_ABILITY_REGISTERED, slot2Rejection.reason)

    assertTrue(afterDoubleTap.memberAt(0).abilityState.isActive)
    assertTrue(afterDoubleTap.memberAt(1).abilityState.isActive)
    assertEquals(AerialAbilityLifecycleState.UNAVAILABLE, afterDoubleTap.memberAt(2).abilityState.lifecycleState)
  }

  @Test
  fun oneCharacterRejectedJumpOrAbility_neverCancelsOtherTwoCharacters() {
    var squad = createRunningSquad()
    // Launch all 3 into a short jump.
    squad = triggerShortJumpAndLaunch(squad)

    // Give slot 0 an elevated platform surface so ONLY slot 0 lands while slots 1 & 2 stay airborne.
    val slot0Y = squad.memberAt(0).verticalPhysics.positionY
    val mixedContacts = SquadGroundContactInput(
      listOf(
        GroundContactInput.GroundedAt(slot0Y), // Slot 0 lands when descending
        GroundContactInput.Airborne,
        GroundContactInput.Airborne,
      ),
    )
    repeat(35) {
      squad = squad.advance(fixed60HzConfig.fixedStepSeconds, mixedContacts).state
    }

    assertTrue("Slot 0 should be grounded on elevated contact", squad.memberAt(0).verticalPhysics.isGrounded)
    assertTrue("Slot 1 should remain airborne", squad.memberAt(1).verticalPhysics.isAirborne)
    assertTrue("Slot 2 should remain airborne", squad.memberAt(2).verticalPhysics.isAirborne)

    // Double-tap now: Slot 0 (grounded) is rejected, while Slot 1 (Tails) and Slot 2 (Knuckles) BOTH activate!
    val nowMs = squad.gestureClockNanos / 1_000_000L
    val (afterDoubleTap, abilityResults) = triggerDoubleTap(squad, startMs = nowMs + 10L)

    assertTrue(abilityResults[0] is AerialAbilityActivationResult.Rejected)
    assertEquals(
      AerialAbilityRejectionReason.NOT_AIRBORNE,
      (abilityResults[0] as AerialAbilityActivationResult.Rejected).reason,
    )
    assertTrue(abilityResults[1] is AerialAbilityActivationResult.Activated)
    assertTrue(abilityResults[2] is AerialAbilityActivationResult.Activated)

    // Press-and-hold LongJump now: Slot 0 (grounded) accepts LongJump, while airborne Slots 1 & 2 reject jump cleanly!
    val holdStartMs = (afterDoubleTap.gestureClockNanos / 1_000_000L) + 10L
    var held = afterDoubleTap.onTouchEvent(TouchEvent(TouchEventType.DOWN, holdStartMs)).state
    val holdUp = held.onTouchEvent(TouchEvent(TouchEventType.UP, holdStartMs + 250L))
    held = holdUp.state

    assertEquals(3, holdUp.jumpOutcomes.size)
    assertTrue("Grounded Slot 0 must accept LongJump", holdUp.jumpOutcomes[0].accepted)
    assertFalse("Airborne Slot 1 must reject jump", holdUp.jumpOutcomes[1].accepted)
    assertFalse("Airborne Slot 2 must reject jump", holdUp.jumpOutcomes[2].accepted)
    assertTrue("Slot 1 Tails flight must remain active", held.memberAt(1).abilityState.isActive)
    assertTrue("Slot 2 Knuckles glide must remain active", held.memberAt(2).abilityState.isActive)
  }

  @Test
  fun formationRejoin_isBoundedNonTeleportingNonOscillating_andNeverOverridesActiveAbility() {
    var squad = createRunningSquad()
    squad = triggerShortJumpAndLaunch(squad)

    // Activate all 3 aerial abilities via double-tap.
    val nowMs = squad.gestureClockNanos / 1_000_000L
    squad = triggerDoubleTap(squad, startMs = nowMs + 10L).first

    // Advance 10 fixed steps (~0.167s): Sonic Air Burst is still active and surging forward.
    repeat(10) {
      squad = squad.advance(fixed60HzConfig.fixedStepSeconds, allAirborne).state
    }
    val sonicDuringBurst = squad.memberAt(0)
    assertTrue(sonicDuringBurst.abilityState.isActive)
    assertEquals(FormationRejoinStatus.SUSPENDED_FOR_ABILITY, sonicDuringBurst.rejoinStatus)
    assertTrue(
      "Sonic must surge ahead during Air Burst without rejoin fighting the ability",
      sonicDuringBurst.horizontalFormationError > 25f,
    )

    // Advance 6 more steps so Sonic finishes his 0.22s burst and begins bounded rejoining.
    repeat(6) {
      squad = squad.advance(fixed60HzConfig.fixedStepSeconds, allAirborne).state
    }
    assertEquals(AerialAbilityLifecycleState.COMPLETED, squad.memberAt(0).abilityState.lifecycleState)
    assertEquals(FormationRejoinStatus.REJOINING, squad.memberAt(0).rejoinStatus)

    val maxStepMove = (SquadFormationConfig.DEFAULT_REJOIN_SPEED_UNITS_PER_SEC * fixed60HzConfig.fixedStepSeconds).toFloat() + 0.05f
    var prevError = squad.memberAt(0).horizontalFormationError
    assertTrue(prevError > 0f)

    // Step through rejoin: error must decrease monotonically, never exceed bounded speed, never overshoot < 0.
    repeat(30) {
      squad = squad.advance(fixed60HzConfig.fixedStepSeconds, allAirborne).state
      val currentError = squad.memberAt(0).horizontalFormationError
      assertTrue("Rejoin must never overshoot target formation (error=$currentError)", currentError >= -0.001f)
      assertTrue("Rejoin must never move away from target", currentError <= prevError + 0.0001f)
      assertTrue(
        "Rejoin step must be strictly bounded (no teleportation): moved=${prevError - currentError}, max=$maxStepMove",
        (prevError - currentError) <= maxStepMove,
      )
      prevError = currentError
    }

    assertEquals(0f, squad.memberAt(0).horizontalFormationError, 0.001f)
    assertEquals(FormationRejoinStatus.IN_FORMATION, squad.memberAt(0).rejoinStatus)
  }

  @Test
  fun excessiveSeparation_reportsExplicitCannotRejoinStatus_withoutTeleporting() {
    val base = createRunningSquad()
    val slot2Target = base.memberAt(2).targetFormationOffsetX
    // Place slot 2 outside maxAcceptableHorizontalSeparation (160f) intentionally.
    val displacedOffset = slot2Target - 240f
    val displacedMembers = base.members.mapIndexed { idx, m ->
      if (idx == 2) m.copy(currentFormationOffsetX = displacedOffset) else m
    }
    val displacedSquad = base.copy(members = displacedMembers)

    val tick = displacedSquad.advance(fixed60HzConfig.fixedStepSeconds, flatGround)
    val slot2After = tick.state.memberAt(2)

    assertEquals(FormationRejoinStatus.CANNOT_REJOIN_SEPARATION_EXCEEDED, slot2After.rejoinStatus)
    assertEquals(
      "Separated character must NOT silently teleport back into formation",
      displacedOffset,
      slot2After.currentFormationOffsetX,
      0.001f,
    )
    assertEquals(FormationRejoinStatus.IN_FORMATION, tick.state.memberAt(0).rejoinStatus)
    assertEquals(FormationRejoinStatus.IN_FORMATION, tick.state.memberAt(1).rejoinStatus)
  }

  // ---------------------------------------------------------------------------
  // 3. Shared Input Routing & Registry Extensibility
  // ---------------------------------------------------------------------------

  @Test
  fun sharedGestures_routeTapHoldAndDoubleTapToAllThreeMembersWithoutDuplicates() {
    // Test A: Quick tap -> exactly one ShortJump per member (3 outcomes total).
    var squadTap = createRunningSquad()
    squadTap = squadTap.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
    squadTap = squadTap.onTouchEvent(TouchEvent(TouchEventType.UP, 60L)).state
    var totalJumpOutcomes = 0
    repeat(20) {
      val tick = squadTap.advance(fixed60HzConfig.fixedStepSeconds, flatGround)
      squadTap = tick.state
      totalJumpOutcomes += tick.jumpOutcomes.size
    }
    assertEquals(3, totalJumpOutcomes)
    squadTap.members.forEach { assertEquals(JumpKind.SHORT, it.verticalPhysics.activeJumpKind) }

    // Test B: Press-and-hold -> exactly one LongJump per member, higher apex than short jump.
    var squadHold = createRunningSquad()
    squadHold = squadHold.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
    val holdRelease = squadHold.onTouchEvent(TouchEvent(TouchEventType.UP, 260L))
    assertEquals(1, holdRelease.emittedCommands.size)
    assertTrue(holdRelease.emittedCommands.single() is TraversalGestureCommand.LongJump)
    assertEquals(3, holdRelease.jumpOutcomes.size)
    holdRelease.jumpOutcomes.forEach {
      assertTrue(it.accepted)
      assertEquals(JumpKind.LONG, it.jumpKind)
    }

    // Test C: Double-tap while airborne -> exactly one RequestAerialAbility activating all 3 distinct abilities.
    var squadDouble = holdRelease.state
    repeat(6) {
      squadDouble = squadDouble.advance(fixed60HzConfig.fixedStepSeconds, allAirborne).state
    }
    val nowMs = squadDouble.gestureClockNanos / 1_000_000L
    val (afterDouble, outcomes) = triggerDoubleTap(squadDouble, startMs = nowMs + 10L)
    assertEquals(3, outcomes.size)
    assertEquals(SonicAirBurstAbility.ABILITY_ID, (outcomes[0] as AerialAbilityActivationResult.Activated).abilityId)
    assertEquals(TailsFlightHoverAbility.ABILITY_ID, (outcomes[1] as AerialAbilityActivationResult.Activated).abilityId)
    assertEquals(KnucklesGlideAbility.ABILITY_ID, (outcomes[2] as AerialAbilityActivationResult.Activated).abilityId)
    afterDouble.members.forEach { assertTrue(it.abilityState.isActive) }
  }

  @Test
  fun abilityRegistry_supportsExtensibleCustomCharacterRegistrationWithoutSquadChanges() {
    val customAbility = object : AerialAbilityHandler {
      override val abilityId: String = "custom_dash_hop"
      override val displayLabel: String = "Custom Dash Hop"
      override val maxDurationSeconds: Double = 0.15

      override fun initialState(characterId: String): AerialAbilityRuntimeState = AerialAbilityRuntimeState(
        abilityId = abilityId,
        characterId = characterId,
        lifecycleState = AerialAbilityLifecycleState.READY,
        maxDurationSeconds = maxDurationSeconds,
      )

      override fun tryActivate(
        characterId: String,
        currentAbilityState: AerialAbilityRuntimeState,
        verticalPhysics: VerticalPhysicsState,
      ): AerialAbilityActivationOutcome {
        if (!verticalPhysics.isAirborne || currentAbilityState.usedInCurrentAirbornePhase) {
          return AerialAbilityActivationOutcome(
            result = AerialAbilityActivationResult.Rejected(characterId, abilityId, AerialAbilityRejectionReason.NOT_AIRBORNE),
            abilityState = currentAbilityState,
            verticalPhysics = verticalPhysics,
          )
        }
        val active = currentAbilityState.copy(
          lifecycleState = AerialAbilityLifecycleState.ACTIVE,
          usedInCurrentAirbornePhase = true,
        )
        return AerialAbilityActivationOutcome(
          result = AerialAbilityActivationResult.Activated(characterId, abilityId, active),
          abilityState = active,
          verticalPhysics = verticalPhysics.copy(velocityY = 300f, aerialExtension = active),
        )
      }

      override fun advanceActiveStep(
        abilityState: AerialAbilityRuntimeState,
        verticalPhysics: VerticalPhysicsState,
        stepSeconds: Double,
        groundContact: GroundContactInput,
      ): AerialAbilityStepOutcome {
        val nextPhysics = verticalPhysics.advanceStep(stepSeconds, groundContact)
        return AerialAbilityStepOutcome(
          abilityState = abilityState.copy(elapsedSeconds = abilityState.elapsedSeconds + stepSeconds),
          verticalPhysics = nextPhysics.state,
          landed = nextPhysics.landed,
        )
      }

      override fun onLanded(abilityState: AerialAbilityRuntimeState): AerialAbilityRuntimeState =
        abilityState.copy(lifecycleState = AerialAbilityLifecycleState.READY, usedInCurrentAirbornePhase = false)

      override fun cancel(
        abilityState: AerialAbilityRuntimeState,
        verticalPhysics: VerticalPhysicsState,
      ): Pair<AerialAbilityRuntimeState, VerticalPhysicsState> =
        abilityState.copy(lifecycleState = AerialAbilityLifecycleState.CANCELLED) to verticalPhysics.copy(aerialExtension = null)
    }

    val extendedRegistry = AerialAbilityRegistry.default().withHandler("hero_slot_04", customAbility)
    var squad = createRunningSquad(
      deployedIds = listOf(SquadCharacterIds.SONIC, SquadCharacterIds.TAILS, "hero_slot_04"),
      registry = extendedRegistry,
    )
    squad = triggerShortJumpAndLaunch(squad)
    val nowMs = squad.gestureClockNanos / 1_000_000L
    val (_, results) = triggerDoubleTap(squad, startMs = nowMs + 10L)

    assertTrue(results[2] is AerialAbilityActivationResult.Activated)
    assertEquals("custom_dash_hop", (results[2] as AerialAbilityActivationResult.Activated).abilityId)
  }

  // ---------------------------------------------------------------------------
  // 4. Phase 3A Lifecycle, Auto-Scroll Independence & Determinism
  // ---------------------------------------------------------------------------

  @Test
  fun lifecyclePauseResumeStopRestart_freezeResumeAndResetAllThreeMembersAndAbilityTimers() {
    var squad = createRunningSquad()
    squad = triggerShortJumpAndLaunch(squad)
    val nowMs = squad.gestureClockNanos / 1_000_000L
    squad = triggerDoubleTap(squad, startMs = nowMs + 10L).first

    // Advance 5 steps while all 3 abilities are active.
    repeat(5) {
      squad = squad.advance(fixed60HzConfig.fixedStepSeconds, allAirborne).state
    }

    val paused = squad.pause().state
    assertEquals(SimulationLifecycleState.PAUSED, paused.foundation.lifecycle)

    val snapshotProgressionX = paused.foundation.progression.positionX
    val snapshotMembers = paused.members

    // Advance large elapsed time & send touch events while paused -> ZERO movement or timer change.
    val tickWhilePaused = paused.advance(1.25, allAirborne)
    assertTrue(tickWhilePaused.foundationTick.ignoredBecauseNotRunning)
    assertEquals(0, tickWhilePaused.foundationTick.stepsExecuted)
    assertEquals(snapshotProgressionX, tickWhilePaused.state.foundation.progression.positionX, 0.0001f)
    assertEquals(snapshotMembers, tickWhilePaused.state.members)

    val touchWhilePaused = tickWhilePaused.state.onTouchEvent(TouchEvent(TouchEventType.DOWN, nowMs + 500L))
    assertTrue(touchWhilePaused.ignoredBecauseNotRunning)

    // Resume: zero time jump on resume, exact single-step progression on next tick.
    val resumed = tickWhilePaused.state.resume().state
    assertEquals(SimulationLifecycleState.RUNNING, resumed.foundation.lifecycle)
    assertEquals(0L, resumed.foundation.clock.accumulatorNanos)
    assertEquals(snapshotMembers, resumed.members)

    val postResumeTick = resumed.advance(fixed60HzConfig.fixedStepSeconds, allAirborne)
    assertEquals(1, postResumeTick.foundationTick.stepsExecuted)
    assertTrue(
      "Active Tails ability timer must resume smoothly by exactly 1 fixed step",
      postResumeTick.state.memberAt(1).abilityState.elapsedSeconds > snapshotMembers[1].abilityState.elapsedSeconds,
    )

    // Stop: blocks all updates until explicit restart.
    val stopped = postResumeTick.state.stop().state
    assertEquals(SimulationLifecycleState.STOPPED, stopped.foundation.lifecycle)
    val tickWhileStopped = stopped.advance(0.50, allAirborne)
    assertTrue(tickWhileStopped.foundationTick.ignoredBecauseNotRunning)
    assertEquals(stopped.members, tickWhileStopped.state.members)

    // Restart: cleanly resets progression, clock, gesture, and all 3 members.
    val restarted = tickWhileStopped.state.restart().state
    assertEquals(SimulationLifecycleState.RUNNING, restarted.foundation.lifecycle)
    assertEquals(0f, restarted.foundation.progression.positionX, 0.0001f)
    assertEquals(0L, restarted.gestureClockNanos)
    restarted.members.forEachIndexed { idx, member ->
      assertEquals(0f, member.verticalPhysics.positionY, 0.0001f)
      assertEquals(0f, member.verticalPhysics.velocityY, 0.0001f)
      assertEquals(CharacterMovementState.GROUNDED, member.verticalPhysics.movementState)
      assertEquals(AerialAbilityLifecycleState.READY, member.abilityState.lifecycleState)
      assertEquals(1f, member.abilityState.remainingEnergy, 0.0001f)
      assertFalse(member.abilityState.usedInCurrentAirbornePhase)
      assertEquals(SquadFormationConfig.DEFAULT_SLOT_OFFSETS_X[idx], member.currentFormationOffsetX, 0.0001f)
      assertEquals(FormationRejoinStatus.IN_FORMATION, member.rejoinStatus)
    }
  }

  @Test
  fun automaticHorizontalProgression_isIdenticalRegardlessOfAerialAbilities_andSimulationIsDeterministic() {
    fun runScenario(activateAbilities: Boolean): SquadTraversalSimulationState {
      var s = createRunningSquad()
      s = triggerShortJumpAndLaunch(s)
      if (activateAbilities) {
        val nowMs = s.gestureClockNanos / 1_000_000L
        s = triggerDoubleTap(s, startMs = nowMs + 10L).first
      }
      // Run identical varied frame deltas across 40 frames.
      val frameDeltas = listOf(0.016, 0.017, 0.033, 0.010, 0.025)
      repeat(40) { idx ->
        s = s.advance(frameDeltas[idx % frameDeltas.size], flatGround).state
      }
      return s
    }

    val withAbilitiesRun1 = runScenario(activateAbilities = true)
    val withAbilitiesRun2 = runScenario(activateAbilities = true)
    val withoutAbilities = runScenario(activateAbilities = false)

    // Exact determinism across repeated identical runs.
    assertEquals(withAbilitiesRun1.foundation.progression.positionX, withAbilitiesRun2.foundation.progression.positionX, 0f)
    assertEquals(withAbilitiesRun1.members, withAbilitiesRun2.members)

    // Shared automatic horizontal world progression is strictly independent of aerial abilities.
    assertEquals(
      withoutAbilities.foundation.progression.positionX,
      withAbilitiesRun1.foundation.progression.positionX,
      0.0001f,
    )
    assertTrue(withAbilitiesRun1.foundation.progression.positionX > 0f)
  }
}
