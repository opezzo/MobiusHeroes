package com.example.domain.model

import com.example.domain.jewelry.ChaosJewelryItem
import com.example.domain.jewelry.OldKingdomTempleRewardState

/**
 * The seven canonical Chaos Emerald colors shared across consumable Essence
 * and non-consumable Physical Chaos Emerald equipment.
 */
enum class ChaosEmeraldColor(
  val essenceId: String,
  val emeraldItemId: String,
  val colorName: String,
  val shortLabel: String,
  val essenceDisplayName: String,
  val emeraldDisplayName: String,
  val accentColorHex: Long,
  val auraSecondaryHex: Long,
  val defaultSourceHint: String,
) {
  GREEN(
    essenceId = "essence_green",
    emeraldItemId = "emerald_green",
    colorName = "Green",
    shortLabel = "GRN",
    essenceDisplayName = "Green Chaos Essence",
    emeraldDisplayName = "Green Chaos Emerald",
    accentColorHex = 0xFF00B86B,
    auraSecondaryHex = 0xFF2AF598,
    defaultSourceHint = "Frontier Coast stages & Coastal Idle runs",
  ),
  RED(
    essenceId = "essence_red",
    emeraldItemId = "emerald_red",
    colorName = "Red",
    shortLabel = "RED",
    essenceDisplayName = "Red Chaos Essence",
    emeraldDisplayName = "Red Chaos Emerald",
    accentColorHex = 0xFFFF2E4C,
    auraSecondaryHex = 0xFFFF7A59,
    defaultSourceHint = "Coastal Challenges, Bosses & Industrial sectors",
  ),
  BLUE(
    essenceId = "essence_blue",
    emeraldItemId = "emerald_blue",
    colorName = "Blue",
    shortLabel = "BLU",
    essenceDisplayName = "Blue Chaos Essence",
    emeraldDisplayName = "Blue Chaos Emerald",
    accentColorHex = 0xFF0077FF,
    auraSecondaryHex = 0xFF29E3FF,
    defaultSourceHint = "Frontier Coast missions & Exploration nodes",
  ),
  YELLOW(
    essenceId = "essence_yellow",
    emeraldItemId = "emerald_yellow",
    colorName = "Yellow",
    shortLabel = "YLW",
    essenceDisplayName = "Yellow Chaos Essence",
    emeraldDisplayName = "Yellow Chaos Emerald",
    accentColorHex = 0xFFE89B00,
    auraSecondaryHex = 0xFFFFDF5D,
    defaultSourceHint = "High Ridge Path & Aerial Challenges",
  ),
  PURPLE(
    essenceId = "essence_purple",
    emeraldItemId = "emerald_purple",
    colorName = "Purple",
    shortLabel = "PRP",
    essenceDisplayName = "Purple Chaos Essence",
    emeraldDisplayName = "Purple Chaos Emerald",
    accentColorHex = 0xFF7B4DFF,
    auraSecondaryHex = 0xFFC19EFF,
    defaultSourceHint = "Ancient Monoliths missions & Emerald Trials",
  ),
  CYAN(
    essenceId = "essence_cyan",
    emeraldItemId = "emerald_cyan",
    colorName = "Cyan",
    shortLabel = "CYN",
    essenceDisplayName = "Cyan Chaos Essence",
    emeraldDisplayName = "Cyan Chaos Emerald",
    accentColorHex = 0xFF00A3C4,
    auraSecondaryHex = 0xFF5CEBFF,
    defaultSourceHint = "Ancient Monoliths exploration & Ruins Idle runs",
  ),
  WHITE(
    essenceId = "essence_white",
    emeraldItemId = "emerald_white",
    colorName = "White",
    shortLabel = "WHT",
    essenceDisplayName = "White Chaos Essence",
    emeraldDisplayName = "White Chaos Emerald",
    accentColorHex = 0xFF6B82A6,
    auraSecondaryHex = 0xFFDCEBFF,
    defaultSourceHint = "Zone Bosses & Frontier Emerald Trials",
  ),
  ;

  companion object {
    fun fromEssenceId(id: String): ChaosEmeraldColor? =
      entries.firstOrNull { it.essenceId == id }

    fun fromEmeraldItemId(id: String): ChaosEmeraldColor? =
      entries.firstOrNull { it.emeraldItemId == id }
  }
}

