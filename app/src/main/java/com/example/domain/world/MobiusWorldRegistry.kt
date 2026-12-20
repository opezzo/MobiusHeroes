package com.example.domain.world

import com.example.domain.level.LevelDefinition
import com.example.domain.model.WorldZone
import com.example.ui.state.PlayableActSummary

/**
 * Authoritative registry reconciling Planet Mobius into:
 * - **23 Primary Geographical Zones**
 * - **22 Geographical Sub-zones** deterministically distributed across the 23 Primary Zones
 * - All **45 canonical [MobiusLocationCatalog] entries** accounted for exactly once
 * - Validated Frontier Coast campaign Acts 1–3 preserved under Primary Zone 1 (`zone_1`)
 *
 * Distribution of Sub-zones across Primary Zones is deterministic and persisted here
 * (never randomized at runtime). Some Primary Zones contain multiple Sub-zones (up to 3),
 * some contain 1, and 7 Primary Zones contain 0 Sub-zones.
 *
 * Strictly preserves honest status separation:
 * - Frontier Coast (`zone_1`) contains ONLY its real 3 Act Areas generated from validated level data.
 * - Canyon Run (`zone_2`) remains PLANNED with zero fabricated Areas.
 * - All other Primary Zones and all 22 Sub-zones remain PLACEHOLDER with zero fabricated Areas.
 */
object MobiusWorldRegistry {

  const val PLANET_MOBIUS_ID: String = "planet_mobius"
  const val PLANET_MOBIUS_NAME: String = "Planet Mobius"
  const val FRONTIER_COAST_ZONE_ID: String = "zone_1"
  const val CANYON_RUN_ZONE_ID: String = "zone_2"

  const val EXPECTED_PRIMARY_ZONE_COUNT: Int = 23
  const val EXPECTED_SUB_ZONE_COUNT: Int = 22
  const val EXPECTED_TOTAL_CATALOG_LOCATIONS: Int = 45

  /**
   * The exact 23 canonical catalog location IDs designated as Primary Geographical Zones.
   */
  val primaryZoneCatalogIds: List<String> = listOf(
    MobiusLocationCatalog.FRONTIER_COAST_ID, // 1. zone_1 (Frontier Coast)
    MobiusLocationCatalog.CANYON_RUN_ID,     // 2. zone_2 (Canyon Run)
    "green_hill_zone",                       // 3. zone_green_hill_zone
    "marble_zone",                           // 4. zone_marble_zone
    "labyrinth_zone",                        // 5. zone_labyrinth_zone
    "star_light_zone",                       // 6. zone_star_light_zone
    "scrap_brain_zone",                      // 7. zone_scrap_brain_zone
    "emerald_hill_zone",                     // 8. zone_emerald_hill_zone
    "chemical_plant_zone",                   // 9. zone_chemical_plant_zone
    "casino_night_zone",                     // 10. zone_casino_night_zone
    "mystic_cave_zone",                      // 11. zone_mystic_cave_zone
    "oil_ocean_zone",                        // 12. zone_oil_ocean_zone
    "metropolis_zone",                       // 13. zone_metropolis_zone
    "angel_island",                          // 14. zone_angel_island
    "hydrocity_zone",                        // 15. zone_hydrocity_zone
    "carnival_night_zone",                   // 16. zone_carnival_night_zone
    "ice_cap_zone",                          // 17. zone_ice_cap_zone
    "launch_base_zone",                      // 18. zone_launch_base_zone
    "mushroom_hill_zone",                    // 19. zone_mushroom_hill_zone
    "sandopolis_zone",                       // 20. zone_sandopolis_zone
    "lava_reef_zone",                        // 21. zone_lava_reef_zone
    "sky_sanctuary_zone",                    // 22. zone_sky_sanctuary_zone
    "jungle_zone",                           // 23. zone_jungle_zone
  )

