package com.example

import com.example.data.level.LevelConversionResult
import com.example.data.level.LevelDtoMapper
import com.example.data.level.LevelJsonParseResult
import com.example.data.level.LevelJsonParser
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelDimensions
import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.CheckpointDefinition
import com.example.domain.simulation.CollectibleCollectionPolicy
import com.example.domain.simulation.CollectibleDefinition
import com.example.domain.simulation.CollidableSurfaceKind
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.FormationRejoinStatus
import com.example.domain.simulation.HazardConsequence
import com.example.domain.simulation.HazardConsequenceHandler
import com.example.domain.simulation.HazardDefinition
import com.example.domain.simulation.LaunchDeviceDefinition
import com.example.domain.simulation.LaunchDeviceKind
import com.example.domain.simulation.LinearSlopeSurfaceResolver
import com.example.domain.simulation.PitRecoveryPolicy
import com.example.domain.simulation.SolidVerticalWall
import com.example.domain.simulation.SpeedBoosterDefinition
import com.example.domain.simulation.SquadFormationConfig
import com.example.domain.simulation.TerrainCollisionWorld
import com.example.domain.simulation.TerrainSquadSimulationState
import com.example.domain.simulation.TerrainSurface
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.simulation.WorldBoundaryConfig
import com.example.domain.simulation.WorldInteractiveObjectCatalog
import com.example.domain.simulation.WorldPoint
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic pure-JVM unit tests for Phase 3D:
 * - Ascending & descending slopes, surface orientation, flat-to-slope / slope-to-flat transitions,
 *   jumping/landing/aerial abilities on slopes
 * - Springs, directional launchers, and dash rings (independent per squad member + cooldowns)
 * - Ground speed boosters (bounded forward speed, anti-repeat trigger while inside, never backward)
 * - Independent squad hazard collisions, custom consequence policy, invulnerability repeat-hit protection
 * - Exactly-once collectibles (SQUAD_SHARED and INDIVIDUAL policies + Frontier Coast expansion)
 * - Checkpoints, bottom-pit detection, deterministic squad recovery preserving permanent progress
 * - Solid vertical side-wall collision & fixed-timestep determinism
 */
class Phase3DWorldInteractionsTest {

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

  private val fixed60Hz = FixedTimestepConfig(
    fixedStepNanos = 16_666_667L,
    maxFrameDeltaNanos = 250_000_000L,
    maxCatchUpStepsPerAdvance = 5,
  )

  private fun loadFrontierCoastLevel(): LevelDefinition {
    val candidateA = File("src/main/assets/levels/z1_a1_frontier_coast.json")
    val candidateB = File("app/src/main/assets/levels/z1_a1_frontier_coast.json")
    val file = if (candidateA.exists()) candidateA else candidateB
    val parsed = LevelJsonParser().parse(file.readText()) as LevelJsonParseResult.Success
    return (LevelDtoMapper().toDomain(parsed.dto) as LevelConversionResult.Success).level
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
  // 1. Sloped Terrain (Ascent, Descent, Transitions, Jump & Aerial Abilities)
  // ---------------------------------------------------------------------------

  @Test
  fun ascendingSlope_frontierCoast_transitionsFlatToSlopeToFlatWithAccurateElevationAndNormals() {
    val level = loadFrontierCoastLevel()
    // Start just before seg_coastal_rise (4600..5400, y: 192..320 -> joins seg_suspension_bridge at 5400, y: 320).
    var sim = TerrainSquadSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60Hz,
      initialStartX = 4560f,
    ).start().state

    assertEquals("seg_mid_boardwalk", sim.supportingSurfaceIds[0])
    var sawSlopeAscent = false
    var maxSlopeY = 192f
    var prevSonicY = 192f

    // Advance 150 steps (~2.5s -> +1050 units: 4560 -> 5610, crossing entire 800u slope onto bridge).
    repeat(150) {
      val tick = sim.advance(fixed60Hz.fixedStepSeconds)
      sim = tick.state
      val sonic = sim.memberAt(0)
      val report = tick.memberReports[0]

      assertTrue("Sonic must stay grounded across flat->slope->flat", sonic.verticalPhysics.isGrounded)
      assertTrue("No spurious stepped-off events across continuous slope transitions", report.steppedOffSurfaceIds.isEmpty())
      assertTrue("Ascending slope elevation must be non-decreasing", sonic.verticalPhysics.positionY >= prevSonicY - 0.01f)
      prevSonicY = sonic.verticalPhysics.positionY

      val sample = report.slopeSample
      if (sample != null) {
        sawSlopeAscent = true
        assertEquals("seg_coastal_rise", sample.surfaceId)
        assertTrue("Ascending slope angle must be > 0", sample.angleRadians > 0f)
        assertTrue("Ascending slope normal must tilt slightly backward (-X) and upward (+Y)", sample.normalX < 0f && sample.normalY > 0f)
        assertEquals(1.0, hypot(sample.normalX.toDouble(), sample.normalY.toDouble()), 0.001)
        maxSlopeY = maxOf(maxSlopeY, sample.surfaceY)
      }
    }

    assertTrue("Sonic must traverse seg_coastal_rise", sawSlopeAscent)
    assertTrue("Slope elevation must rise smoothly near 320f", maxSlopeY > 315f)
    for (slot in 0..2) {
      assertEquals("All 3 squad members must reach seg_suspension_bridge cleanly", "seg_suspension_bridge", sim.supportingSurfaceIds[slot])
      assertEquals(320f, sim.memberAt(slot).verticalPhysics.positionY, 0.01f)
    }
  }

