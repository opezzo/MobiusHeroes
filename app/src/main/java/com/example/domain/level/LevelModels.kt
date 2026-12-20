package com.example.domain.level

/**
 * Schema versioning contract for data-driven Mobius Heroes level definitions.
 */
object LevelSchemaVersion {
  const val CURRENT: Int = 1
  val SUPPORTED_VERSIONS: Set<Int> = setOf(CURRENT)

  fun isSupported(version: Int): Boolean = version in SUPPORTED_VERSIONS
}

/**
 * Documented asset-reference convention shared across level JSON definitions and validators.
 *
 * Supported formats:
 * - `asset:<relative/path>` — file packaged under `app/src/main/assets/` (lowercase, no `..`)
 * - `drawable:<resource_name>` — Android drawable resource identifier (`[a-z][a-z0-9_]*`)
 * - `placeholder:<category/name>` — explicit pre-production placeholder identifier
 */
object LevelAssetRefConvention {
  const val SCHEME_ASSET: String = "asset:"
  const val SCHEME_DRAWABLE: String = "drawable:"
  const val SCHEME_PLACEHOLDER: String = "placeholder:"

  val ALLOWED_SCHEMES: Set<String> = setOf(
    SCHEME_ASSET,
    SCHEME_DRAWABLE,
    SCHEME_PLACEHOLDER,
  )
}

/**
 * High-level gameplay role of a placed level object.
 */
enum class LevelObjectCategory {
  COLLECTIBLE,
  TRAVERSAL,
  HAZARD,
  CHECKPOINT,
  GOAL,
  BOSS_TRIGGER,
  DECOR,
  EXTENSION,
}

/**
 * Stable, non-executable object-type identifiers supported by reusable engine components.
 *
 * Future zone-specific object types can either be added here or declared with the
 * `ext:<namespace>.<type>` prefix (paired with [LevelObjectCategory.EXTENSION]).
 */
object LevelObjectTypes {
  const val EXTENSION_PREFIX: String = "ext:"

  // Collectibles
  const val RING: String = "collectible.ring"
  const val RING_LINE: String = "collectible.ring_line"
  const val RING_ARC: String = "collectible.ring_arc"
  const val CHAOS_SHARD: String = "collectible.chaos_shard"
  const val SPECIAL_EMBLEM: String = "collectible.special_emblem"

  // Traversal objects
  const val SPRING_UP: String = "traversal.spring_up"
  const val SPRING_DIAGONAL: String = "traversal.spring_diagonal"
  const val SPEED_BOOSTER: String = "traversal.speed_booster"
  const val DASH_RING: String = "traversal.dash_ring"
  const val JUMP_RAMP: String = "traversal.jump_ramp"
  const val BREAKABLE_WALL: String = "traversal.breakable_wall"
  const val ZIP_RAIL: String = "traversal.zip_rail"

  // Hazards
  const val SPIKES: String = "hazard.spikes"
  const val PATROL_BADNIK: String = "hazard.patrol_badnik"
  const val TURRET_BADNIK: String = "hazard.turret_badnik"
  const val FALLING_ROCK: String = "hazard.falling_rock"
  const val ENERGY_BARRIER: String = "hazard.energy_barrier"

  // Progression & stage flow
  const val CHECKPOINT_POST: String = "progression.checkpoint_post"
  const val GOAL_SIGNPOST: String = "progression.goal_signpost"
  const val BOSS_ARENA_TRIGGER: String = "progression.boss_arena_trigger"

  // Non-colliding environmental props
  const val PROP_STATIC: String = "decor.prop_static"
  const val PROP_ANIMATED: String = "decor.prop_animated"

  val CANONICAL_CATEGORIES: Map<String, LevelObjectCategory> = mapOf(
    RING to LevelObjectCategory.COLLECTIBLE,
    RING_LINE to LevelObjectCategory.COLLECTIBLE,
    RING_ARC to LevelObjectCategory.COLLECTIBLE,
    CHAOS_SHARD to LevelObjectCategory.COLLECTIBLE,
    SPECIAL_EMBLEM to LevelObjectCategory.COLLECTIBLE,
    SPRING_UP to LevelObjectCategory.TRAVERSAL,
    SPRING_DIAGONAL to LevelObjectCategory.TRAVERSAL,
    SPEED_BOOSTER to LevelObjectCategory.TRAVERSAL,
    DASH_RING to LevelObjectCategory.TRAVERSAL,
    JUMP_RAMP to LevelObjectCategory.TRAVERSAL,
    BREAKABLE_WALL to LevelObjectCategory.TRAVERSAL,
    ZIP_RAIL to LevelObjectCategory.TRAVERSAL,
    SPIKES to LevelObjectCategory.HAZARD,
    PATROL_BADNIK to LevelObjectCategory.HAZARD,
    TURRET_BADNIK to LevelObjectCategory.HAZARD,
    FALLING_ROCK to LevelObjectCategory.HAZARD,
    ENERGY_BARRIER to LevelObjectCategory.HAZARD,
    CHECKPOINT_POST to LevelObjectCategory.CHECKPOINT,
    GOAL_SIGNPOST to LevelObjectCategory.GOAL,
    BOSS_ARENA_TRIGGER to LevelObjectCategory.BOSS_TRIGGER,
    PROP_STATIC to LevelObjectCategory.DECOR,
    PROP_ANIMATED to LevelObjectCategory.DECOR,
  )

