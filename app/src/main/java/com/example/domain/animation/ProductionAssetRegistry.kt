package com.example.domain.animation

/**
 * Metadata describing one parallax backdrop layer registered for an environment ID.
 * Reuses the exact `depthOrder`, `scrollFactorX`, `verticalAnchor`, and `mirrorAlternateTiles`
 * semantics established by Phase 2 level JSON parallax bands.
 */
data class EnvironmentParallaxLayerSpec(
  val layerId: String,
  val environmentId: String,
  val drawableResourceName: String?,
  val depthOrder: Int,
  val scrollFactorX: Float,
  val scrollFactorY: Float = 0f,
  val verticalAnchor: Float = 0.5f,
  val mirrorAlternateTiles: Boolean = true,
  val opacity: Float = 1f,
  val artStatus: ClipArtStatus = ClipArtStatus.PENDING_GENERATION,
) {
  val isProductionReady: Boolean
    get() = artStatus == ClipArtStatus.PACKED_ATLAS && !drawableResourceName.isNullOrBlank()
}

/**
 * Metadata describing one static or animated world-object, terrain-tile, enemy, or boss sprite
 * inside a packed lossless PNG atlas decoded through the shared [SpriteAtlasRepository].
 */
data class WorldObjectSpriteSpec(
  val visualId: String,
  val atlasResourceName: String,
  val atlasWidthPx: Int,
  val atlasHeightPx: Int,
  val frames: List<FrameRect>,
  val fps: Int = 8,
  val loopMode: AnimationLoopMode = AnimationLoopMode.LOOP,
  val pivot: SpritePivot = SpritePivot(0.5f, 1.0f),
  val flipHorizontal: Boolean = false,
  val artStatus: ClipArtStatus = ClipArtStatus.PACKED_ATLAS,
) {
  val isProductionReady: Boolean
    get() = artStatus == ClipArtStatus.PACKED_ATLAS && frames.isNotEmpty() && atlasWidthPx > 0 && atlasHeightPx > 0

  fun frameAt(elapsedSeconds: Double): FrameRect? {
    if (frames.isEmpty()) return null
    if (frames.size == 1 || fps <= 0 || elapsedSeconds <= 0.0) return frames[0]
    val raw = (elapsedSeconds * fps.toDouble()).toInt()
    val idx = when (loopMode) {
      AnimationLoopMode.LOOP -> raw % frames.size
      AnimationLoopMode.ONCE,
      AnimationLoopMode.HOLD,
      -> raw.coerceIn(0, frames.lastIndex)
    }
    return frames[idx]
  }
}

/**
 * Structured diagnostic emitted when validating production assets or resolving a missing asset.
 */
data class ProductionAssetDiagnostic(
  val assetId: String,
  val severity: DiagnosticSeverity,
  val code: String,
  val message: String,
) {
  enum class DiagnosticSeverity {
    INFO,
    WARNING,
    ERROR,
  }
}

/**
 * Summary returned by [ProductionAssetRegistry.validateAll].
 */
data class ProductionAssetValidationReport(
  val diagnostics: List<ProductionAssetDiagnostic>,
  val registeredCharacterIds: Set<String>,
  val registeredEnvironmentIds: Set<String>,
  val registeredWorldVisualIds: Set<String>,
) {
  val hasErrors: Boolean
    get() = diagnostics.any { it.severity == ProductionAssetDiagnostic.DiagnosticSeverity.ERROR }

  val pendingAssets: List<ProductionAssetDiagnostic>
    get() = diagnostics.filter { it.code == "ASSET_PENDING_GENERATION" }
}

/**
 * Central extensible production asset registry for Mobius Heroes environments, world objects,
 * terrain tiles, enemies, and bosses.
 *
 * Built directly on the existing [FrameRect], [SpritePivot], [ClipArtStatus], and
 * [CharacterSpriteRegistry] model so future zones and characters drop in without redesigning
 * the renderer or creating a competing sprite pipeline.
 */
object ProductionAssetRegistry {
  // Canonical packed atlas resource names in res/drawable-nodpi/
  const val ENV_COAST_ID = "env_coast"
  const val ATLAS_FC_OBJECTS_V1 = "fc_objects_atlas_v1"
  const val ATLAS_FC_OBJECTS_W = 1024
  const val ATLAS_FC_OBJECTS_H = 1024

