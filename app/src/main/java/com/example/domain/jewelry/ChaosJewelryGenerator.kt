package com.example.domain.jewelry

import com.example.domain.model.ChaosEmeraldColor
import java.util.UUID
import kotlin.random.Random

/**
 * Separated affix-rolling engine so future authorized affix reroll mechanics can reuse
 * eligibility and slot generation cleanly without redesigning [ChaosJewelryItem].
 *
 * NOTE: Affix identities and unlock levels are strictly permanent in the current release —
 * no reroll action, currency, or UI control is exposed to players.
 */
object ChaosJewelryAffixRoller {

  /**
   * Rolls two distinct, compatibility-checked passive affixes and their randomized unlock levels:
   * - Slot 1 unlock level: [2..9] inclusive
   * - Slot 2 unlock level: [10..17] inclusive (always strictly after Slot 1)
   */
  fun rollInitialAffixPair(
    type: ChaosJewelryType,
    alignment: ChaosEmeraldColor,
    rarity: ChaosJewelryRarity,
    random: Random = Random.Default,
  ): Pair<ChaosJewelryAffixInstance, ChaosJewelryAffixInstance> {
    val slot1Pool = ChaosJewelryAffixRegistry.eligibleAffixesFor(
      type = type,
      alignment = alignment,
      rarity = rarity,
    )
    require(slot1Pool.size >= 2) {
      "Insufficient compatible affixes (${slot1Pool.size}) for type=$type, alignment=$alignment, rarity=$rarity."
    }

    // For Ancient items, prefer including at least one Ancient-exclusive affix when eligible
    val ancientCandidates = if (rarity.allowsUniqueAncientPool) {
      slot1Pool.filter { it.minRarity == ChaosJewelryRarity.ANCIENT }
    } else {
      emptyList()
    }
    val firstDef = if (ancientCandidates.isNotEmpty() && random.nextFloat() < 0.65f) {
      ancientCandidates[random.nextInt(ancientCandidates.size)]
    } else {
      slot1Pool[random.nextInt(slot1Pool.size)]
    }

    val slot2Pool = ChaosJewelryAffixRegistry.eligibleAffixesFor(
      type = type,
      alignment = alignment,
      rarity = rarity,
      excludeAffixIds = setOf(firstDef.id),
    )
    require(slot2Pool.isNotEmpty()) {
      "No distinct second affix available for type=$type, alignment=$alignment, rarity=$rarity."
    }
    val secondDef = slot2Pool[random.nextInt(slot2Pool.size)]

    val unlock1 = random.nextInt(
      from = ChaosJewelryAffixInstance.AFFIX_1_MIN_UNLOCK_LEVEL,
      until = ChaosJewelryAffixInstance.AFFIX_1_MAX_UNLOCK_LEVEL + 1,
    )
    val unlock2 = random.nextInt(
      from = ChaosJewelryAffixInstance.AFFIX_2_MIN_UNLOCK_LEVEL,
      until = ChaosJewelryAffixInstance.AFFIX_2_MAX_UNLOCK_LEVEL + 1,
    )

    return ChaosJewelryAffixInstance(slotIndex = 1, affixId = firstDef.id, unlockLevel = unlock1) to
      ChaosJewelryAffixInstance(slotIndex = 2, affixId = secondDef.id, unlockLevel = unlock2)
  }
}

/**
 * Architectural extension contract for a future authorized affix-replacement system.
 * Intentionally unexposed in UI/ViewModel until a future design approves affix rerolling.
 */
interface FutureAffixReplacementPolicy {
  fun canReplaceSlot(item: ChaosJewelryItem, slotIndex: Int): Boolean
  fun replaceSlot(item: ChaosJewelryItem, slotIndex: Int, random: Random): ChaosJewelryItem
}

/**
 * Deterministic, RNG-injectable generator for individual [ChaosJewelryItem] instances.
 * Two items of the same type and rarity are generated independently with unique persistent IDs.
 */
object ChaosJewelryGenerator {

