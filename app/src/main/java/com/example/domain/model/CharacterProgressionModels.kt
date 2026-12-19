package com.example.domain.model

/**
 * The eight canonical character attributes for Mobius Heroes.
 * Note: There is intentionally NO Speed attribute in this system.
 */
enum class CharacterAttribute(
  val displayName: String,
  val shortCode: String,
  val isDefining: Boolean,
  val influencedBy: DefiningAttribute? = null,
) {
  HP("HP", "HP", isDefining = false, influencedBy = DefiningAttribute.FORTITUDE),
  ATK("ATK", "ATK", isDefining = false, influencedBy = DefiningAttribute.COURAGE),
  SPECIAL("Special", "SPC", isDefining = false, influencedBy = DefiningAttribute.WISDOM),
  DEF("DEF", "DEF", isDefining = false, influencedBy = DefiningAttribute.COURAGE),
  COUNTER("Counter", "CTR", isDefining = false, influencedBy = DefiningAttribute.WISDOM),
  WISDOM("Wisdom", "WIS", isDefining = true),
  COURAGE("Courage", "CRG", isDefining = true),
  FORTITUDE("Fortitude", "FRT", isDefining = true),
}

/**
 * The three defining attributes that govern derived stats and combat/revival systems.
 */
enum class DefiningAttribute(
  val displayName: String,
  val attribute: CharacterAttribute,
  val influencesSummary: String,
  val colorHex: Long,
) {
  FORTITUDE(
    displayName = "Fortitude",
    attribute = CharacterAttribute.FORTITUDE,
    influencesSummary = "HP · Post-battle revival time · In-battle Motivation req.",
    colorHex = 0xFF00B86B,
  ),
  WISDOM(
    displayName = "Wisdom",
    attribute = CharacterAttribute.WISDOM,
    influencesSummary = "Special · Counter",
    colorHex = 0xFF0077FF,
  ),
  COURAGE(
    displayName = "Courage",
    attribute = CharacterAttribute.COURAGE,
    influencesSummary = "ATK · DEF",
    colorHex = 0xFFFF3B5C,
  ),
}

/**
 * Explicit data representation of an attribute relationship rule.
 */
data class AttributeRelationship(
  val source: DefiningAttribute,
  val targetLabel: String,
  val targetAttribute: CharacterAttribute? = null,
)

/**
 * Canonical relationships linking Fortitude, Wisdom, and Courage to stats and revival.
 */
object AttributeRelationships {
  val all: List<AttributeRelationship> = listOf(
    AttributeRelationship(DefiningAttribute.FORTITUDE, "HP", CharacterAttribute.HP),
    AttributeRelationship(DefiningAttribute.FORTITUDE, "Post-battle revival time"),
    AttributeRelationship(DefiningAttribute.FORTITUDE, "In-battle Motivation requirement"),
    AttributeRelationship(DefiningAttribute.WISDOM, "Special", CharacterAttribute.SPECIAL),
    AttributeRelationship(DefiningAttribute.WISDOM, "Counter", CharacterAttribute.COUNTER),
    AttributeRelationship(DefiningAttribute.COURAGE, "ATK", CharacterAttribute.ATK),
    AttributeRelationship(DefiningAttribute.COURAGE, "DEF", CharacterAttribute.DEF),
  )

  fun forDefining(defining: DefiningAttribute): List<AttributeRelationship> =
    all.filter { it.source == defining }
}

/**
 * Computed snapshot of all eight character attributes at a specific level.
 */
data class AttributeSnapshot(
  val hp: Int,
  val atk: Int,
  val special: Int,
  val def: Int,
  val counter: Int,
  val wisdom: Int,
  val courage: Int,
  val fortitude: Int,
) {
  operator fun get(attribute: CharacterAttribute): Int = when (attribute) {
    CharacterAttribute.HP -> hp
    CharacterAttribute.ATK -> atk
    CharacterAttribute.SPECIAL -> special
    CharacterAttribute.DEF -> def
    CharacterAttribute.COUNTER -> counter
    CharacterAttribute.WISDOM -> wisdom
    CharacterAttribute.COURAGE -> courage
    CharacterAttribute.FORTITUDE -> fortitude
  }

  operator fun get(defining: DefiningAttribute): Int = get(defining.attribute)

  fun asOrderedMap(): Map<CharacterAttribute, Int> = linkedMapOf(
    CharacterAttribute.HP to hp,
    CharacterAttribute.ATK to atk,
    CharacterAttribute.SPECIAL to special,
    CharacterAttribute.DEF to def,
    CharacterAttribute.COUNTER to counter,
    CharacterAttribute.WISDOM to wisdom,
    CharacterAttribute.COURAGE to courage,
    CharacterAttribute.FORTITUDE to fortitude,
  )
}

/**
 * Configurable stat growth curve per character.
 * Values remain intentionally tunable until final balance curves are approved.
 */