  /**
   * Deterministic, persisted assignment of the remaining 22 canonical catalog location IDs
   * as Sub-zones mapped to their parent Primary Zone ID.
   *
   * Distribution summary across the 23 Primary Zones:
   * - 1 Zone with 3 Sub-zones (`zone_green_hill_zone`)
   * - 4 Zones with 2 Sub-zones (`zone_2`, `zone_star_light_zone`, `zone_scrap_brain_zone`, `zone_angel_island`)
   * - 11 Zones with 1 Sub-zone (`zone_1`, `zone_marble_zone`, `zone_labyrinth_zone`, `zone_emerald_hill_zone`,
   *   `zone_hydrocity_zone`, `zone_mystic_cave_zone`, `zone_oil_ocean_zone`, `zone_metropolis_zone`,
   *   `zone_launch_base_zone`, `zone_lava_reef_zone`, `zone_sky_sanctuary_zone`)
   * - 7 Zones with 0 Sub-zones (`zone_chemical_plant_zone`, `zone_casino_night_zone`,
   *   `zone_carnival_night_zone`, `zone_ice_cap_zone`, `zone_mushroom_hill_zone`,
   *   `zone_sandopolis_zone`, `zone_jungle_zone`)
   */
  val subZoneParentZoneByCatalogId: Map<String, String> = linkedMapOf(
    "blue_marine_zone" to FRONTIER_COAST_ZONE_ID,
    "gimmick_mountain_zone" to CANYON_RUN_ZONE_ID,
    "yellow_desert_zone" to CANYON_RUN_ZONE_ID,
    "bridge_zone" to "zone_green_hill_zone",
    "turquoise_hill_zone" to "zone_green_hill_zone",
    "mecha_green_hill_zone" to "zone_green_hill_zone",
    "underground_zone" to "zone_marble_zone",
    "aquatic_ruin_zone" to "zone_labyrinth_zone",
    "spring_yard_zone" to "zone_star_light_zone",
    "gigalopolis_zone" to "zone_star_light_zone",
    "scrambled_egg_zone" to "zone_scrap_brain_zone",
    "electric_egg_zone" to "zone_scrap_brain_zone",
    "hill_top_zone" to "zone_emerald_hill_zone",
    "aqua_lake_zone" to "zone_hydrocity_zone",
    "crystal_egg_zone" to "zone_mystic_cave_zone",
    "sleeping_egg_zone" to "zone_oil_ocean_zone",
    "sky_base_zone" to "zone_metropolis_zone",
    "marble_garden_zone" to "zone_angel_island",
    "hidden_palace_zone" to "zone_angel_island",
    "flying_battery_zone" to "zone_launch_base_zone",
    "red_volcano_zone" to "zone_lava_reef_zone",
    "sky_high_zone" to "zone_sky_sanctuary_zone",
  )

  private val primaryZoneCatalogIdSet: Set<String> = primaryZoneCatalogIds.toSet()

  /**
   * Produces a deterministic, zone-scoped stable Area ID for an Act inside [zoneId].
   * Because the Zone ID is embedded, Zone 1 Act 1 (`area_zone_1_act_1`) and Zone 2 Act 1
   * (`area_zone_2_act_1`) remain completely independent.
   */
  fun stableActAreaId(zoneId: String, actNumber: Int): String = "area_${zoneId}_act_${actNumber}"

  /**
   * Maps a Primary Zone [MobiusLocationDefinition] to its stable Zone ID in [MobiusPlanetDefinition].
   * Preserves legacy Zone IDs (`zone_1`, `zone_2`) where present and assigns a deterministic
   * `zone_<locationId>` ID for placeholder Primary Zones without mutating [MobiusLocationCatalog].
   */
  fun canonicalZoneIdForLocation(location: MobiusLocationDefinition): String =
    location.associatedZoneId ?: "zone_${location.id}"

  /**
   * Maps a Sub-zone catalog location ID to its deterministic stable Sub-zone ID.
   */
  fun canonicalSubZoneIdForLocation(locationCatalogId: String): String =
    "subzone_$locationCatalogId"

  fun isPrimaryZoneCatalogId(locationCatalogId: String): Boolean =
    locationCatalogId in primaryZoneCatalogIdSet

