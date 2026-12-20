package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.persistence.MobiusPersistenceCodec
import com.example.data.persistence.SharedPreferencesMobiusPersistence
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleAssignmentStatus
import com.example.domain.model.IdleProductionCategory
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.IdleAssignResult
import com.example.domain.progression.IdleCollectionResult
import com.example.domain.progression.IdleOperationsCatalog
import com.example.domain.progression.IdleOperationsEngine
import com.example.domain.world.MobiusLocationCatalog
import com.example.ui.idle.BannerFrameStyle
import com.example.ui.idle.CharacterIdleBannerThemes
import com.example.ui.state.MobiusViewModel
import com.example.ui.state.MobiusViewModelFactory
import com.example.ui.theme.MobiusHeroesTheme
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class Phase6BIdleOperationsTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `1 - idle production supports Rings, Chaos Shards, and all 7 Chaos Emerald Essence colors with affinity and specialty differentiation`() {
    val vm = MobiusViewModel()
    val state = vm.uiState.value

    // Verify approved regions collectively cover all 7 Chaos Emerald Essence colors
    val coveredColors = IdleOperationsCatalog.regions.flatMap { it.supportedEssenceColors }.toSet()
    assertEquals(ChaosEmeraldColor.entries.toSet(), coveredColors)

    val sonic = state.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val tails = state.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!
    val shadow = state.characterById(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!
    val t0 = 1_700_000_000_000L

    // Affinity modifier: Sonic produces higher Essence/hr on Green (preferred) than Blue (non-preferred) in Frontier Coast
    val sonicGreen = IdleAssignmentState(
      characterId = sonic.id,
      regionId = IdleOperationsCatalog.REGION_FRONTIER_COAST,
      environmentId = "env_coast",
      category = IdleProductionCategory.ESSENCE_EXTRACTION,
      assignedEssenceColor = ChaosEmeraldColor.GREEN,
      startedAtMillis = t0,
      lastCollectedAtMillis = t0,
    )
    val sonicBlue = sonicGreen.copy(assignedEssenceColor = ChaosEmeraldColor.BLUE)
    val outGreen = IdleOperationsEngine.evaluateProduction(sonicGreen, sonic, t0 + 3_600_000L)
    val outBlue = IdleOperationsEngine.evaluateProduction(sonicBlue, sonic, t0 + 3_600_000L)
    assertTrue(outGreen.isAffinityBoostActive)
    assertFalse(outBlue.isAffinityBoostActive)
    assertTrue("Preferred Green affinity must yield higher Essence/hr", outGreen.essencePerHour > outBlue.essencePerHour)

    // No single character is universally best across all resource roles
    val sameRegion = IdleOperationsCatalog.REGION_FRONTIER_COAST
    val sonicRingsRole = IdleOperationsEngine.evaluateProduction(
      sonicGreen.copy(category = IdleProductionCategory.RING_SWEEP),
      sonic,
      t0 + 3_600_000L,
    )
    val tailsRingsRole = IdleOperationsEngine.evaluateProduction(
      sonicGreen.copy(characterId = tails.id, category = IdleProductionCategory.RING_SWEEP, assignedEssenceColor = ChaosEmeraldColor.BLUE),
      tails,
      t0 + 3_600_000L,
    )
    assertTrue("Sonic excels in Ring Sweep over Tails", sonicRingsRole.ringsPerHour > tailsRingsRole.ringsPerHour)

    val sonicShardRole = IdleOperationsEngine.evaluateProduction(
      sonicGreen.copy(category = IdleProductionCategory.SHARD_SURVEY),
      sonic,
      t0 + 3_600_000L,
    )
    val tailsShardRole = IdleOperationsEngine.evaluateProduction(
      sonicGreen.copy(characterId = tails.id, category = IdleProductionCategory.SHARD_SURVEY, assignedEssenceColor = ChaosEmeraldColor.BLUE),
      tails,
      t0 + 3_600_000L,
    )
    assertTrue("Tails excels in Shard Survey over Sonic", tailsShardRole.shardsPerHour > sonicShardRole.shardsPerHour)

    // Equipping Physical Green Emerald on Sonic must NOT multiply or duplicate Idle yield
    val emeraldGreen = state.heldItemById(ChaosEmeraldColor.GREEN.emeraldItemId)!!
    val outWithEmerald = IdleOperationsEngine.evaluateProduction(
      assignment = sonicGreen,
      character = sonic,
      nowMillis = t0 + 3_600_000L,
      equippedItem = emeraldGreen,
    )
    assertEquals(outGreen.ringsPerHour, outWithEmerald.ringsPerHour)
    assertEquals(outGreen.shardsPerHour, outWithEmerald.shardsPerHour)
    assertEquals(outGreen.essencePerHour, outWithEmerald.essencePerHour, 0.0001f)

    // Shadow on Industrial Red receives affinity boost and collects into shared Red Essence balance
    val shadowClock = AtomicLong(t0)
    val shadowVm = MobiusViewModel(clockMillis = { shadowClock.get() })
    val startRed = shadowVm.uiState.value.essenceCount(ChaosEmeraldColor.RED)
    val startRings = shadowVm.uiState.value.wallet.goldRings
    shadowVm.assignIdleCharacter(
      characterId = shadow.id,
      regionId = IdleOperationsCatalog.REGION_INDUSTRIAL_SURGE,
      category = IdleProductionCategory.ESSENCE_EXTRACTION,
      essenceColor = ChaosEmeraldColor.RED,
    )
    shadowClock.addAndGet(4L * 3_600_000L)
    shadowVm.claimIdleBanner(shadow.id)
    assertTrue(shadowVm.uiState.value.wallet.goldRings > startRings)
    assertTrue(shadowVm.uiState.value.essenceCount(ChaosEmeraldColor.RED) > startRed)
  }

  @Test
  fun `2 - assignment validation blocks locked characters, placeholder World Map locations, duplicate non-explicit swaps, and unsupported essence colors`() {
    val vm = MobiusViewModel()
    val state = vm.uiState.value
    val sonic = state.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val lockedHero = state.characterById("hero_slot_06")!!
    val now = 1_700_000_000_000L

    // Locked character cannot be assigned
    val lockedRes = IdleOperationsEngine.assignCharacter(
      character = lockedHero,
      currentAssignment = null,
      regionId = IdleOperationsCatalog.REGION_FRONTIER_COAST,
      category = IdleProductionCategory.BALANCED_PATROL,
      essenceColor = ChaosEmeraldColor.GREEN,
      nowMillis = now,
    )
    assertTrue(lockedRes is IdleAssignResult.Rejected)

    // Placeholder / Planned Planet Mobius World Map entries (e.g., Canyon Run, Green Hill Zone) strictly rejected
    val plannedRes = IdleOperationsEngine.assignCharacter(
      character = sonic,
      currentAssignment = null,
      regionId = MobiusLocationCatalog.CANYON_RUN_ID,
      category = IdleProductionCategory.RING_SWEEP,
      essenceColor = ChaosEmeraldColor.GREEN,
      nowMillis = now,
    )
    assertTrue(plannedRes is IdleAssignResult.Rejected)
    assertFalse(IdleOperationsCatalog.isApprovedOperationRegion(MobiusLocationCatalog.CANYON_RUN_ID))
    assertFalse(IdleOperationsCatalog.isApprovedOperationRegion("loc_green_hill_zone"))

    // Region-incompatible Essence color rejected (Frontier Coast produces Green/Blue, not Red)
    val badColorRes = IdleOperationsEngine.assignCharacter(
      character = sonic,
      currentAssignment = null,
      regionId = IdleOperationsCatalog.REGION_FRONTIER_COAST,
      category = IdleProductionCategory.RING_SWEEP,
      essenceColor = ChaosEmeraldColor.RED,
      nowMillis = now,
    )
    assertTrue(badColorRes is IdleAssignResult.Rejected)

    // Prevent implicit duplicate/override when allowReassignment == false
    val existing = state.idleAssignments[sonic.id]
    val duplicateRes = IdleOperationsEngine.assignCharacter(
      character = sonic,
      currentAssignment = existing,
      regionId = IdleOperationsCatalog.REGION_RUINS_SURVEY,
      category = IdleProductionCategory.SHARD_SURVEY,
      essenceColor = ChaosEmeraldColor.PURPLE,
      nowMillis = now,
      allowReassignment = false,
    )
    assertTrue(duplicateRes is IdleAssignResult.Rejected)

    // Unassigning clears regionId while banking already-accrued rewards safely
    val clock = AtomicLong(now)
    val opsVm = MobiusViewModel(clockMillis = { clock.get() })
    clock.addAndGet(2L * 3_600_000L)
    val accruedBeforeUnassign = opsVm.uiState.value.idleComputedOutputFor(sonic.id)!!
    assertTrue(accruedBeforeUnassign.uncollectedRings > 0)

    opsVm.unassignIdleCharacter(sonic.id)
    val afterUnassignAssignment = opsVm.uiState.value.idleAssignments[sonic.id]!!
    assertNull(afterUnassignAssignment.regionId)
    assertTrue(afterUnassignAssignment.accumulatedCarryRings > 0)
  }

  @Test
  fun `3 - offline accumulation across ViewModel restart, max cap, duplicate replay prevention, clock rollback, and overflow safety`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsName = "phase6b_offline_test_${System.nanoTime()}"
    val fakeClock = AtomicLong(1_700_000_000_000L)

    val session1 = MobiusViewModelFactory(
      persistence = SharedPreferencesMobiusPersistence(context, prefsName = prefsName),
      clockMillis = { fakeClock.get() },
    ).create(MobiusViewModel::class.java)

    // Collect initial seeded rewards so Sonic starts at 0 carry with anchor at T0
    session1.claimAllIdleBanners()
    session1.assignIdleCharacter(
      characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      regionId = IdleOperationsCatalog.REGION_FRONTIER_COAST,
      category = IdleProductionCategory.RING_SWEEP,
      essenceColor = ChaosEmeraldColor.GREEN,
    )
    val emptyOutput = session1.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertEquals(0, emptyOutput.uncollectedRings)
    assertEquals(IdleAssignmentStatus.PRODUCING, emptyOutput.status)

    // Advance clock 5 hours while app is closed, then recreate ViewModel from persistence
    fakeClock.addAndGet(5L * 3_600_000L)
    val session2 = MobiusViewModelFactory(
      persistence = SharedPreferencesMobiusPersistence(context, prefsName = prefsName),
      clockMillis = { fakeClock.get() },
    ).create(MobiusViewModel::class.java)

    val after5Hours = session2.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertEquals(IdleAssignmentStatus.READY_TO_COLLECT, after5Hours.status)
    assertEquals(5L * 3_600_000L, after5Hours.elapsedMillis)
    assertTrue(after5Hours.uncollectedRings >= 200)
    assertTrue(after5Hours.uncollectedEssence >= 3)

    // Advance past 8h max cap (total 36 hours) -> clamped to exact 8h window & marked MAXED_CAP
    fakeClock.addAndGet(31L * 3_600_000L)
    session2.refreshIdleProduction()
    val cappedOutput = session2.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertEquals(IdleOperationsCatalog.balanceConfig.maxAccumulationWindowMillis, cappedOutput.elapsedMillis)
    assertEquals(IdleAssignmentStatus.MAXED_CAP, cappedOutput.status)
    assertEquals(1f, cappedOutput.progressFraction, 0.001f)

    // Claim once -> succeeds; second rapid claim -> blocked with zero additional payout
    val ringsBeforeClaim = session2.uiState.value.wallet.goldRings
    val greenBeforeClaim = session2.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)
    session2.claimIdleBanner(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)
    val ringsAfterFirstClaim = session2.uiState.value.wallet.goldRings
    val greenAfterFirstClaim = session2.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)
    assertTrue(ringsAfterFirstClaim > ringsBeforeClaim)
    assertTrue(greenAfterFirstClaim > greenBeforeClaim)

    session2.claimIdleBanner(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)
    assertEquals(ringsAfterFirstClaim, session2.uiState.value.wallet.goldRings)
    assertEquals(greenAfterFirstClaim, session2.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))

    // Explicit token replay check in pure engine
    val assignmentSnapshot = session2.uiState.value.idleAssignments[ChaosEmeraldCatalog.SONIC_CHARACTER_ID]!!
    val seededStale = assignmentSnapshot.copy(
      lastCollectedAtMillis = 1_700_000_000_000L,
      collectionNonce = 0L,
      accumulatedCarryRings = 999,
    )
    val staleToken = IdleOperationsEngine.buildClaimToken(seededStale)
    val replayResult = IdleOperationsEngine.collectAssignment(
      character = session2.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!,
      assignment = seededStale,
      nowMillis = fakeClock.get(),
      processedTokens = session2.uiState.value.processedIdleClaimTokens + staleToken,
    )
    assertTrue(replayResult is IdleCollectionResult.DuplicateBlocked)

    // Clock rollback safety (nowMillis < lastCollectedAtMillis) + invalid <= 0 timestamp
    val rolledBack = IdleOperationsEngine.evaluateProduction(
      assignment = assignmentSnapshot,
      character = session2.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!,
      nowMillis = assignmentSnapshot.lastCollectedAtMillis - 600_000L,
    )
    assertTrue(rolledBack.clockAnomalous)
    assertEquals(0L, rolledBack.elapsedMillis)
    assertEquals(0, rolledBack.uncollectedRings)

    // Integer overflow protection
    assertEquals(Int.MAX_VALUE, IdleOperationsEngine.safeAddNonNegative(Int.MAX_VALUE - 10, 5000))
    assertEquals(0, IdleOperationsEngine.safeAddNonNegative(-50, -10))

    // Codec sanitization strips locked characters & unapproved/placeholder regions
    val sanitized = MobiusPersistenceCodec.sanitizeIdleAssignments(
      rawAssignments = mapOf(
        "hero_slot_06" to assignmentSnapshot.copy(characterId = "hero_slot_06"),
        ChaosEmeraldCatalog.SONIC_CHARACTER_ID to assignmentSnapshot.copy(regionId = MobiusLocationCatalog.CANYON_RUN_ID),
      ),
      unlockedCharacterIds = setOf(ChaosEmeraldCatalog.SONIC_CHARACTER_ID),
      nowMillis = fakeClock.get(),
    )
    assertFalse("Locked hero_slot_06 must be stripped", sanitized.containsKey("hero_slot_06"))
    assertNull("Placeholder Canyon Run region must be stripped", sanitized[ChaosEmeraldCatalog.SONIC_CHARACTER_ID]?.regionId)
  }

  @Test
  fun `4 - distinct character banner themes render in Idle UI, allow sector and essence assignment, collect into shared balances, and preserve Emerald aura`() {
    val fakeClock = AtomicLong(1_700_000_000_000L)
    val vm = MobiusViewModel(clockMillis = { fakeClock.get() })
    vm.enterGameFromTitle()
    vm.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN.emeraldItemId)

    // Verify all characters have distinct theme identities & bespoke frame styles
    val sonicTheme = CharacterIdleBannerThemes.resolve(vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!)
    val tailsTheme = CharacterIdleBannerThemes.resolve(vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!)
    val knucklesTheme = CharacterIdleBannerThemes.resolve(vm.uiState.value.characterById(ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID)!!)
    val shadowTheme = CharacterIdleBannerThemes.resolve(vm.uiState.value.characterById(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!)
    assertEquals(4, setOf(sonicTheme.themeId, tailsTheme.themeId, knucklesTheme.themeId, shadowTheme.themeId).size)
    assertEquals(4, setOf(sonicTheme.frameStyle, tailsTheme.frameStyle, knucklesTheme.frameStyle, shadowTheme.frameStyle).size)
    assertFalse(sonicTheme.isDarkSurface)
    assertTrue(shadowTheme.isDarkSurface)
    assertEquals(BannerFrameStyle.SPEED_STREAK_CHEVRON, sonicTheme.frameStyle)
    assertEquals(BannerFrameStyle.CHAOS_CREST_DARK, shadowTheme.frameStyle)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Navigate to Idle tab
    composeTestRule.onNodeWithTag("nav_tab_idle").performClick()
    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.waitForIdle()

    // Collection summary card & Sonic's themed banner + Emerald aura visible
    composeTestRule.onNodeWithTag("idle_collection_summary_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("idle_banner_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}").assertIsDisplayed()
    composeTestRule.onNode(
      hasTestTag("emerald_aura_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}_green") and
        hasAnyAncestor(hasTestTag("idle_banner_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}")),
      useUnmergedTree = true,
    ).assertIsDisplayed()

    // Scroll to Shadow's dark themed banner in expandable LazyColumn
    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_banner_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_banner_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}").assertIsDisplayed()

    // Scroll back to Sonic banner & open assignment sheet to switch Sonic to Harmonic Relay + White Essence
    composeTestRule.onNodeWithTag("idle_banners_list")
      .performScrollToNode(hasTestTag("idle_banner_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_assign_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("idle_sheet_region_${IdleOperationsCatalog.REGION_EMERALD_VANGUARD}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_sheet_essence_white").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_confirm_assign_button").performClick()
    composeTestRule.waitForIdle()

    val updatedAssignment = vm.uiState.value.idleAssignments[ChaosEmeraldCatalog.SONIC_CHARACTER_ID]!!
    assertEquals(IdleOperationsCatalog.REGION_EMERALD_VANGUARD, updatedAssignment.regionId)
    assertEquals(ChaosEmeraldColor.WHITE, updatedAssignment.assignedEssenceColor)

    // Collect Sonic's accrued rewards from UI -> shared wallet & essence inventory increase
    val ringsBefore = vm.uiState.value.wallet.goldRings
    composeTestRule.onNodeWithTag("idle_claim_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.wallet.goldRings > ringsBefore)

    // Unassign Sonic via sheet -> badge updates cleanly to UNASSIGNED
    composeTestRule.onNodeWithTag("idle_assign_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_unassign_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_status_${ChaosEmeraldCatalog.SONIC_CHARACTER_ID}").assertIsDisplayed()
    composeTestRule.onNodeWithText("UNASSIGNED").assertIsDisplayed()

    // Ensure Phase 6A & World Map regressions stay intact
    assertNotEquals(0, vm.uiState.value.essenceDefinitions.size)
    assertFalse(vm.enterWorldLocation(MobiusLocationCatalog.CANYON_RUN_ID))
  }
}
