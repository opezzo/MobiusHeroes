package com.example.domain.jewelry

import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState
import com.example.domain.model.MoveDefinition
import com.example.domain.model.MoveEffectType
import com.example.domain.model.MoveSlot
import com.example.domain.model.MoveTargetCategory
import com.example.domain.model.PointReserveState
import com.example.domain.progression.CharacterProgressionEngine
import kotlin.math.roundToInt

/**
 * Unified combat action selectable on a combatant's turn:
 * - Native character moves (`STANDARD_1`, `STANDARD_2`, `ULTIMATE`)
 * - Native enemy techniques
 * - Equipment-granted Chaos Move (present ONLY while Chaos Jewelry is equipped)
 */
sealed interface CombatTurnAction {
  val actionId: String
  val displayName: String
  val pointCost: Int
  val turnCost: Int
  val targetCategory: MoveTargetCategory

  data class NativeCharacterMove(
    val move: MoveDefinition,
    val upgradeLevel: Int,
  ) : CombatTurnAction {
    override val actionId: String get() = move.id
    override val displayName: String get() = move.name
    override val pointCost: Int get() = move.pointCost
    override val turnCost: Int get() = 1
    override val targetCategory: MoveTargetCategory get() = move.targetCategory
  }

  data class NativeEnemyMove(
    val moveId: String,
    override val displayName: String,
    val basePower: Float,
    override val pointCost: Int = 0,
    override val targetCategory: MoveTargetCategory = MoveTargetCategory.SINGLE_ENEMY,
  ) : CombatTurnAction {
    override val actionId: String get() = moveId
    override val turnCost: Int get() = 1
  }

  data class EquippedChaosMove(
    val sourceJewelryId: String,
    val sourceJewelryLevel: Int,
    val chaosMove: ChaosMoveDefinition,
  ) : CombatTurnAction {
    override val actionId: String get() = chaosMove.id
    override val displayName: String get() = chaosMove.name
    override val pointCost: Int get() = chaosMove.pointCost
    override val turnCost: Int get() = chaosMove.turnCost
    override val targetCategory: MoveTargetCategory get() = chaosMove.targetCategory
  }
}

/**
 * Turn-based combatant snapshot for a player hero preserving all 3 native moves plus
 * an optional equipment-granted Chaos Move.
 */
data class HeroTurnCombatant(
  val characterId: String,
  val baseAttributes: AttributeSnapshot,
  val progressionConfig: CharacterProgressionConfig,
  val progressionState: CharacterProgressionState,
  val equippedJewelry: ChaosJewelryItem? = null,
  val currentHp: Int = baseAttributes.hp,
  val actionsRemainingThisTurn: Int = 1,
) {
  val resolvedJewelryBonuses: ResolvedChaosJewelryBonuses?
    get() = equippedJewelry?.let { ChaosJewelryEngine.evaluateBonuses(it, baseAttributes) }

  val effectiveAttributes: AttributeSnapshot
    get() = ChaosJewelryEngine.applyJewelryAttributes(baseAttributes, equippedJewelry)

  val activeChaosMove: ChaosMoveDefinition?
    get() = resolvedJewelryBonuses?.grantedChaosMove

  fun resetForNewTurn(): HeroTurnCombatant = copy(
    actionsRemainingThisTurn = 1,
    progressionState = progressionState.copy(
      pointReserve = CharacterProgressionEngine.recoverPoints(progressionState.pointReserve),
    ),
  )
}

/**
 * Turn-based combatant snapshot for an enemy or boss supporting the EXACT same
 * [ChaosJewelryItem] equipment model, passive affixes, stat synergies, and Chaos Moves.
 *
 * Enemy jewelry is isolated inside this loadout (`isEnemyOnly` or unlinked from player inventory)
 * and never enters player inventory unless an explicit reward definition allows it.
 */