  fun isSubZoneCatalogId(locationCatalogId: String): Boolean =
    locationCatalogId in subZoneParentZoneByCatalogId

  /**
   * Builds the complete [MobiusPlanetDefinition] for Planet Mobius with exactly 23 Primary Zones
   * and 22 deterministically assigned Sub-zones reconciling all 45 canonical catalog locations.
   */
  fun buildPlanetMobius(
    zonePlayableActs: Map<String, List<PlayableActSummary>> = emptyMap(),
    levelsById: Map<String, LevelDefinition> = emptyMap(),
    additionalZoneAreas: Map<String, List<MobiusAreaDefinition>> = emptyMap(),
    additionalSubZoneAreas: Map<String, List<MobiusAreaDefinition>> = emptyMap(),
  ): MobiusPlanetDefinition {
    val catalogById = MobiusLocationCatalog.locations.associateBy { it.id }

    // Group the 22 Sub-zone catalog entries under their deterministically assigned parent Primary Zone ID.
    val subZonesByParentZoneId = mutableMapOf<String, MutableList<MobiusSubZoneDefinition>>()
    subZoneParentZoneByCatalogId.forEach { (subCatalogId, parentZoneId) ->
      val loc = catalogById[subCatalogId] ?: return@forEach
      val subZoneId = canonicalSubZoneIdForLocation(loc.id)
      val list = subZonesByParentZoneId.getOrPut(parentZoneId) { mutableListOf() }
      val extraSubAreas = additionalSubZoneAreas[subZoneId].orEmpty().sortedBy { it.displayOrder }
      list.add(
        MobiusSubZoneDefinition(
          id = subZoneId,
          parentZoneId = parentZoneId,
          locationCatalogId = loc.id,
          displayName = loc.displayName,
          regionGroup = loc.regionGroup,
          anchor = loc.anchor,
          implementationStatus = loc.implementationStatus,
          isUnlockedByDefault = loc.isUnlockedByDefault,
          displayOrder = list.size + 1,
          environmentId = loc.linkedEnvironmentId,
          description = loc.description,
          artworkResName = loc.artworkResName,
          areas = extraSubAreas,
        ),
      )
    }

    // Construct the exact 23 Primary Geographical Zones in canonical order.
    val zones = primaryZoneCatalogIds.mapNotNull { primaryCatalogId ->
      val loc = catalogById[primaryCatalogId] ?: return@mapNotNull null
      val zoneId = canonicalZoneIdForLocation(loc)
      val actAreas = buildActAreasForZone(
        zoneId = zoneId,
        location = loc,
        zonePlayableActs = zonePlayableActs,
        levelsById = levelsById,
      )
      val extraAreas = additionalZoneAreas[zoneId].orEmpty()
      val mergedAreas = (actAreas + extraAreas).sortedBy { it.displayOrder }
      val childSubZones = subZonesByParentZoneId[zoneId].orEmpty().sortedBy { it.displayOrder }

      MobiusZoneDefinition(
        id = zoneId,
        parentPlanetId = PLANET_MOBIUS_ID,
        locationCatalogId = loc.id,
        displayName = loc.displayName,
        regionGroup = loc.regionGroup,
        anchor = loc.anchor,
        implementationStatus = loc.implementationStatus,
        isUnlockedByDefault = loc.isUnlockedByDefault,
        legacyWorldZoneId = loc.associatedZoneId,
        environmentId = loc.linkedEnvironmentId,
        description = loc.description,
        artworkResName = loc.artworkResName,
        areas = mergedAreas,
        subZones = childSubZones,
      )
    }

    return MobiusPlanetDefinition(
      id = PLANET_MOBIUS_ID,
      displayName = PLANET_MOBIUS_NAME,
      description = "Primary planetary world of Mobius Heroes containing 23 geographical Zones, 22 Sub-zones, and selectable Areas.",
      defaultCenterLonDeg = MobiusLocationCatalog.DEFAULT_CENTER_LON_DEG,
      defaultCenterLatDeg = MobiusLocationCatalog.DEFAULT_CENTER_LAT_DEG,
      zones = zones,
    )
  }

