package com.example.domain.world

import com.example.domain.level.LevelDefinition

/**
 * Authoritative Area destination categories supported within any Zone on Planet Mobius.
 * Every selectable physical destination a player can enter inside a Zone has an explicit type.
 */
enum class MobiusAreaType(val displayLabel: String) {
  ACT("Act"),
  CITY("City"),
  TOWN("Town"),
  VILLAGE("Village"),
  PUZZLE("Puzzle"),
  RUINS("Ruins"),
  ALTAR("Altar"),
  CHALLENGE("Challenge"),
  SPECIAL_LOCATION("Special Location"),
  STORY_LOCATION("Story Location"),
}

/**
 * Runtime experience contract used by [AreaEntryRouter] when entering an implemented Area.
 */
enum class MobiusAreaEntryMode(val displayLabel: String) {
  SIDE_SCROLL_STAGE("Side-Scroll Stage"),
  ROOM_BASED_EXPLORATION("Room Exploration"),
  PUZZLE_INSTANCE("Puzzle Instance"),
  INTERACTION_ENVIRONMENT("Interactive Environment"),
  CHALLENGE_INSTANCE("Challenge Instance"),
}

/**
 * Explicit unlock rule for entering an Area within its parent Zone.
 */
sealed interface AreaUnlockRequirement {
  data object AlwaysUnlocked : AreaUnlockRequirement

  data class RequiresLevelCompleted(val levelId: String) : AreaUnlockRequirement

  data class RequiresAreaCompleted(val areaId: String) : AreaUnlockRequirement

  data class RequiresZoneCompleted(val zoneId: String) : AreaUnlockRequirement

  data class CustomRule(
    val requirementId: String,
    val summary: String,
  ) : AreaUnlockRequirement
}

/**
 * Pure-Kotlin definition of an internal Room or sub-section contained within a single Area.
 *
 * Rooms belong exclusively to their [parentAreaId] and never automatically appear as independent
 * Areas on the Zone map. A single City, Ruins, or Altar Area can host arbitrarily many Rooms
 * (plazas, marketplaces, shops, chambers, interiors) while retaining one parent Area identity.
 */
data class MobiusRoomDefinition(
  val id: String,
  val parentAreaId: String,
  val displayName: String,
  val description: String? = null,
  val displayOrder: Int = 1,
  val connectedRoomIds: List<String> = emptyList(),
  val isEntryRoom: Boolean = false,
  val roomKind: String? = null,
  val metadata: Map<String, String> = emptyMap(),
)

/**
 * Pure-Kotlin definition of a selectable Area inside a Zone on Planet Mobius.
 *
 * An Area is an actual destination that the player enters from the Zone view (for example:
 * an Act stage, a City, a Town, a Village, a Puzzle chamber, Ruins, an Altar, or a Challenge).
 *
 * Act numbering ([actNumber]) is strictly scoped to [parentZoneId] — never globally across Zones.
 */
data class MobiusAreaDefinition(
  val id: String,
  val parentZoneId: String,
  val displayName: String,
  val description: String? = null,
  val areaType: MobiusAreaType,
  val entryMode: MobiusAreaEntryMode,
  val implementationStatus: LocationImplementationStatus,
  val unlockRequirement: AreaUnlockRequirement = AreaUnlockRequirement.AlwaysUnlocked,
  val displayOrder: Int = 1,
  val actNumber: Int? = null,
  val environmentId: String? = null,
  val playableLevelId: String? = null,
  val nextLevelId: String? = null,
  val hasBossEncounter: Boolean = false,
  val rooms: List<MobiusRoomDefinition> = emptyList(),
  val runtimeHandlerId: String? = null,
  val metadata: Map<String, String> = emptyMap(),
) {
  /**
   * True only when real production content exists for this Area.
   */
  val hasPlayableContent: Boolean
    get() = implementationStatus == LocationImplementationStatus.IMPLEMENTED ||
      implementationStatus == LocationImplementationStatus.COMPLETED

  val isMultiRoom: Boolean
    get() = rooms.size > 1

  val entryRoom: MobiusRoomDefinition?
    get() = rooms.firstOrNull { it.isEntryRoom } ?: rooms.minByOrNull { it.displayOrder }

  fun roomById(roomId: String): MobiusRoomDefinition? = rooms.firstOrNull { it.id == roomId }

  fun connectedRoomsFor(roomId: String): List<MobiusRoomDefinition> {
    val current = roomById(roomId) ?: return emptyList()
    val roomIndex = rooms.associateBy { it.id }
    return current.connectedRoomIds.mapNotNull { roomIndex[it] }
  }

  fun resolveDisplayStatus(
    isUnlocked: Boolean,
    isCompleted: Boolean,
  ): LocationImplementationStatus = when (implementationStatus) {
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
  }
}

