package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelRepositoryStageLoader
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.level.LevelDefinition
import com.example.domain.simulation.CharacterAttackPhase
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.SimulationCamera
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.simulation.WorldPoint
import com.example.ui.gameplay.GameplayAnimationResolver
import com.example.ui.gameplay.GameplayAudioCue
import com.example.ui.gameplay.GameplayAudioHook
import com.example.ui.gameplay.GameplayCameraMapper
import com.example.ui.gameplay.GameplayRuntimeController
import com.example.ui.gameplay.GameplayScreenPhase
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.TeamScreen
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4AGameplayPresentationTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun createFrontierCoastLoader(): LevelRepositoryStageLoader {
    val assetSource = object : LevelAssetTextSource {
      private fun resolveAssetFile(assetPath: String): File {
        val normalized = assetPath.trimStart('/')
        val candidates = listOf(
          File("src/main/assets/$normalized"),
          File("app/src/main/assets/$normalized"),
        )
        return candidates.firstOrNull { it.exists() }
          ?: throw java.io.FileNotFoundException("Missing test asset file: $assetPath")
      }

      override fun readText(assetPath: String): String = resolveAssetFile(assetPath).readText()

      override fun listEntries(directoryPath: String): List<String> {
        val dir = resolveAssetFile(directoryPath)
        return dir.list()?.sorted() ?: emptyList()
      }
    }
    return LevelRepositoryStageLoader(AssetLevelRepository(assetTextSource = assetSource))
  }

  private fun loadFrontierCoastLevel(): LevelDefinition {
    val outcome = kotlinx.coroutines.runBlocking {
      createFrontierCoastLoader().loadValidatedLevel("z1_a1_frontier_coast")
    }
    return (outcome as? com.example.domain.simulation.StageLevelLoadOutcome.Loaded)?.level
      ?: error("Failed to load Frontier Coast level: $outcome")
  }

  @Test
  fun cameraMapper_projectsStrictlyFromAuthoritativeCamera() {
    val cam = SimulationCamera(
      position = WorldPoint(x = 400f, y = 50f),
      viewport = ViewportDimensions(widthPx = 1000f, heightPx = 700f),
      pixelsPerWorldUnit = 1.5f,
      zoom = 1.0f,
    )

    val centerX = GameplayCameraMapper.worldToScreenX(cam, 400f, canvasWidthPx = 1000f)
    val aheadX = GameplayCameraMapper.worldToScreenX(cam, 500f, canvasWidthPx = 1000f)
    val baselineY = GameplayCameraMapper.worldToScreenY(cam, 50f, canvasHeightPx = 700f, verticalBaselineRatio = 0.72f)
    val elevatedY = GameplayCameraMapper.worldToScreenY(cam, 150f, canvasHeightPx = 700f, verticalBaselineRatio = 0.72f)

    assertEquals(500f, centerX, 0.001f)
    assertEquals(650f, aheadX, 0.001f)
    assertEquals(504f, baselineY, 0.001f)
    assertEquals(354f, elevatedY, 0.001f)
  }

  @Test
  fun animationResolver_mapsStatesToPackedSonicGameplayClips() {
    val manifest = SonicAnimationCatalog.manifest

    val running = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING,
    )
    val jumping = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING,
    )
    val attacking = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.ACTIVE, false, true, false, 1f, StageLifecycleState.RUNNING,
    )
    val hit = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, true, 0.8f, StageLifecycleState.RUNNING,
    )
    val lowHp = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 0.25f, StageLifecycleState.RUNNING,
    )
    val defeated = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, false, false, 0f, StageLifecycleState.RUNNING,
    )
    val victory = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.ACT_COMPLETED,
    )
    val paused = GameplayAnimationResolver.resolveClipId(
      CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.PAUSED,
    )

    assertEquals(SonicAnimationCatalog.CLIP_MISSION_RUN, running)
    assertEquals(SonicAnimationCatalog.CLIP_SHORT_JUMP, jumping)
    assertEquals(SonicAnimationCatalog.CLIP_ATK_H01_M1, attacking)
    assertEquals(SonicAnimationCatalog.CLIP_HIT_LIGHT, hit)
    assertEquals(SonicAnimationCatalog.CLIP_LOW_HEALTH, lowHp)
    assertEquals(SonicAnimationCatalog.CLIP_DEFEAT, defeated)
    assertEquals(SonicAnimationCatalog.CLIP_VICTORY, victory)
    assertEquals(SonicAnimationCatalog.CLIP_IDLE, paused)

    // Every resolved gameplay clip must be backed by a real packed atlas
    listOf(running, jumping, attacking, hit, lowHp, defeated, victory, paused).forEach { clip ->
      assertTrue("Expected packed Sonic clip: $clip", manifest.hasPackedAtlasFor(clip))
    }
  }

  @Test
  fun controller_loadsFrontierCoast_advances_handlesInput_pausesAndRestarts() = runTest {
    val dispatchedCues = mutableListOf<GameplayAudioCue>()
    val controller = GameplayRuntimeController(
      audioHook = GameplayAudioHook { cue -> dispatchedCues.add(cue) },
    )

    val loaded = controller.loadLevel(
      levelId = "z1_a1_frontier_coast",
      levelLoader = createFrontierCoastLoader(),
      viewport = ViewportDimensions(1080f, 720f),
    )
    assertTrue(loaded)
    assertEquals(GameplayScreenPhase.READY, controller.uiState.value.phase)
    assertNotNull(controller.uiState.value.hud)
    assertEquals(3, controller.uiState.value.hud!!.characters.size)

    // Start run
    controller.start()
    assertEquals(GameplayScreenPhase.RUNNING, controller.uiState.value.phase)

    // Advance several frames and verify authoritative progression + camera tracking
    val startX = controller.uiState.value.runtime!!.progressionX
    repeat(15) {
      controller.advanceByFrameNanos(16_666_667L)
    }
    val progressedX = controller.uiState.value.runtime!!.progressionX
    assertTrue("Expected forward progression ($progressedX > $startX)", progressedX > startX)
    val runtimeAfterAdvance = controller.uiState.value.runtime!!
    val cam = runtimeAfterAdvance.combat.stage.terrainSim.foundation.camera
    val lead = runtimeAfterAdvance.combat.stage.terrainSim.foundation.cameraLeadOffsetX
    val expectedCamX = cam.bounds?.let { bounds ->
      val halfW = cam.visibleWorldWidth * 0.5f
      (runtimeAfterAdvance.progressionX + lead).coerceIn(bounds.minX + halfW, bounds.maxX - halfW)
    } ?: (runtimeAfterAdvance.progressionX + lead)
    assertEquals(expectedCamX, cam.position.x, 0.01f)

    // Tap gesture -> jump event -> JUMP audio cue & VFX burst
    val baseNanos = 1_000_000_000L
    controller.onPointerDown(baseNanos)
    controller.onPointerUp(baseNanos + 60_000_000L) // 60ms quick tap
    controller.advanceByFrameNanos(16_666_667L)
    assertTrue(dispatchedCues.contains(GameplayAudioCue.JUMP))
    assertTrue(controller.uiState.value.vfxBursts.isNotEmpty())

    // Attack request -> ATTACK_SWING cue
    val attackResults = controller.requestAttack(slotIndex = 0)
    assertEquals(1, attackResults.size)
    assertTrue(dispatchedCues.contains(GameplayAudioCue.ATTACK_SWING))

    // Pause freezes simulation strictly
    controller.pause()
    assertEquals(GameplayScreenPhase.PAUSED, controller.uiState.value.phase)
    val pausedX = controller.uiState.value.runtime!!.progressionX
    repeat(10) { controller.advanceByFrameNanos(16_666_667L) }
    assertEquals(pausedX, controller.uiState.value.runtime!!.progressionX, 0.0001f)

    // Resume advances again
    controller.resume()
    assertEquals(GameplayScreenPhase.RUNNING, controller.uiState.value.phase)
    controller.advanceByFrameNanos(33_333_333L)
    assertTrue(controller.uiState.value.runtime!!.progressionX > pausedX)

    // Restart cleanly resets progression back to initial startX
    controller.restart()
    assertEquals(startX, controller.uiState.value.runtime!!.progressionX, 0.01f)
    assertTrue(controller.uiState.value.phase == GameplayScreenPhase.RUNNING)
  }

  @Test
  fun controller_invalidLevel_emitsExplicitErrorState() = runTest {
    val controller = GameplayRuntimeController()
    val loaded = controller.loadLevel(
      levelId = "nonexistent_stage_xyz",
      levelLoader = createFrontierCoastLoader(),
    )
    assertFalse(loaded)
    assertEquals(GameplayScreenPhase.ERROR, controller.uiState.value.phase)
    assertNotNull(controller.uiState.value.errorMessage)
  }

  @Test
  fun gameplayScreen_lifecycleControls_startPauseResumeExit() {
    val repo = PlaceholderMobiusRepository()
    val controller = GameplayRuntimeController()
    assertTrue(controller.initializeWithLevel(loadFrontierCoastLevel()))
    var exited = false

    // Drive frame clock manually while the continuous game loop is active
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = repo.getCharacters(),
          environment = repo.getEnvironments().first(),
          onExit = { exited = true },
          controllerOverride = controller,
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()

    // Starts in READY overlay
    composeRule.onNodeWithTag("gameplay_play_button").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.mainClock.advanceTimeBy(32L)

    // Active HUD visible with all 3 deployed characters
    composeRule.onNodeWithTag("gameplay_ring_count").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_progress_bar").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_hud_${SquadCharacterIds.SONIC}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_hud_${SquadCharacterIds.TAILS}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_hud_${SquadCharacterIds.KNUCKLES}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_attack_button").assertIsDisplayed()

    // Pause -> Resume -> Pause -> Exit
    composeRule.onNodeWithTag("gameplay_pause_button").performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.onNodeWithTag("gameplay_resume_button").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.onNodeWithTag("gameplay_pause_button").performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.onNodeWithTag("gameplay_exit_button").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeByFrame()

    assertTrue(exited)
  }

  @Test
  fun teamScreen_playStageButton_triggersGameplayEntry() {
    val viewModel = MobiusViewModel()
    var playClicked = false

    composeRule.setContent {
      MobiusHeroesTheme {
        TeamScreen(
          state = viewModel.uiState.value,
          onSelectEnvironment = {},
          onSetShowcaseMode = {},
          onToggleShowcaseCharacter = {},
          onAssignCombatSlot = { _, _ -> },
          onOpenStagePreview = {},
          onPlayStage = { playClicked = true },
          topPadding = PaddingValues(),
        )
      }
    }

    composeRule.onNodeWithTag("team_play_stage_button").assertIsDisplayed().performClick()
    assertTrue(playClicked)
  }
}
