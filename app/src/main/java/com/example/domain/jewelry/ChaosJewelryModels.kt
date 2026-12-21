package com.example.domain.jewelry

import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.EquipmentEligibility
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.MoveEffectScaling
import com.example.domain.model.MoveTargetCategory

/**
 * The five physical Chaos Jewelry types sharing the unified Chaos Jewelry equipment category
 * and occupying the existing single held-equipment slot.
 */
enum class ChaosJewelryType(
  val displayName: String,
  val shortLabel: String,
  val moveFocusSummary: String,
  val preferredMoveCategory: ChaosMoveCategory,
) {
  EARRINGS(
    displayName = "Earrings",
    shortLabel = "EAR",
    moveFocusSummary = "Precision & tactical techniques",
    preferredMoveCategory = ChaosMoveCategory.PRECISION_TACTICAL,
  ),
  RINGS(
    displayName = "Rings",
    shortLabel = "RNG",
    moveFocusSummary = "Offensive Chaos techniques",
    preferredMoveCategory = ChaosMoveCategory.OFFENSIVE_CHAOS,
  ),
  BRACELETS(
    displayName = "Bracelets",
    shortLabel = "BRC",
    moveFocusSummary = "Mobility & energy techniques",
    preferredMoveCategory = ChaosMoveCategory.MOBILITY_ENERGY,
  ),
  NECKLACES(
    displayName = "Necklaces",
    shortLabel = "NCK",
    moveFocusSummary = "Defensive & support techniques",
    preferredMoveCategory = ChaosMoveCategory.DEFENSIVE_SUPPORT,
  ),
  CIRCLETS(
    displayName = "Circlets",
    shortLabel = "CRC",
    moveFocusSummary = "Special power & control techniques",
    preferredMoveCategory = ChaosMoveCategory.SPECIAL_POWER_CONTROL,
  ),
}

/**
 * Five data-driven rarity tiers for Chaos Jewelry.
 * Rarity influences eligible affix pools, affix quality/numerical strength, and eligible Chaos moves,
 * without ever bypassing the 2-affix limit or Level 20 cap.
 */
enum class ChaosJewelryRarity(
  val tierRank: Int,
  val displayName: String,
  val shortLabel: String,
  val qualityMultiplier: Float,
  val basePowerRating: Int,
  val levelCostMultiplier: Float,
  val accentColorHex: Long,
  val allowsUniqueAncientPool: Boolean = false,
) {
  UNCOMMON(
    tierRank = 1,
    displayName = "Uncommon",
    shortLabel = "UNC",
    qualityMultiplier = 1.00f,
    basePowerRating = 10,
    levelCostMultiplier = 1.00f,
    accentColorHex = 0xFF2E9E5B,
  ),
  RARE(
    tierRank = 2,
    displayName = "Rare",
    shortLabel = "RAR",
    qualityMultiplier = 1.18f,
    basePowerRating = 14,
    levelCostMultiplier = 1.15f,
    accentColorHex = 0xFF0077FF,
  ),
  EPIC(
    tierRank = 3,
    displayName = "Epic",
    shortLabel = "EPC",
    qualityMultiplier = 1.38f,
    basePowerRating = 19,
    levelCostMultiplier = 1.35f,
    accentColorHex = 0xFF7B4DFF,
  ),
  LEGENDARY(
    tierRank = 4,
    displayName = "Legendary",
    shortLabel = "LGD",
    qualityMultiplier = 1.60f,
    basePowerRating = 25,
    levelCostMultiplier = 1.60f,
    accentColorHex = 0xFFE89B00,
  ),
  ANCIENT(
    tierRank = 5,
    displayName = "Ancient",
    shortLabel = "ANC",
    qualityMultiplier = 1.88f,
    basePowerRating = 32,
    levelCostMultiplier = 1.85f,
    accentColorHex = 0xFFD81B60,
    allowsUniqueAncientPool = true,
  );

  fun isAtLeast(minimum: ChaosJewelryRarity): Boolean = tierRank >= minimum.tierRank
}

