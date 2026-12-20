package com.example.domain.model

import androidx.annotation.DrawableRes

/**
 * Primary navigation destinations inside the main Mobius Heroes shell.
 */
enum class MainTab {
  TEAM,
  HEROES,
  IDLE,
}

/**
 * Subcategories inside the Idle tab.
 */
enum class IdleSubTab {
  BANNERS,
  FRIENDS,
  SHOP,
}

/**
 * Control mode for the Team tab full-screen running showcase.
 * Independent from Combat Deployment and Profile Favorite.
 */
enum class ShowcaseMode {
  ALL_UNLOCKED,
  CUSTOM,
}

/**
 * Foundational archetype tag for character placeholders (not finalized classes).
 */
enum class CharacterArchetype(val label: String) {
  SPEED_RUNNER("Speed Concept"),
  AERIAL_SUPPORT("Aerial Concept"),
  POWER_VANGUARD("Power Concept"),
  TECH_TACTICIAN("Tech Concept"),
  MYSTIC_CASTER("Chaos Concept"),
  RECON_STRIKER("Recon Concept"),
}

/**
 * Expressive chibi pixel-art placeholder silhouette traits used purely
 * to distinguish roster entries until finalized HD sprite sheets are approved.
 */
data class PlaceholderVisualStyle(
  val primaryColorHex: Long,
  val secondaryColorHex: Long,
  val accentColorHex: Long,
  val shoeColorHex: Long,
  val silhouetteTag: String,
  val bobSpeedMultiplier: Float = 1f,
)

/**
 * Scalable character model designed for a large expanding Mobius roster.
 * Placeholder fields are explicitly marked until launch roster decisions are finalized.
 */
data class HeroCharacter(
  val id: String,
  val codeLabel: String,
  val displayName: String,
  val isPlaceholder: Boolean = true,
  val isUnlocked: Boolean,
  val level: Int,
  val archetype: CharacterArchetype,
  val signatureTag: String,
  val traversalTag: String,
  val visualStyle: PlaceholderVisualStyle,
  val unlockRequirementLabel: String = "",
  val affinity: CharacterAffinityState = CharacterAffinityState.pending(),
)

/**
 * Side-scrolling environmental backdrop that unlocks through zone completion.
 * Shared across Team showcase, Idle Banners, and Stage Exploration/Combat.
 */
data class EnvironmentBackdrop(
  val id: String,
  val code: String,
  val name: String,
  val isPlaceholder: Boolean = true,
  val isUnlocked: Boolean,
  @DrawableRes val backdropResId: Int,
  val unlockZoneId: String,
  val atmosphereLabel: String,
  val rewardBiasLabel: String,
  val accentColorHex: Long,
  val groundTintHex: Long,
)

/**
 * The six conceptual faction ideologies defined in the foundational brief.
 * Final names, leaders, and territorial boundaries remain intentionally open.
 */
enum class FactionConcept(
  val id: String,
  val conceptTitle: String,
  val summary: String,
  val worldInfluenceNote: String,
  val colorHex: Long,
) {
  CHAOS_MOVEMENT(
    id = "faction_chaos",
    conceptTitle = "Chaos Movement (Concept A)",
    summary = "Seemingly peaceful movement worshipping Chaos; leadership holds hidden ambitions.",
    worldInfluenceNote = "Temples, public gatherings, quiet followers",
    colorHex = 0xFF2AF598,
  ),
  WORLD_GOVERNMENT(
    id = "faction_gov",
    conceptTitle = "World Government (Concept B)",
    summary = "Authoritarian coalition expanding across weakened islands to impose order.",
    worldInfluenceNote = "Checkpoints, occupation forces, patrol grids",
    colorHex = 0xFF3E8BFF,
  ),
  ROBOT_DOMINION(
    id = "faction_dominion",
    conceptTitle = "Robot Dominion (Concept C)",
    summary = "Former Eggman machines asserting robotic supremacy over organic Mobius.",
    worldInfluenceNote = "Refitted factories, autonomous defense arrays",
    colorHex = 0xFFFF5C77,
  ),
  MACHINE_LIBERATION(
    id = "faction_liberation",
    conceptTitle = "Machine Liberation (Concept D)",
    summary = "Former Eggman machines defending organic self-determination against dominion.",
    worldInfluenceNote = "Repurposed shields, civic defense outposts",
    colorHex = 0xFF29E3FF,
  ),
  UNITED_RESISTANCE(
    id = "faction_resistance",
    conceptTitle = "United Resistance (Concept E)",
    summary = "Diverse alliance opposing World Government rule with differing visions ahead.",
    worldInfluenceNote = "Community barricades, supply relays, safe havens",
    colorHex = 0xFFFFC93C,
  ),
  THE_UNKNOWN(
    id = "faction_unknown",
    conceptTitle = "The Unknown (Concept F)",
    summary = "Concealed organization interfering unpredictably across every conflict.",
    worldInfluenceNote = "Unexplained anomalies, concealed facilities",
    colorHex = 0xFF9E7BFF,
  ),
}

