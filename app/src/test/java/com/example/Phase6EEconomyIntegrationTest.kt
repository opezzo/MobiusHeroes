package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.persistence.InMemoryMobiusPersistence
import com.example.data.persistence.MobiusPersistenceCodec
import com.example.data.persistence.SharedPreferencesMobiusPersistence
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterAffinityState
import com.example.domain.model.EconomyWallet
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleProductionCategory
import com.example.domain.model.IdleSubTab
import com.example.domain.model.MainTab
import com.example.domain.model.PersistentMobiusState
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.EquipHeldItemResult
import com.example.domain.progression.EquipmentEngine
import com.example.domain.progression.IdleOperationsCatalog
import com.example.domain.progression.IdleOperationsEngine
import com.example.domain.shop.ShopCatalog
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusLocationCatalog
import com.example.ui.components.formatHudBalance
import com.example.ui.state.MobiusViewModel
import com.example.ui.state.MobiusViewModelFactory
import com.example.ui.theme.MobiusHeroesTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class Phase6EEconomyIntegrationTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `1 - playable stage completion grants canonical Coins Shards Essence and Emeralds and syncs HUD`() {
    var fakeNow = 10_000_000L
    val persistence = InMemoryMobiusPersistence()
    val vm = MobiusViewModel(persistence = persistence, clockMillis = { fakeNow })
    vm.enterGameFromTitle()

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    val startCoins = vm.uiState.value.wallet.goldRings
    val startShards = vm.uiState.value.wallet.chaosShards
    val startGreen = vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)
    val startBlue = vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE)
    val startYellow = vm.uiState.value.essenceCount(ChaosEmeraldColor.YELLOW)
    val startRed = vm.uiState.value.essenceCount(ChaosEmeraldColor.RED)
    val startWhite = vm.uiState.value.essenceCount(ChaosEmeraldColor.WHITE)

    composeTestRule.runOnIdle {
      // Act 1 clear with 25 stage rings -> +160 first-clear + 25 = +185 Coins, +8 Shards, +2 Green, +1 Blue, Blue Emerald
      vm.recordActCompleted(
        levelId = "z1_a1_frontier_coast",
        zoneId = "zone_1",
        nextLevelId = "z1_a2_frontier_coast",
        collectedRings = 25,
      )
    }
    composeTestRule.waitForIdle()

    assertEquals(startCoins + 185, vm.uiState.value.wallet.goldRings)
    assertEquals(startShards + 8, vm.uiState.value.wallet.chaosShards)
    assertEquals(startGreen + 2, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))
    assertEquals(startBlue + 1, vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE))
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    composeTestRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains(formatHudBalance(vm.uiState.value.wallet.goldRings), substring = true)
    composeTestRule.onNodeWithTag("hud_chaos_shards")
      .assertTextContains(formatHudBalance(vm.uiState.value.wallet.chaosShards), substring = true)

    // Replay Act 1: must NOT duplicate Blue Emerald or first-clear grant; awards replay Coins/Shards/Essence
    composeTestRule.runOnIdle {
      vm.recordActCompleted(
        levelId = "z1_a1_frontier_coast",
        zoneId = "zone_1",
        nextLevelId = "z1_a2_frontier_coast",
        collectedRings = 10,
      )
    }
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    assertEquals(startCoins + 185 + 65 + 10, vm.uiState.value.wallet.goldRings)
    assertEquals(startShards + 8 + 2, vm.uiState.value.wallet.chaosShards)
    assertEquals(startGreen + 3, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))

    // Real campaign Acts 2 & 3 IDs award Yellow & White Physical Emeralds + Essence + Coins/Shards
    composeTestRule.runOnIdle {
      vm.recordActCompleted(
        levelId = "z1_a2_frontier_coast",
        zoneId = "zone_1",
        nextLevelId = "z1_a3_frontier_coast",
        collectedRings = 20,
      )
      vm.recordActCompleted(
        levelId = "z1_a3_frontier_coast",
        zoneId = "zone_1",
        nextLevelId = null,
        collectedRings = 30,
      )
    }
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.YELLOW.emeraldItemId])
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.WHITE.emeraldItemId])
    assertEquals(startYellow + 2, vm.uiState.value.essenceCount(ChaosEmeraldColor.YELLOW))
    assertEquals(startRed + 2, vm.uiState.value.essenceCount(ChaosEmeraldColor.RED))
    assertEquals(startWhite + 2, vm.uiState.value.essenceCount(ChaosEmeraldColor.WHITE))
    // Shop reflects gameplay-earned Blue, Yellow, White Emeralds as already owned
    assertTrue(vm.uiState.value.shopListings.first { it.id == "shop_emerald_blue" }.isPurchased)
    assertTrue(vm.uiState.value.shopListings.first { it.id == "shop_emerald_yellow" }.isPurchased)
    assertTrue(vm.uiState.value.shopListings.first { it.id == "shop_emerald_white" }.isPurchased)
  }

  @Test
  fun `2 - idle claims respect 8h cap clock rollback equipment invariance and update canonical HUD`() {
    var fakeNow = 20_000_000L
    val persistence = InMemoryMobiusPersistence()
    val vm = MobiusViewModel(persistence = persistence, clockMillis = { fakeNow })
    vm.enterGameFromTitle()

    // Equip Green Emerald on Sonic -> idle hourly output must stay unaffected by held gear
    val rateBeforeEquip = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.ringsPerHour
    vm.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN.emeraldItemId)
    val rateAfterEquip = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.ringsPerHour
    assertEquals(rateBeforeEquip, rateAfterEquip)

    // Advance 12 hours -> accumulation must cap strictly at 8h window
    fakeNow += 12L * 3_600_000L
    vm.refreshIdleProduction(fakeNow)
    val cappedOut = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertTrue(cappedOut.isMaxAccumulationReached)
    assertEquals(8L * 3_600_000L, cappedOut.elapsedMillis)

    // Clock rollback must clamp elapsed to 0 without negative payouts
    val rollbackOut = IdleOperationsEngine.evaluateProduction(
      assignment = vm.uiState.value.idleAssignments[ChaosEmeraldCatalog.SONIC_CHARACTER_ID],
      character = vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!,
      nowMillis = fakeNow - 24L * 3_600_000L,
    )
    assertTrue(rollbackOut.clockAnomalous)
    assertEquals(0L, rollbackOut.elapsedMillis)

    val startCoins = vm.uiState.value.wallet.goldRings
    val startShards = vm.uiState.value.wallet.chaosShards
    val startGreen = vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)

    vm.claimIdleBannerAt(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, fakeNow)
    assertTrue(vm.uiState.value.wallet.goldRings > startCoins)
    assertTrue(vm.uiState.value.wallet.chaosShards > startShards)
    assertTrue(vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN) > startGreen)

    // Immediate second claim yields zero extra rewards (exactly-once token & reset anchor)
    val coinsAfterClaim = vm.uiState.value.wallet.goldRings
    val shardsAfterClaim = vm.uiState.value.wallet.chaosShards
    val greenAfterClaim = vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)
    vm.claimIdleBannerAt(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, fakeNow)
    assertEquals(coinsAfterClaim, vm.uiState.value.wallet.goldRings)
    assertEquals(shardsAfterClaim, vm.uiState.value.wallet.chaosShards)
    assertEquals(greenAfterClaim, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))

    // Switching idle sector retains accrued rewards cleanly without losing carry
    fakeNow += 3L * 3_600_000L
    vm.refreshIdleProduction(fakeNow)
    val accruedRings = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.uncollectedRings
    assertTrue(accruedRings > 0)
    vm.assignIdleCharacter(
      characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      regionId = IdleOperationsCatalog.REGION_EMERALD_VANGUARD,
      category = IdleProductionCategory.ESSENCE_EXTRACTION,
      essenceColor = ChaosEmeraldColor.WHITE,
    )
    val postSwitchOut = vm.uiState.value.idleComputedOutputFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertTrue(postSwitchOut.uncollectedRings >= accruedRings)
  }

  @Test
  fun `3 - shop purchases across all categories sync with held vault future rejections and zero MTX`() {
    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())
    vm.enterGameFromTitle()

    // Grant plenty of Shards & Coins via mission claims + Act clears for end-to-end Shop validation
    vm.claimMissionReward("mission_rw_1_1")
    vm.claimMissionReward("mission_rw_1_2")
    vm.claimMissionReward("mission_rw_2_1")

    // Cyan & Purple Emeralds granted by missions -> Shop marks them purchased and blocks duplicate purchase
    assertFalse(vm.purchaseShopItemWithToken("shop_emerald_cyan", "tx_dup_cyan"))
    assertFalse(vm.purchaseShopItemWithToken("shop_emerald_purple", "tx_dup_purple"))

    // Buy a Held Relic using Coins, then equip it on Tails and confirm duplicate purchase blocked
    val coinsBeforeRelic = vm.uiState.value.wallet.goldRings
    assertTrue(vm.purchaseShopItemWithToken("shop_relic_ring_magnet", "tx_relic_magnet"))
    assertEquals(coinsBeforeRelic - 380, vm.uiState.value.wallet.goldRings)
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldCatalog.RELIC_RING_MAGNET_CHARM_ID])
    assertFalse(vm.purchaseShopItemWithToken("shop_relic_ring_magnet", "tx_relic_magnet_2"))

    vm.equipHeldItem(ChaosEmeraldCatalog.TAILS_CHARACTER_ID, ChaosEmeraldCatalog.RELIC_RING_MAGNET_CHARM_ID)
    assertEquals(
      ChaosEmeraldCatalog.RELIC_RING_MAGNET_CHARM_ID,
      vm.uiState.value.equippedItemByCharacter[ChaosEmeraldCatalog.TAILS_CHARACTER_ID],
    )

    // Buy Essence with Coins and spend on character progression
    val startYellow = vm.uiState.value.essenceCount(ChaosEmeraldColor.YELLOW)
    assertTrue(vm.purchaseShopItemWithToken("shop_essence_yellow", "tx_buy_yellow"))
    assertEquals(startYellow + 2, vm.uiState.value.essenceCount(ChaosEmeraldColor.YELLOW))

    // Buy Blue Emerald via Shards and verify one-time ownership lock
    val startShards = vm.uiState.value.wallet.chaosShards
    assertTrue(vm.purchaseShopItemWithToken("shop_emerald_blue", "tx_buy_blue_emerald"))
    assertEquals(startShards - 35, vm.uiState.value.wallet.chaosShards)
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    assertFalse(vm.purchaseShopItemWithToken("shop_emerald_blue", "tx_buy_blue_emerald_again"))

    // Future offer cannot be purchased and leaves wallet unchanged
    val walletSnapshot = vm.uiState.value.wallet
    assertFalse(vm.purchaseShopItemWithToken("shop_future_emerald_trial_relic", "tx_future_1"))
    assertEquals(walletSnapshot, vm.uiState.value.wallet)

    // Duplicate transaction token is idempotently rejected even for repeatable offers
    assertTrue(vm.purchaseShopItemWithToken("shop_01", "tx_repeat_guard"))
    val coinsAfterFirst = vm.uiState.value.wallet.goldRings
    assertFalse(vm.purchaseShopItemWithToken("shop_01", "tx_repeat_guard"))
    assertEquals(coinsAfterFirst, vm.uiState.value.wallet.goldRings)

    // Zero microtransactions anywhere in catalog
    assertTrue(
      ShopCatalog.defaultShopListings().none {
        it.title.contains("USD", ignoreCase = true) ||
          it.title.contains("$") ||
          it.description.contains("real-money", ignoreCase = true) ||
          it.description.contains("microtransaction", ignoreCase = true) && !it.description.contains("zero microtransactions", ignoreCase = true)
      },
    )
  }

  @Test
  fun `4 - essence affinity discounts duplicate upgrade token protection and single-slot held equipment rules`() {
    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())

    // Sonic (Green preferred: 1 cost) vs Shadow (Red preferred: 1 cost) vs Tails (Pending: 2 cost)
    val startGreen = vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)
    val startRed = vm.uiState.value.essenceCount(ChaosEmeraldColor.RED)
    val sonicStartLv = vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level
    val shadowStartLv = vm.uiState.value.characterById(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!.level

    assertTrue(
      vm.levelUpCharacterWithEssenceWithToken(
        characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
        color = ChaosEmeraldColor.GREEN,
        transactionToken = "upg_sonic_1",
      ),
    )
    assertEquals(sonicStartLv + 1, vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level)
    assertEquals(startGreen - 1, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))

    // Duplicate upgrade token blocked cleanly even though Essence surplus exists
    assertFalse(
      vm.levelUpCharacterWithEssenceWithToken(
        characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
        color = ChaosEmeraldColor.GREEN,
        transactionToken = "upg_sonic_1",
      ),
    )
    assertEquals(sonicStartLv + 1, vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level)
    assertEquals(startGreen - 1, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))

    // Shadow Red preferred discount (-1) + Tails pending (2)
    assertTrue(
      vm.levelUpCharacterWithEssenceWithToken(
        characterId = ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
        color = ChaosEmeraldColor.RED,
        transactionToken = "upg_shadow_1",
      ),
    )
    assertEquals(shadowStartLv + 1, vm.uiState.value.characterById(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!.level)
    assertEquals(startRed - 1, vm.uiState.value.essenceCount(ChaosEmeraldColor.RED))

    val tailsStartLv = vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!.level
    assertTrue(
      vm.levelUpCharacterWithEssenceWithToken(
        characterId = ChaosEmeraldCatalog.TAILS_CHARACTER_ID,
        color = ChaosEmeraldColor.GREEN,
        transactionToken = "upg_tails_1",
      ),
    )
    assertEquals(tailsStartLv + 1, vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!.level)
    assertEquals(startGreen - 3, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))

    // Essence cannot be equipped in held slot
    val essenceEquipRes = EquipmentEngine.equipItem(
      character = vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!,
      itemId = ChaosEmeraldColor.GREEN.essenceId,
      catalogById = vm.uiState.value.heldEquipmentCatalog.associateBy { it.id },
      heldItemInventory = vm.uiState.value.heldItemInventory,
      equippedByCharacter = vm.uiState.value.equippedItemByCharacter,
    )
    assertTrue(essenceEquipRes is EquipHeldItemResult.Rejected)

    // Equip Shadow + Red Emerald -> crimson Chaos Control awakening active; swap & unequip restore cleanly
    val baseShadowMoves = vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
    assertFalse(baseShadowMoves.any { it.isEnhanced })

    vm.equipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    val awakenedShadowMoves = vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
    assertTrue(awakenedShadowMoves.any { it.isEnhanced && it.powerBonusPercent == 35 })
    assertEquals(
      ChaosEmeraldCatalog.AURA_EFFECT_SHADOW_CHAOS_CONTROL,
      vm.uiState.value.effectiveAuraFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)?.auraEffectId,
    )

    // Single copy cannot be simultaneously held by Tails while Shadow holds it
    vm.equipHeldItem(ChaosEmeraldCatalog.TAILS_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    assertNull(vm.uiState.value.equippedItemByCharacter[ChaosEmeraldCatalog.TAILS_CHARACTER_ID])

    // Unequipping Shadow restores base Chaos Control and keeps Red Emerald in inventory
    vm.unequipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
    assertFalse(vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID).any { it.isEnhanced })
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.RED.emeraldItemId])
  }

  @Test
  fun `5 - full persistence and malformed save sanitization preserve valid state without silent wipes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sp = SharedPreferencesMobiusPersistence(context, prefsName = "phase6e_integration_prefs")
    sp.clear()

    var now = 50_000_000L
    val vm1 = MobiusViewModel(persistence = sp, clockMillis = { now })
    vm1.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast", collectedRings = 40)
    vm1.purchaseShopItemWithToken("shop_03", "tx_unlock_06") // unlock UNIT-06
    vm1.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN.emeraldItemId)
    vm1.levelUpCharacterWithEssenceWithToken(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN, "tx_lv_sonic")
    val expectedCoins = vm1.uiState.value.wallet.goldRings
    val expectedShards = vm1.uiState.value.wallet.chaosShards
    val expectedSonicLv = vm1.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level

    val vm2 = MobiusViewModelFactory(persistence = sp, clockMillis = { now + 3_600_000L }).create(MobiusViewModel::class.java)
    assertEquals(expectedCoins, vm2.uiState.value.wallet.goldRings)
    assertEquals(expectedShards, vm2.uiState.value.wallet.chaosShards)
    assertEquals(expectedSonicLv, vm2.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level)
    assertEquals(ChaosEmeraldColor.GREEN.emeraldItemId, vm2.uiState.value.equippedItemByCharacter[ChaosEmeraldCatalog.SONIC_CHARACTER_ID])
    assertEquals(1, vm2.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    assertTrue(vm2.uiState.value.characterById("hero_slot_06")!!.isUnlocked)

    // Corrupted / tampered persistence state recovery:
    // - negative Coins & negative Essence clamped to 0
    // - tampered affinity for Sonic (to Purple) & Tails (confirmed White) overridden back to canonical rules
    // - locked character (`hero_slot_06`) holding an item is stripped cleanly
    // - unapproved idle region (`canyon_run`) cleared safely
    // - tampered non-purchasable Future Shop ID stripped
    // - valid completed levels & Sonic level 9 preserved!
    val tampered = PersistentMobiusState(
      version = 0,
      goldRings = -250,
      chaosShards = 42,
      essenceInventory = mapOf(ChaosEmeraldColor.GREEN to -5, ChaosEmeraldColor.BLUE to 7),
      materialInventory = emptyMap(),
      heldItemInventory = mapOf(
        ChaosEmeraldColor.GREEN.emeraldItemId to 9, // physical Emerald clamped to 1
        "unknown_relic_999" to 3,
      ),
      equippedItemByCharacter = mapOf(
        ChaosEmeraldCatalog.SONIC_CHARACTER_ID to ChaosEmeraldColor.GREEN.emeraldItemId,
        ChaosEmeraldCatalog.TAILS_CHARACTER_ID to ChaosEmeraldColor.GREEN.emeraldItemId, // duplicate copy blocked
        "hero_slot_06" to ChaosEmeraldColor.RED.emeraldItemId, // locked hero stripped
      ),
      characterAffinities = mapOf(
        ChaosEmeraldCatalog.SONIC_CHARACTER_ID to CharacterAffinityState.confirmed(ChaosEmeraldColor.PURPLE, "tampered"),
        ChaosEmeraldCatalog.TAILS_CHARACTER_ID to CharacterAffinityState.confirmed(ChaosEmeraldColor.WHITE, "tampered"),
      ),
      acquiredGrantIds = emptySet(),
      claimedMissionRewardIds = emptySet(),
      purchasedShopListingIds = setOf("shop_future_emerald_trial_relic", "shop_04"),
      unlockedCharacterIds = setOf(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldCatalog.TAILS_CHARACTER_ID),
      completedLevelIds = setOf("z1_a1_frontier_coast"),
      unlockedLevelIds = setOf("z1_a1_frontier_coast", "z1_a2_frontier_coast"),
      completedZoneIds = emptySet(),
      deployedCharacterIds = listOf(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldCatalog.TAILS_CHARACTER_ID, ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID),
      favoriteCharacterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      progressionCharacters = emptyList(),
      idleAssignments = mapOf(
        ChaosEmeraldCatalog.SONIC_CHARACTER_ID to IdleAssignmentState(
          characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
          regionId = MobiusLocationCatalog.CANYON_RUN_ID,
          environmentId = "env_coast",
          category = IdleProductionCategory.RING_SWEEP,
          assignedEssenceColor = ChaosEmeraldColor.GREEN,
          assignmentDurationMillis = 3600_000L,
          maxAccumulationMillis = 8L * 3600_000L,
          startedAtMillis = 1000L,
          lastCollectedAtMillis = 1000L,
        ),
      ),
    )
    val corruptedJson = MobiusPersistenceCodec.encode(tampered)
    val decoded = MobiusPersistenceCodec.decodeOrNull(corruptedJson)
    assertNotNull(decoded)
    assertEquals(1, decoded!!.version)
    assertEquals(0, decoded.goldRings)
    assertEquals(42, decoded.chaosShards)

    val recoveredVm = MobiusViewModel(persistence = InMemoryMobiusPersistence(decoded), clockMillis = { now })
    val rState = recoveredVm.uiState.value
    assertEquals(0, rState.wallet.goldRings)
    assertEquals(42, rState.wallet.chaosShards)
    assertEquals(0, rState.essenceCount(ChaosEmeraldColor.GREEN))
    assertEquals(7, rState.essenceCount(ChaosEmeraldColor.BLUE))
    // Canonical affinities restored
    assertEquals(ChaosEmeraldColor.GREEN, rState.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.affinity.preferredEssenceColor)
    assertTrue(rState.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!.affinity.isPending)
    // Held Emerald capped to 1, only Sonic holds it, locked hero_slot_06 has nothing equipped
    assertEquals(1, rState.heldItemInventory[ChaosEmeraldColor.GREEN.emeraldItemId])
    assertNull(rState.heldItemInventory["unknown_relic_999"])
    assertEquals(ChaosEmeraldColor.GREEN.emeraldItemId, rState.equippedItemByCharacter[ChaosEmeraldCatalog.SONIC_CHARACTER_ID])
    assertNull(rState.equippedItemByCharacter[ChaosEmeraldCatalog.TAILS_CHARACTER_ID])
    assertNull(rState.equippedItemByCharacter["hero_slot_06"])
    // Future offer ID stripped cleanly, valid completed stage preserved
    assertFalse("shop_future_emerald_trial_relic" in rState.purchasedShopListingIds)
    assertTrue("shop_04" in rState.purchasedShopListingIds)
    assertTrue("z1_a1_frontier_coast" in rState.completedLevelIds)
    // Unapproved canyon_run idle region cleared safely
    assertNull(rState.idleAssignments[ChaosEmeraldCatalog.SONIC_CHARACTER_ID]?.regionId)
    // Invalid raw JSON returns null cleanly without throwing
    assertNull(MobiusPersistenceCodec.decodeOrNull("{broken_json"))
    sp.clear()
  }

  @Test
  fun `6 - world map 45 location boundaries idle exclusion and 3-element HUD consistency hold across all screens`() {
    assertEquals(45, MobiusLocationCatalog.locations.size)
    val implemented = MobiusLocationCatalog.locations.filter {
      it.implementationStatus == LocationImplementationStatus.IMPLEMENTED
    }
    assertEquals(listOf(MobiusLocationCatalog.FRONTIER_COAST_ID), implemented.map { it.id })
    val canyon = MobiusLocationCatalog.findById(MobiusLocationCatalog.CANYON_RUN_ID)!!
    assertEquals(LocationImplementationStatus.PLANNED, canyon.implementationStatus)

    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())
    vm.enterGameFromTitle()

    // World Map refuses to enter Canyon Run or placeholders; Idle rejects Canyon Run
    assertFalse(vm.enterWorldLocation(MobiusLocationCatalog.CANYON_RUN_ID))
    assertFalse(IdleOperationsCatalog.isApprovedOperationRegion(MobiusLocationCatalog.CANYON_RUN_ID))
    vm.assignIdleCharacter(
      characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      regionId = MobiusLocationCatalog.CANYON_RUN_ID,
      category = IdleProductionCategory.BALANCED_PATROL,
    )
    assertEquals(
      IdleOperationsCatalog.REGION_FRONTIER_COAST,
      vm.uiState.value.idleAssignments[ChaosEmeraldCatalog.SONIC_CHARACTER_ID]?.regionId,
    )

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Check 3-element HUD (exactly 1 HUD, no permanent 7-Essence HUD capsules) across Team -> Map -> Idle Ops -> Shop
    composeTestRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)
    composeTestRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_chaos_shards").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_profile_button").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodes(hasText("GREEN ESSENCE", ignoreCase = true) and hasAnyAncestor(hasTestTag("mobius_resource_hud"))).fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("nav_tab_heroes").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)

    composeTestRule.onNodeWithTag("nav_tab_idle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)

    composeTestRule.runOnIdle { vm.selectIdleSubTab(IdleSubTab.SHOP) }
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)
    composeTestRule.onNodeWithTag("shop_category_physical_emeralds").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("shop_section_header_physical_emeralds").assertIsDisplayed()
  }
}