  const val ATLAS_FC_ENEMIES_BOSS_V1 = "fc_enemies_boss_atlas_v1"
  const val ATLAS_FC_ENEMIES_BOSS_W = 1200
  const val ATLAS_FC_ENEMIES_BOSS_H = 896

  const val ATLAS_FC_EXTRAS_V1 = "fc_world_extras_atlas_v1"
  const val ATLAS_FC_EXTRAS_W = 1376
  const val ATLAS_FC_EXTRAS_H = 768

  const val IMG_COAST_SKY_DISTANT = "img_env_coast_sky_distant"
  const val IMG_COAST_VISTA = "img_env_coast_parallax"
  const val IMG_COAST_FG_PALMS = "img_env_coast_fg_palms"

  // Stable visual identifiers for Frontier Coast objects, terrain tiles, enemies, and boss
  const val VIS_SPRING_UP = "fc.spring_up"
  const val VIS_SPRING_DIAGONAL = "fc.spring_diagonal"
  const val VIS_DASH_RING = "fc.dash_ring"
  const val VIS_SPEED_BOOSTER = "fc.speed_booster"
  const val VIS_SPIKES = "fc.spikes"
  const val VIS_CHECKPOINT_OFF = "fc.checkpoint_off"
  const val VIS_CHECKPOINT_ON = "fc.checkpoint_on"
  const val VIS_GOAL_SIGNPOST = "fc.goal_signpost"
  const val VIS_RING = "fc.gold_ring"
  const val VIS_CHAOS_SHARD = "fc.chaos_shard"
  const val VIS_BREAKABLE_WALL = "fc.breakable_wall"
  const val VIS_FALLING_ROCK = "fc.falling_rock"
  const val VIS_BRIDGE_PLANK = "fc.bridge_plank"
  const val VIS_PLATFORM_LEDGE = "fc.platform_ledge"
  const val VIS_GROUND_TILE = "fc.ground_tile"

  // Phase 4D Frontier Coast terrain transitions, coastal water, zip rails & gameplay projectiles
  const val VIS_SLOPE_ASC = "fc.slope_asc"
  const val VIS_SLOPE_DESC = "fc.slope_desc"
  const val VIS_CLIFF_LEFT = "fc.cliff_left"
  const val VIS_CLIFF_RIGHT = "fc.cliff_right"
  const val VIS_WATER_SURFACE = "fc.water_surface"
  const val VIS_WATER_DEEP = "fc.water_deep"
  const val VIS_ZIP_RAIL_SEGMENT = "fc.zip_rail_segment"
  const val VIS_ZIP_RAIL_ANCHOR = "fc.zip_rail_anchor"
  const val VIS_PROJECTILE_TURRET = "fc.projectile_turret"
  const val VIS_PROJECTILE_ENEMY = "fc.projectile_enemy"
  const val VIS_PROJECTILE_BOSS = "fc.projectile_boss"

  const val VIS_ENEMY_CRAB = "fc.enemy_crab_badnik"
  const val VIS_ENEMY_BEETLE = "fc.enemy_beetle"
  const val VIS_ENEMY_HOVER_DRONE = "fc.enemy_hover_drone"
  const val VIS_ENEMY_TURRET = "fc.enemy_turret"
  const val VIS_BOSS_SCOUT_MECH_IDLE = "fc.boss_coastal_scout_mech.idle"
  const val VIS_BOSS_SCOUT_MECH_ATTACK = "fc.boss_coastal_scout_mech.attack"

