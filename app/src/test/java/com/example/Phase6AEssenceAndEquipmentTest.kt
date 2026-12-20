package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.persistence.InMemoryMobiusPersistence
import com.example.data.persistence.MobiusPersistenceCodec
import com.example.data.persistence.SharedPreferencesMobiusPersistence
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.GameplayRewardGrant
import com.example.domain.model.GameplayRewardSourceKind
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.EquipHeldItemResult
import com.example.domain.progression.EquipmentEngine
import com.example.domain.progression.EssenceProgressionEngine
import com.example.domain.progression.EssenceSpendResult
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
class Phase6AEssenceAndEquipmentTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `1 - seven chaos emerald essence types exist with distinct IDs, sources, and independent storage`() {
    val definitions = ChaosEmeraldCatalog.getEssenceDefinitions()
    assertEquals(7, definitions.size)
    assertEquals(
      setOf(
        "essence_green",
        "essence_red",
        "essence_blue",
        "essence_yellow",
        "essence_purple",
        "essence_cyan",
        "essence_white",
      ),
      definitions.map { it.essenceId }.toSet(),
    )
    definitions.forEach { def ->
      assertTrue(def.gameplaySources.isNotEmpty())
      assertTrue(def.associatedZoneIds.isNotEmpty())
      assertTrue(def.associatedActivityIds.isNotEmpty())
    }

    val vm = MobiusViewModel()
    val initialRings = vm.uiState.value.wallet.goldRings
    val initialShards = vm.uiState.value.wallet.chaosShards

