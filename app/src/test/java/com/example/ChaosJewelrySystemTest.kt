package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.persistence.MobiusPersistenceCodec
import com.example.data.persistence.MobiusProgressionPersistence
import com.example.data.placeholder.PlaceholderProgressionCatalog
import com.example.domain.jewelry.ChaosCombatTurnEngine
import com.example.domain.jewelry.ChaosJewelryAffixInstance
import com.example.domain.jewelry.ChaosJewelryAffixRegistry
import com.example.domain.jewelry.ChaosJewelryEngine
import com.example.domain.jewelry.ChaosJewelryGenerator
import com.example.domain.jewelry.ChaosJewelryItem
import com.example.domain.jewelry.ChaosJewelryLevelUpResult
import com.example.domain.jewelry.ChaosJewelryRarity
import com.example.domain.jewelry.ChaosJewelryType
import com.example.domain.jewelry.ChaosMoveRegistry
import com.example.domain.jewelry.CombatTurnAction
import com.example.domain.jewelry.EnemyTurnCombatant
import com.example.domain.jewelry.HeroTurnCombatant
import com.example.domain.jewelry.OldKingdomFirstClearRewardResult
import com.example.domain.jewelry.OldKingdomRewardEngine
import com.example.domain.jewelry.OldKingdomTempleRewardState
import com.example.domain.jewelry.TurnExecutionResult
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.EconomyWallet
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.MoveSlot
import com.example.domain.model.PersistentMobiusState
import com.example.domain.model.PointReserveState
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.CharacterProgressionEngine
import com.example.domain.simulation.EnemyArchetypeDefinition
import com.example.domain.simulation.EnemyDomain
import com.example.ui.screens.CharacterProgressionScreen
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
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
import kotlin.random.Random

