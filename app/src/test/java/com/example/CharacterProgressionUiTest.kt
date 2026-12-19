package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.model.MoveSlot
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class CharacterProgressionUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `19 - open progression from Team chip, inspect attributes and moves across slides, switch passive, and preserve shell`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Open Character Progression & Moves from Team screen chip
    composeTestRule.onNodeWithTag("team_progression_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // Slide 0 (Overview): Verify core overview sections render
    composeTestRule.onNodeWithTag("progression_slide_overview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("progression_level_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("progression_materials_card").assertIsDisplayed()

    // Upgrade character level via button
    val beforeLv = vm.uiState.value.characterById("hero_slot_01")!!.level
    composeTestRule.onNodeWithTag("progression_level_up_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(beforeLv + 1, vm.uiState.value.characterById("hero_slot_01")!!.level)

    // Slide 1 (Attributes): Navigate via tab and verify defining attributes exist (no Speed)
    composeTestRule.onNodeWithTag("progression_tab_attributes").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_attributes_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("FORTITUDE").assertIsDisplayed()
    composeTestRule.onNodeWithText("WISDOM").assertIsDisplayed()
    composeTestRule.onNodeWithText("COURAGE").assertIsDisplayed()

    // Slide 2 (Moves): Navigate via tab and switch passive outside battle
    composeTestRule.onNodeWithTag("progression_tab_moves").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_moves")
      .performScrollToNode(hasTestTag("move_card_standard_1"))
    composeTestRule.waitForIdle()
    val expectedP2 = vm.uiState.value.progressionConfigFor("hero_slot_01")!!.moveForSlot(MoveSlot.STANDARD_1).passives[1].id
    composeTestRule.onNodeWithTag("passive_standard_1_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals(expectedP2, vm.uiState.value.progressionStateFor("hero_slot_01")!!.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId)

    // Slide 3 (Revival): Verify defeat/revival slide remains accessible
    composeTestRule.onNodeWithTag("progression_tab_revival").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_revival_card").assertIsDisplayed()

    // Toggle battle lock on -> off
    composeTestRule.onNodeWithTag("progression_battle_lock_toggle").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.isInBattle)
    composeTestRule.onNodeWithTag("progression_battle_lock_toggle").performClick()
    composeTestRule.waitForIdle()

    // Return to Team screen and verify Milestone 1 slots and tabs stay intact
    composeTestRule.onNodeWithTag("progression_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("combat_slot_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_idle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_subtab_shop").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("shop_buy_shop_01").assertIsDisplayed()
  }
}