  /**
   * Converts a validated [LevelDefinition] into a canonical [MobiusAreaType.ACT] Area.
   */
  fun buildActAreaFromLevel(
    level: LevelDefinition,
    previousLevelId: String?,
    parentSubZoneId: String? = null,
  ): MobiusAreaDefinition {
    val nextLevelId = level.objects
      .lastOrNull { it.properties.goal != null }
      ?.properties
      ?.goal
      ?.nextLevelId

    val unlockRequirement = if (previousLevelId.isNullOrBlank()) {
      AreaUnlockRequirement.AlwaysUnlocked
    } else {
      AreaUnlockRequirement.RequiresLevelCompleted(previousLevelId)
    }

    return MobiusAreaDefinition(
      id = stableActAreaId(level.zoneId, level.actNumber),
      parentZoneId = level.zoneId,
      parentSubZoneId = parentSubZoneId,
      displayName = level.displayName,
      description = level.metadata?.description,
      areaType = MobiusAreaType.ACT,
      entryMode = MobiusAreaEntryMode.SIDE_SCROLL_STAGE,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      unlockRequirement = unlockRequirement,
      displayOrder = level.actNumber,
      actNumber = level.actNumber,
      environmentId = level.environment.environmentId,
      playableLevelId = level.id,
      nextLevelId = nextLevelId,
      hasBossEncounter = level.bossEncounters.isNotEmpty(),
      metadata = buildMap {
        put("actId", level.actId)
        put("biomeId", level.environment.biomeId)
        level.metadata?.recommendedPower?.let { put("recommendedPower", it.toString()) }
        level.metadata?.targetDurationSeconds?.let { put("targetDurationSeconds", it.toString()) }
      },
    )
  }

  /**
   * Converts a repository-derived [PlayableActSummary] into a canonical [MobiusAreaType.ACT] Area.
   */
  fun buildActAreaFromSummary(
    summary: PlayableActSummary,
    previousLevelId: String?,
    environmentId: String? = null,
    description: String? = null,
    parentSubZoneId: String? = null,
  ): MobiusAreaDefinition {
    val unlockRequirement = if (previousLevelId.isNullOrBlank()) {
      AreaUnlockRequirement.AlwaysUnlocked
    } else {
      AreaUnlockRequirement.RequiresLevelCompleted(previousLevelId)
    }
    return MobiusAreaDefinition(
      id = stableActAreaId(summary.zoneId, summary.actNumber),
      parentZoneId = summary.zoneId,
      parentSubZoneId = parentSubZoneId,
      displayName = summary.displayName,
      description = description,
      areaType = MobiusAreaType.ACT,
      entryMode = MobiusAreaEntryMode.SIDE_SCROLL_STAGE,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      unlockRequirement = unlockRequirement,
      displayOrder = summary.actNumber,
      actNumber = summary.actNumber,
      environmentId = environmentId,
      playableLevelId = summary.levelId,
      nextLevelId = summary.nextLevelId,
      hasBossEncounter = summary.hasBossEncounter,
    )
  }

