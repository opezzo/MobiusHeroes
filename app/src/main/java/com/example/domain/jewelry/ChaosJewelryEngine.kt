package com.example.domain.jewelry

import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.EconomyWallet
import kotlin.math.roundToInt

/**
 * Quote for leveling one [ChaosJewelryItem] by +1 level using existing currencies
 * (Gold Rings + Chaos Shards — zero new currencies introduced).
 */
data class ChaosJewelryLevelUpCost(
  val currentLevel: Int,
  val nextLevel: Int,
  val goldRingsRequired: Int,
  val chaosShardsRequired: Int,
  val unlocksAffixSlot: Int? = null,
)

sealed interface ChaosJewelryLevelUpResult {
  data class LeveledUp(
    val updatedItem: ChaosJewelryItem,
    val updatedWallet: EconomyWallet,
    val newlyUnlockedAffixSlot: Int?,
  ) : ChaosJewelryLevelUpResult

  data class MaxLevelReached(val itemId: String, val maxLevel: Int) : ChaosJewelryLevelUpResult
  data class InsufficientRings(val required: Int, val owned: Int) : ChaosJewelryLevelUpResult
  data class InsufficientShards(val required: Int, val owned: Int) : ChaosJewelryLevelUpResult
  data class DuplicateTransaction(val token: String) : ChaosJewelryLevelUpResult
}

/**
 * Centralized domain engine for Chaos Jewelry affix scaling, character-stat synergy,
 * and Level 1..20 progression.
 *
 * ## Deterministic Scaling Formulas (Zero UI Duplication, Zero Feedback Loops)
 *
 * 1. **Unlock Gating**:
 *    If `item.level < affix.unlockLevel`, the affix is locked and contributes **0**.
 *
 * 2. **Item Level & Rarity Base Strength**:
 *    ```
 *    levelStrength = (affix.baseValueAtLv1 + (item.level - 1) * affix.perLevelGrowth) * item.rarity.qualityMultiplier
 *    ```
 *
 * 3. **Wearer Secondary-Stat Synergy** (Fortitude / Wisdom / Courage):
 *    Evaluated strictly against the wearer's **pre-jewelry base defining attribute** (`wearerBaseAttributes[affix.synergyAttribute]`),
 *    never recursively against jewelry-modified attributes, preventing any stat feedback loops:
 *    ```
 *    synergyMultiplier = min(MAX_STAT_SYNERGY_MULTIPLIER, 1.0 + max(0, wearerStat) * affix.statSynergyRate)
 *    ```
 *    where `MAX_STAT_SYNERGY_MULTIPLIER = 2.0f` (+100% maximum synergy scaling).
 *
 * 4. **Per-Affix Hard Cap**:
 *    ```
 *    effectiveValue = clamp(levelStrength * synergyMultiplier, 0f, affix.maxEffectiveCap)
 *    ```
 */
object ChaosJewelryEngine {

  const val MAX_STAT_SYNERGY_MULTIPLIER: Float = 2.0f

  /**
   * Evaluates a single [ChaosJewelryAffixInstance] against the item's level, rarity,
   * and the wearer's current base defining attributes.
   */
  fun evaluateAffix(
    item: ChaosJewelryItem,
    affixInstance: ChaosJewelryAffixInstance,
    wearerBaseAttributes: AttributeSnapshot,
  ): ResolvedChaosJewelryAffix {
    val def = ChaosJewelryAffixRegistry.findById(affixInstance.affixId)
      ?: error("Unknown ChaosJewelryAffixDefinition id=${affixInstance.affixId}")

    val isUnlocked = item.level >= affixInstance.unlockLevel
    val wearerStat = wearerBaseAttributes[def.synergyAttribute].coerceAtLeast(0)

    if (!isUnlocked) {
      return ResolvedChaosJewelryAffix(
        instance = affixInstance,
        definition = def,
        isUnlocked = false,
        wearerSynergyStatValue = wearerStat,
        synergyMultiplier = 1.0f,
        effectiveValue = 0f,
        isCapped = false,
      )
    }

    val levelSteps = (item.level - ChaosJewelryItem.MIN_LEVEL).coerceAtLeast(0)
    val levelStrength = (def.baseValueAtLv1 + levelSteps * def.perLevelGrowth) * item.rarity.qualityMultiplier
    val rawSynergyMult = 1.0f + wearerStat * def.statSynergyRate
    val synergyMult = rawSynergyMult.coerceIn(1.0f, MAX_STAT_SYNERGY_MULTIPLIER)
    val uncapped = (levelStrength * synergyMult).coerceAtLeast(0f)
    val effective = uncapped.coerceAtMost(def.maxEffectiveCap)
    val isCapped = uncapped >= def.maxEffectiveCap || rawSynergyMult >= MAX_STAT_SYNERGY_MULTIPLIER

    return ResolvedChaosJewelryAffix(
      instance = affixInstance,
      definition = def,
      isUnlocked = true,
      wearerSynergyStatValue = wearerStat,
      synergyMultiplier = synergyMult,
      effectiveValue = effective,
      isCapped = isCapped,
    )
  }