private class InMemoryJewelryPersistence(
  initialRaw: String? = null,
) : MobiusProgressionPersistence {
  var rawJson: String? = initialRaw
  override fun loadState(): PersistentMobiusState? = rawJson?.let(MobiusPersistenceCodec::decodeOrNull)
  override fun saveState(state: PersistentMobiusState) {
    rawJson = MobiusPersistenceCodec.encode(state)
  }
  override fun clear() {
    rawJson = null
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class ChaosJewelrySystemTest {

  @get:Rule
  val composeRule = createComposeRule()

  // ---------------------------------------------------------------------------
  // 1. EQUIPMENT TESTS
  // ---------------------------------------------------------------------------

  @Test
  fun allFiveJewelryTypesAreEquippableThroughSingleHeldSlot() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val heroId = "hero_slot_01"

    ChaosJewelryType.entries.forEachIndexed { idx, type ->
      val item = ChaosJewelryGenerator.generateItem(
        rarity = ChaosJewelryRarity.EPIC,
        acquisitionSource = "Test Drop",
        forcedType = type,
        forcedAlignment = ChaosEmeraldColor.entries[idx % ChaosEmeraldColor.entries.size],
        itemId = "test_jewelry_${type.name.lowercase()}",
        random = Random(100 + idx),
      )
      assertTrue(vm.acquireChaosJewelry(item))
      vm.equipHeldItem(heroId, item.id)

      val state = vm.uiState.value
      assertEquals(item.id, state.equippedItemByCharacter[heroId])
      assertEquals(EquipmentCategory.CHAOS_JEWELRY, state.equippedHeldItemFor(heroId)?.category)
      assertEquals(type, state.equippedJewelryFor(heroId)?.type)
      assertNotNull(state.activeChaosMoveFor(heroId))
    }

    // Only ONE held item slot exists per character
    assertEquals(1, vm.uiState.value.equippedItemByCharacter.count { it.key == heroId })
  }

  @Test
  fun singleHeldEquipmentSlotEnforcedAndSwappingBetweenJewelryAndEmeraldPreservesInventory() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val heroId = "hero_slot_01"
    val jewelry = ChaosJewelryGenerator.generateItem(
      rarity = ChaosJewelryRarity.RARE,
      acquisitionSource = "Test Relic",
      forcedType = ChaosJewelryType.RINGS,
      forcedAlignment = ChaosEmeraldColor.BLUE,
      itemId = "ring_swap_test",
      random = Random(42),
    )
    vm.acquireChaosJewelry(jewelry)

    // Equip jewelry first
    vm.equipHeldItem(heroId, jewelry.id)
    assertEquals(jewelry.id, vm.uiState.value.equippedItemByCharacter[heroId])
    assertNotNull(vm.uiState.value.activeChaosMoveFor(heroId))

    // Swap to an owned Physical Chaos Emerald (Starter Green Emerald is owned by default)
    val greenEmeraldId = vm.uiState.value.heldEquipmentCatalog
      .first { it.emeraldColor == ChaosEmeraldColor.GREEN }.id
    vm.equipHeldItem(heroId, greenEmeraldId)
    val afterSwapToEmerald = vm.uiState.value
    assertEquals(greenEmeraldId, afterSwapToEmerald.equippedItemByCharacter[heroId])
    assertNull("Chaos Move must be revoked immediately when swapped to non-jewelry", afterSwapToEmerald.activeChaosMoveFor(heroId))
    assertNotNull("Swapped-out jewelry must remain in player inventory", afterSwapToEmerald.jewelryById(jewelry.id))

    // Swap back to jewelry — Emerald stays in inventory
    vm.equipHeldItem(heroId, jewelry.id)
    val afterSwapBack = vm.uiState.value
    assertEquals(jewelry.id, afterSwapBack.equippedItemByCharacter[heroId])
    assertTrue((afterSwapBack.heldItemInventory[greenEmeraldId] ?: 0) >= 1)
    assertNotNull(afterSwapBack.activeChaosMoveFor(heroId))
  }

  @Test
  fun zeroCharacterRestrictionsEveryHeroCanEquipEveryJewelryType() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val allHeroes = vm.uiState.value.characters
    assertTrue("Expected full character roster", allHeroes.size >= 4)

    val items = ChaosJewelryType.entries.mapIndexed { idx, type ->
      ChaosJewelryGenerator.generateItem(
        rarity = ChaosJewelryRarity.LEGENDARY,
        acquisitionSource = "Universal Test",
        forcedType = type,
        forcedAlignment = ChaosEmeraldColor.entries[idx],
        itemId = "univ_${type.name.lowercase()}",
        random = Random(300 + idx),
      ).also { vm.acquireChaosJewelry(it) }
    }

    // Every single character (unlocked or locked in roster) can equip every single jewelry type
    items.forEach { jewelry ->
      allHeroes.forEach { hero ->
        vm.equipHeldItem(hero.id, jewelry.id)
        assertEquals(
          "Character ${hero.id} must be able to equip ${jewelry.type}",
          jewelry.id,
          vm.uiState.value.equippedItemByCharacter[hero.id],
        )
        vm.unequipHeldItem(hero.id)
        assertNull(vm.uiState.value.equippedItemByCharacter[hero.id])
      }
    }
  }

  @Test
  fun singleJewelryInstanceCannotBeEquippedByTwoCharactersSimultaneously() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val jewelry = ChaosJewelryGenerator.generateItem(
      rarity = ChaosJewelryRarity.EPIC,
      acquisitionSource = "Unique Instance",
      forcedType = ChaosJewelryType.NECKLACES,
      forcedAlignment = ChaosEmeraldColor.PURPLE,
      itemId = "unique_necklace_01",
      random = Random(77),
    )
    vm.acquireChaosJewelry(jewelry)

    vm.equipHeldItem("hero_slot_01", jewelry.id)
    assertEquals(jewelry.id, vm.uiState.value.equippedItemByCharacter["hero_slot_01"])

    // Second hero cannot steal an already-equipped single jewelry copy
    vm.equipHeldItem("hero_slot_02", jewelry.id)
    assertEquals(jewelry.id, vm.uiState.value.equippedItemByCharacter["hero_slot_01"])
    assertNull(vm.uiState.value.equippedItemByCharacter["hero_slot_02"])
  }

  @Test
  fun unequippingJewelryImmediatelyRemovesChaosMoveAndBonuses() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val heroId = "hero_slot_01"
    val baseAttrs = vm.uiState.value.attributesFor(heroId)!!
    val basePower = vm.uiState.value.heldPowerBonusFor(heroId)

    val item = ChaosJewelryItem(
      id = "unequip_check_01",
      type = ChaosJewelryType.RINGS,
      name = "Test Crimson Signet",
      rarity = ChaosJewelryRarity.LEGENDARY,
      emeraldAlignment = ChaosEmeraldColor.RED,
      chaosMoveId = "cm_chaos_flare",
      level = 18,
      affix1 = ChaosJewelryAffixInstance(slotIndex = 1, affixId = "affix_crg_striker_edge", unlockLevel = 3),
      affix2 = ChaosJewelryAffixInstance(slotIndex = 2, affixId = "affix_fort_vital_shell", unlockLevel = 11),
      acquisitionSource = "Test",
    )
    vm.acquireChaosJewelry(item)
    vm.equipHeldItem(heroId, item.id)

    val equippedAttrs = vm.uiState.value.attributesFor(heroId)!!
    assertTrue("ATK must increase while ATK affix is unlocked & equipped", equippedAttrs.atk > baseAttrs.atk)
    assertTrue("HP must increase while HP affix is unlocked & equipped", equippedAttrs.hp > baseAttrs.hp)
    assertTrue(vm.uiState.value.heldPowerBonusFor(heroId) > basePower)
    assertEquals("cm_chaos_flare", vm.uiState.value.activeChaosMoveFor(heroId)?.id)

    vm.unequipHeldItem(heroId)
    assertEquals(baseAttrs, vm.uiState.value.attributesFor(heroId))
    assertEquals(basePower, vm.uiState.value.heldPowerBonusFor(heroId))
    assertNull(vm.uiState.value.activeChaosMoveFor(heroId))
    assertNull(vm.uiState.value.resolvedJewelryBonusesFor(heroId))
  }

  // ---------------------------------------------------------------------------
  // 2. AFFIX TESTS
  // ---------------------------------------------------------------------------

  @Test
  fun generatedItemsAlwaysHaveTwoDistinctCompatibleAffixesAndValidUnlockLevels() {
    var seed = 1
    ChaosJewelryType.entries.forEach { type ->
      ChaosEmeraldColor.entries.forEach { color ->
        ChaosJewelryRarity.entries.forEach { rarity ->
          val item = ChaosJewelryGenerator.generateItem(
            rarity = rarity,
            acquisitionSource = "Matrix Test",
            forcedType = type,
            forcedAlignment = color,
            random = Random(seed++),
          )
          val issues = ChaosJewelryGenerator.validateItem(item)
          assertTrue(
            "Validation failed for ($type, $color, $rarity): $issues",
            issues.isEmpty(),
          )
          assertEquals(2, item.affixes.size)
          assertNotEquals(item.affix1.affixId, item.affix2.affixId)
          assertTrue(item.affix1.unlockLevel in 2..9)
          assertTrue(item.affix2.unlockLevel in 10..17)
          assertTrue(item.affix2.unlockLevel > item.affix1.unlockLevel)

          // Compatibility rules strictly respected
          val def1 = ChaosJewelryAffixRegistry.findById(item.affix1.affixId)!!
          val def2 = ChaosJewelryAffixRegistry.findById(item.affix2.affixId)!!
          assertTrue(def1.isCompatibleWith(type, color, rarity))
          assertTrue(def2.isCompatibleWith(type, color, rarity))
        }
      }
    }
  }

  @Test
  fun ancientExclusiveAffixesNeverRollOnLowerRaritiesAndAreRejectedByValidator() {
    val ancientAffixIds = ChaosJewelryAffixRegistry.allAffixes()
      .filter { it.minRarity == ChaosJewelryRarity.ANCIENT }
      .map { it.id }
      .toSet()
    assertTrue("Expected Ancient-exclusive affixes in registry", ancientAffixIds.isNotEmpty())

    val lowerRarities = listOf(
      ChaosJewelryRarity.UNCOMMON,
      ChaosJewelryRarity.RARE,
      ChaosJewelryRarity.EPIC,
      ChaosJewelryRarity.LEGENDARY,
    )
    val rng = Random(909)
    repeat(120) { idx ->
      val rarity = lowerRarities[idx % lowerRarities.size]
      val item = ChaosJewelryGenerator.generateItem(
        rarity = rarity,
        acquisitionSource = "Lower Rarity Sweep",
        random = rng,
      )
      assertFalse(
        "Ancient affix rolled on $rarity",
        item.affix1.affixId in ancientAffixIds || item.affix2.affixId in ancientAffixIds,
      )
    }

    // Validator explicitly rejects mismatched rarity/type combinations
    val invalidItem = ChaosJewelryItem(
      id = "invalid_ancient_affix_on_uncommon",
      type = ChaosJewelryType.RINGS,
      name = "Invalid Ring",
      rarity = ChaosJewelryRarity.UNCOMMON,
      emeraldAlignment = ChaosEmeraldColor.RED,
      chaosMoveId = "cm_chaos_flare",
      affix1 = ChaosJewelryAffixInstance(1, ancientAffixIds.first(), 3),
      affix2 = ChaosJewelryAffixInstance(2, "affix_crg_striker_edge", 12),
      acquisitionSource = "Invalid",
    )
    assertTrue(ChaosJewelryGenerator.validateItem(invalidItem).isNotEmpty())
  }

  @Test
  fun lockedAffixesContributeZeroBonusAndUnlockAtExactUnlockLevel() {
    val baseAttrs = AttributeSnapshot(
      hp = 400, atk = 80, special = 70, def = 65, counter = 55,
      wisdom = 40, courage = 45, fortitude = 50,
    )
    val itemLv1 = ChaosJewelryItem(
      id = "unlock_gate_test",
      type = ChaosJewelryType.BRACELETS,
      name = "Gated Bracelet",
      rarity = ChaosJewelryRarity.EPIC,
      emeraldAlignment = ChaosEmeraldColor.YELLOW,
      chaosMoveId = "cm_slipstream_surge",
      level = 1,
      affix1 = ChaosJewelryAffixInstance(1, "affix_crg_striker_edge", unlockLevel = 5),
      affix2 = ChaosJewelryAffixInstance(2, "affix_fort_vital_shell", unlockLevel = 13),
      acquisitionSource = "Test",
    )

    // Level 1 & Level 4: both locked -> zero bonuses
    val atLv1 = ChaosJewelryEngine.evaluateBonuses(itemLv1, baseAttrs)
    assertFalse(atLv1.affix1.isUnlocked)
    assertFalse(atLv1.affix2.isUnlocked)
    assertEquals(0f, atLv1.affix1.effectiveValue, 0.0001f)
    assertEquals(0f, atLv1.affix2.effectiveValue, 0.0001f)
    assertEquals(0, atLv1.attributeBonuses.atk)
    assertEquals(0, atLv1.attributeBonuses.hp)

    val atLv4 = ChaosJewelryEngine.evaluateBonuses(itemLv1.copy(level = 4), baseAttrs)
    assertFalse(atLv4.affix1.isUnlocked)
    assertEquals(0, atLv4.attributeBonuses.atk)

    // Level 5: Affix 1 unlocks, Affix 2 still locked
    val atLv5 = ChaosJewelryEngine.evaluateBonuses(itemLv1.copy(level = 5), baseAttrs)
    assertTrue(atLv5.affix1.isUnlocked)
    assertFalse(atLv5.affix2.isUnlocked)
    assertTrue(atLv5.affix1.effectiveValue > 0f)
    assertTrue(atLv5.attributeBonuses.atk > 0)
    assertEquals(0, atLv5.attributeBonuses.hp)

    // Level 13: Both unlocked
    val atLv13 = ChaosJewelryEngine.evaluateBonuses(itemLv1.copy(level = 13), baseAttrs)
    assertTrue(atLv13.affix1.isUnlocked)
    assertTrue(atLv13.affix2.isUnlocked)
    assertTrue(atLv13.attributeBonuses.atk > atLv5.attributeBonuses.atk)
    assertTrue(atLv13.attributeBonuses.hp > 0)
  }

  @Test
  fun levelingAndPersistencePreserveAffixIdentitiesAndUnlockLevelsWithoutRerolling() {
    val persistence = InMemoryJewelryPersistence()
    val vm = MobiusViewModel(persistence = persistence)
    val item = ChaosJewelryGenerator.generateItem(
      rarity = ChaosJewelryRarity.RARE,
      acquisitionSource = "Persistence Test",
      forcedType = ChaosJewelryType.EARRINGS,
      forcedAlignment = ChaosEmeraldColor.CYAN,
      itemId = "earring_persist_01",
      random = Random(515),
    )
    vm.acquireChaosJewelry(item)
    val originalAffix1 = item.affix1
    val originalAffix2 = item.affix2
    val originalMoveId = item.chaosMoveId

    // Level up multiple times
    repeat(3) {
      assertTrue(vm.levelUpChaosJewelry(item.id))
    }

    val afterLeveling = vm.uiState.value.jewelryById(item.id)!!
    assertEquals(4, afterLeveling.level)
    assertEquals(originalAffix1, afterLeveling.affix1)
    assertEquals(originalAffix2, afterLeveling.affix2)
    assertEquals(originalMoveId, afterLeveling.chaosMoveId)

    // Reload from persistence into a fresh ViewModel
    val reloadedVm = MobiusViewModel(persistence = persistence)
    val reloadedItem = reloadedVm.uiState.value.jewelryById(item.id)!!
    assertEquals(afterLeveling, reloadedItem)
  }

  // ---------------------------------------------------------------------------
  // 3. SCALING & PROGRESSION TESTS
  // ---------------------------------------------------------------------------

  @Test
  fun levelingIncreasesUnlockedAffixStrengthAndCapsStrictlyAtLevelTwenty() {
    val baseAttrs = AttributeSnapshot(
      hp = 360, atk = 75, special = 75, def = 60, counter = 50,
      wisdom = 35, courage = 35, fortitude = 35,
    )
    var item = ChaosJewelryItem(
      id = "scaling_lv_test",
      type = ChaosJewelryType.CIRCLETS,
      name = "Scaling Circlet",
      rarity = ChaosJewelryRarity.RARE,
      emeraldAlignment = ChaosEmeraldColor.WHITE,
      chaosMoveId = "cm_harmonic_rift",
      level = 1,
      affix1 = ChaosJewelryAffixInstance(1, "affix_wis_arcane_conduit", unlockLevel = 2),
      affix2 = ChaosJewelryAffixInstance(2, "affix_wis_special_ward", unlockLevel = 10),
      acquisitionSource = "Test",
    )

    var wallet = EconomyWallet(goldRings = 50_000, chaosShards = 500)
    var previousAffix1Val = 0f

    // Level from 1 -> 20
    for (expectedLevel in 2..20) {
      val result = ChaosJewelryEngine.levelUpItem(item, wallet)
      assertTrue("Expected LeveledUp at target Lv.$expectedLevel", result is ChaosJewelryLevelUpResult.LeveledUp)
      val leveled = result as ChaosJewelryLevelUpResult.LeveledUp
      item = leveled.updatedItem
      wallet = leveled.updatedWallet
      assertEquals(expectedLevel, item.level)

      val eval = ChaosJewelryEngine.evaluateBonuses(item, baseAttrs)
      assertTrue(
        "Unlocked Affix 1 strength must increase or stay capped as level increases (Lv.$expectedLevel)",
        eval.affix1.effectiveValue >= previousAffix1Val,
      )
      if (!eval.affix1.isCapped && previousAffix1Val > 0f) {
        assertTrue(eval.affix1.effectiveValue > previousAffix1Val)
      }
      previousAffix1Val = eval.affix1.effectiveValue
    }

    assertEquals(20, item.level)
    assertTrue(item.isAtMaxLevel)
    assertNull(ChaosJewelryEngine.quoteLevelUpCost(item))

    // Level 21 strictly rejected
    val overCap = ChaosJewelryEngine.levelUpItem(item, wallet)
    assertTrue(overCap is ChaosJewelryLevelUpResult.MaxLevelReached)
  }

  @Test
  fun fortitudeWisdomAndCourageSynergiesContinuouslyImproveCompatibleAffixes() {
    val fortItem = ChaosJewelryItem(
      id = "syn_fort",
      type = ChaosJewelryType.NECKLACES,
      name = "Fortitude Pendant",
      rarity = ChaosJewelryRarity.EPIC,
      emeraldAlignment = ChaosEmeraldColor.GREEN,
      chaosMoveId = "cm_aegis_prism",
      level = 15,
      affix1 = ChaosJewelryAffixInstance(1, "affix_fort_vital_shell", unlockLevel = 2),
      affix2 = ChaosJewelryAffixInstance(2, "affix_fort_swift_recovery", unlockLevel = 10),
      acquisitionSource = "Test",
    )
    val wisItem = ChaosJewelryItem(
      id = "syn_wis",
      type = ChaosJewelryType.EARRINGS,
      name = "Wisdom Earrings",
      rarity = ChaosJewelryRarity.EPIC,
      emeraldAlignment = ChaosEmeraldColor.CYAN,
      chaosMoveId = "cm_prism_pinpoint",
      level = 15,
      affix1 = ChaosJewelryAffixInstance(1, "affix_wis_arcane_conduit", unlockLevel = 2),
      affix2 = ChaosJewelryAffixInstance(2, "affix_wis_counter_mastery", unlockLevel = 10),
      acquisitionSource = "Test",
    )
    val courItem = ChaosJewelryItem(
      id = "syn_cour",
      type = ChaosJewelryType.RINGS,
      name = "Courage Ring",
      rarity = ChaosJewelryRarity.EPIC,
      emeraldAlignment = ChaosEmeraldColor.RED,
      chaosMoveId = "cm_chaos_flare",
      level = 15,
      affix1 = ChaosJewelryAffixInstance(1, "affix_crg_striker_edge", unlockLevel = 2),
      affix2 = ChaosJewelryAffixInstance(2, "affix_crg_keen_spark", unlockLevel = 10),
      acquisitionSource = "Test",
    )

    val lowStats = AttributeSnapshot(hp = 300, atk = 50, special = 50, def = 40, counter = 40, wisdom = 15, courage = 15, fortitude = 15)
    val midStats = lowStats.copy(wisdom = 60, courage = 60, fortitude = 60)
    val highStats = lowStats.copy(wisdom = 140, courage = 140, fortitude = 140)

    // Fortitude synergy continuously increases HP & revival speed
    val fLow = ChaosJewelryEngine.evaluateBonuses(fortItem, lowStats)
    val fMid = ChaosJewelryEngine.evaluateBonuses(fortItem, midStats)
    val fHigh = ChaosJewelryEngine.evaluateBonuses(fortItem, highStats)
    assertTrue(fMid.affix1.effectiveValue > fLow.affix1.effectiveValue)
    assertTrue(fHigh.affix1.effectiveValue > fMid.affix1.effectiveValue)
    assertTrue(fHigh.postBattleRevivalSpeedPercent > fLow.postBattleRevivalSpeedPercent)
    assertTrue(
      ChaosJewelryEngine.applyPostBattleRevivalSpeedBonus(60, fHigh) <
        ChaosJewelryEngine.applyPostBattleRevivalSpeedBonus(60, fLow),
    )

    // Wisdom synergy continuously increases Special & Counter
    val wLow = ChaosJewelryEngine.evaluateBonuses(wisItem, lowStats)
    val wMid = ChaosJewelryEngine.evaluateBonuses(wisItem, midStats)
    val wHigh = ChaosJewelryEngine.evaluateBonuses(wisItem, highStats)
    assertTrue(wMid.affix1.effectiveValue > wLow.affix1.effectiveValue)
    assertTrue(wHigh.affix1.effectiveValue > wMid.affix1.effectiveValue)
    assertTrue(wHigh.affix2.effectiveValue > wLow.affix2.effectiveValue)

    // Courage synergy continuously increases ATK & Crit Rate
    val cLow = ChaosJewelryEngine.evaluateBonuses(courItem, lowStats)
    val cMid = ChaosJewelryEngine.evaluateBonuses(courItem, midStats)
    val cHigh = ChaosJewelryEngine.evaluateBonuses(courItem, highStats)
    assertTrue(cMid.affix1.effectiveValue > cLow.affix1.effectiveValue)
    assertTrue(cHigh.affix1.effectiveValue > cMid.affix1.effectiveValue)
    assertTrue(cHigh.critRateBonusPercent > cLow.critRateBonusPercent)
  }

  @Test
  fun synergyMultiplierAndPerAffixCapsBoundHighStatsWithZeroFeedbackLoop() {
    val item = ChaosJewelryItem(
      id = "cap_check_01",
      type = ChaosJewelryType.RINGS,
      name = "Ancient Apex Signet",
      rarity = ChaosJewelryRarity.ANCIENT,
      emeraldAlignment = ChaosEmeraldColor.RED,
      chaosMoveId = "cm_ancient_supernova_ring",
      level = 20,
      affix1 = ChaosJewelryAffixInstance(1, "affix_ancient_sovereign_might", unlockLevel = 2),
      affix2 = ChaosJewelryAffixInstance(2, "affix_crg_striker_edge", unlockLevel = 10),
      acquisitionSource = "Test",
    )

    val minStats = AttributeSnapshot(hp = 200, atk = 20, special = 20, def = 20, counter = 20, wisdom = 0, courage = 0, fortitude = 0)
    val extremeStats = minStats.copy(wisdom = 50_000, courage = 50_000, fortitude = 50_000)

    val minEval = ChaosJewelryEngine.evaluateBonuses(item, minStats)
    val extremeEval = ChaosJewelryEngine.evaluateBonuses(item, extremeStats)

    // Minimum stat produces 1.0x synergy multiplier
    assertEquals(1.0f, minEval.affix1.synergyMultiplier, 0.0001f)
    // Extreme stat clamps cleanly to MAX_STAT_SYNERGY_MULTIPLIER and affix maxEffectiveCap
    assertEquals(ChaosJewelryEngine.MAX_STAT_SYNERGY_MULTIPLIER, extremeEval.affix1.synergyMultiplier, 0.0001f)
    assertTrue(extremeEval.affix1.effectiveValue <= extremeEval.affix1.definition.maxEffectiveCap + 0.0001f)
    assertTrue(extremeEval.affix2.effectiveValue <= extremeEval.affix2.definition.maxEffectiveCap + 0.0001f)
    assertTrue(extremeEval.affix1.isCapped)

    // Zero stat feedback loop: defining attributes remain strictly untouched after applying jewelry
    val applied = ChaosJewelryEngine.applyJewelryAttributes(extremeStats, item)
    assertEquals(extremeStats.fortitude, applied.fortitude)
    assertEquals(extremeStats.wisdom, applied.wisdom)
    assertEquals(extremeStats.courage, applied.courage)
    // Idempotent re-evaluation produces identical bonuses
    val reEvaluated = ChaosJewelryEngine.evaluateBonuses(item, applied)
    assertEquals(extremeEval.attributeBonuses, reEvaluated.attributeBonuses)
  }

  @Test
  fun levelUpRejectsInsufficientCurrencyAndDuplicateTransactionTokens() {
    val item = ChaosJewelryGenerator.generateItem(
      rarity = ChaosJewelryRarity.EPIC,
      acquisitionSource = "Currency Test",
      itemId = "currency_check_01",
      random = Random(123),
    )
    val brokeRings = EconomyWallet(goldRings = 0, chaosShards = 99)
    assertTrue(
      ChaosJewelryEngine.levelUpItem(item, brokeRings) is ChaosJewelryLevelUpResult.InsufficientRings,
    )

    val brokeShards = EconomyWallet(goldRings = 9999, chaosShards = 0)
    assertTrue(
      ChaosJewelryEngine.levelUpItem(item, brokeShards) is ChaosJewelryLevelUpResult.InsufficientShards,
    )

    val richWallet = EconomyWallet(goldRings = 9999, chaosShards = 99)
    val dupResult = ChaosJewelryEngine.levelUpItem(
      item = item,
      wallet = richWallet,
      transactionToken = "tok_1",
      processedTokens = setOf("tok_1"),
    )
    assertTrue(dupResult is ChaosJewelryLevelUpResult.DuplicateTransaction)
  }

  // ---------------------------------------------------------------------------
  // 4. CHAOS MOVE & ENEMY AI TESTS
  // ---------------------------------------------------------------------------

  @Test
  fun chaosMoveAvailableOnlyWhileEquippedConsumesOneNormalTurnAndPreservesThreeNativeMoves() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val config = vm.uiState.value.progressionConfigFor("hero_slot_01")!!
    val progState = CharacterProgressionEngine.createInitialState(config, startingLevel = 15)
    val baseAttrs = CharacterProgressionEngine.computeAttributes(config, progState.level)

    val jewelry = ChaosJewelryItem(
      id = "combat_ring_01",
      type = ChaosJewelryType.RINGS,
      name = "Cobalt Surge Band",
      rarity = ChaosJewelryRarity.EPIC,
      emeraldAlignment = ChaosEmeraldColor.BLUE,
      chaosMoveId = "cm_void_fang_arc",
      level = 12,
      affix1 = ChaosJewelryAffixInstance(1, "affix_crg_striker_edge", unlockLevel = 3),
      affix2 = ChaosJewelryAffixInstance(2, "affix_wis_arcane_conduit", unlockLevel = 11),
      acquisitionSource = "Test",
    )

    // Without jewelry: 3 native moves only, Chaos Move unavailable
    val bareHero = HeroTurnCombatant(
      characterId = config.characterId,
      baseAttributes = baseAttrs,
      progressionConfig = config,
      progressionState = progState,
      equippedJewelry = null,
    )
    assertTrue(ChaosCombatTurnEngine.nativeSlotsPreserved(bareHero))
    assertEquals(3, ChaosCombatTurnEngine.availableActionsForHero(bareHero).size)
    assertTrue(
      ChaosCombatTurnEngine.executeHeroAction(bareHero, jewelry.chaosMoveId) is TurnExecutionResult.ActionUnavailable,
    )

    // With jewelry equipped: 3 native moves + 1 Chaos Move
    val equippedHero = bareHero.copy(equippedJewelry = jewelry)
    assertTrue(ChaosCombatTurnEngine.nativeSlotsPreserved(equippedHero))
    val actions = ChaosCombatTurnEngine.availableActionsForHero(equippedHero)
    assertEquals(4, actions.size)
    assertTrue(actions.any { it is CombatTurnAction.EquippedChaosMove && it.actionId == jewelry.chaosMoveId })

    // Using the Chaos Move succeeds and strictly consumes the hero's normal turn
    val exec = ChaosCombatTurnEngine.executeHeroAction(equippedHero, jewelry.chaosMoveId)
    assertTrue(exec is TurnExecutionResult.Executed)
    val executed = exec as TurnExecutionResult.Executed
    assertTrue(executed.turnConsumed)
    assertEquals(0, executed.updatedActor.actionsRemainingThisTurn)
    assertTrue(executed.primaryMagnitude > 0)

    // Attempting a second action in the same turn is rejected (zero free actions!)
    val nativeMoveId = config.moves.first().id
    val secondAttempt = ChaosCombatTurnEngine.executeHeroAction(executed.updatedActor, nativeMoveId)
    assertTrue(secondAttempt is TurnExecutionResult.TurnAlreadyConsumed)

    // Next turn restores turn action; unequipping immediately revokes the Chaos Move
    val nextTurnUnequipped = executed.updatedActor.resetForNewTurn().copy(equippedJewelry = null)
    assertEquals(1, nextTurnUnequipped.actionsRemainingThisTurn)
    assertEquals(3, ChaosCombatTurnEngine.availableActionsForHero(nextTurnUnequipped).size)
    assertTrue(
      ChaosCombatTurnEngine.executeHeroAction(nextTurnUnequipped, jewelry.chaosMoveId) is TurnExecutionResult.ActionUnavailable,
    )
  }

  @Test
  fun enemyEquippedWithChaosJewelryReceivesBonusesAndAiExecutesChaosMoveConsumingNormalTurn() {
    val enemyJewelry = ChaosJewelryItem(
      id = "enemy_boss_circlet",
      type = ChaosJewelryType.CIRCLETS,
      name = "Enemy Amethyst Diadem",
      rarity = ChaosJewelryRarity.LEGENDARY,
      emeraldAlignment = ChaosEmeraldColor.PURPLE,
      chaosMoveId = "cm_stasis_crown",
      level = 16,
      affix1 = ChaosJewelryAffixInstance(1, "affix_wis_arcane_conduit", unlockLevel = 3),
      affix2 = ChaosJewelryAffixInstance(2, "affix_wis_special_ward", unlockLevel = 11),
      acquisitionSource = "Enemy Loadout",
      isEnemyOnly = true,
    )

    // EnemyArchetypeDefinition supports optional equippedJewelry without breaking existing archetypes
    val archetypeWithJewelry = EnemyArchetypeDefinition(
      id = "test_enemy_egg_commander",
      displayLabel = "Egg Commander",
      domain = EnemyDomain.GROUND,
      maxHp = 480,
      equippedJewelry = enemyJewelry,
    )
    assertEquals(enemyJewelry.id, archetypeWithJewelry.equippedJewelry?.id)

    val enemyBaseStats = AttributeSnapshot(
      hp = 480, atk = 62, special = 92, def = 58, counter = 50,
      wisdom = 88, courage = 52, fortitude = 74,
    )
    val enemy = EnemyTurnCombatant(
      enemyId = "enemy_egg_commander",
      displayName = "Egg Commander",
      baseAttributes = enemyBaseStats,
      nativeMoves = listOf(
        CombatTurnAction.NativeEnemyMove(moveId = "enemy_laser", displayName = "Plasma Shot", basePower = 26f, pointCost = 0),
      ),
      pointReserve = PointReserveState(currentPoints = 6, maxCapacity = 10, recoveryPerRound = 2),
      equippedJewelry = enemyJewelry,
      isBoss = true,
      explicitRewardDropItemId = null,
    )

    // Enemy receives passive affix bonuses and stat synergies from the SAME domain engine
    assertTrue(enemy.effectiveAttributes.special > enemyBaseStats.special)
    assertTrue((enemy.resolvedJewelryBonuses?.specialResistancePercent ?: 0f) > 0f)
    assertEquals(enemyJewelry.chaosMoveId, enemy.activeChaosMove?.id)

    // Enemy AI selects the equipped Chaos Move when affordable and tactically superior
    val chosenAction = ChaosCombatTurnEngine.selectEnemyAiAction(enemy, alivePlayerCount = 3)
    assertTrue("Expected enemy AI to choose equipped Chaos Move", chosenAction is CombatTurnAction.EquippedChaosMove)
    assertEquals(enemyJewelry.chaosMoveId, chosenAction.actionId)

    // Executing the AI's Chaos Move strictly consumes its normal turn
    val result = ChaosCombatTurnEngine.executeEnemyAction(enemy, chosenAction.actionId)
    assertTrue(result is TurnExecutionResult.Executed)
    val executed = result as TurnExecutionResult.Executed
    assertTrue(executed.turnConsumed)
    assertEquals(0, executed.updatedActor.actionsRemainingThisTurn)

    // Enemy cannot take a free follow-up action in the same turn
    val followUp = ChaosCombatTurnEngine.executeEnemyAction(executed.updatedActor, "enemy_laser")
    assertTrue(followUp is TurnExecutionResult.TurnAlreadyConsumed)
  }

  @Test
  fun enemyEquippedJewelryNeverLeaksIntoPlayerInventory() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val enemyOnlyJewelry = ChaosJewelryGenerator.generateItem(
      rarity = ChaosJewelryRarity.ANCIENT,
      acquisitionSource = "Enemy Loadout",
      itemId = "enemy_only_item_01",
      isEnemyOnly = true,
      random = Random(314),
    )

    val enemy = EnemyTurnCombatant(
      enemyId = "enemy_sentinel",
      displayName = "Ruins Sentinel",
      baseAttributes = AttributeSnapshot(350, 50, 50, 50, 40, 40, 40, 40),
      nativeMoves = listOf(CombatTurnAction.NativeEnemyMove("strike", "Strike", 24f)),
      pointReserve = PointReserveState(5, 8, 2),
      equippedJewelry = enemyOnlyJewelry,
      explicitRewardDropItemId = null,
    )

    // Loot resolver returns null when no explicit drop is configured, and rejects isEnemyOnly even if referenced
    assertNull(ChaosCombatTurnEngine.resolveDefeatJewelryDropId(enemy))
    assertNull(ChaosCombatTurnEngine.resolveDefeatJewelryDropId(enemy.copy(explicitRewardDropItemId = enemyOnlyJewelry.id)))

    // Player inventory acquisition strictly rejects enemy-only items
    assertFalse(vm.acquireChaosJewelry(enemyOnlyJewelry))
    assertNull(vm.uiState.value.jewelryById(enemyOnlyJewelry.id))
  }

  // ---------------------------------------------------------------------------
  // 5. OLD KINGDOM FIRST-CLEAR REWARD TESTS
  // ---------------------------------------------------------------------------

  @Test
  fun oldKingdomFirstClearGeneratesRandomizedAncientJewelryAcrossAllFiveTypes() {
    val observedTypes = mutableSetOf<ChaosJewelryType>()
    val observedAlignments = mutableSetOf<ChaosEmeraldColor>()
    val observedMoveIds = mutableSetOf<String>()

    for (trial in 1..60) {
      val result = OldKingdomRewardEngine.claimFinalTempleFirstClearReward(
        currentRewardState = OldKingdomTempleRewardState(),
        currentJewelryInventory = emptyList(),
        nowEpochMillis = 1_700_000_000_000L + trial,
        transactionId = "tx_trial_$trial",
        random = Random(trial * 97 + 13),
      )
      assertTrue(result is OldKingdomFirstClearRewardResult.NewlyGranted)
      val granted = (result as OldKingdomFirstClearRewardResult.NewlyGranted).rewardItem

      assertEquals(ChaosJewelryRarity.ANCIENT, granted.rarity)
      assertFalse(granted.isEnemyOnly)
      assertTrue("Ancient reward failed validation: ${ChaosJewelryGenerator.validateItem(granted)}", ChaosJewelryGenerator.validateItem(granted).isEmpty())

      observedTypes.add(granted.type)
      observedAlignments.add(granted.emeraldAlignment)
      observedMoveIds.add(granted.chaosMoveId)
    }

    // Must be capable of rolling ALL five jewelry types — never a fixed bracelet!
    assertEquals(ChaosJewelryType.entries.toSet(), observedTypes)
    assertTrue("Expected multiple randomized Emerald alignments", observedAlignments.size >= 4)
    assertTrue("Expected multiple randomized Chaos Moves", observedMoveIds.size >= 5)
  }

  @Test
  fun oldKingdomFirstClearRewardIsStrictlyIdempotentAcrossReopenReloadReplayAndDuplicateCallbacks() {
    val persistence = InMemoryJewelryPersistence()
    val vm = MobiusViewModel(persistence = persistence)

    // First completion awards ONE Ancient Chaos Jewelry item
    val firstOutcome = vm.completeOldKingdomFinalTemplePuzzle(
      nowEpochMillis = 1_700_000_100_000L,
      transactionId = "tx_first",
      random = Random(2026),
    )
    assertTrue(firstOutcome is OldKingdomFirstClearRewardResult.NewlyGranted)
    val awardedItem = (firstOutcome as OldKingdomFirstClearRewardResult.NewlyGranted).rewardItem
    assertEquals(ChaosJewelryRarity.ANCIENT, awardedItem.rarity)
    assertEquals(1, vm.uiState.value.chaosJewelryInventory.size)
    assertTrue(vm.uiState.value.oldKingdomRewardState.isFirstClearClaimed)

    // Reopening reward lookup returns the EXACT same item without rerolling
    val reopenedItem = OldKingdomRewardEngine.resolvePersistedFirstClearReward(
      vm.uiState.value.oldKingdomRewardState,
      vm.uiState.value.chaosJewelryInventory,
    )
    assertEquals(awardedItem, reopenedItem)

    // Duplicate callback / replaying the temple NEVER duplicates or rerolls
    val duplicateOutcome = vm.completeOldKingdomFinalTemplePuzzle(
      nowEpochMillis = 1_700_000_200_000L,
      transactionId = "tx_second",
      random = Random(9999),
    )
    assertTrue(duplicateOutcome is OldKingdomFirstClearRewardResult.AlreadyClaimed)
    assertEquals(awardedItem, (duplicateOutcome as OldKingdomFirstClearRewardResult.AlreadyClaimed).existingRewardItem)
    assertEquals(1, vm.uiState.value.chaosJewelryInventory.size)

    // Reloading save into a brand-new ViewModel preserves exact item and still blocks replay rerolls
    val reloadedVm = MobiusViewModel(persistence = persistence)
    assertEquals(1, reloadedVm.uiState.value.chaosJewelryInventory.size)
    assertEquals(awardedItem, reloadedVm.uiState.value.jewelryById(awardedItem.id))
    assertTrue(reloadedVm.uiState.value.oldKingdomRewardState.isFirstClearClaimed)

    val postReloadReplay = reloadedVm.completeOldKingdomFinalTemplePuzzle(
      nowEpochMillis = 1_700_000_300_000L,
      transactionId = "tx_after_reload",
      random = Random(7777),
    )
    assertTrue(postReloadReplay is OldKingdomFirstClearRewardResult.AlreadyClaimed)
    assertEquals(awardedItem, (postReloadReplay as OldKingdomFirstClearRewardResult.AlreadyClaimed).existingRewardItem)
    assertEquals(1, reloadedVm.uiState.value.chaosJewelryInventory.size)
  }

  // ---------------------------------------------------------------------------
  // 6. PERSISTENCE & LEGACY V3 BACKWARD COMPATIBILITY TESTS
  // ---------------------------------------------------------------------------

  @Test
  fun legacyV3SaveWithoutChaosJewelryLoadsCleanlyWithoutResettingProgress() {
    // Capture a real v3 save payload, then strip the new Chaos Jewelry keys to simulate a pre-update save
    val seedVm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val greenEmeraldId = seedVm.uiState.value.heldEquipmentCatalog
      .first { it.emeraldColor == ChaosEmeraldColor.GREEN }.id
    seedVm.equipHeldItem("hero_slot_01", greenEmeraldId)
    seedVm.levelUpCharacterProgression("hero_slot_01", levels = 5)
    val expectedLevel = seedVm.uiState.value.progressionStateFor("hero_slot_01")!!.level
    val snapshot = seedVm.exportPersistentMobiusState().copy(
      goldRings = 4321,
      chaosShards = 55,
      completedLevelIds = setOf("z1_a1_frontier_coast"),
    )
    val legacyJsonObj = org.json.JSONObject(MobiusPersistenceCodec.encode(snapshot)).apply {
      remove("chaosJewelryInventory")
      remove("oldKingdomRewardState")
    }
    val legacyJson = legacyJsonObj.toString()

    val decoded = MobiusPersistenceCodec.decodeOrNull(legacyJson)
    assertNotNull(decoded)
    assertEquals(4321, decoded!!.goldRings)
    assertEquals(55, decoded.chaosShards)
    assertTrue(decoded.chaosJewelryInventory.isEmpty())
    assertFalse(decoded.oldKingdomRewardState.isFirstClearClaimed)

    // Booting ViewModel from legacy save preserves currencies, level, held Emerald, and unlocks
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence(legacyJson))
    val state = vm.uiState.value
    assertEquals(4321, state.wallet.goldRings)
    assertEquals(55, state.wallet.chaosShards)
    assertEquals(expectedLevel, state.progressionStateFor("hero_slot_01")?.level)
    assertEquals(greenEmeraldId, state.equippedItemByCharacter["hero_slot_01"])
    assertTrue("z1_a1_frontier_coast" in state.completedLevelIds)
  }

  @Test
  fun fullChaosJewelryAndOldKingdomStateRoundTripsThroughPersistence() {
    val persistence = InMemoryJewelryPersistence()
    val vm = MobiusViewModel(persistence = persistence)

    val granted = (vm.completeOldKingdomFinalTemplePuzzle(
      nowEpochMillis = 1_700_000_555_000L,
      transactionId = "tx_roundtrip",
      random = Random(8080),
    ) as OldKingdomFirstClearRewardResult.NewlyGranted).rewardItem

    vm.equipHeldItem("hero_slot_02", granted.id)
    vm.levelUpChaosJewelry(granted.id)

    val expectedJewelry = vm.uiState.value.jewelryById(granted.id)!!
    assertEquals(2, expectedJewelry.level)

    val reloadedVm = MobiusViewModel(persistence = persistence)
    val reloadedState = reloadedVm.uiState.value
    assertEquals(expectedJewelry, reloadedState.jewelryById(granted.id))
    assertEquals(granted.id, reloadedState.equippedItemByCharacter["hero_slot_02"])
    assertEquals(granted.chaosMoveId, reloadedState.activeChaosMoveFor("hero_slot_02")?.id)
    assertTrue(reloadedState.oldKingdomRewardState.isFirstClearClaimed)
    assertEquals(granted.id, reloadedState.oldKingdomRewardState.firstClearRewardItemId)
  }

  // ---------------------------------------------------------------------------
  // 7. COMPOSE UI INTEGRATION TEST
  // ---------------------------------------------------------------------------

  @Test
  fun progressionUiDisplaysChaosJewelryInspectorAffixesLevelUpAndMovesSlideChaosMoveWithZeroRerollControls() {
    val vm = MobiusViewModel(persistence = InMemoryJewelryPersistence())
    val jewelry = ChaosJewelryItem(
      id = "ui_test_circlet",
      type = ChaosJewelryType.CIRCLETS,
      name = "Old Kingdom Luminous Circlet",
      rarity = ChaosJewelryRarity.ANCIENT,
      emeraldAlignment = ChaosEmeraldColor.WHITE,
      chaosMoveId = "cm_ancient_chaos_decree",
      level = 1,
      affix1 = ChaosJewelryAffixInstance(1, "affix_wis_arcane_conduit", unlockLevel = 2),
      affix2 = ChaosJewelryAffixInstance(2, "affix_ancient_aegis_heart", unlockLevel = 12),
      acquisitionSource = OldKingdomRewardEngine.FINAL_TEMPLE_REWARD_SOURCE,
    )
    vm.acquireChaosJewelry(jewelry)
    vm.selectProgressionCharacter("hero_slot_01")

    composeRule.setContent {
      MobiusHeroesTheme {
        val state by vm.uiState.collectAsState()
        CharacterProgressionScreen(
          state = state,
          onSelectCharacter = vm::selectProgressionCharacter,
          onLevelUpCharacter = { id -> vm.levelUpCharacterWithEssence(id) },
          onUpgradeMove = vm::upgradeCharacterMove,
          onSelectPassive = vm::selectMovePassive,
          onToggleBattleLock = vm::setBattleState,
          onClose = {},
          onSelectEssenceColor = vm::selectProgressionEssenceColor,
          onEquipHeldItem = vm::equipHeldItem,
          onUnequipHeldItem = vm::unequipHeldItem,
          onLevelUpChaosJewelry = { id -> vm.levelUpChaosJewelry(id) },
        )
      }
    }

    // Verify zero reroll buttons exist anywhere in the UI
    assertEquals(0, composeRule.onAllNodesWithText("Reroll", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    // Equip Chaos Jewelry in the single held slot
    composeRule.onNodeWithTag("equip_jewelry_${jewelry.id}").performScrollTo().assertIsEnabled().performClick()
    composeRule.waitForIdle()

    // Active held slot displays Chaos Jewelry details & active Chaos Move
    composeRule.onNodeWithTag("equipped_chaos_jewelry_details").performScrollTo().assertIsDisplayed()

    // Inspector shows both affixes and allows leveling Lv.1 -> Lv.2 (unlocking Affix 1)
    composeRule.onNodeWithTag("chaos_jewelry_inspector_${jewelry.id}").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("chaos_jewelry_affix_${jewelry.id}_1").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("chaos_jewelry_affix_${jewelry.id}_2").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("level_up_jewelry_${jewelry.id}").performScrollTo().assertIsEnabled().performClick()
    composeRule.waitForIdle()
    assertEquals(2, vm.uiState.value.jewelryById(jewelry.id)?.level)

    // Switch to Moves slide: verify Equipment Chaos Move card is visible alongside native moves
    composeRule.onNodeWithTag("progression_tab_moves").performClick()
    composeRule.waitForIdle()
    assertNotNull(vm.uiState.value.activeChaosMoveFor("hero_slot_01"))

    // Unequip Chaos Jewelry: Chaos Move is immediately revoked
    composeRule.onNodeWithTag("progression_tab_overview").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("held_unequip_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertNull(vm.uiState.value.activeChaosMoveFor("hero_slot_01"))
  }
}