data class EnemyTurnCombatant(
  val enemyId: String,
  val displayName: String,
  val baseAttributes: AttributeSnapshot,
  val nativeMoves: List<CombatTurnAction.NativeEnemyMove>,
  val pointReserve: PointReserveState,
  val equippedJewelry: ChaosJewelryItem? = null,
  val currentHp: Int = baseAttributes.hp,
  val isBoss: Boolean = false,
  val actionsRemainingThisTurn: Int = 1,
  val explicitRewardDropItemId: String? = null, // null -> enemy gear never enters player inventory
) {
  init {
    require(enemyId.isNotBlank()) { "enemyId must not be blank." }
    require(nativeMoves.isNotEmpty()) { "Enemy $enemyId must have at least one native move." }
  }

  val resolvedJewelryBonuses: ResolvedChaosJewelryBonuses?
    get() = equippedJewelry?.let { ChaosJewelryEngine.evaluateBonuses(it, baseAttributes) }

  val effectiveAttributes: AttributeSnapshot
    get() = ChaosJewelryEngine.applyJewelryAttributes(baseAttributes, equippedJewelry)

  val activeChaosMove: ChaosMoveDefinition?
    get() = resolvedJewelryBonuses?.grantedChaosMove

  val maxHp: Int
    get() = effectiveAttributes.hp

  fun resetForNewTurn(): EnemyTurnCombatant = copy(
    actionsRemainingThisTurn = 1,
    pointReserve = CharacterProgressionEngine.recoverPoints(pointReserve),
  )
}

sealed interface TurnExecutionResult<out T> {
  data class Executed<T>(
    val updatedActor: T,
    val action: CombatTurnAction,
    val primaryMagnitude: Int,
    val turnConsumed: Boolean = true,
  ) : TurnExecutionResult<T>

  data class TurnAlreadyConsumed<T>(val actorId: String) : TurnExecutionResult<T>
  data class ActionUnavailable<T>(val actorId: String, val reason: String) : TurnExecutionResult<T>
  data class InsufficientPoints<T>(val actorId: String, val required: Int, val available: Int) : TurnExecutionResult<T>
}

/**
 * Pure-Kotlin turn-economy and action-resolution engine for Chaos Moves on both
 * player heroes and enemies.
 *
 * Guarantees:
 * - Preserves all 3 native character moves (`STANDARD_1`, `STANDARD_2`, `ULTIMATE`).
 * - Grants the equipped Chaos Move ONLY while its Chaos Jewelry is equipped.
 * - Immediately revokes the Chaos Move upon unequip/replace.
 * - Using a Chaos Move consumes the actor's normal turn (`actionsRemainingThisTurn`: 1 -> 0)
 *   for both heroes and enemies — zero free actions or turn-economy bypasses.
 */
object ChaosCombatTurnEngine {

  /**
   * Lists all currently accessible combat actions for [hero]:
   * always the 3 native moves, plus the 4th [CombatTurnAction.EquippedChaosMove] ONLY when jewelry is equipped.
   */
  fun availableActionsForHero(hero: HeroTurnCombatant): List<CombatTurnAction> {
    val native = hero.progressionConfig.moves.map { move ->
      val lv = hero.progressionState.moveStates[move.slot]?.upgradeLevel ?: 1
      CombatTurnAction.NativeCharacterMove(move = move, upgradeLevel = lv)
    }
    val jewelry = hero.equippedJewelry
    val chaosMove = hero.activeChaosMove
    return if (jewelry != null && chaosMove != null) {
      native + CombatTurnAction.EquippedChaosMove(
        sourceJewelryId = jewelry.id,
        sourceJewelryLevel = jewelry.level,
        chaosMove = chaosMove,
      )
    } else {
      native
    }
  }

  /**
   * Lists all currently accessible combat actions for [enemy]:
   * native enemy moves plus its equipped [CombatTurnAction.EquippedChaosMove] when equipped.
   */
  fun availableActionsForEnemy(enemy: EnemyTurnCombatant): List<CombatTurnAction> {
    val jewelry = enemy.equippedJewelry
    val chaosMove = enemy.activeChaosMove
    return if (jewelry != null && chaosMove != null) {
      enemy.nativeMoves + CombatTurnAction.EquippedChaosMove(
        sourceJewelryId = jewelry.id,
        sourceJewelryLevel = jewelry.level,
        chaosMove = chaosMove,
      )
    } else {
      enemy.nativeMoves
    }
  }

