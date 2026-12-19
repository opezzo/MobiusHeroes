package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.domain.model.MoveSlot
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.CharacterMotifKind
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.resolveCharacterVisualTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class RosterSlideExperienceTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `character visual themes adapt per character palette and fall back conservatively`() {
    val characters = PlaceholderMobiusRepository().getCharacters()
    val themes = characters.map { resolveCharacterVisualTheme(it) }

    // Every character in the placeholder roster resolves a non-fallback palette
    themes.forEach { theme ->
      assertFalse(theme.isFallback)
      assertTrue(theme.paletteSourceLabel.contains("Placeholder Palette"))
    }

    // Distinct palettes and silhouette motifs across characters
    val distinctAccents = themes.map { it.primaryAccent }.toSet()
    val distinctMotifs = themes.map { it.motifKind }.toSet()
    assertEquals(characters.size, distinctAccents.size)
    assertEquals(characters.size, distinctMotifs.size)

    // Specific silhouette mappings match existing data
    assertEquals(CharacterMotifKind.SPEED_STREAKS, resolveCharacterVisualTheme(characters[0]).motifKind)
    assertEquals(CharacterMotifKind.WING_ARCS, resolveCharacterVisualTheme(characters[1]).motifKind)
    assertEquals(CharacterMotifKind.IMPACT_CHEVRONS, resolveCharacterVisualTheme(characters[2]).motifKind)
    assertEquals(CharacterMotifKind.GRID_CIRCUIT, resolveCharacterVisualTheme(characters[4]).motifKind)
    assertEquals(CharacterMotifKind.AURA_DIAMONDS, resolveCharacterVisualTheme(characters[5]).motifKind)

    // Null character uses documented conservative fallback
    val nullFallback = resolveCharacterVisualTheme(null)
    assertTrue(nullFallback.isFallback)
    assertEquals(MobiusLightPalette.ElectricBlue, nullFallback.primaryAccent)
    assertEquals(CharacterMotifKind.DEFAULT_DOTS, nullFallback.motifKind)
    assertTrue(nullFallback.paletteSourceLabel.contains("Fallback"))

    // Transparent/unusable hex values also trigger conservative fallback
    val brokenHero = characters[0].copy(
      visualStyle = characters[0].visualStyle.copy(
        primaryColorHex = 0x00000000L,
        accentColorHex = 0x00000000L,
      ),
    )
    val hexFallback = resolveCharacterVisualTheme(brokenHero)
    assertTrue(hexFallback.isFallback)
    assertEquals(MobiusLightPalette.ElectricBlue, hexFallback.primaryAccent)
    assertNotEquals(themes[0].primaryAccent, hexFallback.primaryAccent)
  }

  @Test
  fun `roster supports horizontal swiping, preserves read-only badges, and stays independent`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()

    val initialDeployed = vm.uiState.value.deployedCharacterIds
    val initialShowcaseMode = vm.uiState.value.showcaseMode
    val initialShowcaseIds = vm.uiState.value.customShowcaseCharacterIds
    val initialFavorite = vm.uiState.value.profile.favoriteCharacterId

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Open Roster from Team
    composeTestRule.onNodeWithTag("team_roster_button").performClick()
    composeTestRule.waitForIdle()

    // First slide: hero_slot_01 is IN TEAM
    composeTestRule.onNodeWithTag("roster_card_hero_slot_01").assertIsDisplayed()
    composeTestRule.onNodeWithTag("roster_badge_in_team_hero_slot_01", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("roster_card_hero_slot_01").assertTextContains("IN TEAM", substring = true)
    composeTestRule.onNodeWithTag("roster_page_counter").assertTextContains("1 / 5", substring = true)

    // Swipe horizontally to second slide: hero_slot_02 is both IN TEAM and FAV
    composeTestRule.onNodeWithTag("roster_grid").performTouchInput {
      swipeLeft(startX = right - 20f, endX = left + 20f, durationMillis = 300L)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("roster_page_counter").assertTextContains("2 / 5", substring = true)
    composeTestRule.onNodeWithTag("roster_card_hero_slot_02").assertIsDisplayed()
    composeTestRule.onNodeWithTag("roster_badge_in_team_hero_slot_02", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("roster_badge_fav_hero_slot_02", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("roster_card_hero_slot_02").assertTextContains("IN TEAM", substring = true)
    composeTestRule.onNodeWithTag("roster_card_hero_slot_02").assertTextContains("FAV", substring = true)

    // Jump via page indicator dot to hero_slot_04 (index 3)
    composeTestRule.onNodeWithTag("roster_indicator_3").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("roster_card_hero_slot_04").assertIsDisplayed()
    composeTestRule.onNodeWithTag("roster_page_counter").assertTextContains("4 / 5", substring = true)

    // Swipe back left -> right to hero_slot_03
    composeTestRule.onNodeWithTag("roster_grid").performTouchInput {
      swipeRight(startX = left + 20f, endX = right - 20f, durationMillis = 300L)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("roster_page_counter").assertTextContains("3 / 5", substring = true)
    composeTestRule.onNodeWithTag("roster_card_hero_slot_03").assertIsDisplayed()

    // Locked hero must not be present
    composeTestRule.onNodeWithTag("roster_card_hero_slot_06").assertDoesNotExist()

    // Deployment, showcase, and favorite are untouched
    assertEquals(initialDeployed, vm.uiState.value.deployedCharacterIds)
    assertEquals(initialShowcaseMode, vm.uiState.value.showcaseMode)
    assertEquals(initialShowcaseIds, vm.uiState.value.customShowcaseCharacterIds)
    assertEquals(initialFavorite, vm.uiState.value.profile.favoriteCharacterId)
  }

  @Test
  fun `progression horizontal slides retain all info, move upgrades, passive switching, and battle lock`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Open Roster -> select hero_slot_01 -> CharacterProgressionScreen
    composeTestRule.onNodeWithTag("team_roster_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("roster_open_progression_hero_slot_01").performClick()
    composeTestRule.waitForIdle()

    // Slide 0: Overview (identity, level, individual point reserve, materials)
    composeTestRule.onNodeWithTag("progression_slide_overview").assertIsDisplayed()
    composeTestRule.onNodeWithText("INDIVIDUAL POINT RESERVE").assertIsDisplayed()
    composeTestRule.onNodeWithTag("progression_materials_card").assertIsDisplayed()

    // Swipe to Slide 1: Attributes (all 8 attributes + relationships)
    composeTestRule.onNodeWithTag("progression_pager").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_attributes").assertIsDisplayed()
    composeTestRule.onNodeWithText("FORTITUDE").assertIsDisplayed()
    composeTestRule.onNodeWithText("WISDOM").assertIsDisplayed()
    composeTestRule.onNodeWithText("COURAGE").assertIsDisplayed()
    composeTestRule.onNodeWithTag("progression_slide_attributes")
      .performScrollToNode(hasTestTag("progression_attributes_card"))
    composeTestRule.onNodeWithText("Counter").assertIsDisplayed()

    // Swipe to Slide 2: Moves (3 moves, independent upgrade, 5 passives/move)
    composeTestRule.onNodeWithTag("progression_pager").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_moves").assertIsDisplayed()

    val heroLevelBeforeMoveUpgrade = vm.uiState.value.characterById("hero_slot_01")!!.level
    val moveLevelBefore = vm.uiState.value.progressionStateFor("hero_slot_01")!!
      .moveStates[MoveSlot.STANDARD_1]!!.upgradeLevel
    val ringsBefore = vm.uiState.value.wallet.goldRings

    composeTestRule.onNodeWithTag("progression_slide_moves")
      .performScrollToNode(hasTestTag("upgrade_move_standard_1"))
    composeTestRule.onNodeWithTag("upgrade_move_standard_1").performClick()
    composeTestRule.waitForIdle()

    val moveLevelAfter = vm.uiState.value.progressionStateFor("hero_slot_01")!!
      .moveStates[MoveSlot.STANDARD_1]!!.upgradeLevel
    assertEquals(moveLevelBefore + 1, moveLevelAfter)
    assertEquals(heroLevelBeforeMoveUpgrade, vm.uiState.value.characterById("hero_slot_01")!!.level)
    assertTrue(vm.uiState.value.wallet.goldRings < ringsBefore)

    // Switch passive freely outside battle
    val passives = vm.uiState.value.progressionConfigFor("hero_slot_01")!!
      .moveForSlot(MoveSlot.STANDARD_1).passives
    assertEquals(5, passives.size)
    composeTestRule.onNodeWithTag("progression_slide_moves")
      .performScrollToNode(hasTestTag("passive_standard_1_2"))
    composeTestRule.onNodeWithTag("passive_standard_1_2").performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      passives[2].id,
      vm.uiState.value.progressionStateFor("hero_slot_01")!!.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId,
    )

    // Enable battle lock -> passive switch must be blocked
    composeTestRule.onNodeWithTag("progression_battle_lock_toggle").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.isInBattle)
    composeTestRule.onNodeWithTag("passive_standard_1_3").performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      passives[2].id,
      vm.uiState.value.progressionStateFor("hero_slot_01")!!.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId,
    )

    // Swipe to Slide 3: Defeat & Revival Systems
    composeTestRule.onNodeWithTag("progression_pager").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_revival").assertIsDisplayed()
    composeTestRule.onNodeWithText("In-Battle Revival · Motivation Action").assertIsDisplayed()
    composeTestRule.onNodeWithText("Post-Battle Revival Timer").assertIsDisplayed()

    // Back from Progression returns to Roster; back from Roster returns to Team
    composeTestRule.onNodeWithTag("progression_back_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(vm.uiState.value.isRosterOpen)
    assertFalse(vm.uiState.value.isProgressionOpen)

    composeTestRule.onNodeWithTag("roster_back_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(vm.uiState.value.isRosterOpen)
    composeTestRule.onNodeWithTag("combat_slot_0").assertIsDisplayed()
  }
}