  /**
   * Resolves a single [MobiusAreaDefinition] against live progression state without duplicating
   * campaign completion records (ACT Areas derive directly from `completedLevelIds` / `unlockedLevelIds`).
   */
  fun resolveArea(
    area: MobiusAreaDefinition,
    completedLevelIds: Set<String>,
    unlockedLevelIds: Set<String>,
    completedAreaIds: Set<String>,
    completedZoneIds: Set<String>,
    completedSubZoneIds: Set<String> = emptySet(),
    activeRoomIdByArea: Map<String, String> = emptyMap(),
  ): ResolvedMobiusArea {
    val isCompleted = when {
      area.playableLevelId != null -> area.playableLevelId in completedLevelIds
      else -> area.id in completedAreaIds
    }

    val isUnlocked = if (!area.hasPlayableContent) {
      false
    } else if (isCompleted) {
      true
    } else if (area.playableLevelId != null && area.playableLevelId in unlockedLevelIds) {
      true
    } else {
      when (val req = area.unlockRequirement) {
        is AreaUnlockRequirement.AlwaysUnlocked -> true
        is AreaUnlockRequirement.RequiresLevelCompleted -> req.levelId in completedLevelIds
        is AreaUnlockRequirement.RequiresAreaCompleted -> req.areaId in completedAreaIds
        is AreaUnlockRequirement.RequiresZoneCompleted -> req.zoneId in completedZoneIds
        is AreaUnlockRequirement.RequiresSubZoneCompleted -> req.subZoneId in completedSubZoneIds
        is AreaUnlockRequirement.CustomRule -> false
      }
    }

    val resolvedRoomId = activeRoomIdByArea[area.id]
      ?.takeIf { rid -> area.roomById(rid) != null }
      ?: area.entryRoom?.id

    return ResolvedMobiusArea(
      definition = area,
      displayStatus = area.resolveDisplayStatus(
        isUnlocked = isUnlocked,
        isCompleted = isCompleted,
      ),
      isUnlocked = isUnlocked,
      isCompleted = isCompleted,
      activeRoomId = resolvedRoomId,
    )
  }