data class AttributeGrowthConfig(
  val baseAttributes: AttributeSnapshot,
  val perLevelGrowth: AttributeSnapshot,
  // Configurable influence multipliers mapping defining stats to derived stats
  val fortitudeToHpFactor: Float,
  val wisdomToSpecialFactor: Float,
  val wisdomToCounterFactor: Float,
  val courageToAtkFactor: Float,
  val courageToDefFactor: Float,
  val isConfigurablePlaceholder: Boolean = true,
)

/**
 * Every character has exactly three individual moves.
 */
enum class MoveSlot(val label: String, val shortLabel: String) {
  STANDARD_1("Standard Move 1", "M1"),
  STANDARD_2("Standard Move 2", "M2"),
  ULTIMATE("Ultimate", "ULT"),
}

/**
 * Flexible target categories supported across all moves.
 */
enum class MoveTargetCategory(val label: String) {
  SELF("Self"),
  SINGLE_ALLY("Single Ally"),
  MULTIPLE_ALLIES("Multiple Allies"),
  SINGLE_ENEMY("Single Enemy"),
  MULTIPLE_ENEMIES("Multiple Enemies"),
  BATTLEFIELD_WIDE("Battlefield-Wide"),
}

/**
 * Broad move effect archetypes (moves are NOT restricted to damage).
 */
enum class MoveEffectType(val label: String) {
  PHYSICAL_DAMAGE("Physical Damage"),
  SPECIAL_DAMAGE("Special Damage"),
  HEALING("Healing"),
  SHIELDING("Shielding"),
  BUFF("Buff"),
  DEBUFF("Debuff"),
  STATUS_EFFECT("Status Effect"),
  CLEANSE("Cleanse"),
  POINT_MANIPULATION("Point Manipulation"),
  PROTECTION("Protection"),
  REPOSITIONING("Repositioning"),
  SELF_ENHANCEMENT("Self-Enhancement"),
  BATTLEFIELD_MANIPULATION("Battlefield"),
}

/**
 * Individual effect component inside a move.
 * A single move can combine multiple effects, each scaling with its own defining attribute.
 */
data class MoveEffectScaling(
  val effectId: String,
  val label: String,
  val effectType: MoveEffectType,
  val scalingAttribute: DefiningAttribute?,
  val baseValue: Float,
  val attributeMultiplier: Float,
  val upgradeBonusPerLevel: Float,
  val isConfigurablePlaceholder: Boolean = true,
)

/**
 * Configurable upgrade rules for one move.
 * Max level, costs, and requirements stay configurable and are NOT finalized here.
 */
data class MoveUpgradeConfig(
  val maxUpgradeLevel: Int?, // null = uncapped until final cap is decided
  val materialCostsPerLevel: Map<String, Int>,
  val goldRingCostPerLevel: Int = 0,
  val costGrowthMultiplier: Float = 1f,
  val isConfigurablePlaceholder: Boolean = true,
)

/**
 * Single configurable passive option belonging to one specific move.
 * Every move holds exactly 5 unique passive options (never shared generic sets).
 */
data class MovePassiveDefinition(
  val id: String,
  val moveId: String,
  val slotIndex: Int, // 0..4
  val title: String,
  val summary: String,
  val compatibilityTag: String,
  val isPlaceholder: Boolean = true,
)

/**
 * Data-driven definition for one character move.
 */
data class MoveDefinition(
  val id: String,
  val characterId: String,
  val slot: MoveSlot,
  val name: String,
  val description: String,
  val targetCategory: MoveTargetCategory,
  val pointCost: Int,
  val effects: List<MoveEffectScaling>,
  val upgradeConfig: MoveUpgradeConfig,
  val passives: List<MovePassiveDefinition>,
  val isPlaceholder: Boolean = true,
) {
  init {
    require(passives.size == PASSIVES_PER_MOVE) {
      "Move $id must define exactly $PASSIVES_PER_MOVE unique passives (found ${passives.size})"
    }
    require(passives.map { it.id }.toSet().size == PASSIVES_PER_MOVE) {
      "Move $id must have unique passive IDs"
    }
    require(passives.all { it.moveId == id }) {
      "All passives for move $id must reference moveId=$id"
    }
  }

  companion object {
    const val PASSIVES_PER_MOVE = 5
  }
}

/**
 * Configurable individual character point reserve rules.
 * Strictly per-character (never a shared team point pool).
 */
data class PointReserveConfig(
  val baseMaxCapacity: Int,
  val capacityIncreasePerLevels: Int,
  val levelsPerCapacityStep: Int,
  val recoveryPerRound: Int,
  val critBonusPoints: Int,
  val specialConditionBonusPoints: Int,
  val isConfigurablePlaceholder: Boolean = true,
)

/**
 * Runtime individual point reserve state.
 */
data class PointReserveState(
  val currentPoints: Int,
  val maxCapacity: Int,
  val recoveryPerRound: Int,
)

/**
 * Configurable defeat & revival parameters.
 * Motivation thresholds and revival durations remain intentionally tunable.
 */
