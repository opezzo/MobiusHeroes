package com.example.domain.world

import com.example.domain.level.LevelDefinition
import com.example.domain.model.WorldZone
import com.example.ui.state.PlayableActSummary

/**
 * Authoritative registry reconciling:
 * - Planet Mobius ([PLANET_MOBIUS_ID])
 * - All 45 canonical [MobiusLocationCatalog] entries as explicit [MobiusZoneDefinition]s
 * - Legacy [WorldZone] IDs (`zone_1`, `zone_2`)
 * - Validated campaign Act definitions (Frontier Coast Acts 1–3) as separate [MobiusAreaType.ACT] Areas
 *
 * Strictly preserves honest status separation:
 * - Frontier Coast (`zone_1`) contains ONLY its real 3 Act Areas generated from validated level data.
 * - Canyon Run (`zone_2`) remains PLANNED with zero fabricated Areas.
 * - All other 43 Planet Mobius Zones remain PLACEHOLDER with zero fabricated Areas.
 */
object MobiusWorldRegistry {

  const val PLANET_MOBIUS_ID: String = "planet_mobius"
  const val PLANET_MOBIUS_NAME: String = "Planet Mobius"
  const val FRONTIER_COAST_ZONE_ID: String = "zone_1"
  const val CANYON_RUN_ZONE_ID: String = "zone_2"

  /**
   * Produces a deterministic, zone-scoped stable Area ID for an Act inside [zoneId].
   * Because the Zone ID is embedded, Zone 1 Act 1 (`area_zone_1_act_1`) and Zone 2 Act 1
   * (`area_zone_2_act_1`) remain completely independent.
   */
  fun stableActAreaId(zoneId: String, actNumber: Int): String = "area_${zoneId}_act_${actNumber}"

  /**
   * Maps any canonical [MobiusLocationDefinition] to its stable Zone ID in [MobiusPlanetDefinition].
   * Preserves legacy Zone IDs (`zone_1`, `zone_2`) where present and assigns a deterministic
   * `zone_<locationId>` ID for placeholder Zones without mutating [MobiusLocationCatalog].
   */
  fun canonicalZoneIdForLocation(location: MobiusLocationDefinition): String =
    location.associatedZoneId ?: "zone_${location.id}"

  /**
   * Builds the complete [MobiusPlanetDefinition] for Planet Mobius from the canonical 45-location
   * catalog plus validated repository acts/levels.
   */
  fun buildPlanetMobius(
    zonePlayableActs: Map<String, List<PlayableActSummary>> = emptyMap(),
    levelsById: Map<String, LevelDefinition> = emptyMap(),
    additionalZoneAreas: Map<String, List<MobiusAreaDefinition>> = emptyMap(),
  ): MobiusPlanetDefinition {
    val zones = MobiusLocationCatalog.locations.map { loc ->
      val zoneId = canonicalZoneIdForLocation(loc)
      val actAreas = buildActAreasForZone(
        zoneId = zoneId,
        location = loc,
        zonePlayableActs = zonePlayableActs,
        levelsById = levelsById,
      )
      val extraAreas = additionalZoneAreas[zoneId].orEmpty()
      val mergedAreas = (actAreas + extraAreas).sortedBy { it.displayOrder }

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
      )
    }

    return MobiusPlanetDefinition(
      id = PLANET_MOBIUS_ID,
      displayName = PLANET_MOBIUS_NAME,
      description = "Primary planetary world of Mobius Heroes containing canonical geographical Zones and selectable Areas.",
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
  ): MobiusAreaDefinition {
    val unlockRequirement = if (previousLevelId.isNullOrBlank()) {
      AreaUnlockRequirement.AlwaysUnlocked
    } else {
      AreaUnlockRequirement.RequiresLevelCompleted(previousLevelId)
    }
    return MobiusAreaDefinition(
      id = stableActAreaId(summary.zoneId, summary.actNumber),
      parentZoneId = summary.zoneId,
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
   * Resolves a [MobiusZoneDefinition] and all of its Areas against live progression state.
   */
  fun resolveZone(
    zone: MobiusZoneDefinition,
    completedLevelIds: Set<String>,
    unlockedLevelIds: Set<String>,
    completedAreaIds: Set<String>,
    completedZoneIds: Set<String>,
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

    val playableAreas = resolvedAreas.filter { it.definition.hasPlayableContent }
    val completionPercent = if (!hasRealPlayable) {
      null
    } else if (isCompleted) {
      100
    } else if (playableAreas.isNotEmpty()) {
      val completedCount = playableAreas.count { it.isCompleted }
      val computed = ((completedCount.toFloat() / playableAreas.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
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