  /**
   * Executes one selected action for a player hero, consuming exactly 1 normal turn and
   * spending individual points from the hero's [PointReserveState].
   */
  fun executeHeroAction(
    hero: HeroTurnCombatant,
    actionId: String,
  ): TurnExecutionResult<HeroTurnCombatant> {
    if (hero.actionsRemainingThisTurn <= 0) {
      return TurnExecutionResult.TurnAlreadyConsumed(hero.characterId)
    }
    val action = availableActionsForHero(hero).firstOrNull { it.actionId == actionId }
      ?: return TurnExecutionResult.ActionUnavailable(
        hero.characterId,
        "Action '$actionId' is not currently available for ${hero.characterId}.",
      )

    val nextReserve = CharacterProgressionEngine.spendPoints(hero.progressionState.pointReserve, action.pointCost)
      ?: return TurnExecutionResult.InsufficientPoints(
        actorId = hero.characterId,
        required = action.pointCost,
        available = hero.progressionState.pointReserve.currentPoints,
      )

    val bonuses = hero.resolvedJewelryBonuses
    val magnitude = computeActionMagnitude(
      action = action,
      effectiveAttributes = hero.effectiveAttributes,
      jewelryBonuses = bonuses,
      currentHp = hero.currentHp,
      maxHp = hero.effectiveAttributes.hp,
    )

    val updatedHero = hero.copy(
      actionsRemainingThisTurn = (hero.actionsRemainingThisTurn - action.turnCost).coerceAtLeast(0),
      progressionState = hero.progressionState.copy(pointReserve = nextReserve),
    )
    return TurnExecutionResult.Executed(
      updatedActor = updatedHero,
      action = action,
      primaryMagnitude = magnitude,
      turnConsumed = true,
    )
  }

  /**
   * Executes one selected action for an enemy, consuming exactly 1 normal turn and
   * spending from the enemy's [PointReserveState].
   */
  fun executeEnemyAction(
    enemy: EnemyTurnCombatant,
    actionId: String,
  ): TurnExecutionResult<EnemyTurnCombatant> {
    if (enemy.actionsRemainingThisTurn <= 0) {
      return TurnExecutionResult.TurnAlreadyConsumed(enemy.enemyId)
    }
    val action = availableActionsForEnemy(enemy).firstOrNull { it.actionId == actionId }
      ?: return TurnExecutionResult.ActionUnavailable(
        enemy.enemyId,
        "Enemy action '$actionId' is not currently available for ${enemy.enemyId}.",
      )

    val nextReserve = CharacterProgressionEngine.spendPoints(enemy.pointReserve, action.pointCost)
      ?: return TurnExecutionResult.InsufficientPoints(
        actorId = enemy.enemyId,
        required = action.pointCost,
        available = enemy.pointReserve.currentPoints,
      )

    val magnitude = computeActionMagnitude(
      action = action,
      effectiveAttributes = enemy.effectiveAttributes,
      jewelryBonuses = enemy.resolvedJewelryBonuses,
      currentHp = enemy.currentHp,
      maxHp = enemy.maxHp,
    )

    val updatedEnemy = enemy.copy(
      actionsRemainingThisTurn = (enemy.actionsRemainingThisTurn - action.turnCost).coerceAtLeast(0),
      pointReserve = nextReserve,
    )
    return TurnExecutionResult.Executed(
      updatedActor = updatedEnemy,
      action = action,
      primaryMagnitude = magnitude,
      turnConsumed = true,
    )
  }

  /**
   * Deterministic Enemy AI decision engine that evaluates both native moves and any
   * equipped Chaos Jewelry move, choosing the highest-value affordable action for the
   * enemy's current battlefield situation without ever granting extra free actions.
   */
  fun selectEnemyAiAction(
    enemy: EnemyTurnCombatant,
    alivePlayerCount: Int = 3,
  ): CombatTurnAction {
    val affordable = availableActionsForEnemy(enemy).filter {
      enemy.pointReserve.currentPoints >= it.pointCost
    }
    if (affordable.isEmpty()) return enemy.nativeMoves.first()

    val hpFraction = enemy.currentHp.toFloat() / enemy.maxHp.coerceAtLeast(1).toFloat()

    return affordable.maxBy { action ->
      when (action) {
        is CombatTurnAction.EquippedChaosMove -> {
          val mag = computeActionMagnitude(
            action = action,
            effectiveAttributes = enemy.effectiveAttributes,
            jewelryBonuses = enemy.resolvedJewelryBonuses,
            currentHp = enemy.currentHp,
            maxHp = enemy.maxHp,
          ).toFloat()
          val tacticalWeight = when (action.chaosMove.category) {
            ChaosMoveCategory.DEFENSIVE_SUPPORT -> if (hpFraction < 0.55f) 1.55f else 0.85f
            ChaosMoveCategory.SPECIAL_POWER_CONTROL -> if (alivePlayerCount >= 2) 1.35f else 1.15f
            ChaosMoveCategory.OFFENSIVE_CHAOS -> if (hpFraction >= 0.40f) 1.30f else 1.10f
            ChaosMoveCategory.PRECISION_TACTICAL -> 1.22f
            ChaosMoveCategory.MOBILITY_ENERGY -> if (enemy.pointReserve.currentPoints <= 4) 1.30f else 1.05f
          }
          mag * tacticalWeight
        }

        is CombatTurnAction.NativeEnemyMove -> {
          val baseMag = computeActionMagnitude(
            action = action,
            effectiveAttributes = enemy.effectiveAttributes,
            jewelryBonuses = enemy.resolvedJewelryBonuses,
            currentHp = enemy.currentHp,
            maxHp = enemy.maxHp,
          ).toFloat()
          baseMag
        }

        is CombatTurnAction.NativeCharacterMove -> 0f
      }
    }
  }

