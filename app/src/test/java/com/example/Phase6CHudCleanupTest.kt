package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.persistence.InMemoryMobiusPersistence
import com.example.domain.model.EconomyWallet
import com.example.ui.components.PersistentTopHud
import com.example.ui.components.formatHudBalance
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6CHudCleanupTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `1 - formatHudBalance formats standard and large balances deterministically`() {
    assertEquals("0", formatHudBalance(-50))
    assertEquals("0", formatHudBalance(0))
    assertEquals("65", formatHudBalance(65))
    assertEquals("1,480", formatHudBalance(1480))
    assertEquals("999,999", formatHudBalance(999_999))
    assertEquals("1M", formatHudBalance(1_000_000))
    assertEquals("1.3M", formatHudBalance(1_250_000))
    assertEquals("999.9M", formatHudBalance(999_900_000))
    assertEquals("999M+", formatHudBalance(999_999_999))
  }

  @Test
  fun `2 - unified 3-element HUD renders once across Team, World Map, Zone Grid, and Idle with Coins label`() {
    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())
    vm.enterGameFromTitle()

    composeRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeRule.waitForIdle()

    // Team screen
    composeRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)
    composeRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_chaos_shards").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_profile_button").assertIsDisplayed()
    composeRule.onNode(
      hasText("COINS") and hasAnyAncestor(hasTestTag("hud_gold_rings")),
      useUnmergedTree = true,
    ).assertIsDisplayed()
    composeRule.onNode(
      hasText("SHARDS") and hasAnyAncestor(hasTestTag("hud_chaos_shards")),
      useUnmergedTree = true,
    ).assertIsDisplayed()
    composeRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains(formatHudBalance(vm.uiState.value.wallet.goldRings), substring = true)
    composeRule.onNodeWithTag("hud_chaos_shards")
      .assertTextContains(formatHudBalance(vm.uiState.value.wallet.chaosShards), substring = true)

    // Planet Mobius World Map (Heroes tab)
    composeRule.onNodeWithTag("nav_tab_heroes").performClick()
    composeRule.waitForIdle()
    composeRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)
    composeRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_chaos_shards").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_profile_button").assertIsDisplayed()

    // Zone Exploration Grid inside Heroes tab
    composeRule.runOnIdle {
      vm.selectZone("zone_frontier_coast")
    }
    composeRule.waitForIdle()
    composeRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)
    composeRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()

    // Idle tab
    composeRule.onNodeWithTag("nav_tab_idle").performClick()
    composeRule.waitForIdle()
    composeRule.onAllNodesWithTag("mobius_resource_hud").assertCountEquals(1)
    composeRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_chaos_shards").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_profile_button").assertIsDisplayed()
  }

  @Test
  fun `3 - HUD reads canonical Gold Rings and Chaos Shards and updates immediately on mission reward and purchase`() {
    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())
    vm.enterGameFromTitle()

    composeRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeRule.waitForIdle()

    val startCoins = vm.uiState.value.wallet.goldRings
    val startShards = vm.uiState.value.wallet.chaosShards
    composeRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains(formatHudBalance(startCoins), substring = true)
    composeRule.onNodeWithTag("hud_chaos_shards")
      .assertTextContains(formatHudBalance(startShards), substring = true)

    // Claim mission reward -> Coins and Shards must increase immediately in HUD
    val missionId = vm.uiState.value.missionRewardBundles.first().id
    composeRule.runOnIdle {
      vm.claimMissionReward(missionId)
    }
    composeRule.waitForIdle()
    val afterMissionCoins = vm.uiState.value.wallet.goldRings
    val afterMissionShards = vm.uiState.value.wallet.chaosShards
    assertTrue(afterMissionCoins > startCoins)
    assertTrue(afterMissionShards > startShards)
    composeRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains(formatHudBalance(afterMissionCoins), substring = true)
    composeRule.onNodeWithTag("hud_chaos_shards")
      .assertTextContains(formatHudBalance(afterMissionShards), substring = true)

    // Purchase a Gold-Ring Shop listing -> Coins decreases immediately, Shards untouched
    val firstRingListing = vm.uiState.value.shopListings.first {
      !it.isPurchased && it.currency == com.example.domain.model.ShopCurrency.GOLD_RINGS
    }
    composeRule.runOnIdle {
      vm.purchaseShopItem(firstRingListing.id)
    }
    composeRule.waitForIdle()
    assertEquals(afterMissionCoins - firstRingListing.cost, vm.uiState.value.wallet.goldRings)
    assertEquals(afterMissionShards, vm.uiState.value.wallet.chaosShards)
    composeRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains(formatHudBalance(vm.uiState.value.wallet.goldRings), substring = true)
  }

  @Test
  fun `4 - GameplayScreen integrates 3-element HUD without obstructing controls and opens Profile cleanly`() {
    val vm = MobiusViewModel(persistence = InMemoryMobiusPersistence())
    vm.enterGameFromTitle()

    composeRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeRule.waitForIdle()

    // Enter Frontier Coast Act 1 gameplay
    composeRule.runOnIdle {
      vm.openGameplay("z1_a1_frontier_coast")
    }
    composeRule.waitUntil(timeoutMillis = 5000) {
      composeRule.onAllNodesWithTag("gameplay_play_button").fetchSemanticsNodes().isNotEmpty()
    }

    // Verify unified HUD + stage HUD coexist on READY state
    composeRule.onNodeWithTag("gameplay_play_button").assertIsDisplayed()
    composeRule.onNodeWithTag("mobius_resource_hud").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_chaos_shards").assertIsDisplayed()
    composeRule.onNodeWithTag("hud_profile_button").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_ring_count").assertIsDisplayed()

    // Switch clock to manual frame advance before entering continuous RUNNING loop
    composeRule.mainClock.autoAdvance = false
    composeRule.onNodeWithTag("gameplay_play_button").performClick()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("gameplay_attack_button").assertIsDisplayed()
    val hudBounds = composeRule.onNodeWithTag("mobius_resource_hud").fetchSemanticsNode().boundsInRoot
    val pauseBounds = composeRule.onNodeWithTag("gameplay_pause_button").fetchSemanticsNode().boundsInRoot
    val attackBounds = composeRule.onNodeWithTag("gameplay_attack_button").fetchSemanticsNode().boundsInRoot
    assertTrue("Top HUD must sit cleanly above pause/stage bar", hudBounds.bottom <= pauseBounds.top + 2f)
    assertTrue("Top HUD must never obstruct bottom Attack button", hudBounds.bottom < attackBounds.top)

    // Open Profile directly from Gameplay HUD -> pauses stage, shows ProfileScreen -> closing returns to stage
    composeRule.onNodeWithTag("hud_profile_button").performClick()
    composeRule.mainClock.autoAdvance = true
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("profile_close_button").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_card_preview").assertIsDisplayed()

    composeRule.onNodeWithTag("profile_close_button").performClick()
    composeRule.waitForIdle()
    // Returned right back to paused gameplay (not discarded back to Team!)
    composeRule.onNodeWithTag("gameplay_resume_button").assertIsDisplayed()
    composeRule.onNodeWithTag("gameplay_pause_button").assertIsDisplayed()
  }

  @Test
  fun `5 - narrow 320dp layout with huge balances keeps equal capsule heights, 48dp profile target, and zero overlap`() {
    composeRule.setContent {
      MobiusHeroesTheme {
        Box(modifier = Modifier.width(320.dp)) {
          PersistentTopHud(
            wallet = EconomyWallet(goldRings = 999_999, chaosShards = 999_999_999),
            playerName = "CommanderMaximilian",
            accountLevel = 42,
            favoriteColorHex = 0xFF0077FF,
            onProfileClick = {},
            useLightFoundation = true,
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("hud_profile_button").assertHeightIsAtLeast(48.dp)
    composeRule.onNodeWithTag("hud_gold_rings")
      .assertTextContains("999,999", substring = true)
    composeRule.onNodeWithTag("hud_chaos_shards")
      .assertTextContains("999M+", substring = true)

    val rootBounds = composeRule.onNodeWithTag("mobius_resource_hud").fetchSemanticsNode().boundsInRoot
    val coinsBounds = composeRule.onNodeWithTag("hud_gold_rings").fetchSemanticsNode().boundsInRoot
    val shardsBounds = composeRule.onNodeWithTag("hud_chaos_shards").fetchSemanticsNode().boundsInRoot
    val profileBounds = composeRule.onNodeWithTag("hud_profile_button").fetchSemanticsNode().boundsInRoot

    // Equal rectangular-oval capsule heights
    assertTrue("Coins & Shards capsule heights must match", abs(coinsBounds.height - shardsBounds.height) <= 2f)
    assertTrue("Coins & Profile capsule heights must match", abs(coinsBounds.height - profileBounds.height) <= 2f)

    // Strict horizontal ordering with zero overlap or overflow beyond root
    assertTrue("Coins must end before Shards starts", coinsBounds.right <= shardsBounds.left + 1f)
    assertTrue("Shards must end before Profile starts", shardsBounds.right <= profileBounds.left + 1f)
    assertTrue("Profile must remain inside 320dp container", profileBounds.right <= rootBounds.right + 1f)
  }
}