  @Test
  fun descendingSlope_transitionsSmoothlyFromUpperFlatToLowerFlatWithoutDetaching() {
    val downSlope = TerrainSegmentDefinition(
      id = "slope_down",
      kind = TerrainSegmentKind.SLOPE,
      startX = 300f,
      endX = 700f,
      startY = 320f,
      endY = 192f,
    )
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("flat_top", CollidableSurfaceKind.GROUND, 0f, 300f, 320f),
        TerrainSurface("flat_bottom", CollidableSurfaceKind.GROUND, 700f, 1500f, 192f),
      ),
      slopeSegments = listOf(downSlope),
      slopeResolver = LinearSlopeSurfaceResolver(),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions.copy(baselineGroundY = 320f),
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60Hz,
      initialStartX = 270f,
    ).start().state

    var sawDescendingNormal = false
    var prevY = 320f

    repeat(90) {
      val tick = sim.advance(fixed60Hz.fixedStepSeconds)
      sim = tick.state
      val sonic = sim.memberAt(0)
      val report = tick.memberReports[0]

      assertTrue("Sonic must remain grounded down descending slope", sonic.verticalPhysics.isGrounded)
      assertTrue("Elevation must decrease monotonically down slope", sonic.verticalPhysics.positionY <= prevY + 0.01f)
      prevY = sonic.verticalPhysics.positionY

      report.slopeSample?.let { s ->
        sawDescendingNormal = true
        assertTrue("Descending slope angle must be < 0", s.angleRadians < 0f)
        assertTrue("Descending slope normal tilts forward (+X) and upward (+Y)", s.normalX > 0f && s.normalY > 0f)
      }
    }

    assertTrue("Must have traversed descending slope", sawDescendingNormal)
    assertEquals("flat_bottom", sim.supportingSurfaceIds[0])
    assertEquals(192f, sim.memberAt(0).verticalPhysics.positionY, 0.01f)
  }

  @Test
  fun jumpingAndAerialAbilitiesOnSlope_launchCleanlyAndLandBackOnSlopeWithoutTunneling() {
    val longSlope = TerrainSegmentDefinition(
      id = "slope_rise_long",
      kind = TerrainSegmentKind.SLOPE,
      startX = 100f,
      endX = 2500f,
      startY = 192f,
      endY = 672f,
    )
    val world = TerrainCollisionWorld(
      surfaces = listOf(TerrainSurface("flat_start", CollidableSurfaceKind.GROUND, 0f, 100f, 192f)),
      slopeSegments = listOf(longSlope),
      slopeResolver = LinearSlopeSurfaceResolver(),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60Hz,
      initialStartX = 260f,
    ).start().state

    // Establish grounded contact on slope.
    val slopeYAt260 = LinearSlopeSurfaceResolver().sampleSlopeAt(longSlope, 260f)!!.surfaceY
    sim = sim.copy(
      squad = sim.squad.copy(
        members = sim.squad.members.mapIndexed { idx, m ->
          val x = 260f + m.currentFormationOffsetX
          val y = LinearSlopeSurfaceResolver().sampleSlopeAt(longSlope, x)!!.surfaceY
          m.copy(verticalPhysics = m.verticalPhysics.copy(positionY = y, movementState = CharacterMovementState.GROUNDED))
        },
      ),
      supportingSurfaceIds = listOf("slope_rise_long", "slope_rise_long", "slope_rise_long"),
    )
    assertEquals(slopeYAt260, sim.memberAt(0).verticalPhysics.positionY, 0.01f)

    // Jump off slope, double-tap mid-air for aerial abilities, and land back cleanly on the slope.
    sim = triggerLongJump(sim, startMs = 0L)
    assertTrue("Sonic must launch airborne off slope", sim.memberAt(0).verticalPhysics.isAscending)

    repeat(10) { sim = sim.advance(fixed60Hz.fixedStepSeconds).state }
    val nowMs = sim.squad.gestureClockNanos / 1_000_000L
    sim = triggerDoubleTap(sim, startMs = nowMs + 10L)
    assertTrue("All 3 aerial abilities must activate over slope", sim.squad.members.all { it.abilityState.isActive })

    var sonicRelandedOnSlope = false
    repeat(120) {
      val tick = sim.advance(fixed60Hz.fixedStepSeconds)
      sim = tick.state
      if ("slope_rise_long" in tick.memberReports[0].landedSurfaceIds) {
        sonicRelandedOnSlope = true
      }
      // Verify Sonic NEVER tunnels beneath the slope surface!
      val sonicX = sim.worldPositionOf(0).x
      val expectedFloor = LinearSlopeSurfaceResolver().sampleSlopeAt(longSlope, sonicX)?.surfaceY
      if (expectedFloor != null) {
        assertTrue(
          "Sonic must never tunnel below slope (y=${sim.memberAt(0).verticalPhysics.positionY}, floor=$expectedFloor)",
          sim.memberAt(0).verticalPhysics.positionY >= expectedFloor - 0.5f,
        )
      }
    }
    assertTrue("Sonic must land back cleanly on slope_rise_long", sonicRelandedOnSlope)
  }

  // ---------------------------------------------------------------------------
  // 2. Springs, Directional Launch Devices & Dash Rings
  // ---------------------------------------------------------------------------

  @Test
  fun springsAndDashRings_launchEachSquadMemberIndependentlyWithCooldownProtection() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(TerrainSurface("flat", CollidableSurfaceKind.GROUND, 0f, 3000f, 192f)),
    )
    val catalog = WorldInteractiveObjectCatalog(
      launchDevices = listOf(
        LaunchDeviceDefinition(
          id = "spring_up_1",
          kind = LaunchDeviceKind.SPRING,
          x = 300f,
          y = 192f,
          launchSpeedUnitsPerSec = 820f,
          directionDegrees = 90f,
          cooldownSeconds = 0.30,
        ),
        LaunchDeviceDefinition(
          id = "dash_ring_1",
          kind = LaunchDeviceKind.DASH_RING,
          x = 600f,
          y = 320f,
          halfWidth = 40f,
          halfHeight = 40f,
          launchSpeedUnitsPerSec = 640f,
          directionDegrees = 15f,
          forwardBurstDurationSeconds = 0.25,
          cooldownSeconds = 0.30,
        ),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = catalog,
      clockConfig = fixed60Hz,
      initialStartX = 240f, // Sonic at 240, Tails at 184, Knuckles at 128
    ).start().state

    val springEvents = mutableListOf<Int>()
    var sawSonicLaunchedWhileTailsGrounded = false

    repeat(30) {
      val tick = sim.advance(fixed60Hz.fixedStepSeconds)
      sim = tick.state
      tick.launchEvents.filter { it.deviceId == "spring_up_1" }.forEach { springEvents.add(it.slotIndex) }
      if (sim.memberAt(0).verticalPhysics.isAirborne && sim.memberAt(1).verticalPhysics.isGrounded) {
        sawSonicLaunchedWhileTailsGrounded = true
      }
    }

    assertTrue("Sonic launching on spring must NOT prematurely launch grounded Tails", sawSonicLaunchedWhileTailsGrounded)
    // Each of the 3 members triggers spring_up_1 strictly once (0, 1, 2) thanks to overlap + cooldown tracking.
    assertEquals(listOf(0, 1, 2), springEvents)

    // Test Dash Ring directly for bounded forward burst & vertical trajectory.
    var dashSim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = catalog,
      clockConfig = fixed60Hz,
      initialStartX = 540f,
    ).start().state

    // Position Sonic airborne heading right through dash_ring_1 at (600, 320).
    dashSim = dashSim.copy(
      squad = dashSim.squad.copy(
        members = dashSim.squad.members.mapIndexed { idx, m ->
          if (idx == 0) {
            m.copy(verticalPhysics = m.verticalPhysics.copy(positionY = 330f, velocityY = 0f, movementState = CharacterMovementState.JUMP_DESCENDING))
          } else {
            m
          }
        },
      ),
      supportingSurfaceIds = listOf(null, "flat", "flat"),
    )

    var dashTriggered = false
    repeat(15) {
      val tick = dashSim.advance(fixed60Hz.fixedStepSeconds)
      dashSim = tick.state
      if (tick.launchEvents.any { it.deviceId == "dash_ring_1" && it.slotIndex == 0 }) {
        dashTriggered = true
      }
    }

    assertTrue("Sonic must trigger dash_ring_1", dashTriggered)
    assertTrue("Dash ring must apply bounded positive forward formation offset surge", dashSim.memberAt(0).horizontalFormationError > 20f)
    assertTrue("Tails (on lower ground) must NOT trigger elevated dash_ring_1", dashSim.memberAt(1).verticalPhysics.isGrounded)
  }

  // ---------------------------------------------------------------------------
  // 3. Speed Boosters (Bounded Forward Speed, Anti-Repeat, Forward-Only)
  // ---------------------------------------------------------------------------

  @Test
  fun speedBooster_appliesTemporaryBoundedForwardBoost_preventsRepeatTriggerInside_andExpiresCleanly() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(TerrainSurface("flat", CollidableSurfaceKind.GROUND, 0f, 5000f, 192f)),
    )
    val booster = SpeedBoosterDefinition(
      id = "booster_1",
      x = 260f,
      y = 192f,
      halfWidth = 48f,
      speedMultiplier = 1.50f,
      durationSeconds = 0.50,
      cooldownSeconds = 0.35,
      requireGrounded = true,
    )

    var boostedSim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = WorldInteractiveObjectCatalog(speedBoosters = listOf(booster)),
      clockConfig = fixed60Hz,
      initialStartX = 180f,
    ).start().state

    var baselineSim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = WorldInteractiveObjectCatalog(),
      clockConfig = fixed60Hz,
      initialStartX = 180f,
    ).start().state

    var slot0Triggers = 0
    var prevX = boostedSim.foundation.progression.positionX

    // Run 70 steps (~1.17s): passes through booster and completes full 0.50s boost duration.
    repeat(70) {
      val tick = boostedSim.advance(fixed60Hz.fixedStepSeconds)
      boostedSim = tick.state
      baselineSim = baselineSim.advance(fixed60Hz.fixedStepSeconds).state

      assertTrue("Progression must remain strictly forward-only", boostedSim.foundation.progression.positionX >= prevX)
      prevX = boostedSim.foundation.progression.positionX
      slot0Triggers += tick.boosterEvents.count { it.slotIndex == 0 }
    }

    assertEquals("Slot 0 must trigger booster_1 exactly once while crossing its trigger volume", 1, slot0Triggers)
    assertFalse("Temporary speed boost must expire cleanly after duration", boostedSim.interactionState.isSpeedBoostActive)
    assertEquals(1.0f, boostedSim.interactionState.activeSpeedBoostMultiplier, 0.001f)
    assertTrue(
      "Boosted progression (${boostedSim.foundation.progression.positionX}) must strictly exceed unboosted (${baselineSim.foundation.progression.positionX})",
      boostedSim.foundation.progression.positionX > baselineSim.foundation.progression.positionX + 80f,
    )
  }

  // ---------------------------------------------------------------------------
  // 4. Hazards (Independent Per-Character Hits, Custom Policy, Invulnerability)
  // ---------------------------------------------------------------------------

  @Test
  fun hazardCollisions_areIndependentPerSquadMember_andHonorInvulnerabilityRepeatProtection() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(TerrainSurface("flat", CollidableSurfaceKind.GROUND, 0f, 3000f, 192f)),
    )
    val catalog = WorldInteractiveObjectCatalog(
      hazards = listOf(
        // Two closely spaced spike beds: second falls inside invulnerability window of first.
        HazardDefinition(
          id = "spikes_a",
          hazardKind = "static_spikes",
          x = 300f,
          y = 192f,
          damage = 1,
          knockbackVelocityY = 260f,
          invulnerabilityDurationSeconds = 1.0,
        ),
        HazardDefinition(
          id = "spikes_b",
          hazardKind = "static_spikes",
          x = 380f,
          y = 192f,
          damage = 2,
          knockbackVelocityY = 260f,
          invulnerabilityDurationSeconds = 1.0,
        ),
      ),
    )

    val customHandler = object : HazardConsequenceHandler {
      override fun resolveHit(
        hazard: HazardDefinition,
        slotIndex: Int,
        characterId: String,
        worldPosition: WorldPoint,
      ): HazardConsequence = HazardConsequence(
        damageApplied = hazard.damage * 10,
        upwardKnockbackVelocityY = hazard.knockbackVelocityY,
        invulnerabilityDurationSeconds = hazard.invulnerabilityDurationSeconds,
        consequenceTag = "custom_${hazard.id}",
      )
    }

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = catalog,
      hazardConsequenceHandler = customHandler,
      clockConfig = fixed60Hz,
      initialStartX = 240f, // Sonic at 240, Tails at 184, Knuckles at 128
    ).start().state

    // Step 10 frames (~70 units -> Sonic hits spikes_a around x=300; Tails at 254 & Knuckles at 198 have NOT reached spikes_a).
    repeat(10) {
      sim = sim.advance(fixed60Hz.fixedStepSeconds).state
    }

    assertEquals("Sonic must take exactly 1 hit from spikes_a", 1, sim.interactionState.hazardHitCountBySlot[0])
    assertEquals("Custom consequence handler damage (10) must be applied", 10, sim.interactionState.hazardDamageTakenBySlot[0])
    assertTrue("Sonic must gain temporary invulnerability", sim.interactionState.isInvulnerable(0))

    // Tails & Knuckles must be completely unaffected by Sonic's hazard collision!
    assertEquals(0, sim.interactionState.hazardHitCountBySlot[1])
    assertEquals(0, sim.interactionState.hazardDamageTakenBySlot[1])
    assertFalse(sim.interactionState.isInvulnerable(1))
    assertEquals(0, sim.interactionState.hazardHitCountBySlot[2])
    assertEquals(0, sim.interactionState.hazardDamageTakenBySlot[2])

    // Continue 20 more frames so Sonic crosses spikes_b while STILL invulnerable -> zero repeat hit!
    repeat(20) {
      sim = sim.advance(fixed60Hz.fixedStepSeconds).state
    }
    assertEquals("Invulnerability must block repeat hit on spikes_b for Sonic", 1, sim.interactionState.hazardHitCountBySlot[0])
    assertEquals(10, sim.interactionState.hazardDamageTakenBySlot[0])
  }

  // ---------------------------------------------------------------------------
  // 5. Collectibles (Exactly-Once Under SQUAD_SHARED & INDIVIDUAL Policies)
  // ---------------------------------------------------------------------------

  @Test
  fun collectibles_enforceExactlyOnceUnderBothSquadSharedAndIndividualPolicies() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(TerrainSurface("flat", CollidableSurfaceKind.GROUND, 0f, 3000f, 192f)),
    )
    val catalog = WorldInteractiveObjectCatalog(
      collectibles = listOf(
        CollectibleDefinition(
          id = "ring_shared_1",
          itemKind = "gold_ring",
          value = 1,
          x = 260f,
          y = 216f,
          policy = CollectibleCollectionPolicy.SQUAD_SHARED,
        ),
        CollectibleDefinition(
          id = "shard_individual_1",
          itemKind = "chaos_shard",
          value = 5,
          x = 340f,
          y = 216f,
          policy = CollectibleCollectionPolicy.INDIVIDUAL,
        ),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = catalog,
      clockConfig = fixed60Hz,
      initialStartX = 200f,
    ).start().state

    var sharedClaims = 0
    var individualClaims = 0

    // Run 60 steps (~420u forward) so ALL 3 squad members pass directly through both collectibles.
    repeat(60) {
      val tick = sim.advance(fixed60Hz.fixedStepSeconds)
      sim = tick.state
      sharedClaims += tick.collectibleEvents.count { it.collectibleId == "ring_shared_1" }
      individualClaims += tick.collectibleEvents.count { it.collectibleId == "shard_individual_1" }
    }

    assertEquals("SQUAD_SHARED collectible must be claimed strictly once across all 3 members", 1, sharedClaims)
    assertEquals("INDIVIDUAL collectible must be claimed strictly once per member (3 total)", 3, individualClaims)
    assertEquals(1, sim.interactionState.rewardTotalsByItemKind["gold_ring"])
    assertEquals(15, sim.interactionState.rewardTotalsByItemKind["chaos_shard"])
    assertEquals(4, sim.interactionState.totalCollectiblesClaimed)
  }

  // ---------------------------------------------------------------------------
  // 6. Checkpoints, Pit Detection & Recovery Preserving Permanent Progression
  // ---------------------------------------------------------------------------

  @Test
  fun checkpointActivationAndPitRecovery_restoreSquadCleanlyWhilePreservingPermanentCollectibles() {
    val world = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface("seg_before_pit", CollidableSurfaceKind.GROUND, 0f, 600f, 192f),
        TerrainSurface("seg_after_pit", CollidableSurfaceKind.GROUND, 900f, 2000f, 192f),
      ),
    )
    val catalog = WorldInteractiveObjectCatalog(
      collectibles = listOf(
        CollectibleDefinition("ring_perm_1", "gold_ring", 1, x = 320f, y = 216f),
        CollectibleDefinition("ring_perm_2", "gold_ring", 1, x = 380f, y = 216f),
      ),
      checkpoints = listOf(
        CheckpointDefinition(
          id = "cp_1",
          orderIndex = 1,
          x = 450f,
          y = 192f,
          respawnOffsetX = -30f,
          respawnOffsetY = 0f,
        ),
      ),
    )

    var sim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      objectCatalog = catalog,
      boundaryConfig = WorldBoundaryConfig(
        pitFloorY = -40f,
        pitRecoveryPolicy = PitRecoveryPolicy.ON_ANY_MEMBER_PIT_FALL,
      ),
      clockConfig = fixed60Hz,
      initialStartX = 260f,
    ).start().state

    var checkpointActivated = false
    var pitDetected = false
    var recovered = false

    // Run 120 steps (~840u): collects both rings, activates cp_1, walks into pit past x=600, falls below -40, recovers!
    repeat(120) {
      val tick = sim.advance(fixed60Hz.fixedStepSeconds)
      sim = tick.state
      if (tick.checkpointEvents.any { it.snapshot.checkpointId == "cp_1" }) {
        checkpointActivated = true
      }
      if (tick.pitFallEvents.isNotEmpty()) {
        pitDetected = true
      }
      val rec = tick.recoveryEvent
      if (rec != null) {
        recovered = true
        assertEquals("cp_1", rec.checkpointId)
        assertEquals(420f, rec.restoredProgressionX, 0.01f)
        assertEquals(192f, rec.restoredY, 0.01f)
      }
    }

    assertTrue("Checkpoint cp_1 must activate", checkpointActivated)
    assertTrue("Pit fall below pitFloorY must be detected", pitDetected)
    assertTrue("Squad recovery must execute deterministically", recovered)

    // Permanent progression (collected rings & active checkpoint) MUST survive recovery!
    assertEquals(2, sim.interactionState.rewardTotalsByItemKind["gold_ring"])
    assertEquals("cp_1", sim.interactionState.activeCheckpoint?.checkpointId)
    assertTrue("Recovery counter must increment", sim.interactionState.recoveryCount >= 1)
    assertTrue("All 3 squad members must be restored in formation", sim.squad.members.all { it.rejoinStatus == FormationRejoinStatus.IN_FORMATION })
  }

  // ---------------------------------------------------------------------------
  // 7. Solid Vertical Side-Wall Collision & Fixed-Timestep Determinism
  // ---------------------------------------------------------------------------

  @Test
  fun solidVerticalWall_blocksGroundedCharacterAtWallFace_whileJumpingAboveWallClearsIt() {
    val wall = SolidVerticalWall(
      id = "wall_block_1",
      x = 300f,
      minY = 192f,
      maxY = 260f,
      halfThicknessUnits = 8f, // frontFaceX = 292
    )
    val world = TerrainCollisionWorld(
      surfaces = listOf(TerrainSurface("flat", CollidableSurfaceKind.GROUND, 0f, 1500f, 192f)),
      solidWalls = listOf(wall),
    )

    // Case A: Grounded Sonic approaches wall_block_1 -> blocked at frontFaceX = 292.
    var groundedSim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60Hz,
      initialStartX = 270f,
    ).start().state

    var wallHit = false
    repeat(6) {
      val tick = groundedSim.advance(fixed60Hz.fixedStepSeconds)
      groundedSim = tick.state
      if (tick.wallCollisions.any { it.wallId == "wall_block_1" && it.slotIndex == 0 }) {
        wallHit = true
        assertEquals(wall.frontFaceX, groundedSim.worldPositionOf(0).x, 0.01f)
      }
    }
    assertTrue("Grounded Sonic must collide with solid vertical wall", wallHit)

    // Case B: Jumping cleanly above wall.maxY (260) clears the wall with ZERO wall collisions.
    var jumpingSim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = sampleDimensions,
      viewport = sampleViewport,
      terrainWorld = world,
      clockConfig = fixed60Hz,
      initialStartX = 180f,
    ).start().state
    jumpingSim = triggerLongJump(jumpingSim, startMs = 0L)

    var jumpingWallHits = 0
    repeat(30) {
      val tick = jumpingSim.advance(fixed60Hz.fixedStepSeconds)
      jumpingSim = tick.state
      jumpingWallHits += tick.wallCollisions.count { it.slotIndex == 0 }
    }
    assertEquals("Jumping high over wall_block_1 must incur zero wall collisions", 0, jumpingWallHits)
    assertTrue("Sonic must pass cleanly beyond wall x = 300", jumpingSim.worldPositionOf(0).x > 320f)
  }

  @Test
  fun frontierCoastFullInteractions_areBitForBitDeterministicAcrossMultiStepAndSingleStepRuns() {
    val level = loadFrontierCoastLevel()

    fun executeRun(stepsPerAdvance: Int): TerrainSquadSimulationState {
      var s = TerrainSquadSimulationState.forLevelDefinition(
        level = level,
        viewport = sampleViewport,
        clockConfig = fixed60Hz,
        initialStartX = 4300f, // Approaches obj_booster_boardwalk (4380) -> seg_coastal_rise (4600..5400) -> obj_checkpoint_mid (5460)
      ).start().state

      val totalSteps = 180
      repeat(totalSteps / stepsPerAdvance) {
        s = s.advance(fixed60Hz.fixedStepSeconds * stepsPerAdvance).state
      }
      return s
    }

    val single = executeRun(stepsPerAdvance = 1)
    val chunked = executeRun(stepsPerAdvance = 3)

    assertEquals(single.foundation.progression.positionX, chunked.foundation.progression.positionX, 0f)
    assertEquals(single.squad.members, chunked.squad.members)
    assertEquals(single.supportingSurfaceIds, chunked.supportingSurfaceIds)
    assertEquals(single.interactionState, chunked.interactionState)
    assertEquals("obj_checkpoint_mid", single.interactionState.activeCheckpoint?.checkpointId)
  }
}