/**
 * Functional move category influenced by jewelry type.
 */
enum class ChaosMoveCategory(
  val displayName: String,
  val shortLabel: String,
) {
  PRECISION_TACTICAL("Precision & Tactical", "TACTICAL"),
  OFFENSIVE_CHAOS("Offensive Chaos", "OFFENSE"),
  MOBILITY_ENERGY("Mobility & Energy", "ENERGY"),
  DEFENSIVE_SUPPORT("Defensive & Support", "SUPPORT"),
  SPECIAL_POWER_CONTROL("Special Power & Control", "CONTROL"),
}

/**
 * Structured, data-driven Chaos Move granted exclusively while its parent Chaos Jewelry is equipped.
 * Consumes the wearer's normal turn ([turnCost] == 1) and never grants a free action.
 */
data class ChaosMoveDefinition(
  val id: String,
  val name: String,
  val description: String,
  val category: ChaosMoveCategory,
  val allowedTypes: Set<ChaosJewelryType>,
  val alignedColors: Set<ChaosEmeraldColor>,
  val minRarity: ChaosJewelryRarity,
  val isUniqueSignature: Boolean = false,
  val targetCategory: MoveTargetCategory,
  val pointCost: Int,
  val effects: List<MoveEffectScaling>,
  val turnCost: Int = STANDARD_TURN_COST,
) {
  init {
    require(id.isNotBlank()) { "ChaosMoveDefinition id must not be blank." }
    require(name.isNotBlank()) { "ChaosMoveDefinition name must not be blank." }
    require(allowedTypes.isNotEmpty()) { "ChaosMoveDefinition $id must allow at least one jewelry type." }
    require(alignedColors.isNotEmpty()) { "ChaosMoveDefinition $id must specify at least one Emerald alignment." }
    require(pointCost >= 0) { "ChaosMoveDefinition $id pointCost must be >= 0." }
    require(effects.isNotEmpty()) { "ChaosMoveDefinition $id must define at least one effect." }
    require(turnCost == STANDARD_TURN_COST) {
      "Chaos move $id must consume exactly $STANDARD_TURN_COST normal turn (got $turnCost)."
    }
  }

  companion object {
    const val STANDARD_TURN_COST = 1
  }
}

/**
 * Categorized passive affix families for Chaos Jewelry.
 */
enum class ChaosJewelryAffixFamily(val displayName: String) {
  FORTITUDE("Fortitude"),
  WISDOM("Wisdom"),
  COURAGE("Courage"),
  COMBAT_OFFENSE("Offensive Combat"),
  COMBAT_DEFENSE("Defensive Combat"),
  TACTICAL_UTILITY("Tactical Utility"),
  ANCIENT_RESONANCE("Ancient Resonance"),
}

/**
 * Clearly defined mechanical effect kinds supported by Chaos Jewelry passive affixes.
 * None of these modify the three defining attributes directly, preventing stat feedback loops.
 */
enum class ChaosJewelryAffixEffectKind(
  val label: String,
  val isPercentage: Boolean,
) {
  FLAT_MAX_HP("Max HP", isPercentage = false),
  SURVIVAL_DAMAGE_REDUCTION_PCT("Damage Reduction", isPercentage = true),
  REVIVAL_MOTIVATION_DISCOUNT_PCT("Revival Motivation Efficiency", isPercentage = true),
  POST_BATTLE_REVIVAL_SPEED_PCT("Post-Battle Revival Speed", isPercentage = true),
  END_OF_TURN_RECOVERY_PCT("Turn Recovery", isPercentage = true),

  FLAT_SPECIAL("Special", isPercentage = false),
  FLAT_COUNTER("Counter", isPercentage = false),
  SPECIAL_RESISTANCE_PCT("Special Resistance", isPercentage = true),
  STATUS_RESISTANCE_PCT("Status Resistance", isPercentage = true),
  COUNTER_AMPLIFICATION_PCT("Counter Effectiveness", isPercentage = true),

  FLAT_ATK("ATK", isPercentage = false),
  FLAT_DEF("DEF", isPercentage = false),
  OFFENSIVE_DAMAGE_BONUS_PCT("Offensive Damage Bonus", isPercentage = true),
  CRIT_RATE_PCT("Critical Rate", isPercentage = true),
  CRIT_DAMAGE_PCT("Critical Damage", isPercentage = true),
  LOW_HP_RESOLVE_DAMAGE_PCT("Low-HP Resolve Damage", isPercentage = true),
}

