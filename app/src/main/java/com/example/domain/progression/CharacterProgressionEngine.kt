package com.example.domain.progression

import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.CharacterMoveState
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState
import com.example.domain.model.InBattleRevivalState
import com.example.domain.model.MoveDefinition
import com.example.domain.model.MoveEffectScaling
import com.example.domain.model.MoveSlot
import com.example.domain.model.PointReserveConfig
import com.example.domain.model.PointReserveState
import com.example.domain.model.PostBattleRevivalState
import com.example.domain.model.RevivalConfig
import com.example.domain.model.SerializableCharacterProgressionRecord
import com.example.domain.model.SerializableProgressionSnapshot
import kotlin.math.roundToInt

/**
 * Sealed result types for safe, predictable progression operations.
 */
sealed interface PassiveSwitchResult {
  data class Success(val updatedState: CharacterProgressionState, val selectedPassiveId: String) : PassiveSwitchResult
  data class BlockedInBattle(val reason: String) : PassiveSwitchResult
  data class InvalidPassive(val reason: String) : PassiveSwitchResult
}

sealed interface MoveUpgradeResult {
  data class Success(
    val updatedState: CharacterProgressionState,
    val updatedMaterials: Map<String, Int>,
    val remainingGoldRings: Int,
    val newUpgradeLevel: Int,
  ) : MoveUpgradeResult

  data class MaxLevelReached(val maxLevel: Int) : MoveUpgradeResult
  data class InsufficientMaterials(val missingMaterialId: String, val required: Int, val owned: Int) : MoveUpgradeResult
  data class InsufficientRings(val required: Int, val owned: Int) : MoveUpgradeResult
}

sealed interface MotivationResult {
  data class ProgressAdded(val updatedState: InBattleRevivalState) : MotivationResult
  data class Revived(val updatedState: InBattleRevivalState, val revivedHp: Int) : MotivationResult
  data class Rejected(val reason: String) : MotivationResult
}

/**
 * Pure, stateless, data-driven progression engine.
 * Contains zero hardcoded individual character logic so rosters can scale freely.
 */
object CharacterProgressionEngine {

  /**
   * Computes all eight attributes at the given level (clamped to config bounds 1..100).
   * Applies configurable Fortitude -> HP, Wisdom -> Special/Counter, and Courage -> ATK/DEF relationships.
   */
  fun computeAttributes(config: CharacterProgressionConfig, level: Int): AttributeSnapshot {
    val safeLevel = level.coerceIn(config.minLevel, config.maxLevel)
    val steps = (safeLevel - config.minLevel).coerceAtLeast(0)
    val g = config.growthConfig
    val base = g.baseAttributes
    val grow = g.perLevelGrowth

    val wisdom = base.wisdom + grow.wisdom * steps
    val courage = base.courage + grow.courage * steps
    val fortitude = base.fortitude + grow.fortitude * steps

    val hp = (base.hp + grow.hp * steps + fortitude * g.fortitudeToHpFactor).roundToInt().coerceAtLeast(1)
    val atk = (base.atk + grow.atk * steps + courage * g.courageToAtkFactor).roundToInt().coerceAtLeast(1)
    val def = (base.def + grow.def * steps + courage * g.courageToDefFactor).roundToInt().coerceAtLeast(1)
    val special = (base.special + grow.special * steps + wisdom * g.wisdomToSpecialFactor).roundToInt().coerceAtLeast(1)
    val counter = (base.counter + grow.counter * steps + wisdom * g.wisdomToCounterFactor).roundToInt().coerceAtLeast(1)

    return AttributeSnapshot(
      hp = hp,
      atk = atk,
      special = special,
      def = def,
      counter = counter,
      wisdom = wisdom,
      courage = courage,
      fortitude = fortitude,
    )
  }

  /**
   * Computes the statistical effectiveness of one effect component in a move.
   * Supports damage, healing, shielding, buffs, debuffs, and utility effects uniformly.
   */
  fun computeEffectMagnitude(
    effect: MoveEffectScaling,
    attributes: AttributeSnapshot,
    moveUpgradeLevel: Int,
  ): Float {
    val safeUpgradeSteps = (moveUpgradeLevel - 1).coerceAtLeast(0)
    val attrContribution = effect.scalingAttribute?.let { defAttr ->
      attributes[defAttr] * effect.attributeMultiplier
    } ?: 0f
    return (effect.baseValue + attrContribution + safeUpgradeSteps * effect.upgradeBonusPerLevel)
      .coerceAtLeast(0f)
  }