/**
 * Metadata describing a consumable Chaos Emerald Essence type and where players
 * find it across Planet Mobius gameplay activities.
 */
data class EssenceTypeDefinition(
  val color: ChaosEmeraldColor,
  val essenceId: String = color.essenceId,
  val displayName: String = color.essenceDisplayName,
  val description: String,
  val gameplaySources: List<String>,
  val associatedZoneIds: List<String>,
  val associatedActivityIds: List<String>,
)

/**
 * Gameplay source category for acquiring Chaos Emerald Essence or Held Equipment.
 */
enum class GameplayRewardSourceKind(val label: String) {
  STAGE_CLEAR("Stage Clear"),
  EXPLORATION_NODE("Exploration"),
  MISSION_REWARD("Mission"),
  IDLE_RUN("Idle Run"),
  EMERALD_TRIAL("Emerald Trial"),
}

/**
 * Deterministic reward grant definition preventing duplicate claims of one-time grants.
 */
data class GameplayRewardGrant(
  val grantId: String,
  val title: String,
  val sourceKind: GameplayRewardSourceKind,
  val associatedLocationId: String,
  val essenceRewards: Map<ChaosEmeraldColor, Int> = emptyMap(),
  val heldItemRewards: Map<String, Int> = emptyMap(),
  val isRepeatable: Boolean = false,
)

/**
 * Reusable character Chaos Emerald affinity model.
 * Unconfirmed characters must remain explicitly pending rather than guessing a color.
 */
data class CharacterAffinityState(
  val preferredEssenceColor: ChaosEmeraldColor?,
  val isPending: Boolean,
  val statusLabel: String,
  val affinitySummary: String,
) {
  companion object {
    fun confirmed(color: ChaosEmeraldColor, note: String = "Preferred ${color.colorName} Essence"): CharacterAffinityState =
      CharacterAffinityState(
        preferredEssenceColor = color,
        isPending = false,
        statusLabel = "Preferred: ${color.colorName}",
        affinitySummary = note,
      )

    fun pending(note: String = "Preferred Emerald color undetermined"): CharacterAffinityState =
      CharacterAffinityState(
        preferredEssenceColor = null,
        isPending = true,
        statusLabel = "Affinity Pending",
        affinitySummary = note,
      )
  }
}

/**
 * Extensible category classification for held equipment items.
 */
enum class EquipmentCategory(val label: String) {
  PHYSICAL_CHAOS_EMERALD("Chaos Emerald"),
  CHAOS_JEWELRY("Chaos Jewelry"),
  SUPPORT_RELIC("Relic"),
  COMBAT_CHARM("Charm"),
}

/**
 * Visual aura specification attached to a Chaos Emerald or compatible held item.
 */
data class EmeraldAuraSpec(
  val emeraldColor: ChaosEmeraldColor?,
  val primaryColorHex: Long,
  val secondaryColorHex: Long,
  val intensity: Float = 1f,
  val auraEffectId: String = "standard_emerald_aura",
)

/**
 * Data-driven move enhancement unlocked when a specific character equips a matching item/Emerald.
 */
data class MoveInteractionOverride(
  val targetMoveId: String,
  val enhancedMoveName: String,
  val enhancedDescription: String,
  val powerBonusPercent: Int,
  val presentationTag: String,
  val auraEffectId: String,
)

/**
 * Data-driven interaction rule describing how a specific character resonates with
 * a held Chaos Emerald (without hardcoding character logic inside UI or renderers).
 */