  /**
   * Central domain evaluator returning all active bonuses and the granted [ChaosMoveDefinition]
   * for [item] when worn by a combatant with [wearerBaseAttributes].
   *
   * Note: [wearerBaseAttributes] MUST be the wearer's pre-jewelry attributes to prevent feedback loops.
   */
  fun evaluateBonuses(
    item: ChaosJewelryItem,
    wearerBaseAttributes: AttributeSnapshot,
  ): ResolvedChaosJewelryBonuses {
    val chaosMove = ChaosMoveRegistry.findById(item.chaosMoveId)
      ?: error("Unknown ChaosMoveDefinition id=${item.chaosMoveId}")

    val resolved1 = evaluateAffix(item, item.affix1, wearerBaseAttributes)
    val resolved2 = evaluateAffix(item, item.affix2, wearerBaseAttributes)

    var flatHp = 0
    var flatAtk = 0
    var flatSpecial = 0
    var flatDef = 0
    var flatCounter = 0

    var damageBonusPct = 0f
    var critRatePct = 0f
    var critDamagePct = 0f
    var damageReductionPct = 0f
    var specialResPct = 0f
    var statusResPct = 0f
    var counterAmpPct = 0f
    var revivalMotivationDiscountPct = 0f
    var postBattleRevivalSpeedPct = 0f
    var endOfTurnRecoveryPct = 0f
    var lowHpResolveDmgPct = 0f

    listOf(resolved1, resolved2).forEach { resolved ->
      if (!resolved.isUnlocked || resolved.effectiveValue <= 0f) return@forEach
      val v = resolved.effectiveValue
      when (resolved.definition.effectKind) {
        ChaosJewelryAffixEffectKind.FLAT_MAX_HP -> flatHp += v.roundToInt()
        ChaosJewelryAffixEffectKind.FLAT_ATK -> flatAtk += v.roundToInt()
        ChaosJewelryAffixEffectKind.FLAT_SPECIAL -> flatSpecial += v.roundToInt()
        ChaosJewelryAffixEffectKind.FLAT_DEF -> flatDef += v.roundToInt()
        ChaosJewelryAffixEffectKind.FLAT_COUNTER -> flatCounter += v.roundToInt()
        ChaosJewelryAffixEffectKind.OFFENSIVE_DAMAGE_BONUS_PCT -> damageBonusPct += v
        ChaosJewelryAffixEffectKind.CRIT_RATE_PCT -> critRatePct += v
        ChaosJewelryAffixEffectKind.CRIT_DAMAGE_PCT -> critDamagePct += v
        ChaosJewelryAffixEffectKind.SURVIVAL_DAMAGE_REDUCTION_PCT -> damageReductionPct += v
        ChaosJewelryAffixEffectKind.SPECIAL_RESISTANCE_PCT -> specialResPct += v
        ChaosJewelryAffixEffectKind.STATUS_RESISTANCE_PCT -> statusResPct += v
        ChaosJewelryAffixEffectKind.COUNTER_AMPLIFICATION_PCT -> counterAmpPct += v
        ChaosJewelryAffixEffectKind.REVIVAL_MOTIVATION_DISCOUNT_PCT -> revivalMotivationDiscountPct += v
        ChaosJewelryAffixEffectKind.POST_BATTLE_REVIVAL_SPEED_PCT -> postBattleRevivalSpeedPct += v
        ChaosJewelryAffixEffectKind.END_OF_TURN_RECOVERY_PCT -> endOfTurnRecoveryPct += v
        ChaosJewelryAffixEffectKind.LOW_HP_RESOLVE_DAMAGE_PCT -> lowHpResolveDmgPct += v
      }
    }

    // Aggregate caps preventing uncontrolled stacking if future designs ever allow matching effect kinds
    damageBonusPct = damageBonusPct.coerceAtMost(60f)
    critRatePct = critRatePct.coerceAtMost(35f)
    critDamagePct = critDamagePct.coerceAtMost(75f)
    damageReductionPct = damageReductionPct.coerceAtMost(40f)
    specialResPct = specialResPct.coerceAtMost(45f)
    statusResPct = statusResPct.coerceAtMost(50f)
    counterAmpPct = counterAmpPct.coerceAtMost(50f)
    revivalMotivationDiscountPct = revivalMotivationDiscountPct.coerceAtMost(40f)
    postBattleRevivalSpeedPct = postBattleRevivalSpeedPct.coerceAtMost(50f)
    endOfTurnRecoveryPct = endOfTurnRecoveryPct.coerceAtMost(18f)
    lowHpResolveDmgPct = lowHpResolveDmgPct.coerceAtMost(50f)

    // Defining stats (wisdom, courage, fortitude) are strictly 0 here -> zero feedback loop possible
    val attributeBonuses = AttributeSnapshot(
      hp = flatHp,
      atk = flatAtk,
      special = flatSpecial,
      def = flatDef,
      counter = flatCounter,
      wisdom = 0,
      courage = 0,
      fortitude = 0,
    )

    val unlockedCount = listOf(resolved1, resolved2).count { it.isUnlocked }
    val affixPowerContribution = (flatHp / 6) + flatAtk + flatSpecial + flatDef + flatCounter +
      ((damageBonusPct + damageReductionPct + critRatePct + specialResPct) * 0.6f).roundToInt()
    val powerRating = item.rarity.basePowerRating + (item.level - 1) * 2 + unlockedCount * 4 + affixPowerContribution

    return ResolvedChaosJewelryBonuses(
      item = item,
      grantedChaosMove = chaosMove,
      affix1 = resolved1,
      affix2 = resolved2,
      attributeBonuses = attributeBonuses,
      powerRating = powerRating,
      damageBonusPercent = damageBonusPct,
      critRateBonusPercent = critRatePct,
      critDamageBonusPercent = critDamagePct,
      damageReductionPercent = damageReductionPct,
      specialResistancePercent = specialResPct,
      statusResistancePercent = statusResPct,
      counterAmplificationPercent = counterAmpPct,
      revivalMotivationDiscountPercent = revivalMotivationDiscountPct,
      postBattleRevivalSpeedPercent = postBattleRevivalSpeedPct,
      endOfTurnRecoveryPercent = endOfTurnRecoveryPct,
      lowHpResolveDamagePercent = lowHpResolveDmgPct,
    )
  }