  /**
   * Computes the character's individual maximum point capacity for a given level.
   */
  fun computeMaxPointCapacity(config: PointReserveConfig, level: Int): Int {
    val steps = if (config.levelsPerCapacityStep > 0) {
      ((level - 1).coerceAtLeast(0)) / config.levelsPerCapacityStep
    } else 0
    return (config.baseMaxCapacity + steps * config.capacityIncreasePerLevels).coerceAtLeast(1)
  }

  /**
   * Refreshes capacity metadata when character level changes while preserving unused points.
   */
  fun syncPointCapacity(state: CharacterProgressionState, config: CharacterProgressionConfig): CharacterProgressionState {
    val newMax = computeMaxPointCapacity(config.pointReserveConfig, state.level)
    return state.copy(
      pointReserve = state.pointReserve.copy(
        maxCapacity = newMax,
        currentPoints = state.pointReserve.currentPoints.coerceIn(0, newMax),
        recoveryPerRound = config.pointReserveConfig.recoveryPerRound,
      ),
    )
  }

  /**
   * Recovers points at round end. Unused points carry over, capped strictly at maxCapacity.
   */
  fun recoverPoints(reserve: PointReserveState): PointReserveState {
    val next = (reserve.currentPoints + reserve.recoveryPerRound).coerceIn(0, reserve.maxCapacity)
    return reserve.copy(currentPoints = next)
  }

  /**
   * Awards bonus points (e.g., critical hits or applying special conditions), capped at maxCapacity.
   */
  fun awardBonusPoints(reserve: PointReserveState, bonusAmount: Int): PointReserveState {
    if (bonusAmount <= 0) return reserve
    return reserve.copy(currentPoints = (reserve.currentPoints + bonusAmount).coerceIn(0, reserve.maxCapacity))
  }

  /**
   * Spends points for a move. Returns null if the character lacks enough individual points.
   */
  fun spendPoints(reserve: PointReserveState, cost: Int): PointReserveState? {
    val safeCost = cost.coerceAtLeast(0)
    if (reserve.currentPoints < safeCost) return null
    return reserve.copy(currentPoints = reserve.currentPoints - safeCost)
  }

  /**
   * Computes required in-battle Motivation determined by the fallen character's Fortitude.
   */
  fun computeMotivationRequired(config: RevivalConfig, fortitude: Int): Int =
    (config.baseMotivationRequired + fortitude * config.fortitudeMotivationStep)
      .roundToInt()
      .coerceAtLeast(1)

  /**
   * Transitions an active character to fallen state at 0 HP for the in-battle revival system.
   */
  fun markCharacterFallen(
    current: InBattleRevivalState,
    maxHp: Int,
    fortitude: Int,
    revivalConfig: RevivalConfig,
  ): InBattleRevivalState {
    val required = computeMotivationRequired(revivalConfig, fortitude)
    return current.copy(
      isFallen = true,
      currentHp = 0,
      maxHp = maxHp.coerceAtLeast(1),
      motivationAccumulated = 0,
      motivationRequired = required,
      motivationContributions = emptyMap(),
    )
  }

  /**
   * Applies Motivation from an active teammate.
   * Accumulates across multiple teammates and turns.
   * Automatically revives at exactly 50% of max HP once requirement is met.
   * Restricted to once per battle per character.
   */
  fun applyMotivation(
    state: InBattleRevivalState,
    contributorCharacterId: String,
    motivationAmount: Int,
    reviveHpFraction: Float = RevivalConfig.IN_BATTLE_REVIVE_HP_FRACTION,
  ): MotivationResult {
    if (!state.isFallen) {
      return MotivationResult.Rejected("Character is not fallen.")
    }
    if (state.hasRevivedInBattle) {
      return MotivationResult.Rejected("In-battle revival already used once this battle.")
    }
    if (motivationAmount <= 0) {
      return MotivationResult.Rejected("Motivation amount must be positive.")
    }

    val updatedContributions = state.motivationContributions.toMutableMap()
    updatedContributions[contributorCharacterId] =
      (updatedContributions[contributorCharacterId] ?: 0) + motivationAmount
    val total = state.motivationAccumulated + motivationAmount

    return if (total >= state.motivationRequired) {
      val revivedHp = (state.maxHp * reviveHpFraction).roundToInt().coerceIn(1, state.maxHp)
      MotivationResult.Revived(
        updatedState = state.copy(
          isFallen = false,
          currentHp = revivedHp,
          motivationAccumulated = state.motivationRequired,
          motivationContributions = updatedContributions,
          hasRevivedInBattle = true,
        ),
        revivedHp = revivedHp,
      )
    } else {
      MotivationResult.ProgressAdded(
        updatedState = state.copy(
          motivationAccumulated = total,
          motivationContributions = updatedContributions,
        ),
      )
    }
  }

