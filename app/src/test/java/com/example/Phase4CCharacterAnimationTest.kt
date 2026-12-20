package com.example

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelRepositoryStageLoader
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.FrameRect
import com.example.domain.animation.KnucklesAnimationCatalog
import com.example.domain.animation.ProductionAssetRegistry
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.TailsAnimationCatalog
import com.example.domain.level.LevelDefinition
import com.example.domain.simulation.CharacterAttackPhase
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.JumpKind
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLevelLoadOutcome
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.ViewportDimensions
import com.example.ui.animation.LoadedSpriteAtlas
import com.example.ui.animation.SpriteAtlasValidationFailure
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.validateAndResolveClip
import com.example.ui.components.isRunningLocomotionClip
import com.example.ui.gameplay.GameplayAnimationResolver
import com.example.ui.gameplay.GameplayRuntimeController
import com.example.ui.gameplay.GameplayScreenPhase
import com.example.ui.screens.GameplayScreen
import com.example.ui.theme.MobiusHeroesTheme
import kotlinx.coroutines.runBlocking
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
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h480dp-land")
class Phase4CCharacterAnimationTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun resolveDrawableFile(fileName: String): File {
    val candidates = listOf(
      File("src/main/res/drawable-nodpi/$fileName"),
      File("app/src/main/res/drawable-nodpi/$fileName"),
    )
    return candidates.firstOrNull { it.exists() }
      ?: error("Missing drawable-nodpi resource: $fileName")
  }

  private fun rectsOverlap(a: FrameRect, b: FrameRect): Boolean =
    a.x < b.x + b.width && a.x + a.width > b.x && a.y < b.y + b.height && a.y + a.height > b.y

  private fun createFrontierCoastLoader(): LevelRepositoryStageLoader {
    val assetSource = object : LevelAssetTextSource {
      private fun resolveAssetFile(assetPath: String): File {
        val normalized = assetPath.trimStart('/')
        val candidates = listOf(
          File("src/main/assets/$normalized"),
          File("app/src/main/assets/$normalized"),
        )
        return candidates.firstOrNull { it.exists() }
          ?: throw FileNotFoundException("Missing test asset file: $assetPath")
      }

      override fun readText(assetPath: String): String = resolveAssetFile(assetPath).readText()

      override fun listEntries(directoryPath: String): List<String> =
        resolveAssetFile(directoryPath).list()?.sorted() ?: emptyList()
    }
    return LevelRepositoryStageLoader(AssetLevelRepository(assetTextSource = assetSource))
  }

  private fun loadFrontierCoastLevel(): LevelDefinition {
    val outcome = runBlocking {
      createFrontierCoastLoader().loadValidatedLevel("z1_a1_frontier_coast")
    }
    return (outcome as? StageLevelLoadOutcome.Loaded)?.level
      ?: error("Failed to load Frontier Coast level: $outcome")
  }

  @Test
  fun tailsAndKnuckles_allElevenStatesRegistered_multiFrame_andZeroPending() {
    val expectedTailsClips = mapOf(
      TailsAnimationCatalog.CLIP_IDLE to 4,
      TailsAnimationCatalog.CLIP_RUN to 4,
      TailsAnimationCatalog.CLIP_SHORT_JUMP to 2,
      TailsAnimationCatalog.CLIP_LONG_JUMP to 2,
      TailsAnimationCatalog.CLIP_FLIGHT to 3,
      TailsAnimationCatalog.CLIP_LANDING to 2,
      TailsAnimationCatalog.CLIP_ATTACK to 4,
      TailsAnimationCatalog.CLIP_HIT_REACT to 4,
      TailsAnimationCatalog.CLIP_LOW_HEALTH to 2,
      TailsAnimationCatalog.CLIP_DEFEAT to 2,
      TailsAnimationCatalog.CLIP_VICTORY to 2,
    )
    val expectedKnucklesClips = mapOf(
      KnucklesAnimationCatalog.CLIP_IDLE to 4,
      KnucklesAnimationCatalog.CLIP_RUN to 6,
      KnucklesAnimationCatalog.CLIP_SHORT_JUMP to 2,
      KnucklesAnimationCatalog.CLIP_LONG_JUMP to 2,
      KnucklesAnimationCatalog.CLIP_GLIDE to 4,
      KnucklesAnimationCatalog.CLIP_LANDING to 2,
      KnucklesAnimationCatalog.CLIP_ATTACK to 4,
      KnucklesAnimationCatalog.CLIP_HIT_REACT to 4,
      KnucklesAnimationCatalog.CLIP_LOW_HEALTH to 2,
      KnucklesAnimationCatalog.CLIP_DEFEAT to 2,
      KnucklesAnimationCatalog.CLIP_VICTORY to 2,
    )

    val tailsManifest = TailsAnimationCatalog.manifest
    assertTrue(tailsManifest.clips.none { it.artStatus == ClipArtStatus.PENDING_GENERATION })
    assertEquals(expectedTailsClips.size, tailsManifest.clips.size)
    expectedTailsClips.forEach { (clipId, count) ->
      val clip = tailsManifest.resolveClip(clipId)
      assertNotNull("Missing Tails clip $clipId", clip)
      assertEquals("Frame count mismatch for $clipId", count, clip!!.frameCount)
      assertTrue("Expected multi-frame clip for $clipId", clip.frameCount >= 2)
      assertEquals(count, clip.frames.size)
      assertTrue(tailsManifest.hasPackedAtlasFor(clipId))
    }

    val knucklesManifest = KnucklesAnimationCatalog.manifest
    assertTrue(knucklesManifest.clips.none { it.artStatus == ClipArtStatus.PENDING_GENERATION })
    assertEquals(expectedKnucklesClips.size, knucklesManifest.clips.size)
    expectedKnucklesClips.forEach { (clipId, count) ->
      val clip = knucklesManifest.resolveClip(clipId)
      assertNotNull("Missing Knuckles clip $clipId", clip)
      assertEquals("Frame count mismatch for $clipId", count, clip!!.frameCount)
      assertTrue("Expected multi-frame clip for $clipId", clip.frameCount >= 2)
      assertEquals(count, clip.frames.size)
      assertTrue(knucklesManifest.hasPackedAtlasFor(clipId))
    }

    // Backwards-compatible jump aliases still resolve cleanly
    assertEquals(TailsAnimationCatalog.CLIP_SHORT_JUMP, tailsManifest.resolveClip(TailsAnimationCatalog.ALIAS_JUMP)?.clipId)
    assertEquals(KnucklesAnimationCatalog.CLIP_SHORT_JUMP, knucklesManifest.resolveClip(KnucklesAnimationCatalog.ALIAS_JUMP)?.clipId)
  }

  @Test
  fun multiFrameAtlasPngs_exist_matchBounds_andHaveVariedActionAppropriateFps() {
    val files = listOf(
      "tails_anim_a_atlas_v1.png",
      "tails_anim_b_atlas_v1.png",
      "knuckles_anim_a_atlas_v1.png",
      "knuckles_anim_b_atlas_v1.png",
    )
    files.forEach { name ->
      val f = resolveDrawableFile(name)
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(f.absolutePath, opts)
      assertEquals("Width mismatch for $name", 1376, opts.outWidth)
      assertEquals("Height mismatch for $name", 768, opts.outHeight)
    }

    // Varied action-appropriate playback speeds (not all identical!)
    val tailsFps = TailsAnimationCatalog.manifest.clips.map { it.fps }.toSet()
    val knucklesFps = KnucklesAnimationCatalog.manifest.clips.map { it.fps }.toSet()
    assertTrue("Expected varied Tails FPS timings, got $tailsFps", tailsFps.size >= 4)
    assertTrue("Expected varied Knuckles FPS timings, got $knucklesFps", knucklesFps.size >= 4)

    // Non-overlapping frame bounds within each sheet
    for (manifest in listOf(TailsAnimationCatalog.manifest, KnucklesAnimationCatalog.manifest)) {
      val grouped = manifest.clips.groupBy { it.atlasResourceName ?: manifest.atlasResourceName }
      for ((sheet, clips) in grouped) {
        val rects = clips.flatMap { c -> c.frames.map { c.clipId to it } }
        for (i in rects.indices) {
          val (idA, rA) = rects[i]
          assertTrue("$idA out of bounds on $sheet: $rA", rA.x >= 0 && rA.y >= 0 && rA.x + rA.width <= 1376 && rA.y + rA.height <= 768)
          for (j in i + 1 until rects.size) {
            val (idB, rB) = rects[j]
            assertFalse("Overlap on $sheet between $idA ($rA) and $idB ($rB)", rectsOverlap(rA, rB))
          }
        }
      }
    }
  }

  @Test
  fun playbackTiming_loopOnceAndHoldBehaveCorrectly() {
    val tailsRun = TailsAnimationCatalog.manifest.resolveClip(TailsAnimationCatalog.CLIP_RUN)!!
    assertEquals(AnimationLoopMode.LOOP, tailsRun.loopMode)
    assertEquals(0, tailsRun.frameIndexAt(0L))
    assertEquals(1, tailsRun.frameIndexAt(100L))
    assertEquals(0, tailsRun.frameIndexAt(400L)) // wraps around 4 frames @ 12 fps

    val tailsFlight = TailsAnimationCatalog.manifest.resolveClip(TailsAnimationCatalog.CLIP_FLIGHT)!!
    assertEquals(AnimationLoopMode.LOOP, tailsFlight.loopMode)
    assertEquals(3, tailsFlight.frameCount)
    assertTrue(tailsFlight.fps > TailsAnimationCatalog.manifest.resolveClip(TailsAnimationCatalog.CLIP_IDLE)!!.fps)

    val knucklesDefeat = KnucklesAnimationCatalog.manifest.resolveClip(KnucklesAnimationCatalog.CLIP_DEFEAT)!!
    assertEquals(AnimationLoopMode.HOLD, knucklesDefeat.loopMode)
    assertEquals(0, knucklesDefeat.frameIndexAt(0L))
    assertEquals(1, knucklesDefeat.frameIndexAt(500L))
    assertEquals(1, knucklesDefeat.frameIndexAt(5_000L)) // stays slumped

    val tailsAttack = TailsAnimationCatalog.manifest.resolveClip(TailsAnimationCatalog.CLIP_ATTACK)!!
    assertEquals(AnimationLoopMode.ONCE, tailsAttack.loopMode)
    assertEquals(3, tailsAttack.frameIndexAt(1_000L)) // clamps to final frame
  }

  @Test
  fun independentThreeCharacterAnimationResolution_coversAllCoreStates() {
    // Flight / Glide / Air Burst distinct character-specific routing
    assertEquals(
      TailsAnimationCatalog.CLIP_FLIGHT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY,
        isAbilityActive = true, isAlive = true, isInvulnerable = false, hpFraction = 1f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_GLIDE,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY,
        isAbilityActive = true, isAlive = true, isInvulnerable = false, hpFraction = 1f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_AIR_BURST,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY,
        isAbilityActive = true, isAlive = true, isInvulnerable = false, hpFraction = 1f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )

    // Short jump vs Long jump vs Landing recovery
    assertEquals(
      TailsAnimationCatalog.CLIP_SHORT_JUMP,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY,
        false, true, false, 1f, StageLifecycleState.RUNNING, jumpKind = JumpKind.SHORT,
      ),
    )
    assertEquals(
      TailsAnimationCatalog.CLIP_LONG_JUMP,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY,
        false, true, false, 1f, StageLifecycleState.RUNNING, jumpKind = JumpKind.LONG,
      ),
    )
    assertEquals(
      TailsAnimationCatalog.CLIP_LANDING,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, true, false, 1f, StageLifecycleState.RUNNING, isLanding = true,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_SHORT_JUMP,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY,
        false, true, false, 1f, StageLifecycleState.RUNNING, jumpKind = JumpKind.SHORT,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_LONG_JUMP,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY,
        false, true, false, 1f, StageLifecycleState.RUNNING, jumpKind = JumpKind.LONG,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_LANDING,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, true, false, 1f, StageLifecycleState.RUNNING, isLanding = true,
      ),
    )

    // Hit react, low health, defeat
    assertEquals(
      TailsAnimationCatalog.CLIP_HIT_REACT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, true, isInvulnerable = true, hpFraction = 0.8f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_HIT_REACT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, true, isInvulnerable = true, hpFraction = 0.8f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      TailsAnimationCatalog.CLIP_LOW_HEALTH,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, true, false, hpFraction = 0.25f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_LOW_HEALTH,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, true, false, hpFraction = 0.25f, lifecycleState = StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      TailsAnimationCatalog.CLIP_DEFEAT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, isAlive = false, false, 0f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_DEFEAT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY,
        false, isAlive = false, false, 0f, StageLifecycleState.RUNNING,
      ),
    )

    // Running locomotion detection covers all 3 squad members
    assertTrue(isRunningLocomotionClip(SonicAnimationCatalog.CLIP_MISSION_RUN))
    assertTrue(isRunningLocomotionClip(TailsAnimationCatalog.CLIP_RUN))
    assertTrue(isRunningLocomotionClip(KnucklesAnimationCatalog.CLIP_RUN))
    assertFalse(isRunningLocomotionClip(TailsAnimationCatalog.CLIP_IDLE))
  }

  @Test
  fun missingClipDiagnostics_reportStructuredErrorsWithoutCrashing() {
    val stubAtlas = LoadedSpriteAtlas(
      resourceName = TailsAnimationCatalog.ATLAS_ANIM_A_V1,
      bitmap = Bitmap.createBitmap(1376, 768, Bitmap.Config.ARGB_8888).asImageBitmap(),
    )
    val missingClip = validateAndResolveClip(TailsAnimationCatalog.manifest, "tails_unknown_move", stubAtlas)
    assertEquals(SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_CLIP), missingClip)

    val validFlight = validateAndResolveClip(TailsAnimationCatalog.manifest, TailsAnimationCatalog.CLIP_FLIGHT, stubAtlas)
    assertTrue(validFlight is SpriteClipResolution.Ready)
  }

  @Test
  fun frontierCoastForegroundPalms_registered_ordered_andTransparentCenter() {
    val layers = ProductionAssetRegistry.parallaxLayersFor(ProductionAssetRegistry.ENV_COAST_ID)
    assertEquals(3, layers.size)
    assertEquals(listOf("band_sky_clouds", "band_coast_vista", "band_fg_palms"), layers.map { it.layerId })
    assertEquals(listOf(-100, -30, 40), layers.map { it.depthOrder })

    val fg = layers.last()
    assertTrue("band_fg_palms must be production-ready", fg.isProductionReady)
    assertEquals(ProductionAssetRegistry.IMG_COAST_FG_PALMS, fg.drawableResourceName)
    assertEquals(ClipArtStatus.PACKED_ATLAS, fg.artStatus)
    assertTrue(fg.mirrorAlternateTiles)
    assertTrue(fg.scrollFactorX > layers[1].scrollFactorX)

    // Verify transparent middle gameplay corridor on actual bundled PNG
    val fgFile = resolveDrawableFile("img_env_coast_fg_palms.png")
    val bmp = BitmapFactory.decodeFile(fgFile.absolutePath)
    assertNotNull("Failed to decode img_env_coast_fg_palms.png", bmp)
    assertEquals(1376, bmp.width)
    assertEquals(768, bmp.height)

    var clearPx = 0
    val yStart = (bmp.height * 0.30f).toInt()
    val yEnd = (bmp.height * 0.72f).toInt()
    val totalPx = (yEnd - yStart) * bmp.width
    for (y in yStart until yEnd) {
      for (x in 0 until bmp.width) {
        if ((bmp.getPixel(x, y) ushr 24) == 0) clearPx++
      }
    }
    val clearRatio = clearPx.toFloat() / totalPx.toFloat()
    assertTrue("Foreground palm center corridor must stay clear (got $clearRatio)", clearRatio >= 0.85f)
    bmp.recycle()
  }

  @Test
  fun environmentalAnimationAndRuntime_validatesCleanlyWithAllThreeHeroes() = runTest {
    val report = ProductionAssetRegistry.validateAll()
    assertFalse("Asset validation must report zero errors: ${report.diagnostics}", report.hasErrors)

    val ring = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_RING)!!
    assertEquals(2, ring.frames.size)
    assertTrue(ring.frameAt(0.0) != ring.frameAt(0.2))

    val controller = GameplayRuntimeController()
    assertTrue(controller.loadLevel("z1_a1_frontier_coast", createFrontierCoastLoader(), ViewportDimensions(1080f, 720f)))
    controller.start()
    repeat(8) { controller.advanceByFrameNanos(16_666_667L) }

    val chars = controller.uiState.value.hud!!.characters
    assertEquals(3, chars.size)
    chars.forEach { ch ->
      assertTrue("Expected packed clip for ${ch.characterId}:${ch.clipId}", ch.isUsingPackedAtlas)
    }
  }

  @Test
  fun gameplayScreen_rendersForegroundPalmsAndMaintainsControls() {
    val repo = PlaceholderMobiusRepository()
    val controller = GameplayRuntimeController()
    assertTrue(controller.initializeWithLevel(loadFrontierCoastLevel()))

    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = repo.getCharacters(),
          environment = repo.getEnvironments().first(),
          onExit = {},
          controllerOverride = controller,
          modifier = Modifier.requiredSize(width = 800.dp, height = 480.dp),
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.mainClock.advanceTimeByFrame()

    assertEquals(GameplayScreenPhase.READY, controller.uiState.value.phase)
    composeRule.onNodeWithTag("gameplay_fg_parallax_band_fg_palms").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_play_button").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.mainClock.advanceTimeBy(32L)
    assertEquals(GameplayScreenPhase.RUNNING, controller.uiState.value.phase)
    composeRule.onNodeWithTag("gameplay_fg_parallax_band_fg_palms").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_character_${SquadCharacterIds.SONIC}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_character_${SquadCharacterIds.TAILS}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_character_${SquadCharacterIds.KNUCKLES}").assertIsDisplayed()
  }
}