  /**
   * Resolves player-lootable jewelry IDs upon defeating [enemy].
   * Strictly returns null unless [EnemyTurnCombatant.explicitRewardDropItemId] is configured,
   * guaranteeing enemy equipment never leaks accidentally into player inventory.
   */
  fun resolveDefeatJewelryDropId(enemy: EnemyTurnCombatant): String? {
    val dropId = enemy.explicitRewardDropItemId ?: return null
    val equipped = enemy.equippedJewelry
    if (equipped != null && equipped.id == dropId && equipped.isEnemyOnly) return null
    return dropId
  }

  fun computeActionMagnitude(
    action: CombatTurnAction,
    effectiveAttributes: AttributeSnapshot,
    jewelryBonuses: ResolvedChaosJewelryBonuses?,
    currentHp: Int,
    maxHp: Int,
  ): Int {
    val offensiveBonusMult = 1f + ((jewelryBonuses?.damageBonusPercent ?: 0f) / 100f)
    val lowHpResolveMult = if (
      jewelryBonuses != null &&
      jewelryBonuses.lowHpResolveDamagePercent > 0f &&
      currentHp.toFloat() / maxHp.coerceAtLeast(1).toFloat() < 0.45f
    ) {
      1f + (jewelryBonuses.lowHpResolveDamagePercent / 100f)
    } else {
      1f
    }

    val raw = when (action) {
      is CombatTurnAction.NativeCharacterMove -> {
        val primary = action.move.effects.first()
        val base = CharacterProgressionEngine.computeEffectMagnitude(primary, effectiveAttributes, action.upgradeLevel)
        val isOffensive = primary.effectType == MoveEffectType.PHYSICAL_DAMAGE ||
          primary.effectType == MoveEffectType.SPECIAL_DAMAGE
        if (isOffensive) base * offensiveBonusMult * lowHpResolveMult else base
      }

      is CombatTurnAction.EquippedChaosMove -> {
        val primary = action.chaosMove.effects.first()
        val base = CharacterProgressionEngine.computeEffectMagnitude(primary, effectiveAttributes, action.sourceJewelryLevel)
        val isOffensive = primary.effectType == MoveEffectType.PHYSICAL_DAMAGE ||
          primary.effectType == MoveEffectType.SPECIAL_DAMAGE
        if (isOffensive) base * offensiveBonusMult * lowHpResolveMult else base
      }

      is CombatTurnAction.NativeEnemyMove -> {
        (action.basePower + effectiveAttributes.atk * 0.65f) * offensiveBonusMult * lowHpResolveMult
      }
    }
    return raw.roundToInt().coerceAtLeast(1)
  }

  /**
   * Helper confirming a hero preserves all 3 native move slots regardless of equipment state.
   */
  fun nativeSlotsPreserved(hero: HeroTurnCombatant): Boolean {
    val nativeSlots = availableActionsForHero(hero)
      .filterIsInstance<CombatTurnAction.NativeCharacterMove>()
      .map { it.move.slot }
      .toSet()
    return nativeSlots == setOf(MoveSlot.STANDARD_1, MoveSlot.STANDARD_2, MoveSlot.ULTIMATE)
  }
}
