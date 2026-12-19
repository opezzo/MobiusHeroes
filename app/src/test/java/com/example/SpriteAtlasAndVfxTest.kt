package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.FrameRect
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.SpriteManifestJson
import com.example.domain.model.EnvironmentBackdrop
import com.example.ui.screens.CombatPreviewScreen
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.vfx.EnvironmentBiomeKind
import com.example.ui.vfx.GlassShardPool
import com.example.ui.vfx.clampKnockbackOffset
import com.example.ui.vfx.computeContactShadowMetrics
import com.example.ui.vfx.resolveBiomeFxProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class SpriteAtlasAndVfxTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `sonic catalog tracks 43 unique clips, 3 aliases, and existing TBD move hooks`() {
    val manifest = CharacterSpriteRegistry.manifestFor(SonicAnimationCatalog.CHARACTER_ID)
    assertNotNull(manifest)
    manifest!!

    assertEquals(43, manifest.clips.size)
    assertEquals(43, manifest.clips.map { it.clipId }.toSet().size)
    assertEquals(3, manifest.aliases.size)

    // Verify 28 generated/reviewed strips vs 15 queued post-quota clips
    val generatedCount = manifest.clips.count {
      it.artStatus == ClipArtStatus.APPROVED_PREVIEW || it.artStatus == ClipArtStatus.NEEDS_CLEANUP
    }
    val pendingCount = manifest.clips.count { it.artStatus == ClipArtStatus.PENDING_GENERATION }
    assertEquals(28, generatedCount)
    assertEquals(15, pendingCount)

    // Alias resolution
    assertEquals(
      SonicAnimationCatalog.CLIP_STUNNED,
      manifest.resolveClip(SonicAnimationCatalog.ALIAS_STATUS_STUNNED)?.clipId,
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_UNCONSCIOUS,
      manifest.resolveClip(SonicAnimationCatalog.ALIAS_STATUS_UNCONSCIOUS)?.clipId,
    )
    assertEquals(
      SonicAnimationCatalog.CLIP_VICTORY,
      manifest.resolveClip(SonicAnimationCatalog.ALIAS_EXIT_VICTORY)?.clipId,
    )

    // Existing placeholder move hooks preserved cleanly
    assertEquals(SonicAnimationCatalog.CLIP_ATK_H01_M1, manifest.resolveClipForMove("h01_m1")?.clipId)
    assertEquals(SonicAnimationCatalog.CLIP_ATK_H01_M2, manifest.resolveClipForMove("h01_m2")?.clipId)
    assertEquals(SonicAnimationCatalog.CLIP_ATK_H01_ULT, manifest.resolveClipForMove("h01_ult")?.clipId)
  }

  @Test
  fun `moshi manifest JSON round-trip preserves clips, aliases, and frame rects`() {
    val base = SonicAnimationCatalog.manifest
    val sampleWithPackedClip = base.copy(
      atlasResourceName = "sonic_atlas_v1",
      clips = base.clips.map { clip ->
        if (clip.clipId == SonicAnimationCatalog.CLIP_IDLE) {
          clip.copy(
            artStatus = ClipArtStatus.PACKED_ATLAS,
            frames = List(clip.frameCount) { idx -> FrameRect(x = idx * 128, y = 0, width = 128, height = 128) },
          )
        } else {
          clip
        }
      },
    )

    val json = SpriteManifestJson.toJson(sampleWithPackedClip)
    val decoded = SpriteManifestJson.fromJson(json)
    assertNotNull(decoded)
    assertEquals(sampleWithPackedClip, decoded)
    assertTrue(decoded!!.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_IDLE))
    assertFalse(decoded.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_MISSION_RUN))
  }

  @Test
  fun `clip frame timing respects LOOP, ONCE, and HOLD modes`() {
    val manifest = SonicAnimationCatalog.manifest
    val idle = manifest.resolveClip(SonicAnimationCatalog.CLIP_IDLE)!!
    assertEquals(AnimationLoopMode.LOOP, idle.loopMode)
    // 8 fps -> 125ms per frame; 6 frames -> 750ms full loop
    assertEquals(0, idle.frameIndexAt(0L))
    assertEquals(2, idle.frameIndexAt(250L))
    assertEquals(0, idle.frameIndexAt(750L))

    val dodge = manifest.resolveClip(SonicAnimationCatalog.CLIP_DODGE)!!
    assertEquals(AnimationLoopMode.ONCE, dodge.loopMode)
    assertEquals(5, dodge.frameIndexAt(10_000L))

    val guard = manifest.resolveClip(SonicAnimationCatalog.CLIP_GUARD)!!
    assertEquals(AnimationLoopMode.HOLD, guard.loopMode)
    assertEquals(2, guard.frameIndexAt(5_000L))
  }

  @Test
  fun `glass shard pool strictly bounds active count to pool capacity`() {
    val pool = GlassShardPool(capacity = 32)
    pool.populateForMotif(GlassVfxMotif.ORBIT_SHATTER_VOLLEY, maxShards = 64, progress = 0.5f)
    assertEquals(32, pool.activeCount)

    pool.populateForMotif(GlassVfxMotif.IMPACT_SHARD_LIGHT, maxShards = 6, progress = 0.25f)
    assertEquals(6, pool.activeCount)

    pool.populateForMotif(GlassVfxMotif.NONE, maxShards = 20, progress = 0.4f)
    assertEquals(0, pool.activeCount)
  }

  @Test
  fun `environment contact shadow, knockback clamp, and dark-stage bounce follow Stage 5 specs`() {
    val grounded = computeContactShadowMetrics(0f)
    assertEquals(1.0f, grounded.widthFraction, 0.001f)
    assertEquals(0.32f, grounded.alpha, 0.001f)

    val apex = computeContactShadowMetrics(1f)
    assertEquals(0.55f, apex.widthFraction, 0.001f)
    assertEquals(0.14f, apex.alpha, 0.001f)

    val clampedLeft = clampKnockbackOffset(rawNormalizedX = -0.2f)
    assertTrue(clampedLeft.hitBoundary)
    assertEquals(0.06f, clampedLeft.clampedX, 0.001f)
    assertTrue(clampedLeft.bounceImpulse > 0f)

    val insideArena = clampKnockbackOffset(rawNormalizedX = 0.24f)
    assertFalse(insideArena.hitBoundary)
    assertEquals(0.24f, insideArena.clampedX, 0.001f)

    val coast = PlaceholderMobiusRepository().getEnvironments().first { it.id == "env_coast" }
    val coastFx = resolveBiomeFxProfile(coast)
    assertFalse(coastFx.isDarkEnvironment)
    assertEquals(Color.Transparent, coastFx.bounceRimColor)

    val darkCrystal = EnvironmentBackdrop(
      id = "env_crystal_night",
      code = "ENV-99",
      name = "Crystal Cavern Night",
      isUnlocked = true,
      backdropResId = coast.backdropResId,
      unlockZoneId = "zone_99",
      atmosphereLabel = "Dark Crystal Interior",
      rewardBiasLabel = "Shards",
      accentColorHex = 0xFF7B4DFF,
      groundTintHex = 0xFF1A2448,
    )
    val darkFx = resolveBiomeFxProfile(darkCrystal)
    assertEquals(EnvironmentBiomeKind.CRYSTAL_DARK, darkFx.biomeKind)
    assertTrue(darkFx.isDarkEnvironment)
    assertTrue(darkFx.bounceRimColor.alpha > 0.1f)
  }

  @Test
  fun `combat preview renders HeroAnimatedSprite cleanly across standard and boss modes`() {
    val vm = MobiusViewModel()
    vm.openCombatPreview(isBossMode = false)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        val state = vm.uiState.value
        val preview = state.combatPreview!!
        CombatPreviewScreen(
          state = state,
          preview = preview,
          onToggleMode = { vm.toggleCombatPreviewMode() },
          onClose = { vm.closeCombatPreview() },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("combat_preview_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_preview_toggle_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_preview_toggle_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.combatPreview!!.isBossMode)
  }
}
