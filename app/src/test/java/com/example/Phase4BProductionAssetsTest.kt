package com.example

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelRepositoryStageLoader
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.AnimationCategory
import com.example.domain.animation.AnimationClipSpec
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.FrameRect
import com.example.domain.animation.KnucklesAnimationCatalog
import com.example.domain.animation.ProductionAssetRegistry
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.TailsAnimationCatalog
import com.example.domain.level.LevelDefinition
import com.example.domain.simulation.CharacterAttackPhase
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLevelLoadOutcome
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.ViewportDimensions
import com.example.ui.animation.LoadedSpriteAtlas
import com.example.ui.animation.SpriteAtlasValidationFailure
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.validateAndResolveClip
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4BProductionAssetsTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun resolveDrawableFile(fileName: String): File {
    val candidates = listOf(
      File("src/main/res/drawable-nodpi/$fileName"),
      File("app/src/main/res/drawable-nodpi/$fileName"),
      File("src/main/res/drawable/$fileName"),
      File("app/src/main/res/drawable/$fileName"),
    )
    return candidates.firstOrNull { it.exists() }
      ?: error("Missing drawable resource file: $fileName")
  }

  private fun readPngDimensions(file: File): Pair<Int, Int> {
    val bytes = file.readBytes()
    assertTrue("PNG too small: ${file.name}", bytes.size >= 24)
    val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    for (i in signature.indices) {
      assertEquals("Invalid PNG signature in ${file.name}", signature[i], bytes[i])
    }
    val buf = ByteBuffer.wrap(bytes, 16, 8).order(ByteOrder.BIG_ENDIAN)
    return buf.int to buf.int
  }

  private fun rectsOverlap(a: FrameRect, b: FrameRect): Boolean {
    val aRight = a.x + a.width
    val aBottom = a.y + a.height
    val bRight = b.x + b.width
    val bBottom = b.y + b.height
    return a.x < bRight && aRight > b.x && a.y < bBottom && aBottom > b.y
  }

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

      override fun listEntries(directoryPath: String): List<String> {
        val dir = resolveAssetFile(directoryPath)
        return dir.list()?.sorted() ?: emptyList()
      }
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
  fun registryValidateAll_zeroErrors_allCharactersAndPendingAssetsExplicit() {
    val report = ProductionAssetRegistry.validateAll()
    assertFalse(
      "Unexpected asset validation errors: ${report.diagnostics.filter { it.severity == com.example.domain.animation.ProductionAssetDiagnostic.DiagnosticSeverity.ERROR }}",
      report.hasErrors,
    )

    // All three deployed squad characters are registered in the single CharacterSpriteRegistry
    assertTrue(SquadCharacterIds.SONIC in report.registeredCharacterIds)
    assertTrue(SquadCharacterIds.TAILS in report.registeredCharacterIds)
    assertTrue(SquadCharacterIds.KNUCKLES in report.registeredCharacterIds)

    // Frontier Coast environment and all expected world/enemy/boss visual IDs are registered
    assertTrue(ProductionAssetRegistry.ENV_COAST_ID in report.registeredEnvironmentIds)
    val expectedWorldVisuals = listOf(
      ProductionAssetRegistry.VIS_SPRING_UP,
      ProductionAssetRegistry.VIS_SPRING_DIAGONAL,
      ProductionAssetRegistry.VIS_DASH_RING,
      ProductionAssetRegistry.VIS_SPEED_BOOSTER,
      ProductionAssetRegistry.VIS_SPIKES,
      ProductionAssetRegistry.VIS_CHECKPOINT_OFF,
      ProductionAssetRegistry.VIS_CHECKPOINT_ON,
      ProductionAssetRegistry.VIS_GOAL_SIGNPOST,
      ProductionAssetRegistry.VIS_RING,
      ProductionAssetRegistry.VIS_CHAOS_SHARD,
      ProductionAssetRegistry.VIS_BREAKABLE_WALL,
      ProductionAssetRegistry.VIS_FALLING_ROCK,
      ProductionAssetRegistry.VIS_BRIDGE_PLANK,
      ProductionAssetRegistry.VIS_PLATFORM_LEDGE,
      ProductionAssetRegistry.VIS_GROUND_TILE,
      ProductionAssetRegistry.VIS_ENEMY_CRAB,
      ProductionAssetRegistry.VIS_ENEMY_BEETLE,
      ProductionAssetRegistry.VIS_ENEMY_HOVER_DRONE,
      ProductionAssetRegistry.VIS_ENEMY_TURRET,
      ProductionAssetRegistry.VIS_BOSS_SCOUT_MECH_IDLE,
      ProductionAssetRegistry.VIS_BOSS_SCOUT_MECH_ATTACK,
    )
    expectedWorldVisuals.forEach { id ->
      assertTrue("Expected registered visual ID: $id", id in report.registeredWorldVisualIds)
    }

    // Phase 4C completed band_fg_palms and Tails/Knuckles reaction, low-health, and defeat states
    val pendingIds = report.pendingAssets.map { it.assetId }.toSet()
    assertFalse("${ProductionAssetRegistry.ENV_COAST_ID}:band_fg_palms" in pendingIds)
    assertFalse("${TailsAnimationCatalog.CHARACTER_ID}:${TailsAnimationCatalog.CLIP_HIT_REACT}" in pendingIds)
    assertFalse("${TailsAnimationCatalog.CHARACTER_ID}:${TailsAnimationCatalog.CLIP_LOW_HEALTH}" in pendingIds)
    assertFalse("${TailsAnimationCatalog.CHARACTER_ID}:${TailsAnimationCatalog.CLIP_DEFEAT}" in pendingIds)
    assertFalse("${KnucklesAnimationCatalog.CHARACTER_ID}:${KnucklesAnimationCatalog.CLIP_HIT_REACT}" in pendingIds)
    assertFalse("${KnucklesAnimationCatalog.CHARACTER_ID}:${KnucklesAnimationCatalog.CLIP_LOW_HEALTH}" in pendingIds)
    assertFalse("${KnucklesAnimationCatalog.CHARACTER_ID}:${KnucklesAnimationCatalog.CLIP_DEFEAT}" in pendingIds)
  }

  @Test
  fun bundledAtlasFiles_existAndMatchDeclaredDimensions() {
    val expectedPngs = listOf(
      Triple("tails_core_atlas_v1.png", TailsAnimationCatalog.ATLAS_WIDTH_PX, TailsAnimationCatalog.ATLAS_HEIGHT_PX),
      Triple("knuckles_core_atlas_v1.png", KnucklesAnimationCatalog.ATLAS_WIDTH_PX, KnucklesAnimationCatalog.ATLAS_HEIGHT_PX),
      Triple("fc_objects_atlas_v1.png", ProductionAssetRegistry.ATLAS_FC_OBJECTS_W, ProductionAssetRegistry.ATLAS_FC_OBJECTS_H),
      Triple("fc_enemies_boss_atlas_v1.png", ProductionAssetRegistry.ATLAS_FC_ENEMIES_BOSS_W, ProductionAssetRegistry.ATLAS_FC_ENEMIES_BOSS_H),
    )
    expectedPngs.forEach { (fileName, expectedW, expectedH) ->
      val file = resolveDrawableFile(fileName)
      assertTrue("Empty atlas file: $fileName", file.length() > 10_000L)
      val (actualW, actualH) = readPngDimensions(file)
      assertEquals("Width mismatch for $fileName", expectedW, actualW)
      assertEquals("Height mismatch for $fileName", expectedH, actualH)
    }

    val skyBackdrop = resolveDrawableFile("img_env_coast_sky_distant.jpg")
    val vistaBackdrop = resolveDrawableFile("img_env_coast_parallax.jpg")
    assertTrue("Empty distant sky backdrop", skyBackdrop.length() > 10_000L)
    assertTrue("Empty coastal vista backdrop", vistaBackdrop.length() > 10_000L)
  }

  @Test
  fun tailsAndKnucklesManifests_haveNonOverlappingInBoundsFrames_andHonestPendingFlags() {
    val catalogs = listOf(
      Triple(TailsAnimationCatalog.manifest, TailsAnimationCatalog.ATLAS_DIMENSIONS, TailsAnimationCatalog.PACKED_CLIP_IDS),
      Triple(KnucklesAnimationCatalog.manifest, KnucklesAnimationCatalog.ATLAS_DIMENSIONS, KnucklesAnimationCatalog.PACKED_CLIP_IDS),
    )

    for ((manifest, atlasDimsMap, expectedPackedIds) in catalogs) {
      val packedRectsByAtlas = mutableMapOf<String, MutableList<Pair<String, FrameRect>>>()

      for (clipId in expectedPackedIds) {
        assertTrue(
          "Expected hasPackedAtlasFor($clipId) == true for ${manifest.characterId}",
          manifest.hasPackedAtlasFor(clipId),
        )
        val clip = manifest.resolveClip(clipId)
        assertNotNull("Missing clip $clipId", clip)
        assertEquals(clip!!.frameCount, clip.frames.size)
        val resName = clip.atlasResourceName ?: manifest.atlasResourceName ?: error("Missing atlas resource for $clipId")
        val (atlasW, atlasH) = atlasDimsMap[resName] ?: error("Unknown atlas $resName")
        val list = packedRectsByAtlas.getOrPut(resName) { mutableListOf() }
        clip.frames.forEach { rect ->
          assertTrue("Non-positive rect $rect in $clipId", rect.width > 0 && rect.height > 0)
          assertTrue(
            "Out-of-bounds rect $rect in $clipId for $resName ${atlasW}x$atlasH",
            rect.x >= 0 && rect.y >= 0 && rect.x + rect.width <= atlasW && rect.y + rect.height <= atlasH,
          )
          list.add(clipId to rect)
        }
      }

      // Every packed frame inside each atlas must occupy its own non-overlapping region
      for ((atlasName, packedRects) in packedRectsByAtlas) {
        for (i in packedRects.indices) {
          for (j in i + 1 until packedRects.size) {
            val (idA, rectA) = packedRects[i]
            val (idB, rectB) = packedRects[j]
            assertFalse(
              "Overlapping rects between $idA ($rectA) and $idB ($rectB) in $atlasName",
              rectsOverlap(rectA, rectB),
            )
          }
        }
      }

      // Pending clips must return false honestly
      manifest.clips
        .filter { it.artStatus == ClipArtStatus.PENDING_GENERATION }
        .forEach { pending ->
          assertFalse(
            "Pending clip ${pending.clipId} must not report packed atlas",
            manifest.hasPackedAtlasFor(pending.clipId),
          )
        }
    }
  }

  @Test
  fun environmentParallaxLayers_sortedByDepthOrder() {
    val layers = ProductionAssetRegistry.parallaxLayersFor(ProductionAssetRegistry.ENV_COAST_ID)
    assertEquals(3, layers.size)
    assertEquals(listOf("band_sky_clouds", "band_coast_vista", "band_fg_palms"), layers.map { it.layerId })
    assertEquals(listOf(-100, -30, 40), layers.map { it.depthOrder })
    assertTrue(layers[0].isProductionReady)
    assertTrue(layers[1].isProductionReady)
    assertTrue(layers[2].isProductionReady)
    assertEquals(ClipArtStatus.PACKED_ATLAS, layers[2].artStatus)

    // Unknown environment returns empty list safely
    assertTrue(ProductionAssetRegistry.parallaxLayersFor("env_unknown_zone").isEmpty())
  }

  @Test
  fun worldEnemyAndBossLookups_resolveCorrectly_andHandleMissingIdsSafely() {
    // World object lookup + ring spin frame cycling
    val ringSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_RING)
    assertNotNull(ringSpec)
    assertEquals(2, ringSpec!!.frames.size)
    assertEquals(ringSpec.frames[0], ringSpec.frameAt(0.0))
    assertEquals(ringSpec.frames[1], ringSpec.frameAt(0.2))
    assertNull(ProductionAssetRegistry.worldVisualFor("fc.nonexistent_prop"))

    // Enemy archetypes resolve distinct packed sprites oriented left
    val crab = ProductionAssetRegistry.enemyVisualForArchetype("crab_badnik")
    val beetle = ProductionAssetRegistry.enemyVisualForArchetype("armor_beetle")
    val drone = ProductionAssetRegistry.enemyVisualForArchetype("hover_drone")
    val turret = ProductionAssetRegistry.enemyVisualForArchetype("turret_badnik")
    assertEquals(ProductionAssetRegistry.VIS_ENEMY_CRAB, crab?.visualId)
    assertEquals(ProductionAssetRegistry.VIS_ENEMY_BEETLE, beetle?.visualId)
    assertEquals(ProductionAssetRegistry.VIS_ENEMY_HOVER_DRONE, drone?.visualId)
    assertEquals(ProductionAssetRegistry.VIS_ENEMY_TURRET, turret?.visualId)
    assertTrue(crab!!.flipHorizontal)
    assertTrue(drone!!.flipHorizontal)

    // Boss idle vs attack/telegraph are distinct from each other and from regular enemies
    val bossIdle = ProductionAssetRegistry.bossVisualFor("boss_coastal_scout_mech", isAttackOrTelegraph = false)
    val bossAttack = ProductionAssetRegistry.bossVisualFor("boss_coastal_scout_mech", isAttackOrTelegraph = true)
    assertEquals(ProductionAssetRegistry.VIS_BOSS_SCOUT_MECH_IDLE, bossIdle?.visualId)
    assertEquals(ProductionAssetRegistry.VIS_BOSS_SCOUT_MECH_ATTACK, bossAttack?.visualId)
    assertTrue(bossIdle!!.frames.first() != bossAttack!!.frames.first())
    assertTrue(bossIdle.frames.first() != crab.frames.first())
  }

  @Test
  fun validateAndResolveClip_reportsStructuredFailuresOnInvalidInputs() {
    val stubAtlas = LoadedSpriteAtlas(
      resourceName = TailsAnimationCatalog.ATLAS_CORE_V1,
      bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).asImageBitmap(),
    )

    // 1. Missing manifest
    val missingManifest = validateAndResolveClip(null, "tails_idle", stubAtlas)
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_MANIFEST),
      missingManifest,
    )

    // 2. Missing clip
    val missingClip = validateAndResolveClip(TailsAnimationCatalog.manifest, "does_not_exist", stubAtlas)
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_CLIP),
      missingClip,
    )

    // 3. Pending unpacked clip (verified against synthetic pending manifest since all 11 Tails states are now packed)
    val pendingManifest = CharacterSpriteManifest(
      characterId = "test_hero",
      atlasResourceName = TailsAnimationCatalog.ATLAS_CORE_V1,
      basePaletteHex = 0xFF000000L,
      glassCoreHex = 0xFF000000L,
      glassRimHex = 0xFF000000L,
      glassDeepHex = 0xFF000000L,
      glassAccentHex = 0xFF000000L,
      clips = listOf(
        AnimationClipSpec(
          clipId = "unpacked_clip",
          displayName = "Unpacked",
          category = AnimationCategory.REACTION,
          frameCount = 4,
          fps = 12,
          loopMode = AnimationLoopMode.ONCE,
          artStatus = ClipArtStatus.PENDING_GENERATION,
        ),
      ),
    )
    val notPacked = validateAndResolveClip(pendingManifest, "unpacked_clip", stubAtlas)
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
      notPacked,
    )

    // 4. Out-of-bounds frame rect against decoded atlas dimensions
    val outOfBoundsManifest = CharacterSpriteManifest(
      characterId = "test_hero",
      atlasResourceName = TailsAnimationCatalog.ATLAS_CORE_V1,
      basePaletteHex = 0xFF000000L,
      glassCoreHex = 0xFF000000L,
      glassRimHex = 0xFF000000L,
      glassDeepHex = 0xFF000000L,
      glassAccentHex = 0xFF000000L,
      clips = listOf(
        AnimationClipSpec(
          clipId = "oob_clip",
          displayName = "OOB",
          category = AnimationCategory.CORE,
          frameCount = 1,
          fps = 8,
          loopMode = AnimationLoopMode.HOLD,
          frames = listOf(FrameRect(x = 60, y = 20, width = 80, height = 50)),
          artStatus = ClipArtStatus.PACKED_ATLAS,
          atlasResourceName = TailsAnimationCatalog.ATLAS_CORE_V1,
        ),
      ),
    )
    val oobResult = validateAndResolveClip(outOfBoundsManifest, "oob_clip", stubAtlas)
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.OUT_OF_BOUNDS_FRAME_RECT),
      oobResult,
    )
  }

  @Test
  fun animationResolver_mapsSonicTailsAndKnucklesToDistinctPackedClips() {
    // Running
    assertEquals(
      SonicAnimationCatalog.CLIP_MISSION_RUN,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.SONIC, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      TailsAnimationCatalog.CLIP_RUN,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_RUN,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )

    // Aerial abilities (Air Burst / Flight / Glide)
    assertEquals(
      TailsAnimationCatalog.CLIP_FLIGHT,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY, true, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_GLIDE,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.JUMP_DESCENDING, CharacterAttackPhase.READY, true, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )

    // Attack
    assertEquals(
      TailsAnimationCatalog.CLIP_ATTACK,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.ACTIVE, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_ATTACK,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.ACTIVE, false, true, false, 1f, StageLifecycleState.RUNNING,
      ),
    )

    // Victory
    assertEquals(
      TailsAnimationCatalog.CLIP_VICTORY,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.TAILS, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.ACT_COMPLETED,
      ),
    )
    assertEquals(
      KnucklesAnimationCatalog.CLIP_VICTORY,
      GameplayAnimationResolver.resolveClipIdForCharacter(
        SquadCharacterIds.KNUCKLES, CharacterMovementState.GROUNDED, CharacterAttackPhase.READY, false, true, false, 1f, StageLifecycleState.ACT_COMPLETED,
      ),
    )

    // All three manifests are reachable through CharacterSpriteRegistry
    assertNotNull(CharacterSpriteRegistry.manifestFor(SquadCharacterIds.SONIC))
    assertNotNull(CharacterSpriteRegistry.manifestFor(SquadCharacterIds.TAILS))
    assertNotNull(CharacterSpriteRegistry.manifestFor(SquadCharacterIds.KNUCKLES))
  }

  @Test
  fun runtimeController_frontierCoast_exposesProductionAssetsForAllThreeCharacters() = runTest {
    val controller = GameplayRuntimeController()
    val loaded = controller.loadLevel(
      levelId = "z1_a1_frontier_coast",
      levelLoader = createFrontierCoastLoader(),
      viewport = ViewportDimensions(1080f, 720f),
    )
    assertTrue(loaded)
    assertFalse("Expected production enemy/boss atlas to be active", controller.uiState.value.isUsingTempEnemyArt)

    controller.start()
    repeat(10) { controller.advanceByFrameNanos(16_666_667L) }

    val hud = controller.uiState.value.hud
    assertNotNull(hud)
    assertEquals(3, hud!!.characters.size)
    hud.characters.forEach { character ->
      assertTrue(
        "Expected packed atlas for ${character.characterId} clip ${character.clipId}",
        character.isUsingPackedAtlas,
      )
    }
  }

  @Test
  fun gameplayScreen_smokeTest_rendersFrontierCoastAndTransitionsLifecycle() {
    val repo = PlaceholderMobiusRepository()
    val controller = GameplayRuntimeController()
    assertTrue(controller.initializeWithLevel(loadFrontierCoastLevel()))
    var exited = false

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

    assertEquals(GameplayScreenPhase.READY, controller.uiState.value.phase)
    composeRule.onNodeWithTag("gameplay_play_button").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.mainClock.advanceTimeBy(32L)
    assertEquals(GameplayScreenPhase.RUNNING, controller.uiState.value.phase)

    composeRule.onNodeWithTag("gameplay_pause_button").performClick()
    composeRule.mainClock.advanceTimeByFrame()
    assertEquals(GameplayScreenPhase.PAUSED, controller.uiState.value.phase)

    composeRule.onNodeWithTag("gameplay_exit_button").assertIsDisplayed().performClick()
    composeRule.mainClock.advanceTimeByFrame()
    assertTrue(exited)
  }
}
