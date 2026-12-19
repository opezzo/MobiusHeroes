package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.theme.resolveEnvironmentAtmosphere
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TeamScreenLightIdentityTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `team screen preserves HUD, 3 deployment slots, and 3-tab navigation`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Persistent HUD preserved
    composeTestRule.onNodeWithTag("hud_gold_rings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_chaos_shards").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hud_profile_button").assertIsDisplayed()

    // Exactly 3 combat deployment slots preserved
    composeTestRule.onNodeWithTag("combat_slot_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_slot_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("combat_slot_2").assertIsDisplayed()

    // Action chips preserved
    composeTestRule.onNodeWithTag("team_env_picker_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("team_showcase_picker_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("team_stage_preview_button").assertIsDisplayed()

    // Navigation across all 3 primary tabs still works cleanly
    composeTestRule.onNodeWithTag("nav_tab_heroes").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("heroes_factions_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_idle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("idle_subtab_banners").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_team").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("combat_slot_0").assertIsDisplayed()
  }

  @Test
  fun `living environment atmospheres produce distinct palettes per environment`() {
    val envs = PlaceholderMobiusRepository().getEnvironments()
    val coast = resolveEnvironmentAtmosphere(envs.first { it.id == "env_coast" })
    val ruins = resolveEnvironmentAtmosphere(envs.first { it.id == "env_ruins" })
    val industrial = resolveEnvironmentAtmosphere(envs.first { it.id == "env_industrial" })

    assertNotEquals(coast.primaryAccent, ruins.primaryAccent)
    assertNotEquals(coast.primaryAccent, industrial.primaryAccent)
    assertNotEquals(ruins.primaryAccent, industrial.primaryAccent)
    assertEquals(coast.bottomDeckTop, resolveEnvironmentAtmosphere(envs.first { it.id == "env_coast" }).bottomDeckTop)
  }
}
