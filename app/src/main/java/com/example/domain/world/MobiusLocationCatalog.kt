package com.example.domain.world

/**
 * Single centralized canonical catalog of all approved Planet Mobius locations (45 total).
 *
 * Strictly excludes:
 * - Sonic Mania zones (Studiopolis, Press Garden, Mirage Saloon, Titanic Monarch)
 * - Off-world / space destinations (Little Planet, Death Egg, Space Colony ARK, Egg Carrier)
 * - Generic unidentified facilities and duplicate recurring entries
 *
 * Unimplemented entries deliberately omit fabricated missions, acts, artwork references,
 * or completion percentages.
 */
object MobiusLocationCatalog {

  const val FRONTIER_COAST_ID = "frontier_coast"
  const val CANYON_RUN_ID = "canyon_run"

  val DEFAULT_CENTER_LON_DEG: Float = -14f
  val DEFAULT_CENTER_LAT_DEG: Float = 4f

  val excludedSonicManiaNames: Set<String> = setOf(
    "Studiopolis Zone",
    "Press Garden Zone",
    "Mirage Saloon Zone",
    "Titanic Monarch Zone",
  )

  val excludedOffWorldNames: Set<String> = setOf(
    "Little Planet",
    "Death Egg",
    "Space Colony ARK",
    "Egg Carrier",
  )

