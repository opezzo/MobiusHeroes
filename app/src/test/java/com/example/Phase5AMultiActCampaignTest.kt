package com.example

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelLoadResult
import com.example.data.level.LevelRepositoryStageLoader
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.level.TerrainSegmentKind
import com.example.domain.simulation.GameplayRewardEvent
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.ViewportDimensions
import com.example.ui.gameplay.GameplayRuntimeController
import com.example.ui.gameplay.GameplayScreenPhase
import com.example.ui.gameplay.StageLandmarkKind
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HeroesScreen
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import kotlinx.coroutines.runBlocking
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
class Phase5AMultiActCampaignTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val placeholderRepo = PlaceholderMobiusRepository()
  private val testHeroes = placeholderRepo.getCharacters()
  private val testEnv = placeholderRepo.getEnvironments().first()
  private val testViewport = ViewportDimensions(widthPx = 1080f, heightPx = 720f)

  private fun createAssetRepository(): AssetLevelRepository {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val assetSource = object : LevelAssetTextSource {
      override fun listEntries(directoryPath: String): List<String> =
        context.assets.list(directoryPath)?.sorted() ?: emptyList()

      override fun readText(assetPath: String): String =
        context.assets.open(assetPath).bufferedReader().use { it.readText() }
    }
    return AssetLevelRepository(assetTextSource = assetSource)
  }

  private fun createLoader(): LevelRepositoryStageLoader =
    LevelRepositoryStageLoader(createAssetRepository())

  private fun withCustomStageLifecycle(
    runtime: PlayableStageRuntime,
    lifecycle: StageLifecycleState,
    x: Float = runtime.combat.stage.terrainSim.foundation.progression.positionX,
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
  fun `AssetLevelRepository discovers and validates all three Frontier Coast acts`() = runTest {
    val repo = createAssetRepository()
    val ids = repo.listAvailableLevelIds()

    assertTrue("Expected Act 1", "z1_a1_frontier_coast" in ids)
    assertTrue("Expected Act 2", "z1_a2_frontier_coast" in ids)
    assertTrue("Expected Act 3", "z1_a3_frontier_coast" in ids)

    listOf("z1_a1_frontier_coast", "z1_a2_frontier_coast", "z1_a3_frontier_coast").forEach { id ->
      val result = repo.loadLevel(id)
      assertTrue(
        "Expected $id to validate cleanly, got: $result",
        result is LevelLoadResult.Success,
      )
    }
  }

  @Test
  fun `Act 2 and Act 3 have distinct layouts, valid geometry, checkpoints, and proper goal wiring`() = runTest {
    val repo = createAssetRepository()
    val act1 = (repo.loadLevel("z1_a1_frontier_coast") as LevelLoadResult.Success).level
    val act2 = (repo.loadLevel("z1_a2_frontier_coast") as LevelLoadResult.Success).level
    val act3 = (repo.loadLevel("z1_a3_frontier_coast") as LevelLoadResult.Success).level

    // Distinct stage lengths and identities
    assertEquals("zone_1", act2.zoneId)
    assertEquals(2, act2.actNumber)
    assertEquals("zone_1", act3.zoneId)
    assertEquals(3, act3.actNumber)
    assertTrue("Act 2 should differ in length from Act 1", act2.dimensions.lengthUnits != act1.dimensions.lengthUnits)
    assertTrue("Act 3 should differ in length from Act 2", act3.dimensions.lengthUnits != act2.dimensions.lengthUnits)

    // Act 2 objects and non-boss traversal design
    assertTrue(act2.bossEncounters.isEmpty())
    val act2Types = act2.objects.map { it.type }.toSet()
    assertTrue("traversal.spring_up" in act2Types)
    assertTrue("traversal.dash_ring" in act2Types)
    assertTrue("traversal.zip_rail" in act2Types)
    assertTrue("traversal.breakable_wall" in act2Types)
    assertTrue("hazard.falling_rock" in act2Types)
    assertEquals(2, act2.objects.count { it.type == "progression.checkpoint_post" })
    val act2Goal = act2.objects.single { it.type == "progression.goal_signpost" }
    assertEquals("z1_a3_frontier_coast", act2Goal.properties.goal?.nextLevelId)

    // Zero X overlap between GAP and GROUND/SLOPE segments in Act 2 and Act 3
    listOf(act2, act3).forEach { level ->
      val uniqueIds = level.objects.map { it.id }.toSet()
      assertEquals("Duplicate object IDs in ${level.id}", level.objects.size, uniqueIds.size)

      val gaps = level.terrain.segments.filter { it.kind == TerrainSegmentKind.GAP }
      val solids = level.terrain.segments.filter {
        it.kind == TerrainSegmentKind.GROUND || it.kind == TerrainSegmentKind.SLOPE
      }
      gaps.forEach { gap ->
        solids.forEach { solid ->
          val overlaps = gap.startX < solid.endX && solid.startX < gap.endX
          assertFalse(
            "Gap ${gap.id} overlaps solid ${solid.id} in ${level.id}",
            overlaps,
          )
        }
      }
    }

    // Act 3 finale boss and zone_goal wiring
    assertEquals(1, act3.bossEncounters.size)
    val encounter = act3.bossEncounters.single()
    assertEquals("enc_z1_a3_scout_mech_finale", encounter.id)
    assertEquals("boss_coastal_scout_mech", encounter.bossId)
    assertTrue(encounter.isActFinale)
    assertEquals(2, act3.objects.count { it.type == "progression.checkpoint_post" })
    val act3Goal = act3.objects.single { it.type == "progression.goal_signpost" }
    assertEquals("zone_goal", act3Goal.properties.goal?.goalKind)
    assertEquals(encounter.id, act3Goal.properties.goal?.triggerBossEncounterId)
    assertNull(act3Goal.properties.goal?.nextLevelId)
  }

  @Test
  fun `Controller transitions Act 1 to Act 2 to Act 3 preserving progression and reward deduplication`() = runTest {
    val loader = createLoader()
    val controller = GameplayRuntimeController()

    assertTrue(controller.loadLevel("z1_a1_frontier_coast", loader, testViewport))
    val act1Runtime = controller.uiState.value.runtime!!
    assertEquals("z1_a2_frontier_coast", controller.uiState.value.hud!!.nextLevelId)
    assertFalse(controller.uiState.value.hud!!.isZoneComplete)

    // Seed a persistent reward & dedup key to confirm cross-act continuity
    val rewardKey = "test_persistent_act1_bonus"
    val rewardEvent = GameplayRewardEvent(
      rewardKey = rewardKey,
      sourceKind = "test",
      sourceId = "act1_bonus",
      ringsAwarded = 25,
      experienceAwarded = 120,
    )
    val (updatedLedger, claimOutcome) = act1Runtime.rewardLedger.claimOnce(rewardEvent)
    assertNotNull("Initial reward claim should succeed", claimOutcome.first)
    val seededRuntime = act1Runtime.copy(
      combat = act1Runtime.combat.copy(
        rewardLedger = updatedLedger,
        stage = act1Runtime.combat.stage.copy(
          permanentProgression = act1Runtime.permanentProgression.copy(
            completedLevelIds = setOf("z1_a1_frontier_coast"),
            collectedRewardTotals = mapOf("rings" to 25),
            earnedRewardTags = setOf("reward_z1_a1_clear"),
          ),
        ),
      ),
      oneShotDedupKeys = act1Runtime.oneShotDedupKeys + rewardKey,
      eventSequenceCounter = 42L,
    )
    controller.attachRuntime(seededRuntime)

    // Transition Act 1 -> Act 2
    assertTrue(controller.transitionToNextAct("z1_a2_frontier_coast", loader, testViewport))
    val act2State = controller.uiState.value
    val act2Runtime = requireNotNull(act2State.runtime)
    val act2Hud = requireNotNull(act2State.hud)
    assertEquals("z1_a2_frontier_coast", act2Runtime.levelRuntime.levelId)
    assertEquals("Act 2", act2Hud.actLabel)
    assertEquals("z1_a3_frontier_coast", act2Hud.nextLevelId)
    assertFalse(act2Hud.isZoneComplete)
    assertEquals(25, act2Runtime.rewardLedger.totalRingsEarned)
    assertEquals(120, act2Runtime.rewardLedger.totalExperienceEarned)
    assertTrue("z1_a1_frontier_coast" in act2Runtime.permanentProgression.completedLevelIds)
    assertTrue("reward_z1_a1_clear" in act2Runtime.permanentProgression.earnedRewardTags)
    assertTrue(rewardKey in act2Runtime.oneShotDedupKeys)
    assertTrue(act2Runtime.eventSequenceCounter >= 42L)
    assertEquals(2, act2Hud.totalCheckpoints)
    assertTrue(act2Hud.landmarks.any { it.kind == StageLandmarkKind.GOAL })
    assertFalse(act2Hud.hasBossEncounter)

    // Invalid transition surfaces error and keeps Act 2 intact
    assertFalse(controller.transitionToNextAct("nonexistent_act_99", loader, testViewport))
    assertNotNull(controller.uiState.value.transitionErrorMessage)
    assertEquals("z1_a2_frontier_coast", controller.uiState.value.runtime!!.levelRuntime.levelId)

    // Transition Act 2 -> Act 3
    assertTrue(controller.transitionToNextAct("z1_a3_frontier_coast", loader, testViewport))
    val act3State = controller.uiState.value
    val act3Runtime = requireNotNull(act3State.runtime)
    val act3Hud = requireNotNull(act3State.hud)
    assertEquals("z1_a3_frontier_coast", act3Runtime.levelRuntime.levelId)
    assertEquals("Act 3", act3Hud.actLabel)
    assertNull(act3Hud.nextLevelId)
    assertFalse("Zone should not be marked complete while still READY", act3Hud.isZoneComplete)
    assertTrue(act3Hud.hasBossEncounter)
    assertEquals(2, act3Hud.totalCheckpoints)
    assertNull(act3State.transitionErrorMessage)

    // Once Act 3 reaches ACT_COMPLETED, isZoneComplete becomes true
    controller.attachRuntime(
      withCustomStageLifecycle(act3Runtime, StageLifecycleState.ACT_COMPLETED),
    )
    assertTrue(requireNotNull(controller.uiState.value.hud).isZoneComplete)
    assertEquals(25, act3Runtime.rewardLedger.totalRingsEarned)
    assertTrue(rewardKey in act3Runtime.oneShotDedupKeys)

    // Duplicate reward claim across acts remains blocked
    val (_, dupOutcome) = act3Runtime.rewardLedger.claimOnce(rewardEvent)
    assertNull("Duplicate reward claim across acts must be ignored", dupOutcome.first)
  }

  @Test
  fun `Act 3 boss encounter triggers BOSS_ENCOUNTER with Coastal Scout Mech`() = runTest {
    val loader = createLoader()
    val controller = GameplayRuntimeController()
    assertTrue(controller.loadLevel("z1_a3_frontier_coast", loader, testViewport))
    controller.start()

    val runtime = controller.uiState.value.runtime!!
    val bossTriggerX = runtime.combat.stage.extendedCatalog.bossArenaTriggers.first().triggerX
    val nearBoss = withCustomStageLifecycle(
      runtime = runtime,
      lifecycle = StageLifecycleState.RUNNING,
      x = bossTriggerX - 8f,
    )
    controller.attachRuntime(nearBoss)

    // Advance forward into the boss trigger zone
    var enteredBoss = false
    repeat(30) {
      controller.advanceBySeconds(1.0 / 60.0)
      if (controller.uiState.value.phase == GameplayScreenPhase.BOSS_ENCOUNTER) {
        enteredBoss = true
        return@repeat
      }
    }
    assertTrue("Expected Act 3 to enter BOSS_ENCOUNTER", enteredBoss)
    val bossHud = controller.uiState.value.hud?.boss
    assertNotNull(bossHud)
    assertEquals("Coastal Scout Mech", bossHud!!.displayName)
    assertTrue(bossHud.maxHp > 0)
  }

  @Test
  fun `MobiusViewModel loads campaign catalog, gates locked acts, and completes Zone 1`() = runTest {
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(createAssetRepository())

    val initial = vm.uiState.value
    val zone1Acts = initial.actsForZone("zone_1")
    assertEquals(3, zone1Acts.size)
    assertEquals(listOf(1, 2, 3), zone1Acts.map { it.actNumber })
    assertTrue(initial.isLevelUnlocked("z1_a1_frontier_coast"))
    assertFalse(initial.isLevelUnlocked("z1_a2_frontier_coast"))
    assertFalse(initial.isLevelUnlocked("z1_a3_frontier_coast"))
    assertFalse(initial.isZoneCompleted("zone_1"))

    // Locked act cannot be launched directly
    vm.openGameplay("z1_a2_frontier_coast")
    assertNull(vm.uiState.value.activeGameplayLevelId)

    // Act 1 clear unlocks Act 2 (idempotent)
    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast")
    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast")
    assertTrue(vm.uiState.value.isLevelCompleted("z1_a1_frontier_coast"))
    assertTrue(vm.uiState.value.isLevelUnlocked("z1_a2_frontier_coast"))
    assertFalse(vm.uiState.value.isLevelUnlocked("z1_a3_frontier_coast"))
    assertFalse(vm.uiState.value.isZoneCompleted("zone_1"))

    // Now Act 2 can open
    vm.openGameplay("z1_a2_frontier_coast")
    assertEquals("z1_a2_frontier_coast", vm.uiState.value.activeGameplayLevelId)
    vm.closeGameplay()

    // Act 2 clear unlocks Act 3
    vm.recordActCompleted("z1_a2_frontier_coast", "zone_1", "z1_a3_frontier_coast")
    assertTrue(vm.uiState.value.isLevelUnlocked("z1_a3_frontier_coast"))
    assertFalse(vm.uiState.value.isZoneCompleted("zone_1"))

    // Act 3 clear completes Zone 1 at 100%
    vm.recordActCompleted("z1_a3_frontier_coast", "zone_1", null)
    assertTrue(vm.uiState.value.isLevelCompleted("z1_a3_frontier_coast"))
    assertTrue(vm.uiState.value.isZoneCompleted("zone_1"))
    val zone1 = vm.uiState.value.zones.first { it.id == "zone_1" }
    assertEquals(100, zone1.completionPercent)
  }

  @Test
  fun `GameplayScreen shows NEXT ACT on Act 1 clear and ZONE CLEAR on Act 3 clear`() {
    runBlocking {
      val loader = createLoader()
      val controller = GameplayRuntimeController()
      assertTrue(controller.loadLevel("z1_a1_frontier_coast", loader, testViewport))
      controller.attachRuntime(
        withCustomStageLifecycle(controller.uiState.value.runtime!!, StageLifecycleState.ACT_COMPLETED),
      )

      composeRule.mainClock.autoAdvance = false
      composeRule.setContent {
        MobiusHeroesTheme {
          GameplayScreen(
            levelId = "z1_a1_frontier_coast",
            heroCatalog = testHeroes,
            environment = testEnv,
            onExit = {},
            controllerOverride = controller,
            levelLoaderOverride = loader,
          )
        }
      }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.waitForIdle()

      composeRule.onNodeWithText("ACT CLEAR!").assertIsDisplayed()
      composeRule.onNodeWithTag("gameplay_next_act_button").assertIsDisplayed().assertIsEnabled()

      // Simulate Act 3 finale completion on the same screen
      assertTrue(controller.loadLevel("z1_a3_frontier_coast", loader, testViewport))
      controller.attachRuntime(
        withCustomStageLifecycle(controller.uiState.value.runtime!!, StageLifecycleState.ACT_COMPLETED),
      )
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.waitForIdle()

      composeRule.onNodeWithText("ZONE CLEAR!").assertIsDisplayed()
      composeRule.onNodeWithTag("gameplay_exit_button").assertTextContains("RETURN TO MAP")
    }
  }

  @Test
  fun `HeroesScreen renders Playable Acts strip with locked, unlocked, and zone-complete states`() = runTest {
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(createAssetRepository())
    vm.selectZone("zone_1")
    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast")

    val launched = mutableListOf<String>()
    composeRule.setContent {
      MobiusHeroesTheme {
        HeroesScreen(
          state = vm.uiState.value,
          onSelectZone = {},
          onExitZoneGrid = {},
          onSelectNode = {},
          onDiscoverSecrets = {},
          onOpenCombatPreview = { _, _, _, _ -> },
          onSetFactionGuideOpen = {},
          topPadding = PaddingValues(top = 0.dp),
          onPlayAct = { launched.add(it) },
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("zone_playable_acts_card").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_act_play_z1_a1_frontier_coast").assertIsEnabled()
    composeRule.onNodeWithTag("zone_act_play_z1_a2_frontier_coast").assertIsEnabled().performClick()
    composeRule.onNodeWithTag("zone_act_play_z1_a3_frontier_coast").assertIsNotEnabled()
    assertEquals(listOf("z1_a2_frontier_coast"), launched)
  }
}