data class CharacterEmeraldInteractionRule(
  val ruleId: String,
  val characterId: String,
  val emeraldColor: ChaosEmeraldColor,
  val summaryTitle: String,
  val summaryDescription: String,
  val flatPowerBonus: Int = 0,
  val attributeBonuses: AttributeSnapshot = AttributeSnapshot(0, 0, 0, 0, 0, 0, 0, 0),
  val auraOverride: EmeraldAuraSpec? = null,
  val moveOverride: MoveInteractionOverride? = null,
)

/**
 * Eligibility rules for held equipment items.
 */
data class EquipmentEligibility(
  val allowedCharacterIds: Set<String>? = null, // null = usable by all characters
  val minimumCharacterLevel: Int = 1,
)

/**
 * Extensible held equipment item definition. One item may be equipped in a character's single held slot.
 */
data class HeldEquipmentItem(
  val id: String,
  val name: String,
  val description: String,
  val category: EquipmentCategory,
  val emeraldColor: ChaosEmeraldColor? = null,
  val isConsumable: Boolean = false,
  val powerBonus: Int = 0,
  val attributeBonuses: AttributeSnapshot = AttributeSnapshot(0, 0, 0, 0, 0, 0, 0, 0),
  val auraSpec: EmeraldAuraSpec? = null,
  val interactionRules: List<CharacterEmeraldInteractionRule> = emptyList(),
  val eligibility: EquipmentEligibility = EquipmentEligibility(),
  val acquisitionSource: String,
  val isPlaceholder: Boolean = false,
) {
  init {
    require(!isConsumable) {
      "Held equipment item $id cannot be flagged as consumable."
    }
  }

  fun interactionFor(characterId: String): CharacterEmeraldInteractionRule? =
    interactionRules.firstOrNull { it.characterId == characterId }

  fun effectiveAuraFor(characterId: String): EmeraldAuraSpec? =
    interactionFor(characterId)?.auraOverride ?: auraSpec
}

/**
 * Resolved move presentation incorporating any active held-item / Emerald interaction override.
 */
data class ResolvedMoveView(
  val baseMove: MoveDefinition,
  val displayName: String,
  val displayDescription: String,
  val powerBonusPercent: Int,
  val activeInteractionSummary: String? = null,
  val isEnhanced: Boolean = false,
  val enhancedPresentationTag: String? = null,
)

/**
 * Persistent state snapshot covering Phase 6A essence/equipment and Phase 6B idle operations.
 */
data class PersistentMobiusState(
  val version: Int = CURRENT_SCHEMA_VERSION,
  val goldRings: Int,
  val chaosShards: Int,
  val essenceInventory: Map<ChaosEmeraldColor, Int>,
  val materialInventory: Map<String, Int>,
  val heldItemInventory: Map<String, Int>,
  val equippedItemByCharacter: Map<String, String>,
  val characterAffinities: Map<String, CharacterAffinityState>,
  val acquiredGrantIds: Set<String>,
  val claimedMissionRewardIds: Set<String>,
  val purchasedShopListingIds: Set<String>,
  val unlockedCharacterIds: Set<String>,
  val completedLevelIds: Set<String>,
  val unlockedLevelIds: Set<String>,
  val completedZoneIds: Set<String>,
  val deployedCharacterIds: List<String>,
  val favoriteCharacterId: String,
  val progressionCharacters: List<SerializableCharacterProgressionRecord>,
  val idleAssignments: Map<String, IdleAssignmentState> = emptyMap(),
  val processedIdleClaimTokens: Set<String> = emptySet(),
  val idleLastSavedEpochMillis: Long = 0L,
  val processedShopTransactionTokens: Set<String> = emptySet(),
  val completedAreaIds: Set<String> = emptySet(),
  val unlockedSubZoneIds: Set<String> = emptySet(),
  val completedSubZoneIds: Set<String> = emptySet(),
  val chaosJewelryInventory: List<ChaosJewelryItem> = emptyList(),
  val oldKingdomRewardState: OldKingdomTempleRewardState = OldKingdomTempleRewardState(),
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 3
  }
}