  /**
   * Applies evaluated Chaos Jewelry flat attribute bonuses to [baseAttributes] cleanly.
   * When [equippedJewelry] is null, returns [baseAttributes] unchanged.
   */
  fun applyJewelryAttributes(
    baseAttributes: AttributeSnapshot,
    equippedJewelry: ChaosJewelryItem?,
  ): AttributeSnapshot {
    if (equippedJewelry == null) return baseAttributes
    val bonus = evaluateBonuses(equippedJewelry, baseAttributes).attributeBonuses
    return AttributeSnapshot(
      hp = baseAttributes.hp + bonus.hp,
      atk = baseAttributes.atk + bonus.atk,
      special = baseAttributes.special + bonus.special,
      def = baseAttributes.def + bonus.def,
      counter = baseAttributes.counter + bonus.counter,
      wisdom = baseAttributes.wisdom,
      courage = baseAttributes.courage,
      fortitude = baseAttributes.fortitude,
    )
  }

  /**
   * Applies Fortitude-synergized Chaos Jewelry post-battle revival speed bonus to a base recovery timer.
   */
  fun applyPostBattleRevivalSpeedBonus(
    baseSeconds: Int,
    bonuses: ResolvedChaosJewelryBonuses?,
    minSeconds: Int = 5,
  ): Int {
    if (bonuses == null || bonuses.postBattleRevivalSpeedPercent <= 0f) return baseSeconds
    val factor = (1f - bonuses.postBattleRevivalSpeedPercent / 100f).coerceIn(0.5f, 1f)
    return (baseSeconds * factor).roundToInt().coerceAtLeast(minSeconds.coerceAtLeast(1))
  }

