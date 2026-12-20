package com.example

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.persistence.InMemoryMobiusPersistence
import com.example.data.persistence.SharedPreferencesMobiusPersistence
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.EconomyWallet
import com.example.domain.model.IdleSubTab
import com.example.domain.model.MainTab
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.ShopSectionCategory
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.EquipHeldItemResult
import com.example.domain.progression.EquipmentEngine
import com.example.domain.shop.ShopCatalog
import com.example.domain.shop.ShopPurchaseResult
import com.example.domain.shop.ShopRejectionKind
import com.example.domain.shop.ShopTransactionEngine
import com.example.domain.shop.ShopTransactionSnapshot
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
class Phase6DShopEconomyTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `1 - shop catalog covers all 5 categories, 7 essences, 7 emeralds, held relics, valid pricing, and zero MTX`() {
    val offers = ShopCatalog.defaultShopListings()
    val sections = offers.map { it.section }.toSet()
    assertEquals(ShopSectionCategory.entries.toSet(), sections)

    // All 7 Essence colors offered as consumable progression items
    val essenceOffers = offers.filter { it.category == ShopItemCategory.CHAOS_ESSENCE }
    assertEquals(ChaosEmeraldColor.entries.toSet(), essenceOffers.mapNotNull { it.rewardEssenceColor }.toSet())

    // All 7 Physical Chaos Emeralds offered as unique non-consumable items
    val emeraldOffers = offers.filter { it.category == ShopItemCategory.PHYSICAL_CHAOS_EMERALD }
    assertEquals(
      ChaosEmeraldColor.entries.map { it.emeraldItemId }.toSet(),
      emeraldOffers.mapNotNull { it.rewardHeldItemId }.toSet(),
    )
    assertTrue(emeraldOffers.all { it.isOneTimePurchase && it.maxOwnedQuantity == 1 })

    // Held Equipment relics/charms exist and map to valid non-consumable catalog items without unapproved overrides
    val relicOffers = offers.filter { it.category == ShopItemCategory.HELD_EQUIPMENT }
    assertTrue(relicOffers.size >= 3)
    relicOffers.forEach { offer ->
      val item = ChaosEmeraldCatalog.getHeldEquipmentById(offer.rewardHeldItemId!!)
      assertNotNull(item)
      assertFalse(item!!.isConsumable)
      assertTrue(item.interactionRules.isEmpty())
    }

    // Future offers must be non-purchasable
    val futureOffers = offers.filter { it.category == ShopItemCategory.FUTURE_OFFER }
    assertTrue(futureOffers.isNotEmpty())
    assertTrue(futureOffers.all { !it.isPurchasable })

    // Every catalog offer passes positive price & reward validation
    offers.forEach { offer ->
      assertNull("Unexpected validation error for ${offer.id}", ShopCatalog.validateOffer(offer))
      assertTrue(offer.cost > 0)
    }

