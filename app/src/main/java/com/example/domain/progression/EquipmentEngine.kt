package com.example.domain.progression

import com.example.domain.jewelry.ChaosJewelryEngine
import com.example.domain.jewelry.ChaosJewelryItem
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterEmeraldInteractionRule
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.HeroCharacter
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.MoveDefinition
import com.example.domain.model.ResolvedMoveView

sealed interface EquipHeldItemResult {
  data class Equipped(
    val updatedEquippedByCharacter: Map<String, String>,
    val replacedItemId: String?,
    val item: HeldEquipmentItem,
    val activeInteraction: CharacterEmeraldInteractionRule?,
  ) : EquipHeldItemResult

  data class Rejected(val reason: String) : EquipHeldItemResult
}

sealed interface UnequipHeldItemResult {
  data class Unequipped(
    val updatedEquippedByCharacter: Map<String, String>,
    val removedItemId: String,
  ) : UnequipHeldItemResult

  data class NothingEquipped(val characterId: String) : UnequipHeldItemResult
}

/**
 * Pure Kotlin domain engine governing:
 * - Single held equipment slot per character
 * - Ownership & duplicate-instance enforcement
 * - Consumable rejection (Chaos Emerald Essence can never be equipped)
 * - Data-driven Emerald interaction resolution (e.g. Sonic+Green, Shadow+Red Chaos Control)
 */
object EquipmentEngine {

  /**
   * Computes how many copies of [itemId] are currently available to equip
   * (total owned copies minus copies currently equipped on OTHER characters).
   */
  fun availableCopiesForCharacter(
    itemId: String,
    targetCharacterId: String,
    heldItemInventory: Map<String, Int>,
    equippedByCharacter: Map<String, String>,
  ): Int {
    val owned = (heldItemInventory[itemId] ?: 0).coerceAtLeast(0)
    val usedElsewhere = equippedByCharacter.count { (charId, equippedId) ->
      charId != targetCharacterId && equippedId == itemId
    }
    return (owned - usedElsewhere).coerceAtLeast(0)
  }

  /**
   * Returns all characters currently holding [itemId] (excluding [excludeCharacterId] if supplied).
   */
  fun charactersHoldingItem(
    itemId: String,
    equippedByCharacter: Map<String, String>,
    excludeCharacterId: String? = null,
  ): List<String> = equippedByCharacter
    .filter { (charId, equippedId) -> equippedId == itemId && charId != excludeCharacterId }
    .keys
    .toList()

  /**
   * Equips [itemId] into [character]'s single held slot.
   * Rejects consumable essence IDs, unowned items, or single-instance items already held by another character.
   * If [character] already holds another item, that item returns untouched to the player's inventory.
   */
  fun equipItem(
    character: HeroCharacter,
    itemId: String,
    catalogById: Map<String, HeldEquipmentItem>,
    heldItemInventory: Map<String, Int>,
    equippedByCharacter: Map<String, String>,
  ): EquipHeldItemResult {
    if (ChaosEmeraldColor.fromEssenceId(itemId) != null) {
      return EquipHeldItemResult.Rejected("Chaos Emerald Essence is a consumable material and cannot be equipped.")
    }
    val item = catalogById[itemId]
      ?: return EquipHeldItemResult.Rejected("Unknown held equipment item: $itemId.")
    if (item.isConsumable) {
      return EquipHeldItemResult.Rejected("${item.name} is consumable and cannot be equipped.")
    }
    val allowedChars = item.eligibility.allowedCharacterIds
    if (allowedChars != null && character.id !in allowedChars) {
      return EquipHeldItemResult.Rejected("${character.displayName} is not eligible to equip ${item.name}.")
    }
    if (character.level < item.eligibility.minimumCharacterLevel) {
      return EquipHeldItemResult.Rejected("${character.displayName} needs Lv.${item.eligibility.minimumCharacterLevel} to equip ${item.name}.")
    }

    val owned = (heldItemInventory[itemId] ?: 0).coerceAtLeast(0)
    if (owned <= 0) {
      return EquipHeldItemResult.Rejected("${item.name} is not owned in inventory.")
    }

    val currentlyEquippedByChar = equippedByCharacter[character.id]
    if (currentlyEquippedByChar == itemId) {
      return EquipHeldItemResult.Equipped(
        updatedEquippedByCharacter = equippedByCharacter,
        replacedItemId = null,
        item = item,
        activeInteraction = item.interactionFor(character.id),
      )
    }

    val availableCopies = availableCopiesForCharacter(
      itemId = itemId,
      targetCharacterId = character.id,
      heldItemInventory = heldItemInventory,
      equippedByCharacter = equippedByCharacter,
    )
    if (availableCopies <= 0) {
      val holderIds = charactersHoldingItem(itemId, equippedByCharacter, excludeCharacterId = character.id)
      return EquipHeldItemResult.Rejected(
        "${item.name} is already equipped by ${holderIds.joinToString()} — unequip it first.",
      )
    }

    val nextEquipped = equippedByCharacter.toMutableMap()
    nextEquipped[character.id] = itemId
    return EquipHeldItemResult.Equipped(
      updatedEquippedByCharacter = nextEquipped,
      replacedItemId = currentlyEquippedByChar,
      item = item,
      activeInteraction = item.interactionFor(character.id),
    )
  }