  /**
   * Applies Fortitude-synergized Chaos Jewelry in-battle Motivation discount to a base Motivation requirement.
   */
  fun applyMotivationDiscount(
    baseMotivationRequired: Int,
    bonuses: ResolvedChaosJewelryBonuses?,
  ): Int {
    if (bonuses == null || bonuses.revivalMotivationDiscountPercent <= 0f) return baseMotivationRequired
    val factor = (1f - bonuses.revivalMotivationDiscountPercent / 100f).coerceIn(0.6f, 1f)
    return (baseMotivationRequired * factor).roundToInt().coerceAtLeast(1)
  }

  /**
   * Computes deterministic Gold Ring and Chaos Shard upgrade cost for +1 item level.
   * Returns null when already at Level 20.
   */
  fun quoteLevelUpCost(item: ChaosJewelryItem): ChaosJewelryLevelUpCost? {
    if (item.isAtMaxLevel) return null
    val nextLevel = item.level + 1
    val rings = ((40 + item.level * 18) * item.rarity.levelCostMultiplier).roundToInt().coerceAtLeast(10)
    val shards = ((1 + (item.level / 4)) * item.rarity.levelCostMultiplier).roundToInt().coerceAtLeast(1)
    val unlocksSlot = when (nextLevel) {
      item.affix1.unlockLevel -> 1
      item.affix2.unlockLevel -> 2
      else -> null
    }
    return ChaosJewelryLevelUpCost(
      currentLevel = item.level,
      nextLevel = nextLevel,
      goldRingsRequired = rings,
      chaosShardsRequired = shards,
      unlocksAffixSlot = unlocksSlot,
    )
  }

  /**
   * Advances [item] by exactly +1 level (strictly capped at Level 20) using existing wallet currencies.
   * Preserves affix identities, affix unlock levels, Chaos Move, alignment, rarity, and item ID verbatim.
   */
  fun levelUpItem(
    item: ChaosJewelryItem,
    wallet: EconomyWallet,
    transactionToken: String? = null,
    processedTokens: Set<String> = emptySet(),
  ): ChaosJewelryLevelUpResult {
    if (transactionToken != null && transactionToken in processedTokens) {
      return ChaosJewelryLevelUpResult.DuplicateTransaction(transactionToken)
    }
    val quote = quoteLevelUpCost(item)
      ?: return ChaosJewelryLevelUpResult.MaxLevelReached(item.id, item.maxLevel)

    if (wallet.goldRings < quote.goldRingsRequired) {
      return ChaosJewelryLevelUpResult.InsufficientRings(quote.goldRingsRequired, wallet.goldRings)
    }
    if (wallet.chaosShards < quote.chaosShardsRequired) {
      return ChaosJewelryLevelUpResult.InsufficientShards(quote.chaosShardsRequired, wallet.chaosShards)
    }

    val updatedItem = item.copy(level = quote.nextLevel)
    val updatedWallet = wallet.copy(
      goldRings = wallet.goldRings - quote.goldRingsRequired,
      chaosShards = wallet.chaosShards - quote.chaosShardsRequired,
    )
    return ChaosJewelryLevelUpResult.LeveledUp(
      updatedItem = updatedItem,
      updatedWallet = updatedWallet,
      newlyUnlockedAffixSlot = quote.unlocksAffixSlot,
    )
  }
}