  // Registered environment parallax layers sorted deterministically by ascending depthOrder
  private val environmentLayers: Map<String, List<EnvironmentParallaxLayerSpec>> = mapOf(
    ENV_COAST_ID to listOf(
      EnvironmentParallaxLayerSpec(
        layerId = "band_sky_clouds",
        environmentId = ENV_COAST_ID,
        drawableResourceName = IMG_COAST_SKY_DISTANT,
        depthOrder = -100,
        scrollFactorX = 0.08f,
        scrollFactorY = 0.02f,
        verticalAnchor = 0.25f,
        mirrorAlternateTiles = true,
        opacity = 1.0f,
        artStatus = ClipArtStatus.PACKED_ATLAS,
      ),
      EnvironmentParallaxLayerSpec(
        layerId = "band_coast_vista",
        environmentId = ENV_COAST_ID,
        drawableResourceName = IMG_COAST_VISTA,
        depthOrder = -30,
        scrollFactorX = 0.45f,
        scrollFactorY = 0.12f,
        verticalAnchor = 0.52f,
        mirrorAlternateTiles = true,
        opacity = 1.0f,
        artStatus = ClipArtStatus.PACKED_ATLAS,
      ),
      EnvironmentParallaxLayerSpec(
        layerId = "band_fg_palms",
        environmentId = ENV_COAST_ID,
        drawableResourceName = IMG_COAST_FG_PALMS,
        depthOrder = 40,
        scrollFactorX = 1.25f,
        scrollFactorY = 0.20f,
        verticalAnchor = 0.85f,
        mirrorAlternateTiles = true,
        opacity = 0.96f,
        artStatus = ClipArtStatus.PACKED_ATLAS,
      ),
    ),
    "env_industrial" to listOf(
      EnvironmentParallaxLayerSpec(
        layerId = "band_industrial_vista",
        environmentId = "env_industrial",
        drawableResourceName = "img_env_industrial_parallax",
        depthOrder = -30,
        scrollFactorX = 0.42f,
        mirrorAlternateTiles = true,
        artStatus = ClipArtStatus.PACKED_ATLAS,
      ),
    ),
    "env_ruins" to listOf(
      EnvironmentParallaxLayerSpec(
        layerId = "band_ruins_vista",
        environmentId = "env_ruins",
        drawableResourceName = "img_env_ruins_parallax",
        depthOrder = -30,
        scrollFactorX = 0.42f,
        mirrorAlternateTiles = true,
        artStatus = ClipArtStatus.PACKED_ATLAS,
      ),
    ),
  )