  fun unequipItem(
    characterId: String,
    equippedByCharacter: Map<String, String>,
  ): UnequipHeldItemResult {
    val existing = equippedByCharacter[characterId]
      ?: return UnequipHeldItemResult.NothingEquipped(characterId)
    val nextEquipped = equippedByCharacter.toMutableMap()
    nextEquipped.remove(characterId)
    return UnequipHeldItemResult.Unequipped(
      updatedEquippedByCharacter = nextEquipped,
      removedItemId = existing,
    )
  }

  /**
   * Resolves a character's total power bonus from their equipped held item (Physical Emerald,
   * Relic/Charm, or Chaos Jewelry) plus any active interaction rule.
   */
  fun computeHeldPowerBonus(
    characterId: String,
    equippedItem: HeldEquipmentItem?,
    baseAttributes: AttributeSnapshot? = null,
    equippedJewelry: ChaosJewelryItem? = null,
  ): Int {
    if (equippedJewelry != null && baseAttributes != null) {
      return ChaosJewelryEngine.evaluateBonuses(equippedJewelry, baseAttributes).powerRating
    }
    if (equippedItem == null) return 0
    val interactionBonus = equippedItem.interactionFor(characterId)?.flatPowerBonus ?: 0
    return equippedItem.powerBonus + interactionBonus
  }

  /**
   * Combines base character attributes with any held item, character interaction,
   * or unlocked Chaos Jewelry passive affix bonuses (using pre-jewelry base stats to prevent loops).
   */
  fun applyHeldAttributeBonuses(
    base: AttributeSnapshot,
    characterId: String,
    equippedItem: HeldEquipmentItem?,
    equippedJewelry: ChaosJewelryItem? = null,
  ): AttributeSnapshot {
    if (equippedJewelry != null) {
      return ChaosJewelryEngine.applyJewelryAttributes(base, equippedJewelry)
    }
    if (equippedItem == null) return base
    val itemBonus = equippedItem.attributeBonuses
    val ruleBonus = equippedItem.interactionFor(characterId)?.attributeBonuses
      ?: AttributeSnapshot(0, 0, 0, 0, 0, 0, 0, 0)
    return AttributeSnapshot(
      hp = base.hp + itemBonus.hp + ruleBonus.hp,
      atk = base.atk + itemBonus.atk + ruleBonus.atk,
      special = base.special + itemBonus.special + ruleBonus.special,
      def = base.def + itemBonus.def + ruleBonus.def,
      counter = base.counter + itemBonus.counter + ruleBonus.counter,
      wisdom = base.wisdom + itemBonus.wisdom + ruleBonus.wisdom,
      courage = base.courage + itemBonus.courage + ruleBonus.courage,
      fortitude = base.fortitude + itemBonus.fortitude + ruleBonus.fortitude,
    )
  }

  /**
   * Resolves visible aura specification for a character based purely on their equipped item.
   */
  fun resolveEffectiveAura(
    characterId: String,
    equippedItem: HeldEquipmentItem?,
  ): EmeraldAuraSpec? = equippedItem?.effectiveAuraFor(characterId)

  /**
   * Resolves move display & potency overrides from the character's equipped item.
   * When the item is unequipped or swapped, all moves cleanly revert to base definitions.
   */
  fun resolveMoves(
    characterId: String,
    baseMoves: List<MoveDefinition>,
    equippedItem: HeldEquipmentItem?,
  ): List<ResolvedMoveView> {
    val activeRule = equippedItem?.interactionFor(characterId)
    val moveOverride = activeRule?.moveOverride
    return baseMoves.map { move ->
      if (moveOverride != null && moveOverride.targetMoveId == move.id) {
        ResolvedMoveView(
          baseMove = move,
          displayName = moveOverride.enhancedMoveName,
          displayDescription = moveOverride.enhancedDescription,
          powerBonusPercent = moveOverride.powerBonusPercent,
          activeInteractionSummary = activeRule.summaryTitle,
          isEnhanced = true,
          enhancedPresentationTag = moveOverride.presentationTag,
        )
      } else {
        ResolvedMoveView(
          baseMove = move,
          displayName = move.name,
          displayDescription = move.description,
          powerBonusPercent = 0,
          activeInteractionSummary = null,
          isEnhanced = false,
          enhancedPresentationTag = null,
        )
      }
    }
  }
}
