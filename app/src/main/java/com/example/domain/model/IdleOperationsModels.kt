package com.example.domain.model

/**
 * Production focus category selectable for a character's idle assignment.
 */
enum class IdleProductionCategory(
  val label: String,
  val shortTag: String,
  val ringFocusMultiplier: Float,
  val shardFocusMultiplier: Float,
  val essenceFocusMultiplier: Float,
) {
  BALANCED_PATROL(
    label = "Balanced Patrol",
    shortTag = "BALANCED",
    ringFocusMultiplier = 1.0f,
    shardFocusMultiplier = 1.0f,
    essenceFocusMultiplier = 1.0f,
  ),
  RING_SWEEP(
    label = "Ring Sweep",
    shortTag = "RINGS",
    ringFocusMultiplier = 1.35f,
    shardFocusMultiplier = 0.75f,
    essenceFocusMultiplier = 0.85f,
  ),
  SHARD_SURVEY(
    label = "Shard Survey",
    shortTag = "SHARDS",
    ringFocusMultiplier = 0.80f,
    shardFocusMultiplier = 1.40f,
    essenceFocusMultiplier = 0.90f,
  ),
  ESSENCE_EXTRACTION(
    label = "Essence Distill",
    shortTag = "ESSENCE",
    ringFocusMultiplier = 0.75f,
    shardFocusMultiplier = 0.85f,
    essenceFocusMultiplier = 1.40f,
  ),
}

/**
 * Lifecycle state of a character's idle banner / assignment card.
 */
enum class IdleAssignmentStatus(val label: String) {
  UNASSIGNED("Unassigned"),
  PRODUCING("Producing"),
  READY_TO_COLLECT("Ready to Collect"),
  MAXED_CAP("Max Cap Reached"),
}

/**
 * Data-driven operational destination for idle assignments.
 *
 * Linked either to an implemented Planet Mobius location (e.g. Frontier Coast)
 * or an explicitly labeled abstract regional operation anchored to unlocked
 * training/survey sectors. Future PLACEHOLDER / PLANNED World Map destinations
 * are never exposed here.
 */
data class IdleOperationRegion(
  val id: String,
  val code: String,
  val title: String,
  val subtitle: String,
  val linkedEnvironmentId: String,
  val linkedLocationId: String? = null,
  val linkedZoneId: String? = null,
  val isAbstractOperation: Boolean,
  val isUnlockedByDefault: Boolean = true,
  val primaryEssenceColor: ChaosEmeraldColor,
  val secondaryEssenceColor: ChaosEmeraldColor,
  val ringOutputMultiplier: Float,
  val shardOutputMultiplier: Float,
  val essenceOutputMultiplier: Float,
  val rewardMaterialId: String,
  val rewardMaterialQuantity: Int,
  val defaultDurationHours: Int = 4,
) {
  val supportedEssenceColors: List<ChaosEmeraldColor>
    get() = listOf(primaryEssenceColor, secondaryEssenceColor).distinct()

  fun supportsEssenceColor(color: ChaosEmeraldColor): Boolean =
    color == primaryEssenceColor || color == secondaryEssenceColor
}

/**
 * Configurable global idle balancing guardrails so active gameplay remains
 * primary while idle output scales cleanly without overflow or runaway rates.
 */
data class IdleBalanceConfig(
  val maxAccumulationWindowMillis: Long = 8L * 3600L * 1000L, // 8 hours offline cap
  val levelRingBonusPerLevel: Float = 0.045f,
  val levelShardBonusPerLevel: Float = 0.025f,
  val levelEssenceBonusPerLevel: Float = 0.03f,
  val affinityEssenceMultiplier: Float = 1.25f,
  val affinityRingMultiplier: Float = 1.08f,
  val maxSingleClaimRings: Int = 25_000,
  val maxSingleClaimShards: Int = 500,
  val maxSingleClaimEssence: Int = 48,
  val maxSingleClaimMaterial: Int = 20,
  val allowEquipmentIdleMultiplier: Boolean = false,
)

/**
 * Data-driven character specialty configuration for idle operations.
 * Different heroes excel at different categories so no single unit is universally optimal.
 */
data class CharacterIdleProductionProfile(
  val characterId: String,
  val specialtyLabel: String,
  val specialtyCategory: IdleProductionCategory,
  val defaultRegionId: String,
  val baseRingsPerHour: Float,
  val baseShardsPerHour: Float,
  val baseEssencePerHour: Float,
  val specialtyBonusMultiplier: Float = 1.15f,
  val modifierNote: String,
)

/**
 * Extensible persisted assignment record bound to a single unlocked character.
 */
data class IdleAssignmentState(
  val characterId: String,
  val regionId: String?, // null = Unassigned
  val environmentId: String,
  val category: IdleProductionCategory = IdleProductionCategory.BALANCED_PATROL,
  val assignedEssenceColor: ChaosEmeraldColor = ChaosEmeraldColor.GREEN,
  val assignmentDurationMillis: Long = 4L * 3600L * 1000L,
  val maxAccumulationMillis: Long = 8L * 3600L * 1000L,
  val startedAtMillis: Long = 0L,
  val lastCollectedAtMillis: Long = 0L,
  val accumulatedCarryRings: Int = 0,
  val accumulatedCarryShards: Int = 0,
  val accumulatedCarryEssence: Int = 0,
  val collectionNonce: Long = 0L,
  val lastClaimToken: String? = null,
  val customModifierNote: String? = null,
) {
  val isAssigned: Boolean
    get() = !regionId.isNullOrBlank()
}

/**
 * Computed hourly rate + real-time accrued rewards for an assignment at a given instant.
 */
data class IdleComputedOutput(
  val characterId: String,
  val region: IdleOperationRegion?,
  val status: IdleAssignmentStatus,
  val essenceColor: ChaosEmeraldColor,
  val ringsPerHour: Int,
  val shardsPerHour: Int,
  val essencePerHour: Float,
  val uncollectedRings: Int,
  val uncollectedShards: Int,
  val uncollectedEssence: Int,
  val elapsedMillis: Long,
  val progressFraction: Float,
  val isAffinityBoostActive: Boolean,
  val isSpecialtyBoostActive: Boolean,
  val isMaxAccumulationReached: Boolean,
  val clockAnomalous: Boolean,
  val hasCollectableRewards: Boolean,
  val collectionEligible: Boolean,
  val effectiveRateLabel: String,
)