data class RevivalConfig(
  val baseMotivationRequired: Int,
  val fortitudeMotivationStep: Float,
  val basePostBattleSeconds: Int,
  val fortitudeSecondsReductionStep: Float,
  val minPostBattleSeconds: Int,
  val reviveHpFraction: Float = IN_BATTLE_REVIVE_HP_FRACTION,
  val isConfigurablePlaceholder: Boolean = true,
) {
  companion object {
    const val IN_BATTLE_REVIVE_HP_FRACTION = 0.5f
  }
}

/**
 * Tracks a character's in-battle defeat and Motivation revival progress.
 * Completely separate from post-battle revival timers.
 */
data class InBattleRevivalState(
  val isFallen: Boolean = false,
  val currentHp: Int = 0,
  val maxHp: Int = 0,
  val motivationAccumulated: Int = 0,
  val motivationRequired: Int = 0,
  val motivationContributions: Map<String, Int> = emptyMap(),
  val hasRevivedInBattle: Boolean = false,
)

/**
 * Tracks a character's post-battle revival timer when defeated at battle end.
 * Completely separate from in-battle Motivation.
 */
data class PostBattleRevivalState(
  val isAwaitingRevival: Boolean = false,
  val totalDurationSeconds: Int = 0,
  val remainingSeconds: Int = 0,
) {
  val isAvailable: Boolean get() = !isAwaitingRevival || remainingSeconds <= 0
}

/**
 * Gameplay-earnable move upgrade material sources (zero microtransactions).
 */
enum class MaterialSource(val label: String) {
  SHOP("In-Game Shop"),
  MISSION_REWARD("Mission Rewards"),
  IDLE_REWARD("Idle Rewards"),
}

data class UpgradeMaterial(
  val id: String,
  val name: String,
  val shortLabel: String,
  val description: String,
  val sources: List<MaterialSource>,
  val accentColorHex: Long,
  val isPlaceholder: Boolean = true,
)

/**
 * Deterministic mission reward bundle granting gameplay-only currencies and materials.
 */
data class MissionRewardBundle(
  val id: String,
  val stageCode: String,
  val title: String,
  val goldRings: Int,
  val chaosShards: Int,
  val materialRewards: Map<String, Int>,
  val isPlaceholder: Boolean = true,
)

/**
 * Complete data-driven progression configuration for one character.
 */
data class CharacterProgressionConfig(
  val characterId: String,
  val minLevel: Int = MIN_CHARACTER_LEVEL,
  val maxLevel: Int = MAX_CHARACTER_LEVEL,
  val growthConfig: AttributeGrowthConfig,
  val pointReserveConfig: PointReserveConfig,
  val revivalConfig: RevivalConfig,
  val moves: List<MoveDefinition>,
) {
  init {
    require(minLevel >= 1 && maxLevel >= minLevel) {
      "Invalid level bounds [$minLevel..$maxLevel] for $characterId"
    }
    require(moves.size == MOVES_PER_CHARACTER) {
      "Character $characterId must have exactly $MOVES_PER_CHARACTER moves (found ${moves.size})"
    }
    require(moves.map { it.slot }.toSet() == MoveSlot.entries.toSet()) {
      "Character $characterId must provide STANDARD_1, STANDARD_2, and ULTIMATE"
    }
  }

  fun moveForSlot(slot: MoveSlot): MoveDefinition = moves.first { it.slot == slot }

  companion object {
    const val MIN_CHARACTER_LEVEL = 1
    const val MAX_CHARACTER_LEVEL = 100
    const val MOVES_PER_CHARACTER = 3
  }
}

/**
 * Independent mutable progression state for a single move.
 */
data class CharacterMoveState(
  val moveId: String,
  val upgradeLevel: Int = 1,
  val selectedPassiveId: String,
)

/**
 * Per-character runtime progression & customization state.
 */
data class CharacterProgressionState(
  val characterId: String,
  val level: Int,
  val moveStates: Map<MoveSlot, CharacterMoveState>,
  val pointReserve: PointReserveState,
  val inBattleRevival: InBattleRevivalState,
  val postBattleRevival: PostBattleRevivalState = PostBattleRevivalState(),
)

/**
 * Save-architecture-compatible snapshot containing only stable IDs and primitives.
 * Ready for Room, DataStore, or Firestore serialization without refactoring UI or domain logic.
 */
data class SerializableCharacterProgressionRecord(
  val characterId: String,
  val level: Int,
  val moveUpgradeLevels: Map<String, Int>,
  val selectedPassiveIds: Map<String, String>,
  val currentPoints: Int,
  val postBattleRemainingSeconds: Int,
  val postBattleTotalSeconds: Int,
)

data class SerializableProgressionSnapshot(
  val version: Int = 1,
  val materialInventory: Map<String, Int>,
  val claimedMissionRewardIds: Set<String>,
  val characters: List<SerializableCharacterProgressionRecord>,
)
