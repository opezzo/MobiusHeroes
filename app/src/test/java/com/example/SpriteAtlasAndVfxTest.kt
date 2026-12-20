package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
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
import com.example.ui.vfx.FullscreenAttackEffectKind
import com.example.ui.vfx.GlassPngAssetLoader
import com.example.ui.vfx.GlassPngCategory
import com.example.ui.vfx.GlassShardPool
import com.example.ui.vfx.clampKnockbackOffset
import com.example.ui.vfx.classifyGlassPngPath
import com.example.ui.vfx.computeContactShadowMetrics
import com.example.ui.vfx.extractGlassRimMask
import com.example.ui.vfx.normalizeGlassAlphaIfWhiteMatte
import com.example.ui.vfx.resolveBiomeFxProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
  fun `sonic catalog tracks 47 unique clips, 3 aliases, and existing TBD move hooks`() {
    val manifest = CharacterSpriteRegistry.manifestFor(SonicAnimationCatalog.CHARACTER_ID)
    assertNotNull(manifest)
    manifest!!

    assertEquals(47, manifest.clips.size)
    assertEquals(47, manifest.clips.map { it.clipId }.toSet().size)
    assertEquals(3, manifest.aliases.size)

    // Verify Wave 1 + Phase 4D gameplay production integration: 20 packed (13 Wave 1 + 7 gameplay) + 14 preview/cleanup + 13 queued
    val packedClips = manifest.clips.filter { it.artStatus == ClipArtStatus.PACKED_ATLAS }
    val expectedPackedIds = SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS + SonicAnimationCatalog.GAMEPLAY_COMPLETE_CLIP_IDS
    assertEquals(expectedPackedIds, packedClips.map { it.clipId }.toSet())
    assertEquals(13, SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS.size)
    assertEquals(20, packedClips.size)
    assertEquals(SonicAnimationCatalog.ATLAS_WAVE1_CORE_V1, manifest.atlasResourceName)
    assertEquals(8, manifest.resolveClip(SonicAnimationCatalog.CLIP_IDLE)?.frames?.size)

    val previewOrCleanupCount = manifest.clips.count {
      it.artStatus == ClipArtStatus.APPROVED_PREVIEW || it.artStatus == ClipArtStatus.NEEDS_CLEANUP
    }
    val pendingCount = manifest.clips.count { it.artStatus == ClipArtStatus.PENDING_GENERATION }
    assertEquals(14, previewOrCleanupCount)
    assertEquals(13, pendingCount)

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
    val productionManifest = SonicAnimationCatalog.manifest

    val json = SpriteManifestJson.toJson(productionManifest)
    val decoded = SpriteManifestJson.fromJson(json)
    assertNotNull(decoded)
    assertEquals(productionManifest, decoded)
    assertTrue(decoded!!.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_IDLE))
    assertTrue(decoded.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_MISSION_RUN))
    assertTrue(decoded.hasPackedAtlasFor(SonicAnimationCatalog.ALIAS_EXIT_VICTORY))
    assertTrue(decoded.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_ATK_H01_M1))
    assertFalse(decoded.hasPackedAtlasFor(SonicAnimationCatalog.CLIP_ATK_H01_M2))
  }

  @Test
  fun `clip frame timing respects LOOP, ONCE, and HOLD modes`() {
    val manifest = SonicAnimationCatalog.manifest
    val idle = manifest.resolveClip(SonicAnimationCatalog.CLIP_IDLE)!!
    assertEquals(AnimationLoopMode.LOOP, idle.loopMode)
    // 8 fps -> 125ms per frame; 8 frames -> 1000ms full loop
    assertEquals(0, idle.frameIndexAt(0L))
    assertEquals(2, idle.frameIndexAt(250L))
    assertEquals(7, idle.frameIndexAt(875L))
    assertEquals(0, idle.frameIndexAt(1000L))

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
    composeTestRule.onNodeWithTag("combat_preview_vfx_lab_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_preview_toggle_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_preview_toggle_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.combatPreview!!.isBossMode)

    // Launch live Glass VFX Lab preview and exercise controls
    composeTestRule.onNodeWithTag("combat_preview_vfx_lab_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("glass_vfx_preview_stage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("vfx_motif_orbit_shatter_volley").performClick()
    composeTestRule.onNodeWithTag("vfx_preview_lighting_toggle").performClick()
    composeTestRule.onNodeWithTag("vfx_preview_aerial_toggle").performClick()
    composeTestRule.onNodeWithTag("vfx_preview_fullscreen_toggle").performClick()
    composeTestRule.onNodeWithTag("vfx_fullscreen_bokeh_dust_stream").performClick()
    composeTestRule.onNodeWithTag("vfx_fullscreen_comet_particle_ribbon").performClick()
    composeTestRule.onNodeWithTag("vfx_preview_rim_tint_toggle").performClick()
    composeTestRule.onNodeWithTag("vfx_preview_trigger_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vfx_preview_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("combat_preview_toggle_button").assertIsDisplayed()
  }

  @Test
  fun `fullscreen attack overlay enum cycles cleanly through all cinematic effects`() {
    val visited = mutableListOf<FullscreenAttackEffectKind>()
    var cursor = FullscreenAttackEffectKind.NONE
    repeat(FullscreenAttackEffectKind.entries.size) {
      visited.add(cursor)
      cursor = cursor.next()
    }
    assertEquals(FullscreenAttackEffectKind.entries, visited)
    assertEquals(FullscreenAttackEffectKind.NONE, cursor)
    assertTrue(FullscreenAttackEffectKind.entries.size >= 8)
  }

  @Test
  fun `glass PNG classifier and rim mask extraction isolate beveled edges cleanly`() {
    assertEquals(GlassPngCategory.SHARD, classifyGlassPngPath("vfx/glass/shard_01.png"))
    assertEquals(GlassPngCategory.CRACK_SHATTER, classifyGlassPngPath("vfx/glass/impact_shatter_04.png"))
    assertEquals(GlassPngCategory.SHIELD_PANE, classifyGlassPngPath("vfx/glass/hex_shield_pane.png"))
    assertEquals(GlassPngCategory.SLASH_ARC, classifyGlassPngPath("vfx/glass/slash_crescent_02.png"))
    assertEquals(GlassPngCategory.GENERIC, classifyGlassPngPath("vfx/glass/glass_55.png"))

    // Create a 16x16 bitmap with a solid opaque 8x8 glass square in the center
    val src = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    for (y in 4 until 12) {
      for (x in 4 until 12) {
        src.setPixel(x, y, 0xCCDDDDDD.toInt())
      }
    }
    val rim = extractGlassRimMask(src)
    val outsideAlpha = (rim.getPixel(0, 0) ushr 24) and 0xFF
    val edgeAlpha = (rim.getPixel(4, 8) ushr 24) and 0xFF
    val interiorAlpha = (rim.getPixel(8, 8) ushr 24) and 0xFF

    assertEquals(0, outsideAlpha)
    assertTrue("Expected rim edge pixel to carry strong tint alpha", edgeAlpha > 150)
    assertEquals("Expected flat transparent interior to remain untinted", 0, interiorAlpha)

    // Verify white-matte glass PNG normalization converts pure-white background to transparent alpha
    val whiteMatted = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    for (y in 0 until 16) {
      for (x in 0 until 16) {
        val isTealRim = (x == 5 || x == 10) && y in 5..10
        whiteMatted.setPixel(x, y, if (isTealRim) 0xFF72C6CF.toInt() else 0xFFFFFFFF.toInt())
      }
    }
    val normalized = normalizeGlassAlphaIfWhiteMatte(whiteMatted)
    val bgAlpha = (normalized.getPixel(0, 0) ushr 24) and 0xFF
    val bevelAlpha = (normalized.getPixel(5, 7) ushr 24) and 0xFF
    assertEquals("Pure white matte corner should become transparent", 0, bgAlpha)
    assertTrue("Teal crystal bevel should preserve strong alpha", bevelAlpha > 140)
  }

  @Test
  fun `bundled broken glass shard assets load cleanly at 256px with transparent corners and extracted rims`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    GlassPngAssetLoader.clearCache()
    val bank = runBlocking { GlassPngAssetLoader.loadBank(context) }

    assertEquals(2, bank.count)
    assertFalse(bank.isEmpty)
    assertSame(bank, GlassPngAssetLoader.peekCachedBank())
    assertEquals(listOf("shard_54", "shard_55"), bank.allTextures.map { it.displayName })

    for (tex in bank.allTextures) {
      assertEquals(GlassPngCategory.SHARD, tex.category)
      assertEquals(256, tex.width)
      assertEquals(256, tex.height)

      val baseBmp = tex.baseBitmap.asAndroidBitmap()
      val cornerAlpha = (baseBmp.getPixel(0, 0) ushr 24) and 0xFF
      assertTrue("Shard corner should stay clean transparent ($cornerAlpha)", cornerAlpha <= 8)

      val rimBmp = tex.rimMaskBitmap.asAndroidBitmap()
      var litRimPixels = 0
      for (y in 0 until rimBmp.height step 4) {
        for (x in 0 until rimBmp.width step 4) {
          if (((rimBmp.getPixel(x, y) ushr 24) and 0xFF) > 120) {
            litRimPixels++
          }
        }
      }
      assertTrue("Extracted bevel rim mask should detect shard fracture ridges", litRimPixels >= 15)
    }

    // All active motifs receive shard textures for radial/orbital shard pools
    assertEquals(2, bank.texturesFor(GlassVfxMotif.SLASH_CRESCENT).size)
    assertEquals(2, bank.texturesFor(GlassVfxMotif.ORBIT_SHATTER_VOLLEY).size)
    assertTrue(bank.texturesFor(GlassVfxMotif.NONE).isEmpty())

    // Shards are NOT stamped flat over slash crescents or support halos, only crystalline shatter/frozen overlays
    assertNull(bank.heroOverlayFor(GlassVfxMotif.SLASH_CRESCENT))
    assertNull(bank.heroOverlayFor(GlassVfxMotif.SUPPORT_HALO))
    assertNotNull(bank.heroOverlayFor(GlassVfxMotif.IMPACT_SHARD_POWERFUL))
    assertNotNull(bank.heroOverlayFor(GlassVfxMotif.STATUS_FROZEN))
  }
}
