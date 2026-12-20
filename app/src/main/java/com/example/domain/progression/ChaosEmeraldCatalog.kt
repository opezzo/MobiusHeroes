package com.example.domain.progression

import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterAffinityState
import com.example.domain.model.CharacterEmeraldInteractionRule
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.EssenceTypeDefinition
import com.example.domain.model.GameplayRewardGrant
import com.example.domain.model.GameplayRewardSourceKind
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.MoveInteractionOverride

/**
 * Authoritative catalog for:
 * - The seven Chaos Emerald Essence types & gameplay sources
 * - Confirmed character affinities (Sonic = Green, Shadow = Red) with all others pending
 * - The seven non-consumable Physical Chaos Emerald equipment items
 * - Data-driven character-Emerald interaction rules (Sonic + Green, Shadow + Red Chaos Control)
 */
object ChaosEmeraldCatalog {

  const val SONIC_CHARACTER_ID = "hero_slot_01"
  const val TAILS_CHARACTER_ID = "hero_slot_02"
  const val KNUCKLES_CHARACTER_ID = "hero_slot_03"
  const val SHADOW_CHARACTER_ID = "hero_shadow"
  const val SHADOW_MOVE_CHAOS_CONTROL_ID = "shadow_m2"

  const val AURA_EFFECT_STANDARD = "standard_emerald_aura"
  const val AURA_EFFECT_SONIC_GREEN = "sonic_green_resonance_aura"
  const val AURA_EFFECT_SHADOW_CHAOS_CONTROL = "chaos_control_crimson"

  const val RELIC_RING_MAGNET_CHARM_ID = "relic_ring_magnet_charm"
  const val RELIC_COASTAL_WIND_EMBLEM_ID = "relic_coastal_wind_emblem"
  const val RELIC_MONOLITH_FOCUS_CORE_ID = "relic_monolith_focus_core"
  const val RELIC_HARBOR_AEGIS_PLATE_ID = "relic_fortress_aegis_plate"