/**
 * Registry definition of one passive affix with strict eligibility rules and deterministic scaling bounds.
 */
data class ChaosJewelryAffixDefinition(
  val id: String,
  val name: String,
  val description: String,
  val family: ChaosJewelryAffixFamily,
  val effectKind: ChaosJewelryAffixEffectKind,
  val synergyAttribute: DefiningAttribute,
  val allowedTypes: Set<ChaosJewelryType>,
  val allowedAlignments: Set<ChaosEmeraldColor>? = null, // null = compatible with all 7 alignments
  val minRarity: ChaosJewelryRarity = ChaosJewelryRarity.UNCOMMON,
  val baseValueAtLv1: Float,
  val perLevelGrowth: Float,
  val statSynergyRate: Float, // Fractional bonus per point of wearer's compatible DefiningAttribute
  val maxEffectiveCap: Float,
) {
  init {
    require(id.isNotBlank()) { "Affix id must not be blank." }
    require(allowedTypes.isNotEmpty()) { "Affix $id must specify allowedTypes." }
    require(baseValueAtLv1 > 0f) { "Affix $id baseValueAtLv1 must be > 0." }
    require(perLevelGrowth >= 0f) { "Affix $id perLevelGrowth must be >= 0." }
    require(statSynergyRate >= 0f) { "Affix $id statSynergyRate must be >= 0." }
    require(maxEffectiveCap >= baseValueAtLv1) { "Affix $id maxEffectiveCap must be >= baseValueAtLv1." }
  }

  fun isCompatibleWith(
    type: ChaosJewelryType,
    alignment: ChaosEmeraldColor,
    rarity: ChaosJewelryRarity,
  ): Boolean {
    if (type !in allowedTypes) return false
    if (allowedAlignments != null && alignment !in allowedAlignments) return false
    if (!rarity.isAtLeast(minRarity)) return false
    return true
  }
}

/**
 * Permanently generated passive affix slot persisted on an individual [ChaosJewelryItem].
 */
data class ChaosJewelryAffixInstance(
  val slotIndex: Int, // 1 or 2
  val affixId: String,
  val unlockLevel: Int,
) {
  init {
    require(slotIndex == 1 || slotIndex == 2) { "Affix slotIndex must be 1 or 2 (got $slotIndex)." }
    require(affixId.isNotBlank()) { "Affix affixId must not be blank." }
    if (slotIndex == 1) {
      require(unlockLevel in AFFIX_1_MIN_UNLOCK_LEVEL..AFFIX_1_MAX_UNLOCK_LEVEL) {
        "Affix Slot 1 unlockLevel must be in $AFFIX_1_MIN_UNLOCK_LEVEL..$AFFIX_1_MAX_UNLOCK_LEVEL (got $unlockLevel)."
      }
    } else {
      require(unlockLevel in AFFIX_2_MIN_UNLOCK_LEVEL..AFFIX_2_MAX_UNLOCK_LEVEL) {
        "Affix Slot 2 unlockLevel must be in $AFFIX_2_MIN_UNLOCK_LEVEL..$AFFIX_2_MAX_UNLOCK_LEVEL (got $unlockLevel)."
      }
    }
  }

  companion object {
    const val AFFIX_1_MIN_UNLOCK_LEVEL = 2
    const val AFFIX_1_MAX_UNLOCK_LEVEL = 9
    const val AFFIX_2_MIN_UNLOCK_LEVEL = 10
    const val AFFIX_2_MAX_UNLOCK_LEVEL = 17
  }
}

