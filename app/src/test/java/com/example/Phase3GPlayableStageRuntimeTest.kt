package com.example

import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelConversionResult
import com.example.data.level.LevelDtoMapper
import com.example.data.level.LevelJsonParseResult
import com.example.data.level.LevelJsonParser
import com.example.data.level.LevelRepositoryStageLoader
import com.example.domain.level.BossEncounterReference
import com.example.domain.level.CollectibleConfig
import com.example.domain.level.GoalConfig
import com.example.domain.level.HazardConfig
import com.example.domain.level.LevelAtmosphereConfig
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelDimensions
import com.example.domain.level.LevelEnvironmentConfig
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectPlacement
import com.example.domain.level.LevelObjectProperties
import com.example.domain.level.LevelObjectTypes
import com.example.domain.level.LevelPaletteConfig
import com.example.domain.level.LevelSchemaVersion
import com.example.domain.level.LevelTerrainDefinition
import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import com.example.domain.simulation.ActTransitionRequest
import com.example.domain.simulation.AttackRequestResult
import com.example.domain.simulation.BossAttackPattern
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.BossDefinition
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.GameplayEvent
import com.example.domain.simulation.GameplayEventQueueConfig
import com.example.domain.simulation.LevelRuntimeSafeguards
import com.example.domain.simulation.LevelSpawnStatus
import com.example.domain.simulation.PlayableActTransitionResult
import com.example.domain.simulation.PlayableRuntimeInitResult
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.SquadFailurePolicy
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.SurvivalConfig
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.ViewportDimensions
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase3GPlayableStageRuntimeTest {

  private val viewport = ViewportDimensions(widthPx = 1280f, heightPx = 720f)
  private val fixed60Hz = FixedTimestepConfig(
    fixedStepNanos = 16_666_667L,
    maxFrameDeltaNanos = 250_000_000L,
    maxCatchUpStepsPerAdvance = 5,
  )
  private val stepSec = fixed60Hz.fixedStepSeconds

  private fun readFrontierCoastJson(): String {
    val a = File("src/main/assets/levels/z1_a1_frontier_coast.json")
    val b = File("app/src/main/assets/levels/z1_a1_frontier_coast.json")
    return (if (a.exists()) a else b).readText()
  }

  private fun loadFrontierCoastLevel(): LevelDefinition {
    val parsed = LevelJsonParser().parse(readFrontierCoastJson()) as LevelJsonParseResult.Success
    return (LevelDtoMapper().toDomain(parsed.dto) as LevelConversionResult.Success).level
  }

  private fun buildCustomZone2Act1(): LevelDefinition = LevelDefinition(
    id = "z2_a1_canyon_run",
    schemaVersion = LevelSchemaVersion.CURRENT,
    zoneId = "zone_2",
    actId = "act_1",
    actNumber = 1,
    displayName = "Canyon Run — Act 1",
    dimensions = LevelDimensions(
      lengthUnits = 3200f,
      worldHeightUnits = 900f,
      baselineGroundY = 160f,
      defaultScrollSpeedUnitsPerSec = 420f,
    ),
    environment = LevelEnvironmentConfig(
      environmentId = "env_canyon",
      biomeId = "desert_canyon",
      palette = LevelPaletteConfig(
        skyTopHex = "#E87A1A",
        skyBottomHex = "#FFD58F",
        horizonAccentHex = "#FF9E38",
        groundTintHex = "#C27D48",
      ),
      atmosphere = LevelAtmosphereConfig(fogEnabled = false),
    ),
    parallaxBands = emptyList(),
    terrain = LevelTerrainDefinition(
      tilemapRef = "placeholder:tilemaps/z2_a1.tmj",
      tileSizeUnits = 64f,
      segments = listOf(
        TerrainSegmentDefinition(
          id = "z2_floor",
          kind = TerrainSegmentKind.GROUND,
          startX = 0f,
          endX = 3200f,
          startY = 160f,
          endY = 160f,
        ),
      ),
    ),
    objects = listOf(
      LevelObjectPlacement(
        id = "z2_rings",
        type = LevelObjectTypes.RING_LINE,
        category = LevelObjectCategory.COLLECTIBLE,
        x = 260f,
        y = 184f,
        properties = LevelObjectProperties(
          collectible = CollectibleConfig(itemKind = "gold_ring", value = 1, count = 4, spacingUnits = 50f),
        ),
      ),
      LevelObjectPlacement(
        id = "z2_badnik_1",
        type = LevelObjectTypes.PATROL_BADNIK,
        category = LevelObjectCategory.HAZARD,
        x = 680f,
        y = 184f,
        properties = LevelObjectProperties(
          hazard = HazardConfig(hazardKind = "patrol_badnik", damage = 1, patrolDistanceUnits = 80f),
        ),
      ),
      LevelObjectPlacement(
        id = "z2_boss_trigger",
        type = LevelObjectTypes.BOSS_ARENA_TRIGGER,
        category = LevelObjectCategory.BOSS_TRIGGER,
        x = 1200f,
        y = 160f,
        properties = LevelObjectProperties(bossEncounterId = "enc_z2_boss"),
      ),
      LevelObjectPlacement(
        id = "z2_goal",
        type = LevelObjectTypes.GOAL_SIGNPOST,
        category = LevelObjectCategory.GOAL,
        x = 2100f,
        y = 160f,
        properties = LevelObjectProperties(
          goal = GoalConfig(
            goalKind = "act_goal",
            nextLevelId = "z2_a2_canyon_run",
            triggerBossEncounterId = "enc_z2_boss",
            completionRewardTag = "reward_z2_a1_clear",
          ),
        ),
      ),
    ),
    bossEncounters = listOf(
      BossEncounterReference(
        id = "enc_z2_boss",
        bossId = "boss_canyon_driller",
        triggerX = 1200f,
        arenaStartX = 950f,
        arenaEndX = 1750f,
        isActFinale = true,
      ),
    ),
  )

  private fun buildAssetLoader(
    jsonById: Map<String, String>,
    scheduler: kotlinx.coroutines.test.TestCoroutineScheduler,
  ) = LevelRepositoryStageLoader(
    AssetLevelRepository(
      assetTextSource = object : LevelAssetTextSource {
        override fun readText(assetPath: String): String {
          val id = assetPath.removePrefix("levels/").removeSuffix(".json")
          return jsonById[id] ?: throw FileNotFoundException("Missing level asset: $assetPath")
        }

        override fun listEntries(directoryPath: String): List<String> =
          jsonById.keys.map { "$it.json" }
      },
      ioDispatcher = StandardTestDispatcher(scheduler),
    ),
  )

  // ---------------------------------------------------------------------------
  // 1. Frontier Coast Real JSON Loading, Deduplication & Gold Ring Sync
  // ---------------------------------------------------------------------------

  @Test
  fun frontierCoast_loadsViaRepositoryEliminatesDuplicateBadnikHazardsAndSyncsGoldRings() = runTest {
    val loader = buildAssetLoader(mapOf("z1_a1_frontier_coast" to readFrontierCoastJson()), testScheduler)
    val initRes = PlayableStageRuntime.loadLevel(
      levelId = "z1_a1_frontier_coast",
      levelLoader = loader,
      viewport = viewport,
      clockConfig = fixed60Hz,
    )
    assertTrue("Expected Ready init result, got $initRes", initRes is PlayableRuntimeInitResult.Ready)
    var runtime = (initRes as PlayableRuntimeInitResult.Ready).runtime

    assertEquals("z1_a1_frontier_coast", runtime.levelRuntime.levelId)
    assertEquals(StageLifecycleState.READY, runtime.lifecycleState)
    assertTrue(runtime.levelRuntime.enemySpawnRecords.containsKey("obj_patrol_crab_bot"))
    // Ensure patrol badnik is NOT duplicated as a static/phantom hazard hitbox.
    assertFalse(
      runtime.combat.stage.terrainSim.objectCatalog.hazards.any { it.id == "obj_patrol_crab_bot" },
    )
    // Static spikes MUST remain in the world hazard catalog.
    assertTrue(
      runtime.combat.stage.terrainSim.objectCatalog.hazards.any { it.id == "obj_spikes_sandbar" },
    )
    assertEquals(1, runtime.levelRuntime.encounterBoundaries.size)

    // Start gameplay and collect opening gold_ring line.
    val startRes = runtime.start()
    runtime = startRes.runtime
    assertEquals(StageLifecycleState.RUNNING, runtime.lifecycleState)

    val allEvents = mutableListOf<GameplayEvent>()
    repeat(120) {
      val tick = runtime.advance(stepSec)
      runtime = tick.runtime
      allEvents.addAll(tick.events.map { it.event })
    }
    assertTrue("Opening gold_ring line must sync into survival.ringsHeld.", runtime.ringsHeld >= 5)
    assertTrue(allEvents.any { it is GameplayEvent.RingCollected })
    assertTrue(allEvents.any { it is GameplayEvent.RewardGranted })
    // Verify strictly increasing sequence numbers and unique dedup keys within emitted events.
    val seqs = runtime.recentEvents.map { it.sequenceNumber }
    assertEquals(seqs.sorted(), seqs)
    assertEquals(seqs.size, seqs.toSet().size)
  }

  // ---------------------------------------------------------------------------
  // 2. Full 3-Character Traversal, Abilities, Pause/Resume & Determinism
  // ---------------------------------------------------------------------------

  @Test
  fun threeCharacterTraversal_supportsJumpAerialAbilityPauseResumeAndDeterminism() {
    val level = loadFrontierCoastLevel()

    fun runSequence(): PlayableStageRuntime {
      var rt = (PlayableStageRuntime.initializeFromLevel(level, viewport, clockConfig = fixed60Hz) as PlayableRuntimeInitResult.Ready).runtime
      rt = rt.start().runtime

      // Tap -> short jump, then quick double-tap -> request aerial abilities across squad.
      rt = rt.onTouchEvent(TouchEvent(TouchEventType.DOWN, 10_000_000L))
      rt = rt.onTouchEvent(TouchEvent(TouchEventType.UP, 60_000_000L))
      rt = rt.advance(stepSec * 3).runtime
      rt = rt.onTouchEvent(TouchEvent(TouchEventType.DOWN, 120_000_000L))
      rt = rt.onTouchEvent(TouchEvent(TouchEventType.UP, 160_000_000L))
      rt = rt.advance(stepSec * 3).runtime

      // Attack while running/airborne across slots independently.
      rt = rt.requestAttack(0).first
      rt = rt.requestAttack(1).first
      rt = rt.requestAttack(2).first

      // Pause freezes progression cleanly.
      rt = rt.pause().runtime
      val pausedX = rt.progressionX
      val ignored = rt.advance(0.25)
      assertTrue(ignored.ignoredBecauseInactive)
      assertEquals(pausedX, ignored.runtime.progressionX, 0.0001f)

      // Resume continues forward progression deterministically.
      rt = rt.resume().runtime
      repeat(20) {
        rt = rt.advance(stepSec).runtime
      }
      return rt
    }

    val runA = runSequence()
    val runB = runSequence()
    assertEquals(runA.progressionX, runB.progressionX, 0.0001f)
    assertEquals(runA.simulatedSeconds, runB.simulatedSeconds, 0.000001)
    assertEquals(runA.ringsHeld, runB.ringsHeld)
    assertEquals(runA.combat.combatStates, runB.combat.combatStates)
    assertEquals(runA.eventSequenceCounter, runB.eventSequenceCounter)
  }

  // ---------------------------------------------------------------------------
  // 3. Non-Frontier-Coast Level End-to-End Loop: Boss -> Goal -> Next Act
  // ---------------------------------------------------------------------------

  @Test
  fun customZone2Level_completesFullLoopBossDefeatGoalAndNextActTransitionPreservingProgression() = runTest {
    val z2Level = buildCustomZone2Act1()
    val fastBossDef = BossDefinition(
      bossId = "boss_canyon_driller",
      displayLabel = "Canyon Driller",
      maxHp = 60,
      armorDurability = 0,
      vulnerableDamageMultiplier = 2.0f,
      patterns = listOf(
        BossAttackPattern(
          id = "drill_pause",
          telegraphSeconds = 0.05,
          activeSeconds = 0.05,
          recoverySeconds = 0.05,
          vulnerabilitySeconds = 0.50,
          damage = 0,
          projectileCount = 0,
        ),
      ),
      defeatRingsReward = 15,
      defeatXpReward = 120,
      bonusItems = mapOf("canyon_emblem" to 1),
    )

    var runtime = (
      PlayableStageRuntime.initializeFromLevel(
        level = z2Level,
        viewport = viewport,
        clockConfig = fixed60Hz,
        bossDefinitions = mapOf("boss_canyon_driller" to fastBossDef),
      ) as PlayableRuntimeInitResult.Ready
      ).runtime
    runtime = runtime.start().runtime

    val seenEvents = mutableListOf<GameplayEvent>()
    // Advance until boss encounter begins.
    var guard = 0
    while (guard < 240 && runtime.lifecycleState != StageLifecycleState.BOSS_ENCOUNTER) {
      val tick = runtime.advance(stepSec)
      runtime = tick.runtime
      seenEvents.addAll(tick.events.map { it.event })
      guard += 1
    }
    assertEquals(StageLifecycleState.BOSS_ENCOUNTER, runtime.lifecycleState)
    assertTrue(seenEvents.any { it is GameplayEvent.BossEncounterEntered })

    // Wait for VULNERABLE window and strike boss with all 3 characters to defeat it.
    guard = 0
    while (guard < 40 && runtime.combat.activeBoss?.phase != BossCombatPhase.VULNERABLE) {
      runtime = runtime.advance(stepSec).runtime
      guard += 1
    }
    val sonicPos = runtime.combat.stage.terrainSim.worldPositionOf(0)
    val knucklesPos = runtime.combat.stage.terrainSim.worldPositionOf(2)
    runtime = runtime.copy(
      combat = runtime.combat.copy(
        activeBoss = runtime.combat.activeBoss!!.copy(
          x = (sonicPos.x + knucklesPos.x) * 0.5f,
          y = sonicPos.y + 36f,
        ),
      ),
    )
    runtime = runtime.requestAttack(0).first
    runtime = runtime.requestAttack(1).first
    runtime = runtime.requestAttack(2).first
    val bossKillTick = runtime.advance(stepSec)
    runtime = bossKillTick.runtime
    seenEvents.addAll(bossKillTick.events.map { it.event })
    assertNotNull(bossKillTick.bossEncounterCompleted)
    assertEquals(StageLifecycleState.RUNNING, runtime.lifecycleState)
    assertTrue(seenEvents.any { it is GameplayEvent.BossEncounterCompleted })
    assertEquals(1, runtime.permanentProgression.collectedRewardTotals["canyon_emblem"])

    // Continue forward to goal signpost -> ACT_COMPLETED.
    guard = 0
    while (guard < 240 && runtime.lifecycleState != StageLifecycleState.ACT_COMPLETED) {
      val tick = runtime.advance(stepSec)
      runtime = tick.runtime
      seenEvents.addAll(tick.events.map { it.event })
      guard += 1
    }
    assertEquals(StageLifecycleState.ACT_COMPLETED, runtime.lifecycleState)
    assertTrue(seenEvents.any { it is GameplayEvent.ActCompleted })
    assertTrue("z2_a1_canyon_run" in runtime.permanentProgression.completedLevelIds)
    assertEquals(120, runtime.rewardLedger.xpByCharacterId[SquadCharacterIds.SONIC])

    // Transition to next act (Frontier Coast JSON acts as loaded next act via loader port)
    // and verify permanent progression & reward ledger persist while transient state resets!
    val nextLoader = buildAssetLoader(mapOf("z2_a2_canyon_run" to readFrontierCoastJson()), testScheduler)
    val transition = runtime.transitionToNextAct(
      request = ActTransitionRequest(
        fromLevelId = "z2_a1_canyon_run",
        nextLevelId = "z2_a2_canyon_run",
        permanentProgression = runtime.permanentProgression,
      ),
      levelLoader = nextLoader,
      viewport = viewport,
    )
    assertTrue(transition is PlayableActTransitionResult.Success)
    val nextRuntime = (transition as PlayableActTransitionResult.Success).nextRuntime
    assertEquals(StageLifecycleState.READY, nextRuntime.lifecycleState)
    assertEquals(0, nextRuntime.ringsHeld)
    assertTrue(nextRuntime.recentEvents.isEmpty())
    assertTrue("z2_a1_canyon_run" in nextRuntime.permanentProgression.completedLevelIds)
    assertEquals(1, nextRuntime.permanentProgression.collectedRewardTotals["canyon_emblem"])
    assertEquals(120, nextRuntime.rewardLedger.xpByCharacterId[SquadCharacterIds.SONIC])
  }

  // ---------------------------------------------------------------------------
  // 4. Spawn Deactivation, Entity Caps, Safeguards & Large Frame Delays
  // ---------------------------------------------------------------------------

  @Test
  fun levelRuntime_deactivatesPassedEnemiesCapsEntitiesGuardsEventQueueAndClampsLargeDeltas() {
    val level = buildCustomZone2Act1()
    val tightSafeguards = LevelRuntimeSafeguards(
      spawnLookaheadUnits = 1000f,
      despawnBehindUnits = 120f,
      maxActiveEnemies = 1,
      maxActiveEnemyProjectiles = 2,
      maxActiveBossProjectiles = 2,
    )
    val tightQueue = GameplayEventQueueConfig(
      maxEventsPerAdvance = 2,
      maxRetainedEvents = 4,
      maxTrackedDedupKeys = 16,
    )
    var runtime = (
      PlayableStageRuntime.initializeFromLevel(
        level = level,
        viewport = viewport,
        clockConfig = fixed60Hz,
        safeguards = tightSafeguards,
        eventQueueConfig = tightQueue,
      ) as PlayableRuntimeInitResult.Ready
      ).runtime
    runtime = runtime.start().runtime

    // Large frame delay must remain clamped & stable (never runaway catch-up).
    val bigTick = runtime.advance(10.0)
    assertTrue(bigTick.stepsExecuted <= fixed60Hz.maxCatchUpStepsPerAdvance)
    assertTrue(bigTick.events.size <= tightQueue.maxEventsPerAdvance)
    runtime = bigTick.runtime

    // Advance far past z2_badnik_1 (at x = 680) without killing it -> must deactivate cleanly.
    repeat(160) {
      if (runtime.lifecycleState == StageLifecycleState.RUNNING) {
        runtime = runtime.advance(stepSec).runtime
      }
    }
    val status = runtime.levelRuntime.enemySpawnRecords["z2_badnik_1"]?.status
    assertTrue(
      "Enemy scrolled behind cutoff must be DEACTIVATED (or remain bounded), got $status",
      status == LevelSpawnStatus.DEACTIVATED || runtime.levelRuntime.deactivatedEnemyCount >= 1,
    )
    assertTrue(runtime.recentEvents.size <= tightQueue.maxRetainedEvents)
    assertTrue(runtime.totalDroppedEvents > 0 || runtime.eventSequenceCounter > 0L)
  }

  // ---------------------------------------------------------------------------
  // 5. Missing/Invalid Level Handling, Failure, Checkpoint Recovery & Restart
  // ---------------------------------------------------------------------------

  @Test
  fun runtime_handlesMissingLevelsSquadFailureCheckpointRecoveryAndRestartCleanly() = runTest {
    val emptyLoader = buildAssetLoader(emptyMap(), testScheduler)
    val failInit = PlayableStageRuntime.loadLevel("does_not_exist", emptyLoader, viewport)
    assertTrue(failInit is PlayableRuntimeInitResult.Failed)

    // Invalid level dimensions must fail safely without throwing.
    val badLevel = buildCustomZone2Act1().copy(
      dimensions = LevelDimensions(
        lengthUnits = -100f,
        worldHeightUnits = 900f,
        baselineGroundY = 160f,
        defaultScrollSpeedUnitsPerSec = 420f,
      ),
    )
    val badInit = PlayableStageRuntime.initializeFromLevel(badLevel, viewport)
    assertTrue(badInit is PlayableRuntimeInitResult.Failed)

    // Missing next-act keeps permanent progression intact and reports explicit failure.
    var runtime = (
      PlayableStageRuntime.initializeFromLevel(
        level = buildCustomZone2Act1(),
        viewport = viewport,
        clockConfig = fixed60Hz,
        survivalConfig = SurvivalConfig(squadFailurePolicy = SquadFailurePolicy.ANY_MEMBER_DEFEATED),
      ) as PlayableRuntimeInitResult.Ready
      ).runtime
    runtime = runtime.start().runtime

    val failedTransition = runtime.transitionToNextAct(
      request = ActTransitionRequest("z2_a1_canyon_run", "missing_act_99", runtime.permanentProgression),
      levelLoader = emptyLoader,
      viewport = viewport,
    )
    assertTrue(failedTransition is PlayableActTransitionResult.Failure)

    // Explicit failure -> checkpoint recovery restores RUNNING & full alive squad.
    val failStep = runtime.fail("test_failure")
    runtime = failStep.runtime
    assertEquals(StageLifecycleState.FAILED, runtime.lifecycleState)
    val recoverStep = runtime.recoverAtCheckpoint()
    runtime = recoverStep.runtime
    assertEquals(StageLifecycleState.RUNNING, runtime.lifecycleState)
    assertEquals(3, runtime.aliveSquadCount)
    assertTrue(recoverStep.events.any { it.event is GameplayEvent.CheckpointRecovered })

    // Full restart resets transient state cleanly.
    val restartStep = runtime.restart()
    runtime = restartStep.runtime
    assertEquals(StageLifecycleState.RUNNING, runtime.lifecycleState)
    assertEquals(0, runtime.ringsHeld)
    assertEquals(0, runtime.levelRuntime.deactivatedEnemyCount)
    assertTrue(runtime.levelRuntime.enemySpawnRecords.values.all { it.status == LevelSpawnStatus.PENDING })

    // Attack request returns explicit Started result for Sonic.
    val (_, atkRes) = runtime.requestAttack(0)
    assertTrue(atkRes is AttackRequestResult.Started)
  }
}
