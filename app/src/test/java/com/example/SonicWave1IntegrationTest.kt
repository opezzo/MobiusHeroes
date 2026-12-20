package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.SonicPresentationRouter
import com.example.domain.animation.SonicPresentationState
import com.example.domain.animation.SpritePivot
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.animation.LoadedSpriteAtlas
import com.example.ui.animation.LocalSpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasRepository
import com.example.ui.animation.SpriteAtlasValidationFailure
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.SpriteRenderedFrameInfo
import com.example.ui.animation.validateAndResolveClip
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.screens.ProgressionSlide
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

/**
 * End-to-end Wave 1 multi-atlas production integration verification for Sonic (`hero_slot_01`).
 *
 * Verifies all 4 packed `drawable-nodpi` atlases (86 approved frames across 13 clips + preserved
 * `sonic_exit_victory` alias), LRU cache residency, strict atlas-name matching, native Skia alpha
 * and non-empty pixel validation across all 86 frames, deterministic screen routing via
 * `SonicPresentationRouter`, and live multi-atlas transitions inside `HeroAnimatedSprite`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class SonicWave1IntegrationTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val expectedAtlasDimensions: Map<String, Pair<Int, Int>> = mapOf(
    SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1 to (1920 to 1840),
    SonicAnimationCatalog.ATLAS_WAVE1_EMO_A_V1 to (1920 to 1472),
    SonicAnimationCatalog.ATLAS_WAVE1_EMO_B_V1 to (1920 to 1472),
    SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1 to (1920 to 1104),
  )

  private val expectedWave1FrameCounts: Map<String, Int> = mapOf(
    SonicAnimationCatalog.CLIP_IDLE to 8,
    SonicAnimationCatalog.CLIP_IDLE_RUN to 8,
    SonicAnimationCatalog.CLIP_MISSION_RUN to 6,
    SonicAnimationCatalog.CLIP_COMBAT_READY to 6,
    SonicAnimationCatalog.CLIP_SLEEP to 8,
    SonicAnimationCatalog.CLIP_HAPPY to 6,
    SonicAnimationCatalog.CLIP_SAD to 6,
    SonicAnimationCatalog.CLIP_ANGRY to 6,
    SonicAnimationCatalog.CLIP_CURIOUS to 8,
    SonicAnimationCatalog.CLIP_SURPRISE to 6,
    SonicAnimationCatalog.CLIP_AFRAID to 6,
    SonicAnimationCatalog.CLIP_LOW_HEALTH to 6,
    SonicAnimationCatalog.CLIP_VICTORY to 6,
  )

  @Test
  fun `all 4 Wave 1 atlases decode cleanly and reside simultaneously in SpriteAtlasRepository cache`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = SpriteAtlasRepository()

    val loaded = mutableMapOf<String, LoadedSpriteAtlas>()
    for ((atlasName, dims) in expectedAtlasDimensions) {
      val atlas = repo.loadAtlasSync(context, atlasName)
      assertNotNull("Expected Wave 1 drawable-nodpi atlas $atlasName to decode", atlas)
      atlas!!
      assertEquals("Unexpected width for $atlasName", dims.first, atlas.width)
      assertEquals("Unexpected height for $atlasName", dims.second, atlas.height)
      assertTrue("Atlas $atlasName width must stay GPU-safe <= 2048", atlas.width <= 2048)
      assertTrue("Atlas $atlasName height must stay GPU-safe <= 2048", atlas.height <= 2048)
      loaded[atlasName] = atlas
    }
    assertEquals("Each of the 4 Wave 1 atlases should decode exactly once", 4, repo.decodeAttempts)

    // Second pass must hit LRU cache 4/4 times without evicting any Wave 1 atlas
    for (atlasName in expectedAtlasDimensions.keys) {
      val cached = repo.loadAtlasSync(context, atlasName)
      assertNotNull(cached)
      assertEquals(loaded[atlasName], cached)
    }
    assertEquals("All 4 Wave 1 atlases must fit concurrently in LRU cache", 4, repo.decodeAttempts)
    assertEquals(4, repo.cacheHits)
  }

  @Test
  fun `all 13 Wave 1 clips and sonic_exit_victory alias resolve strictly on their assigned atlas with 86 frames`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manifest = SonicAnimationCatalog.manifest
    val repo = SpriteAtlasRepository()
    val atlases = expectedAtlasDimensions.keys.associateWith { name ->
      repo.loadAtlasSync(context, name)!!
    }

    assertEquals(13, expectedWave1FrameCounts.size)
    assertEquals(SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS, expectedWave1FrameCounts.keys)
    assertEquals(86, expectedWave1FrameCounts.values.sum())

    var totalVerifiedFrames = 0
    for ((clipId, expectedCount) in expectedWave1FrameCounts) {
      assertTrue("Expected manifest.hasPackedAtlasFor($clipId) == true", manifest.hasPackedAtlasFor(clipId))
      val atlasName = manifest.resolveAtlasResourceName(clipId)
      assertNotNull("Clip $clipId must resolve an atlasResourceName", atlasName)
      val atlas = requireNotNull(atlases[atlasName]) {
        "Atlas $atlasName for clip $clipId must exist in Wave 1 atlas map"
      }

      val resolution = validateAndResolveClip(manifest, clipId, atlas)
      assertTrue("Clip $clipId must resolve to Ready, got $resolution", resolution is SpriteClipResolution.Ready)
      val ready = resolution as SpriteClipResolution.Ready
      assertEquals(clipId, ready.clip.clipId)
      assertEquals(ClipArtStatus.PACKED_ATLAS, ready.clip.artStatus)
      assertEquals(expectedCount, ready.clip.frameCount)
      assertEquals(expectedCount, ready.clip.frames.size)
      assertEquals(SpritePivot(0.5f, 1.0f), ready.clip.pivot)
      assertTrue("Clip $clipId must have positive fps", ready.clip.fps > 0)

      // Every frame rect must be exactly 320x368, unique, and in bounds
      assertEquals(expectedCount, ready.clip.frames.toSet().size)
      for (rect in ready.clip.frames) {
        assertEquals(SonicAnimationCatalog.CELL_WIDTH_PX, rect.width)
        assertEquals(SonicAnimationCatalog.CELL_HEIGHT_PX, rect.height)
        assertTrue(rect.x >= 0 && rect.x + rect.width <= atlas.width)
        assertTrue(rect.y >= 0 && rect.y + rect.height <= atlas.height)
      }

      // Passing a mismatched Wave 1 atlas must fail validation rather than rendering corrupted pixels
      val wrongAtlasName = expectedAtlasDimensions.keys.first { it != atlasName }
      assertEquals(
        SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.ATLAS_LOAD_FAILED),
        validateAndResolveClip(manifest, clipId, atlases[wrongAtlasName]),
      )

      totalVerifiedFrames += ready.clip.frameCount
    }
    assertEquals(86, totalVerifiedFrames)

    // Preserved alias sonic_exit_victory resolves cleanly to sonic_emo_victory on EMO_C
    assertEquals(
      SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1,
      manifest.resolveAtlasResourceName(SonicAnimationCatalog.ALIAS_EXIT_VICTORY),
    )
    val aliasResolution = validateAndResolveClip(
      manifest = manifest,
      clipOrAliasId = SonicAnimationCatalog.ALIAS_EXIT_VICTORY,
      atlas = atlases[SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1],
    )
    assertTrue("sonic_exit_victory alias must resolve to Ready", aliasResolution is SpriteClipResolution.Ready)
    assertEquals(
      SonicAnimationCatalog.CLIP_VICTORY,
      (aliasResolution as SpriteClipResolution.Ready).clip.clipId,
    )

    // Remaining 27 non-Wave-1, non-gameplay clips and 2 non-Wave-1 aliases must stay unpacked
    val packedIds = SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS + SonicAnimationCatalog.GAMEPLAY_COMPLETE_CLIP_IDS
    val unpackedClips = manifest.clips.filter { it.clipId !in packedIds }
    assertEquals(27, unpackedClips.size)
    for (clip in unpackedClips) {
      assertFalse(manifest.hasPackedAtlasFor(clip.clipId))
      assertEquals(
        SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED),
        validateAndResolveClip(manifest, clip.clipId, atlases[SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1]),
      )
    }
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun `all 86 packed Wave 1 frames have transparent corners and substantial opaque sprite pixels in native Skia`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manifest = SonicAnimationCatalog.manifest
    val decodedBitmaps = expectedAtlasDimensions.keys.associateWith { name ->
      val img = AndroidDrawableAtlasSource.decodeAtlasBitmap(context, name)
      assertNotNull("Expected $name to decode in native Skia mode", img)
      img!!.asAndroidBitmap()
    }

    var checkedFrames = 0
    for (clipId in SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS) {
      val clip = manifest.resolveClip(clipId)!!
      val atlasName = manifest.resolveAtlasResourceName(clipId)!!
      val bmp = decodedBitmaps[atlasName]!!

      for ((idx, rect) in clip.frames.withIndex()) {
        // Check all 4 cell corners are fully transparent
        assertEquals("$clipId[$idx] top-left corner must be transparent", 0, AndroidColor.alpha(bmp.getPixel(rect.x + 2, rect.y + 2)))
        assertEquals("$clipId[$idx] top-right corner must be transparent", 0, AndroidColor.alpha(bmp.getPixel(rect.x + rect.width - 3, rect.y + 2)))
        assertEquals("$clipId[$idx] bottom-left corner must be transparent", 0, AndroidColor.alpha(bmp.getPixel(rect.x + 2, rect.y + rect.height - 3)))
        assertEquals("$clipId[$idx] bottom-right corner must be transparent", 0, AndroidColor.alpha(bmp.getPixel(rect.x + rect.width - 3, rect.y + rect.height - 3)))

        // Sample interior pixels on a 4px stride to confirm non-empty character pixels cleanly and quickly
        var opaqueSamples = 0
        var y = rect.y
        while (y < rect.y + rect.height) {
          var x = rect.x
          while (x < rect.x + rect.width) {
            if (AndroidColor.alpha(bmp.getPixel(x, y)) > 200) {
              opaqueSamples++
            }
            x += 4
          }
          y += 4
        }
        assertTrue(
          "Expected substantial opaque sprite pixels in $clipId[$idx] (sampled=$opaqueSamples)",
          opaqueSamples > 400,
        )
        checkedFrames++
      }
    }
    assertEquals(86, checkedFrames)
  }

  @Test
  fun `SonicPresentationRouter maps all states and screen hooks strictly to packed Wave 1 clips or sonic_exit_victory`() {
    val manifest = SonicAnimationCatalog.manifest

    // All 14 enum states map to packed Wave 1 clips (13 unique + 1 alias)
    val stateClips = SonicPresentationState.entries.map { SonicPresentationRouter.clipIdFor(it) }
    assertEquals(14, stateClips.size)
    assertEquals(14, stateClips.toSet().size)
    for (clipOrAlias in stateClips) {
      assertTrue("Router clip $clipOrAlias must be packed in Wave 1", manifest.hasPackedAtlasFor(clipOrAlias))
    }

    // Exercise every screen-level helper across all branches
    val screenClips = listOf(
      SonicPresentationRouter.teamRunwayClip(true),
      SonicPresentationRouter.teamRunwayClip(false),
      SonicPresentationRouter.teamSlotClip(true),
      SonicPresentationRouter.teamSlotClip(false),
      SonicPresentationRouter.idleBannerClip(recentlyClaimed = true, isGathering = true),
      SonicPresentationRouter.idleBannerClip(recentlyClaimed = false, isGathering = true),
      SonicPresentationRouter.idleBannerClip(recentlyClaimed = false, isGathering = false),
      SonicPresentationRouter.friendAssistClip(true),
      SonicPresentationRouter.friendAssistClip(false),
      SonicPresentationRouter.rosterShowcaseClip(isActivePage = false, isDeployed = true, isFavorite = true),
      SonicPresentationRouter.rosterShowcaseClip(isActivePage = true, isDeployed = false, isFavorite = true),
      SonicPresentationRouter.rosterShowcaseClip(isActivePage = true, isDeployed = true, isFavorite = false),
      SonicPresentationRouter.rosterShowcaseClip(isActivePage = true, isDeployed = false, isFavorite = false),
      SonicPresentationRouter.progressionSlideClip(ProgressionSlide.OVERVIEW, recentlyLeveledUp = false),
      SonicPresentationRouter.progressionSlideClip(ProgressionSlide.ATTRIBUTES, recentlyLeveledUp = false),
      SonicPresentationRouter.progressionSlideClip(ProgressionSlide.MOVES, recentlyLeveledUp = false),
      SonicPresentationRouter.progressionSlideClip(ProgressionSlide.REVIVAL, recentlyLeveledUp = false),
      SonicPresentationRouter.progressionSlideClip(ProgressionSlide.OVERVIEW, recentlyLeveledUp = true),
      SonicPresentationRouter.profilePoseClip("pose_sprint"),
      SonicPresentationRouter.profilePoseClip("pose_guard"),
      SonicPresentationRouter.profilePoseClip("pose_idle"),
      SonicPresentationRouter.profilePoseClip(null),
      SonicPresentationRouter.combatPreviewClip(isBossMode = false, hpFraction = 1f),
      SonicPresentationRouter.combatPreviewClip(isBossMode = true, hpFraction = 1f),
      SonicPresentationRouter.combatPreviewClip(isBossMode = true, hpFraction = 0.2f),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_ATK_H01_M1),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_S_RANK_VICTORY),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_GUARD),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_HIT_LIGHT),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_HIT_HEAVY),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_FROZEN),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_HEAL_ALLY),
      SonicPresentationRouter.vfxLabClip(SonicAnimationCatalog.CLIP_MISSION_RUN),
    )
    for (clipOrAlias in screenClips) {
      assertTrue("Screen-routed clip $clipOrAlias must resolve to a packed Wave 1 atlas", manifest.hasPackedAtlasFor(clipOrAlias))
    }
  }

  @Test
  fun `HeroAnimatedSprite transitions cleanly across all 13 Wave 1 clips and sonic_exit_victory across all 4 atlases`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sonic = PlaceholderMobiusRepository().getCharacters().first { it.id == SonicAnimationCatalog.CHARACTER_ID }
    val prodRepo = SpriteAtlasRepository()
    // Pre-warm all 4 Wave 1 atlases synchronously for deterministic manual-clock playback checks
    for (atlasName in expectedAtlasDimensions.keys) {
      assertNotNull(prodRepo.loadAtlasSync(context, atlasName))
    }
    assertEquals(4, prodRepo.decodeAttempts)

    val sequence = listOf(
      SonicAnimationCatalog.CLIP_IDLE to SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1,
      SonicAnimationCatalog.CLIP_IDLE_RUN to SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1,
      SonicAnimationCatalog.CLIP_MISSION_RUN to SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1,
      SonicAnimationCatalog.CLIP_COMBAT_READY to SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1,
      SonicAnimationCatalog.CLIP_SLEEP to SonicAnimationCatalog.ATLAS_WAVE1_EMO_A_V1,
      SonicAnimationCatalog.CLIP_HAPPY to SonicAnimationCatalog.ATLAS_WAVE1_EMO_A_V1,
      SonicAnimationCatalog.CLIP_SAD to SonicAnimationCatalog.ATLAS_WAVE1_EMO_A_V1,
      SonicAnimationCatalog.CLIP_ANGRY to SonicAnimationCatalog.ATLAS_WAVE1_EMO_B_V1,
      SonicAnimationCatalog.CLIP_CURIOUS to SonicAnimationCatalog.ATLAS_WAVE1_EMO_B_V1,
      SonicAnimationCatalog.CLIP_SURPRISE to SonicAnimationCatalog.ATLAS_WAVE1_EMO_B_V1,
      SonicAnimationCatalog.CLIP_AFRAID to SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1,
      SonicAnimationCatalog.CLIP_LOW_HEALTH to SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1,
      SonicAnimationCatalog.CLIP_VICTORY to SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1,
      SonicAnimationCatalog.CLIP_IDLE to SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1,
      SonicAnimationCatalog.ALIAS_EXIT_VICTORY to SonicAnimationCatalog.ATLAS_WAVE1_EMO_C_V1,
    )

    var activeClipId by mutableStateOf(sequence.first().first)
    val renderedEvents = mutableListOf<SpriteRenderedFrameInfo>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalSpriteAtlasRepository provides prodRepo) {
          HeroAnimatedSprite(
            character = sonic,
            clipId = activeClipId,
            spriteSize = 72.dp,
            isRunning = false,
            onFrameRendered = { renderedEvents.add(it) },
          )
        }
      }
    }

    for ((clipOrAlias, expectedAtlas) in sequence) {
      composeTestRule.runOnIdle { activeClipId = clipOrAlias }
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.onNodeWithTag("hero_atlas_sprite_${sonic.id}").assertIsDisplayed()
      composeTestRule.onNodeWithTag("hero_fallback_sprite_${sonic.id}").assertDoesNotExist()

      val expectedCanonicalClipId = SonicAnimationCatalog.manifest.resolveClip(clipOrAlias)!!.clipId
      val lastEvent = renderedEvents.last()
      assertEquals("Unexpected canonical clipId for $clipOrAlias", expectedCanonicalClipId, lastEvent.clipId)
      assertEquals("Unexpected atlas resource for $clipOrAlias", expectedAtlas, lastEvent.atlasResourceName)
      assertEquals("Expected nearest-neighbor filter for $clipOrAlias", FilterQuality.None, lastEvent.filterQuality)
      assertEquals("Clip switch to $clipOrAlias must start cleanly at frame 0", 0, lastEvent.frameIndex)

      // Advance 250ms so every clip (5..14 fps) progresses to a non-zero frame cleanly
      composeTestRule.mainClock.advanceTimeBy(250L)
      assertTrue(
        "Clip $clipOrAlias must advance past frame 0 after 250ms (got ${renderedEvents.last().frameIndex})",
        renderedEvents.last().frameIndex > 0,
      )
    }

    // Zero redundant bitmap decodes across all 14 multi-atlas transitions
    assertEquals("All 14 transitions must reuse the 4 cached Wave 1 atlases", 4, prodRepo.decodeAttempts)
  }
}