/**
 * Individual persistent Chaos Jewelry equipment instance.
 *
 * - Attuned to one of the seven canonical [ChaosEmeraldColor] energies (not an actual Chaos Emerald).
 * - Occupies the existing single held-equipment slot (`EquipmentCategory.CHAOS_JEWELRY`).
 * - Equippable by EVERY character (zero character-specific restrictions) and by enemies.
 * - Progresses independently from Level 1 to Level 20.
 * - Carries exactly two permanently generated passive affixes with individual unlock levels.
 * - Grants exactly one associated Chaos Move ONLY while equipped.
 */
data class ChaosJewelryItem(
  val id: String,
  val type: ChaosJewelryType,
  val name: String,
  val rarity: ChaosJewelryRarity,
  val emeraldAlignment: ChaosEmeraldColor,
  val chaosMoveId: String,
  val level: Int = MIN_LEVEL,
  val maxLevel: Int = MAX_LEVEL,
  val affix1: ChaosJewelryAffixInstance,
  val affix2: ChaosJewelryAffixInstance,
  val acquisitionSource: String,
  val createdEpochMillis: Long = 0L,
  val isEnemyOnly: Boolean = false,
  val rerollCount: Int = 0, // Reserved for future authorized reroll compatibility; unused in current UI
) {
  init {
    require(id.isNotBlank()) { "ChaosJewelryItem id must not be blank." }
    require(name.isNotBlank()) { "ChaosJewelryItem name must not be blank." }
    require(chaosMoveId.isNotBlank()) { "ChaosJewelryItem chaosMoveId must not be blank." }
    require(maxLevel == MAX_LEVEL) { "ChaosJewelryItem maxLevel must be $MAX_LEVEL (got $maxLevel)." }
    require(level in MIN_LEVEL..MAX_LEVEL) { "ChaosJewelryItem level must be in $MIN_LEVEL..$MAX_LEVEL (got $level)." }
    require(affix1.slotIndex == 1) { "affix1 must have slotIndex == 1." }
    require(affix2.slotIndex == 2) { "affix2 must have slotIndex == 2." }
    require(affix2.unlockLevel > affix1.unlockLevel) {
      "Affix Slot 2 (${affix2.unlockLevel}) must unlock strictly after Affix Slot 1 (${affix1.unlockLevel})."
    }
    require(affix1.affixId != affix2.affixId) {
      "ChaosJewelryItem $id cannot hold duplicate affixes (${affix1.affixId})."
    }
    require(rerollCount >= 0) { "rerollCount must be >= 0." }
  }

  val affixes: List<ChaosJewelryAffixInstance>
    get() = listOf(affix1, affix2)

  val isAtMaxLevel: Boolean
    get() = level >= maxLevel

  val isAffix1Unlocked: Boolean
    get() = level >= affix1.unlockLevel

  val isAffix2Unlocked: Boolean
    get() = level >= affix2.unlockLevel

  /**
   * Adapts this individual Chaos Jewelry instance into the unified [HeldEquipmentItem] model so it
   * occupies the exact same single held-equipment slot without introducing extra slots or character locks.
   */
  fun toHeldEquipmentItem(resolvedBonuses: ResolvedChaosJewelryBonuses? = null): HeldEquipmentItem {
    val moveName = ChaosMoveRegistry.findById(chaosMoveId)?.name ?: chaosMoveId
    val attrBonuses = resolvedBonuses?.attributeBonuses ?: AttributeSnapshot(0, 0, 0, 0, 0, 0, 0, 0)
    val computedPower = resolvedBonuses?.powerRating ?: (rarity.basePowerRating + (level - 1))
    return HeldEquipmentItem(
      id = id,
      name = name,
      description = "${rarity.displayName} ${emeraldAlignment.colorName}-attuned ${type.displayName} (Lv.$level/$maxLevel). Grants Chaos Move: $moveName while equipped.",
      category = EquipmentCategory.CHAOS_JEWELRY,
      emeraldColor = emeraldAlignment,
      isConsumable = false,
      powerBonus = computedPower,
      attributeBonuses = attrBonuses,
      auraSpec = EmeraldAuraSpec(
        emeraldColor = emeraldAlignment,
        primaryColorHex = emeraldAlignment.accentColorHex,
        secondaryColorHex = emeraldAlignment.auraSecondaryHex,
        intensity = 0.72f + rarity.tierRank * 0.08f,
        auraEffectId = "jewelry_${emeraldAlignment.name.lowercase()}_${rarity.name.lowercase()}",
      ),
      interactionRules = emptyList(),
      eligibility = EquipmentEligibility(
        allowedCharacterIds = null, // Every character can equip every Chaos Jewelry item
        minimumCharacterLevel = 1,
      ),
      acquisitionSource = acquisitionSource,
      isPlaceholder = false,
    )
  }

  companion object {
    const val MIN_LEVEL = 1
    const val MAX_LEVEL = 20
    const val FIXED_AFFIX_COUNT = 2
  }
}

