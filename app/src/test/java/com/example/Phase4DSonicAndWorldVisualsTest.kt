package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelRepositoryStageLoader
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.KnucklesAnimationCatalog
import com.example.domain.animation.ProductionAssetRegistry
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.TailsAnimationCatalog
import com.example.domain.simulation.CharacterAttackPhase
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.JumpKind
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.ViewportDimensions
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.animation.SpriteAtlasValidationFailure
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.validateAndResolveClip
import com.example.ui.gameplay.GameplayAnimationResolver
import com.example.ui.gameplay.GameplayRuntimeController
import com.example.ui.gameplay.computeCharacterSpriteScale
import com.example.ui.screens.GameplayScreen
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h480dp-land")
class Phase4DSonicAndWorldVisualsTest {
  @get:Rule
  val composeRule = createComposeRule()

  private val phase4DSonicClips = mapOf(
    SonicAnimationCatalog.CLIP_SHORT_JUMP to Triple(2, 10, AnimationLoopMode.ONCE),
    SonicAnimationCatalog.CLIP_LONG_JUMP to Triple(2, 8, AnimationLoopMode.ONCE),
    SonicAnimationCatalog.CLIP_AIR_BURST to Triple(4, 14, AnimationLoopMode.ONCE),
    SonicAnimationCatalog.CLIP_LANDING to Triple(2, 12, AnimationLoopMode.ONCE),
    SonicAnimationCatalog.CLIP_ATK_H01_M1 to Triple(4, 14, AnimationLoopMode.ONCE),
    SonicAnimationCatalog.CLIP_HIT_LIGHT to Triple(4, 12, AnimationLoopMode.ONCE),
    SonicAnimationCatalog.CLIP_DEFEAT to Triple(4, 8, AnimationLoopMode.HOLD),
  )

  private val frontierCoastExtrasVisualIds = listOf(
    ProductionAssetRegistry.VIS_SLOPE_ASC,
    ProductionAssetRegistry.VIS_SLOPE_DESC,
    ProductionAssetRegistry.VIS_CLIFF_LEFT,
    ProductionAssetRegistry.VIS_CLIFF_RIGHT,
    ProductionAssetRegistry.VIS_WATER_SURFACE,
    ProductionAssetRegistry.VIS_WATER_DEEP,
    ProductionAssetRegistry.VIS_ZIP_RAIL_SEGMENT,
    ProductionAssetRegistry.VIS_ZIP_RAIL_ANCHOR,
    ProductionAssetRegistry.VIS_PROJECTILE_TURRET,
    ProductionAssetRegistry.VIS_PROJECTILE_ENEMY,
    ProductionAssetRegistry.VIS_PROJECTILE_BOSS,
  )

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

