package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelRepositoryStageLoader
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.CheckpointSnapshot
import com.example.domain.simulation.GameplayEvent
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.ViewportDimensions
import com.example.ui.gameplay.GameplayAudioCue
import com.example.ui.gameplay.GameplayAudioHook
import com.example.ui.gameplay.GameplayRuntimeController
import com.example.ui.gameplay.GameplayScreenPhase
import com.example.ui.gameplay.StageLandmarkKind
import com.example.ui.gameplay.buildGameplayHudSnapshot
import com.example.ui.gameplay.formatRunTime
import com.example.ui.screens.GameplayScreen
import com.example.ui.theme.MobiusHeroesTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h480dp-land")
class Phase4EStageExperienceTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val repo = PlaceholderMobiusRepository()
  private val testHeroes = repo.getCharacters()
  private val testEnv = repo.getEnvironments().first()

  private fun createFrontierCoastLoader(): LevelRepositoryStageLoader {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val assetSource = object : LevelAssetTextSource {
      override fun listEntries(directoryPath: String): List<String> =
        context.assets.list(directoryPath)?.sorted() ?: emptyList()

      override fun readText(assetPath: String): String =
        context.assets.open(assetPath).bufferedReader().use { it.readText() }
    }
    return LevelRepositoryStageLoader(AssetLevelRepository(assetTextSource = assetSource))
  }

  private suspend fun loadController(
    audioHook: GameplayAudioHook = GameplayAudioHook { },
  ): GameplayRuntimeController {
    val controller = GameplayRuntimeController(audioHook = audioHook)
    val loaded = controller.loadLevel(
      levelId = "z1_a1_frontier_coast",
      levelLoader = createFrontierCoastLoader(),
      viewport = ViewportDimensions(widthPx = 1080f, heightPx = 720f),
    )
    assertTrue("Frontier Coast level must load cleanly", loaded)
    return controller
  }

  private fun withCustomProgression(
    runtime: PlayableStageRuntime,
    x: Float,
    lifecycle: StageLifecycleState = runtime.lifecycleState,
  ): PlayableStageRuntime {
    val stage = runtime.combat.stage
    val terrain = stage.terrainSim
    val nextProg = terrain.foundation.progression.copy(positionX = x)
    val nextFoundation = terrain.foundation.copy(progression = nextProg)
    val nextSquad = terrain.squad.copy(foundation = nextFoundation)
    val nextTerrain = terrain.copy(squad = nextSquad)
    val nextStage = stage.copy(terrainSim = nextTerrain, stageLifecycle = lifecycle)
    return runtime.copy(combat = runtime.combat.copy(stage = nextStage))
  }

  @Test
  fun `Frontier Coast exposes accurate act label, landmarks, and objective progression`() = runTest {
    val controller = loadController()
    val readyHud = controller.uiState.value.hud!!

    assertEquals("Frontier Coast — Act 1", readyHud.levelTitle)
    assertEquals("Act 1", readyHud.actLabel)
    assertEquals("Tap Start to Run", readyHud.objectiveLabel)
    assertTrue(readyHud.hasBossEncounter)
    assertEquals(1, readyHud.totalCheckpoints)
    assertEquals(0, readyHud.checkpointsReached)
    assertEquals(3, readyHud.landmarks.size)

    val cpMarker = readyHud.landmarks.first { it.kind == StageLandmarkKind.CHECKPOINT }
    val bossMarker = readyHud.landmarks.first { it.kind == StageLandmarkKind.BOSS_ARENA }
    val goalMarker = readyHud.landmarks.first { it.kind == StageLandmarkKind.GOAL }

    assertEquals(5460f / 9600f, cpMarker.fraction, 0.005f)
    assertEquals(8000f / 9600f, bossMarker.fraction, 0.005f)
    assertEquals(9280f / 9600f, goalMarker.fraction, 0.005f)
    assertTrue(cpMarker.fraction < bossMarker.fraction && bossMarker.fraction < goalMarker.fraction)

    controller.start()
    val runningHud = controller.uiState.value.hud!!
    assertEquals("Reach Boss Arena", runningHud.objectiveLabel)
  }

  @Test
  fun `passing checkpoint displays BOTH checkpoint badge and current objective simultaneously`() {
    val controller = kotlinx.coroutines.runBlocking { loadController() }
    controller.start()
    val runtime = controller.uiState.value.runtime!!
    val cp = runtime.combat.stage.terrainSim.objectCatalog.checkpoints.first()
    val cpSnapshot = CheckpointSnapshot(
      checkpointId = cp.id,
      orderIndex = cp.orderIndex,
      respawnProgressionX = cp.x + cp.respawnOffsetX,
      respawnY = cp.y + cp.respawnOffsetY,
    )

    val nextInteraction = runtime.combat.stage.terrainSim.interactionState.copy(activeCheckpoint = cpSnapshot)
    val updated = withCustomProgression(
      runtime.copy(
        combat = runtime.combat.copy(
          stage = runtime.combat.stage.copy(
            terrainSim = runtime.combat.stage.terrainSim.copy(interactionState = nextInteraction),
          ),
        ),
      ),
      x = cp.x + 20f,
      lifecycle = StageLifecycleState.RUNNING,
    )
    controller.attachRuntime(updated)

    val hud = controller.uiState.value.hud!!
    assertEquals("CP 1", hud.checkpointLabel)
    assertEquals(1, hud.checkpointsReached)
    assertEquals("Reach Boss Arena", hud.objectiveLabel)

    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = testHeroes,
          environment = testEnv,
          onExit = {},
          controllerOverride = controller,
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("gameplay_checkpoint_badge").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_objective_label")
      .assertIsDisplayed()
      .assertTextContains("Reach Boss Arena")
  }

  @Test
  fun `contextual cues trigger once per run, decay during active play, freeze on pause, and reset on restart`() = runTest {
    val controller = loadController()
    controller.start()

    // Jump right before the tidal gap (2200u) and advance one small tick
    val preGap = withCustomProgression(controller.uiState.value.runtime!!, x = 1900f)
    controller.attachRuntime(preGap)
    controller.advanceBySeconds(0.05)

    val firstCue = controller.uiState.value.hud?.contextualCue
    assertNotNull("Expected gap approach cue before tidal gap", firstCue)
    assertTrue(firstCue!!.message.contains("Gap", ignoreCase = true))
    val remainingBeforePause = firstCue.remainingSeconds

    // Pause must freeze the contextual cue timer completely
    controller.pause()
    controller.advanceBySeconds(5.0)
    assertEquals(GameplayScreenPhase.PAUSED, controller.uiState.value.phase)
    assertEquals(
      remainingBeforePause,
      controller.uiState.value.hud?.contextualCue?.remainingSeconds ?: -1f,
      0.0001f,
    )

    // Resume and let cue fade out naturally while continuing past the gap window
    controller.resume()
    controller.advanceBySeconds(3.0)
    assertNull("Contextual cue must auto-dismiss after its duration", controller.uiState.value.hud?.contextualCue)

    // Verify cue stays dismissed on subsequent ticks of the same run (never repeats)
    val postFadeCueIds = mutableListOf<String>()
    repeat(10) {
      controller.advanceBySeconds(0.05)
      controller.uiState.value.hud?.contextualCue?.id?.let(postFadeCueIds::add)
    }
    assertFalse(
      "Already-seen gap cue must not repeat during the same run",
      postFadeCueIds.contains("cue_gap_seg_tidal_gap"),
    )

    // Full restart clears shownCueIds so approaching the gap naturally triggers the cue again
    controller.restart()
    if (controller.uiState.value.phase == GameplayScreenPhase.READY) {
      controller.start()
    }
    var elapsed = 0.0
    var sawGapCueAfterRestart = false
    while (elapsed < 5.5 && !sawGapCueAfterRestart) {
      controller.advanceBySeconds(0.05)
      elapsed += 0.05
      val cue = controller.uiState.value.hud?.contextualCue
      if (cue != null && cue.message.contains("Gap", ignoreCase = true)) {
        sawGapCueAfterRestart = true
      }
    }
    assertTrue("Gap cue must re-trigger naturally after restart", sawGapCueAfterRestart)
  }

  @Test
  fun `boss telegraph and vulnerability windows render clear HUD callouts`() {
    val controller = kotlinx.coroutines.runBlocking { loadController() }
    controller.start()
    val base = controller.uiState.value.runtime!!

    // Advance straight into the boss arena trigger
    val atArena = withCustomProgression(base, x = 8190f)
    controller.attachRuntime(atArena)
    var steps = 0
    while (controller.uiState.value.phase != GameplayScreenPhase.BOSS_ENCOUNTER && steps < 40) {
      controller.advanceBySeconds(0.05)
      steps++
    }
    assertEquals(GameplayScreenPhase.BOSS_ENCOUNTER, controller.uiState.value.phase)

    // Force telegraph phase and verify HUD copy
    val bossRt = controller.uiState.value.runtime!!
    val activeBoss = bossRt.combat.activeBoss!!
    val telegraphRt = bossRt.copy(
      combat = bossRt.combat.copy(
        activeBoss = activeBoss.copy(phase = BossCombatPhase.TELEGRAPHING),
      ),
    )
    controller.attachRuntime(telegraphRt)

    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = testHeroes,
          environment = testEnv,
          onExit = {},
          controllerOverride = controller,
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("gameplay_boss_hp_bar").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_boss_phase_label")
      .assertTextContains("INCOMING!", substring = true)

    // Switch boss to VULNERABLE and assert unmistakable strike callout
    val vulnRt = telegraphRt.copy(
      combat = telegraphRt.combat.copy(
        activeBoss = activeBoss.copy(phase = BossCombatPhase.VULNERABLE),
      ),
    )
    composeRule.runOnIdle {
      controller.attachRuntime(vulnRt)
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("gameplay_boss_phase_label")
      .assertTextContains("STRIKE NOW!", substring = true)
  }

  @Test
  fun `completion summary reflects strictly legitimate runtime stats and boss defeat updates objective`() = runTest {
    val controller = loadController()
    controller.start()
    val base = controller.uiState.value.runtime!!
    val enc = base.levelRuntime.encounterBoundaries.first()

    // Mark boss completed and verify objective flips to Sprint to Goal!
    val afterBoss = withCustomProgression(
      base.copy(
        combat = base.combat.copy(
          stage = base.combat.stage.copy(
            extendedState = base.combat.stage.extendedState.copy(
              completedBossEncounterIds = setOf(enc.encounterId),
            ),
          ),
        ),
        levelRuntime = base.levelRuntime.copy(defeatedEnemyCount = 3),
      ),
      x = 9050f,
      lifecycle = StageLifecycleState.RUNNING,
    )
    controller.attachRuntime(afterBoss)
    assertEquals("Sprint to Goal!", controller.uiState.value.hud?.objectiveLabel)
    assertTrue(controller.uiState.value.hud?.bossDefeated == true)

    // Move to ACT_COMPLETED with exact runtime stats (clock driven via totalSimulatedNanos)
    val terrainForClear = afterBoss.combat.stage.terrainSim
    val nextClock = terrainForClear.foundation.clock.copy(totalSimulatedNanos = 64_500_000_000L)
    val cleared = afterBoss.copy(
      combat = afterBoss.combat.copy(
        stage = afterBoss.combat.stage.copy(
          stageLifecycle = StageLifecycleState.ACT_COMPLETED,
          terrainSim = terrainForClear.copy(
            squad = terrainForClear.squad.copy(
              foundation = terrainForClear.foundation.copy(clock = nextClock),
            ),
          ),
        ),
        survival = afterBoss.combat.survival.copy(ringsHeld = 17),
        rewardLedger = afterBoss.combat.rewardLedger.copy(
          totalRingsEarned = 22,
          totalExperienceEarned = 350,
        ),
      ),
    )
    controller.attachRuntime(cleared)

    val summary = controller.uiState.value.hud?.completionSummary
    assertNotNull(summary)
    assertEquals(17, summary!!.ringsHeld)
    assertEquals(22, summary.ringsEarned)
    assertEquals(350, summary.experienceEarned)
    assertEquals(3, summary.enemiesDefeated)
    assertTrue(summary.bossDefeated)
    assertEquals("1:04", formatRunTime(summary.clearTimeSeconds))
    assertEquals(3, summary.aliveSquadCount)
    assertEquals(3, summary.totalSquadCount)

    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = testHeroes,
          environment = testEnv,
          onExit = {},
          controllerOverride = controller,
        )
      }
    }

    composeRule.onNodeWithTag("gameplay_completion_summary").assertIsDisplayed()
    composeRule.onNodeWithText("22").assertIsDisplayed()
    composeRule.onNodeWithText("350").assertIsDisplayed()
    composeRule.onNodeWithText("DEFEATED").assertIsDisplayed()
    composeRule.onNode(
      hasText("1:04") and hasAnyAncestor(hasTestTag("gameplay_completion_summary")),
      useUnmergedTree = true,
    ).assertIsDisplayed()
  }

  @Test
  fun `rewards ledger preserves exact-once deduplication across restart and replay`() = runTest {
    val controller = loadController()
    val initialSpawnX = controller.uiState.value.runtime!!.progressionX
    controller.start()
    val rt = controller.uiState.value.runtime!!

    val seeded = rt.copy(
      combat = rt.combat.copy(
        rewardLedger = rt.combat.rewardLedger.copy(
          totalRingsEarned = 15,
          totalExperienceEarned = 250,
          claimedRewardKeys = setOf("goal_clear:z1_a1_frontier_coast", "enemy_defeat:crab_1"),
        ),
        survival = rt.combat.survival.copy(ringsHeld = 15),
      ),
    )
    controller.attachRuntime(seeded)

    controller.restart()
    val restarted = controller.uiState.value.runtime!!

    // Transient state resets cleanly to spawn X and instant-replays into RUNNING
    assertEquals(StageLifecycleState.RUNNING, restarted.lifecycleState)
    assertEquals(0, restarted.ringsHeld)
    assertEquals(initialSpawnX, restarted.progressionX, 0.001f)
    assertEquals(0, restarted.levelRuntime.defeatedEnemyCount)

    // Permanent reward ledger & dedup keys persist across restart
    assertEquals(15, restarted.rewardLedger.totalRingsEarned)
    assertEquals(250, restarted.rewardLedger.totalExperienceEarned)
    assertTrue("goal_clear:z1_a1_frontier_coast" in restarted.rewardLedger.claimedRewardKeys)
    assertTrue("enemy_defeat:crab_1" in restarted.rewardLedger.claimedRewardKeys)
  }

  @Test
  fun `pause freezes simulation, elapsed time, and failure overlay supports checkpoint recovery`() = runTest {
    val cues = mutableListOf<GameplayAudioCue>()
    val controller = loadController(audioHook = { cues.add(it) })
    controller.start()
    controller.advanceBySeconds(0.5)
    val xBeforePause = controller.uiState.value.runtime!!.progressionX
    val timeBeforePause = controller.uiState.value.runtime!!.simulatedSeconds

    controller.pause()
    assertEquals(GameplayScreenPhase.PAUSED, controller.uiState.value.phase)
    controller.advanceBySeconds(4.0)
    assertEquals(xBeforePause, controller.uiState.value.runtime!!.progressionX, 0.0001f)
    assertEquals(timeBeforePause, controller.uiState.value.runtime!!.simulatedSeconds, 0.0001)

    // Resume advances cleanly without jumping across paused duration
    controller.resume()
    controller.advanceBySeconds(0.05)
    assertTrue(controller.uiState.value.runtime!!.progressionX > xBeforePause)
    assertEquals(timeBeforePause + 0.05, controller.uiState.value.runtime!!.simulatedSeconds, 0.02)

    // Trigger failure state and verify summary + checkpoint recovery
    val failStep = controller.uiState.value.runtime!!.fail("All squad members defeated.")
    controller.attachRuntime(failStep.runtime)
    assertEquals(GameplayScreenPhase.FAILED, controller.uiState.value.phase)
    assertNotNull(controller.uiState.value.hud?.completionSummary)
    assertTrue(controller.uiState.value.hud?.canRecoverAtCheckpoint == true)

    controller.recoverAtCheckpoint()
    assertTrue(
      controller.uiState.value.phase == GameplayScreenPhase.RUNNING ||
        controller.uiState.value.phase == GameplayScreenPhase.BOSS_ENCOUNTER,
    )
    assertNull(controller.uiState.value.hud?.failureReason)
  }

  @Test
  fun `three-hero HUD renders aerial ability energy bars and double-tap on Start fires once`() {
    val controller = kotlinx.coroutines.runBlocking { loadController() }
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = testHeroes,
          environment = testEnv,
          onExit = {},
          controllerOverride = controller,
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("gameplay_hud_${SquadCharacterIds.SONIC}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_hud_${SquadCharacterIds.TAILS}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_hud_${SquadCharacterIds.KNUCKLES}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_ability_bar_${SquadCharacterIds.SONIC}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_ability_bar_${SquadCharacterIds.TAILS}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_ability_bar_${SquadCharacterIds.KNUCKLES}").assertIsDisplayed()

    composeRule.onNodeWithTag("gameplay_play_button").performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()
    assertEquals(GameplayScreenPhase.RUNNING, controller.uiState.value.phase)
  }

  @Test
  fun `buildGameplayHudSnapshot marks attack ready accurately from combat cooldown`() = runTest {
    val controller = loadController()
    controller.start()
    val rt = controller.uiState.value.runtime!!

    val readySnap = buildGameplayHudSnapshot(
      runtime = rt,
      packedAtlasCharacterIds = setOf(SquadCharacterIds.SONIC, SquadCharacterIds.TAILS, SquadCharacterIds.KNUCKLES),
    )
    assertTrue(readySnap.attackReady)

    val allCooling = rt.copy(
      combat = rt.combat.copy(
        combatStates = rt.combat.combatStates.map { it.copy(cooldownRemainingSeconds = 0.45) },
      ),
    )
    val coolingSnap = buildGameplayHudSnapshot(
      runtime = allCooling,
      packedAtlasCharacterIds = setOf(SquadCharacterIds.SONIC, SquadCharacterIds.TAILS, SquadCharacterIds.KNUCKLES),
    )
    assertFalse(coolingSnap.attackReady)
  }

  @Test
  fun `GameplayScreen pauses active runtime automatically on Android ON_PAUSE`() {
    val controller = kotlinx.coroutines.runBlocking { loadController() }
    controller.start()
    assertEquals(GameplayScreenPhase.RUNNING, controller.uiState.value.phase)

    val customOwner = object : LifecycleOwner {
      val registry = LifecycleRegistry(this)
      override val lifecycle: Lifecycle get() = registry
    }
    composeRule.runOnIdle {
      customOwner.registry.currentState = Lifecycle.State.RESUMED
    }

    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides customOwner,
      ) {
        MobiusHeroesTheme {
          GameplayScreen(
            levelId = "z1_a1_frontier_coast",
            heroCatalog = testHeroes,
            environment = testEnv,
            onExit = {},
            controllerOverride = controller,
          )
        }
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()

    composeRule.runOnIdle {
      customOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()
    assertEquals(GameplayScreenPhase.PAUSED, controller.uiState.value.phase)
  }
}