  fun getEssenceDefinitions(): List<EssenceTypeDefinition> = listOf(
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.GREEN,
      description = "Naturally aligned with Sonic. Distilled from Frontier Coast surges and windward trials.",
      gameplaySources = listOf(
        "Frontier Coast Act 1 & Act 2 clears",
        "Coastal Hills Idle runs",
        "Emerald Shrine & Archway Boss drops",
      ),
      associatedZoneIds = listOf("zone_1"),
      associatedActivityIds = listOf("z1_a1_frontier_coast", "z1_a2_emerald_coast_run", "env_coast"),
    ),
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.RED,
      description = "Naturally aligned with Shadow. Concentrates high-output kinetic and Chaos Control energy.",
      gameplaySources = listOf(
        "Frontier Coast Act 3 Boss & Industrial Coast runs",
        "Coastal Watch Challenge mission rewards",
        "High-intensity Combat Trials",
      ),
      associatedZoneIds = listOf("zone_1", "zone_3"),
      associatedActivityIds = listOf("z1_a3_frontier_coast", "z1_a3_harbor_fortress", "mission_rw_1_2", "env_industrial"),
    ),
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.BLUE,
      description = "Cool oceanic Chaos condensation gathered along coastal waterways and outpost missions.",
      gameplaySources = listOf(
        "Frontier Coast Act 1 & Act 2 clears",
        "Outpost Arrival mission rewards",
      ),
      associatedZoneIds = listOf("zone_1"),
      associatedActivityIds = listOf("z1_a1_frontier_coast", "mission_rw_1_1"),
    ),
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.YELLOW,
      description = "Sparkling upper-ridge essence condensed in aerial paths and high-elevation challenges.",
      gameplaySources = listOf(
        "Frontier Coast Act 2 & High Ridge exploration",
        "Hidden Grotto supply drops",
      ),
      associatedZoneIds = listOf("zone_1"),
      associatedActivityIds = listOf("z1_a2_frontier_coast", "z1_a2_emerald_coast_run", "n_1_3"),
    ),
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.PURPLE,
      description = "Resonant ruin-condensed essence linked to Ancient Monolith trials and hidden chambers.",
      gameplaySources = listOf(
        "Ancient Monoliths missions & Emerald Trials",
        "Secret Grid node discoveries",
      ),
      associatedZoneIds = listOf("zone_2", "zone_1"),
      associatedActivityIds = listOf("mission_rw_2_1", "n_2_t"),
    ),
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.CYAN,
      description = "Crisp prism essence extracted from Overgrown Ruins Idle expeditions and relay packs.",
      gameplaySources = listOf(
        "Overgrown Ruins Idle runs",
        "Monolith Relay mission packs",
      ),
      associatedZoneIds = listOf("zone_2"),
      associatedActivityIds = listOf("env_ruins", "mission_rw_2_1"),
    ),
    EssenceTypeDefinition(
      color = ChaosEmeraldColor.WHITE,
      description = "Pure harmonic Chaos essence awarded by major Zone Bosses and Archway Boss clears.",
      gameplaySources = listOf(
        "Frontier Coast Act 3 Boss clear",
        "Zone Boss & Archway Boss milestones",
      ),
      associatedZoneIds = listOf("zone_1", "zone_2"),
      associatedActivityIds = listOf("z1_a3_frontier_coast", "z1_a3_harbor_fortress", "n_1_4"),
    ),
  )

  /**
   * Confirmed canonical affinities and explicitly pending states for characters
   * whose preferred Emerald color has not yet been decided.
   */
  fun defaultAffinities(): Map<String, CharacterAffinityState> = mapOf(
    SONIC_CHARACTER_ID to CharacterAffinityState.confirmed(
      color = ChaosEmeraldColor.GREEN,
      note = "Natural Green Chaos Essence affinity · Resonance discount (-1 Essence per level) + enhanced Green Emerald aura",
    ),
    SHADOW_CHARACTER_ID to CharacterAffinityState.confirmed(
      color = ChaosEmeraldColor.RED,
      note = "Natural Red Chaos Essence affinity · Resonance discount (-1 Essence per level) + Red Emerald Chaos Control interaction",
    ),
    TAILS_CHARACTER_ID to CharacterAffinityState.pending("Preferred Emerald affinity not yet finalized · Accepts all 7 essence colors"),
    KNUCKLES_CHARACTER_ID to CharacterAffinityState.pending("Preferred Emerald affinity not yet finalized · Accepts all 7 essence colors"),
    "hero_slot_04" to CharacterAffinityState.pending("Preferred Emerald affinity not yet finalized · Accepts all 7 essence colors"),
    "hero_slot_05" to CharacterAffinityState.pending("Preferred Emerald affinity not yet finalized · Accepts all 7 essence colors"),
    "hero_slot_06" to CharacterAffinityState.pending("Preferred Emerald affinity not yet finalized · Accepts all 7 essence colors"),
  )

  fun defaultInitialEssenceInventory(): Map<ChaosEmeraldColor, Int> = mapOf(
    ChaosEmeraldColor.GREEN to 4,
    ChaosEmeraldColor.RED to 3,
    ChaosEmeraldColor.BLUE to 2,
    ChaosEmeraldColor.YELLOW to 1,
    ChaosEmeraldColor.PURPLE to 1,
    ChaosEmeraldColor.CYAN to 1,
    ChaosEmeraldColor.WHITE to 1,
  )

  /**
   * Data-driven character-Emerald interaction catalog.
   * Only explicitly approved interactions (Sonic+Green, Shadow+Red Chaos Control) are defined.
   */
  private val interactionRules: List<CharacterEmeraldInteractionRule> = listOf(
    CharacterEmeraldInteractionRule(
      ruleId = "interaction_sonic_green_emerald",
      characterId = SONIC_CHARACTER_ID,
      emeraldColor = ChaosEmeraldColor.GREEN,
      summaryTitle = "Sonic · Green Chaos Resonance",
      summaryDescription = "Natural Green affinity amplifies Sonic's Emerald aura intensity and grants +18 Resonance Power & agility boost.",
      flatPowerBonus = 18,
      attributeBonuses = AttributeSnapshot(
        hp = 20,
        atk = 6,
        special = 4,
        def = 3,
        counter = 5,
        wisdom = 2,
        courage = 4,
        fortitude = 2,
      ),
      auraOverride = EmeraldAuraSpec(
        emeraldColor = ChaosEmeraldColor.GREEN,
        primaryColorHex = ChaosEmeraldColor.GREEN.accentColorHex,
        secondaryColorHex = ChaosEmeraldColor.GREEN.auraSecondaryHex,
        intensity = 1.35f,
        auraEffectId = AURA_EFFECT_SONIC_GREEN,
      ),
      moveOverride = null,
    ),
    CharacterEmeraldInteractionRule(
      ruleId = "interaction_shadow_red_chaos_control",
      characterId = SHADOW_CHARACTER_ID,
      emeraldColor = ChaosEmeraldColor.RED,
      summaryTitle = "Shadow · Crimson Chaos Control",
      summaryDescription = "Red Chaos Emerald resonates with Shadow, surrounding him in a crimson Chaos aura and awakening Chaos Control (+35% potency & +22 Power).",
      flatPowerBonus = 22,
      attributeBonuses = AttributeSnapshot(
        hp = 16,
        atk = 5,
        special = 10,
        def = 3,
        counter = 6,
        wisdom = 6,
        courage = 4,
        fortitude = 2,
      ),
      auraOverride = EmeraldAuraSpec(
        emeraldColor = ChaosEmeraldColor.RED,
        primaryColorHex = ChaosEmeraldColor.RED.accentColorHex,
        secondaryColorHex = 0xFFFF2442,
        intensity = 1.55f,
        auraEffectId = AURA_EFFECT_SHADOW_CHAOS_CONTROL,
      ),
      moveOverride = MoveInteractionOverride(
        targetMoveId = SHADOW_MOVE_CHAOS_CONTROL_ID,
        enhancedMoveName = "Chaos Control [Red Emerald Awakened]",
        enhancedDescription = "Red Emerald resonance amplifies Shadow's spatial-temporal distortion — +35% Special & Control potency with crimson Chaos aura.",
        powerBonusPercent = 35,
        presentationTag = "CRIMSON AWAKENED",
        auraEffectId = AURA_EFFECT_SHADOW_CHAOS_CONTROL,
      ),
    ),
  )

  private val physicalEmeralds: List<HeldEquipmentItem> = ChaosEmeraldColor.entries.map { color ->
    val matchingRules = interactionRules.filter { it.emeraldColor == color }
    HeldEquipmentItem(
      id = color.emeraldItemId,
      name = color.emeraldDisplayName,
      description = when (color) {
        ChaosEmeraldColor.GREEN -> "A physical Green Chaos Emerald. Grants balanced Chaos power and emits a vivid green aura. Resonates naturally with Sonic."
        ChaosEmeraldColor.RED -> "A physical Red Chaos Emerald. Channels volatile Chaos output in a crimson aura. Resonates with Shadow's Chaos Control."
        else -> "A physical ${color.colorName} Chaos Emerald. Grants held Chaos power and surrounds any bearer in a ${color.colorName.lowercase()} energy aura."
      },
      category = EquipmentCategory.PHYSICAL_CHAOS_EMERALD,
      emeraldColor = color,
      isConsumable = false,
      powerBonus = 24,
      attributeBonuses = when (color) {
        ChaosEmeraldColor.GREEN -> AttributeSnapshot(14, 4, 3, 2, 3, 1, 3, 2)
        ChaosEmeraldColor.RED -> AttributeSnapshot(12, 5, 5, 2, 2, 3, 3, 1)
        ChaosEmeraldColor.BLUE -> AttributeSnapshot(12, 2, 6, 3, 4, 4, 1, 2)
        ChaosEmeraldColor.YELLOW -> AttributeSnapshot(10, 4, 4, 2, 5, 2, 4, 1)
        ChaosEmeraldColor.PURPLE -> AttributeSnapshot(14, 2, 6, 4, 3, 4, 1, 3)
        ChaosEmeraldColor.CYAN -> AttributeSnapshot(12, 3, 5, 3, 4, 3, 2, 2)
        ChaosEmeraldColor.WHITE -> AttributeSnapshot(18, 4, 4, 4, 4, 3, 3, 3)
      },
      auraSpec = EmeraldAuraSpec(
        emeraldColor = color,
        primaryColorHex = color.accentColorHex,
        secondaryColorHex = color.auraSecondaryHex,
        intensity = 1f,
        auraEffectId = AURA_EFFECT_STANDARD,
      ),
      interactionRules = matchingRules,
      acquisitionSource = color.defaultSourceHint,
      isPlaceholder = false,
    )
  }

  private val supportEquipment: List<HeldEquipmentItem> = listOf(
    HeldEquipmentItem(
      id = RELIC_RING_MAGNET_CHARM_ID,
      name = "Ring Magnet Charm",
      description = "A lightweight kinetic charm that steadies sprint momentum and raises HP, ATK, and Courage.",
      category = EquipmentCategory.COMBAT_CHARM,
      emeraldColor = null,
      isConsumable = false,
      powerBonus = 12,
      attributeBonuses = AttributeSnapshot(hp = 8, atk = 4, special = 1, def = 1, counter = 2, wisdom = 1, courage = 4, fortitude = 1),
      auraSpec = null,
      interactionRules = emptyList(),
      acquisitionSource = "Gameplay Shop · Held Gear",
      isPlaceholder = false,
    ),
    HeldEquipmentItem(
      id = RELIC_COASTAL_WIND_EMBLEM_ID,
      name = "Coastal Wind Emblem",
      description = "Tuned along Frontier Coast updrafts to sharpen Counter reflexes and frontline durability.",
      category = EquipmentCategory.SUPPORT_RELIC,
      emeraldColor = null,
      isConsumable = false,
      powerBonus = 14,
      attributeBonuses = AttributeSnapshot(hp = 10, atk = 3, special = 2, def = 3, counter = 5, wisdom = 1, courage = 2, fortitude = 2),
      auraSpec = null,
      interactionRules = emptyList(),
      acquisitionSource = "Gameplay Shop · Held Gear",
      isPlaceholder = false,
    ),
    HeldEquipmentItem(
      id = RELIC_MONOLITH_FOCUS_CORE_ID,
      name = "Monolith Focus Core",
      description = "Ruin-etched resonator infused with Chaos Essence to amplify Special, Wisdom, and Fortitude.",
      category = EquipmentCategory.SUPPORT_RELIC,
      emeraldColor = null,
      isConsumable = false,
      powerBonus = 16,
      attributeBonuses = AttributeSnapshot(hp = 6, atk = 1, special = 6, def = 2, counter = 2, wisdom = 6, courage = 2, fortitude = 4),
      auraSpec = null,
      interactionRules = emptyList(),
      acquisitionSource = "Essence Craft · Held Gear",
      isPlaceholder = false,
    ),
    HeldEquipmentItem(
      id = RELIC_HARBOR_AEGIS_PLATE_ID,
      name = "Harbor Aegis Plate",
      description = "Reinforced tactical guard forged from harbor salvage for heavy DEF and Fortitude stability.",
      category = EquipmentCategory.COMBAT_CHARM,
      emeraldColor = null,
      isConsumable = false,
      powerBonus = 15,
      attributeBonuses = AttributeSnapshot(hp = 18, atk = 2, special = 0, def = 6, counter = 2, wisdom = 2, courage = 2, fortitude = 4),
      auraSpec = null,
      interactionRules = emptyList(),
      acquisitionSource = "Gameplay Shop · Held Gear",
      isPlaceholder = false,
    ),
  )

  private val allHeldEquipment: List<HeldEquipmentItem> = physicalEmeralds + supportEquipment
  private val itemsById: Map<String, HeldEquipmentItem> = allHeldEquipment.associateBy { it.id }

  fun getPhysicalEmeralds(): List<HeldEquipmentItem> = physicalEmeralds

  fun getSupportHeldEquipment(): List<HeldEquipmentItem> = supportEquipment

  fun getAllHeldEquipment(): List<HeldEquipmentItem> = allHeldEquipment

  fun getHeldEquipmentById(itemId: String): HeldEquipmentItem? = itemsById[itemId]

  /**
   * Initial unlocked held inventory earned from Frontier Coast prologue & Monolith expedition.
   * Remaining Emeralds (Blue, Yellow, Purple, Cyan, White) are unlocked via Frontier Coast acts & missions.
   */
  fun defaultInitialHeldInventory(): Map<String, Int> = mapOf(
    ChaosEmeraldColor.GREEN.emeraldItemId to 1,
    ChaosEmeraldColor.RED.emeraldItemId to 1,
  )

  fun stageClearRewardsForLevel(levelId: String): GameplayRewardGrant? = when (levelId) {
    "z1_a1_frontier_coast" -> GameplayRewardGrant(
      grantId = "stage_first_clear_z1_a1",
      title = "Frontier Coast Act 1 Clear",
      sourceKind = GameplayRewardSourceKind.STAGE_CLEAR,
      associatedLocationId = "frontier_coast",
      essenceRewards = mapOf(ChaosEmeraldColor.GREEN to 2, ChaosEmeraldColor.BLUE to 1),
      heldItemRewards = mapOf(ChaosEmeraldColor.BLUE.emeraldItemId to 1),
    )
    "z1_a2_frontier_coast", "z1_a2_emerald_coast_run" -> GameplayRewardGrant(
      grantId = "stage_first_clear_z1_a2",
      title = "Frontier Coast Act 2 Clear",
      sourceKind = GameplayRewardSourceKind.STAGE_CLEAR,
      associatedLocationId = "frontier_coast",
      essenceRewards = mapOf(ChaosEmeraldColor.GREEN to 2, ChaosEmeraldColor.YELLOW to 2),
      heldItemRewards = mapOf(ChaosEmeraldColor.YELLOW.emeraldItemId to 1),
    )
    "z1_a3_frontier_coast", "z1_a3_harbor_fortress" -> GameplayRewardGrant(
      grantId = "stage_first_clear_z1_a3",
      title = "Frontier Coast Act 3 Boss Clear",
      sourceKind = GameplayRewardSourceKind.STAGE_CLEAR,
      associatedLocationId = "frontier_coast",
      essenceRewards = mapOf(ChaosEmeraldColor.RED to 2, ChaosEmeraldColor.WHITE to 2),
      heldItemRewards = mapOf(ChaosEmeraldColor.WHITE.emeraldItemId to 1),
    )
    else -> null
  }

  fun stageReplayEssence(levelId: String): Map<ChaosEmeraldColor, Int> = when (levelId) {
    "z1_a1_frontier_coast" -> mapOf(ChaosEmeraldColor.GREEN to 1)
    "z1_a2_frontier_coast", "z1_a2_emerald_coast_run" -> mapOf(ChaosEmeraldColor.YELLOW to 1)
    "z1_a3_frontier_coast", "z1_a3_harbor_fortress" -> mapOf(ChaosEmeraldColor.RED to 1, ChaosEmeraldColor.WHITE to 1)
    else -> mapOf(ChaosEmeraldColor.GREEN to 1)
  }

  fun stageClearWalletRewards(levelId: String, isFirstClear: Boolean): com.example.domain.model.EconomyWallet =
    when (levelId) {
      "z1_a1_frontier_coast" -> if (isFirstClear) {
        com.example.domain.model.EconomyWallet(goldRings = 160, chaosShards = 8)
      } else {
        com.example.domain.model.EconomyWallet(goldRings = 65, chaosShards = 2)
      }
      "z1_a2_frontier_coast", "z1_a2_emerald_coast_run" -> if (isFirstClear) {
        com.example.domain.model.EconomyWallet(goldRings = 220, chaosShards = 10)
      } else {
        com.example.domain.model.EconomyWallet(goldRings = 85, chaosShards = 3)
      }
      "z1_a3_frontier_coast", "z1_a3_harbor_fortress" -> if (isFirstClear) {
        com.example.domain.model.EconomyWallet(goldRings = 320, chaosShards = 15)
      } else {
        com.example.domain.model.EconomyWallet(goldRings = 120, chaosShards = 5)
      }
      else -> com.example.domain.model.EconomyWallet(goldRings = 50, chaosShards = 2)
    }

  fun missionEssenceAndItemRewards(bundleId: String): Pair<Map<ChaosEmeraldColor, Int>, Map<String, Int>> = when (bundleId) {
    "mission_rw_1_1" -> mapOf(ChaosEmeraldColor.GREEN to 2, ChaosEmeraldColor.BLUE to 1) to emptyMap()
    "mission_rw_1_2" -> mapOf(ChaosEmeraldColor.RED to 2, ChaosEmeraldColor.YELLOW to 1) to mapOf(ChaosEmeraldColor.CYAN.emeraldItemId to 1)
    "mission_rw_2_1" -> mapOf(ChaosEmeraldColor.PURPLE to 2, ChaosEmeraldColor.CYAN to 2) to mapOf(ChaosEmeraldColor.PURPLE.emeraldItemId to 1)
    else -> emptyMap<ChaosEmeraldColor, Int>() to emptyMap()
  }

  fun idleEssenceForEnvironment(envId: String): Pair<ChaosEmeraldColor, Int> = when (envId) {
    "env_ruins" -> ChaosEmeraldColor.CYAN to 1
    "env_industrial" -> ChaosEmeraldColor.RED to 1
    else -> ChaosEmeraldColor.GREEN to 1
  }
}