  @Test
  fun `Sonic completes all 11 gameplay states while preserving all 13 Wave 1 clips`() {
    val manifest = SonicAnimationCatalog.manifest

    // Wave 1 packed set remains intact at exact 13 approved clips
    assertEquals(13, SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS.size)
    for (wave1Id in SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS) {
      assertTrue("Wave 1 clip $wave1Id must remain packed", manifest.hasPackedAtlasFor(wave1Id))
    }

    // All 11 required gameplay states are now backed by packed multi-frame atlases
    assertEquals(11, SonicAnimationCatalog.GAMEPLAY_COMPLETE_CLIP_IDS.size)
    for (clipId in SonicAnimationCatalog.GAMEPLAY_COMPLETE_CLIP_IDS) {
      val clip = manifest.resolveClip(clipId)
      assertNotNull("Expected Sonic gameplay clip $clipId", clip)
      assertEquals("Clip $clipId must be PACKED_ATLAS", ClipArtStatus.PACKED_ATLAS, clip!!.artStatus)
      assertEquals(clip.frameCount, clip.frames.size)
      assertTrue("Clip $clipId must be multi-frame", clip.frameCount >= 2)
      assertTrue("Clip $clipId must have positive fps", clip.fps > 0)
    }

    // Verify exact Phase 4D metadata & atlas bounds
    for ((clipId, expected) in phase4DSonicClips) {
      val (expectedFrames, expectedFps, expectedLoop) = expected
      val clip = manifest.resolveClip(clipId)!!
      assertEquals("$clipId frameCount", expectedFrames, clip.frameCount)
      assertEquals("$clipId fps", expectedFps, clip.fps)
      assertEquals("$clipId loopMode", expectedLoop, clip.loopMode)
      val atlasName = manifest.resolveAtlasResourceName(clipId)
      assertTrue(
        "$clipId should belong to Phase 4D gameplay atlas (was $atlasName)",
        atlasName == SonicAnimationCatalog.ATLAS_GAMEPLAY_A_V1 ||
          atlasName == SonicAnimationCatalog.ATLAS_GAMEPLAY_B_V1,
      )
      for (rect in clip.frames) {
        assertTrue(rect.x >= 0 && rect.y >= 0 && rect.width > 0 && rect.height > 0)
        assertTrue(rect.x + rect.width <= SonicAnimationCatalog.GAMEPLAY_ATLAS_WIDTH_PX)
        assertTrue(rect.y + rect.height <= SonicAnimationCatalog.GAMEPLAY_ATLAS_HEIGHT_PX)
      }
    }

    // Remaining non-gameplay Sonic clips remain honestly marked unpacked
    assertFalse(manifest.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_BURNED))
    assertFalse(manifest.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_GUARD))
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
      validateAndResolveClip(manifest, SonicAnimationCatalog.CLIP_BURNED, null),
    )
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `Sonic Phase 4D atlases and fc_world_extras_atlas_v1 decode cleanly in native Skia`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manifest = SonicAnimationCatalog.manifest

    val atlasA = AndroidDrawableAtlasSource.decodeAtlasBitmap(context, SonicAnimationCatalog.ATLAS_GAMEPLAY_A_V1)
    val atlasB = AndroidDrawableAtlasSource.decodeAtlasBitmap(context, SonicAnimationCatalog.ATLAS_GAMEPLAY_B_V1)
    val extras = AndroidDrawableAtlasSource.decodeAtlasBitmap(context, ProductionAssetRegistry.ATLAS_FC_EXTRAS_V1)
    assertNotNull("sonic_gameplay_a_atlas_v1 must decode", atlasA)
    assertNotNull("sonic_gameplay_b_atlas_v1 must decode", atlasB)
    assertNotNull("fc_world_extras_atlas_v1 must decode", extras)

    val byName = mapOf(
      SonicAnimationCatalog.ATLAS_GAMEPLAY_A_V1 to atlasA!!.asAndroidBitmap(),
      SonicAnimationCatalog.ATLAS_GAMEPLAY_B_V1 to atlasB!!.asAndroidBitmap(),
      ProductionAssetRegistry.ATLAS_FC_EXTRAS_V1 to extras!!.asAndroidBitmap(),
    )

    // Verify all 22 new Sonic gameplay frames contain substantial opaque character pixels & zero overflow
    var totalSonicFrames = 0
    for (clipId in phase4DSonicClips.keys) {
      val clip = manifest.resolveClip(clipId)!!
      val bmp = byName[clip.atlasResourceName]!!
      assertEquals(SonicAnimationCatalog.GAMEPLAY_ATLAS_WIDTH_PX, bmp.width)
      assertEquals(SonicAnimationCatalog.GAMEPLAY_ATLAS_HEIGHT_PX, bmp.height)
      for ((idx, rect) in clip.frames.withIndex()) {
        var opaque = 0
        var y = rect.y
        while (y < rect.y + rect.height) {
          var x = rect.x
          while (x < rect.x + rect.width) {
            if (AndroidColor.alpha(bmp.getPixel(x, y)) > 180) opaque++
            x += 4
          }
          y += 4
        }
        assertTrue("$clipId[$idx] must contain opaque sprite pixels (found=$opaque)", opaque > 250)
        totalSonicFrames++
      }
    }
    assertEquals(22, totalSonicFrames)

    // Verify all 11 Frontier Coast extras sprites are registered, in-bounds, and populated
    val extrasBmp = byName[ProductionAssetRegistry.ATLAS_FC_EXTRAS_V1]!!
    assertEquals(ProductionAssetRegistry.ATLAS_FC_EXTRAS_W, extrasBmp.width)
    assertEquals(ProductionAssetRegistry.ATLAS_FC_EXTRAS_H, extrasBmp.height)
    for (visualId in frontierCoastExtrasVisualIds) {
      val spec = ProductionAssetRegistry.worldVisualFor(visualId)
      assertNotNull("Expected world visual $visualId", spec)
      assertTrue("$visualId must be production ready", spec!!.isProductionReady)
      val frame = spec.frames[0]
      assertTrue(frame.x >= 0 && frame.y >= 0 && frame.x + frame.width <= extrasBmp.width && frame.y + frame.height <= extrasBmp.height)
      var opaque = 0
      var y = frame.y
      while (y < frame.y + frame.height) {
        var x = frame.x
        while (x < frame.x + frame.width) {
          if (AndroidColor.alpha(extrasBmp.getPixel(x, y)) > 180) opaque++
          x += 4
        }
        y += 4
      }
      assertTrue("$visualId must contain substantial opaque pixels (found=$opaque)", opaque > 150)
    }

    // Verify ProductionAssetRegistry validates cleanly with zero errors
    val report = ProductionAssetRegistry.validateAll()
    assertFalse("Expected zero validation errors: ${report.diagnostics.filter { it.severity.name == "ERROR" }}", report.hasErrors)
  }

  @Test
  fun `resolver routes Air Burst and full squad states independently with calibrated proportions`() {
    // Sonic routes to distinct Phase 4D gameplay clips including Air Burst
    assertEquals(
      SonicAnimationCatalog.CLIP_IDLE,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.READY,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_MISSION_RUN,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_SHORT_JUMP,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING, JumpKind.SHORT,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_LONG_JUMP,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING, JumpKind.LONG,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_AIR_BURST,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY, true, true, false, 1f, StageLifecycleState.RUNNING, JumpKind.SHORT,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_LANDING,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING, null, isLanding = true,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_ATK_H01_M1,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.ACTIVE, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_HIT_LIGHT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, true, 0.7f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_LOW_HEALTH,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 0.25f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_DEFEAT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, false, false, 0f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_VICTORY,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.ACT_COMPLETED,
      ),
    )

    // Squad compatibility: Sonic, Tails, and Knuckles all retain independent packed aerial abilities
    assertEquals(
      TailsAnimationCatalog.CLIP_FLIGHT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.JUMP_ASCENDING, CharacterAttackPhase.READY, true, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_GLIDE,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY, true, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertTrue(CharacterSpriteRegistry.manifestFor(SquadCharacterIds.SONIC)!!.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_AIR_BURST))
    assertTrue(CharacterSpriteRegistry.manifestFor(SquadCharacterIds.TAILS)!!.hasPackedAtlasFor(TailsAnimationCatalog.CLIP_FLIGHT))
    assertTrue(CharacterSpriteRegistry.manifestFor(SquadCharacterIds.KNUCKLES)!!.hasPackedAtlasFor(KnucklesAnimationCatalog.CLIP_GLIDE))

    // Calibrated squad scale preserves canonical silhouette hierarchy with no jump height pop
    val sonicWave1Scale = computeCharacterSpriteScale(SquadCharacterIds.SONIC, SonicAnimationCatalog.CLIP_MISSION_RUN)
    val sonicBurstScale = computeCharacterSpriteScale(SquadCharacterIds.SONIC, SonicAnimationCatalog.CLIP_AIR_BURST)
    val knucklesScale = computeCharacterSpriteScale(SquadCharacterIds.KNUCKLES, KnucklesAnimationCatalog.CLIP_RUN)
    val tailsScale = computeCharacterSpriteScale(SquadCharacterIds.TAILS, TailsAnimationCatalog.CLIP_RUN)
    assertTrue("Padded Wave 1 cells should scale higher than tight-cropped frames", sonicWave1Scale > sonicBurstScale)
    assertTrue("Seasoned Sonic should stand at least as tall as Knuckles", sonicBurstScale >= knucklesScale)
    assertTrue("Knuckles should stand taller than compact Tails", knucklesScale > tailsScale)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `GameplayScreen renders all three heroes and Frontier Coast production layers with zero fallback badges`() = runTest {
    val repo = PlaceholderMobiusRepository()
    val controller = GameplayRuntimeController()
    assertTrue(
      controller.loadLevel(
        levelId = "z1_a1_frontier_coast",
        levelLoader = createFrontierCoastLoader(),
        viewport = ViewportDimensions(800f, 480f),
      ),
    )
    controller.start()
    repeat(6) { controller.advanceByFrameNanos(16_666_667L) }

    val env = repo.getEnvironments().first { it.id == ProductionAssetRegistry.ENV_COAST_ID }

    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      MobiusHeroesTheme {
        GameplayScreen(
          levelId = "z1_a1_frontier_coast",
          heroCatalog = repo.getCharacters(),
          environment = env,
          onExit = {},
          controllerOverride = controller,
          modifier = Modifier.requiredSize(width = 800.dp, height = 480.dp),
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.mainClock.advanceTimeByFrame()

    composeRule.onNodeWithTag("gameplay_character_${SquadCharacterIds.SONIC}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_character_${SquadCharacterIds.TAILS}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_character_${SquadCharacterIds.KNUCKLES}").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_fg_parallax_band_fg_palms").assertIsDisplayed()
    assertTrue(
      "Expected zero TEMP character fallback badges",
      composeRule.onAllNodesWithText("TEMP").fetchSemanticsNodes().isEmpty(),
    )
    assertTrue(
      "Expected zero ASSET FALLBACK badges",
      composeRule.onAllNodesWithText("ASSET FALLBACK").fetchSemanticsNodes().isEmpty(),
    )
  }
}
