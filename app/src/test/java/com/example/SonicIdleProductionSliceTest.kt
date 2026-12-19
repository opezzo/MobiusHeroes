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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.FrameRect
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.SpritePivot
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.animation.LocalSpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasValidationFailure
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.SpriteRenderedFrameInfo
import com.example.ui.animation.computeNearestNeighborDrawSpec
import com.example.ui.animation.validateAndResolveClip
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.theme.MobiusHeroesTheme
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
import java.io.File
import java.io.FileOutputStream

/**
 * Phase 2B Production Vertical Slice verification for `sonic_idle` (`sonic_idle_atlas_v1.png`).
 *
 * Verifies real Android drawable decoding, manifest bounds, alpha transparency, bottom-center
 * baseline consistency, nearest-neighbor rendering of all 6 production frames, live Compose
 * `HeroAnimatedSprite` playback & recomposition stability, and fallback preservation for the
 * remaining 42 Sonic clips + 3 aliases.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class SonicIdleProductionSliceTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `sonic_idle production atlas decodes cleanly and is the sole packed clip in Sonic manifest`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manifest = CharacterSpriteRegistry.manifestFor(SonicAnimationCatalog.CHARACTER_ID)
    assertNotNull(manifest)
    manifest!!

    assertEquals(SonicAnimationCatalog.ATLAS_IDLE_V1, manifest.atlasResourceName)
    assertEquals(43, manifest.clips.size)
    assertEquals(3, manifest.aliases.size)

    val repo = SpriteAtlasRepository()
    val loaded = repo.loadAtlasSync(context, manifest.atlasResourceName)
    assertNotNull("Production drawable sonic_idle_atlas_v1 must decode via AndroidDrawableAtlasSource", loaded)
    loaded!!

    assertEquals(960, loaded.width)
    assertEquals(736, loaded.height)
    assertEquals(1, repo.decodeAttempts)

    // sonic_idle resolves cleanly to Ready with 6 non-overlapping 320x368 FrameRects
    val resolution = validateAndResolveClip(manifest, SonicAnimationCatalog.CLIP_IDLE, loaded)
    assertTrue("Expected sonic_idle to resolve to Ready, got $resolution", resolution is SpriteClipResolution.Ready)
    val ready = resolution as SpriteClipResolution.Ready
    assertEquals(6, ready.clip.frameCount)
    assertEquals(8, ready.clip.fps)
    assertEquals(AnimationLoopMode.LOOP, ready.clip.loopMode)
    assertEquals(SpritePivot(0.5f, 1.0f), ready.clip.pivot)
    assertEquals(
      listOf(
        FrameRect(0, 0, 320, 368),
        FrameRect(320, 0, 320, 368),
        FrameRect(640, 0, 320, 368),
        FrameRect(0, 368, 320, 368),
        FrameRect(320, 368, 320, 368),
        FrameRect(640, 368, 320, 368),
      ),
      ready.clip.frames,
    )

    // Strictly verify all 42 other clips and all 3 aliases stay unpacked and preserve fallback
    val otherClips = manifest.clips.filter { it.clipId != SonicAnimationCatalog.CLIP_IDLE }
    assertEquals(42, otherClips.size)
    for (clip in otherClips) {
      assertTrue("Clip ${clip.clipId} must not be PACKED_ATLAS in Phase 2B", clip.artStatus != ClipArtStatus.PACKED_ATLAS)
      assertTrue("Clip ${clip.clipId} must not have packed FrameRects in Phase 2B", clip.frames.isEmpty())
      assertFalse(manifest.hasPackedAtlasFor(clip.clipId))
      assertEquals(
        SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
        validateAndResolveClip(manifest, clip.clipId, loaded),
      )
    }
    for (alias in manifest.aliases.keys) {
      assertFalse("Alias $alias must stay unpacked in Phase 2B", manifest.hasPackedAtlasFor(alias))
      assertEquals(
        SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
        validateAndResolveClip(manifest, alias, loaded),
      )
    }
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `sonic_idle production frames render with transparent background, stable feet, and distinct motion`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manifest = SonicAnimationCatalog.manifest
    val imageBitmap = AndroidDrawableAtlasSource.decodeAtlasBitmap(context, manifest.atlasResourceName!!)
    assertNotNull("Expected sonic_idle_atlas_v1 ImageBitmap to decode in native Skia mode", imageBitmap)
    imageBitmap!!
    val androidAtlas = imageBitmap.asAndroidBitmap()
    assertEquals(960, androidAtlas.width)
    assertEquals(736, androidAtlas.height)

    val repo = SpriteAtlasRepository()
    val loadedAtlas = repo.loadAtlasSync(context, manifest.atlasResourceName)!!
    val ready = validateAndResolveClip(manifest, SonicAnimationCatalog.CLIP_IDLE, loadedAtlas) as SpriteClipResolution.Ready

    // Render all 6 frames through the exact production draw spec (128x148 stage cells)
    // and build a side-by-side preview sheet on both dark-stage and sunlit-stage backdrops
    val cellW = 128
    val cellH = 148
    val compositeW = cellW * 6
    val compositeH = cellH * 2
    val composite = Bitmap.createBitmap(compositeW, compositeH, Bitmap.Config.ARGB_8888)
    for (y in 0 until compositeH) {
      val bg = if (y < cellH) {
        // Dark Mobius crystal stage backdrop (#0D1838) with subtle gold baseline on bottom 2px
        if (y >= cellH - 2) AndroidColor.argb(255, 255, 202, 44) else AndroidColor.argb(255, 13, 24, 56)
      } else {
        // Sunlit Green Hill stage backdrop (sky blue top + meadow grass bottom)
        val localY = y - cellH
        if (localY >= cellH - 2) {
          AndroidColor.argb(255, 42, 118, 52)
        } else if (localY >= cellH - 26) {
          AndroidColor.argb(255, 86, 174, 82)
        } else {
          AndroidColor.argb(255, 138, 208, 255)
        }
      }
      for (x in 0 until compositeW) {
        composite.setPixel(x, y, bg)
      }
    }
    val compositeCanvas = ComposeCanvas(composite.asImageBitmap())

    val frameBitmaps = mutableListOf<Bitmap>()
    val bottomOpaqueRows = mutableListOf<Int>()

    for (idx in 0 until 6) {
      val rect = ready.frameRectAt(idx * 125L)

      // 1. Source cell alpha checks (corners transparent, character opaque, feet on bottom row)
      assertEquals("Frame $idx top-left must be transparent", 0, AndroidColor.alpha(androidAtlas.getPixel(rect.x + 2, rect.y + 2)))
      assertEquals("Frame $idx top-right must be transparent", 0, AndroidColor.alpha(androidAtlas.getPixel(rect.x + rect.width - 3, rect.y + 2)))
      assertEquals("Frame $idx bottom-left corner must be transparent", 0, AndroidColor.alpha(androidAtlas.getPixel(rect.x + 2, rect.y + rect.height - 3)))
      assertEquals("Frame $idx bottom-right corner must be transparent", 0, AndroidColor.alpha(androidAtlas.getPixel(rect.x + rect.width - 3, rect.y + rect.height - 3)))

      // 2. Render frame into standalone transparent cell using computeNearestNeighborDrawSpec
      val drawSpec = computeNearestNeighborDrawSpec(
        canvasWidthPx = cellW.toFloat(),
        canvasHeightPx = cellH.toFloat(),
        frameRect = rect,
        pivot = ready.clip.pivot,
      )
      assertEquals(FilterQuality.None, drawSpec.filterQuality)
      val renderedCell = Bitmap.createBitmap(cellW, cellH, Bitmap.Config.ARGB_8888)
      val nearestPaint = ComposePaint().apply {
        filterQuality = drawSpec.filterQuality
        isAntiAlias = false
      }
      ComposeCanvas(renderedCell.asImageBitmap()).drawImageRect(
        image = loadedAtlas.bitmap,
        srcOffset = drawSpec.srcOffset,
        srcSize = drawSpec.srcSize,
        dstOffset = drawSpec.dstOffset,
        dstSize = drawSpec.dstSize,
        paint = nearestPaint,
      )
      frameBitmaps.add(renderedCell)

      // Also composite onto both dark and sunlit backdrop rows for visual inspection
      val darkOffset = drawSpec.dstOffset.copy(x = drawSpec.dstOffset.x + idx * cellW)
      compositeCanvas.drawImageRect(
        image = loadedAtlas.bitmap,
        srcOffset = drawSpec.srcOffset,
        srcSize = drawSpec.srcSize,
        dstOffset = darkOffset,
        dstSize = drawSpec.dstSize,
        paint = nearestPaint,
      )
      val lightOffset = drawSpec.dstOffset.copy(x = drawSpec.dstOffset.x + idx * cellW, y = drawSpec.dstOffset.y + cellH)
      compositeCanvas.drawImageRect(
        image = loadedAtlas.bitmap,
        srcOffset = drawSpec.srcOffset,
        srcSize = drawSpec.srcSize,
        dstOffset = lightOffset,
        dstSize = drawSpec.dstSize,
        paint = nearestPaint,
      )

      // Measure opaque pixel count and bottom-most rendered foot row
      var opaqueCount = 0
      var maxY = -1
      for (y in 0 until cellH) {
        for (x in 0 until cellW) {
          if (AndroidColor.alpha(renderedCell.getPixel(x, y)) > 200) {
            opaqueCount++
            if (y > maxY) maxY = y
          }
        }
      }
      assertTrue("Rendered frame $idx should have substantial opaque sprite area (got $opaqueCount)", opaqueCount > 2500)
      bottomOpaqueRows.add(maxY)
    }

    // All 6 rendered frames must lock their shoe baseline tightly at the bottom of the stage cell
    val baselineSpread = bottomOpaqueRows.max() - bottomOpaqueRows.min()
    assertTrue(
      "Expected rock-steady bottom-center foot alignment across 6 frames (rows=$bottomOpaqueRows)",
      baselineSpread <= 1,
    )

    // Adjacent frames must actually animate (distinct pixel content between consecutive poses)
    for (idx in 0 until 6) {
      val nextIdx = (idx + 1) % 6
      val a = frameBitmaps[idx]
      val b = frameBitmaps[nextIdx]
      var changedPixels = 0
      for (y in 0 until cellH) {
        for (x in 0 until cellW) {
          if (a.getPixel(x, y) != b.getPixel(x, y)) {
            changedPixels++
          }
        }
      }
      assertTrue(
        "Consecutive frames $idx -> $nextIdx should show real animation motion (changed=$changedPixels)",
        changedPixels > 200,
      )
    }

    // Persist rendered preview to the session artifacts folder when running inside AI Studio for visual inspection
    val artifactDir = File("/app/applet/.aistudio/artifacts/brain/73b94c7d-04f9-4674-9e2f-81c84bc288d2")
    if (artifactDir.isDirectory) {
      val previewFile = File(artifactDir, "phase2b_rendered_playback_preview.png")
      FileOutputStream(previewFile).use { out ->
        composite.compress(Bitmap.CompressFormat.PNG, 100, out)
      }
    }
  }

  @Test
  fun `HeroAnimatedSprite plays production sonic_idle across all 6 frames, loops smoothly, and preserves fallback on other clips`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val prodRepo = SpriteAtlasRepository()
    // Pre-warm real Android drawable cache so frame 0 is synchronous under manual Compose test clock
    val preloaded = prodRepo.loadAtlasSync(context, SonicAnimationCatalog.ATLAS_IDLE_V1)
    assertNotNull(preloaded)

    val renderedFrames = mutableListOf<SpriteRenderedFrameInfo>()
    var parentTick by mutableIntStateOf(0)

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides prodRepo) {
          val recompositionSignal = parentTick
          // Production sonic_idle (NO manifestOverride, NO atlasBitmap override!)
          HeroAnimatedSprite(
            character = sonic,
            clipId = SonicAnimationCatalog.CLIP_IDLE,
            spriteSize = 72.dp,
            isRunning = false,
            phaseOffset = recompositionSignal * 0.01f,
            onFrameRendered = { renderedFrames.add(it) },
          )
          // Another Sonic clip must stay safely on ChibiRunnerCanvasSprite fallback
          HeroAnimatedSprite(
            character = sonic.copy(id = "sonic_unpacked_check"),
            clipId = SonicAnimationCatalog.CLIP_MISSION_RUN,
            spriteSize = 72.dp,
            isRunning = false,
            manifestOverride = SonicAnimationCatalog.manifest,
          )
        }
      }
    }

    // Frame 0
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_fallback_sprite_${sonic.id}").assertDoesNotExist()
    composeTestRule.onNodeWithTag("hero_fallback_sprite_sonic_unpacked_check").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_sonic_unpacked_check").assertDoesNotExist()

    assertTrue(renderedFrames.isNotEmpty())
    assertEquals(0, renderedFrames.last().frameIndex)
    assertEquals(SonicAnimationCatalog.ATLAS_IDLE_V1, renderedFrames.last().atlasResourceName)
    assertEquals(FilterQuality.None, renderedFrames.last().filterQuality)

    // Step through all 6 frames at 8 fps (125ms per frame)
    composeTestRule.mainClock.advanceTimeBy(140L)
    assertEquals(1, renderedFrames.last().frameIndex)
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assert(
      SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        "frame=1 rect=320,0,320x368 filter=nearest",
      ),
    )

    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(2, renderedFrames.last().frameIndex)

    // Trigger parent recomposition mid-loop: must NOT restart to frame 0 or re-decode atlas
    composeTestRule.runOnIdle { parentTick = 1 }
    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals("Recomposition must not reset sonic_idle back to frame 0", 2, renderedFrames.last().frameIndex)
    assertEquals("Production atlas must remain decoded once in cache", 1, prodRepo.decodeAttempts)

    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(3, renderedFrames.last().frameIndex)

    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(4, renderedFrames.last().frameIndex)

    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(5, renderedFrames.last().frameIndex)

    // Loop wrap back to frame 0 (6 * 125ms = 750ms)
    composeTestRule.mainClock.advanceTimeBy(125L)
    assertEquals(0, renderedFrames.last().frameIndex)

    assertEquals(setOf(0, 1, 2, 3, 4, 5), renderedFrames.map { it.frameIndex }.toSet())
    assertTrue(renderedFrames.all { it.filterQuality == FilterQuality.None })
    assertTrue(renderedFrames.all { it.clipId == SonicAnimationCatalog.CLIP_IDLE })
  }
}
