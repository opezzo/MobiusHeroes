package com.example.domain.progression

import com.example.data.placeholder.PlaceholderProgressionCatalog
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterIdleProductionProfile
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleBalanceConfig
import com.example.domain.model.IdleOperationRegion
import com.example.domain.model.IdleProductionCategory
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusLocationCatalog

/**
 * Data-driven catalog defining idle operational regions, per-character specialties,
 * and global balancing parameters for Mobius Heroes.
 *
 * Notice:
 * - Only established zones (`Frontier Coast`, unlocked `env_coast`) and explicitly
 *   marked abstract regional surveys (`Overgrown Ruins`, `Industrial Coast`, `Emerald Vanguard Relay`)
 *   are eligible for idle operations.
 * - Placeholder/Planned Planet Mobius World Map entries (e.g. Canyon Run, Green Hill Zone,
 *   Angel Island, etc.) are strictly excluded until implemented.
 */
object IdleOperationsCatalog {

  const val REGION_FRONTIER_COAST = "idle_region_frontier_coast"
  const val REGION_RUINS_SURVEY = "idle_region_ruins_survey"
  const val REGION_INDUSTRIAL_SURGE = "idle_region_industrial_surge"
  const val REGION_EMERALD_VANGUARD = "idle_region_emerald_vanguard"

  val balanceConfig = IdleBalanceConfig()

  val regions: List<IdleOperationRegion> = listOf(
    IdleOperationRegion(
      id = REGION_FRONTIER_COAST,
      code = "OPS-01",
      title = "Frontier Coast Patrol",
      subtitle = "Canonical Zone 1 · Coastal ring sweeps & Windward Essence",
      linkedEnvironmentId = "env_coast",
      linkedLocationId = MobiusLocationCatalog.FRONTIER_COAST_ID,
      linkedZoneId = "zone_1",
      isAbstractOperation = false,
      isUnlockedByDefault = true,
      primaryEssenceColor = ChaosEmeraldColor.GREEN,
      secondaryEssenceColor = ChaosEmeraldColor.BLUE,
      ringOutputMultiplier = 1.25f,
      shardOutputMultiplier = 0.85f,
      essenceOutputMultiplier = 1.05f,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_KINETIC_CORE,
      rewardMaterialQuantity = 2,
      defaultDurationHours = 4,
    ),
    IdleOperationRegion(
      id = REGION_RUINS_SURVEY,
      code = "OPS-02",
      title = "Ancient Monolith Survey [Abstract]",
      subtitle = "Abstract ruin survey · High Shard yield & Purple/Cyan Essence",
      linkedEnvironmentId = "env_ruins",
      linkedLocationId = null,
      linkedZoneId = "zone_2",
      isAbstractOperation = true,
      isUnlockedByDefault = true,
      primaryEssenceColor = ChaosEmeraldColor.PURPLE,
      secondaryEssenceColor = ChaosEmeraldColor.CYAN,
      ringOutputMultiplier = 0.90f,
      shardOutputMultiplier = 1.35f,
      essenceOutputMultiplier = 1.15f,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_CHAOS_PRISM,
      rewardMaterialQuantity = 1,
      defaultDurationHours = 6,
    ),
    IdleOperationRegion(
      id = REGION_INDUSTRIAL_SURGE,
      code = "OPS-03",
      title = "Industrial Sector Perimeter [Abstract]",
      subtitle = "Abstract hazard perimeter · Red & Yellow Essence extraction",
      linkedEnvironmentId = "env_industrial",
      linkedLocationId = null,
      linkedZoneId = null,
      isAbstractOperation = true,
      isUnlockedByDefault = true,
      primaryEssenceColor = ChaosEmeraldColor.RED,
      secondaryEssenceColor = ChaosEmeraldColor.YELLOW,
      ringOutputMultiplier = 1.10f,
      shardOutputMultiplier = 1.05f,
      essenceOutputMultiplier = 1.20f,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_TUNING_CREST,
      rewardMaterialQuantity = 1,
      defaultDurationHours = 4,
    ),
    IdleOperationRegion(
      id = REGION_EMERALD_VANGUARD,
      code = "OPS-04",
      title = "Chaos Harmonic Relay [Abstract]",
      subtitle = "Abstract Chaos conduit · White & Green Essence resonance",
      linkedEnvironmentId = "env_coast",
      linkedLocationId = null,
      linkedZoneId = "zone_1",
      isAbstractOperation = true,
      isUnlockedByDefault = true,
      primaryEssenceColor = ChaosEmeraldColor.WHITE,
      secondaryEssenceColor = ChaosEmeraldColor.GREEN,
      ringOutputMultiplier = 0.85f,
      shardOutputMultiplier = 1.15f,
      essenceOutputMultiplier = 1.30f,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_CHAOS_PRISM,
      rewardMaterialQuantity = 1,
      defaultDurationHours = 8,
    ),
  )

