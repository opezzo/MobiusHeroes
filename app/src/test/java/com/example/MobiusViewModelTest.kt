package com.example

import com.example.domain.model.ShowcaseMode
import com.example.ui.state.MobiusViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MobiusViewModelTest {

  @Test
  fun `combat deployment strictly keeps 3 unique slots`() {
    val vm = MobiusViewModel()
    val initial = vm.uiState.value.deployedCharacterIds
    assertEquals(3, initial.size)

    // Assign an already-deployed character from slot 1 into slot 0 -> should swap
    val slot0Before = initial[0]
    val slot1Before = initial[1]
    vm.assignCombatSlot(0, slot1Before)

    val after = vm.uiState.value.deployedCharacterIds
    assertEquals(3, after.size)
    assertEquals(3, after.toSet().size)
    assertEquals(slot1Before, after[0])
    assertEquals(slot0Before, after[1])
  }

  @Test
  fun `showcase, combat deployment, and profile favorite are completely independent`() {
    val vm = MobiusViewModel()
    val startShowcase = vm.uiState.value.customShowcaseCharacterIds
    val startFavorite = vm.uiState.value.profile.favoriteCharacterId

    // 1. Change combat slot 0 to hero_slot_05
    vm.assignCombatSlot(0, "hero_slot_05")
    assertEquals("hero_slot_05", vm.uiState.value.deployedCharacterIds[0])
    assertEquals(startShowcase, vm.uiState.value.customShowcaseCharacterIds)
    assertEquals(startFavorite, vm.uiState.value.profile.favoriteCharacterId)

    // 2. Change profile favorite to hero_slot_04
    val deploymentAfterSlotChange = vm.uiState.value.deployedCharacterIds
    vm.setProfileFavoriteCharacter("hero_slot_04")
    assertEquals("hero_slot_04", vm.uiState.value.profile.favoriteCharacterId)
    assertEquals(deploymentAfterSlotChange, vm.uiState.value.deployedCharacterIds)
    assertEquals(startShowcase, vm.uiState.value.customShowcaseCharacterIds)

    // 3. Change showcase to custom subset containing only hero_slot_01 & hero_slot_03
    vm.setShowcaseMode(ShowcaseMode.CUSTOM)
    vm.toggleShowcaseCharacter("hero_slot_02") // remove hero_slot_02
    assertEquals(deploymentAfterSlotChange, vm.uiState.value.deployedCharacterIds)
    assertEquals("hero_slot_04", vm.uiState.value.profile.favoriteCharacterId)
    assertFalse("hero_slot_02" in vm.uiState.value.customShowcaseCharacterIds)
  }

  @Test
  fun `discovering secret node preserves stable stage numbering`() {
    val vm = MobiusViewModel()
    vm.selectZone("zone_1")
    val beforeCodes = vm.uiState.value.selectedZone!!.explorationNodes
      .filter { !it.isHiddenSecret }
      .map { it.stableCode }

    vm.discoverSecretNodesInSelectedZone()

    val afterNodes = vm.uiState.value.selectedZone!!.explorationNodes
    val afterNonSecretCodes = afterNodes.filter { !it.isHiddenSecret }.map { it.stableCode }
    val secretNode = afterNodes.first { it.isHiddenSecret }

    assertEquals(beforeCodes, afterNonSecretCodes)
    assertTrue(secretNode.isDiscovered)
    assertEquals(1, vm.uiState.value.profile.secretsFound)
  }

  @Test
  fun `off-world sector stays locked and Little Planet is excluded`() {
    val vm = MobiusViewModel()
    assertTrue(vm.uiState.value.zones.none { it.label.contains("Little Planet", ignoreCase = true) })

    vm.selectZone("zone_orbital_locked")
    assertNull(vm.uiState.value.selectedZoneId)
  }

  @Test
  fun `standard combat preview supports at least 8 enemies simultaneously`() {
    val vm = MobiusViewModel()
    vm.openCombatPreview(isBossMode = false)
    val preview = vm.uiState.value.combatPreview!!
    assertTrue("Expected >= 8 enemy slots", preview.enemySlots.size >= 8)

    vm.toggleCombatPreviewMode()
    val bossPreview = vm.uiState.value.combatPreview!!
    assertTrue(bossPreview.isBossMode)
    assertTrue(bossPreview.enemySlots.any { it.isBossPart })
  }

  @Test
  fun `purchasing character unlock in shop appends idle banner without affecting core slots`() {
    val vm = MobiusViewModel()
    val bannersBefore = vm.uiState.value.idleBanners.size
    val deployedBefore = vm.uiState.value.deployedCharacterIds

    vm.purchaseShopItem("shop_03") // Unlock UNIT-06 (40 Chaos Shards, wallet starts with 65)

    assertTrue(vm.uiState.value.characterById("hero_slot_06")!!.isUnlocked)
    assertEquals(bannersBefore + 1, vm.uiState.value.idleBanners.size)
    assertEquals(25, vm.uiState.value.wallet.chaosShards)
    assertEquals(deployedBefore, vm.uiState.value.deployedCharacterIds)
  }

  @Test
  fun `friend assist slot remains separate from 3 permanent deployment slots`() {
    val vm = MobiusViewModel()
    val deployedBefore = vm.uiState.value.deployedCharacterIds

    vm.toggleFriendAssist("fr_02")
    assertEquals("fr_02", vm.uiState.value.selectedFriendAssistId)
    assertEquals(3, vm.uiState.value.deployedCharacterIds.size)
    assertEquals(deployedBefore, vm.uiState.value.deployedCharacterIds)
  }

  @Test
  fun `leveling character raises linked idle banner rate`() {
    val vm = MobiusViewModel()
    val charBefore = vm.uiState.value.characterById("hero_slot_01")!!
    val bannerBefore = vm.uiState.value.idleBanners.first { it.characterId == "hero_slot_01" }

    vm.levelUpCharacterFromBanner("hero_slot_01")

    val charAfter = vm.uiState.value.characterById("hero_slot_01")!!
    val bannerAfter = vm.uiState.value.idleBanners.first { it.characterId == "hero_slot_01" }
    assertEquals(charBefore.level + 1, charAfter.level)
    assertTrue(bannerAfter.ringsPerHourPlaceholder > bannerBefore.ringsPerHourPlaceholder)
  }
}
