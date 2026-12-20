package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.example.domain.animation.IdleShowcaseArtStatus
import com.example.domain.animation.IdleShowcaseAssetRegistry
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.IdleAssignmentStatus
import com.example.domain.model.IdleProductionCategory
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.IdleAssignResult
import com.example.domain.progression.IdleOperationsCatalog
import com.example.domain.progression.IdleOperationsEngine
import com.example.domain.world.MobiusLocationCatalog
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.idle.CharacterIdleBannerThemes
import com.example.ui.idle.IdleAssignmentBottomSheet
import com.example.ui.idle.IdleShowcaseArtworkView
import com.example.ui.screens.IdleScreen
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class Phase6FIdleBannerRedesignTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `1 - showcase registry validates packed production atlases, Shadow dark backdrop, and honest placeholder statuses`() {
    val validationErrors = IdleShowcaseAssetRegistry.validateAll()
    assertTrue("Expected zero showcase registry errors, got: $validationErrors", validationErrors.isEmpty())

    // Production heroes (Sonic, Tails, Knuckles, Shadow) MUST have packed showcase sprites & backdrops
    val productionIds = listOf(
      ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      ChaosEmeraldCatalog.TAILS_CHARACTER_ID,
      ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID,
      ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
    )
    val context = ApplicationProvider.getApplicationContext<Context>()

    val atlasNames = mutableSetOf<String>()
    productionIds.forEach { heroId ->
      val spec = IdleShowcaseAssetRegistry.resolve(heroId)
      assertEquals(IdleShowcaseArtStatus.PRODUCTION_READY, spec.artStatus)
      assertTrue("$heroId must be marked production showcase art", spec.isProductionArtwork)
      assertNotNull(spec.staticFrameRect)
      assertEquals(4, spec.loopFrames.size)
      assertTrue(spec.defaultBackdrop.hasProductionBackdropArt)

      atlasNames += spec.atlasResourceName!!
      val resId = AndroidDrawableAtlasSource.resolveDrawableResId(context, spec.atlasResourceName)
      assertTrue("Missing packed showcase drawable for $heroId (${spec.atlasResourceName})", resId != 0)

      val opts = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
      assertNotNull("Failed decoding showcase atlas for $heroId", bmp)
      assertEquals(IdleShowcaseAssetRegistry.ATLAS_WIDTH_PX, bmp.width)
      assertEquals(IdleShowcaseAssetRegistry.ATLAS_HEIGHT_PX, bmp.height)

      // Verify transparent alpha at exterior cell corner so no opaque white box bleeds into banner
      val cornerAlpha = android.graphics.Color.alpha(bmp.getPixel(0, 0))
      assertEquals("Top-left exterior corner must be transparent for $heroId", 0, cornerAlpha)

      // Verify every frame rectangle fits strictly inside the decoded atlas bitmap
      spec.loopFrames.forEach { rect ->
        assertTrue(rect.x >= 0 && rect.y >= 0 && rect.width > 0 && rect.height > 0)
        assertTrue(rect.x + rect.width <= bmp.width)
        assertTrue(rect.y + rect.height <= bmp.height)
      }
      bmp.recycle()
    }
    assertEquals("Each production hero must have a distinct showcase atlas", 4, atlasNames.size)

    // Verify Shadow's dedicated dark showcase backdrop drawable exists
    val shadowBgResId = AndroidDrawableAtlasSource.resolveDrawableResId(
      context,
      IdleShowcaseAssetRegistry.BACKDROP_SHADOW_SHOWCASE,
    )
    assertTrue("Missing Shadow dark showcase backdrop drawable", shadowBgResId != 0)

    // Unillustrated / future placeholder characters MUST remain PLACEHOLDER_PENDING_ARTWORK
    listOf("hero_slot_04", "hero_slot_05", "hero_slot_06", "hero_future_unknown").forEach { placeholderId ->
      val spec = IdleShowcaseAssetRegistry.resolve(placeholderId)
      assertEquals(IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK, spec.artStatus)
      assertFalse("$placeholderId must NOT be promoted to production art", spec.isProductionArtwork)
      assertNull(spec.atlasResourceName)
    }
  }

  @Test
  fun `2 - collapsed static showcase vs expanded animated showcase with single-expanded mutual exclusion and distinct character themes`() {
    val fakeClock = AtomicLong(1_700_000_000_000L)
    val vm = MobiusViewModel(clockMillis = { fakeClock.get() })
    vm.enterGameFromTitle()
    vm.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN.emeraldItemId)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_tab_idle").performClick()
    composeTestRule.mainClock.advanceTimeBy(300L)
    composeTestRule.waitForIdle()

    val sonicId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID
    val tailsId = ChaosEmeraldCatalog.TAILS_CHARACTER_ID

    // Collapsed by default: static showcase artwork displayed, animated loop node does NOT exist,
    // environmental FX layer present, expand button & status & pending rewards visible.
    composeTestRule.onNodeWithTag("idle_showcase_static_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_showcase_animated_$sonicId", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("idle_bg_fx_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_expand_$sonicId", useUnmergedTree = true)
      .assertIsDisplayed()
      .assertWidthIsAtLeast(48.dp)
      .assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("idle_status_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNode(
      hasText("Coins", substring = true) and hasAnyAncestor(hasTestTag("idle_banner_$sonicId")),
      useUnmergedTree = true,
    ).assertIsDisplayed()

    // Tap Expand on Sonic -> Sonic switches to animated showcase & shows all 4 production info sections
    composeTestRule.onNodeWithTag("idle_expand_$sonicId").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("idle_showcase_animated_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_showcase_static_$sonicId", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("idle_collapse_$sonicId", useUnmergedTree = true)
      .assertIsDisplayed()
      .assertWidthIsAtLeast(48.dp)
      .assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("idle_section_identity_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_section_production_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_section_rewards_$sonicId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_section_actions_$sonicId", useUnmergedTree = true).assertIsDisplayed()

    // Expand Tails -> Sonic automatically collapses back to static state
    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_banner_$tailsId"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_expand_$tailsId").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("idle_showcase_animated_$tailsId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_showcase_animated_$sonicId", useUnmergedTree = true).assertDoesNotExist()

    // Collapse Tails via collapse button -> Tails returns to static showcase
    composeTestRule.onNodeWithTag("idle_collapse_$tailsId").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_showcase_static_$tailsId", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_showcase_animated_$tailsId", useUnmergedTree = true).assertDoesNotExist()

    // Distinct character theme checks including Shadow dark theme & Knuckles bastion theme
    val shadowTheme = CharacterIdleBannerThemes.resolve(vm.uiState.value.characterById(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!)
    val knucklesTheme = CharacterIdleBannerThemes.resolve(vm.uiState.value.characterById(ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID)!!)
    assertTrue(shadowTheme.isDarkSurface)
    assertFalse(knucklesTheme.isDarkSurface)
    assertNotEquals(shadowTheme.themeId, knucklesTheme.themeId)
  }

  @Test
  fun `3 - animations freeze cleanly when lifecycle pauses or screen becomes hidden and resume cleanly on foreground`() {
    val vm = MobiusViewModel()
    val sonic = vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val theme = CharacterIdleBannerThemes.resolve(sonic)

    val testLifecycleOwner = object : LifecycleOwner {
      val registry = LifecycleRegistry(this).apply {
        currentState = Lifecycle.State.RESUMED
      }
      override val lifecycle: Lifecycle get() = registry
    }
    var screenVisible by mutableStateOf(true)
    var expanded by mutableStateOf(true)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        CompositionLocalProvider(LocalLifecycleOwner provides testLifecycleOwner) {
          IdleShowcaseArtworkView(
            character = sonic,
            theme = theme,
            essenceColor = ChaosEmeraldColor.GREEN,
            environmentId = "env_coast",
            equippedAura = null,
            isAssigned = true,
            isExpanded = expanded,
            isScreenVisible = screenVisible,
            stageHeight = 180.dp,
            spriteSize = 150.dp,
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Active expanded state: character animates & envMotion=active
    composeTestRule.onNodeWithTag("idle_showcase_animated_${sonic.id}", useUnmergedTree = true).assertIsDisplayed()
    val activeEnvDesc = composeTestRule.onNodeWithTag("idle_bg_fx_${sonic.id}", useUnmergedTree = true)
      .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
    assertEquals("envMotion=active", activeEnvDesc)

    // Lifecycle ON_PAUSE -> both character showcase and background FX freeze cleanly
    composeTestRule.runOnUiThread {
      testLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_showcase_static_${sonic.id}", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_showcase_animated_${sonic.id}", useUnmergedTree = true).assertDoesNotExist()
    val pausedEnvDesc = composeTestRule.onNodeWithTag("idle_bg_fx_${sonic.id}", useUnmergedTree = true)
      .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
    assertEquals("envMotion=paused", pausedEnvDesc)

    // Resume lifecycle, then hide screen -> stays paused while screen is inactive
    composeTestRule.runOnUiThread {
      testLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
      screenVisible = false
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_showcase_static_${sonic.id}", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(
      "envMotion=paused",
      composeTestRule.onNodeWithTag("idle_bg_fx_${sonic.id}", useUnmergedTree = true)
        .fetchSemanticsNode().config[SemanticsProperties.StateDescription],
    )

    // Screen visible again + collapse -> character freezes static while environment stays gently active
    composeTestRule.runOnUiThread {
      screenVisible = true
      expanded = false
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_showcase_static_${sonic.id}", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(
      "envMotion=active",
      composeTestRule.onNodeWithTag("idle_bg_fx_${sonic.id}", useUnmergedTree = true)
        .fetchSemanticsNode().config[SemanticsProperties.StateDescription],
    )
  }

  @Test
  fun `4 - assignment sheet distinguishes playable vs abstract sectors, previews live hourly rates before confirmation, and updates ViewModel`() {
    val fakeClock = AtomicLong(1_700_000_000_000L)
    val vm = MobiusViewModel(clockMillis = { fakeClock.get() })
    val state = vm.uiState.value
    val sonic = state.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val lockedHero = state.characterById("hero_slot_06")!!

    // Guardrail check: Canyon Run remains strictly excluded from Idle assignment
    assertTrue(
      IdleOperationsEngine.assignCharacter(
        character = sonic,
        currentAssignment = null,
        regionId = MobiusLocationCatalog.CANYON_RUN_ID,
        category = IdleProductionCategory.RING_SWEEP,
        essenceColor = ChaosEmeraldColor.GREEN,
        nowMillis = fakeClock.get(),
      ) is IdleAssignResult.Rejected,
    )
    assertTrue(
      IdleOperationsEngine.assignCharacter(
        character = lockedHero,
        currentAssignment = null,
        regionId = IdleOperationsCatalog.REGION_FRONTIER_COAST,
        category = IdleProductionCategory.RING_SWEEP,
        essenceColor = ChaosEmeraldColor.GREEN,
        nowMillis = fakeClock.get(),
      ) is IdleAssignResult.Rejected,
    )

    var showSheet by mutableStateOf(true)
    composeTestRule.setContent {
      MobiusHeroesTheme {
        if (showSheet) {
          IdleAssignmentBottomSheet(
            character = sonic,
            currentAssignment = vm.uiState.value.idleAssignments[sonic.id],
            regions = vm.uiState.value.idleOperationRegions,
            equippedItem = vm.uiState.value.equippedHeldItemFor(sonic.id),
            onDismiss = { showSheet = false },
            onConfirmAssign = { regionId, category, color ->
              vm.assignIdleCharacter(sonic.id, regionId, category, color)
            },
            onUnassign = { vm.unassignIdleCharacter(sonic.id) },
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Playable zone vs Abstract survey labels are both clearly surfaced; Canyon Run never appears
    composeTestRule.onNodeWithText("PLAYABLE ZONE", substring = true, useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onAllNodesWithText("ABSTRACT SURVEY", substring = true, useUnmergedTree = true)
      .onFirst()
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Canyon Run", substring = true, useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("idle_assignment_preview_card", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()

    // Capture initial hourly preview under Frontier Coast + Ring Sweep + Green Essence
    val initialRates = IdleOperationsEngine.evaluateProduction(
      assignment = vm.uiState.value.idleAssignments[sonic.id],
      character = sonic,
      nowMillis = fakeClock.get(),
    )
    composeTestRule.onNodeWithText("+${initialRates.ringsPerHour}/h Coins", substring = true, useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()

    // Change sector to Harmonic Relay + Essence Distill + White Essence -> preview updates BEFORE confirming
    composeTestRule.onNodeWithTag("idle_sheet_region_${IdleOperationsCatalog.REGION_EMERALD_VANGUARD}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_sheet_category_${IdleProductionCategory.ESSENCE_EXTRACTION.name}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_sheet_essence_white").performClick()
    composeTestRule.waitForIdle()

    val previewRates = IdleOperationsEngine.evaluateProduction(
      assignment = vm.uiState.value.idleAssignments[sonic.id]!!.copy(
        regionId = IdleOperationsCatalog.REGION_EMERALD_VANGUARD,
        category = IdleProductionCategory.ESSENCE_EXTRACTION,
        assignedEssenceColor = ChaosEmeraldColor.WHITE,
      ),
      character = sonic,
      nowMillis = fakeClock.get(),
    )
    assertNotEquals(initialRates.ringsPerHour, previewRates.ringsPerHour)
    composeTestRule.onNodeWithText("+${previewRates.ringsPerHour}/h Coins", substring = true, useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()

    // Confirm -> ViewModel receives exact selected sector, category & essence color
    composeTestRule.onNodeWithTag("idle_confirm_assign_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    val saved = vm.uiState.value.idleAssignments[sonic.id]!!
    assertEquals(IdleOperationsCatalog.REGION_EMERALD_VANGUARD, saved.regionId)
    assertEquals(IdleProductionCategory.ESSENCE_EXTRACTION, saved.category)
    assertEquals(ChaosEmeraldColor.WHITE, saved.assignedEssenceColor)
  }

  @Test
  fun `5 - large expandable roster unlocks UNIT-06 with honest ARTWORK PENDING showcase, and CLAIM ALL updates wallet once`() {
    val fakeClock = AtomicLong(1_700_000_000_000L)
    val vm = MobiusViewModel(clockMillis = { fakeClock.get() })
    vm.enterGameFromTitle()
    // Unlock hero_slot_06 (UNIT-06) via Shop & advance 10h to verify MAXED_CAP presentation
    vm.purchaseShopItem("shop_03")
    vm.clearStatusMessage()
    assertTrue(vm.uiState.value.characterById("hero_slot_06")!!.isUnlocked)

    fakeClock.addAndGet(10L * 3_600_000L)
    vm.refreshIdleProduction()

    val sonicMaxOut = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertEquals(IdleAssignmentStatus.MAXED_CAP, sonicMaxOut.status)

    // Phase 6A/6B economy invariant: equipping Red Emerald on Shadow must not alter idle hourly output
    val shadowBefore = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!
    vm.equipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    vm.refreshIdleProduction()
    val shadowAfter = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!
    assertEquals(shadowBefore.ringsPerHour, shadowAfter.ringsPerHour)
    assertEquals(shadowBefore.shardsPerHour, shadowAfter.shardsPerHour)
    assertEquals(shadowBefore.essencePerHour, shadowAfter.essencePerHour, 0.0001f)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        IdleScreen(
          state = vm.uiState.collectAsStateCompat(),
          onSelectSubTab = vm::selectIdleSubTab,
          onAssignBannerEnvironment = vm::assignBannerEnvironment,
          onAssignIdleOperation = { c, r, cat, col -> vm.assignIdleCharacter(c, r, cat, col) },
          onUnassignIdleOperation = vm::unassignIdleCharacter,
          onRefreshIdle = { vm.refreshIdleProduction() },
          onClaimBanner = vm::claimIdleBanner,
          onClaimAllBanners = vm::claimAllIdleBanners,
          onLevelUpCharacter = vm::levelUpCharacterFromBanner,
          onOpenCharacterProgression = { vm.openCharacterProgression(it) },
          onToggleFriendAssist = vm::toggleFriendAssist,
          onPurchaseShopItem = vm::purchaseShopItem,
          onPurchaseShopItemWithToken = vm::purchaseShopItemWithToken,
          onEquipHeldItem = vm::equipHeldItem,
          onClaimMissionReward = vm::claimMissionReward,
          topPadding = PaddingValues(0.dp),
        )
      }
    }
    composeTestRule.waitForIdle()

    // Scroll to Shadow (production showcase) and hero_slot_06 (placeholder showcase)
    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_banner_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_showcase_static_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}", useUnmergedTree = true)
      .assertIsDisplayed()

    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_banner_hero_slot_06"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_art_pending_hero_slot_06", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNode(
      hasText("ARTWORK PENDING") and hasAnyAncestor(hasTestTag("idle_banner_hero_slot_06")),
      useUnmergedTree = true,
    ).assertIsDisplayed()

    // Scroll back up & test CLAIM ALL idempotency + restrained confirmation pill
    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_collection_summary_card"))
    composeTestRule.waitForIdle()

    val coinsBefore = vm.uiState.value.wallet.goldRings
    val shardsBefore = vm.uiState.value.wallet.chaosShards
    composeTestRule.onNodeWithTag("idle_claim_all_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    val coinsAfter = vm.uiState.value.wallet.goldRings
    val shardsAfter = vm.uiState.value.wallet.chaosShards
    assertTrue(coinsAfter > coinsBefore)
    assertTrue(shardsAfter > shardsBefore)
    composeTestRule.onNodeWithTag("idle_collection_feedback_pill", useUnmergedTree = true).assertIsDisplayed()

    // Second immediate claim attempt yields zero extra coins/shards
    vm.claimAllIdleBanners()
    assertEquals(coinsAfter, vm.uiState.value.wallet.goldRings)
    assertEquals(shardsAfter, vm.uiState.value.wallet.chaosShards)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w320dp-h640dp-mdpi")
  fun `6 - narrow 320dp phone preserves readable expanded actions and 48dp touch targets`() {
    val fakeClock = AtomicLong(1_700_000_000_000L)
    val vm = MobiusViewModel(clockMillis = { fakeClock.get() })
    vm.enterGameFromTitle()

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_tab_idle").performClick()
    composeTestRule.waitForIdle()

    val sonicId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID
    composeTestRule.onNodeWithTag("idle_expand_$sonicId").assertHeightIsAtLeast(48.dp).performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("idle_collapse_$sonicId").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_section_actions_$sonicId"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_claim_$sonicId").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("idle_assign_$sonicId").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("idle_level_up_$sonicId").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("idle_banner_unassign_$sonicId").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
  }
}

@androidx.compose.runtime.Composable
private fun kotlinx.coroutines.flow.StateFlow<com.example.ui.state.MobiusUiState>.collectAsStateCompat(): com.example.ui.state.MobiusUiState {
  val state by collectAsState()
  return state
}
