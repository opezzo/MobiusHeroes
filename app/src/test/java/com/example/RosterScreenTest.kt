package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class RosterScreenTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `roster button is square beside 3 deployment slots, opens roster, routes to progression, and stays independent`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()

    val initialDeployed = vm.uiState.value.deployedCharacterIds
    val initialShowcaseMode = vm.uiState.value.showcaseMode
    val initialShowcaseIds = vm.uiState.value.customShowcaseCharacterIds
    val initialFavorite = vm.uiState.value.profile.favoriteCharacterId
    val initialMaterials = vm.uiState.value.materialInventory
    val initialHero4Level = vm.uiState.value.characterById("hero_slot_04")!!.level

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // 1. All 3 deployment slots and the square Roster button are visible beside them
    composeTestRule.onNodeWithTag("combat_slot_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_slot_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_slot_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("team_roster_button").assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Open character roster").assertIsDisplayed()

    val slot2Bounds = composeTestRule.onNodeWithTag("combat_slot_2").getUnclippedBoundsInRoot()
    val rosterBounds = composeTestRule.onNodeWithTag("team_roster_button").getUnclippedBoundsInRoot()
    val rosterWidth = rosterBounds.right - rosterBounds.left
    val rosterHeight = rosterBounds.bottom - rosterBounds.top
    assertTrue("Roster button must sit to the right of combat_slot_2", rosterBounds.left >= slot2Bounds.right)
    assertEquals("Roster button must be square", rosterWidth.value, rosterHeight.value, 1f)
    assertTrue("Roster button must meet 48dp minimum touch target", rosterWidth >= 48.dp)

    // 2. Tap Roster button to open Roster screen
    composeTestRule.onNodeWithTag("team_roster_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.isRosterOpen)
    composeTestRule.onNodeWithTag("roster_grid").assertIsDisplayed()

    // 3. All unlocked characters appear
    vm.uiState.value.unlockedCharacters.forEach { hero ->
      composeTestRule.onNodeWithTag("roster_grid")
        .performScrollToNode(hasTestTag("roster_card_${hero.id}"))
      composeTestRule.onNodeWithTag("roster_card_${hero.id}").assertIsDisplayed()
    }

    // 4. Locked characters do NOT appear as unlocked cards
    val lockedHeroes = vm.uiState.value.characters.filter { !it.isUnlocked }
    assertTrue("Expect at least one locked hero in fixture", lockedHeroes.isNotEmpty())
    lockedHeroes.forEach { locked ->
      composeTestRule.onNodeWithTag("roster_card_${locked.id}").assertDoesNotExist()
    }

    // 5. Selecting an unlocked character opens that character's existing progression screen
    composeTestRule.onNodeWithTag("roster_grid")
      .performScrollToNode(hasTestTag("roster_card_hero_slot_04"))
    composeTestRule.onNodeWithTag("roster_card_hero_slot_04").performClick()
    composeTestRule.waitForIdle()

    assertTrue(vm.uiState.value.isProgressionOpen)
    assertTrue(vm.uiState.value.isRosterOpen)
    assertEquals("hero_slot_04", vm.uiState.value.selectedProgressionCharacterId)
    composeTestRule.onNodeWithTag("progression_level_card").assertIsDisplayed()
    assertEquals(initialHero4Level, vm.uiState.value.characterById("hero_slot_04")!!.level)
    assertEquals(initialMaterials, vm.uiState.value.materialInventory)

    // 6. Back from progression returns to Roster; Back from Roster returns to Team
    composeTestRule.onNodeWithTag("progression_back_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(vm.uiState.value.isProgressionOpen)
    assertTrue(vm.uiState.value.isRosterOpen)
    composeTestRule.onNodeWithTag("roster_grid").assertIsDisplayed()

    composeTestRule.onNodeWithTag("roster_back_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(vm.uiState.value.isRosterOpen)
    composeTestRule.onNodeWithTag("combat_slot_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("team_roster_button").assertIsDisplayed()

    // 7-10. Deployment (3 slots), showcase membership, and profile favorite stayed untouched
    assertEquals(3, vm.uiState.value.deployedCharacterIds.size)
    assertEquals(initialDeployed, vm.uiState.value.deployedCharacterIds)
    assertEquals(initialShowcaseMode, vm.uiState.value.showcaseMode)
    assertEquals(initialShowcaseIds, vm.uiState.value.customShowcaseCharacterIds)
    assertEquals(initialFavorite, vm.uiState.value.profile.favoriteCharacterId)
  }

  @Test
  fun `roster screen remains data-driven when a locked character becomes unlocked`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()
    // Unlock hero_slot_06 via existing deterministic shop flow
    vm.purchaseShopItem("shop_03")
    vm.clearStatusMessage()
    assertTrue(vm.uiState.value.characterById("hero_slot_06")!!.isUnlocked)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("team_roster_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.isRosterOpen)

    composeTestRule.onNodeWithTag("roster_grid")
      .performScrollToNode(hasTestTag("roster_card_hero_slot_06"))
    composeTestRule.onNodeWithTag("roster_card_hero_slot_06").assertIsDisplayed()
  }
}