/**
 * Node types supported by the extensible grid-based Zone Exploration system.
 */
enum class ExplorationNodeType(val label: String) {
  STORY("Story"),
  CINEMATIC("Cinematic"),
  CHARACTER_UNLOCK("Unlock"),
  EMERALD_TRIAL("Emerald Trial"),
  COMBAT_CHALLENGE("Challenge"),
  BOSS("Boss"),
  SECRET("Secret"),
  SPECIAL_REWARD("Reward"),
}

/**
 * Single node on a zone's branching grid exploration map.
 * Stage numbering (e.g. 1-1, 1-2) stays stable when optional or secret nodes are discovered.
 */
data class ExplorationNode(
  val id: String,
  val stableCode: String,
  val title: String,
  val type: ExplorationNodeType,
  val gridCol: Int,
  val gridRow: Int,
  val connectedNodeIds: List<String>,
  val isCompleted: Boolean,
  val isUnlocked: Boolean,
  val isHiddenSecret: Boolean = false,
  val isDiscovered: Boolean = true,
  val requiredTraversalTag: String? = null,
  val rewardPreview: String,
  val enemyFormationPreviewCount: Int = 0,
  val isBossEncounter: Boolean = false,
)

/**
 * Planetary or orbital destination on the holographic Mobius map.
 * Off-world installations are strictly separated from ordinary planetary progression.
 * Little Planet is intentionally excluded.
 */
data class WorldZone(
  val id: String,
  val zoneNumber: Int,
  val label: String,
  val subtitle: String,
  val isPlaceholder: Boolean = true,
  val isUnlocked: Boolean,
  val isOffWorld: Boolean = false,
  val mapPositionX: Float, // Normalized 0..1 on the holographic sphere canvas
  val mapPositionY: Float, // Normalized 0..1 on the holographic sphere canvas
  val linkedEnvironmentId: String,
  val factionConcept: FactionConcept,
  val completionPercent: Int,
  val explorationNodes: List<ExplorationNode>,
)

/**
 * Combat battlefield positioning archetypes supporting 8+ enemies simultaneously
 * as well as multi-part boss encounters without replacing the combat engine.
 */
enum class EnemyPositionKind(val label: String) {
  GROUND("Ground"),
  FLYING("Flying"),
  LARGE("Large"),
  BOSS_CORE("Boss Core"),
  BOSS_PART("Targetable Part"),
}

data class BattlefieldSlotBlueprint(
  val slotId: String,
  val label: String,
  val positionKind: EnemyPositionKind,
  val normalizedX: Float,
  val normalizedY: Float,
  val visualScale: Float = 1f,
  val isBossPart: Boolean = false,
)

data class CombatPreviewConfig(
  val stageCode: String,
  val stageTitle: String,
  val environmentId: String,
  val isBossMode: Boolean,
  val enemySlots: List<BattlefieldSlotBlueprint>,
)