  private val rarityPrefixes: Map<ChaosJewelryRarity, List<String>> = mapOf(
    ChaosJewelryRarity.UNCOMMON to listOf("Attuned", "Polished", "Resonant"),
    ChaosJewelryRarity.RARE to listOf("Radiant", "Tempered", "Harmonic"),
    ChaosJewelryRarity.EPIC to listOf("Astral", "Vanguard", "Arcane"),
    ChaosJewelryRarity.LEGENDARY to listOf("Mythic", "Celestial", "Sovereign"),
    ChaosJewelryRarity.ANCIENT to listOf("Old Kingdom", "Primordial", "Relic"),
  )

  private val alignmentEpithets: Map<ChaosEmeraldColor, String> = mapOf(
    ChaosEmeraldColor.GREEN to "Veridian",
    ChaosEmeraldColor.RED to "Crimson",
    ChaosEmeraldColor.BLUE to "Cobalt",
    ChaosEmeraldColor.YELLOW to "Solar",
    ChaosEmeraldColor.PURPLE to "Amethyst",
    ChaosEmeraldColor.CYAN to "Glacier",
    ChaosEmeraldColor.WHITE to "Luminous",
  )

  private val typeNouns: Map<ChaosJewelryType, List<String>> = mapOf(
    ChaosJewelryType.EARRINGS to listOf("Earrings", "Drops", "Studs"),
    ChaosJewelryType.RINGS to listOf("Signet", "Band", "Ring"),
    ChaosJewelryType.BRACELETS to listOf("Bracelet", "Bangle", "Cuff"),
    ChaosJewelryType.NECKLACES to listOf("Pendant", "Necklace", "Talisman"),
    ChaosJewelryType.CIRCLETS to listOf("Circlet", "Diadem", "Crown"),
  )

  /**
   * Generates a unique individual [ChaosJewelryItem] honoring all compatibility rules for
   * type, Emerald alignment, rarity, Chaos move, and two non-duplicate passive affixes.
   */
  fun generateItem(
    rarity: ChaosJewelryRarity,
    acquisitionSource: String,
    forcedType: ChaosJewelryType? = null,
    forcedAlignment: ChaosEmeraldColor? = null,
    forcedMoveId: String? = null,
    itemId: String? = null,
    initialLevel: Int = ChaosJewelryItem.MIN_LEVEL,
    createdEpochMillis: Long = System.currentTimeMillis(),
    isEnemyOnly: Boolean = false,
    random: Random = Random.Default,
  ): ChaosJewelryItem {
    val type = forcedType ?: ChaosJewelryType.entries[random.nextInt(ChaosJewelryType.entries.size)]
    val alignment = forcedAlignment ?: ChaosEmeraldColor.entries[random.nextInt(ChaosEmeraldColor.entries.size)]

    val eligibleMoves = ChaosMoveRegistry.eligibleMovesFor(type, alignment, rarity)
    require(eligibleMoves.isNotEmpty()) {
      "No eligible Chaos move for type=$type, alignment=$alignment, rarity=$rarity."
    }

    val chosenMove = if (forcedMoveId != null) {
      eligibleMoves.firstOrNull { it.id == forcedMoveId }
        ?: ChaosMoveRegistry.findById(forcedMoveId)
        ?: error("Unknown forced Chaos move ID: $forcedMoveId")
    } else {
      val preferredAncientMoves = if (rarity.allowsUniqueAncientPool) {
        eligibleMoves.filter { it.minRarity == ChaosJewelryRarity.ANCIENT }
      } else {
        emptyList()
      }
      val preferredRareSignatureMoves = if (rarity.isAtLeast(ChaosJewelryRarity.RARE)) {
        eligibleMoves.filter { it.isUniqueSignature && it.minRarity == ChaosJewelryRarity.RARE }
      } else {
        emptyList()
      }
      when {
        preferredAncientMoves.isNotEmpty() && random.nextFloat() < 0.70f ->
          preferredAncientMoves[random.nextInt(preferredAncientMoves.size)]
        preferredRareSignatureMoves.isNotEmpty() && random.nextFloat() < 0.45f ->
          preferredRareSignatureMoves[random.nextInt(preferredRareSignatureMoves.size)]
        else ->
          eligibleMoves[random.nextInt(eligibleMoves.size)]
      }
    }

    val (affix1, affix2) = ChaosJewelryAffixRoller.rollInitialAffixPair(
      type = type,
      alignment = alignment,
      rarity = rarity,
      random = random,
    )

    val generatedId = itemId ?: "jewelry_${type.shortLabel.lowercase()}_${rarity.shortLabel.lowercase()}_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val prefixes = rarityPrefixes[rarity].orEmpty().ifEmpty { listOf(rarity.displayName) }
    val prefix = prefixes[random.nextInt(prefixes.size)]
    val epithet = alignmentEpithets[alignment] ?: alignment.colorName
    val nouns = typeNouns[type].orEmpty().ifEmpty { listOf(type.displayName) }
    val noun = nouns[random.nextInt(nouns.size)]
    val generatedName = "$prefix $epithet $noun"

    return ChaosJewelryItem(
      id = generatedId,
      type = type,
      name = generatedName,
      rarity = rarity,
      emeraldAlignment = alignment,
      chaosMoveId = chosenMove.id,
      level = initialLevel.coerceIn(ChaosJewelryItem.MIN_LEVEL, ChaosJewelryItem.MAX_LEVEL),
      maxLevel = ChaosJewelryItem.MAX_LEVEL,
      affix1 = affix1,
      affix2 = affix2,
      acquisitionSource = acquisitionSource,
      createdEpochMillis = createdEpochMillis,
      isEnemyOnly = isEnemyOnly,
      rerollCount = 0,
    )
  }

