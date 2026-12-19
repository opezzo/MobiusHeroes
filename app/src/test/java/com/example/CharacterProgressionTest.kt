package com.example

import com.example.data.placeholder.PlaceholderProgressionCatalog
import com.example.domain.model.AttributeRelationships
import com.example.domain.model.CharacterAttribute
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.MoveDefinition
import com.example.domain.model.MoveSlot
import com.example.domain.model.ShopItemCategory
import com.example.domain.progression.CharacterProgressionEngine
import com.example.domain.progression.MotivationResult
import com.example.domain.progression.PassiveSwitchResult
import com.example.ui.state.MobiusViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterProgressionTest {

  @Test
  fun `1 and 2 - character levels from 1 to 100 and attributes grow while preserving identity`() {
    val vm = MobiusViewModel()
    val runnerCfg = vm.uiState.value.progressionConfigFor("hero_slot_01")!!
    val brawlerCfg = vm.uiState.value.progressionConfigFor("hero_slot_03")!!
    val aviatorCfg = vm.uiState.value.progressionConfigFor("hero_slot_02")!!

    val rLv1 = CharacterProgressionEngine.computeAttributes(runnerCfg, 1)
    val rLv100 = CharacterProgressionEngine.computeAttributes(runnerCfg, 100)
    assertTrue(rLv100.hp > rLv1.hp)
    assertTrue(rLv100.atk > rLv1.atk)
    assertTrue(rLv100.special > rLv1.special)
    assertTrue(rLv100.def > rLv1.def)
    assertTrue(rLv100.counter > rLv1.counter)
    assertTrue(rLv100.wisdom > rLv1.wisdom)
    assertTrue(rLv100.courage > rLv1.courage)
    assertTrue(rLv100.fortitude > rLv1.fortitude)

    // Clamping prevents going below 1 or above 100
    assertEquals(rLv100, CharacterProgressionEngine.computeAttributes(runnerCfg, 150))
    assertEquals(rLv1, CharacterProgressionEngine.computeAttributes(runnerCfg, 0))

    // Distinct character identities preserved at Lv 100
    val bLv100 = CharacterProgressionEngine.computeAttributes(brawlerCfg, 100)
    val aLv100 = CharacterProgressionEngine.computeAttributes(aviatorCfg, 100)
    assertTrue("Brawler HP/Fortitude should exceed Runner", bLv100.hp > rLv100.hp && bLv100.fortitude > rLv100.fortitude)
    assertTrue("Aviator Wisdom should exceed Brawler", aLv100.wisdom > bLv100.wisdom)
  }

  @Test
  fun `3 - eight attributes exist with no Speed and exact defining relationships`() {
    val allAttrs = CharacterAttribute.entries
    assertEquals(8, allAttrs.size)
    assertTrue(allAttrs.none { it.name.equals("SPEED", ignoreCase = true) || it.displayName.equals("Speed", ignoreCase = true) })

    val fort = AttributeRelationships.forDefining(DefiningAttribute.FORTITUDE).map { it.targetLabel }
    assertTrue("HP" in fort)
    assertTrue(fort.any { it.contains("Post-battle revival", ignoreCase = true) })
    assertTrue(fort.any { it.contains("Motivation", ignoreCase = true) })

    val wis = AttributeRelationships.forDefining(DefiningAttribute.WISDOM).map { it.targetLabel }
    assertTrue("Special" in wis)
    assertTrue("Counter" in wis)

    val crg = AttributeRelationships.forDefining(DefiningAttribute.COURAGE).map { it.targetLabel }
    assertTrue("ATK" in crg)
    assertTrue("DEF" in crg)
  }

  @Test
  fun `4 - move upgrades are independent of each other and reaching Lv 100 does not max moves`() {
    val vm = MobiusViewModel()
    val heroId = "hero_slot_01"

    // Jump character all the way to Level 100
    vm.levelUpCharacterProgression(heroId, 200)
    val progAt100 = vm.uiState.value.progressionStateFor(heroId)!!
    assertEquals(CharacterProgressionConfig.MAX_CHARACTER_LEVEL, progAt100.level)
    assertEquals(100, vm.uiState.value.characterById(heroId)!!.level)
    assertEquals(1, progAt100.moveStates[MoveSlot.STANDARD_1]!!.upgradeLevel)
    assertEquals(1, progAt100.moveStates[MoveSlot.STANDARD_2]!!.upgradeLevel)
    assertEquals(1, progAt100.moveStates[MoveSlot.ULTIMATE]!!.upgradeLevel)

    // Upgrade Standard Move 1 only -> others remain at Lv 1
    vm.upgradeCharacterMove(heroId, MoveSlot.STANDARD_1)
    val afterUpgrade = vm.uiState.value.progressionStateFor(heroId)!!
    assertEquals(2, afterUpgrade.moveStates[MoveSlot.STANDARD_1]!!.upgradeLevel)
    assertEquals(1, afterUpgrade.moveStates[MoveSlot.STANDARD_2]!!.upgradeLevel)
    assertEquals(1, afterUpgrade.moveStates[MoveSlot.ULTIMATE]!!.upgradeLevel)
  }

  @Test
  fun `5, 6, 7 - every character has 3 moves with 5 unique passives each and independent selection`() {
    val vm = MobiusViewModel()
    val configs = vm.uiState.value.progressionConfigs
    assertTrue(configs.isNotEmpty())

    configs.values.forEach { cfg ->
      assertEquals(3, cfg.moves.size)
      val allCharPassiveIds = mutableSetOf<String>()
      cfg.moves.forEach { move ->
        assertEquals(MoveDefinition.PASSIVES_PER_MOVE, move.passives.size)
        assertEquals(5, move.passives.map { it.id }.toSet().size)
        allCharPassiveIds.addAll(move.passives.map { it.id })
      }
      assertEquals("Each character should have 15 distinct passive definitions", 15, allCharPassiveIds.size)
    }

    val heroId = "hero_slot_01"
    val cfg = configs[heroId]!!
    val m1P3 = cfg.moveForSlot(MoveSlot.STANDARD_1).passives[2].id
    val ultP5 = cfg.moveForSlot(MoveSlot.ULTIMATE).passives[4].id
    val m2Initial = vm.uiState.value.progressionStateFor(heroId)!!.moveStates[MoveSlot.STANDARD_2]!!.selectedPassiveId

    vm.selectMovePassive(heroId, MoveSlot.STANDARD_1, m1P3)
    vm.selectMovePassive(heroId, MoveSlot.ULTIMATE, ultP5)

    val updated = vm.uiState.value.progressionStateFor(heroId)!!
    assertEquals(m1P3, updated.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId)
    assertEquals(m2Initial, updated.moveStates[MoveSlot.STANDARD_2]!!.selectedPassiveId)
    assertEquals(ultP5, updated.moveStates[MoveSlot.ULTIMATE]!!.selectedPassiveId)
  }

  @Test
  fun `8 and 9 - passives switch freely outside battle and are blocked during battle`() {
    val vm = MobiusViewModel()
    val heroId = "hero_slot_02"
    val cfg = vm.uiState.value.progressionConfigFor(heroId)!!
    val p2 = cfg.moveForSlot(MoveSlot.STANDARD_1).passives[1].id
    val p4 = cfg.moveForSlot(MoveSlot.STANDARD_1).passives[3].id
    val walletBefore = vm.uiState.value.wallet
    val materialsBefore = vm.uiState.value.materialInventory

    // Outside battle: free, no material cost, no currency cost
    vm.selectMovePassive(heroId, MoveSlot.STANDARD_1, p2)
    assertEquals(p2, vm.uiState.value.progressionStateFor(heroId)!!.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId)
    assertEquals(walletBefore, vm.uiState.value.wallet)
    assertEquals(materialsBefore, vm.uiState.value.materialInventory)

    // In battle: switching blocked
    vm.setBattleState(true)
    vm.selectMovePassive(heroId, MoveSlot.STANDARD_1, p4)
    assertEquals(p2, vm.uiState.value.progressionStateFor(heroId)!!.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId)

    // Direct engine check returns BlockedInBattle
    val blocked = CharacterProgressionEngine.switchPassive(
      config = cfg,
      state = vm.uiState.value.progressionStateFor(heroId)!!,
      slot = MoveSlot.STANDARD_1,
      passiveId = p4,
      isInBattle = true,
    )
    assertTrue(blocked is PassiveSwitchResult.BlockedInBattle)

    // After battle ends: switching works again
    vm.setBattleState(false)
    vm.selectMovePassive(heroId, MoveSlot.STANDARD_1, p4)
    assertEquals(p4, vm.uiState.value.progressionStateFor(heroId)!!.moveStates[MoveSlot.STANDARD_1]!!.selectedPassiveId)
  }

  @Test
  fun `10 - single move supports multiple defining attributes across effects`() {
    val cfg = PlaceholderProgressionCatalog.getProgressionConfigs()["hero_slot_01"]!!
    val ult = cfg.moveForSlot(MoveSlot.ULTIMATE)
    val attrsUsed = ult.effects.mapNotNull { it.scalingAttribute }.toSet()
    assertTrue("Ultimate should use multiple defining attributes", attrsUsed.size >= 2)
    assertTrue(DefiningAttribute.COURAGE in attrsUsed)
    assertTrue(DefiningAttribute.WISDOM in attrsUsed)

    val lv10 = CharacterProgressionEngine.computeAttributes(cfg, 10)
    val basePhys = CharacterProgressionEngine.computeEffectMagnitude(ult.effects[0], lv10, 1)
    val upgradedPhys = CharacterProgressionEngine.computeEffectMagnitude(ult.effects[0], lv10, 3)
    assertTrue("Move upgrade must improve move effect magnitude", upgradedPhys > basePhys)

    // Support/healing move also improves via upgrade level (not restricted to damage)
    val aviatorCfg = PlaceholderProgressionCatalog.getProgressionConfigs()["hero_slot_02"]!!
    val healMove = aviatorCfg.moveForSlot(MoveSlot.STANDARD_1)
    val healLv1 = CharacterProgressionEngine.computeEffectMagnitude(healMove.effects[0], lv10, 1)
    val healLv3 = CharacterProgressionEngine.computeEffectMagnitude(healMove.effects[0], lv10, 3)
    assertTrue(healLv3 > healLv1)
  }

  @Test
  fun `11 - individual point reserves carry over, cap cleanly, and stay per-character`() {
    val cfg1 = PlaceholderProgressionCatalog.getProgressionConfigs()["hero_slot_01"]!!
    val cfg2 = PlaceholderProgressionCatalog.getProgressionConfigs()["hero_slot_02"]!!
    val st1 = CharacterProgressionEngine.createInitialState(cfg1, 1)
    val st2 = CharacterProgressionEngine.createInitialState(cfg2, 1)
    assertNotEquals(st1.pointReserve.maxCapacity, st2.pointReserve.maxCapacity)

    // Spending on hero 1 doesn't touch hero 2
    val afterSpend = CharacterProgressionEngine.spendPoints(st1.pointReserve, 5)!!
    assertEquals(st1.pointReserve.maxCapacity - 5, afterSpend.currentPoints)
    assertNull(CharacterProgressionEngine.spendPoints(afterSpend, 999))

    // Recovery carries over and caps at maxCapacity
    val rec1 = CharacterProgressionEngine.recoverPoints(afterSpend)
    assertEquals(afterSpend.currentPoints + afterSpend.recoveryPerRound, rec1.currentPoints)
    val capped = CharacterProgressionEngine.awardBonusPoints(rec1, 99)
    assertEquals(rec1.maxCapacity, capped.currentPoints)
  }

  @Test
  fun `12, 13, 14, 15 - accumulated Motivation, Fortitude requirement, 50 percent HP revival, once per battle`() {
    val runnerCfg = PlaceholderProgressionCatalog.getProgressionConfigs()["hero_slot_01"]!!
    val lowFortAttrs = CharacterProgressionEngine.computeAttributes(runnerCfg, 1)
    val highFortAttrs = CharacterProgressionEngine.computeAttributes(runnerCfg, 50)

    val reqLow = CharacterProgressionEngine.computeMotivationRequired(runnerCfg.revivalConfig, lowFortAttrs.fortitude)
    val reqHigh = CharacterProgressionEngine.computeMotivationRequired(runnerCfg.revivalConfig, highFortAttrs.fortitude)
    assertTrue("Higher Fortitude must increase Motivation requirement under current configurable rule", reqHigh > reqLow)

    val init = CharacterProgressionEngine.createInitialState(runnerCfg, 10)
    val maxHp = init.inBattleRevival.maxHp
    val fallen = CharacterProgressionEngine.markCharacterFallen(init.inBattleRevival, maxHp, lowFortAttrs.fortitude, runnerCfg.revivalConfig)
    assertTrue(fallen.isFallen)
    assertEquals(0, fallen.currentHp)

    // Partial motivation from ally A
    val firstStep = CharacterProgressionEngine.applyMotivation(fallen, "hero_slot_02", reqLow / 2)
    assertTrue(firstStep is MotivationResult.ProgressAdded)
    val partial = (firstStep as MotivationResult.ProgressAdded).updatedState
    assertTrue(partial.isFallen)
    assertEquals(reqLow / 2, partial.motivationContributions["hero_slot_02"])

    // Remaining motivation from ally B -> automatic revival at exact 50% HP
    val secondStep = CharacterProgressionEngine.applyMotivation(partial, "hero_slot_03", reqLow)
    assertTrue(secondStep is MotivationResult.Revived)
    val revived = secondStep as MotivationResult.Revived
    assertFalse(revived.updatedState.isFallen)
    assertTrue(revived.updatedState.hasRevivedInBattle)
    assertEquals(Math.round(maxHp * 0.5f), revived.revivedHp)

    // Second defeat in the same battle cannot be revived with Motivation again
    val fallenAgain = CharacterProgressionEngine.markCharacterFallen(revived.updatedState, maxHp, lowFortAttrs.fortitude, runnerCfg.revivalConfig)
    val rejected = CharacterProgressionEngine.applyMotivation(fallenAgain, "hero_slot_02", 999)
    assertTrue(rejected is MotivationResult.Rejected)
  }

  @Test
  fun `16 - post-battle revival timer is separate and influenced by Fortitude`() {
    val cfg = PlaceholderProgressionCatalog.getProgressionConfigs()["hero_slot_03"]!!
    val lowSec = CharacterProgressionEngine.computePostBattleReviveSeconds(cfg.revivalConfig, 10)
    val highSec = CharacterProgressionEngine.computePostBattleReviveSeconds(cfg.revivalConfig, 40)
    assertTrue("Higher Fortitude reduces post-battle revival duration", highSec < lowSec)

    val vm = MobiusViewModel()
    vm.setBattleState(true)
    vm.simulateCharacterFallen("hero_slot_03")
    vm.finishBattleForCharacter("hero_slot_03")
    val timerStart = vm.uiState.value.progressionStateFor("hero_slot_03")!!.postBattleRevival
    assertTrue(timerStart.isAwaitingRevival)
    assertFalse(timerStart.isAvailable)

    vm.advancePostBattleRevivalTimer("hero_slot_03", timerStart.totalDurationSeconds)
    val timerDone = vm.uiState.value.progressionStateFor("hero_slot_03")!!.postBattleRevival
    assertFalse(timerDone.isAwaitingRevival)
    assertTrue(timerDone.isAvailable)
  }

  @Test
  fun `17 and 18 - materials integrate with shop, mission, idle rewards with zero real-money progression`() {
    val vm = MobiusViewModel()
    val startCore = vm.uiState.value.materialInventory[PlaceholderProgressionCatalog.MAT_KINETIC_CORE] ?: 0
    val startPrism = vm.uiState.value.materialInventory[PlaceholderProgressionCatalog.MAT_CHAOS_PRISM] ?: 0

    // Shop material source
    vm.purchaseShopItem("shop_01") // +5 Kinetic Core
    assertEquals(startCore + 5, vm.uiState.value.materialInventory[PlaceholderProgressionCatalog.MAT_KINETIC_CORE])

    // Mission reward source
    vm.claimMissionReward("mission_rw_1_1") // +5 Kinetic Core, +2 Chaos Prism
    assertEquals(startCore + 10, vm.uiState.value.materialInventory[PlaceholderProgressionCatalog.MAT_KINETIC_CORE])
    assertEquals(startPrism + 2, vm.uiState.value.materialInventory[PlaceholderProgressionCatalog.MAT_CHAOS_PRISM])

    // Idle banner source
    vm.claimIdleBanner("hero_slot_01") // env_coast -> +2 Kinetic Core
    assertEquals(startCore + 12, vm.uiState.value.materialInventory[PlaceholderProgressionCatalog.MAT_KINETIC_CORE])

    // Verify zero paid items / microtransactions in Shop
    val listings = vm.uiState.value.shopListings
    assertTrue(listings.any { it.category == ShopItemCategory.LEVELING_MATERIAL && it.rewardMaterialId != null })
    assertTrue(listings.none { it.description.contains("real-money purchase", ignoreCase = true) && !it.description.contains("no ", ignoreCase = true) })

    // Verify save-compatible snapshot exports cleanly
    val snap = vm.exportProgressionSnapshot()
    assertNotNull(snap)
    assertEquals(vm.uiState.value.progressionStates.size, snap.characters.size)
    assertTrue("mission_rw_1_1" in snap.claimedMissionRewardIds)
  }
}