    // Zero microtransactions / real-money / paywall text anywhere
    assertTrue(
      offers.none {
        it.title.contains("USD", ignoreCase = true) ||
          it.title.contains("$") ||
          it.description.contains("real money", ignoreCase = true) ||
          it.description.contains("in-app purchase", ignoreCase = true)
      },
    )
  }

  @Test
  fun `2 - purchase with Coins, Shards, and Essence updates canonical wallet, essence, and inventory atomically`() {
    val vm = MobiusViewModel()
    val startCoins = vm.uiState.value.wallet.goldRings
    val startShards = vm.uiState.value.wallet.chaosShards
    val startRedEssence = vm.uiState.value.essenceCount(ChaosEmeraldColor.RED)
    val startKinetic = vm.uiState.value.materialInventory["mat_kinetic_core"] ?: 0

    // Purchase Kinetic Core x5 using Coins (250 Coins)
    assertTrue(vm.purchaseShopItemWithToken("shop_01", "tx_coins_1"))
    assertEquals(startCoins - 250, vm.uiState.value.wallet.goldRings)
    assertEquals(startShards, vm.uiState.value.wallet.chaosShards)
    assertEquals(startKinetic + 5, vm.uiState.value.materialInventory["mat_kinetic_core"])

    // Purchase Coastal Wind Emblem using Chaos Shards (20 Shards)
    assertTrue(vm.purchaseShopItemWithToken("shop_relic_coastal_wind", "tx_shards_1"))
    assertEquals(startShards - 20, vm.uiState.value.wallet.chaosShards)
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldCatalog.RELIC_COASTAL_WIND_EMBLEM_ID])

    // Purchase Monolith Focus Core using Red Chaos Essence (3 Red Essence)
    assertTrue(startRedEssence >= 3)
    assertTrue(vm.purchaseShopItemWithToken("shop_relic_monolith_core", "tx_essence_1"))
    assertEquals(startRedEssence - 3, vm.uiState.value.essenceCount(ChaosEmeraldColor.RED))
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldCatalog.RELIC_MONOLITH_FOCUS_CORE_ID])
    assertEquals(startCoins - 250, vm.uiState.value.wallet.goldRings)
    assertEquals(startShards - 20, vm.uiState.value.wallet.chaosShards)
  }

  @Test
  fun `3 - buying Chaos Emerald Essence feeds progression inventory and cannot be equipped as held gear`() {
    val vm = MobiusViewModel()
    val startBlue = vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE)

    assertTrue(vm.purchaseShopItemWithToken("shop_essence_blue", "tx_blue_essence_1"))
    assertEquals(startBlue + 2, vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE))

    // Essence remains usable for character leveling
    val tailsStartLv = vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!.level
    vm.levelUpCharacterWithEssence(ChaosEmeraldCatalog.TAILS_CHARACTER_ID, ChaosEmeraldColor.BLUE)
    assertEquals(tailsStartLv + 1, vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!.level)

    // Consumable essence can never be equipped into Held Slot
    val equipAttempt = EquipmentEngine.equipItem(
      character = vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!,
      itemId = ChaosEmeraldColor.BLUE.essenceId,
      catalogById = vm.uiState.value.heldEquipmentCatalog.associateBy { it.id },
      heldItemInventory = vm.uiState.value.heldItemInventory,
      equippedByCharacter = vm.uiState.value.equippedItemByCharacter,
    )
    assertTrue(equipAttempt is EquipHeldItemResult.Rejected)
  }

  @Test
  fun `4 - Physical Emeralds stay unique across Shop & Stage clears while Sonic Green and Shadow Red interactions hold`() {
    val vm = MobiusViewModel()

    // Green & Red Emeralds start owned -> already marked OWNED in Shop and cannot be repurchased
    val greenOffer = vm.uiState.value.shopListings.first { it.id == "shop_emerald_green" }
    val redOffer = vm.uiState.value.shopListings.first { it.id == "shop_emerald_red" }
    assertTrue(greenOffer.isPurchased)
    assertTrue(redOffer.isPurchased)
    assertFalse(vm.purchaseShopItemWithToken("shop_emerald_green", "tx_dup_green"))

    // Purchase Blue Chaos Emerald in Shop -> unique copy 1, Shop marks OWNED
    assertTrue(vm.purchaseShopItemWithToken("shop_emerald_blue", "tx_buy_blue_emerald"))
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    assertTrue(vm.uiState.value.shopListings.first { it.id == "shop_emerald_blue" }.isPurchased)

    // Later clearing Frontier Coast Act 1 rewards Blue Essence but NEVER duplicates Physical Blue Emerald past 1
    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_emerald_coast_run")
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])

    // Clearing Act 2 unlocks Yellow Emerald via gameplay -> Shop automatically flips Yellow Emerald to OWNED
    assertFalse(vm.uiState.value.shopListings.first { it.id == "shop_emerald_yellow" }.isPurchased)
    vm.recordActCompleted("z1_a2_emerald_coast_run", "zone_1", "z1_a3_harbor_fortress")
    assertTrue(vm.uiState.value.shopListings.first { it.id == "shop_emerald_yellow" }.isPurchased)

    // Verify Sonic+Green and Shadow+Red Chaos Control resonance still trigger cleanly
    vm.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN.emeraldItemId)
    assertEquals(
      ChaosEmeraldCatalog.AURA_EFFECT_SONIC_GREEN,
      vm.uiState.value.effectiveAuraFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)?.auraEffectId,
    )
    vm.equipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    assertEquals(
      "Chaos Control [Red Emerald Awakened]",
      vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
        .first { it.baseMove.id == ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID }.displayName,
    )
  }

  @Test
  fun `5 - negative guards reject insufficient funds, duplicate tokens, one-time replays, invalid offers, overflow, and future offers`() {
    val vm = MobiusViewModel()

    // Insufficient Funds rejection leaves wallet & inventory untouched
    val shardsBefore = vm.uiState.value.wallet.chaosShards // 65
    assertTrue(vm.purchaseShopItemWithToken("shop_03", "tx_unit06")) // 65 -> 25 Shards
    assertEquals(shardsBefore - 40, vm.uiState.value.wallet.chaosShards)

    // Now only 25 Shards remain -> White Emerald costs 60 Shards -> Rejected without partial deduction
    assertFalse(vm.purchaseShopItemWithToken("shop_emerald_white", "tx_white_too_expensive"))
    assertEquals(25, vm.uiState.value.wallet.chaosShards)
    assertEquals(0, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.WHITE.emeraldItemId] ?: 0)

    // Duplicate transaction token (rapid double tap simulation) only charges once on repeatable consumable
    val coinsBefore = vm.uiState.value.wallet.goldRings
    val coresBefore = vm.uiState.value.materialInventory["mat_kinetic_core"] ?: 0
    assertTrue(vm.purchaseShopItemWithToken("shop_01", "tx_rapid_tap_same"))
    assertFalse(vm.purchaseShopItemWithToken("shop_01", "tx_rapid_tap_same"))
    assertEquals(coinsBefore - 250, vm.uiState.value.wallet.goldRings)
    assertEquals(coresBefore + 5, vm.uiState.value.materialInventory["mat_kinetic_core"])

    // One-time listing replay even with brand-new token is rejected
    assertFalse(vm.purchaseShopItemWithToken("shop_03", "tx_replay_unit06_new_token"))
    assertEquals(25, vm.uiState.value.wallet.chaosShards)

    // Future offer cannot be purchased
    assertFalse(vm.purchaseShopItemWithToken("shop_future_emerald_trial_relic", "tx_future"))
    assertEquals(25, vm.uiState.value.wallet.chaosShards)

    // Invalid offer & negative/zero cost & overflow checks in pure engine
    val baseSnapshot = ShopTransactionSnapshot(
      wallet = EconomyWallet(goldRings = 5000, chaosShards = 500),
      essenceInventory = ChaosEmeraldCatalog.defaultInitialEssenceInventory(),
      materialInventory = mapOf("mat_kinetic_core" to ShopCatalog.MAX_INVENTORY_STACK),
      heldItemInventory = emptyMap(),
      characters = vm.uiState.value.characters,
      purchasedShopListingIds = emptySet(),
    )
    val unknown = ShopTransactionEngine.executePurchase(null, baseSnapshot)
    assertTrue(unknown is ShopPurchaseResult.Rejected && unknown.kind == ShopRejectionKind.INVALID_OFFER)

    val zeroCost = vm.uiState.value.shopListings.first { it.id == "shop_01" }.copy(cost = 0)
    val invalidCost = ShopTransactionEngine.executePurchase(zeroCost, baseSnapshot)
    assertTrue(invalidCost is ShopPurchaseResult.Rejected && invalidCost.kind == ShopRejectionKind.INVALID_OFFER)

    val overflow = ShopTransactionEngine.executePurchase(
      vm.uiState.value.shopListings.first { it.id == "shop_01" },
      baseSnapshot,
    )
    assertTrue(overflow is ShopPurchaseResult.Rejected && overflow.kind == ShopRejectionKind.ARITHMETIC_OVERFLOW)
    assertEquals(5000, baseSnapshot.wallet.goldRings)
  }

  @Test
  fun `6 - shop purchases, balances, owned emeralds, and tx tokens survive full ViewModel restart`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsName = "phase6d_restart_${System.nanoTime()}"

    val session1 = MobiusViewModelFactory(
      persistence = SharedPreferencesMobiusPersistence(context, prefsName),
    ).create(MobiusViewModel::class.java)

    assertTrue(session1.purchaseShopItemWithToken("shop_relic_ring_magnet", "tx_persist_relic"))
    assertTrue(session1.purchaseShopItemWithToken("shop_emerald_blue", "tx_persist_blue"))
    assertTrue(session1.purchaseShopItemWithToken("shop_essence_white", "tx_persist_white_ess"))

    val expectedCoins = session1.uiState.value.wallet.goldRings
    val expectedShards = session1.uiState.value.wallet.chaosShards
    val expectedWhiteEss = session1.uiState.value.essenceCount(ChaosEmeraldColor.WHITE)

    val session2 = MobiusViewModelFactory(
      persistence = SharedPreferencesMobiusPersistence(context, prefsName),
    ).create(MobiusViewModel::class.java)

    val restored = session2.uiState.value
    assertEquals(expectedCoins, restored.wallet.goldRings)
    assertEquals(expectedShards, restored.wallet.chaosShards)
    assertEquals(expectedWhiteEss, restored.essenceCount(ChaosEmeraldColor.WHITE))
    assertEquals(1, restored.heldItemInventory[ChaosEmeraldCatalog.RELIC_RING_MAGNET_CHARM_ID])
    assertEquals(1, restored.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    assertTrue(restored.shopListings.first { it.id == "shop_relic_ring_magnet" }.isPurchased)
    assertTrue(restored.shopListings.first { it.id == "shop_emerald_blue" }.isPurchased)

    // Persisted transaction token blocks replay after restart
    assertFalse(session2.purchaseShopItemWithToken("shop_essence_white", "tx_persist_white_ess"))
    assertEquals(expectedShards, session2.uiState.value.wallet.chaosShards)
  }

  @Test
  fun `7 - Shop UI renders categories, confirmation dialog, 48dp targets, OWNED states, and live HUD sync`() {
    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())
    vm.enterGameFromTitle()
    vm.selectTab(MainTab.IDLE)
    vm.selectIdleSubTab(IdleSubTab.SHOP)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // 3-element HUD present & shows COINS / SHARDS consistently
    composeTestRule.onNodeWithTag("mobius_resource_hud").assertIsDisplayed()
    composeTestRule.onNode(
      hasText("COINS") and hasAnyAncestor(hasTestTag("hud_gold_rings")),
      useUnmergedTree = true,
    ).assertIsDisplayed()

    // Category filter pills meet 48dp touch height
    listOf(
      "shop_category_all",
      "shop_category_supplies",
      "shop_category_essence",
      "shop_category_held_equipment",
      "shop_category_physical_emeralds",
      "shop_category_future",
    ).forEach { tag ->
      composeTestRule.onNodeWithTag(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    // Buy shop_01 through Confirmation Dialog -> live HUD balance updates immediately
    val startCoins = vm.uiState.value.wallet.goldRings
    composeTestRule.onNodeWithTag("shop_buy_shop_01").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("shop_confirmation_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("shop_confirm_purchase_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()
    assertEquals(startCoins - 250, vm.uiState.value.wallet.goldRings)
    composeTestRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains(formatHudBalance(startCoins - 250), substring = true)

    // Filter to Essence -> verify consumable Essence strip & cards display cleanly
    composeTestRule.onNodeWithTag("shop_category_essence").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("shop_list_container")
      .performScrollToNode(hasTestTag("shop_buy_shop_essence_green"))
    composeTestRule.onNodeWithTag("shop_buy_shop_essence_green").assertIsDisplayed().assertIsEnabled()

    // Filter to Emeralds -> owned Green Emerald is disabled & shows OWNED, plus Quick Equip button exists
    composeTestRule.onNodeWithTag("shop_category_physical_emeralds").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("shop_list_container")
      .performScrollToNode(hasTestTag("shop_buy_shop_emerald_green"))
    composeTestRule.onNodeWithTag("shop_buy_shop_emerald_green").assertIsDisplayed().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("shop_equip_shop_emerald_green").assertIsDisplayed().assertIsEnabled()

    // Filter to Future -> planned offer CTA is non-purchasable / disabled
    composeTestRule.onNodeWithTag("shop_category_future").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("shop_list_container")
      .performScrollToNode(hasTestTag("shop_buy_shop_future_emerald_trial_relic"))
    composeTestRule.onNodeWithTag("shop_buy_shop_future_emerald_trial_relic").assertIsDisplayed().assertIsNotEnabled()
    composeTestRule.onNodeWithText("Super Resonance Emblem").assertIsDisplayed()
  }
}
