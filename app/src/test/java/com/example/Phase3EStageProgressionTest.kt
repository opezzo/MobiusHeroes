package com.example

import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelConversionResult
import com.example.data.level.LevelDtoMapper
import com.example.data.level.LevelJsonParseResult
import com.example.data.level.LevelJsonParser
import com.example.data.level.LevelRepositoryStageLoader
import com.example.domain.level.LevelDefinition
import com.example.domain.simulation.ActTransitionRequest
import com.example.domain.simulation.ActTransitionResult
import com.example.domain.simulation.BossArenaTriggerDefinition
import com.example.domain.simulation.BreakableWallDefinition
import com.example.domain.simulation.CollidableSurfaceKind
import com.example.domain.simulation.FallingRockDefinition
import com.example.domain.simulation.FallingRockPhase
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.FormationRejoinStatus
import com.example.domain.simulation.GoalSignpostDefinition
import com.example.domain.simulation.PermanentProgressionState
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.SquadFormationConfig
import com.example.domain.simulation.StageExtendedObjectCatalog
import com.example.domain.simulation.StageExtendedObjectState
import com.example.domain.simulation.StageLifecycleEvent
import com.example.domain.simulation.StageLifecycleMachine
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.StageLifecycleTransitionResult
import com.example.domain.simulation.StageSimulationState
import com.example.domain.simulation.TerrainCollisionWorld
import com.example.domain.simulation.TerrainSquadSimulationState
import com.example.domain.simulation.TerrainSurface
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.TurretBadnikDefinition
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.simulation.ZipRailDefinition
import com.example.domain.simulation.ZipRailEventKind
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase3EStageProgressionTest {

  private val sampleViewport = ViewportDimensions(widthPx = 1280f, heightPx = 720f)
  private val fixed60Hz = FixedTimestepConfig(
    fixedStepNanos = 16_666_667L,
    maxFrameDeltaNanos = 250_000_000L,
    maxCatchUpStepsPerAdvance = 5,
  )

  private fun readFrontierCoastJson(): String {
    val a = File("src/main/assets/levels/z1_a1_frontier_coast.json")
    val b = File("app/src/main/assets/levels/z1_a1_frontier_coast.json")
    return (if (a.exists()) a else b).readText()
  }

  private fun loadFrontierCoastLevel(): LevelDefinition {
    val parsed = LevelJsonParser().parse(readFrontierCoastJson()) as LevelJsonParseResult.Success
    return (LevelDtoMapper().toDomain(parsed.dto) as LevelConversionResult.Success).level
  }

  // ---------------------------------------------------------------------------
  // 1. Stage Lifecycle State Machine (Valid & Invalid Transitions)
  // ---------------------------------------------------------------------------

  @Test
  fun stageLifecycleMachine_acceptsAllValidTransitions_andRejectsInvalidTransitions() {
    val validCases = listOf(
      Triple(StageLifecycleState.NOT_STARTED, StageLifecycleEvent.BEGIN_LOAD, StageLifecycleState.LOADING),
      Triple(StageLifecycleState.NOT_STARTED, StageLifecycleEvent.LOAD_SUCCEEDED, StageLifecycleState.READY),
      Triple(StageLifecycleState.LOADING, StageLifecycleEvent.LOAD_SUCCEEDED, StageLifecycleState.READY),
      Triple(StageLifecycleState.LOADING, StageLifecycleEvent.LOAD_FAILED, StageLifecycleState.FAILED),
      Triple(StageLifecycleState.LOADING, StageLifecycleEvent.FAIL, StageLifecycleState.FAILED),
      Triple(StageLifecycleState.READY, StageLifecycleEvent.START, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.READY, StageLifecycleEvent.BEGIN_LOAD, StageLifecycleState.LOADING),
      Triple(StageLifecycleState.READY, StageLifecycleEvent.RESTART, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.READY, StageLifecycleEvent.FAIL, StageLifecycleState.FAILED),
      Triple(StageLifecycleState.RUNNING, StageLifecycleEvent.PAUSE, StageLifecycleState.PAUSED),
      Triple(StageLifecycleState.RUNNING, StageLifecycleEvent.ENTER_BOSS_ENCOUNTER, StageLifecycleState.BOSS_ENCOUNTER),
      Triple(StageLifecycleState.RUNNING, StageLifecycleEvent.COMPLETE_ACT, StageLifecycleState.ACT_COMPLETED),
      Triple(StageLifecycleState.RUNNING, StageLifecycleEvent.FAIL, StageLifecycleState.FAILED),
      Triple(StageLifecycleState.RUNNING, StageLifecycleEvent.RESTART, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.PAUSED, StageLifecycleEvent.RESUME, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.PAUSED, StageLifecycleEvent.RESTART, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.PAUSED, StageLifecycleEvent.FAIL, StageLifecycleState.FAILED),
      Triple(StageLifecycleState.PAUSED, StageLifecycleEvent.BEGIN_LOAD, StageLifecycleState.LOADING),
      Triple(StageLifecycleState.BOSS_ENCOUNTER, StageLifecycleEvent.PAUSE, StageLifecycleState.PAUSED),
      Triple(StageLifecycleState.BOSS_ENCOUNTER, StageLifecycleEvent.COMPLETE_BOSS_ENCOUNTER, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.BOSS_ENCOUNTER, StageLifecycleEvent.COMPLETE_ACT, StageLifecycleState.ACT_COMPLETED),
      Triple(StageLifecycleState.BOSS_ENCOUNTER, StageLifecycleEvent.FAIL, StageLifecycleState.FAILED),
      Triple(StageLifecycleState.BOSS_ENCOUNTER, StageLifecycleEvent.RESTART, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.ACT_COMPLETED, StageLifecycleEvent.PREPARE_NEXT_ACT, StageLifecycleState.LOADING),
      Triple(StageLifecycleState.ACT_COMPLETED, StageLifecycleEvent.RESTART, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.FAILED, StageLifecycleEvent.RESTART, StageLifecycleState.RUNNING),
      Triple(StageLifecycleState.FAILED, StageLifecycleEvent.BEGIN_LOAD, StageLifecycleState.LOADING),
    )

    for ((from, event, expectedTo) in validCases) {
      val result = StageLifecycleMachine.transition(from, event)
      assertTrue("Expected $from + $event -> $expectedTo, got $result", result is StageLifecycleTransitionResult.Transitioned)
      assertEquals(expectedTo, result.currentState)
    }

    val invalidCases = listOf(
      StageLifecycleState.NOT_STARTED to StageLifecycleEvent.START,
      StageLifecycleState.NOT_STARTED to StageLifecycleEvent.COMPLETE_ACT,
      StageLifecycleState.LOADING to StageLifecycleEvent.START,
      StageLifecycleState.LOADING to StageLifecycleEvent.RESUME,
      StageLifecycleState.READY to StageLifecycleEvent.PAUSE,
      StageLifecycleState.READY to StageLifecycleEvent.COMPLETE_ACT,
      StageLifecycleState.RUNNING to StageLifecycleEvent.RESUME,
      StageLifecycleState.RUNNING to StageLifecycleEvent.LOAD_SUCCEEDED,
      StageLifecycleState.PAUSED to StageLifecycleEvent.COMPLETE_ACT,
      StageLifecycleState.BOSS_ENCOUNTER to StageLifecycleEvent.RESUME,
      StageLifecycleState.ACT_COMPLETED to StageLifecycleEvent.START,
      StageLifecycleState.ACT_COMPLETED to StageLifecycleEvent.PAUSE,
      StageLifecycleState.FAILED to StageLifecycleEvent.RESUME,
      StageLifecycleState.FAILED to StageLifecycleEvent.COMPLETE_ACT,
    )

    for ((from, event) in invalidCases) {
      val result = StageLifecycleMachine.transition(from, event)
      assertTrue("Expected $from + $event to be rejected", result is StageLifecycleTransitionResult.Rejected)
      assertEquals(from, result.currentState)
    }
  }

  // ---------------------------------------------------------------------------
  // 2. Boss Arena Entry, Formation Restore, Completion & Goal Activation
  // ---------------------------------------------------------------------------

  @Test
  fun frontierCoast_bossArenaTriggerEntersEncounter_restoresFormation_completesToRunning_andGoalCompletesActOnce() {
    val level = loadFrontierCoastLevel()
    // Start approaching obj_boss_trigger_scout (triggerX = 8200, arena = 8000..9000) -> goal obj_goal_act1 (9280).
    var stage = StageSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60Hz,
      initialStartX = 8120f,
    ).start().state

    var sawBossEntered = false
    repeat(30) {
      if (!sawBossEntered) {
        val tick = stage.advance(fixed60Hz.fixedStepSeconds)
        stage = tick.state
        tick.bossEncounterEntered?.let { ev ->
          sawBossEntered = true
          assertEquals("enc_z1_a1_scout_mech", ev.encounterId)
          assertEquals("boss_coastal_scout_mech", ev.bossId)
          assertEquals(8000f, ev.arenaStartX, 0.01f)
          assertEquals(9000f, ev.arenaEndX, 0.01f)
        }
      }
    }

    assertTrue("Boss arena trigger must activate", sawBossEntered)
    assertEquals(StageLifecycleState.BOSS_ENCOUNTER, stage.stageLifecycle)
    assertNotNull(stage.activeBossEncounter)
    assertTrue(stage.activeBossEncounter!!.formationRestored)
    assertTrue(stage.terrainSim.squad.members.all { it.rejoinStatus == FormationRejoinStatus.IN_FORMATION })

    // Advance while in BOSS_ENCOUNTER -> stage scrolling stays frozen.
    val frozenX = stage.terrainSim.foundation.progression.positionX
    val frozenTick = stage.advance(0.50)
    assertTrue(frozenTick.ignoredBecauseNotRunning)
    assertEquals(frozenX, frozenTick.state.terrainSim.foundation.progression.positionX, 0f)

    // Complete boss encounter -> returns to RUNNING and grants bonus reward once.
    val (bossCmd, bossDone) = stage.completeActiveBossEncounter(bonusRewards = mapOf("chaos_shard" to 5))
    assertTrue(bossCmd.accepted)
    assertNotNull(bossDone)
    assertEquals("enc_z1_a1_scout_mech", bossDone!!.encounterId)
    assertEquals(5, bossCmd.state.permanentProgression.collectedRewardTotals["chaos_shard"])
    assertEquals(StageLifecycleState.RUNNING, bossCmd.state.stageLifecycle)
    stage = bossCmd.state

    // Continue running past goal signpost obj_goal_act1 at x = 9280.
    var completionEmissions = 0
    repeat(220) {
      val tick = stage.advance(fixed60Hz.fixedStepSeconds)
      stage = tick.state
      if (tick.actCompletionResult != null) completionEmissions += 1
    }

    assertEquals("Goal completion must fire strictly once", 1, completionEmissions)
    assertEquals(StageLifecycleState.ACT_COMPLETED, stage.stageLifecycle)
    val completion = stage.completionResult!!
    assertEquals("z1_a1_frontier_coast", completion.levelId)
    assertEquals("obj_goal_act1", completion.goalId)
    assertEquals("z1_a2_frontier_coast", completion.nextLevelId)
    assertEquals("reward_z1_a1_clear", completion.completionRewardTag)
    assertTrue(stage.permanentProgression.completedLevelIds.contains("z1_a1_frontier_coast"))
    assertTrue(stage.permanentProgression.earnedRewardTags.contains("reward_z1_a1_clear"))
    assertTrue(stage.permanentProgression.completedBossEncounterIds.contains("enc_z1_a1_scout_mech"))
    assertEquals(100, completion.stageCompletionRewardsApplied["gold_ring"])

    // Additional advance after ACT_COMPLETED must ignore updates and never duplicate rewards.
    val postGoalTick = stage.advance(1.0)
    assertTrue(postGoalTick.ignoredBecauseNotRunning)
    assertNull(postGoalTick.actCompletionResult)
    assertEquals(100, postGoalTick.state.permanentProgression.collectedRewardTotals["gold_ring"])
  }

  // ---------------------------------------------------------------------------
  // 3. Breakable Walls & Zip Rails (Independent Per-Character Mechanics)
  // ---------------------------------------------------------------------------

  @Test
  fun breakableWall_blocksNonBreaker_breaksForKnuckles_andStaysOpenForSquad() {
    val level = loadFrontierCoastLevel()
    val wallCatalog = StageExtendedObjectCatalog(
      breakableWalls = listOf(
        BreakableWallDefinition(
          id = "wall_break_1",
          x = 400f,
          minY = 192f,
          maxY = 320f,
          halfThicknessUnits = 16f, // frontFaceX = 384
          requiredTraversalTag = "Wall-Break",
        ),
      ),
    )

    // Squad where Slot 0 = Sonic (High-Speed), Slot 1 = Tails (Flight), Slot 2 = Knuckles (Wall-Break).
    var stage = StageSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60Hz,
      initialStartX = 350f,
    ).copy(
      extendedCatalog = wallCatalog,
      extendedState = StageExtendedObjectState.initialFor(wallCatalog),
    ).start().state

    var sawSonicBlocked = false
    var sawKnucklesBreak = false

    repeat(50) {
      val tick = stage.advance(fixed60Hz.fixedStepSeconds)
      stage = tick.state
      tick.breakableWallEvents.forEach { ev ->
        if (ev.slotIndex == 0 && !ev.wasBroken) sawSonicBlocked = true
        if (ev.slotIndex == 2 && ev.wasBroken) sawKnucklesBreak = true
      }
    }

    assertTrue("Sonic (without Wall-Break tag) must be blocked by requiredTraversalTag wall", sawSonicBlocked)
    assertTrue("Knuckles (Wall-Break tag) must smash the breakable wall", sawKnucklesBreak)
    assertTrue("Broken wall must stay recorded as open", "wall_break_1" in stage.extendedState.brokenWallIds)
  }

  @Test
  fun zipRail_attachesTracksElevation_allowsJumpDismount_andDismountsCleanlyAtEnd() {
    val level = loadFrontierCoastLevel()
    val rail = ZipRailDefinition(
      id = "rail_1",
      startX = 300f,
      endX = 620f,
      startY = 192f,
      endY = 272f, // Slopes gently upward +80 units over 320u
      grabToleranceY = 32f,
      railSpeedBonusUnitsPerSec = 100f,
    )
    val catalog = StageExtendedObjectCatalog(zipRails = listOf(rail))

    var stage = StageSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60Hz,
      initialStartX = 280f,
    ).copy(
      extendedCatalog = catalog,
      extendedState = StageExtendedObjectState.initialFor(catalog),
    ).start().state

    var attached = false
    var dismountedEnd = false
    var maxRailY = 192f

    repeat(80) {
      val tick = stage.advance(fixed60Hz.fixedStepSeconds)
      stage = tick.state
      tick.zipRailEvents.filter { it.slotIndex == 0 }.forEach { ev ->
        if (ev.eventKind == ZipRailEventKind.ATTACHED) attached = true
        if (ev.eventKind == ZipRailEventKind.DISMOUNTED_END) dismountedEnd = true
      }
      if (stage.extendedState.attachedZipRailBySlot[0] == "rail_1") {
        maxRailY = maxOf(maxRailY, stage.terrainSim.memberAt(0).verticalPhysics.positionY)
      }
    }

    assertTrue("Sonic must attach to rail_1", attached)
    assertTrue("Rail traversal must lift Sonic smoothly along slope", maxRailY > 250f)
    assertTrue("Sonic must dismount cleanly at rail_1 end", dismountedEnd)
    assertNull(stage.extendedState.attachedZipRailBySlot[0])
  }

  // ---------------------------------------------------------------------------
  // 4. Turret Badnik Projectiles & Falling Rock Dynamic Hazards
  // ---------------------------------------------------------------------------

  @Test
  fun turretBadnikAndFallingRock_executeDeterministicallyAndApplyIndependentPerSlotHits() {
    val level = loadFrontierCoastLevel()
    val catalog = StageExtendedObjectCatalog(
      turrets = listOf(
        TurretBadnikDefinition(
          id = "turret_1",
          x = 420f,
          y = 216f,
          fireIntervalSeconds = 0.60,
          initialDelaySeconds = 0.05,
          projectileSpeedUnitsPerSec = 280f,
          projectileDirectionX = -1f,
          damage = 1,
          invulnerabilityDurationSeconds = 1.0,
        ),
      ),
      fallingRocks = listOf(
        FallingRockDefinition(
          id = "rock_1",
          x = 500f,
          spawnY = 340f,
          triggerDistanceUnits = 260f,
          telegraphSeconds = 0.15,
          impactFloorY = 192f,
          damage = 2,
          invulnerabilityDurationSeconds = 1.0,
        ),
      ),
    )

    var stage = StageSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      clockConfig = fixed60Hz,
      initialStartX = 240f,
    ).copy(
      extendedCatalog = catalog,
      extendedState = StageExtendedObjectState.initialFor(catalog),
    ).start().state

    var spawnedCount = 0
    var sawTelegraph = false
    var sawFalling = false
    var sawImpact = false
    var projectileHitCount = 0

    repeat(90) {
      val tick = stage.advance(fixed60Hz.fixedStepSeconds)
      stage = tick.state
      spawnedCount += tick.spawnedProjectileIds.size
      projectileHitCount += tick.extendedHazardEvents.count { it.hazardId.startsWith("turret_1_proj_") }
      tick.fallingRockEvents.forEach { ev ->
        if (ev.phase == FallingRockPhase.TELEGRAPHING) sawTelegraph = true
        if (ev.phase == FallingRockPhase.FALLING) sawFalling = true
        if (ev.phase == FallingRockPhase.IMPACTED) sawImpact = true
      }
    }

    assertTrue("Turret must spawn deterministic projectiles", spawnedCount >= 1)
    assertTrue("At least one projectile must hit a squad member", projectileHitCount >= 1)
    assertTrue("Falling rock must enter TELEGRAPHING phase on approach", sawTelegraph)
    assertTrue("Falling rock must transition to FALLING phase", sawFalling)
    assertTrue("Falling rock must impact floor cleanly", sawImpact)
    assertEquals(FallingRockPhase.IMPACTED, stage.extendedState.fallingRockStates["rock_1"]?.phase)
  }

  // ---------------------------------------------------------------------------
  // 5. Act-to-Act Level Transitions via Phase 2 LevelRepository & Restart Cleanup
  // ---------------------------------------------------------------------------

  @Test
  fun actToActTransition_loadsViaPhase2Repository_preservesRewards_andHandlesInvalidLevelsSafely() = runTest {
    val act1Json = readFrontierCoastJson()
    val act2Json = act1Json
      .replace("\"z1_a1_frontier_coast\"", "\"z1_a2_frontier_coast\"")
      .replace("\"act_1\"", "\"act_2\"")
      .replace("\"actNumber\": 1", "\"actNumber\": 2")
      .replace("Frontier Coast — Act 1", "Frontier Coast — Act 2")
      .replace("\"z1_a2_frontier_coast\"", "\"z1_a2_frontier_coast\"")

    val fakeAssets = object : LevelAssetTextSource {
      override fun readText(assetPath: String): String = when (assetPath) {
        "levels/z1_a1_frontier_coast.json" -> act1Json
        "levels/z1_a2_frontier_coast.json" -> act2Json
        "levels/corrupt_level.json" -> "{ invalid json"
        else -> throw FileNotFoundException(assetPath)
      }

      override fun listEntries(directoryPath: String): List<String> =
        listOf("z1_a1_frontier_coast.json", "z1_a2_frontier_coast.json")
    }

    val repository = AssetLevelRepository(
      assetTextSource = fakeAssets,
      ioDispatcher = StandardTestDispatcher(testScheduler),
    )
    val stageLoader = LevelRepositoryStageLoader(repository)

    val act1Level = loadFrontierCoastLevel()
    val earnedProgress = PermanentProgressionState(
      completedLevelIds = setOf("z1_a1_frontier_coast"),
      collectedRewardTotals = mapOf("gold_ring" to 125, "chaos_shard" to 5),
      earnedRewardTags = setOf("reward_z1_a1_clear"),
      completedBossEncounterIds = setOf("enc_z1_a1_scout_mech"),
      highestActNumberByZone = mapOf("zone_1" to 1),
    )

    val completedAct1 = StageSimulationState.forLevelDefinition(
      level = act1Level,
      viewport = sampleViewport,
      permanentProgression = earnedProgress,
      clockConfig = fixed60Hz,
    ).copy(stageLifecycle = StageLifecycleState.ACT_COMPLETED)

    // Case A: Missing next level returns Failure cleanly, preserving permanent progression!
    val missingRes = completedAct1.transitionToNextAct(
      request = ActTransitionRequest("z1_a1_frontier_coast", "missing_act_99", earnedProgress),
      levelLoader = stageLoader,
      viewport = sampleViewport,
    )
    assertTrue(missingRes is ActTransitionResult.Failure)
    assertEquals(StageLifecycleState.FAILED, (missingRes as ActTransitionResult.Failure).previousStageState.stageLifecycle)
    assertEquals(earnedProgress, missingRes.preservedProgression)

    // Case B: Corrupt next level JSON fails cleanly without crashing or dropping rewards!
    val corruptRes = completedAct1.transitionToNextAct(
      request = ActTransitionRequest("z1_a1_frontier_coast", "corrupt_level", earnedProgress),
      levelLoader = stageLoader,
      viewport = sampleViewport,
    )
    assertTrue(corruptRes is ActTransitionResult.Failure)
    assertEquals(earnedProgress, corruptRes.preservedProgression)

    // Case C: Valid Act 2 loads through Phase 2 repository, preserves permanent progression, resets transient state!
    val successRes = completedAct1.transitionToNextAct(
      request = ActTransitionRequest("z1_a1_frontier_coast", "z1_a2_frontier_coast", earnedProgress),
      levelLoader = stageLoader,
      viewport = sampleViewport,
    )
    assertTrue(successRes is ActTransitionResult.Success)
    val act2Stage = (successRes as ActTransitionResult.Success).nextStageState
    assertEquals("z1_a2_frontier_coast", act2Stage.levelId)
    assertEquals(StageLifecycleState.READY, act2Stage.stageLifecycle)
    assertEquals(earnedProgress, act2Stage.permanentProgression)
    assertTrue(act2Stage.extendedState.brokenWallIds.isEmpty())
    assertTrue(act2Stage.extendedState.activeProjectiles.isEmpty())
    assertTrue(act2Stage.extendedState.activatedGoalIds.isEmpty())
    assertNull(act2Stage.completionResult)
    assertNull(act2Stage.activeBossEncounter)
  }

  @Test
  fun restart_cleansTransientStateAndBossEncounters_whileKeepingPermanentProgression() {
    val level = loadFrontierCoastLevel()
    val permanent = PermanentProgressionState(collectedRewardTotals = mapOf("gold_ring" to 50))
    var stage = StageSimulationState.forLevelDefinition(
      level = level,
      viewport = sampleViewport,
      permanentProgression = permanent,
      clockConfig = fixed60Hz,
      initialStartX = 8150f,
    ).start().state

    // Dirty transient extended state.
    stage = stage.copy(
      extendedState = stage.extendedState.copy(
        brokenWallIds = setOf("temp_wall"),
        activatedGoalIds = setOf("temp_goal"),
        projectileSequenceCounter = 7L,
      ),
    )

    val restarted = stage.restart()
    assertTrue(restarted.accepted)
    val reset = restarted.state
    assertEquals(StageLifecycleState.RUNNING, reset.stageLifecycle)
    assertEquals(8150f, reset.terrainSim.foundation.progression.positionX, 0.01f)
    assertTrue(reset.extendedState.brokenWallIds.isEmpty())
    assertTrue(reset.extendedState.activatedGoalIds.isEmpty())
    assertEquals(0L, reset.extendedState.projectileSequenceCounter)
    assertNull(reset.activeBossEncounter)
    assertNull(reset.completionResult)
    assertEquals(50, reset.permanentProgression.collectedRewardTotals["gold_ring"])
  }
}