/**
 * Pure-Kotlin definition of a geographical Zone on a Planet (currently Planet Mobius).
 *
 * Bridges the canonical 45-entry [MobiusLocationCatalog] (via [locationCatalogId]) and legacy
 * campaign progression IDs (via [legacyWorldZoneId]) to the authoritative Planet -> Zone -> Area -> Room hierarchy.
 */
data class MobiusZoneDefinition(
  val id: String,
  val parentPlanetId: String,
  val locationCatalogId: String,
  val displayName: String,
  val regionGroup: MobiusRegionGroup,
  val anchor: GeographicAnchor,
  val implementationStatus: LocationImplementationStatus,
  val isUnlockedByDefault: Boolean = false,
  val legacyWorldZoneId: String? = null,
  val environmentId: String? = null,
  val description: String? = null,
  val artworkResName: String? = null,
  val areas: List<MobiusAreaDefinition> = emptyList(),
) {
  val hasPlayableContent: Boolean
    get() = implementationStatus == LocationImplementationStatus.IMPLEMENTED ||
      implementationStatus == LocationImplementationStatus.COMPLETED

  val actAreas: List<MobiusAreaDefinition>
    get() = areas
      .filter { it.areaType == MobiusAreaType.ACT }
      .sortedBy { it.actNumber ?: it.displayOrder }

  fun areaById(areaId: String): MobiusAreaDefinition? = areas.firstOrNull { it.id == areaId }

  fun areaByLevelId(levelId: String): MobiusAreaDefinition? =
    areas.firstOrNull { it.playableLevelId == levelId }

  fun areaByActNumber(actNumber: Int): MobiusAreaDefinition? =
    areas.firstOrNull { it.areaType == MobiusAreaType.ACT && it.actNumber == actNumber }
}

/**
 * Pure-Kotlin root world definition representing a Planet (Planet Mobius) and all of its Zones.
 */
data class MobiusPlanetDefinition(
  val id: String,
  val displayName: String,
  val description: String,
  val defaultCenterLonDeg: Float,
  val defaultCenterLatDeg: Float,
  val zones: List<MobiusZoneDefinition>,
) {
  fun zoneById(zoneId: String): MobiusZoneDefinition? = zones.firstOrNull { it.id == zoneId }

  fun zoneByLocationCatalogId(locationCatalogId: String): MobiusZoneDefinition? =
    zones.firstOrNull { it.locationCatalogId == locationCatalogId }

  fun zoneByLegacyWorldZoneId(legacyZoneId: String): MobiusZoneDefinition? =
    zones.firstOrNull { it.legacyWorldZoneId == legacyZoneId || it.id == legacyZoneId }

  fun areasForZone(zoneId: String): List<MobiusAreaDefinition> =
    zoneById(zoneId)?.areas.orEmpty().sortedBy { it.displayOrder }

  fun areaById(areaId: String): MobiusAreaDefinition? =
    zones.firstNotNullOfOrNull { it.areaById(areaId) }

  fun areaByLevelId(levelId: String): MobiusAreaDefinition? =
    zones.firstNotNullOfOrNull { it.areaByLevelId(levelId) }

  val allAreas: List<MobiusAreaDefinition>
    get() = zones.flatMap { it.areas }
}

/**
 * Runtime-resolved view of an Area combining its static [MobiusAreaDefinition] with live progression.
 */