  private val regionsById: Map<String, IdleOperationRegion> = regions.associateBy { it.id }

  val characterProfiles: Map<String, CharacterIdleProductionProfile> = listOf(
    CharacterIdleProductionProfile(
      characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      specialtyLabel = "High-Speed Ring Sweeper",
      specialtyCategory = IdleProductionCategory.RING_SWEEP,
      defaultRegionId = REGION_FRONTIER_COAST,
      baseRingsPerHour = 48f,
      baseShardsPerHour = 1.15f,
      baseEssencePerHour = 0.78f,
      specialtyBonusMultiplier = 1.18f,
      modifierNote = "Sonic sweeps coastal routes faster (+18% Ring Sweep efficiency, +25% Green affinity)",
    ),
    CharacterIdleProductionProfile(
      characterId = ChaosEmeraldCatalog.TAILS_CHARACTER_ID,
      specialtyLabel = "Aerial Shard Telemetry",
      specialtyCategory = IdleProductionCategory.SHARD_SURVEY,
      defaultRegionId = REGION_RUINS_SURVEY,
      baseRingsPerHour = 36f,
      baseShardsPerHour = 1.95f,
      baseEssencePerHour = 0.86f,
      specialtyBonusMultiplier = 1.18f,
      modifierNote = "Tails scans high-altitude relics (+18% Shard Survey, balanced across all colors)",
    ),
    CharacterIdleProductionProfile(
      characterId = ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID,
      specialtyLabel = "Frontier Relic Excavator",
      specialtyCategory = IdleProductionCategory.BALANCED_PATROL,
      defaultRegionId = REGION_INDUSTRIAL_SURGE,
      baseRingsPerHour = 41f,
      baseShardsPerHour = 1.65f,
      baseEssencePerHour = 0.90f,
      specialtyBonusMultiplier = 1.15f,
      modifierNote = "Knuckles steadies tough patrol routes (+15% Balanced Patrol throughput)",
    ),
    CharacterIdleProductionProfile(
      characterId = "hero_slot_04",
      specialtyLabel = "Rapid Corridor Scout",
      specialtyCategory = IdleProductionCategory.RING_SWEEP,
      defaultRegionId = REGION_FRONTIER_COAST,
      baseRingsPerHour = 35f,
      baseShardsPerHour = 1.35f,
      baseEssencePerHour = 0.80f,
      specialtyBonusMultiplier = 1.12f,
      modifierNote = "Agile perimeter scout (+12% Ring Sweep yield)",
    ),
    CharacterIdleProductionProfile(
      characterId = "hero_slot_05",
      specialtyLabel = "Monolith Relay Analyst",
      specialtyCategory = IdleProductionCategory.ESSENCE_EXTRACTION,
      defaultRegionId = REGION_RUINS_SURVEY,
      baseRingsPerHour = 30f,
      baseShardsPerHour = 1.75f,
      baseEssencePerHour = 0.98f,
      specialtyBonusMultiplier = 1.15f,
      modifierNote = "Tech specialist tunes Chaos arrays (+15% Essence Distill)",
    ),
    CharacterIdleProductionProfile(
      characterId = "hero_slot_06",
      specialtyLabel = "Harmonic Channeler",
      specialtyCategory = IdleProductionCategory.ESSENCE_EXTRACTION,
      defaultRegionId = REGION_EMERALD_VANGUARD,
      baseRingsPerHour = 33f,
      baseShardsPerHour = 1.60f,
      baseEssencePerHour = 1.05f,
      specialtyBonusMultiplier = 1.15f,
      modifierNote = "Harmonic specialist (+15% Essence Distill across harmonic zones)",
    ),
    CharacterIdleProductionProfile(
      characterId = ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
      specialtyLabel = "Crimson Chaos Distiller",
      specialtyCategory = IdleProductionCategory.ESSENCE_EXTRACTION,
      defaultRegionId = REGION_INDUSTRIAL_SURGE,
      baseRingsPerHour = 38f,
      baseShardsPerHour = 1.45f,
      baseEssencePerHour = 1.04f,
      specialtyBonusMultiplier = 1.20f,
      modifierNote = "Shadow channels concentrated Chaos energy (+20% Essence Distill, +25% Red affinity)",
    ),
  ).associateBy { it.characterId }