/**
 * Resolved passive affix snapshot for a specific wearer's current stats and item level.
 */
data class ResolvedChaosJewelryAffix(
  val instance: ChaosJewelryAffixInstance,
  val definition: ChaosJewelryAffixDefinition,
  val isUnlocked: Boolean,
  val wearerSynergyStatValue: Int,
  val synergyMultiplier: Float,
  val effectiveValue: Float,
  val isCapped: Boolean,
) {
  val formattedValue: String
    get() = if (!isUnlocked) {
      "Locked (Lv.${instance.unlockLevel})"
    } else if (definition.effectKind.isPercentage) {
      "+${"%.1f".format(effectiveValue)}%"
    } else {
      "+${effectiveValue.toInt()}"
    }
}

/**
 * Complete centralized evaluation of a [ChaosJewelryItem] on a specific wearer.
 * Kept strictly in the domain layer — UI renders these values directly without duplicating formulas.
 */
data class ResolvedChaosJewelryBonuses(
  val item: ChaosJewelryItem,
  val grantedChaosMove: ChaosMoveDefinition,
  val affix1: ResolvedChaosJewelryAffix,
  val affix2: ResolvedChaosJewelryAffix,
  val attributeBonuses: AttributeSnapshot,
  val powerRating: Int,
  val damageBonusPercent: Float = 0f,
  val critRateBonusPercent: Float = 0f,
  val critDamageBonusPercent: Float = 0f,
  val damageReductionPercent: Float = 0f,
  val specialResistancePercent: Float = 0f,
  val statusResistancePercent: Float = 0f,
  val counterAmplificationPercent: Float = 0f,
  val revivalMotivationDiscountPercent: Float = 0f,
  val postBattleRevivalSpeedPercent: Float = 0f,
  val endOfTurnRecoveryPercent: Float = 0f,
  val lowHpResolveDamagePercent: Float = 0f,
) {
  val resolvedAffixes: List<ResolvedChaosJewelryAffix>
    get() = listOf(affix1, affix2)
}

/**
 * Persisted idempotency & treasure state for the Old Kingdom Final Temple Puzzle first-clear reward.
 */
data class OldKingdomTempleRewardState(
  val isFirstClearClaimed: Boolean = false,
  val firstClearClaimedEpochMillis: Long = 0L,
  val firstClearRewardItemId: String? = null,
  val rewardClaimTransactionId: String? = null,
)