  val locations: List<MobiusLocationDefinition> = listOf(
    // A. Frontier Coast — IMPLEMENTED (Zone 1, 3 repository-backed playable acts)
    MobiusLocationDefinition(
      id = FRONTIER_COAST_ID,
      displayName = "Frontier Coast",
      regionGroup = MobiusRegionGroup.FRONTIER_COAST,
      anchor = GeographicAnchor(latitudeDeg = 6f, longitudeDeg = -18f),
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      isUnlockedByDefault = true,
      isDiscoveredByDefault = true,
      associatedZoneId = "zone_1",
      linkedEnvironmentId = "env_coast",
      description = "Sunlit coastal frontier spanning three playable acts and the Coastal Scout Mech finale.",
      artworkResName = "img_env_coast_parallax",
    ),

    // B. Canyon Run — PLANNED (Zone 2 future destination, not yet playable)
    MobiusLocationDefinition(
      id = CANYON_RUN_ID,
      displayName = "Canyon Run",
      regionGroup = MobiusRegionGroup.CANYON_RUN,
      anchor = GeographicAnchor(latitudeDeg = -8f, longitudeDeg = 24f),
      implementationStatus = LocationImplementationStatus.PLANNED,
      isUnlockedByDefault = false,
      isDiscoveredByDefault = true,
      associatedZoneId = "zone_2",
      description = "Planned second playable zone. Production level definitions are not yet implemented.",
    ),

    // C. Classic Sonic locations (6)
    placeholder(
      id = "green_hill_zone",
      name = "Green Hill Zone",
      group = MobiusRegionGroup.CLASSIC_SONIC,
      lat = 18f,
      lon = -52f,
    ),
    placeholder(
      id = "marble_zone",
      name = "Marble Zone",
      group = MobiusRegionGroup.CLASSIC_SONIC,
      lat = -4f,
      lon = -72f,
    ),
    placeholder(
      id = "spring_yard_zone",
      name = "Spring Yard Zone",
      group = MobiusRegionGroup.CLASSIC_SONIC,
      lat = 28f,
      lon = -38f,
    ),
    placeholder(
      id = "labyrinth_zone",
      name = "Labyrinth Zone",
      group = MobiusRegionGroup.CLASSIC_SONIC,
      lat = -24f,
      lon = -60f,
    ),
    placeholder(
      id = "star_light_zone",
      name = "Star Light Zone",
      group = MobiusRegionGroup.CLASSIC_SONIC,
      lat = 12f,
      lon = -88f,
    ),
    placeholder(
      id = "scrap_brain_zone",
      name = "Scrap Brain Zone",
      group = MobiusRegionGroup.CLASSIC_SONIC,
      lat = -16f,
      lon = -98f,
    ),

    // D. Sonic 2 locations (8)
    placeholder(
      id = "emerald_hill_zone",
      name = "Emerald Hill Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = 24f,
      lon = 54f,
    ),
    placeholder(
      id = "chemical_plant_zone",
      name = "Chemical Plant Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = 16f,
      lon = 78f,
    ),
    placeholder(
      id = "aquatic_ruin_zone",
      name = "Aquatic Ruin Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = -4f,
      lon = 64f,
    ),
    placeholder(
      id = "casino_night_zone",
      name = "Casino Night Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = 28f,
      lon = 94f,
    ),
    placeholder(
      id = "hill_top_zone",
      name = "Hill Top Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = 38f,
      lon = 84f,
    ),
    placeholder(
      id = "mystic_cave_zone",
      name = "Mystic Cave Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = -12f,
      lon = 106f,
    ),
    placeholder(
      id = "oil_ocean_zone",
      name = "Oil Ocean Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = -28f,
      lon = 70f,
    ),
    placeholder(
      id = "metropolis_zone",
      name = "Metropolis Zone",
      group = MobiusRegionGroup.SONIC_2,
      lat = 12f,
      lon = 116f,
    ),

    // E. Angel Island locations (12)
    placeholder(
      id = "angel_island",
      name = "Angel Island",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 26f,
      lon = -138f,
    ),
    placeholder(
      id = "hydrocity_zone",
      name = "Hydrocity Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 8f,
      lon = -122f,
    ),
    placeholder(
      id = "marble_garden_zone",
      name = "Marble Garden Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 12f,
      lon = -150f,
    ),
    placeholder(
      id = "carnival_night_zone",
      name = "Carnival Night Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 28f,
      lon = -114f,
    ),
    placeholder(
      id = "ice_cap_zone",
      name = "Ice Cap Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 48f,
      lon = -132f,
    ),
    placeholder(
      id = "launch_base_zone",
      name = "Launch Base Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 24f,
      lon = -162f,
    ),
    placeholder(
      id = "mushroom_hill_zone",
      name = "Mushroom Hill Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = -6f,
      lon = -146f,
    ),
    placeholder(
      id = "flying_battery_zone",
      name = "Flying Battery Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 36f,
      lon = -124f,
    ),
    placeholder(
      id = "sandopolis_zone",
      name = "Sandopolis Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = -14f,
      lon = -164f,
    ),
    placeholder(
      id = "lava_reef_zone",
      name = "Lava Reef Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = -28f,
      lon = -142f,
    ),
    placeholder(
      id = "hidden_palace_zone",
      name = "Hidden Palace Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = -18f,
      lon = -128f,
    ),
    placeholder(
      id = "sky_sanctuary_zone",
      name = "Sky Sanctuary Zone",
      group = MobiusRegionGroup.ANGEL_ISLAND,
      lat = 40f,
      lon = -152f,
    ),

    // F. Additional classic and 8-bit locations (17)
    placeholder(
      id = "bridge_zone",
      name = "Bridge Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 34f,
      lon = -18f,
    ),
    placeholder(
      id = "jungle_zone",
      name = "Jungle Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -28f,
      lon = 10f,
    ),
    placeholder(
      id = "sky_base_zone",
      name = "Sky Base Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 44f,
      lon = 12f,
    ),
    placeholder(
      id = "underground_zone",
      name = "Underground Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -22f,
      lon = 138f,
    ),
    placeholder(
      id = "sky_high_zone",
      name = "Sky High Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 36f,
      lon = 146f,
    ),
    placeholder(
      id = "aqua_lake_zone",
      name = "Aqua Lake Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 12f,
      lon = 158f,
    ),
    placeholder(
      id = "gimmick_mountain_zone",
      name = "Gimmick Mountain Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 20f,
      lon = 134f,
    ),
    placeholder(
      id = "scrambled_egg_zone",
      name = "Scrambled Egg Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -6f,
      lon = 168f,
    ),
    placeholder(
      id = "crystal_egg_zone",
      name = "Crystal Egg Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -36f,
      lon = 154f,
    ),
    placeholder(
      id = "turquoise_hill_zone",
      name = "Turquoise Hill Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 26f,
      lon = 172f,
    ),
    placeholder(
      id = "gigalopolis_zone",
      name = "Gigalopolis Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -4f,
      lon = 128f,
    ),
    placeholder(
      id = "sleeping_egg_zone",
      name = "Sleeping Egg Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -36f,
      lon = -8f,
    ),
    placeholder(
      id = "mecha_green_hill_zone",
      name = "Mecha Green Hill Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -34f,
      lon = -36f,
    ),
    placeholder(
      id = "electric_egg_zone",
      name = "Electric Egg Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = 40f,
      lon = 36f,
    ),
    placeholder(
      id = "yellow_desert_zone",
      name = "Yellow Desert Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -26f,
      lon = 44f,
    ),
    placeholder(
      id = "blue_marine_zone",
      name = "Blue Marine Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -40f,
      lon = -78f,
    ),
    placeholder(
      id = "red_volcano_zone",
      name = "Red Volcano Zone",
      group = MobiusRegionGroup.CLASSIC_AND_8BIT,
      lat = -38f,
      lon = 94f,
    ),
  )

  private val byId: Map<String, MobiusLocationDefinition> = locations.associateBy { it.id }

  fun findById(locationId: String): MobiusLocationDefinition? = byId[locationId]

  fun findByZoneId(zoneId: String): MobiusLocationDefinition? =
    locations.firstOrNull { it.associatedZoneId == zoneId }

  fun byRegion(regionGroup: MobiusRegionGroup): List<MobiusLocationDefinition> =
    locations.filter { it.regionGroup == regionGroup }

  private fun placeholder(
    id: String,
    name: String,
    group: MobiusRegionGroup,
    lat: Float,
    lon: Float,
  ): MobiusLocationDefinition = MobiusLocationDefinition(
    id = id,
    displayName = name,
    regionGroup = group,
    anchor = GeographicAnchor(latitudeDeg = lat, longitudeDeg = lon),
    implementationStatus = LocationImplementationStatus.PLACEHOLDER,
    isUnlockedByDefault = false,
    isDiscoveredByDefault = true,
  )
}
