package com.example

import com.example.data.level.LevelConversionResult
import com.example.data.level.LevelDtoMapper
import com.example.data.level.LevelJsonParseResult
import com.example.data.level.LevelJsonParser
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelDimensions
import com.example.domain.level.LevelTerrainDefinition
import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import com.example.domain.simulation.AerialAbilityLifecycleState
import com.example.domain.simulation.AerialAbilityTerminationReason
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.CollidableSurfaceKind
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.GroundContactInput
import com.example.domain.simulation.NoOpSlopeSurfaceResolver
import com.example.domain.simulation.SimulationLifecycleState
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.SquadFormationConfig
import com.example.domain.simulation.SurfaceContactKind
import com.example.domain.simulation.TerrainCollisionConfig
import com.example.domain.simulation.TerrainCollisionWorld
import com.example.domain.simulation.TerrainSquadSimulationState
import com.example.domain.simulation.TerrainSurface
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.simulation.WorldInteractionExtensionRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic pure-JVM unit tests for Phase 3C — World Terrain, Ground Contact & Platform
 * Collision Foundation.
 */
class TerrainCollisionSimulationTest {

  private val sampleDimensions = LevelDimensions(
    lengthUnits = 9_600f,
    worldHeightUnits = 1_200f,
    baselineGroundY = 192f,
    defaultScrollSpeedUnitsPerSec = 420f,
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

  private fun loadFrontierCoastLevel(): LevelDefinition {
    val candidateA = File("src/main/assets/levels/z1_a1_frontier_coast.json")
    val candidateB = File("app/src/main/assets/levels/z1_a1_frontier_coast.json")
    val file = if (candidateA.exists()) candidateA else candidateB
    assertTrue("Frontier Coast level JSON must exist at ${file.path}", file.exists())
    val parsed = LevelJsonParser().parse(file.readText())
    assertTrue("Frontier Coast JSON must parse cleanly", parsed is LevelJsonParseResult.Success)
    val mapped = LevelDtoMapper().toDomain((parsed as LevelJsonParseResult.Success).dto)
    assertTrue("Frontier Coast DTO must convert cleanly", mapped is LevelConversionResult.Success)
    return (mapped as LevelConversionResult.Success).level
  }

  private fun triggerLongJump(
    initial: TerrainSquadSimulationState,
    startMs: Long = 0L,
  ): TerrainSquadSimulationState {
    var s = initial.onTouchEvent(TouchEvent(TouchEventType.DOWN, startMs)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.UP, startMs + 260L)).state
    return s
  }