  /**
   * Resolves a single [MobiusSubZoneDefinition] with independent unlock and completion state.
   */
  fun resolveSubZone(
    subZone: MobiusSubZoneDefinition,
    completedLevelIds: Set<String>,
    unlockedLevelIds: Set<String>,
    completedAreaIds: Set<String>,
    completedZoneIds: Set<String>,
    unlockedSubZoneIds: Set<String> = emptySet(),
    completedSubZoneIds: Set<String> = emptySet(),
    activeRoomIdByArea: Map<String, String> = emptyMap(),
  ): ResolvedMobiusSubZone {
    val resolvedAreas = subZone.areas
      .sortedBy { it.displayOrder }
      .map { area ->
        resolveArea(
          area = area,
          completedLevelIds = completedLevelIds,
          unlockedLevelIds = unlockedLevelIds,
          completedAreaIds = completedAreaIds,
          completedZoneIds = completedZoneIds,
          completedSubZoneIds = completedSubZoneIds,
          activeRoomIdByArea = activeRoomIdByArea,
        )
      }

    val hasRealPlayable = subZone.hasPlayableContent
    val isCompleted = if (hasRealPlayable) {
      subZone.id in completedSubZoneIds
    } else {
      false
    }
    val isUnlocked = if (hasRealPlayable) {
      subZone.isUnlockedByDefault || subZone.id in unlockedSubZoneIds || isCompleted
    } else {
      false
    }
    val playableAreas = resolvedAreas.filter { it.definition.hasPlayableContent }
    val completionPercent = if (!hasRealPlayable) {
      null
    } else if (isCompleted) {
      100
    } else if (playableAreas.isNotEmpty()) {
      val done = playableAreas.count { it.isCompleted }
      ((done.toFloat() / playableAreas.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else {
      0
    }

    return ResolvedMobiusSubZone(
      definition = subZone,
      displayStatus = subZone.resolveDisplayStatus(
        isUnlocked = isUnlocked,
        isCompleted = isCompleted,
      ),
      isUnlocked = isUnlocked,
      isCompleted = isCompleted,
      completionPercent = completionPercent,
      areas = resolvedAreas,
    )
  }

  /**
   * Resolves a Primary [MobiusZoneDefinition], its direct Areas, and all of its Sub-zones.
   */
  fun resolveZone(
    zone: MobiusZoneDefinition,
    completedLevelIds: Set<String>,
    unlockedLevelIds: Set<String>,
    completedAreaIds: Set<String>,
    completedZoneIds: Set<String>,
    unlockedSubZoneIds: Set<String> = emptySet(),
    completedSubZoneIds: Set<String> = emptySet(),
    activeRoomIdByArea: Map<String, String> = emptyMap(),
    legacyWorldZone: WorldZone? = null,
  ): ResolvedMobiusZone {
    val resolvedAreas = zone.areas
      .sortedBy { it.displayOrder }
      .map { area ->
        resolveArea(
          area = area,
          completedLevelIds = completedLevelIds,
          unlockedLevelIds = unlockedLevelIds,
          completedAreaIds = completedAreaIds,
          completedZoneIds = completedZoneIds,
          completedSubZoneIds = completedSubZoneIds,
          activeRoomIdByArea = activeRoomIdByArea,
        )
      }

    val resolvedSubZones = zone.subZones
      .sortedBy { it.displayOrder }
      .map { subZone ->
        resolveSubZone(
          subZone = subZone,
          completedLevelIds = completedLevelIds,
          unlockedLevelIds = unlockedLevelIds,
          completedAreaIds = completedAreaIds,
          completedZoneIds = completedZoneIds,
          unlockedSubZoneIds = unlockedSubZoneIds,
          completedSubZoneIds = completedSubZoneIds,
          activeRoomIdByArea = activeRoomIdByArea,
        )
      }

    val hasRealPlayable = zone.hasPlayableContent
    val isCompleted = if (hasRealPlayable) {
      zone.id in completedZoneIds ||
        (zone.legacyWorldZoneId != null && zone.legacyWorldZoneId in completedZoneIds)
    } else {
      false
    }
    val isUnlocked = if (hasRealPlayable) {
      legacyWorldZone?.isUnlocked ?: zone.isUnlockedByDefault
    } else {
      false
    }

    val allPlayableAreas = (resolvedAreas + resolvedSubZones.flatMap { it.areas })
      .filter { it.definition.hasPlayableContent }
    val completionPercent = if (!hasRealPlayable) {
      null
    } else if (isCompleted) {
      100
    } else if (allPlayableAreas.isNotEmpty()) {
      val completedCount = allPlayableAreas.count { it.isCompleted }
      val computed = ((completedCount.toFloat() / allPlayableAreas.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
      maxOf(legacyWorldZone?.completionPercent ?: 0, computed)
    } else {
      legacyWorldZone?.completionPercent
    }

    return ResolvedMobiusZone(
      definition = zone,
      displayStatus = when (zone.implementationStatus) {
        LocationImplementationStatus.IMPLEMENTED,
        LocationImplementationStatus.COMPLETED,
        LocationImplementationStatus.LOCKED,
        -> when {
          isCompleted -> LocationImplementationStatus.COMPLETED
          isUnlocked -> LocationImplementationStatus.IMPLEMENTED
          else -> LocationImplementationStatus.LOCKED
        }
        LocationImplementationStatus.PLANNED -> LocationImplementationStatus.PLANNED
        LocationImplementationStatus.PLACEHOLDER -> LocationImplementationStatus.PLACEHOLDER
      },
      isUnlocked = isUnlocked,
      isCompleted = isCompleted,
      completionPercent = completionPercent,
      areas = resolvedAreas,
      subZones = resolvedSubZones,
    )
  }

  private fun buildActAreasForZone(
    zoneId: String,
    location: MobiusLocationDefinition,
    zonePlayableActs: Map<String, List<PlayableActSummary>>,
    levelsById: Map<String, LevelDefinition>,
  ): List<MobiusAreaDefinition> {
    if (!location.hasPlayableContent) return emptyList()

    val levelsInZone = levelsById.values
      .filter { it.zoneId == zoneId }
      .sortedBy { it.actNumber }
    if (levelsInZone.isNotEmpty()) {
      return levelsInZone.mapIndexed { idx, level ->
        val prevLevelId = levelsInZone.getOrNull(idx - 1)?.id
        buildActAreaFromLevel(level = level, previousLevelId = prevLevelId)
      }
    }

    val summariesInZone = zonePlayableActs[zoneId].orEmpty().sortedBy { it.actNumber }
    if (summariesInZone.isNotEmpty()) {
      return summariesInZone.mapIndexed { idx, summary ->
        val prevLevelId = summariesInZone.getOrNull(idx - 1)?.levelId
        buildActAreaFromSummary(
          summary = summary,
          previousLevelId = prevLevelId,
          environmentId = location.linkedEnvironmentId,
        )
      }
    }

    return emptyList()
  }
}
