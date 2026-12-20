package com.example.domain.progression

import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterAffinityState
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState

/**
 * Result of quoting or spending Chaos Emerald Essence for character leveling.
 */
data class EssenceLevelQuote(
  val characterId: String,
  val chosenColor: ChaosEmeraldColor,
  val essenceRequired: Int,
  val isPreferredAffinity: Boolean,
  val affinityBonusNote: String,
)

sealed interface EssenceSpendResult {
  data class Success(
    val updatedState: CharacterProgressionState,
    val updatedEssenceInventory: Map<ChaosEmeraldColor, Int>,
    val spentColor: ChaosEmeraldColor,
    val amountSpent: Int,
    val wasPreferredAffinity: Boolean,
    val newLevel: Int,
  ) : EssenceSpendResult

  data class MaxLevelReached(val maxLevel: Int) : EssenceSpendResult

  data class InsufficientEssence(
    val color: ChaosEmeraldColor,
    val required: Int,
    val owned: Int,
  ) : EssenceSpendResult
}

/**
 * Pure Kotlin domain engine for consumable Chaos Emerald Essence progression.
 *
 * Rules:
 * - Every character can level using ANY of the seven Chaos Emerald Essence colors.
 * - Preferred affinity characters require 1 preferred-color Essence per level instead of 2 non-preferred Essence.
 * - Characters whose affinity is pending accept any color at standard cost (2 Essence per level).
 * - Validates balances atomically and prevents negative balances or silent Coins/Shards substitution.
 */
object EssenceProgressionEngine {

  const val PREFERRED_AFFINITY_ESSENCE_COST = 1
  const val STANDARD_ESSENCE_COST = 2

  fun quoteLevelUpCost(
    characterId: String,
    chosenColor: ChaosEmeraldColor,
    affinity: CharacterAffinityState,
  ): EssenceLevelQuote {
    val isPreferred = !affinity.isPending && affinity.preferredEssenceColor == chosenColor
    val required = if (isPreferred) PREFERRED_AFFINITY_ESSENCE_COST else STANDARD_ESSENCE_COST
    val note = when {
      isPreferred -> "Affinity Resonance (${chosenColor.colorName}) · Cost reduced to 1 Essence"
      !affinity.isPending && affinity.preferredEssenceColor != null ->
        "Cross-color Essence accepted (Preferred: ${affinity.preferredEssenceColor.colorName}, cost 1)"
      else -> "Affinity Pending · Standard 2 Essence cost across all colors"
    }
    return EssenceLevelQuote(
      characterId = characterId,
      chosenColor = chosenColor,
      essenceRequired = required,
      isPreferredAffinity = isPreferred,
      affinityBonusNote = note,
    )
  }

  fun levelUpWithEssence(
    config: CharacterProgressionConfig,
    state: CharacterProgressionState,
    affinity: CharacterAffinityState,
    chosenColor: ChaosEmeraldColor,
    essenceInventory: Map<ChaosEmeraldColor, Int>,
  ): EssenceSpendResult {
    if (state.level >= config.maxLevel) {
      return EssenceSpendResult.MaxLevelReached(config.maxLevel)
    }
    val quote = quoteLevelUpCost(config.characterId, chosenColor, affinity)
    val owned = (essenceInventory[chosenColor] ?: 0).coerceAtLeast(0)
    if (owned < quote.essenceRequired) {
      return EssenceSpendResult.InsufficientEssence(
        color = chosenColor,
        required = quote.essenceRequired,
        owned = owned,
      )
    }
    val nextBalance = (owned - quote.essenceRequired).coerceAtLeast(0)
    val nextInventory = essenceInventory.toMutableMap().apply {
      ChaosEmeraldColor.entries.forEach { c ->
        this[c] = (this[c] ?: 0).coerceAtLeast(0)
      }
      this[chosenColor] = nextBalance
    }
    val nextState = CharacterProgressionEngine.levelUpCharacter(
      config = config,
      state = state,
      deltaLevels = 1,
    )
    return EssenceSpendResult.Success(
      updatedState = nextState,
      updatedEssenceInventory = nextInventory,
      spentColor = chosenColor,
      amountSpent = quote.essenceRequired,
      wasPreferredAffinity = quote.isPreferredAffinity,
      newLevel = nextState.level,
    )
  }
}