  /**
   * Canonical traversal types that require a positive launch/boost impulse in [TraversalObjectConfig].
   */
  val IMPULSE_REQUIRED_TRAVERSAL_TYPES: Set<String> = setOf(
    SPRING_UP,
    SPRING_DIAGONAL,
    SPEED_BOOSTER,
    DASH_RING,
    JUMP_RAMP,
  )

  fun isCanonical(type: String): Boolean = type in CANONICAL_CATEGORIES

  fun isExtension(type: String): Boolean = type.startsWith(EXTENSION_PREFIX)
}

/**
 * Supported ambient weather types (extensible via `ext:<namespace>.<type>`).
 */
object LevelWeatherTypes {
  const val EXTENSION_PREFIX: String = "ext:"
  const val NONE: String = "none"
  const val RAIN: String = "rain"
  const val SNOW: String = "snow"
  const val LEAVES: String = "leaves"
  const val SEA_SPRAY: String = "sea_spray"
  const val ASH: String = "ash"
  const val SPARKS: String = "sparks"
  const val SANDSTORM: String = "sandstorm"
  const val MIST: String = "mist"

  val CANONICAL_TYPES: Set<String> = setOf(
    NONE,
    RAIN,
    SNOW,
    LEAVES,
    SEA_SPRAY,
    ASH,
    SPARKS,
    SANDSTORM,
    MIST,
  )
}

/**
 * Coarse structural terrain segment classification.
 */
enum class TerrainSegmentKind {
  GROUND,
  PLATFORM,
  SLOPE,
  BRIDGE,
  GAP,
}

/**
 * Spatial progression bounds and baseline auto-scroll pacing for a level.
 * Coordinates use logical world units where X increases forward (left-to-right) and
 * Y increases upward from 0 (bottom floor) to [worldHeightUnits].
 */
data class LevelDimensions(
  val lengthUnits: Float,
  val worldHeightUnits: Float,
  val baselineGroundY: Float,
  val defaultScrollSpeedUnitsPerSec: Float,
)

/**
 * Color palette configuring sky, horizon, ground, and optional ambient tinting.
 * Hex values use `#RRGGBB` or `#AARRGGBB`.
 */
data class LevelPaletteConfig(
  val skyTopHex: String,
  val skyBottomHex: String,
  val horizonAccentHex: String,
  val groundTintHex: String,
  val ambientTintHex: String? = null,
  val ambientTintAlpha: Float? = null,
)

/**
 * Optional fog and stage lighting parameters.
 */
data class LevelAtmosphereConfig(
  val fogEnabled: Boolean = false,
  val fogColorHex: String? = null,
  val fogDensity: Float = 0f,
  val fogNearRatio: Float = 0.25f,
  val fogFarRatio: Float = 0.95f,
  val isDarkStage: Boolean = false,
  val rimLightHex: String? = null,
  val rimLightAlpha: Float? = null,
)

/**
 * Additional weather effect layer for composite atmospheric conditions (e.g. rain + mist).
 */
data class WeatherLayerConfig(
  val type: String,
  val intensity: Float,
  val windVelocityX: Float = 0f,
  val tintHex: String? = null,
  val particleAssetRef: String? = null,
)

/**
 * Optional primary and secondary ambient weather configuration.
 */
data class LevelWeatherConfig(
  val type: String,
  val intensity: Float = 0f,
  val windVelocityX: Float = 0f,
  val tintHex: String? = null,
  val particleAssetRef: String? = null,
  val secondaryLayers: List<WeatherLayerConfig> = emptyList(),
)

/**
 * Complete environment visual configuration for a level.
 */
data class LevelEnvironmentConfig(
  val environmentId: String,
  val biomeId: String,
  val palette: LevelPaletteConfig,
  val atmosphere: LevelAtmosphereConfig? = null,
  val weather: LevelWeatherConfig? = null,
)