  fun findRegion(regionId: String?): IdleOperationRegion? =
    regionId?.let { regionsById[it] }

  fun findRegionForEnvironment(environmentId: String): IdleOperationRegion =
    regions.firstOrNull { it.linkedEnvironmentId == environmentId } ?: regions.first()

  /**
   * Ensures a supplied location/region ID is legitimately approved for idle use
   * and NEVER refers to an unimplemented or placeholder World Map destination.
   */
  fun isApprovedOperationRegion(regionId: String?): Boolean {
    if (regionId.isNullOrBlank()) return false
    val region = regionsById[regionId] ?: return false
    val locId = region.linkedLocationId
    if (locId != null) {
      val loc = MobiusLocationCatalog.findById(locId) ?: return false
      if (loc.implementationStatus != LocationImplementationStatus.IMPLEMENTED) return false
    }
    return true
  }

  fun profileFor(characterId: String): CharacterIdleProductionProfile =
    characterProfiles[characterId] ?: CharacterIdleProductionProfile(
      characterId = characterId,
      specialtyLabel = "Field Operative",
      specialtyCategory = IdleProductionCategory.BALANCED_PATROL,
      defaultRegionId = REGION_FRONTIER_COAST,
      baseRingsPerHour = 32f,
      baseShardsPerHour = 1.25f,
      baseEssencePerHour = 0.75f,
      specialtyBonusMultiplier = 1.10f,
      modifierNote = "General Mobius patrol profile",
    )

  /**
   * Builds initial seeded idle assignments for starter unlocked characters
   * with initial uncollected progress aligned to repository defaults.
   */
  fun defaultAssignments(
    nowMillis: Long,
    unlockedCharacterIds: Set<String>,
  ): Map<String, IdleAssignmentState> {
    val twoHoursMs = 2L * 3600L * 1000L
    val anchor = (nowMillis - twoHoursMs).coerceAtLeast(1L)
    val seeds = listOf(
      Triple(ChaosEmeraldCatalog.SONIC_CHARACTER_ID, REGION_FRONTIER_COAST, ChaosEmeraldColor.GREEN) to Pair(24, 0),
      Triple(ChaosEmeraldCatalog.TAILS_CHARACTER_ID, REGION_RUINS_SURVEY, ChaosEmeraldColor.PURPLE) to Pair(16, 1),
      Triple(ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID, REGION_INDUSTRIAL_SURGE, ChaosEmeraldColor.RED) to Pair(22, 0),
      Triple("hero_slot_04", REGION_FRONTIER_COAST, ChaosEmeraldColor.BLUE) to Pair(0, 0),
      Triple("hero_slot_05", REGION_RUINS_SURVEY, ChaosEmeraldColor.CYAN) to Pair(0, 0),
      Triple(ChaosEmeraldCatalog.SHADOW_CHARACTER_ID, REGION_INDUSTRIAL_SURGE, ChaosEmeraldColor.RED) to Pair(18, 1),
    )
    return buildMap {
      seeds.forEach { (triple, carry) ->
        val (charId, regionId, color) = triple
        if (charId in unlockedCharacterIds) {
          val region = regionsById[regionId] ?: regions.first()
          val profile = profileFor(charId)
          put(
            charId,
            IdleAssignmentState(
              characterId = charId,
              regionId = region.id,
              environmentId = region.linkedEnvironmentId,
              category = profile.specialtyCategory,
              assignedEssenceColor = color,
              assignmentDurationMillis = region.defaultDurationHours * 3600_000L,
              maxAccumulationMillis = balanceConfig.maxAccumulationWindowMillis,
              startedAtMillis = anchor,
              lastCollectedAtMillis = anchor,
              accumulatedCarryRings = carry.first,
              accumulatedCarryShards = carry.second,
              accumulatedCarryEssence = 0,
              collectionNonce = 0L,
              lastClaimToken = null,
            ),
          )
        }
      }
    }
  }
}
