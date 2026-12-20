package com.example.domain.world

/**
 * Explicit implementation status for each canonical location on Planet Mobius.
 * Kept strictly separate from runtime unlock state so placeholder destinations
 * remain visible without ever masquerading as playable content.
 */
enum class LocationImplementationStatus(val displayLabel: String) {
  IMPLEMENTED("Implemented"),
  PLANNED("Planned"),
  PLACEHOLDER("Future Destination"),
  LOCKED("Locked"),
  COMPLETED("Completed"),
}

/**
 * Geographic / source grouping for Planet Mobius locations.
 * Each canonical location appears exactly once across all groups.
 */
enum class MobiusRegionGroup(
  val label: String,
  val accentColorHex: Long,
) {
  FRONTIER_COAST("Frontier Coast", 0xFF0077FF),
  CANYON_RUN("Canyon Run", 0xFFE65100),
  CLASSIC_SONIC("Classic Sonic", 0xFF009B5A),
  SONIC_2("Sonic 2", 0xFF00A8CC),
  ANGEL_ISLAND("Angel Island", 0xFF7B3FE4),
  CLASSIC_AND_8BIT("Classic & 8-Bit", 0xFFD97706),
}

/**
 * Geographic anchor on the rotatable Planet Mobius globe.
 * Latitude is in [-90, 90] (north positive); longitude is in [-180, 180] (east positive).
 * Marked conceptual until final cartography artwork replaces the placeholder layout.
 */
data class GeographicAnchor(
  val latitudeDeg: Float,
  val longitudeDeg: Float,
  val isConceptualPlaceholder: Boolean = true,
)

/**
 * Reusable descriptor for one exploration-grid destination inside a location.
 * Supports expanding any location with multiple grid branches in the future.
 */
data class LocationGridDestination(
  val id: String,
  val stableCode: String,
  val label: String,
  val isImplemented: Boolean = false,
)

/**
 * Canonical, pure-Kotlin domain definition for a single unique Planet Mobius location.
 *
 * Unimplemented locations intentionally leave [description], [artworkResName], [completionPercent],
 * acts, missions, challenges, and secrets empty/null rather than fabricating placeholder content.
 */
data class MobiusLocationDefinition(
  val id: String,
  val displayName: String,
  val regionGroup: MobiusRegionGroup,
  val anchor: GeographicAnchor,
  val implementationStatus: LocationImplementationStatus,
  val isUnlockedByDefault: Boolean = false,
  val isDiscoveredByDefault: Boolean = true,
  val associatedZoneId: String? = null,
  val linkedEnvironmentId: String? = null,
  val description: String? = null,
  val artworkResName: String? = null,
  val gridDestinations: List<LocationGridDestination> = emptyList(),
  val availableActIds: List<String> = emptyList(),
  val availableMissionIds: List<String> = emptyList(),
  val availableChallengeIds: List<String> = emptyList(),
  val availableSecretIds: List<String> = emptyList(),
  val completionPercent: Int? = null,
) {
  /**
   * True only when real production content exists for this location.
   */
  val hasPlayableContent: Boolean
    get() = implementationStatus == LocationImplementationStatus.IMPLEMENTED ||
      implementationStatus == LocationImplementationStatus.COMPLETED

  /**
   * Combines static [implementationStatus] with runtime unlock/completion state
   * without conflating "planned/placeholder" with "implemented but locked".
   */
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
 * Resolved presentation state for a location combining the canonical catalog record
 * with runtime repository acts and campaign completion state.
 */
data class ResolvedMobiusLocation(
  val definition: MobiusLocationDefinition,
  val displayStatus: LocationImplementationStatus,
  val isUnlocked: Boolean,
  val isCompleted: Boolean,
  val completionPercent: Int?,
  val playableActCount: Int,
  val availableDestinationCount: Int = 0,
  val playableAreaCount: Int = playableActCount,
  val isSubZone: Boolean = false,
  val parentZoneDisplayName: String? = null,
  val subZoneCount: Int = 0,
) {
  val id: String get() = definition.id
  val displayName: String get() = definition.displayName
  val canEnterLocation: Boolean
    get() = definition.hasPlayableContent && isUnlocked && definition.associatedZoneId != null
}