  /**
   * Computes post-battle revival timer duration influenced by Fortitude.
   * Higher Fortitude reduces recovery time down to a configurable minimum.
   */
  fun computePostBattleReviveSeconds(config: RevivalConfig, fortitude: Int): Int {
    val computed = config.basePostBattleSeconds - (fortitude * config.fortitudeSecondsReductionStep).roundToInt()
    return computed.coerceAtLeast(config.minPostBattleSeconds.coerceAtLeast(1))
  }

  /**
   * Moves a character who ended battle defeated into the separate post-battle revival timer system.
   */
  fun beginPostBattleRevival(
    fortitude: Int,
    revivalConfig: RevivalConfig,
  ): PostBattleRevivalState {
    val duration = computePostBattleReviveSeconds(revivalConfig, fortitude)
    return PostBattleRevivalState(
      isAwaitingRevival = true,
      totalDurationSeconds = duration,
      remainingSeconds = duration,
    )
  }

  /**
   * Advances a post-battle revival timer by [elapsedSeconds].
   */
  fun advancePostBattleRevival(state: PostBattleRevivalState, elapsedSeconds: Int): PostBattleRevivalState {
    if (!state.isAwaitingRevival || elapsedSeconds <= 0) return state
    val nextRemaining = (state.remainingSeconds - elapsedSeconds).coerceAtLeast(0)
    return state.copy(
      isAwaitingRevival = nextRemaining > 0,
      remainingSeconds = nextRemaining,
    )
  }

  /**
   * Computes scaled material cost for upgrading a move at its current level.
   */
  fun computeUpgradeMaterialCost(move: MoveDefinition, currentUpgradeLevel: Int): Map<String, Int> {
    val multiplier = 1f + (currentUpgradeLevel - 1).coerceAtLeast(0) * (move.upgradeConfig.costGrowthMultiplier - 1f)
    return move.upgradeConfig.materialCostsPerLevel.mapValues { (_, base) ->
      (base * multiplier).roundToInt().coerceAtLeast(1)
    }
  }

  fun computeUpgradeRingCost(move: MoveDefinition, currentUpgradeLevel: Int): Int {
    if (move.upgradeConfig.goldRingCostPerLevel <= 0) return 0
    val multiplier = 1f + (currentUpgradeLevel - 1).coerceAtLeast(0) * (move.upgradeConfig.costGrowthMultiplier - 1f)
    return (move.upgradeConfig.goldRingCostPerLevel * multiplier).roundToInt().coerceAtLeast(1)
  }

  /**
   * Upgrades one move independently of character level and other moves.
   */
  fun upgradeMove(
    config: CharacterProgressionConfig,
    state: CharacterProgressionState,
    slot: MoveSlot,
    materialInventory: Map<String, Int>,
    availableGoldRings: Int,
  ): MoveUpgradeResult {
    val move = config.moveForSlot(slot)
    val currentMoveState = state.moveStates[slot]
      ?: CharacterMoveState(moveId = move.id, upgradeLevel = 1, selectedPassiveId = move.passives.first().id)

    val maxLevel = move.upgradeConfig.maxUpgradeLevel
    if (maxLevel != null && currentMoveState.upgradeLevel >= maxLevel) {
      return MoveUpgradeResult.MaxLevelReached(maxLevel)
    }

    val ringCost = computeUpgradeRingCost(move, currentMoveState.upgradeLevel)
    if (availableGoldRings < ringCost) {
      return MoveUpgradeResult.InsufficientRings(required = ringCost, owned = availableGoldRings)
    }

    val costs = computeUpgradeMaterialCost(move, currentMoveState.upgradeLevel)
    for ((matId, req) in costs) {
      val owned = materialInventory[matId] ?: 0
      if (owned < req) {
        return MoveUpgradeResult.InsufficientMaterials(matId, req, owned)
      }
    }

    val nextMaterials = materialInventory.toMutableMap()
    for ((matId, req) in costs) {
      nextMaterials[matId] = ((nextMaterials[matId] ?: 0) - req).coerceAtLeast(0)
    }

    val newLevel = currentMoveState.upgradeLevel + 1
    val nextMoveStates = state.moveStates.toMutableMap()
    nextMoveStates[slot] = currentMoveState.copy(upgradeLevel = newLevel)

    return MoveUpgradeResult.Success(
      updatedState = state.copy(moveStates = nextMoveStates),
      updatedMaterials = nextMaterials,
      remainingGoldRings = availableGoldRings - ringCost,
      newUpgradeLevel = newLevel,
    )
  }