  /**
   * Validates that an existing [ChaosJewelryItem] satisfies all structural, compatibility,
   * unlock-level, and rarity invariants.
   */
  fun validateItem(item: ChaosJewelryItem): List<String> {
    val issues = mutableListOf<String>()
    if (item.level !in ChaosJewelryItem.MIN_LEVEL..ChaosJewelryItem.MAX_LEVEL) {
      issues.add("Item level ${item.level} out of bounds 1..20.")
    }
    if (item.affix1.unlockLevel !in ChaosJewelryAffixInstance.AFFIX_1_MIN_UNLOCK_LEVEL..ChaosJewelryAffixInstance.AFFIX_1_MAX_UNLOCK_LEVEL) {
      issues.add("Affix 1 unlock level ${item.affix1.unlockLevel} out of bounds 2..9.")
    }
    if (item.affix2.unlockLevel !in ChaosJewelryAffixInstance.AFFIX_2_MIN_UNLOCK_LEVEL..ChaosJewelryAffixInstance.AFFIX_2_MAX_UNLOCK_LEVEL) {
      issues.add("Affix 2 unlock level ${item.affix2.unlockLevel} out of bounds 10..17.")
    }
    if (item.affix2.unlockLevel <= item.affix1.unlockLevel) {
      issues.add("Affix 2 must unlock strictly after Affix 1.")
    }
    if (item.affix1.affixId == item.affix2.affixId) {
      issues.add("Duplicate affix ID ${item.affix1.affixId} on item ${item.id}.")
    }

    val move = ChaosMoveRegistry.findById(item.chaosMoveId)
    if (move == null) {
      issues.add("Unknown Chaos move ${item.chaosMoveId}.")
    } else {
      if (item.type !in move.allowedTypes) {
        issues.add("Chaos move ${move.id} is incompatible with jewelry type ${item.type}.")
      }
      if (item.emeraldAlignment !in move.alignedColors) {
        issues.add("Chaos move ${move.id} is incompatible with alignment ${item.emeraldAlignment}.")
      }
      if (!item.rarity.isAtLeast(move.minRarity)) {
        issues.add("Chaos move ${move.id} requires minimum rarity ${move.minRarity}, item is ${item.rarity}.")
      }
    }

    listOf(item.affix1, item.affix2).forEach { affixInst ->
      val def = ChaosJewelryAffixRegistry.findById(affixInst.affixId)
      if (def == null) {
        issues.add("Unknown affix ID ${affixInst.affixId}.")
      } else if (!def.isCompatibleWith(item.type, item.emeraldAlignment, item.rarity)) {
        issues.add("Affix ${def.id} is incompatible with (${item.type}, ${item.emeraldAlignment}, ${item.rarity}).")
      }
    }
    return issues
  }
}