data class ResolvedMobiusArea(
  val definition: MobiusAreaDefinition,
  val displayStatus: LocationImplementationStatus,
  val isUnlocked: Boolean,
  val isCompleted: Boolean,
  val activeRoomId: String? = definition.entryRoom?.id,
) {
  val id: String get() = definition.id
  val parentZoneId: String get() = definition.parentZoneId
  val displayName: String get() = definition.displayName
  val areaType: MobiusAreaType get() = definition.areaType
  val entryMode: MobiusAreaEntryMode get() = definition.entryMode
  val canEnterArea: Boolean get() = definition.hasPlayableContent && isUnlocked
}

/**
 * Runtime-resolved view of a Zone combining its static [MobiusZoneDefinition] with resolved Areas
 * and synchronized campaign progress.
 */
data class ResolvedMobiusZone(
  val definition: MobiusZoneDefinition,
  val displayStatus: LocationImplementationStatus,
  val isUnlocked: Boolean,
  val isCompleted: Boolean,
  val completionPercent: Int?,
  val areas: List<ResolvedMobiusArea>,
) {
  val id: String get() = definition.id
  val locationCatalogId: String get() = definition.locationCatalogId
  val displayName: String get() = definition.displayName
  val playableAreaCount: Int get() = areas.count { it.definition.hasPlayableContent }
  val playableActCount: Int get() = areas.count { it.areaType == MobiusAreaType.ACT && it.definition.hasPlayableContent }
  val canEnterZone: Boolean get() = definition.hasPlayableContent && isUnlocked
}

/**
 * Validation issue raised by [WorldHierarchyValidator].
 */
data class WorldHierarchyValidationIssue(
  val code: String,
  val path: String,
  val message: String,
)

/**
 * Immutable validation report for a [MobiusPlanetDefinition] or set of Zone levels.
 */
data class WorldHierarchyValidationReport(
  val issues: List<WorldHierarchyValidationIssue>,
) {
  val isValid: Boolean get() = issues.isEmpty()
}

/**
 * Pure-Kotlin structural validator for the Planet -> Zone -> Area -> Room hierarchy.
 *
 * Enforces:
 * - Unique stable IDs across Planets, Zones, Areas, and Rooms
 * - Strict parent references (Zone -> Planet, Area -> Zone, Room -> Area)
 * - Independent Act numbering per Zone (unique within each Zone, never globally forced)
 * - Valid Room connectivity strictly scoped to the same parent Area
 * - Honest ACT Area configuration (positive actNumber, SIDE_SCROLL_STAGE entry mode, level link when implemented)
 */
object WorldHierarchyValidator {