  /**
   * Switches the active passive for one specific move.
   * Free, zero cooldown, zero materials outside battle. Strictly blocked during battle.
   */
  fun switchPassive(
    config: CharacterProgressionConfig,
    state: CharacterProgressionState,
    slot: MoveSlot,
    passiveId: String,
    isInBattle: Boolean,
  ): PassiveSwitchResult {
    if (isInBattle) {
      return PassiveSwitchResult.BlockedInBattle("Passives cannot be switched during battle.")
    }
    val move = config.moveForSlot(slot)
    if (move.passives.none { it.id == passiveId }) {
      return PassiveSwitchResult.InvalidPassive("Passive $passiveId does not belong to move ${move.id}.")
    }
    val currentMoveState = state.moveStates[slot]
      ?: CharacterMoveState(moveId = move.id, upgradeLevel = 1, selectedPassiveId = move.passives.first().id)

    val nextMoveStates = state.moveStates.toMutableMap()
    nextMoveStates[slot] = currentMoveState.copy(selectedPassiveId = passiveId)

    return PassiveSwitchResult.Success(
      updatedState = state.copy(moveStates = nextMoveStates),
      selectedPassiveId = passiveId,
    )
  }

  /**
   * Levels a character by [deltaLevels] clamped to [minLevel..maxLevel] (1..100).
   * Explicitly does NOT alter move upgrade levels or selected passives.
   */
  fun levelUpCharacter(
    config: CharacterProgressionConfig,
    state: CharacterProgressionState,
    deltaLevels: Int = 1,
  ): CharacterProgressionState {
    val nextLevel = (state.level + deltaLevels).coerceIn(config.minLevel, config.maxLevel)
    val updated = state.copy(level = nextLevel)
    val synced = syncPointCapacity(updated, config)
    val nextAttrs = computeAttributes(config, nextLevel)
    return synced.copy(
      inBattleRevival = synced.inBattleRevival.copy(
        maxHp = nextAttrs.hp,
        currentHp = if (synced.inBattleRevival.isFallen) 0 else nextAttrs.hp,
        motivationRequired = computeMotivationRequired(config.revivalConfig, nextAttrs.fortitude),
      ),
    )
  }

  /**
   * Creates initial progression state for a character from its starting level.
   */
  fun createInitialState(config: CharacterProgressionConfig, startingLevel: Int): CharacterProgressionState {
    val safeLevel = startingLevel.coerceIn(config.minLevel, config.maxLevel)
    val attrs = computeAttributes(config, safeLevel)
    val maxPoints = computeMaxPointCapacity(config.pointReserveConfig, safeLevel)
    val moveStates = config.moves.associate { move ->
      move.slot to CharacterMoveState(
        moveId = move.id,
        upgradeLevel = 1,
        selectedPassiveId = move.passives.first().id,
      )
    }
    return CharacterProgressionState(
      characterId = config.characterId,
      level = safeLevel,
      moveStates = moveStates,
      pointReserve = PointReserveState(
        currentPoints = maxPoints,
        maxCapacity = maxPoints,
        recoveryPerRound = config.pointReserveConfig.recoveryPerRound,
      ),
      inBattleRevival = InBattleRevivalState(
        isFallen = false,
        currentHp = attrs.hp,
        maxHp = attrs.hp,
        motivationRequired = computeMotivationRequired(config.revivalConfig, attrs.fortitude),
      ),
    )
  }

  /**
   * Exports a save-architecture-compatible snapshot for Room / DataStore / Firestore.
   */
  fun exportSnapshot(
    states: Map<String, CharacterProgressionState>,
    materialInventory: Map<String, Int>,
    claimedMissionRewardIds: Set<String>,
  ): SerializableProgressionSnapshot = SerializableProgressionSnapshot(
    materialInventory = materialInventory.toMap(),
    claimedMissionRewardIds = claimedMissionRewardIds.toSet(),
    characters = states.values.map { st ->
      SerializableCharacterProgressionRecord(
        characterId = st.characterId,
        level = st.level,
        moveUpgradeLevels = st.moveStates.mapKeys { it.key.name }.mapValues { it.value.upgradeLevel },
        selectedPassiveIds = st.moveStates.mapKeys { it.key.name }.mapValues { it.value.selectedPassiveId },
        currentPoints = st.pointReserve.currentPoints,
        postBattleRemainingSeconds = st.postBattleRevival.remainingSeconds,
        postBattleTotalSeconds = st.postBattleRevival.totalDurationSeconds,
      )
    },
  )
}
