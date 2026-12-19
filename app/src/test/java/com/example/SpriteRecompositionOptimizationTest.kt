package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import com.example.ui.animation.LocalSpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasBitmapSource
import com.example.ui.animation.SpriteAtlasRepository
import com.example.ui.animation.SpriteRenderedFrameInfo
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.isClipAtTerminalFrame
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

/**
 * Phase 2D Batch 1 focused sprite recomposition and playback-timing verification tests.
 * Uses deterministic Compose test clocks (no real-time sleeps).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class SpriteRecompositionOptimizationTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun createSyntheticStrip(): Bitmap {
    val bmp = Bitmap.createBitmap(64, 16, Bitmap.Config.ARGB_8888)
    val colors = intArrayOf(
      AndroidColor.RED,
      AndroidColor.GREEN,
      AndroidColor.BLUE,
      AndroidColor.YELLOW,
    )
    for (idx in 0 until 4) {
      for (y in 0 until 16) {
        for (x in (idx * 16) until ((idx + 1) * 16)) {
          bmp.setPixel(x, y, colors[idx])
        }
      }
    }
    return bmp
  }

  private fun syntheticManifest(
    characterId: String = SonicAnimationCatalog.CHARACTER_ID,
    clipId: String = "opt_clip",
    fps: Int = 8,
    loopMode: AnimationLoopMode = AnimationLoopMode.LOOP,
    holdFrameIndex: Int? = null,
  ): CharacterSpriteManifest = CharacterSpriteManifest(
    characterId = characterId,
    atlasResourceName = "opt_strip",
    basePaletteHex = SonicAnimationCatalog.SONIC_FUR_BASE_HEX,
    glassCoreHex = SonicAnimationCatalog.SONIC_GLASS_CORE_HEX,
    glassRimHex = SonicAnimationCatalog.SONIC_GLASS_RIM_HEX,
    glassDeepHex = SonicAnimationCatalog.SONIC_GLASS_DEEP_HEX,
    glassAccentHex = SonicAnimationCatalog.SONIC_GLASS_ACCENT_HEX,
    clips = listOf(
      AnimationClipSpec(
        clipId = clipId,
        displayName = "Optimization Clip",
        category = AnimationCategory.CORE,
        frameCount = 4,
        fps = fps,
        loopMode = loopMode,
        holdFrameIndex = holdFrameIndex,
        frames = List(4) { idx -> FrameRect(x = idx * 16, y = 0, width = 16, height = 16) },
        vfxMotif = GlassVfxMotif.NONE,
        artStatus = ClipArtStatus.PACKED_ATLAS,
      ),
    ),
  )

  @Test
  fun `isClipAtTerminalFrame handles LOOP, ONCE, and HOLD modes accurately`() {
    val loopClip = syntheticManifest(loopMode = AnimationLoopMode.LOOP, fps = 8).clips.single()
    assertFalse(isClipAtTerminalFrame(loopClip, 0L))
    assertFalse(isClipAtTerminalFrame(loopClip, 10_000L))

    val onceClip = syntheticManifest(loopMode = AnimationLoopMode.ONCE, fps = 10).clips.single()
    assertFalse(isClipAtTerminalFrame(onceClip, 0L))
    assertFalse(isClipAtTerminalFrame(onceClip, 200L)) // frame 2
    assertTrue(isClipAtTerminalFrame(onceClip, 300L))  // frame 3 (final)

    val holdClip = syntheticManifest(loopMode = AnimationLoopMode.HOLD, fps = 10, holdFrameIndex = 2).clips.single()
    assertFalse(isClipAtTerminalFrame(holdClip, 100L)) // frame 1
    assertTrue(isClipAtTerminalFrame(holdClip, 200L))  // frame 2 (hold target)
    assertTrue(isClipAtTerminalFrame(holdClip, 5_000L))
  }

  @Test
  fun `production sonic_idle does not recompose between 125ms frame boundaries and still loops accurately`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val prodRepo = SpriteAtlasRepository()
    assertNotNull(prodRepo.loadAtlasSync(context, SonicAnimationCatalog.ATLAS_IDLE_V1))

    val renderedEvents = mutableListOf<SpriteRenderedFrameInfo>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides prodRepo) {
          HeroAnimatedSprite(
            character = sonic,
            clipId = SonicAnimationCatalog.CLIP_IDLE,
            spriteSize = 72.dp,
            isRunning = false,
            onFrameRendered = { renderedEvents.add(it) },
          )
        }
      }
    }

    // Initial composition draws frame 0 once
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assertIsDisplayed()
    assertEquals(1, renderedEvents.size)
    assertEquals(0, renderedEvents.last().frameIndex)
    assertEquals(FilterQuality.None, renderedEvents.last().filterQuality)

    // Advance 6 vsync frames (96ms total < 125ms frame duration): ZERO recompositions expected
    repeat(6) {
      composeTestRule.mainClock.advanceTimeBy(16L)
    }
    assertEquals(
      "HeroAnimatedSprite must not recompose between frame 0 and frame 1 boundaries",
      1,
      renderedEvents.size,
    )
    assertEquals(0, renderedEvents.last().frameIndex)

    // Cross the 125ms boundary (+40ms -> 136ms): exactly ONE recomposition to frame 1
    composeTestRule.mainClock.advanceTimeBy(40L)
    assertEquals(2, renderedEvents.size)
    assertEquals(1, renderedEvents.last().frameIndex)

    // Advance 5 more vsync frames within frame 1 (136 + 80 = 216ms < 250ms): ZERO extra recompositions
    repeat(5) {
      composeTestRule.mainClock.advanceTimeBy(16L)
    }
    assertEquals(
      "HeroAnimatedSprite must not recompose between frame 1 and frame 2 boundaries",
      2,
      renderedEvents.size,
    )
    assertEquals(1, renderedEvents.last().frameIndex)

    // Step through remaining frames 2, 3, 4, 5 and wrap to 0
    composeTestRule.mainClock.advanceTimeBy(48L) // ~264ms -> frame 2
    assertEquals(2, renderedEvents.last().frameIndex)
    composeTestRule.mainClock.advanceTimeBy(125L) // ~389ms -> frame 3
    assertEquals(3, renderedEvents.last().frameIndex)
    composeTestRule.mainClock.advanceTimeBy(125L) // ~514ms -> frame 4
    assertEquals(4, renderedEvents.last().frameIndex)
    composeTestRule.mainClock.advanceTimeBy(125L) // ~639ms -> frame 5
    assertEquals(5, renderedEvents.last().frameIndex)
    composeTestRule.mainClock.advanceTimeBy(125L) // ~764ms -> wraps cleanly to frame 0
    assertEquals(0, renderedEvents.last().frameIndex)
    assertEquals("Atlas must be decoded once across entire loop", 1, prodRepo.decodeAttempts)
  }

  @Test
  fun `ONCE and HOLD clips stop recomposing once terminal frame is reached`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val strip = createSyntheticStrip().asImageBitmap()
    val repo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, name -> if (name == "opt_strip") strip else null },
    )
    repo.loadAtlasSync(context, "opt_strip")

    val onceManifest = syntheticManifest(characterId = "once_hero", clipId = "once_clip", fps = 10, loopMode = AnimationLoopMode.ONCE)
    val holdManifest = syntheticManifest(characterId = "hold_hero", clipId = "hold_clip", fps = 10, loopMode = AnimationLoopMode.HOLD, holdFrameIndex = 2)
    val onceEvents = mutableListOf<Int>()
    val holdEvents = mutableListOf<Int>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides repo) {
          HeroAnimatedSprite(
            character = sonic.copy(id = "once_hero"),
            clipId = "once_clip",
            isRunning = false,
            manifestOverride = onceManifest,
            onFrameRendered = { onceEvents.add(it.frameIndex) },
          )
          HeroAnimatedSprite(
            character = sonic.copy(id = "hold_hero"),
            clipId = "hold_clip",
            isRunning = false,
            manifestOverride = holdManifest,
            onFrameRendered = { holdEvents.add(it.frameIndex) },
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    // Advance past both terminal frames (400ms total at 100ms/frame)
    composeTestRule.mainClock.advanceTimeBy(420L)
    assertEquals(3, onceEvents.last())
    assertEquals(2, holdEvents.last())

    val onceCountAtTerminal = onceEvents.size
    val holdCountAtTerminal = holdEvents.size

    // Advance 25 more vsync frames (400ms): neither clip should recompose again
    repeat(25) {
      composeTestRule.mainClock.advanceTimeBy(16L)
    }
    assertEquals("Finished ONCE clip must not recompose after final frame", onceCountAtTerminal, onceEvents.size)
    assertEquals("Held HOLD clip must not recompose after hold frame", holdCountAtTerminal, holdEvents.size)
  }

  @Test
  fun `independent sprites maintain separate timing and survive parent recomposition without reset`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val strip = createSyntheticStrip().asImageBitmap()
    val repo = SpriteAtlasRepository(
      bitmapSource = SpriteAtlasBitmapSource { _, name -> if (name == "opt_strip") strip else null },
    )
    repo.loadAtlasSync(context, "opt_strip")

    val fastManifest = syntheticManifest(characterId = "fast_hero", clipId = "fast_loop", fps = 8) // 125ms/frame
    val slowManifest = syntheticManifest(characterId = "slow_hero", clipId = "slow_loop", fps = 4) // 250ms/frame
    val delayedManifest = syntheticManifest(characterId = "delayed_hero", clipId = "delayed_loop", fps = 8) // 125ms/frame

    val fastFrames = mutableListOf<Int>()
    val slowFrames = mutableListOf<Int>()
    val delayedFrames = mutableListOf<Int>()
    var showDelayedSprite by mutableStateOf(false)
    var parentRecomposeSignal by mutableIntStateOf(0)

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides repo) {
          val signal = parentRecomposeSignal
          HeroAnimatedSprite(
            character = sonic.copy(id = "fast_hero"),
            clipId = "fast_loop",
            isRunning = false,
            phaseOffset = signal * 0.01f,
            manifestOverride = fastManifest,
            onFrameRendered = { fastFrames.add(it.frameIndex) },
          )
          HeroAnimatedSprite(
            character = sonic.copy(id = "slow_hero"),
            clipId = "slow_loop",
            isRunning = false,
            manifestOverride = slowManifest,
            onFrameRendered = { slowFrames.add(it.frameIndex) },
          )
          if (showDelayedSprite) {
            HeroAnimatedSprite(
              character = sonic.copy(id = "delayed_hero"),
              clipId = "delayed_loop",
              isRunning = false,
              manifestOverride = delayedManifest,
              onFrameRendered = { delayedFrames.add(it.frameIndex) },
            )
          }
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals(0, fastFrames.last())
    assertEquals(0, slowFrames.last())

    // After 140ms: fast (8fps) advances to frame 1, slow (4fps) remains at frame 0
    composeTestRule.mainClock.advanceTimeBy(140L)
    assertEquals(1, fastFrames.last())
    assertEquals(0, slowFrames.last())

    // Mount delayed sprite & trigger parent recomposition: fast stays on 1, delayed starts at 0
    composeTestRule.runOnIdle {
      showDelayedSprite = true
      parentRecomposeSignal = 1
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals("Parent recomposition must not reset fast sprite", 1, fastFrames.last())
    assertEquals("Newly mounted sprite must start independently at frame 0", 0, delayedFrames.last())

    // Advance 140ms: fast (~284ms) -> frame 2, slow (~284ms) -> frame 1;
    // delayed mounted on previous frame tick (~112ms elapsed < 125ms) -> still frame 0
    composeTestRule.mainClock.advanceTimeBy(140L)
    assertEquals(2, fastFrames.last())
    assertEquals(1, slowFrames.last())
    assertEquals(0, delayedFrames.last())

    // Advance 32ms (~144ms elapsed for delayed >= 125ms): delayed independently reaches frame 1
    composeTestRule.mainClock.advanceTimeBy(32L)
    assertEquals(2, fastFrames.last())
    assertEquals(1, slowFrames.last())
    assertEquals(1, delayedFrames.last())
  }
}