  private fun triggerDoubleTap(
    initial: TerrainSquadSimulationState,
    startMs: Long,
  ): TerrainSquadSimulationState {
    var s = initial.onTouchEvent(TouchEvent(TouchEventType.DOWN, startMs)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.UP, startMs + 40L)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.DOWN, startMs + 100L)).state
    s = s.onTouchEvent(TouchEvent(TouchEventType.UP, startMs + 140L)).state
    return s
  }

  // ---------------------------------------------------------------------------
  // 1. Frontier Coast Level Terrain Mapping & Extension Contracts
  // ---------------------------------------------------------------------------

  @Test
  fun frontierCoastLevel_mapsGroundPlatformsBridgesGapsAndPreservesSlopesForFutureExtensions() {
    val level = loadFrontierCoastLevel()
    val world = TerrainCollisionWorld.fromLevelDefinition(level)

    // 3 GROUND + 1 PLATFORM + 1 BRIDGE = 5 collidable horizontal surfaces.
    assertEquals(5, world.surfaces.size)
    assertEquals(1, world.gaps.size)
    assertEquals("seg_tidal_gap", world.gaps.single().id)
    assertEquals(1, world.slopeSegments.size)
    assertEquals("seg_coastal_rise", world.slopeSegments.single().id)

    // Overlapping horizontal region (x = 3200): upper cliff platform (448) sits above boardwalk (192).
    val stacked = world.surfacesAtX(3200f)
    assertEquals(2, stacked.size)
    assertEquals("seg_upper_cliff_platform", stacked[0].id)
    assertEquals(CollidableSurfaceKind.PLATFORM_TOP, stacked[0].kind)
    assertEquals(448f, stacked[0].surfaceY, 0.001f)
    assertEquals("seg_mid_boardwalk", stacked[1].id)
    assertEquals(CollidableSurfaceKind.GROUND, stacked[1].kind)
    assertEquals(192f, stacked[1].surfaceY, 0.001f)

    // Extension contracts exist and remain inactive by default in Phase 3C.
    val extensions = WorldInteractionExtensionRegistry()
    assertNull(extensions.slopeResolver.sampleSlopeAt(world.slopeSegments.single(), 4900f))
    assertEquals(NoOpSlopeSurfaceResolver, extensions.slopeResolver)
    assertNull(extensions.springHook)
    assertNull(extensions.boosterHook)
    assertNull(extensions.hazardHook)
    assertNull(extensions.collectibleHook)
    assertNull(extensions.checkpointHook)

    // All 3 squad members spawn cleanly inside opening ground bounds on Frontier Coast.
    val sim = TerrainSquadSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60HzConfig,
    ).start().state

    for (slot in 0..2) {
      assertTrue("Slot $slot must start at worldX >= 0", sim.worldPositionOf(slot).x >= 0f)
      assertEquals("seg_opening_beach", sim.supportingSurfaceIds[slot])
      assertEquals(192f, sim.memberAt(slot).verticalPhysics.positionY, 0.001f)
      assertTrue(sim.memberAt(slot).verticalPhysics.isGrounded)
    }
  }

  // ---------------------------------------------------------------------------
  // 2. Ground Surfaces, Seamless Transitions & Stepping Off Edges Into Gaps
  // ---------------------------------------------------------------------------

  @Test
  fun adjoiningFlatGroundSurfaces_transitionSeamlesslyWithoutSpuriousFalling() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("ground_a", CollidableSurfaceKind.GROUND, 0f, 300f, 192f),
        TerrainSurface("ground_b", CollidableSurfaceKind.GROUND, 300f, 800f, 192f),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60HzConfig,
      initialStartX = 250f,
    ).start().state

    // Run 40 steps (~0.67s -> +280 units) across the x = 300 seam for all 3 slots.
    repeat(40) {
      val tick = sim.advance(fixed60HzConfig.fixedStepSeconds)
      sim = tick.state
      for (slot in 0..2) {
        assertTrue("Slot $slot should never lose ground across flat seam", sim.memberAt(slot).verticalPhysics.isGrounded)
        assertTrue("No stepped-off event should fire on flat seam", tick.memberReports[slot].steppedOffSurfaceIds.isEmpty())
      }
    }

    for (slot in 0..2) {
      assertEquals("ground_b", sim.supportingSurfaceIds[slot])
      assertEquals(192f, sim.memberAt(slot).verticalPhysics.positionY, 0.001f)
    }
  }

  @Test
  fun staggeredGapDeparture_charactersLeaveEdgeAndFallIndependently() {
    val level = loadFrontierCoastLevel()
    // Start progression just before seg_tidal_gap (starts at x = 2200).
    // Slot 0 (Sonic): 2180, Slot 1 (Tails): 2124, Slot 2 (Knuckles): 2068.
    var sim = TerrainSquadSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60HzConfig,
      initialStartX = 2180f,
    ).start().state

    // Advance 5 fixed steps (~35 units forward -> Sonic at ~2215 past edge, Tails at ~2159, Knuckles at ~2103).
    val steppedOffSlot0 = mutableListOf<String>()
    repeat(5) {
      val tick = sim.advance(fixed60HzConfig.fixedStepSeconds)
      sim = tick.state
      steppedOffSlot0.addAll(tick.memberReports[0].steppedOffSurfaceIds)
    }

    assertTrue("Sonic must report stepping off seg_opening_beach", steppedOffSlot0.contains("seg_opening_beach"))
    assertEquals(CharacterMovementState.JUMP_DESCENDING, sim.memberAt(0).verticalPhysics.movementState)
    assertNull(sim.supportingSurfaceIds[0])
    assertTrue("Sonic must be falling below 192f", sim.memberAt(0).verticalPhysics.positionY < 192f)

    // Tails & Knuckles have NOT reached x = 2200 yet — they must remain grounded!
    assertTrue("Tails must still be grounded on seg_opening_beach", sim.memberAt(1).verticalPhysics.isGrounded)
    assertEquals("seg_opening_beach", sim.supportingSurfaceIds[1])
    assertTrue("Knuckles must still be grounded on seg_opening_beach", sim.memberAt(2).verticalPhysics.isGrounded)
    assertEquals("seg_opening_beach", sim.supportingSurfaceIds[2])

    // Advance 8 more steps (~56 units -> Tails crosses x = 2200 and falls while Knuckles is still on ground!).
    repeat(8) {
      sim = sim.advance(fixed60HzConfig.fixedStepSeconds).state
    }
    assertTrue("Tails must now be falling", sim.memberAt(1).verticalPhysics.isAirborne)
    assertTrue("Tails Y must drop below 192f", sim.memberAt(1).verticalPhysics.positionY < 192f)
    assertTrue("Knuckles must still remain grounded until his own X crosses 2200", sim.memberAt(2).verticalPhysics.isGrounded)
  }

  // ---------------------------------------------------------------------------
  // 3. Platform Tops, One-Way Pass-Through, Zero Tunneling & Edge Drop-Off
  // ---------------------------------------------------------------------------

  @Test
  fun oneWayPlatformTop_allowsJumpingUpThrough_landsCleanlyOnTop_andFallsOffTrailingEdge() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("ground_lower", CollidableSurfaceKind.GROUND, 0f, 3000f, 192f),
        // Elevated one-way platform 128 units above ground (well within LongJump ~209.5u apex).
        TerrainSurface("plat_mid", CollidableSurfaceKind.PLATFORM_TOP, 200f, 700f, 320f, oneWay = true),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60HzConfig,
      initialStartX = 240f, // Sonic starts directly underneath plat_mid at x = 240!
    ).start().state

    // Press-and-hold LongJump while directly beneath plat_mid.
    sim = triggerLongJump(sim, startMs = 0L)

    var sonicPassedThroughAbovePlatform = false
    var sonicLandedOnPlatform = false
    var sonicSteppedOffPlatform = false
    var sonicLandedBackOnLowerGround = false

    // Step up to 140 steps (~2.33s -> ~980 world units forward, crossing plat_mid endX = 700).
    repeat(140) {
      val tick = sim.advance(fixed60HzConfig.fixedStepSeconds)
      sim = tick.state
      val sonic = sim.memberAt(0)
      val report = tick.memberReports[0]

      if (sonic.verticalPhysics.isAscending && sonic.verticalPhysics.positionY > 320f) {
        sonicPassedThroughAbovePlatform = true
      }
      if ("plat_mid" in report.landedSurfaceIds) {
        sonicLandedOnPlatform = true
      }
      if ("plat_mid" in report.steppedOffSurfaceIds) {
        sonicSteppedOffPlatform = true
      }
      if (sonicSteppedOffPlatform && "ground_lower" in report.landedSurfaceIds) {
        sonicLandedBackOnLowerGround = true
      }
    }

    assertTrue("Sonic must pass upward through one-way platform", sonicPassedThroughAbovePlatform)
    assertTrue("Sonic must land cleanly on plat_mid top", sonicLandedOnPlatform)
    assertTrue("Sonic must step off plat_mid trailing edge at x = 700", sonicSteppedOffPlatform)
    assertTrue("Sonic must fall and land back onto ground_lower", sonicLandedBackOnLowerGround)
    assertEquals("ground_lower", sim.supportingSurfaceIds[0])
    assertEquals(192f, sim.memberAt(0).verticalPhysics.positionY, 0.001f)
  }

  @Test
  fun highSpeedFallingOverThinPlatformTop_doesNotTunnelThroughToLowerGround() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("ground_bottom", CollidableSurfaceKind.GROUND, 0f, 1000f, 0f),
        TerrainSurface("thin_platform", CollidableSurfaceKind.PLATFORM_TOP, 100f, 600f, 300f, oneWay = true),
      ),
    )

    // Character falling fast at vy = -1200 u/s from y = 310 (one 60 Hz step drops ~20.3 units -> y = 289.7 < 300).
    val resolution = world.resolveGroundContact(
      nextWorldX = 250f,
      currentY = 310f,
      isGrounded = false,
      previousSurfaceId = null,
    )

    assertEquals(GroundContactInput.GroundedAt(300f), resolution.groundContact)
    assertEquals("thin_platform", resolution.supportingSurface?.id)

    // If character is already BELOW the thin platform (y = 280), must NOT snap up to 300!
    val belowResolution = world.resolveGroundContact(
      nextWorldX = 250f,
      currentY = 280f,
      isGrounded = false,
      previousSurfaceId = null,
    )
    assertEquals(GroundContactInput.GroundedAt(0f), belowResolution.groundContact)
    assertEquals("ground_bottom", belowResolution.supportingSurface?.id)
  }

  // ---------------------------------------------------------------------------
  // 4. Squad Independence: Landing & Aerial Abilities With Terrain
  // ---------------------------------------------------------------------------

  @Test
  fun leadCharacterLandingOnElevatedPlatform_doesNotForceTrailingSquadMembersToLand() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("ground_base", CollidableSurfaceKind.GROUND, 0f, 2000f, 192f),
        // Narrow elevated platform positioned so Sonic lands on it while Tails & Knuckles are still behind its leading edge.
        TerrainSurface("plat_narrow", CollidableSurfaceKind.PLATFORM_TOP, 540f, 640f, 310f, oneWay = true),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60HzConfig,
      initialStartX = 280f,
    ).start().state

    // Long jump from x = 280; during ~0.62s (~260u forward) Sonic reaches x ~ 540 descending near y = 310,
    // while Tails (~484) and Knuckles (~428) are still horizontally behind plat_narrow!
    sim = triggerLongJump(sim, startMs = 0L)

    var sawSonicLandedWhileOthersAirborne = false
    repeat(60) {
      val tick = sim.advance(fixed60HzConfig.fixedStepSeconds)
      sim = tick.state
      val s0 = sim.memberAt(0).verticalPhysics
      val s1 = sim.memberAt(1).verticalPhysics
      val s2 = sim.memberAt(2).verticalPhysics
      if (s0.isGrounded && sim.supportingSurfaceIds[0] == "plat_narrow" && s1.isAirborne && s2.isAirborne) {
        sawSonicLandedWhileOthersAirborne = true
      }
    }

    assertTrue(
      "Sonic landing on plat_narrow must NOT force airborne Tails or Knuckles to land",
      sawSonicLandedWhileOthersAirborne,
    )
  }

  @Test
  fun aerialAbilitiesWithTerrain_knucklesGlideLandingResetsAbilityWhileTailsContinuesHovering() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("ground_base", CollidableSurfaceKind.GROUND, 0f, 3000f, 192f),
        // Mid-air platform that Knuckles glides down onto while Tails hovers above it.
        TerrainSurface("plat_landing", CollidableSurfaceKind.PLATFORM_TOP, 200f, 1500f, 340f, oneWay = true),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60HzConfig,
      initialStartX = 320f,
    ).start().state

    // Long jump, climb above 340f, then double-tap to activate Sonic Air Burst, Tails Flight/Hover, Knuckles Glide.
    sim = triggerLongJump(sim, startMs = 0L)
    repeat(14) {
      sim = sim.advance(fixed60HzConfig.fixedStepSeconds).state
    }
    val nowMs = sim.squad.gestureClockNanos / 1_000_000L
    sim = triggerDoubleTap(sim, startMs = nowMs + 10L)

    assertTrue(sim.memberAt(0).abilityState.isActive)
    assertTrue(sim.memberAt(1).abilityState.isActive)
    assertTrue(sim.memberAt(2).abilityState.isActive)

    // Step forward until Knuckles glides down onto plat_landing while Tails is still actively hovering higher up!
    var sawKnucklesLandWhileTailsStillFlying = false
    repeat(50) {
      val tick = sim.advance(fixed60HzConfig.fixedStepSeconds)
      sim = tick.state
      val tails = sim.memberAt(1)
      val knuckles = sim.memberAt(2)
      val knucklesReport = tick.memberReports[2]
      if ("plat_landing" in knucklesReport.landedSurfaceIds &&
        AerialAbilityTerminationReason.LANDED in knucklesReport.abilityTerminations &&
        tails.abilityState.isActive &&
        tails.verticalPhysics.isAirborne
      ) {
        sawKnucklesLandWhileTailsStillFlying = true
        assertEquals(AerialAbilityLifecycleState.READY, knuckles.abilityState.lifecycleState)
      }
    }

    assertTrue(
      "Knuckles landing from Glide on plat_landing must reset Knuckles cleanly without cancelling Tails' active Flight",
      sawKnucklesLandWhileTailsStillFlying,
    )
  }

  // ---------------------------------------------------------------------------
  // 5. Fixed-Timestep Determinism, Multi-Step Consistency & Lifecycle Regression
  // ---------------------------------------------------------------------------

  @Test
  fun multiStepFrameDelta_matchesSingleFixedStepExecutionBitForBit_andPreservesAutoScroll() {
    val level = loadFrontierCoastLevel()

    fun runWithStepChunk(stepsPerAdvance: Int): TerrainSquadSimulationState {
      var s = TerrainSquadSimulationState.forLevelDefinition(
        level = level,
        viewport = sampleViewport,
        clockConfig = fixed60HzConfig,
        initialStartX = 2150f,
      ).start().state

      s = triggerLongJump(s, startMs = 0L)
      val totalSteps = 36
      val iterations = totalSteps / stepsPerAdvance
      repeat(iterations) {
        s = s.advance(fixed60HzConfig.fixedStepSeconds * stepsPerAdvance).state
      }
      return s
    }

    val singleStepped = runWithStepChunk(stepsPerAdvance = 1)
    val threeStepChunked = runWithStepChunk(stepsPerAdvance = 3)

    assertEquals(
      singleStepped.foundation.progression.positionX,
      threeStepChunked.foundation.progression.positionX,
      0f,
    )
    assertEquals(singleStepped.foundation.clock.totalStepsExecuted, threeStepChunked.foundation.clock.totalStepsExecuted)
    assertEquals(singleStepped.supportingSurfaceIds, threeStepChunked.supportingSurfaceIds)
    assertEquals(singleStepped.squad.members, threeStepChunked.squad.members)
  }

  @Test
  fun lifecyclePauseResumeStopRestart_preserveTerrainSurfaceTrackingAndDeterminism() {
    val level = loadFrontierCoastLevel()
    var sim = TerrainSquadSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60HzConfig,
      initialStartX = 2180f,
    ).start().state

    // Advance until Sonic steps off seg_opening_beach while Tails & Knuckles remain grounded.
    repeat(5) {
      sim = sim.advance(fixed60HzConfig.fixedStepSeconds).state
    }
    assertNull(sim.supportingSurfaceIds[0])
    assertEquals("seg_opening_beach", sim.supportingSurfaceIds[1])

    val paused = sim.pause().state
    assertEquals(SimulationLifecycleState.PAUSED, paused.foundation.lifecycle)

    val pausedTick = paused.advance(0.75)
    assertTrue(pausedTick.foundationTick.ignoredBecauseNotRunning)
    assertEquals(paused.squad.members, pausedTick.state.squad.members)
    assertEquals(paused.supportingSurfaceIds, pausedTick.state.supportingSurfaceIds)

    val resumed = pausedTick.state.resume().state
    assertEquals(0L, resumed.foundation.clock.accumulatorNanos)
    val postResume = resumed.advance(fixed60HzConfig.fixedStepSeconds)
    assertEquals(1, postResume.foundationTick.stepsExecuted)

    val stopped = postResume.state.stop().state
    val stoppedTick = stopped.advance(0.50)
    assertTrue(stoppedTick.foundationTick.ignoredBecauseNotRunning)

    val restarted = stoppedTick.state.restart().state
    assertEquals(SimulationLifecycleState.RUNNING, restarted.foundation.lifecycle)
    assertEquals(2180f, restarted.foundation.progression.positionX, 0.001f)
    for (slot in 0..2) {
      assertTrue(restarted.memberAt(slot).verticalPhysics.isGrounded)
      assertEquals("seg_opening_beach", restarted.supportingSurfaceIds[slot])
      assertEquals(192f, restarted.memberAt(slot).verticalPhysics.positionY, 0.001f)
    }
  }
}