    // Spend essence and confirm Gold Rings & Chaos Shards remain untouched
    vm.levelUpCharacterWithEssence(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN)
    assertEquals(initialRings, vm.uiState.value.wallet.goldRings)
    assertEquals(initialShards, vm.uiState.value.wallet.chaosShards)
    assertEquals(3, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))
    assertEquals(3, vm.uiState.value.essenceCount(ChaosEmeraldColor.RED))
  }

  @Test
  fun `2 - character affinities match Sonic Green, Shadow Red, and explicit pending for others while allowing cross-color use`() {
    val vm = MobiusViewModel()
    val state = vm.uiState.value

    val sonic = state.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val shadow = state.characterById(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!
    val tails = state.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!
    val knuckles = state.characterById(ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID)!!

    assertEquals(ChaosEmeraldColor.GREEN, sonic.affinity.preferredEssenceColor)
    assertFalse(sonic.affinity.isPending)

    assertEquals(ChaosEmeraldColor.RED, shadow.affinity.preferredEssenceColor)
    assertFalse(shadow.affinity.isPending)

    listOf(tails, knuckles).forEach { pendingHero ->
      assertNull(pendingHero.affinity.preferredEssenceColor)
      assertTrue(pendingHero.affinity.isPending)
    }

    // Cross-color use: Sonic uses Blue Essence (2 units), Tails (pending) uses Green Essence (2 units)
    val sonicStartLv = sonic.level
    vm.levelUpCharacterWithEssence(sonic.id, ChaosEmeraldColor.BLUE)
    assertEquals(sonicStartLv + 1, vm.uiState.value.characterById(sonic.id)!!.level)
    assertEquals(0, vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE))

    val tailsStartLv = tails.level
    vm.levelUpCharacterWithEssence(tails.id, ChaosEmeraldColor.GREEN)
    assertEquals(tailsStartLv + 1, vm.uiState.value.characterById(tails.id)!!.level)
    assertEquals(2, vm.uiState.value.essenceCount(ChaosEmeraldColor.GREEN))
  }

  @Test
  fun `3 - essence progression prevents negative balance and rejects silent ring conversion`() {
    val vm = MobiusViewModel()
    val sonicCfg = vm.uiState.value.progressionConfigFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val sonicProg = vm.uiState.value.progressionStateFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val result = EssenceProgressionEngine.levelUpWithEssence(
      config = sonicCfg,
      state = sonicProg,
      affinity = ChaosEmeraldCatalog.defaultAffinities()[ChaosEmeraldCatalog.SONIC_CHARACTER_ID]!!,
      chosenColor = ChaosEmeraldColor.CYAN,
      essenceInventory = mapOf(ChaosEmeraldColor.CYAN to 1), // non-preferred costs 2
    )
    assertTrue(result is EssenceSpendResult.InsufficientEssence)
    val fail = result as EssenceSpendResult.InsufficientEssence
    assertEquals(2, fail.required)
    assertEquals(1, fail.owned)

    // ViewModel level up with insufficient balance leaves wallet + essence + level intact
    val beforeRings = vm.uiState.value.wallet.goldRings
    val beforeShards = vm.uiState.value.wallet.chaosShards
    val beforeCyan = vm.uiState.value.essenceCount(ChaosEmeraldColor.CYAN)
    val beforeLevel = vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level

    vm.levelUpCharacterWithEssence(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.CYAN)
    assertEquals(beforeRings, vm.uiState.value.wallet.goldRings)
    assertEquals(beforeShards, vm.uiState.value.wallet.chaosShards)
    assertEquals(beforeCyan, vm.uiState.value.essenceCount(ChaosEmeraldColor.CYAN))
    assertEquals(beforeLevel, vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level)
    assertNotNull(vm.uiState.value.statusMessage)
  }

  @Test
  fun `4 - held equipment single slot swap, unequip retention, duplicate prevention, and consumable rejection`() {
    val vm = MobiusViewModel()
    val sonic = vm.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val tails = vm.uiState.value.characterById(ChaosEmeraldCatalog.TAILS_CHARACTER_ID)!!
    val catalog = ChaosEmeraldCatalog.getAllHeldEquipment().associateBy { it.id }
    val heldInv = mapOf(
      ChaosEmeraldColor.GREEN.emeraldItemId to 1,
      ChaosEmeraldColor.RED.emeraldItemId to 1,
    )

    // Reject consumable essence ID
    val invalidEssence = EquipmentEngine.equipItem(
      character = sonic,
      itemId = ChaosEmeraldColor.GREEN.essenceId,
      catalogById = catalog,
      heldItemInventory = heldInv,
      equippedByCharacter = emptyMap(),
    )
    assertTrue(invalidEssence is EquipHeldItemResult.Rejected)

    // Equip Green Emerald on Sonic
    val equipSonic = EquipmentEngine.equipItem(
      character = sonic,
      itemId = ChaosEmeraldColor.GREEN.emeraldItemId,
      catalogById = catalog,
      heldItemInventory = heldInv,
      equippedByCharacter = emptyMap(),
    ) as EquipHeldItemResult.Equipped

    // Reject equipping the same single Green Emerald instance on Tails simultaneously
    val duplicateOnTails = EquipmentEngine.equipItem(
      character = tails,
      itemId = ChaosEmeraldColor.GREEN.emeraldItemId,
      catalogById = catalog,
      heldItemInventory = heldInv,
      equippedByCharacter = equipSonic.updatedEquippedByCharacter,
    )
    assertTrue(duplicateOnTails is EquipHeldItemResult.Rejected)

    // Swap Sonic from Green Emerald to Red Emerald -> single slot holds Red, Green returns to available pool
    val swapSonic = EquipmentEngine.equipItem(
      character = sonic,
      itemId = ChaosEmeraldColor.RED.emeraldItemId,
      catalogById = catalog,
      heldItemInventory = heldInv,
      equippedByCharacter = equipSonic.updatedEquippedByCharacter,
    ) as EquipHeldItemResult.Equipped
    assertEquals(ChaosEmeraldColor.RED.emeraldItemId, swapSonic.updatedEquippedByCharacter[sonic.id])
    assertEquals(ChaosEmeraldColor.GREEN.emeraldItemId, swapSonic.replacedItemId)

    // Tails can now equip the freed Green Emerald!
    val equipTails = EquipmentEngine.equipItem(
      character = tails,
      itemId = ChaosEmeraldColor.GREEN.emeraldItemId,
      catalogById = catalog,
      heldItemInventory = heldInv,
      equippedByCharacter = swapSonic.updatedEquippedByCharacter,
    )
    assertTrue(equipTails is EquipHeldItemResult.Equipped)

    // Unequip removes from slot while retaining owned inventory count
    vm.equipHeldItem(sonic.id, ChaosEmeraldColor.GREEN.emeraldItemId)
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.GREEN.emeraldItemId])
    vm.unequipHeldItem(sonic.id)
    assertNull(vm.uiState.value.equippedHeldItemFor(sonic.id))
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.GREEN.emeraldItemId])
  }

  @Test
  fun `5 - Sonic Green and Shadow Red Chaos Control interactions apply and cleanly revert`() {
    val vm = MobiusViewModel()

    // Base Shadow move before Red Emerald
    val baseShadowChaosControl = vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
      .first { it.baseMove.id == ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID }
    assertFalse(baseShadowChaosControl.isEnhanced)
    assertEquals("Chaos Control", baseShadowChaosControl.displayName)

    val sonicBaseAttrs = vm.uiState.value.attributesFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    val sonicBaseHeldBonus = vm.uiState.value.heldPowerBonusFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)
    assertEquals(0, sonicBaseHeldBonus)

    // Equip Green Emerald on Sonic -> green resonance bonus + aura
    vm.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN.emeraldItemId)
    val sonicAura = vm.uiState.value.effectiveAuraFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertEquals(ChaosEmeraldCatalog.AURA_EFFECT_SONIC_GREEN, sonicAura.auraEffectId)
    assertEquals(ChaosEmeraldColor.GREEN, sonicAura.emeraldColor)
    assertTrue(vm.uiState.value.attributesFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.atk > sonicBaseAttrs.atk)
    assertEquals(42, vm.uiState.value.heldPowerBonusFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID))

    // Equip Red Emerald on Shadow -> Crimson Chaos Control aura + Chaos Control move awakening
    vm.equipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    val shadowAura = vm.uiState.value.effectiveAuraFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)!!
    assertEquals(ChaosEmeraldCatalog.AURA_EFFECT_SHADOW_CHAOS_CONTROL, shadowAura.auraEffectId)
    assertEquals(ChaosEmeraldColor.RED, shadowAura.emeraldColor)

    val awakenedChaosControl = vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
      .first { it.baseMove.id == ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID }
    assertTrue(awakenedChaosControl.isEnhanced)
    assertEquals("Chaos Control [Red Emerald Awakened]", awakenedChaosControl.displayName)
    assertEquals(35, awakenedChaosControl.powerBonusPercent)
    assertEquals("CRIMSON AWAKENED", awakenedChaosControl.enhancedPresentationTag)

    // Unequipping Red Emerald cleanly reverts Shadow's Chaos Control move and removes Crimson aura
    vm.unequipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
    val revertedChaosControl = vm.uiState.value.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
      .first { it.baseMove.id == ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID }
    assertFalse(revertedChaosControl.isEnhanced)
    assertEquals("Chaos Control", revertedChaosControl.displayName)
    assertEquals(0, revertedChaosControl.powerBonusPercent)
    assertNull(vm.uiState.value.effectiveAuraFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID))

    // Verify Sonic does NOT receive Shadow's Crimson Chaos Control interaction even if Sonic equips Red Emerald
    vm.equipHeldItem(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    val sonicGenericRedAura = vm.uiState.value.effectiveAuraFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!
    assertEquals(ChaosEmeraldCatalog.AURA_EFFECT_STANDARD, sonicGenericRedAura.auraEffectId)
    assertNull(vm.uiState.value.activeEmeraldInteractionFor(ChaosEmeraldCatalog.SONIC_CHARACTER_ID))
  }

  @Test
  fun `6 - gameplay stage clear and grant rewards award essence and emeralds idempotently`() {
    val vm = MobiusViewModel()
    val blueBefore = vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE)
    val emeraldBlueBefore = vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId] ?: 0

    vm.recordActCompleted(
      levelId = "z1_a1_frontier_coast",
      zoneId = "zone_1",
      nextLevelId = "z1_a2_emerald_coast_run",
    )

    assertEquals(blueBefore + 1, vm.uiState.value.essenceCount(ChaosEmeraldColor.BLUE))
    assertEquals(emeraldBlueBefore + 1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])

    // Replaying Act 1 grants replay essence without duplicating the one-time Physical Blue Emerald
    vm.recordActCompleted(
      levelId = "z1_a1_frontier_coast",
      zoneId = "zone_1",
      nextLevelId = "z1_a2_emerald_coast_run",
    )
    assertEquals(emeraldBlueBefore + 1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])

    // Explicit one-time gameplay grant deduplication
    val customGrant = GameplayRewardGrant(
      grantId = "phase6a_test_grant",
      title = "Emerald Shrine Discovery",
      sourceKind = GameplayRewardSourceKind.EXPLORATION_NODE,
      associatedLocationId = "loc_frontier_coast",
      essenceRewards = mapOf(ChaosEmeraldColor.PURPLE to 3),
      heldItemRewards = mapOf(ChaosEmeraldColor.CYAN.emeraldItemId to 1),
    )
    val purpleBefore = vm.uiState.value.essenceCount(ChaosEmeraldColor.PURPLE)
    vm.grantGameplayRewards(customGrant)
    vm.grantGameplayRewards(customGrant)
    assertEquals(purpleBefore + 3, vm.uiState.value.essenceCount(ChaosEmeraldColor.PURPLE))
    assertEquals(1, vm.uiState.value.heldItemInventory[ChaosEmeraldColor.CYAN.emeraldItemId])
  }

  @Test
  fun `7 - progression, essence balances, affinities, and equipped items survive full ViewModel restart`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsName = "phase6a_restart_test_${System.nanoTime()}"
    val persistence = SharedPreferencesMobiusPersistence(context, prefsName = prefsName)
    val factory = MobiusViewModelFactory(persistence = persistence)

    val session1 = factory.create(MobiusViewModel::class.java)
    session1.levelUpCharacterWithEssence(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, ChaosEmeraldColor.GREEN)
    session1.equipHeldItem(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, ChaosEmeraldColor.RED.emeraldItemId)
    session1.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_emerald_coast_run")

    val expectedSonicLevel = session1.uiState.value.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level
    val expectedGreenEssence = session1.uiState.value.essenceCount(ChaosEmeraldColor.GREEN)
    val expectedBlueEmeraldQty = session1.uiState.value.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId]

    // Recreate ViewModel from scratch backed by the same SharedPreferences store
    val session2 = MobiusViewModelFactory(
      persistence = SharedPreferencesMobiusPersistence(context, prefsName = prefsName),
    ).create(MobiusViewModel::class.java)

    val restored = session2.uiState.value
    assertEquals(expectedSonicLevel, restored.characterById(ChaosEmeraldCatalog.SONIC_CHARACTER_ID)!!.level)
    assertEquals(expectedGreenEssence, restored.essenceCount(ChaosEmeraldColor.GREEN))
    assertEquals(ChaosEmeraldColor.RED.emeraldItemId, restored.equippedHeldItemFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)?.id)
    assertEquals(expectedBlueEmeraldQty, restored.heldItemInventory[ChaosEmeraldColor.BLUE.emeraldItemId])
    assertEquals(
      ChaosEmeraldCatalog.AURA_EFFECT_SHADOW_CHAOS_CONTROL,
      restored.effectiveAuraFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)?.auraEffectId,
    )
    assertTrue(
      restored.resolvedMovesFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)
        .first { it.baseMove.id == ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID }
        .isEnhanced,
    )

    // Verify codec corruption / duplicate recovery
    val catalogById = ChaosEmeraldCatalog.getAllHeldEquipment().associateBy { it.id }
    val (cleanHeld, cleanEquipped) = MobiusPersistenceCodec.sanitizeEquipmentAssignments(
      rawHeldInventory = mapOf(
        ChaosEmeraldColor.RED.emeraldItemId to 1,
        "unknown_corrupted_item" to 5,
        ChaosEmeraldColor.GREEN.essenceId to 2, // consumable ID must be stripped
      ),
      rawEquippedByCharacter = mapOf(
        ChaosEmeraldCatalog.SHADOW_CHARACTER_ID to ChaosEmeraldColor.RED.emeraldItemId,
        ChaosEmeraldCatalog.SONIC_CHARACTER_ID to ChaosEmeraldColor.RED.emeraldItemId, // duplicate on 1 copy
        "nonexistent_hero" to ChaosEmeraldColor.RED.emeraldItemId,
      ),
      catalogById = catalogById,
      validCharacterIds = setOf(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, ChaosEmeraldCatalog.SONIC_CHARACTER_ID),
    )
    assertEquals(mapOf(ChaosEmeraldColor.RED.emeraldItemId to 1), cleanHeld)
    assertEquals(mapOf(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID to ChaosEmeraldColor.RED.emeraldItemId), cleanEquipped)
    assertTrue(MobiusPersistenceCodec.decodeOrNull("not-valid-json") == null)
  }

  @Test
  fun `8 - Progression UI shows essence chips, affinity, empty-slot state, Shadow Red Crimson Chaos Control awakening and clean revert`() {
    val persistence = InMemoryMobiusPersistence()
    val vm = MobiusViewModel(persistence = persistence)
    vm.enterGameFromTitle()
    vm.openCharacterProgression(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID)

    composeTestRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeTestRule.waitForIdle()

    // Essence & Affinity section visible on Shadow's Overview
    composeTestRule.onNodeWithTag("progression_slide_overview")
      .performScrollToNode(hasTestTag("progression_essence_panel"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_essence_panel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("progression_affinity_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("essence_chip_red").assertIsDisplayed()
    composeTestRule.onNodeWithTag("essence_chip_blue").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ChaosEmeraldColor.BLUE, vm.uiState.value.selectedEssenceColorFor(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID))

    // Empty Held Equipment slot state -> Equip Red Chaos Emerald -> triggers Crimson Chaos Control interaction & aura
    composeTestRule.onNodeWithTag("progression_slide_overview")
      .performScrollToNode(hasTestTag("held_equipment_slot_card"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Empty Held Slot").assertIsDisplayed()

    composeTestRule.onNodeWithTag("progression_slide_overview")
      .performScrollToNode(hasTestTag("equip_item_emerald_red"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("equip_item_emerald_red").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("progression_slide_overview")
      .performScrollToNode(hasTestTag("held_interaction_banner_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("held_interaction_banner_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}")
      .assertIsDisplayed()

    composeTestRule.onAllNodesWithTag("emerald_aura_${ChaosEmeraldCatalog.SHADOW_CHARACTER_ID}_red")
      .onLast()
      .performScrollTo()
      .assertIsDisplayed()

    // Moves slide shows awakened Chaos Control
    composeTestRule.onNodeWithTag("progression_tab_moves").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_moves")
      .performScrollToNode(hasTestTag("move_card_standard_2"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("move_enhanced_badge_${ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID}")
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Chaos Control [Red Emerald Awakened]").assertIsDisplayed()

    // Return to Overview and Unequip -> Moves slide cleanly reverts to base Chaos Control
    composeTestRule.onNodeWithTag("progression_tab_overview").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_overview")
      .performScrollToNode(hasTestTag("held_unequip_button"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("held_unequip_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("progression_tab_moves").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("progression_slide_moves")
      .performScrollToNode(hasTestTag("move_card_standard_2"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Chaos Control").assertIsDisplayed()
  }
}
