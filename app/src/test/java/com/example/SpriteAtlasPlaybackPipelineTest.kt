package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint as ComposePaint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.AnimationCategory
import com.example.domain.animation.AnimationClipSpec
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.FrameRect
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.SpritePivot
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.animation.LoadedSpriteAtlas
import com.example.ui.animation.LocalSpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasBitmapSource
import com.example.ui.animation.SpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasValidationFailure
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.SpriteRenderedFrameInfo
import com.example.ui.animation.computeNearestNeighborDrawSpec
import com.example.ui.animation.validateAndResolveClip
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.theme.MobiusHeroesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class SpriteAtlasPlaybackPipelineTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val frameColors = intArrayOf(
    AndroidColor.argb(255, 229, 57, 53),   // Frame 0: Red
    AndroidColor.argb(255, 67, 160, 71),   // Frame 1: Green
    AndroidColor.argb(255, 30, 136, 229),  // Frame 2: Blue
    AndroidColor.argb(255, 255, 202, 44),  // Frame 3: Gold
  )

  private val syntheticFrameRects = List(4) { idx ->
    FrameRect(x = idx * 16, y = 0, width = 16, height = 16)
  }

  /**
   * Builds a pure programmatic 64x16 synthetic atlas containing 4 color-coded 16x16 frames.
   * Never written to production Android resources.
   */
  private fun createSyntheticStripBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(64, 16, Bitmap.Config.ARGB_8888)
    for (frameIdx in 0 until 4) {
      val color = frameColors[frameIdx]
      val startX = frameIdx * 16
      for (y in 0 until 16) {
        for (x in startX until startX + 16) {
          bmp.setPixel(x, y, color)
        }
      }
    }
    return bmp
  }

  private fun buildSyntheticManifest(
    atlasResourceName: String? = "synthetic_test_strip",
    clipId: String = "synth_loop",
    loopMode: AnimationLoopMode = AnimationLoopMode.LOOP,
    fps: Int = 8,
    frameCount: Int = 4,
    holdFrameIndex: Int? = null,
    frames: List<FrameRect> = syntheticFrameRects,
    artStatus: ClipArtStatus = ClipArtStatus.PACKED_ATLAS,
    aliases: Map<String, String> = mapOf("synth_alias" to clipId),
  ): CharacterSpriteManifest = CharacterSpriteManifest(
    characterId = SonicAnimationCatalog.CHARACTER_ID,
    atlasResourceName = atlasResourceName,
    basePaletteHex = SonicAnimationCatalog.SONIC_FUR_BASE_HEX,
    glassCoreHex = SonicAnimationCatalog.SONIC_GLASS_CORE_HEX,
    glassRimHex = SonicAnimationCatalog.SONIC_GLASS_RIM_HEX,
    glassDeepHex = SonicAnimationCatalog.SONIC_GLASS_DEEP_HEX,
    glassAccentHex = SonicAnimationCatalog.SONIC_GLASS_ACCENT_HEX,
    aliases = aliases,
    clips = listOf(
      AnimationClipSpec(
        clipId = clipId,
        displayName = "Synthetic Test Clip",
        category = AnimationCategory.CORE,
        frameCount = frameCount,
        fps = fps,
        loopMode = loopMode,
        holdFrameIndex = holdFrameIndex,
        frames = frames,
        vfxMotif = GlassVfxMotif.NONE,
        artStatus = artStatus,
      ),
    ),
  )

  @Test
  fun `android drawable resource resolver sanitizes names and resolves real vs missing resources safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    assertEquals("sonic_atlas_v1", AndroidDrawableAtlasSource.sanitizeResourceName("  drawable/sonic_atlas_v1.png "))
    assertEquals("sonic_atlas_v2", AndroidDrawableAtlasSource.sanitizeResourceName("@drawable/SONIC_ATLAS_V2.webp"))
    assertNull(AndroidDrawableAtlasSource.sanitizeResourceName("   "))
    assertNull(AndroidDrawableAtlasSource.sanitizeResourceName("../bad/path"))

    // Resolve an existing bundled drawable without modifying any production artwork
    val existingResId = AndroidDrawableAtlasSource.resolveDrawableResId(context, "ic_mobius_launcher")
    assertTrue("Expected existing drawable to resolve to a non-zero resource ID", existingResId != 0)
    val decodedExisting = AndroidDrawableAtlasSource.decodeAtlasBitmap(context, "ic_mobius_launcher")
    assertNotNull("Expected existing drawable bitmap to decode safely", decodedExisting)
    assertTrue(decodedExisting!!.width > 0 && decodedExisting.height > 0)

    // Missing resource must safely return 0 / null without throwing
    assertEquals(0, AndroidDrawableAtlasSource.resolveDrawableResId(context, "missing_atlas_does_not_exist"))
    assertNull(AndroidDrawableAtlasSource.decodeAtlasBitmap(context, "missing_atlas_does_not_exist"))
  }

  @Test
  fun `sprite atlas repository caches decoded bitmaps and prevents repeated decodes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val syntheticBitmap = createSyntheticStripBitmap().asImageBitmap()
    val repo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, resourceName ->
        if (resourceName == "synthetic_test_strip") syntheticBitmap else null
      },
    )

    val first = repo.loadAtlasSync(context, "synthetic_test_strip")
    val second = repo.loadAtlasSync(context, "drawable/synthetic_test_strip.png")
    val cached = repo.getCached("synthetic_test_strip")

    assertNotNull(first)
    assertSame(first, second)
    assertSame(first, cached)
    assertEquals(64, first!!.width)
    assertEquals(16, first.height)
    assertEquals("Atlas should only be decoded once across repeated lookups", 1, repo.decodeAttempts)
    assertEquals(2, repo.cacheHits)

    // Missing resource lookup should negative-cache and avoid repeating source queries
    assertNull(repo.loadAtlasSync(context, "missing_atlas_name"))
    assertNull(repo.loadAtlasSync(context, "missing_atlas_name"))
    assertEquals(2, repo.decodeAttempts)

    // Clearing cache allows fresh reload
    repo.clearCache()
    assertNull(repo.getCached("synthetic_test_strip"))
    assertNotNull(repo.loadAtlasSync(context, "synthetic_test_strip"))
    assertEquals(3, repo.decodeAttempts)
  }

  @Test
  fun `validateAndResolveClip enforces bounds, frame counts, fps, and packed status strictly`() {
    val syntheticBmp = createSyntheticStripBitmap()
    val loadedAtlas = LoadedSpriteAtlas(resourceName = "synthetic_test_strip", bitmap = syntheticBmp.asImageBitmap())

    // Valid clip + alias resolution succeeds
    val validManifest = buildSyntheticManifest()
    val ready = validateAndResolveClip(validManifest, "synth_alias", loadedAtlas)
    assertTrue(ready is SpriteClipResolution.Ready)
    val readyClip = ready as SpriteClipResolution.Ready
    assertEquals(FrameRect(0, 0, 16, 16), readyClip.frameRectAt(0L))
    assertEquals(FrameRect(16, 0, 16, 16), readyClip.frameRectAt(125L))
    assertEquals(FrameRect(32, 0, 16, 16), readyClip.frameRectAt(250L))
    assertEquals(FrameRect(48, 0, 16, 16), readyClip.frameRectAt(375L))

    // Failure cases
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_MANIFEST),
      validateAndResolveClip(null, "synth_loop", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_ATLAS_RESOURCE_NAME),
      validateAndResolveClip(buildSyntheticManifest(atlasResourceName = null), "synth_loop", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
      validateAndResolveClip(SonicAnimationCatalog.manifest, SonicAnimationCatalog.CLIP_ATK_H01_M1, loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_CLIP),
      validateAndResolveClip(validManifest, "unknown_clip", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
      validateAndResolveClip(buildSyntheticManifest(artStatus = ClipArtStatus.APPROVED_PREVIEW), "synth_loop", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.INVALID_FRAME_COUNT),
      validateAndResolveClip(buildSyntheticManifest(frameCount = 0, frames = emptyList()), "synth_loop", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.INVALID_FPS),
      validateAndResolveClip(buildSyntheticManifest(fps = 0), "synth_loop", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.FRAME_COUNT_MISMATCH),
      validateAndResolveClip(buildSyntheticManifest(frameCount = 4, frames = syntheticFrameRects.take(3)), "synth_loop", loadedAtlas),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.ATLAS_LOAD_FAILED),
      validateAndResolveClip(validManifest, "synth_loop", null),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.NON_POSITIVE_FRAME_RECT),
      validateAndResolveClip(
        buildSyntheticManifest(
          frameCount = 1,
          frames = listOf(FrameRect(0, 0, 0, 16)),
        ),
        "synth_loop",
        loadedAtlas,
      ),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.OUT_OF_BOUNDS_FRAME_RECT),
      validateAndResolveClip(
        buildSyntheticManifest(
          frameCount = 1,
          frames = listOf(FrameRect(56, 0, 16, 16)), // 56 + 16 = 72 > 64
        ),
        "synth_loop",
        loadedAtlas,
      ),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.OUT_OF_BOUNDS_FRAME_RECT),
      validateAndResolveClip(
        buildSyntheticManifest(
          frameCount = 1,
          frames = listOf(FrameRect(-1, 0, 16, 16)),
        ),
        "synth_loop",
        loadedAtlas,
      ),
    )
    assertEquals(
      SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.OUT_OF_BOUNDS_FRAME_RECT),
      validateAndResolveClip(
        buildSyntheticManifest(
          frameCount = 1,
          frames = listOf(FrameRect(Int.MAX_VALUE, 0, 16, 16)), // Overflow-safe bounds check
        ),
        "synth_loop",
        loadedAtlas,
      ),
    )
  }

  @Test
  fun `computeNearestNeighborDrawSpec preserves aspect ratio, pivot anchoring, and nearest-neighbor filter`() {
    val squareSpec = computeNearestNeighborDrawSpec(
      canvasWidthPx = 64f,
      canvasHeightPx = 64f,
      frameRect = FrameRect(16, 0, 16, 16),
      pivot = SpritePivot(0.5f, 1.0f),
    )
    assertEquals(IntOffset(16, 0), squareSpec.srcOffset)
    assertEquals(IntSize(16, 16), squareSpec.srcSize)
    assertEquals(IntOffset(0, 0), squareSpec.dstOffset)
    assertEquals(IntSize(64, 64), squareSpec.dstSize)
    assertEquals(FilterQuality.None, squareSpec.filterQuality)

    // Wide 32x16 frame in 64x64 box with bottom-center pivot anchors feet to bottom without stretching
    val wideSpec = computeNearestNeighborDrawSpec(
      canvasWidthPx = 64f,
      canvasHeightPx = 64f,
      frameRect = FrameRect(0, 0, 32, 16),
      pivot = SpritePivot(0.5f, 1.0f),
    )
    assertEquals(IntSize(64, 32), wideSpec.dstSize)
    assertEquals(IntOffset(0, 32), wideSpec.dstOffset)
    assertEquals(FilterQuality.None, wideSpec.filterQuality)
  }

  @Test
  fun `HeroAnimatedSprite renders multiple distinct synthetic LOOP frames with nearest-neighbor and survives recomposition`() {
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val rawBitmap = createSyntheticStripBitmap()
    val testRepo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, name ->
        if (name == "synthetic_test_strip") rawBitmap.asImageBitmap() else null
      },
    )
    // Pre-warm cache synchronously so initial compose frame is deterministic in Robolectric
    testRepo.loadAtlasSync(ApplicationProvider.getApplicationContext(), "synthetic_test_strip")

    val manifest = buildSyntheticManifest(loopMode = AnimationLoopMode.LOOP, fps = 8) // 125ms per frame
    val renderedFrames = mutableListOf<SpriteRenderedFrameInfo>()
    var externalCounter by mutableIntStateOf(0)

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides testRepo) {
          val unusedRecompositionTrigger = externalCounter
          HeroAnimatedSprite(
            character = sonic,
            clipId = "synth_loop",
            spriteSize = 64.dp,
            isRunning = false,
            phaseOffset = unusedRecompositionTrigger * 0.01f,
            manifestOverride = manifest,
            onFrameRendered = { renderedFrames.add(it) },
          )
        }
      }
    }

    // Initial composition -> Frame 0
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_fallback_sprite_${sonic.id}").assertDoesNotExist()
    assertTrue("Expected initial draw to record frame 0", renderedFrames.isNotEmpty())
    assertEquals(0, renderedFrames.last().frameIndex)
    assertEquals(FilterQuality.None, renderedFrames.last().filterQuality)

    // Advance 140ms -> Frame 1
    composeTestRule.mainClock.advanceTimeBy(140L)
    assertEquals(1, renderedFrames.last().frameIndex)
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assert(
      SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        "frame=1 rect=16,0,16x16 filter=nearest",
      ),
    )

    // Advance another 125ms (~265ms total) -> Frame 2
    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(2, renderedFrames.last().frameIndex)
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assert(
      SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        "frame=2 rect=32,0,16x16 filter=nearest",
      ),
    )

    // Trigger parent recomposition mid-animation: must NOT reset playback to frame 0 or re-decode atlas
    composeTestRule.runOnIdle { externalCounter = 1 }
    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals("Recomposition must not restart animation back to frame 0", 2, renderedFrames.last().frameIndex)
    assertEquals("Atlas bitmap must not be decoded more than once", 1, testRepo.decodeAttempts)

    // Advance another 125ms (~406ms total) -> Frame 3
    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(3, renderedFrames.last().frameIndex)

    // Advance another 125ms (~531ms total) -> wraps around to Frame 0 (LOOP mode)
    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(0, renderedFrames.last().frameIndex)

    // Verify all 4 distinct synthetic frames rendered and correspond to 4 distinct pixel colors
    val distinctIndices = renderedFrames.map { it.frameIndex }.toSet()
    assertEquals(setOf(0, 1, 2, 3), distinctIndices)
    val sampledColors = renderedFrames
      .distinctBy { it.frameIndex }
      .sortedBy { it.frameIndex }
      .map { info -> rawBitmap.getPixel(info.frameRect.x + 8, info.frameRect.y + 8) }
    assertEquals(frameColors.toList(), sampledColors)
    assertTrue(renderedFrames.all { it.filterQuality == FilterQuality.None })
  }

  @Test
  fun `HeroAnimatedSprite respects ONCE and HOLD playback modes without restarting`() {
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val rawBitmap = createSyntheticStripBitmap()
    val testRepo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, name ->
        if (name == "synthetic_test_strip") rawBitmap.asImageBitmap() else null
      },
    )
    testRepo.loadAtlasSync(ApplicationProvider.getApplicationContext(), "synthetic_test_strip")

    // ONCE mode: 4 frames @ 10 fps (100ms/frame) -> stops at index 3
    val onceManifest = buildSyntheticManifest(
      clipId = "synth_once",
      loopMode = AnimationLoopMode.ONCE,
      fps = 10,
    )
    val onceFrames = mutableListOf<Int>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides testRepo) {
          HeroAnimatedSprite(
            character = sonic,
            clipId = "synth_once",
            isRunning = false,
            manifestOverride = onceManifest,
            onFrameRendered = { onceFrames.add(it.frameIndex) },
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals(0, onceFrames.last())
    composeTestRule.mainClock.advanceTimeBy(120L)
    assertEquals(1, onceFrames.last())
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(2, onceFrames.last())
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(3, onceFrames.last())
    // Well past end of clip -> must remain pinned at final frame 3
    composeTestRule.mainClock.advanceTimeBy(600L)
    assertEquals(3, onceFrames.last())
  }

  @Test
  fun `HeroAnimatedSprite respects HOLD mode and holds target holdFrameIndex`() {
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val rawBitmap = createSyntheticStripBitmap()
    val testRepo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, name ->
        if (name == "synthetic_test_strip") rawBitmap.asImageBitmap() else null
      },
    )
    testRepo.loadAtlasSync(ApplicationProvider.getApplicationContext(), "synthetic_test_strip")

    // HOLD mode: 4 frames @ 10 fps with holdFrameIndex = 2 -> stops and holds at frame 2
    val holdManifest = buildSyntheticManifest(
      clipId = "synth_hold",
      loopMode = AnimationLoopMode.HOLD,
      fps = 10,
      holdFrameIndex = 2,
    )
    val holdFrames = mutableListOf<Int>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides testRepo) {
          HeroAnimatedSprite(
            character = sonic,
            clipId = "synth_hold",
            isRunning = false,
            manifestOverride = holdManifest,
            onFrameRendered = { holdFrames.add(it.frameIndex) },
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals(0, holdFrames.last())
    composeTestRule.mainClock.advanceTimeBy(120L)
    assertEquals(1, holdFrames.last())
    composeTestRule.mainClock.advanceTimeBy(120L)
    assertEquals(2, holdFrames.last())
    composeTestRule.mainClock.advanceTimeBy(600L)
    assertEquals("HOLD clip must remain pinned on holdFrameIndex=2", 2, holdFrames.last())
    assertTrue("HOLD clip must never advance past holdFrameIndex=2", holdFrames.none { it > 2 })
  }

  @Test
  fun `HeroAnimatedSprite safely falls back to ChibiRunnerCanvasSprite for production Sonic, missing atlas, and invalid rects`() {
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val rawBitmap = createSyntheticStripBitmap()
    val testRepo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, name ->
        if (name == "synthetic_test_strip") rawBitmap.asImageBitmap() else null
      },
    )
    testRepo.loadAtlasSync(ApplicationProvider.getApplicationContext(), "synthetic_test_strip")

    val invalidRectManifest = buildSyntheticManifest(
      atlasResourceName = "synthetic_test_strip",
      frameCount = 1,
      frames = listOf(FrameRect(x = 60, y = 0, width = 16, height = 16)), // Out of 64px bounds
    )
    val missingAtlasManifest = buildSyntheticManifest(
      atlasResourceName = "missing_atlas_resource",
    )

    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides testRepo) {
          // 1. Unpacked production Sonic clip (remaining 30 Wave 2-4 clips remain on fallback)
          HeroAnimatedSprite(
            character = sonic,
            clipId = SonicAnimationCatalog.CLIP_ATK_H01_M1,
            isRunning = false,
          )
          // 2. Missing atlas resource name
          HeroAnimatedSprite(
            character = sonic.copy(id = "hero_missing_test"),
            clipId = "synth_loop",
            isRunning = false,
            manifestOverride = missingAtlasManifest,
          )
          // 3. Out-of-bounds frame rectangle
          HeroAnimatedSprite(
            character = sonic.copy(id = "hero_invalid_rect_test"),
            clipId = "synth_loop",
            isRunning = false,
            manifestOverride = invalidRectManifest,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hero_fallback_sprite_${sonic.id}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assertDoesNotExist()

    composeTestRule.onNodeWithTag("hero_fallback_sprite_hero_missing_test").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_hero_missing_test").assertDoesNotExist()

    composeTestRule.onNodeWithTag("hero_fallback_sprite_hero_invalid_rect_test").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_hero_invalid_rect_test").assertDoesNotExist()
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `nearest-neighbor draw spec renders distinct synthetic frames with crisp unsmoothed pixel edges`() {
    val rawStrip = createSyntheticStripBitmap()
    val stripImage = rawStrip.asImageBitmap()
    val loadedAtlas = LoadedSpriteAtlas(resourceName = "synthetic_test_strip", bitmap = stripImage)
    val manifest = buildSyntheticManifest(fps = 8)
    val resolved = validateAndResolveClip(manifest, "synth_loop", loadedAtlas) as SpriteClipResolution.Ready

    // Render all 4 frames via Compose Canvas.drawImageRect using the resolved FilterQuality.None spec
    val renderedOutputColors = (0 until 4).map { idx ->
      val frameRect = resolved.frameRectAt(idx * 125L)
      val drawSpec = computeNearestNeighborDrawSpec(64f, 64f, frameRect, resolved.clip.pivot)
      assertEquals(FilterQuality.None, drawSpec.filterQuality)
      val outBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
      val composePaint = ComposePaint().apply {
        filterQuality = drawSpec.filterQuality
        isAntiAlias = false
      }
      ComposeCanvas(outBitmap.asImageBitmap()).drawImageRect(
        image = stripImage,
        srcOffset = drawSpec.srcOffset,
        srcSize = drawSpec.srcSize,
        dstOffset = drawSpec.dstOffset,
        dstSize = drawSpec.dstSize,
        paint = composePaint,
      )
      outBitmap.getPixel(32, 32)
    }
    assertEquals("Each rendered output frame must carry its distinct synthetic color", frameColors.toList(), renderedOutputColors)

    // Verify zero bilinear blending across a 2x2 high-contrast black/white pixel boundary scaled 4x
    val checker = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
      setPixel(0, 0, AndroidColor.BLACK)
      setPixel(1, 0, AndroidColor.WHITE)
      setPixel(0, 1, AndroidColor.WHITE)
      setPixel(1, 1, AndroidColor.BLACK)
    }
    val scaled = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    val nearestPaint = ComposePaint().apply {
      filterQuality = FilterQuality.None
      isAntiAlias = false
    }
    ComposeCanvas(scaled.asImageBitmap()).drawImageRect(
      image = checker.asImageBitmap(),
      srcOffset = IntOffset.Zero,
      srcSize = IntSize(2, 2),
      dstOffset = IntOffset.Zero,
      dstSize = IntSize(8, 8),
      paint = nearestPaint,
    )
    // Pixels right beside the boundary (x=3 vs x=4) must stay pure BLACK and pure WHITE (no gray smoothing)
    assertEquals(AndroidColor.BLACK, scaled.getPixel(3, 0))
    assertEquals(AndroidColor.WHITE, scaled.getPixel(4, 0))
  }
}