  private val STABLE_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]*$")

  fun validatePlanet(planet: MobiusPlanetDefinition): WorldHierarchyValidationReport {
    val issues = mutableListOf<WorldHierarchyValidationIssue>()

    if (!STABLE_ID_REGEX.matches(planet.id)) {
      issues.add(
        WorldHierarchyValidationIssue(
          code = "INVALID_PLANET_ID",
          path = "planet.id",
          message = "Planet id '${planet.id}' must match stable lowercase slug format.",
        ),
      )
    }
    if (planet.displayName.isBlank()) {
      issues.add(
        WorldHierarchyValidationIssue(
          code = "BLANK_PLANET_NAME",
          path = "planet.displayName",
          message = "Planet displayName must not be blank.",
        ),
      )
    }

    val seenZoneIds = mutableSetOf<String>()
    val seenLocationCatalogIds = mutableSetOf<String>()
    val seenAreaIds = mutableSetOf<String>()
    val seenLevelIds = mutableSetOf<String>()
    val seenRoomIds = mutableSetOf<String>()

    planet.zones.forEachIndexed { zIdx, zone ->
      val zPath = "zones[$zIdx](${zone.id})"
      if (!STABLE_ID_REGEX.matches(zone.id)) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "INVALID_ZONE_ID",
            path = "$zPath.id",
            message = "Zone id '${zone.id}' must match stable lowercase slug format.",
          ),
        )
      }
      if (!seenZoneIds.add(zone.id)) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "DUPLICATE_ZONE_ID",
            path = "$zPath.id",
            message = "Duplicate zone id '${zone.id}'.",
          ),
        )
      }
      if (!seenLocationCatalogIds.add(zone.locationCatalogId)) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "DUPLICATE_LOCATION_CATALOG_ID",
            path = "$zPath.locationCatalogId",
            message = "Duplicate locationCatalogId '${zone.locationCatalogId}' across zones.",
          ),
        )
      }
      if (zone.parentPlanetId != planet.id) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "MISMATCHED_ZONE_PARENT_PLANET",
            path = "$zPath.parentPlanetId",
            message = "Zone '${zone.id}' references parentPlanetId '${zone.parentPlanetId}' instead of '${planet.id}'.",
          ),
        )
      }
      if (zone.displayName.isBlank()) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "BLANK_ZONE_NAME",
            path = "$zPath.displayName",
            message = "Zone '${zone.id}' displayName must not be blank.",
          ),
        )
      }

      // Act numbers must be unique WITHIN this Zone (never globally across different Zones).
      val seenActNumbersInZone = mutableSetOf<Int>()

      zone.areas.forEachIndexed { aIdx, area ->
        val aPath = "$zPath.areas[$aIdx](${area.id})"
        if (!STABLE_ID_REGEX.matches(area.id)) {
          issues.add(
            WorldHierarchyValidationIssue(
              code = "INVALID_AREA_ID",
              path = "$aPath.id",
              message = "Area id '${area.id}' must match stable lowercase slug format.",
            ),
          )
        }
        if (!seenAreaIds.add(area.id)) {
          issues.add(
            WorldHierarchyValidationIssue(
              code = "DUPLICATE_AREA_ID",
              path = "$aPath.id",
              message = "Duplicate area id '${area.id}'.",
            ),
          )
        }
        if (area.parentZoneId != zone.id) {
          issues.add(
            WorldHierarchyValidationIssue(
              code = "MISMATCHED_AREA_PARENT_ZONE",
              path = "$aPath.parentZoneId",
              message = "Area '${area.id}' references parentZoneId '${area.parentZoneId}' instead of '${zone.id}'.",
            ),
          )
        }
        if (area.displayName.isBlank()) {
          issues.add(
            WorldHierarchyValidationIssue(
              code = "BLANK_AREA_NAME",
              path = "$aPath.displayName",
              message = "Area '${area.id}' displayName must not be blank.",
            ),
          )
        }

        if (area.areaType == MobiusAreaType.ACT) {
          val actNo = area.actNumber
          if (actNo == null || actNo < 1) {
            issues.add(
              WorldHierarchyValidationIssue(
                code = "INVALID_ACT_NUMBER",
                path = "$aPath.actNumber",
                message = "ACT area '${area.id}' must define actNumber >= 1.",
              ),
            )
          } else if (!seenActNumbersInZone.add(actNo)) {
            issues.add(
              WorldHierarchyValidationIssue(
                code = "DUPLICATE_ACT_NUMBER_IN_ZONE",
                path = "$aPath.actNumber",
                message = "Zone '${zone.id}' defines duplicate Act number $actNo on area '${area.id}'.",
              ),
            )
          }
          if (area.entryMode != MobiusAreaEntryMode.SIDE_SCROLL_STAGE) {
            issues.add(
              WorldHierarchyValidationIssue(
                code = "INVALID_ACT_ENTRY_MODE",
                path = "$aPath.entryMode",
                message = "ACT area '${area.id}' must use SIDE_SCROLL_STAGE entryMode, got ${area.entryMode}.",
              ),
            )
          }
          if (area.hasPlayableContent && area.playableLevelId.isNullOrBlank()) {
            issues.add(
              WorldHierarchyValidationIssue(
                code = "MISSING_ACT_LEVEL_ID",
                path = "$aPath.playableLevelId",
                message = "Implemented ACT area '${area.id}' must link to a valid playableLevelId.",
              ),
            )
          }
        }

        area.playableLevelId?.takeIf { it.isNotBlank() }?.let { levelId ->
          if (!seenLevelIds.add(levelId)) {
            issues.add(
              WorldHierarchyValidationIssue(
                code = "DUPLICATE_AREA_LEVEL_LINK",
                path = "$aPath.playableLevelId",
                message = "Multiple areas reference the same playableLevelId '$levelId'.",
              ),
            )
          }
        }

        validateRooms(area, aPath, seenRoomIds, issues)
      }
    }

    return WorldHierarchyValidationReport(issues.toList())
  }

  /**
   * Validates independent per-Zone act numbering across a collection of [LevelDefinition]s.
   * Multiple Zones may freely reuse Act 1, Act 2, Act 3, etc., while duplicate act numbers
   * inside the same Zone fail validation.
   */
  fun validatePerZoneActNumbering(levels: List<LevelDefinition>): WorldHierarchyValidationReport {
    val issues = mutableListOf<WorldHierarchyValidationIssue>()
    val seenLevelIds = mutableSetOf<String>()
    val actsByZone = mutableMapOf<String, MutableSet<Int>>()

    levels.forEach { lvl ->
      if (!seenLevelIds.add(lvl.id)) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "DUPLICATE_LEVEL_ID",
            path = "levels.${lvl.id}",
            message = "Duplicate level id '${lvl.id}'.",
          ),
        )
      }
      if (lvl.actNumber < 1) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "INVALID_ACT_NUMBER",
            path = "levels.${lvl.id}.actNumber",
            message = "Level '${lvl.id}' actNumber must be >= 1, got ${lvl.actNumber}.",
          ),
        )
      } else {
        val zoneSet = actsByZone.getOrPut(lvl.zoneId) { mutableSetOf() }
        if (!zoneSet.add(lvl.actNumber)) {
          issues.add(
            WorldHierarchyValidationIssue(
              code = "DUPLICATE_ACT_NUMBER_IN_ZONE",
              path = "levels.${lvl.id}.actNumber",
              message = "Zone '${lvl.zoneId}' defines duplicate Act ${lvl.actNumber} on level '${lvl.id}'.",
            ),
          )
        }
      }
    }
    return WorldHierarchyValidationReport(issues.toList())
  }

  private fun validateRooms(
    area: MobiusAreaDefinition,
    areaPath: String,
    seenRoomIds: MutableSet<String>,
    issues: MutableList<WorldHierarchyValidationIssue>,
  ) {
    if (area.rooms.isEmpty()) return

    val roomIdsInArea = area.rooms.map { it.id }.toSet()
    val entryRooms = area.rooms.filter { it.isEntryRoom }
    if (entryRooms.size > 1) {
      issues.add(
        WorldHierarchyValidationIssue(
          code = "MULTIPLE_ENTRY_ROOMS",
          path = "$areaPath.rooms",
          message = "Area '${area.id}' declares ${entryRooms.size} entry rooms; at most one should be marked isEntryRoom.",
        ),
      )
    }

    area.rooms.forEachIndexed { rIdx, room ->
      val rPath = "$areaPath.rooms[$rIdx](${room.id})"
      if (!STABLE_ID_REGEX.matches(room.id)) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "INVALID_ROOM_ID",
            path = "$rPath.id",
            message = "Room id '${room.id}' must match stable lowercase slug format.",
          ),
        )
      }
      if (!seenRoomIds.add(room.id)) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "DUPLICATE_ROOM_ID",
            path = "$rPath.id",
            message = "Duplicate room id '${room.id}'.",
          ),
        )
      }
      if (room.parentAreaId != area.id) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "MISMATCHED_ROOM_PARENT_AREA",
            path = "$rPath.parentAreaId",
            message = "Room '${room.id}' references parentAreaId '${room.parentAreaId}' instead of '${area.id}'.",
          ),
        )
      }
      if (room.displayName.isBlank()) {
        issues.add(
          WorldHierarchyValidationIssue(
            code = "BLANK_ROOM_NAME",
            path = "$rPath.displayName",
            message = "Room '${room.id}' displayName must not be blank.",
          ),
        )
      }
      room.connectedRoomIds.forEach { targetId ->
        if (targetId !in roomIdsInArea) {
          issues.add(
            WorldHierarchyValidationIssue(
              code = "UNRESOLVED_ROOM_CONNECTION",
              path = "$rPath.connectedRoomIds",
              message = "Room '${room.id}' connects to unknown or out-of-area room '$targetId'.",
            ),
          )
        }
      }
    }
  }
}