/**
 * Single parallax layer descriptor ordered by [depthOrder]
 * (lower values render farther behind gameplay; positive values can render as foreground occluders).
 */
data class ParallaxBandDefinition(
  val id: String,
  val assetRef: String,
  val depthOrder: Int,
  val scrollFactorX: Float,
  val scrollFactorY: Float = 0f,
  val verticalAnchor: Float = 0.5f,
  val scale: Float = 1.0f,
  val repeatX: Boolean = true,
  val mirrorAlternateTiles: Boolean = false,
  val opacity: Float = 1.0f,
  val tintHex: String? = null,
)

/**
 * Structural terrain or platform span inside a level.
 */
data class TerrainSegmentDefinition(
  val id: String,
  val kind: TerrainSegmentKind,
  val startX: Float,
  val endX: Float,
  val startY: Float,
  val endY: Float,
  val oneWay: Boolean = false,
  val surfaceTag: String? = null,
)

/**
 * Tilemap, tileset, and optional structural terrain segments for a level.
 */
data class LevelTerrainDefinition(
  val tilemapRef: String,
  val tilesetRefs: List<String> = emptyList(),
  val tileSizeUnits: Float,
  val segments: List<TerrainSegmentDefinition> = emptyList(),
)

data class CollectibleConfig(
  val itemKind: String,
  val value: Int = 1,
  val count: Int = 1,
  val pattern: String? = null,
  val spacingUnits: Float? = null,
)

data class TraversalObjectConfig(
  val mechanic: String,
  val directionDegrees: Float? = null,
  val impulsePower: Float? = null,
  val durationSeconds: Float? = null,
  val requiredTraversalTag: String? = null,
)

data class HazardConfig(
  val hazardKind: String,
  val damage: Int,
  val knockbackPower: Float? = null,
  val telegraphSeconds: Float? = null,
  val periodSeconds: Float? = null,
  val patrolDistanceUnits: Float? = null,
)

data class CheckpointConfig(
  val orderIndex: Int,
  val respawnOffsetX: Float = 0f,
  val respawnOffsetY: Float = 0f,
)

data class GoalConfig(
  val goalKind: String,
  val nextLevelId: String? = null,
  val triggerBossEncounterId: String? = null,
  val completionRewardTag: String? = null,
)

/**
 * Strongly typed optional component configurations attached to a [LevelObjectPlacement].
 */
data class LevelObjectProperties(
  val collectible: CollectibleConfig? = null,
  val traversal: TraversalObjectConfig? = null,
  val hazard: HazardConfig? = null,
  val checkpoint: CheckpointConfig? = null,
  val goal: GoalConfig? = null,
  val bossEncounterId: String? = null,
  val extraParams: Map<String, String> = emptyMap(),
)

/**
 * Placed gameplay or decorative object inside a level.
 */
data class LevelObjectPlacement(
  val id: String,
  val type: String,
  val category: LevelObjectCategory,
  val x: Float,
  val y: Float,
  val width: Float? = null,
  val height: Float? = null,
  val assetRef: String? = null,
  val tags: Set<String> = emptySet(),
  val properties: LevelObjectProperties = LevelObjectProperties(),
)

/**
 * Declarative reference to a boss encounter embedded within or concluding an Act.
 */
data class BossEncounterReference(
  val id: String,
  val bossId: String,
  val triggerX: Float,
  val arenaStartX: Float,
  val arenaEndX: Float,
  val cameraPreset: String? = null,
  val isActFinale: Boolean = false,
  val assetManifestRef: String? = null,
)

/**
 * Optional descriptive and audio metadata for a level.
 */
data class LevelMetadata(
  val author: String? = null,
  val description: String? = null,
  val recommendedPower: Int? = null,
  val targetDurationSeconds: Int? = null,
  val musicTrackRef: String? = null,
  val ambientAudioRef: String? = null,
  val tags: Set<String> = emptySet(),
  val extra: Map<String, String> = emptyMap(),
)

/**
 * Immutable, engine-agnostic domain contract for one playable Mobius Heroes level (Zone + Act).
 */
data class LevelDefinition(
  val id: String,
  val schemaVersion: Int,
  val zoneId: String,
  val actId: String,
  val actNumber: Int,
  val displayName: String,
  val dimensions: LevelDimensions,
  val environment: LevelEnvironmentConfig,
  val parallaxBands: List<ParallaxBandDefinition>,
  val terrain: LevelTerrainDefinition,
  val objects: List<LevelObjectPlacement>,
  val bossEncounters: List<BossEncounterReference> = emptyList(),
  val metadata: LevelMetadata? = null,
)