  private val worldVisuals: Map<String, WorldObjectSpriteSpec> = mapOf(
    // Interactive traversal & progression props (fc_objects_atlas_v1 — 1024x1024)
    VIS_SPRING_UP to WorldObjectSpriteSpec(
      visualId = VIS_SPRING_UP,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 59, y = 41, width = 138, height = 174)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_SPRING_DIAGONAL to WorldObjectSpriteSpec(
      visualId = VIS_SPRING_DIAGONAL,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 296, y = 39, width = 175, height = 179)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_DASH_RING to WorldObjectSpriteSpec(
      visualId = VIS_DASH_RING,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 536, y = 24, width = 208, height = 208)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_SPEED_BOOSTER to WorldObjectSpriteSpec(
      visualId = VIS_SPEED_BOOSTER,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 777, y = 60, width = 238, height = 136)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_SPIKES to WorldObjectSpriteSpec(
      visualId = VIS_SPIKES,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 23, y = 279, width = 210, height = 210)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_CHECKPOINT_OFF to WorldObjectSpriteSpec(
      visualId = VIS_CHECKPOINT_OFF,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 340, y = 263, width = 88, height = 241)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_CHECKPOINT_ON to WorldObjectSpriteSpec(
      visualId = VIS_CHECKPOINT_ON,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 592, y = 263, width = 99, height = 242)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_GOAL_SIGNPOST to WorldObjectSpriteSpec(
      visualId = VIS_GOAL_SIGNPOST,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 794, y = 263, width = 205, height = 241)),
      pivot = SpritePivot(0.5f, 1.0f),
    ),
    VIS_RING to WorldObjectSpriteSpec(
      visualId = VIS_RING,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(
        FrameRect(x = 28, y = 540, width = 200, height = 200),
        FrameRect(x = 310, y = 541, width = 149, height = 196),
      ),
      fps = 6,
      loopMode = AnimationLoopMode.LOOP,
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_CHAOS_SHARD to WorldObjectSpriteSpec(
      visualId = VIS_CHAOS_SHARD,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 579, y = 534, width = 122, height = 212)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_BREAKABLE_WALL to WorldObjectSpriteSpec(
      visualId = VIS_BREAKABLE_WALL,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 792, y = 540, width = 207, height = 202)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_FALLING_ROCK to WorldObjectSpriteSpec(
      visualId = VIS_FALLING_ROCK,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 31, y = 799, width = 194, height = 194)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_BRIDGE_PLANK to WorldObjectSpriteSpec(
      visualId = VIS_BRIDGE_PLANK,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 256, y = 799, width = 256, height = 173)),
      pivot = SpritePivot(0.5f, 0.65f),
    ),
    VIS_PLATFORM_LEDGE to WorldObjectSpriteSpec(
      visualId = VIS_PLATFORM_LEDGE,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 528, y = 808, width = 225, height = 175)),
      pivot = SpritePivot(0.5f, 0.0f),
    ),
    VIS_GROUND_TILE to WorldObjectSpriteSpec(
      visualId = VIS_GROUND_TILE,
      atlasResourceName = ATLAS_FC_OBJECTS_V1,
      atlasWidthPx = ATLAS_FC_OBJECTS_W,
      atlasHeightPx = ATLAS_FC_OBJECTS_H,
      frames = listOf(FrameRect(x = 768, y = 799, width = 256, height = 225)),
      pivot = SpritePivot(0.0f, 0.0f),
    ),

    // Phase 4D terrain slopes, cliff edges, coastal water, zip rails & projectiles (fc_world_extras_atlas_v1 — 1376x768)
    VIS_SLOPE_ASC to WorldObjectSpriteSpec(
      visualId = VIS_SLOPE_ASC,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 6, y = 27, width = 331, height = 312)),
      pivot = SpritePivot(0.0f, 1.0f),
    ),
    VIS_SLOPE_DESC to WorldObjectSpriteSpec(
      visualId = VIS_SLOPE_DESC,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 351, y = 27, width = 330, height = 312)),
      pivot = SpritePivot(0.0f, 1.0f),
    ),
    VIS_CLIFF_LEFT to WorldObjectSpriteSpec(
      visualId = VIS_CLIFF_LEFT,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 702, y = 25, width = 321, height = 315)),
      pivot = SpritePivot(0.0f, 0.0f),
    ),
    VIS_CLIFF_RIGHT to WorldObjectSpriteSpec(
      visualId = VIS_CLIFF_RIGHT,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 1038, y = 25, width = 325, height = 315)),
      pivot = SpritePivot(1.0f, 0.0f),
    ),
    VIS_WATER_SURFACE to WorldObjectSpriteSpec(
      visualId = VIS_WATER_SURFACE,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 6, y = 442, width = 332, height = 94)),
      pivot = SpritePivot(0.0f, 0.0f),
    ),
    VIS_WATER_DEEP to WorldObjectSpriteSpec(
      visualId = VIS_WATER_DEEP,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 352, y = 506, width = 328, height = 220)),
      pivot = SpritePivot(0.0f, 0.0f),
    ),
    VIS_ZIP_RAIL_SEGMENT to WorldObjectSpriteSpec(
      visualId = VIS_ZIP_RAIL_SEGMENT,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 693, y = 421, width = 442, height = 63)),
      pivot = SpritePivot(0.0f, 0.5f),
    ),
    VIS_ZIP_RAIL_ANCHOR to WorldObjectSpriteSpec(
      visualId = VIS_ZIP_RAIL_ANCHOR,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 1215, y = 369, width = 87, height = 167)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_PROJECTILE_TURRET to WorldObjectSpriteSpec(
      visualId = VIS_PROJECTILE_TURRET,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 98, y = 582, width = 149, height = 149)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_PROJECTILE_ENEMY to WorldObjectSpriteSpec(
      visualId = VIS_PROJECTILE_ENEMY,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 946, y = 584, width = 144, height = 144)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),
    VIS_PROJECTILE_BOSS to WorldObjectSpriteSpec(
      visualId = VIS_PROJECTILE_BOSS,
      atlasResourceName = ATLAS_FC_EXTRAS_V1,
      atlasWidthPx = ATLAS_FC_EXTRAS_W,
      atlasHeightPx = ATLAS_FC_EXTRAS_H,
      frames = listOf(FrameRect(x = 1135, y = 542, width = 229, height = 226)),
      pivot = SpritePivot(0.5f, 0.5f),
    ),

    // Enemies & Coastal Scout Mech Boss (fc_enemies_boss_atlas_v1 — 1200x896; horizontally flipped to face advancing squad)
    VIS_ENEMY_CRAB to WorldObjectSpriteSpec(
      visualId = VIS_ENEMY_CRAB,
      atlasResourceName = ATLAS_FC_ENEMIES_BOSS_V1,
      atlasWidthPx = ATLAS_FC_ENEMIES_BOSS_W,
      atlasHeightPx = ATLAS_FC_ENEMIES_BOSS_H,
      frames = listOf(FrameRect(x = 45, y = 122, width = 300, height = 157)),
      pivot = SpritePivot(0.5f, 0.5f),
      flipHorizontal = true,
    ),
    VIS_ENEMY_BEETLE to WorldObjectSpriteSpec(
      visualId = VIS_ENEMY_BEETLE,
      atlasResourceName = ATLAS_FC_ENEMIES_BOSS_V1,
      atlasWidthPx = ATLAS_FC_ENEMIES_BOSS_W,
      atlasHeightPx = ATLAS_FC_ENEMIES_BOSS_H,
      frames = listOf(FrameRect(x = 413, y = 88, width = 314, height = 195)),
      pivot = SpritePivot(0.5f, 0.5f),
      flipHorizontal = true,
    ),
    VIS_ENEMY_HOVER_DRONE to WorldObjectSpriteSpec(
      visualId = VIS_ENEMY_HOVER_DRONE,
      atlasResourceName = ATLAS_FC_ENEMIES_BOSS_V1,
      atlasWidthPx = ATLAS_FC_ENEMIES_BOSS_W,
      atlasHeightPx = ATLAS_FC_ENEMIES_BOSS_H,
      frames = listOf(FrameRect(x = 819, y = 56, width = 315, height = 304)),
      pivot = SpritePivot(0.5f, 0.5f),
      flipHorizontal = true,
    ),
    VIS_ENEMY_TURRET to WorldObjectSpriteSpec(
      visualId = VIS_ENEMY_TURRET,
      atlasResourceName = ATLAS_FC_ENEMIES_BOSS_V1,
      atlasWidthPx = ATLAS_FC_ENEMIES_BOSS_W,
      atlasHeightPx = ATLAS_FC_ENEMIES_BOSS_H,
      frames = listOf(FrameRect(x = 38, y = 632, width = 239, height = 210)),
      pivot = SpritePivot(0.5f, 0.5f),
      flipHorizontal = true,
    ),
    VIS_BOSS_SCOUT_MECH_IDLE to WorldObjectSpriteSpec(
      visualId = VIS_BOSS_SCOUT_MECH_IDLE,
      atlasResourceName = ATLAS_FC_ENEMIES_BOSS_V1,
      atlasWidthPx = ATLAS_FC_ENEMIES_BOSS_W,
      atlasHeightPx = ATLAS_FC_ENEMIES_BOSS_H,
      frames = listOf(FrameRect(x = 311, y = 422, width = 431, height = 446)),
      pivot = SpritePivot(0.5f, 0.5f),
      flipHorizontal = true,
    ),
    VIS_BOSS_SCOUT_MECH_ATTACK to WorldObjectSpriteSpec(
      visualId = VIS_BOSS_SCOUT_MECH_ATTACK,
      atlasResourceName = ATLAS_FC_ENEMIES_BOSS_V1,
      atlasWidthPx = ATLAS_FC_ENEMIES_BOSS_W,
      atlasHeightPx = ATLAS_FC_ENEMIES_BOSS_H,
      frames = listOf(FrameRect(x = 768, y = 331, width = 402, height = 547)),
      pivot = SpritePivot(0.5f, 0.5f),
      flipHorizontal = true,
    ),
  )

  fun registeredEnvironmentIds(): Set<String> = environmentLayers.keys

  fun registeredWorldVisualIds(): Set<String> = worldVisuals.keys

  /**
   * Returns parallax layers sorted back-to-front by ascending [EnvironmentParallaxLayerSpec.depthOrder].
   */
  fun parallaxLayersFor(environmentId: String): List<EnvironmentParallaxLayerSpec> =
    (environmentLayers[environmentId] ?: emptyList()).sortedBy { it.depthOrder }

  fun worldVisualFor(visualId: String): WorldObjectSpriteSpec? = worldVisuals[visualId]

  fun enemyVisualForArchetype(archetypeId: String): WorldObjectSpriteSpec? = when {
    archetypeId.contains("turret", ignoreCase = true) -> worldVisuals[VIS_ENEMY_TURRET]
    archetypeId.contains("drone", ignoreCase = true) -> worldVisuals[VIS_ENEMY_HOVER_DRONE]
    archetypeId.contains("beetle", ignoreCase = true) -> worldVisuals[VIS_ENEMY_BEETLE]
    else -> worldVisuals[VIS_ENEMY_CRAB]
  }

  fun bossVisualFor(bossId: String, isAttackOrTelegraph: Boolean): WorldObjectSpriteSpec? {
    // Frontier Coast Scout Mech is currently our production-illustrated boss asset.
    // Future bosses can register additional entries keyed on bossId without modifying the renderer.
    if (bossId.contains("scout", ignoreCase = true) || bossId.contains("coast", ignoreCase = true) || bossId.isNotBlank()) {
      return if (isAttackOrTelegraph) worldVisuals[VIS_BOSS_SCOUT_MECH_ATTACK] else worldVisuals[VIS_BOSS_SCOUT_MECH_IDLE]
    }
    return null
  }

  /**
   * Validates all registered character manifests, parallax layers, and world/enemy/boss sprite
   * specifications, reporting out-of-bounds rects, missing atlases, and pending assets explicitly.
   */
  fun validateAll(): ProductionAssetValidationReport {
    val diagnostics = mutableListOf<ProductionAssetDiagnostic>()

    // 1. Validate registered character manifests
    for (charId in CharacterSpriteRegistry.registeredCharacterIds()) {
      val manifest = CharacterSpriteRegistry.manifestFor(charId)
      if (manifest == null) {
        diagnostics.add(
          ProductionAssetDiagnostic(
            assetId = charId,
            severity = ProductionAssetDiagnostic.DiagnosticSeverity.ERROR,
            code = "MISSING_CHARACTER_MANIFEST",
            message = "Character '$charId' is registered but has a null manifest.",
          ),
        )
        continue
      }
      for (clip in manifest.clips) {
        if (clip.artStatus != ClipArtStatus.PACKED_ATLAS) {
          diagnostics.add(
            ProductionAssetDiagnostic(
              assetId = "${charId}:${clip.clipId}",
              severity = ProductionAssetDiagnostic.DiagnosticSeverity.INFO,
              code = "ASSET_PENDING_GENERATION",
              message = "Clip '${clip.clipId}' status is ${clip.artStatus}.",
            ),
          )
          continue
        }
        val atlasBounds = expectedAtlasBoundsFor(charId, clip.atlasResourceName ?: manifest.atlasResourceName)
        if (clip.frameCount <= 0 || clip.fps <= 0 || clip.frames.size != clip.frameCount) {
          diagnostics.add(
            ProductionAssetDiagnostic(
              assetId = "${charId}:${clip.clipId}",
              severity = ProductionAssetDiagnostic.DiagnosticSeverity.ERROR,
              code = "INVALID_CLIP_METADATA",
              message = "Clip '${clip.clipId}' has invalid frameCount=${clip.frameCount}, fps=${clip.fps}, frames=${clip.frames.size}.",
            ),
          )
          continue
        }
        for (rect in clip.frames) {
          if (rect.x < 0 || rect.y < 0 || rect.width <= 0 || rect.height <= 0) {
            diagnostics.add(
              ProductionAssetDiagnostic(
                assetId = "${charId}:${clip.clipId}",
                severity = ProductionAssetDiagnostic.DiagnosticSeverity.ERROR,
                code = "NON_POSITIVE_FRAME_RECT",
                message = "Clip '${clip.clipId}' has invalid rect $rect.",
              ),
            )
          } else if (atlasBounds != null &&
            (rect.x + rect.width > atlasBounds.first || rect.y + rect.height > atlasBounds.second)
          ) {
            diagnostics.add(
              ProductionAssetDiagnostic(
                assetId = "${charId}:${clip.clipId}",
                severity = ProductionAssetDiagnostic.DiagnosticSeverity.ERROR,
                code = "FRAME_OUT_OF_BOUNDS",
                message = "Clip '${clip.clipId}' rect $rect exceeds atlas bounds ${atlasBounds.first}x${atlasBounds.second}.",
              ),
            )
          }
        }
      }
    }

    // 2. Validate environment parallax layers
    for ((envId, layers) in environmentLayers) {
      if (layers.isEmpty()) {
        diagnostics.add(
          ProductionAssetDiagnostic(
            assetId = envId,
            severity = ProductionAssetDiagnostic.DiagnosticSeverity.WARNING,
            code = "EMPTY_PARALLAX_LAYERS",
            message = "Environment '$envId' defines zero parallax layers.",
          ),
        )
      }
      for (layer in layers) {
        if (!layer.isProductionReady) {
          diagnostics.add(
            ProductionAssetDiagnostic(
              assetId = "$envId:${layer.layerId}",
              severity = ProductionAssetDiagnostic.DiagnosticSeverity.INFO,
              code = "ASSET_PENDING_GENERATION",
              message = "Parallax layer '${layer.layerId}' is not yet packed.",
            ),
          )
        }
      }
    }

    // 3. Validate world objects, terrain tiles, enemies, and boss sprites
    for ((visualId, spec) in worldVisuals) {
      if (spec.frames.isEmpty() || spec.atlasWidthPx <= 0 || spec.atlasHeightPx <= 0) {
        diagnostics.add(
          ProductionAssetDiagnostic(
            assetId = visualId,
            severity = ProductionAssetDiagnostic.DiagnosticSeverity.ERROR,
            code = "INVALID_WORLD_VISUAL",
            message = "Visual '$visualId' has empty frames or invalid atlas dimensions.",
          ),
        )
        continue
      }
      for (rect in spec.frames) {
        if (rect.x < 0 || rect.y < 0 || rect.width <= 0 || rect.height <= 0 ||
          rect.x + rect.width > spec.atlasWidthPx ||
          rect.y + rect.height > spec.atlasHeightPx
        ) {
          diagnostics.add(
            ProductionAssetDiagnostic(
              assetId = visualId,
              severity = ProductionAssetDiagnostic.DiagnosticSeverity.ERROR,
              code = "FRAME_OUT_OF_BOUNDS",
              message = "Visual '$visualId' rect $rect exceeds ${spec.atlasWidthPx}x${spec.atlasHeightPx}.",
            ),
          )
        }
      }
    }

    return ProductionAssetValidationReport(
      diagnostics = diagnostics,
      registeredCharacterIds = CharacterSpriteRegistry.registeredCharacterIds(),
      registeredEnvironmentIds = environmentLayers.keys,
      registeredWorldVisualIds = worldVisuals.keys,
    )
  }

  private fun expectedAtlasBoundsFor(characterId: String, atlasResourceName: String?): Pair<Int, Int>? = when (characterId) {
    SonicAnimationCatalog.CHARACTER_ID -> SonicAnimationCatalog.GAMEPLAY_ATLAS_DIMENSIONS[atlasResourceName]
    TailsAnimationCatalog.CHARACTER_ID -> TailsAnimationCatalog.ATLAS_DIMENSIONS[atlasResourceName]
      ?: (TailsAnimationCatalog.ATLAS_WIDTH_PX to TailsAnimationCatalog.ATLAS_HEIGHT_PX)
    KnucklesAnimationCatalog.CHARACTER_ID -> KnucklesAnimationCatalog.ATLAS_DIMENSIONS[atlasResourceName]
      ?: (KnucklesAnimationCatalog.ATLAS_WIDTH_PX to KnucklesAnimationCatalog.ATLAS_HEIGHT_PX)
    else -> null
  }
}
