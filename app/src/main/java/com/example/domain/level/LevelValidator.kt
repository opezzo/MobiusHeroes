package com.example.domain.level

import kotlin.math.abs

enum class ValidationSeverity {
  ERROR,
  WARNING,
}

data class LevelValidationIssue(
  val severity: ValidationSeverity,
  val code: String,
  val fieldPath: String,
  val message: String,
  val objectId: String? = null,
)

data class LevelValidationReport(
  val levelId: String?,
  val issues: List<LevelValidationIssue>,
) {
  val errors: List<LevelValidationIssue>
    get() = issues.filter { it.severity == ValidationSeverity.ERROR }

  val warnings: List<LevelValidationIssue>
    get() = issues.filter { it.severity == ValidationSeverity.WARNING }

  val isValid: Boolean
    get() = errors.isEmpty()
}

/**
 * Pure-Kotlin validator verifying [LevelDefinition] integrity before a level can be passed to
 * any gameplay or rendering system. Never mutates, repairs, or silently drops invalid data.
 */
class LevelValidator {

  fun validate(level: LevelDefinition): LevelValidationReport {
    val issues = mutableListOf<LevelValidationIssue>()

    validateIdentity(level, issues)
    validateDimensions(level.dimensions, issues)
    validateEnvironment(level.environment, issues)
    validateParallaxBands(level.parallaxBands, issues)
    validateTerrain(level.terrain, level.dimensions, issues)
    val bossIds = validateBossEncounters(level.bossEncounters, level.dimensions, issues)
    validateObjects(level.objects, level.dimensions, bossIds, issues)
    level.metadata?.let { validateMetadata(it, issues) }

    return LevelValidationReport(
      levelId = level.id.takeIf { it.isNotBlank() },
      issues = issues.toList(),
    )
  }

  private fun validateIdentity(level: LevelDefinition, issues: MutableList<LevelValidationIssue>) {
    validateStableId(level.id, "id", "Level id", issues)
    if (!LevelSchemaVersion.isSupported(level.schemaVersion)) {
      issues.error(
        code = "UNSUPPORTED_SCHEMA_VERSION",
        fieldPath = "schemaVersion",
        message = "Schema version ${level.schemaVersion} is not supported. Supported: ${LevelSchemaVersion.SUPPORTED_VERSIONS}.",
      )
    }
    validateStableId(level.zoneId, "zoneId", "Zone id", issues)
    validateStableId(level.actId, "actId", "Act id", issues)
    if (level.actNumber < 1) {
      issues.error(
        code = "INVALID_ACT_NUMBER",
        fieldPath = "actNumber",
        message = "Act number must be >= 1, got ${level.actNumber}.",
      )
    }
    if (level.displayName.isBlank()) {
      issues.error(
        code = "BLANK_DISPLAY_NAME",
        fieldPath = "displayName",
        message = "Level displayName must not be blank.",
      )
    }
  }

  private fun validateDimensions(
    dimensions: LevelDimensions,
    issues: MutableList<LevelValidationIssue>,
  ) {
    if (!dimensions.lengthUnits.isFinite() || dimensions.lengthUnits <= 0f) {
      issues.error(
        code = "INVALID_DIMENSION",
        fieldPath = "dimensions.lengthUnits",
        message = "lengthUnits must be a finite positive number, got ${dimensions.lengthUnits}.",
      )
    }
    if (!dimensions.worldHeightUnits.isFinite() || dimensions.worldHeightUnits <= 0f) {
      issues.error(
        code = "INVALID_DIMENSION",
        fieldPath = "dimensions.worldHeightUnits",
        message = "worldHeightUnits must be a finite positive number, got ${dimensions.worldHeightUnits}.",
      )
    }
    if (
      !dimensions.baselineGroundY.isFinite() ||
      dimensions.baselineGroundY < 0f ||
      (dimensions.worldHeightUnits.isFinite() &&
        dimensions.worldHeightUnits > 0f &&
        dimensions.baselineGroundY > dimensions.worldHeightUnits)
    ) {
      issues.error(
        code = "INVALID_BASELINE_GROUND",
        fieldPath = "dimensions.baselineGroundY",
        message = "baselineGroundY (${dimensions.baselineGroundY}) must be within [0, worldHeightUnits (${dimensions.worldHeightUnits})].",
      )
    }
    if (!dimensions.defaultScrollSpeedUnitsPerSec.isFinite() || dimensions.defaultScrollSpeedUnitsPerSec <= 0f) {
      issues.error(
        code = "INVALID_SCROLL_SPEED",
        fieldPath = "dimensions.defaultScrollSpeedUnitsPerSec",
        message = "defaultScrollSpeedUnitsPerSec must be a finite positive number, got ${dimensions.defaultScrollSpeedUnitsPerSec}.",
      )
    }
  }

  private fun validateEnvironment(
    environment: LevelEnvironmentConfig,
    issues: MutableList<LevelValidationIssue>,
  ) {
    validateStableId(environment.environmentId, "environment.environmentId", "Environment id", issues)
    validateStableId(environment.biomeId, "environment.biomeId", "Biome id", issues)

    val palette = environment.palette
    validateHexColor(palette.skyTopHex, "environment.palette.skyTopHex", issues)
    validateHexColor(palette.skyBottomHex, "environment.palette.skyBottomHex", issues)
    validateHexColor(palette.horizonAccentHex, "environment.palette.horizonAccentHex", issues)
    validateHexColor(palette.groundTintHex, "environment.palette.groundTintHex", issues)
    palette.ambientTintHex?.let {
      validateHexColor(it, "environment.palette.ambientTintHex", issues)
      if (palette.ambientTintAlpha == null) {
        issues.warning(
          code = "AMBIENT_TINT_MISSING_ALPHA",
          fieldPath = "environment.palette.ambientTintAlpha",
          message = "ambientTintHex is set without ambientTintAlpha; engine default alpha will apply.",
        )
      }
    }
    palette.ambientTintAlpha?.let {
      validateUnitRange(it, "environment.palette.ambientTintAlpha", issues)
    }

    environment.atmosphere?.let { atmo ->
      validateUnitRange(atmo.fogDensity, "environment.atmosphere.fogDensity", issues)
      validateUnitRange(atmo.fogNearRatio, "environment.atmosphere.fogNearRatio", issues)
      validateUnitRange(atmo.fogFarRatio, "environment.atmosphere.fogFarRatio", issues)
      atmo.fogColorHex?.let { validateHexColor(it, "environment.atmosphere.fogColorHex", issues) }
      atmo.rimLightHex?.let { validateHexColor(it, "environment.atmosphere.rimLightHex", issues) }
      atmo.rimLightAlpha?.let { validateUnitRange(it, "environment.atmosphere.rimLightAlpha", issues) }

      if (atmo.fogEnabled) {
        if (atmo.fogColorHex.isNullOrBlank()) {
          issues.error(
            code = "FOG_MISSING_COLOR",
            fieldPath = "environment.atmosphere.fogColorHex",
            message = "fogColorHex is required when fogEnabled is true.",
          )
        }
        if (atmo.fogNearRatio >= atmo.fogFarRatio) {
          issues.error(
            code = "INVALID_FOG_RANGE",
            fieldPath = "environment.atmosphere.fogNearRatio",
            message = "fogNearRatio (${atmo.fogNearRatio}) must be strictly less than fogFarRatio (${atmo.fogFarRatio}).",
          )
        }
      } else if (atmo.fogDensity > 0f) {
        issues.warning(
          code = "FOG_PARAMS_IGNORED",
          fieldPath = "environment.atmosphere.fogDensity",
          message = "fogDensity is ${atmo.fogDensity} while fogEnabled is false.",
        )
      }
    }

    environment.weather?.let { weather ->
      validateWeatherComponent(
        type = weather.type,
        intensity = weather.intensity,
        windVelocityX = weather.windVelocityX,
        tintHex = weather.tintHex,
        particleAssetRef = weather.particleAssetRef,
        pathPrefix = "environment.weather",
        issues = issues,
      )
      val seenWeatherTypes = mutableSetOf(weather.type)
      weather.secondaryLayers.forEachIndexed { idx, layer ->
        val prefix = "environment.weather.secondaryLayers[$idx]"
        validateWeatherComponent(
          type = layer.type,
          intensity = layer.intensity,
          windVelocityX = layer.windVelocityX,
          tintHex = layer.tintHex,
          particleAssetRef = layer.particleAssetRef,
          pathPrefix = prefix,
          issues = issues,
        )
        if (!seenWeatherTypes.add(layer.type)) {
          issues.warning(
            code = "DUPLICATE_WEATHER_TYPE",
            fieldPath = "$prefix.type",
            message = "Weather type '${layer.type}' is configured more than once.",
          )
        }
      }
    }
  }

  private fun validateWeatherComponent(
    type: String,
    intensity: Float,
    windVelocityX: Float,
    tintHex: String?,
    particleAssetRef: String?,
    pathPrefix: String,
    issues: MutableList<LevelValidationIssue>,
  ) {
    val isCanonical = type in LevelWeatherTypes.CANONICAL_TYPES
    val isExtension = type.startsWith(LevelWeatherTypes.EXTENSION_PREFIX) &&
      EXTENSION_TYPE_REGEX.matches(type)
    if (!isCanonical && !isExtension) {
      issues.error(
        code = "UNSUPPORTED_WEATHER_TYPE",
        fieldPath = "$pathPrefix.type",
        message = "Unsupported weather type '$type'. Expected canonical type or 'ext:<namespace>.<type>'.",
      )
    } else if (isExtension) {
      issues.warning(
        code = "EXTENSION_WEATHER_TYPE",
        fieldPath = "$pathPrefix.type",
        message = "Weather type '$type' uses extension namespace; ensure engine handler is registered.",
      )
    }
    validateUnitRange(intensity, "$pathPrefix.intensity", issues)
    if (type == LevelWeatherTypes.NONE && intensity > 0f) {
      issues.warning(
        code = "WEATHER_INTENSITY_WITH_NONE",
        fieldPath = "$pathPrefix.intensity",
        message = "Weather type is 'none' but intensity is $intensity.",
      )
    } else if (type != LevelWeatherTypes.NONE && isCanonical && intensity == 0f) {
      issues.warning(
        code = "WEATHER_ZERO_INTENSITY",
        fieldPath = "$pathPrefix.intensity",
        message = "Weather type '$type' has intensity 0.0 and will not emit visibly.",
      )
    }
    if (!windVelocityX.isFinite()) {
      issues.error(
        code = "INVALID_WEATHER_WIND",
        fieldPath = "$pathPrefix.windVelocityX",
        message = "windVelocityX must be finite, got $windVelocityX.",
      )
    } else if (abs(windVelocityX) > MAX_RECOMMENDED_WIND_SPEED) {
      issues.warning(
        code = "HIGH_WEATHER_WIND",
        fieldPath = "$pathPrefix.windVelocityX",
        message = "windVelocityX ($windVelocityX) exceeds recommended magnitude ($MAX_RECOMMENDED_WIND_SPEED).",
      )
    }
    tintHex?.let { validateHexColor(it, "$pathPrefix.tintHex", issues) }
    particleAssetRef?.let { validateAssetRef(it, "$pathPrefix.particleAssetRef", issues) }
  }

  private fun validateParallaxBands(
    bands: List<ParallaxBandDefinition>,
    issues: MutableList<LevelValidationIssue>,
  ) {
    if (bands.isEmpty()) {
      issues.error(
        code = "EMPTY_PARALLAX_BANDS",
        fieldPath = "parallaxBands",
        message = "At least one parallax band is required.",
      )
      return
    }
    val seenIds = mutableSetOf<String>()
    val seenDepths = mutableSetOf<Int>()
    bands.forEachIndexed { idx, band ->
      val prefix = "parallaxBands[$idx]"
      validateStableId(band.id, "$prefix.id", "Parallax band id", issues, objectId = band.id)
      if (band.id.isNotBlank() && !seenIds.add(band.id)) {
        issues.error(
          code = "DUPLICATE_PARALLAX_BAND_ID",
          fieldPath = "$prefix.id",
          message = "Duplicate parallax band id '${band.id}'.",
          objectId = band.id,
        )
      }
      validateAssetRef(band.assetRef, "$prefix.assetRef", issues, objectId = band.id)
      if (!band.scrollFactorX.isFinite() || band.scrollFactorX < 0f) {
        issues.error(
          code = "INVALID_PARALLAX_SCROLL_FACTOR",
          fieldPath = "$prefix.scrollFactorX",
          message = "scrollFactorX must be finite and >= 0, got ${band.scrollFactorX}.",
          objectId = band.id,
        )
      } else if (band.scrollFactorX > MAX_RECOMMENDED_SCROLL_FACTOR) {
        issues.warning(
          code = "EXTREME_PARALLAX_SCROLL_FACTOR",
          fieldPath = "$prefix.scrollFactorX",
          message = "scrollFactorX (${band.scrollFactorX}) exceeds $MAX_RECOMMENDED_SCROLL_FACTOR.",
          objectId = band.id,
        )
      }
      if (!band.scrollFactorY.isFinite() || band.scrollFactorY < 0f) {
        issues.error(
          code = "INVALID_PARALLAX_SCROLL_FACTOR",
          fieldPath = "$prefix.scrollFactorY",
          message = "scrollFactorY must be finite and >= 0, got ${band.scrollFactorY}.",
          objectId = band.id,
        )
      }
      validateUnitRange(band.verticalAnchor, "$prefix.verticalAnchor", issues, objectId = band.id)
      if (!band.scale.isFinite() || band.scale <= 0f) {
        issues.error(
          code = "INVALID_PARALLAX_SCALE",
          fieldPath = "$prefix.scale",
          message = "Parallax scale must be finite and > 0, got ${band.scale}.",
          objectId = band.id,
        )
      }
      validateUnitRange(band.opacity, "$prefix.opacity", issues, objectId = band.id)
      if (band.opacity == 0f) {
        issues.warning(
          code = "INVISIBLE_PARALLAX_BAND",
          fieldPath = "$prefix.opacity",
          message = "Parallax band '${band.id}' has opacity 0.0 and will be invisible.",
          objectId = band.id,
        )
      }
      band.tintHex?.let { validateHexColor(it, "$prefix.tintHex", issues, objectId = band.id) }
      if (!seenDepths.add(band.depthOrder)) {
        issues.warning(
          code = "DUPLICATE_PARALLAX_DEPTH",
          fieldPath = "$prefix.depthOrder",
          message = "Multiple parallax bands share depthOrder ${band.depthOrder}; draw order may be ambiguous.",
          objectId = band.id,
        )
      }
    }
  }

  private fun validateTerrain(
    terrain: LevelTerrainDefinition,
    dimensions: LevelDimensions,
    issues: MutableList<LevelValidationIssue>,
  ) {
    validateAssetRef(terrain.tilemapRef, "terrain.tilemapRef", issues)
    if (!terrain.tileSizeUnits.isFinite() || terrain.tileSizeUnits <= 0f) {
      issues.error(
        code = "INVALID_TILE_SIZE",
        fieldPath = "terrain.tileSizeUnits",
        message = "tileSizeUnits must be finite and > 0, got ${terrain.tileSizeUnits}.",
      )
    }
    val seenTilesets = mutableSetOf<String>()
    terrain.tilesetRefs.forEachIndexed { idx, ref ->
      validateAssetRef(ref, "terrain.tilesetRefs[$idx]", issues)
      if (!seenTilesets.add(ref)) {
        issues.warning(
          code = "DUPLICATE_TILESET_REF",
          fieldPath = "terrain.tilesetRefs[$idx]",
          message = "Tileset reference '$ref' is listed more than once.",
        )
      }
    }

    val seenSegmentIds = mutableSetOf<String>()
    terrain.segments.forEachIndexed { idx, seg ->
      val prefix = "terrain.segments[$idx]"
      validateStableId(seg.id, "$prefix.id", "Terrain segment id", issues, objectId = seg.id)
      if (seg.id.isNotBlank() && !seenSegmentIds.add(seg.id)) {
        issues.error(
          code = "DUPLICATE_TERRAIN_SEGMENT_ID",
          fieldPath = "$prefix.id",
          message = "Duplicate terrain segment id '${seg.id}'.",
          objectId = seg.id,
        )
      }
      if (!seg.startX.isFinite() || !seg.endX.isFinite() || seg.startX >= seg.endX) {
        issues.error(
          code = "INVALID_TERRAIN_SEGMENT_X",
          fieldPath = "$prefix.startX",
          message = "Segment '${seg.id}' must satisfy startX < endX with finite coordinates (got ${seg.startX}..${seg.endX}).",
          objectId = seg.id,
        )
      } else if (dimensions.lengthUnits.isFinite() && dimensions.lengthUnits > 0f) {
        if (seg.startX < 0f || seg.endX > dimensions.lengthUnits) {
          issues.error(
            code = "TERRAIN_SEGMENT_OUT_OF_BOUNDS",
            fieldPath = "$prefix.endX",
            message = "Segment '${seg.id}' span [${seg.startX}, ${seg.endX}] exceeds level length [0, ${dimensions.lengthUnits}].",
            objectId = seg.id,
          )
        }
      }
      if (
        !seg.startY.isFinite() ||
        !seg.endY.isFinite() ||
        seg.startY < 0f ||
        seg.endY < 0f ||
        (dimensions.worldHeightUnits.isFinite() &&
          dimensions.worldHeightUnits > 0f &&
          (seg.startY > dimensions.worldHeightUnits || seg.endY > dimensions.worldHeightUnits))
      ) {
        issues.error(
          code = "TERRAIN_SEGMENT_Y_OUT_OF_BOUNDS",
          fieldPath = "$prefix.startY",
          message = "Segment '${seg.id}' Y bounds (${seg.startY}, ${seg.endY}) must be within [0, ${dimensions.worldHeightUnits}].",
          objectId = seg.id,
        )
      }
      if (seg.kind == TerrainSegmentKind.SLOPE && seg.startY == seg.endY) {
        issues.warning(
          code = "FLAT_SLOPE_SEGMENT",
          fieldPath = "$prefix.kind",
          message = "Segment '${seg.id}' is marked SLOPE but startY == endY (${seg.startY}).",
          objectId = seg.id,
        )
      }
      if (seg.kind == TerrainSegmentKind.GAP && seg.oneWay) {
        issues.warning(
          code = "GAP_ONE_WAY_IGNORED",
          fieldPath = "$prefix.oneWay",
          message = "Segment '${seg.id}' is a GAP; oneWay flag has no effect.",
          objectId = seg.id,
        )
      }
    }

    // Contradictory check: a GAP cannot overlap a primary GROUND/SLOPE span in X.
    val gaps = terrain.segments.filter { it.kind == TerrainSegmentKind.GAP && it.startX < it.endX }
    val groundSpans = terrain.segments.filter {
      (it.kind == TerrainSegmentKind.GROUND || it.kind == TerrainSegmentKind.SLOPE) && it.startX < it.endX
    }
    for (gap in gaps) {
      for (ground in groundSpans) {
        if (gap.startX < ground.endX && ground.startX < gap.endX) {
          issues.error(
            code = "CONTRADICTORY_TERRAIN_GAP_OVERLAP",
            fieldPath = "terrain.segments",
            message = "GAP segment '${gap.id}' [${gap.startX}, ${gap.endX}] overlaps solid ${ground.kind} segment '${ground.id}' [${ground.startX}, ${ground.endX}].",
            objectId = gap.id,
          )
        }
      }
    }
  }

  private fun validateBossEncounters(
    bossEncounters: List<BossEncounterReference>,
    dimensions: LevelDimensions,
    issues: MutableList<LevelValidationIssue>,
  ): Set<String> {
    val seenIds = mutableSetOf<String>()
    bossEncounters.forEachIndexed { idx, boss ->
      val prefix = "bossEncounters[$idx]"
      validateStableId(boss.id, "$prefix.id", "Boss encounter id", issues, objectId = boss.id)
      validateStableId(boss.bossId, "$prefix.bossId", "Boss id", issues, objectId = boss.id)
      if (boss.id.isNotBlank() && !seenIds.add(boss.id)) {
        issues.error(
          code = "DUPLICATE_BOSS_ENCOUNTER_ID",
          fieldPath = "$prefix.id",
          message = "Duplicate boss encounter id '${boss.id}'.",
          objectId = boss.id,
        )
      }
      if (
        !boss.arenaStartX.isFinite() ||
        !boss.triggerX.isFinite() ||
        !boss.arenaEndX.isFinite() ||
        boss.arenaStartX < 0f ||
        boss.arenaStartX >= boss.arenaEndX ||
        boss.triggerX < boss.arenaStartX ||
        boss.triggerX > boss.arenaEndX ||
        (dimensions.lengthUnits.isFinite() && dimensions.lengthUnits > 0f && boss.arenaEndX > dimensions.lengthUnits)
      ) {
        issues.error(
          code = "INVALID_BOSS_ARENA_BOUNDS",
          fieldPath = "$prefix.arenaStartX",
          message = "Boss encounter '${boss.id}' requires 0 <= arenaStartX <= triggerX <= arenaEndX <= lengthUnits and arenaStartX < arenaEndX.",
          objectId = boss.id,
        )
      }
      boss.assetManifestRef?.let {
        validateAssetRef(it, "$prefix.assetManifestRef", issues, objectId = boss.id)
      }
    }
    return seenIds
  }

  private fun validateObjects(
    objects: List<LevelObjectPlacement>,
    dimensions: LevelDimensions,
    declaredBossIds: Set<String>,
    issues: MutableList<LevelValidationIssue>,
  ) {
    val seenIds = mutableSetOf<String>()
    val checkpoints = mutableListOf<Pair<LevelObjectPlacement, CheckpointConfig>>()
    val goals = mutableListOf<LevelObjectPlacement>()
    var collectibleCount = 0

    objects.forEachIndexed { idx, obj ->
      val prefix = "objects[$idx]"
      validateStableId(obj.id, "$prefix.id", "Object id", issues, objectId = obj.id)
      if (obj.id.isNotBlank() && !seenIds.add(obj.id)) {
        issues.error(
          code = "DUPLICATE_OBJECT_ID",
          fieldPath = "$prefix.id",
          message = "Duplicate object id '${obj.id}'. Object identifiers must be unique.",
          objectId = obj.id,
        )
      }

      // Type and category validation
      val expectedCategory = LevelObjectTypes.CANONICAL_CATEGORIES[obj.type]
      when {
        expectedCategory != null -> {
          if (obj.category != expectedCategory) {
            issues.error(
              code = "CONTRADICTORY_OBJECT_CATEGORY",
              fieldPath = "$prefix.category",
              message = "Object '${obj.id}' has type '${obj.type}' (expects $expectedCategory) but declared category ${obj.category}.",
              objectId = obj.id,
            )
          }
        }
        LevelObjectTypes.isExtension(obj.type) -> {
          if (!EXTENSION_TYPE_REGEX.matches(obj.type)) {
            issues.error(
              code = "INVALID_EXTENSION_OBJECT_TYPE",
              fieldPath = "$prefix.type",
              message = "Extension object type '${obj.type}' must match 'ext:<namespace>.<type>'.",
              objectId = obj.id,
            )
          } else {
            if (obj.category != LevelObjectCategory.EXTENSION) {
              issues.error(
                code = "CONTRADICTORY_OBJECT_CATEGORY",
                fieldPath = "$prefix.category",
                message = "Extension object '${obj.id}' ('${obj.type}') must use category EXTENSION.",
                objectId = obj.id,
              )
            }
            issues.warning(
              code = "EXTENSION_OBJECT_TYPE",
              fieldPath = "$prefix.type",
              message = "Object '${obj.id}' uses extension type '${obj.type}'; ensure engine handler is registered.",
              objectId = obj.id,
            )
          }
        }
        else -> {
          issues.error(
            code = "UNSUPPORTED_OBJECT_TYPE",
            fieldPath = "$prefix.type",
            message = "Unsupported object type '${obj.type}' on object '${obj.id}'.",
            objectId = obj.id,
          )
        }
      }

      // Coordinates and optional bounds
      if (
        !obj.x.isFinite() ||
        obj.x < 0f ||
        (dimensions.lengthUnits.isFinite() && dimensions.lengthUnits > 0f && obj.x > dimensions.lengthUnits)
      ) {
        issues.error(
          code = "OBJECT_X_OUT_OF_BOUNDS",
          fieldPath = "$prefix.x",
          message = "Object '${obj.id}' x (${obj.x}) must be within [0, ${dimensions.lengthUnits}].",
          objectId = obj.id,
        )
      }
      if (
        !obj.y.isFinite() ||
        obj.y < 0f ||
        (dimensions.worldHeightUnits.isFinite() && dimensions.worldHeightUnits > 0f && obj.y > dimensions.worldHeightUnits)
      ) {
        issues.error(
          code = "OBJECT_Y_OUT_OF_BOUNDS",
          fieldPath = "$prefix.y",
          message = "Object '${obj.id}' y (${obj.y}) must be within [0, ${dimensions.worldHeightUnits}].",
          objectId = obj.id,
        )
      }
      obj.width?.let { w ->
        if (!w.isFinite() || w <= 0f) {
          issues.error(
            code = "INVALID_OBJECT_SIZE",
            fieldPath = "$prefix.width",
            message = "Object '${obj.id}' width must be finite and > 0, got $w.",
            objectId = obj.id,
          )
        }
      }
      obj.height?.let { h ->
        if (!h.isFinite() || h <= 0f) {
          issues.error(
            code = "INVALID_OBJECT_SIZE",
            fieldPath = "$prefix.height",
            message = "Object '${obj.id}' height must be finite and > 0, got $h.",
            objectId = obj.id,
          )
        }
      }
      obj.assetRef?.let { validateAssetRef(it, "$prefix.assetRef", issues, objectId = obj.id) }

      // Category-specific required property validation
      when (obj.category) {
        LevelObjectCategory.COLLECTIBLE -> {
          collectibleCount++
          validateCollectibleObject(obj, prefix, issues)
        }
        LevelObjectCategory.TRAVERSAL -> {
          validateTraversalObject(obj, prefix, issues)
        }
        LevelObjectCategory.HAZARD -> {
          validateHazardObject(obj, prefix, issues)
        }
        LevelObjectCategory.CHECKPOINT -> {
          val cp = obj.properties.checkpoint
          if (cp == null) {
            issues.error(
              code = "MISSING_REQUIRED_OBJECT_PROPERTY",
              fieldPath = "$prefix.properties.checkpoint",
              message = "Checkpoint object '${obj.id}' requires 'properties.checkpoint'.",
              objectId = obj.id,
            )
          } else {
            if (cp.orderIndex < 1) {
              issues.error(
                code = "INVALID_CHECKPOINT_ORDER",
                fieldPath = "$prefix.properties.checkpoint.orderIndex",
                message = "Checkpoint '${obj.id}' orderIndex must be >= 1, got ${cp.orderIndex}.",
                objectId = obj.id,
              )
            }
            if (!cp.respawnOffsetX.isFinite() || !cp.respawnOffsetY.isFinite()) {
              issues.error(
                code = "INVALID_CHECKPOINT_RESPAWN_OFFSET",
                fieldPath = "$prefix.properties.checkpoint.respawnOffsetX",
                message = "Checkpoint '${obj.id}' respawn offsets must be finite.",
                objectId = obj.id,
              )
            }
            checkpoints.add(obj to cp)
          }
        }
        LevelObjectCategory.GOAL -> {
          goals.add(obj)
          validateGoalObject(obj, prefix, declaredBossIds, issues)
        }
        LevelObjectCategory.BOSS_TRIGGER -> {
          val bossRefId = obj.properties.bossEncounterId
          if (bossRefId.isNullOrBlank()) {
            issues.error(
              code = "MISSING_REQUIRED_OBJECT_PROPERTY",
              fieldPath = "$prefix.properties.bossEncounterId",
              message = "Boss trigger '${obj.id}' requires 'properties.bossEncounterId'.",
              objectId = obj.id,
            )
          } else if (bossRefId !in declaredBossIds) {
            issues.error(
              code = "UNRESOLVED_BOSS_ENCOUNTER_REF",
              fieldPath = "$prefix.properties.bossEncounterId",
              message = "Boss trigger '${obj.id}' references undeclared bossEncounterId '$bossRefId'.",
              objectId = obj.id,
            )
          }
        }
        LevelObjectCategory.DECOR,
        LevelObjectCategory.EXTENSION,
        -> Unit
      }
    }

    // Cross-object checkpoint consistency
    val seenCheckpointOrders = mutableSetOf<Int>()
    for ((obj, cp) in checkpoints) {
      if (!seenCheckpointOrders.add(cp.orderIndex)) {
        issues.error(
          code = "DUPLICATE_CHECKPOINT_ORDER",
          fieldPath = "objects",
          message = "Duplicate checkpoint orderIndex ${cp.orderIndex} on object '${obj.id}'.",
          objectId = obj.id,
        )
      }
    }
    val orderedCheckpoints = checkpoints.sortedBy { it.second.orderIndex }
    for (i in 1 until orderedCheckpoints.size) {
      val prev = orderedCheckpoints[i - 1]
      val curr = orderedCheckpoints[i]
      if (curr.first.x <= prev.first.x) {
        issues.error(
          code = "CONTRADICTORY_CHECKPOINT_ORDER",
          fieldPath = "objects",
          message = "Checkpoint '${curr.first.id}' (order ${curr.second.orderIndex}, x=${curr.first.x}) must be placed forward of checkpoint '${prev.first.id}' (order ${prev.second.orderIndex}, x=${prev.first.x}).",
          objectId = curr.first.id,
        )
      }
    }

    // Goal presence and placement checks
    if (goals.isEmpty()) {
      issues.error(
        code = "MISSING_LEVEL_GOAL",
        fieldPath = "objects",
        message = "Level must define at least one GOAL object.",
      )
    } else {
      if (goals.size > 1) {
        issues.warning(
          code = "MULTIPLE_LEVEL_GOALS",
          fieldPath = "objects",
          message = "Level defines ${goals.size} GOAL objects; ensure branching goals are intentional.",
        )
      }
      val earliestGoalX = goals.minOf { it.x }
      if (dimensions.lengthUnits.isFinite() && dimensions.lengthUnits > 0f && earliestGoalX < dimensions.lengthUnits * 0.10f) {
        issues.warning(
          code = "GOAL_NEAR_START",
          fieldPath = "objects",
          message = "Earliest goal at x=$earliestGoalX is within the first 10% of level length (${dimensions.lengthUnits}).",
        )
      }
      for ((cpObj, _) in checkpoints) {
        if (cpObj.x >= earliestGoalX) {
          issues.error(
            code = "CHECKPOINT_AFTER_GOAL",
            fieldPath = "objects",
            message = "Checkpoint '${cpObj.id}' (x=${cpObj.x}) cannot be placed at or after level goal (x=$earliestGoalX).",
            objectId = cpObj.id,
          )
        }
      }
    }

    if (collectibleCount == 0) {
      issues.warning(
        code = "NO_COLLECTIBLES",
        fieldPath = "objects",
        message = "Level contains zero collectible objects.",
      )
    }
    if (checkpoints.isEmpty()) {
      issues.warning(
        code = "NO_CHECKPOINTS",
        fieldPath = "objects",
        message = "Level contains zero checkpoint objects.",
      )
    }
  }

  private fun validateCollectibleObject(
    obj: LevelObjectPlacement,
    prefix: String,
    issues: MutableList<LevelValidationIssue>,
  ) {
    val cfg = obj.properties.collectible
    if (cfg == null) {
      issues.error(
        code = "MISSING_REQUIRED_OBJECT_PROPERTY",
        fieldPath = "$prefix.properties.collectible",
        message = "Collectible '${obj.id}' requires 'properties.collectible'.",
        objectId = obj.id,
      )
      return
    }
    if (cfg.itemKind.isBlank()) {
      issues.error(
        code = "INVALID_COLLECTIBLE_KIND",
        fieldPath = "$prefix.properties.collectible.itemKind",
        message = "Collectible '${obj.id}' itemKind must not be blank.",
        objectId = obj.id,
      )
    }
    if (cfg.value <= 0) {
      issues.error(
        code = "INVALID_COLLECTIBLE_VALUE",
        fieldPath = "$prefix.properties.collectible.value",
        message = "Collectible '${obj.id}' value must be > 0, got ${cfg.value}.",
        objectId = obj.id,
      )
    }
    if (cfg.count <= 0) {
      issues.error(
        code = "INVALID_COLLECTIBLE_COUNT",
        fieldPath = "$prefix.properties.collectible.count",
        message = "Collectible '${obj.id}' count must be > 0, got ${cfg.count}.",
        objectId = obj.id,
      )
    }
    if (cfg.count > 1 && (cfg.spacingUnits == null || !cfg.spacingUnits.isFinite() || cfg.spacingUnits <= 0f)) {
      issues.error(
        code = "MISSING_REQUIRED_OBJECT_PROPERTY",
        fieldPath = "$prefix.properties.collectible.spacingUnits",
        message = "Multi-item collectible '${obj.id}' (count=${cfg.count}) requires positive spacingUnits.",
        objectId = obj.id,
      )
    }
  }

  private fun validateTraversalObject(
    obj: LevelObjectPlacement,
    prefix: String,
    issues: MutableList<LevelValidationIssue>,
  ) {
    val cfg = obj.properties.traversal
    if (cfg == null) {
      issues.error(
        code = "MISSING_REQUIRED_OBJECT_PROPERTY",
        fieldPath = "$prefix.properties.traversal",
        message = "Traversal object '${obj.id}' requires 'properties.traversal'.",
        objectId = obj.id,
      )
      return
    }
    if (cfg.mechanic.isBlank()) {
      issues.error(
        code = "INVALID_TRAVERSAL_MECHANIC",
        fieldPath = "$prefix.properties.traversal.mechanic",
        message = "Traversal object '${obj.id}' mechanic must not be blank.",
        objectId = obj.id,
      )
    }
    if (obj.type in LevelObjectTypes.IMPULSE_REQUIRED_TRAVERSAL_TYPES) {
      if (cfg.impulsePower == null || !cfg.impulsePower.isFinite() || cfg.impulsePower <= 0f) {
        issues.error(
          code = "MISSING_REQUIRED_OBJECT_PROPERTY",
          fieldPath = "$prefix.properties.traversal.impulsePower",
          message = "Traversal object '${obj.id}' of type '${obj.type}' requires positive impulsePower.",
          objectId = obj.id,
        )
      }
    } else if (cfg.impulsePower != null && (!cfg.impulsePower.isFinite() || cfg.impulsePower <= 0f)) {
      issues.error(
        code = "INVALID_TRAVERSAL_IMPULSE",
        fieldPath = "$prefix.properties.traversal.impulsePower",
        message = "Traversal object '${obj.id}' impulsePower must be finite and > 0.",
        objectId = obj.id,
      )
    }
    cfg.directionDegrees?.let { deg ->
      if (!deg.isFinite() || deg < -360f || deg > 360f) {
        issues.error(
          code = "INVALID_TRAVERSAL_DIRECTION",
          fieldPath = "$prefix.properties.traversal.directionDegrees",
          message = "Traversal object '${obj.id}' directionDegrees ($deg) must be within [-360, 360].",
          objectId = obj.id,
        )
      }
    }
    cfg.durationSeconds?.let { dur ->
      if (!dur.isFinite() || dur <= 0f) {
        issues.error(
          code = "INVALID_TRAVERSAL_DURATION",
          fieldPath = "$prefix.properties.traversal.durationSeconds",
          message = "Traversal object '${obj.id}' durationSeconds must be finite and > 0.",
          objectId = obj.id,
        )
      }
    }
  }

  private fun validateHazardObject(
    obj: LevelObjectPlacement,
    prefix: String,
    issues: MutableList<LevelValidationIssue>,
  ) {
    val cfg = obj.properties.hazard
    if (cfg == null) {
      issues.error(
        code = "MISSING_REQUIRED_OBJECT_PROPERTY",
        fieldPath = "$prefix.properties.hazard",
        message = "Hazard object '${obj.id}' requires 'properties.hazard'.",
        objectId = obj.id,
      )
      return
    }
    if (cfg.hazardKind.isBlank()) {
      issues.error(
        code = "INVALID_HAZARD_KIND",
        fieldPath = "$prefix.properties.hazard.hazardKind",
        message = "Hazard '${obj.id}' hazardKind must not be blank.",
        objectId = obj.id,
      )
    }
    if (cfg.damage <= 0) {
      issues.error(
        code = "INVALID_HAZARD_DAMAGE",
        fieldPath = "$prefix.properties.hazard.damage",
        message = "Hazard '${obj.id}' damage must be > 0, got ${cfg.damage}.",
        objectId = obj.id,
      )
    }
    cfg.knockbackPower?.let { kb ->
      if (!kb.isFinite() || kb < 0f) {
        issues.error(
          code = "INVALID_HAZARD_KNOCKBACK",
          fieldPath = "$prefix.properties.hazard.knockbackPower",
          message = "Hazard '${obj.id}' knockbackPower must be finite and >= 0.",
          objectId = obj.id,
        )
      }
    }
    cfg.telegraphSeconds?.let { tel ->
      if (!tel.isFinite() || tel < 0f) {
        issues.error(
          code = "INVALID_HAZARD_TELEGRAPH",
          fieldPath = "$prefix.properties.hazard.telegraphSeconds",
          message = "Hazard '${obj.id}' telegraphSeconds must be finite and >= 0.",
          objectId = obj.id,
        )
      }
    }
    cfg.periodSeconds?.let { period ->
      if (!period.isFinite() || period <= 0f) {
        issues.error(
          code = "INVALID_HAZARD_PERIOD",
          fieldPath = "$prefix.properties.hazard.periodSeconds",
          message = "Hazard '${obj.id}' periodSeconds must be finite and > 0.",
          objectId = obj.id,
        )
      }
    }
    if (obj.type == LevelObjectTypes.PATROL_BADNIK &&
      (cfg.patrolDistanceUnits == null || !cfg.patrolDistanceUnits.isFinite() || cfg.patrolDistanceUnits <= 0f)
    ) {
      issues.error(
        code = "MISSING_REQUIRED_OBJECT_PROPERTY",
        fieldPath = "$prefix.properties.hazard.patrolDistanceUnits",
        message = "Patrol hazard '${obj.id}' requires positive patrolDistanceUnits.",
        objectId = obj.id,
      )
    }
  }

  private fun validateGoalObject(
    obj: LevelObjectPlacement,
    prefix: String,
    declaredBossIds: Set<String>,
    issues: MutableList<LevelValidationIssue>,
  ) {
    val cfg = obj.properties.goal
    if (cfg == null) {
      issues.error(
        code = "MISSING_REQUIRED_OBJECT_PROPERTY",
        fieldPath = "$prefix.properties.goal",
        message = "Goal object '${obj.id}' requires 'properties.goal'.",
        objectId = obj.id,
      )
      return
    }
    if (cfg.goalKind.isBlank()) {
      issues.error(
        code = "INVALID_GOAL_KIND",
        fieldPath = "$prefix.properties.goal.goalKind",
        message = "Goal '${obj.id}' goalKind must not be blank.",
        objectId = obj.id,
      )
    }
    cfg.nextLevelId?.let { nextId ->
      validateStableId(nextId, "$prefix.properties.goal.nextLevelId", "nextLevelId", issues, objectId = obj.id)
    }
    cfg.triggerBossEncounterId?.let { bossId ->
      if (bossId !in declaredBossIds) {
        issues.error(
          code = "UNRESOLVED_BOSS_ENCOUNTER_REF",
          fieldPath = "$prefix.properties.goal.triggerBossEncounterId",
          message = "Goal '${obj.id}' references undeclared bossEncounterId '$bossId'.",
          objectId = obj.id,
        )
      }
    }
  }

  private fun validateMetadata(metadata: LevelMetadata, issues: MutableList<LevelValidationIssue>) {
    metadata.recommendedPower?.let { power ->
      if (power <= 0) {
        issues.error(
          code = "INVALID_METADATA_VALUE",
          fieldPath = "metadata.recommendedPower",
          message = "recommendedPower must be > 0, got $power.",
        )
      }
    }
    metadata.targetDurationSeconds?.let { sec ->
      if (sec <= 0) {
        issues.error(
          code = "INVALID_METADATA_VALUE",
          fieldPath = "metadata.targetDurationSeconds",
          message = "targetDurationSeconds must be > 0, got $sec.",
        )
      }
    }
    metadata.musicTrackRef?.let { validateAssetRef(it, "metadata.musicTrackRef", issues) }
    metadata.ambientAudioRef?.let { validateAssetRef(it, "metadata.ambientAudioRef", issues) }
  }

  private fun validateStableId(
    value: String,
    fieldPath: String,
    label: String,
    issues: MutableList<LevelValidationIssue>,
    objectId: String? = null,
  ) {
    if (value.isBlank()) {
      issues.error(
        code = "MISSING_REQUIRED_IDENTIFIER",
        fieldPath = fieldPath,
        message = "$label must not be blank.",
        objectId = objectId,
      )
    } else if (!STABLE_ID_REGEX.matches(value)) {
      issues.error(
        code = "INVALID_IDENTIFIER_FORMAT",
        fieldPath = fieldPath,
        message = "$label '$value' must match lowercase stable slug format [a-z0-9][a-z0-9_-]*.",
        objectId = objectId,
      )
    }
  }

  private fun validateHexColor(
    value: String,
    fieldPath: String,
    issues: MutableList<LevelValidationIssue>,
    objectId: String? = null,
  ) {
    if (!HEX_COLOR_REGEX.matches(value)) {
      issues.error(
        code = "INVALID_HEX_COLOR",
        fieldPath = fieldPath,
        message = "Color '$value' at '$fieldPath' must use #RRGGBB or #AARRGGBB hexadecimal format.",
        objectId = objectId,
      )
    }
  }

  private fun validateUnitRange(
    value: Float,
    fieldPath: String,
    issues: MutableList<LevelValidationIssue>,
    objectId: String? = null,
  ) {
    if (!value.isFinite() || value < 0f || value > 1f) {
      issues.error(
        code = "VALUE_OUT_OF_RANGE",
        fieldPath = fieldPath,
        message = "Value at '$fieldPath' must be finite within [0.0, 1.0], got $value.",
        objectId = objectId,
      )
    }
  }

  private fun validateAssetRef(
    ref: String,
    fieldPath: String,
    issues: MutableList<LevelValidationIssue>,
    objectId: String? = null,
  ) {
    if (ref.isBlank() || ref.any { it.isWhitespace() }) {
      issues.error(
        code = "INVALID_ASSET_REF",
        fieldPath = fieldPath,
        message = "Asset reference '$ref' at '$fieldPath' must be non-blank and contain no whitespace.",
        objectId = objectId,
      )
      return
    }
    when {
      ref.startsWith(LevelAssetRefConvention.SCHEME_DRAWABLE) -> {
        val name = ref.removePrefix(LevelAssetRefConvention.SCHEME_DRAWABLE)
        if (!DRAWABLE_NAME_REGEX.matches(name)) {
          issues.error(
            code = "INVALID_ASSET_REF",
            fieldPath = fieldPath,
            message = "Drawable reference '$ref' must have a valid Android resource name ([a-z][a-z0-9_]*).",
            objectId = objectId,
          )
        }
      }
      ref.startsWith(LevelAssetRefConvention.SCHEME_ASSET) -> {
        val path = ref.removePrefix(LevelAssetRefConvention.SCHEME_ASSET)
        if (!isValidRelativeAssetPath(path)) {
          issues.error(
            code = "INVALID_ASSET_REF",
            fieldPath = fieldPath,
            message = "Asset path '$ref' must be a clean relative path without '..' or leading/trailing '/'.",
            objectId = objectId,
          )
        }
      }
      ref.startsWith(LevelAssetRefConvention.SCHEME_PLACEHOLDER) -> {
        val path = ref.removePrefix(LevelAssetRefConvention.SCHEME_PLACEHOLDER)
        if (!isValidRelativeAssetPath(path)) {
          issues.error(
            code = "INVALID_ASSET_REF",
            fieldPath = fieldPath,
            message = "Placeholder asset reference '$ref' must use a clean relative identifier without '..'.",
            objectId = objectId,
          )
        } else {
          issues.warning(
            code = "PLACEHOLDER_ASSET_REFERENCE",
            fieldPath = fieldPath,
            message = "Asset reference '$ref' is a pre-production placeholder.",
            objectId = objectId,
          )
        }
      }
      else -> {
        issues.error(
          code = "INVALID_ASSET_REF_SCHEME",
          fieldPath = fieldPath,
          message = "Asset reference '$ref' must start with one of ${LevelAssetRefConvention.ALLOWED_SCHEMES}.",
          objectId = objectId,
        )
      }
    }
  }

  private fun isValidRelativeAssetPath(path: String): Boolean {
    if (path.isEmpty() || path.startsWith("/") || path.endsWith("/")) return false
    if (path.contains("..") || path.contains("//")) return false
    return ASSET_PATH_REGEX.matches(path)
  }

  private fun MutableList<LevelValidationIssue>.error(
    code: String,
    fieldPath: String,
    message: String,
    objectId: String? = null,
  ) {
    add(LevelValidationIssue(ValidationSeverity.ERROR, code, fieldPath, message, objectId))
  }

  private fun MutableList<LevelValidationIssue>.warning(
    code: String,
    fieldPath: String,
    message: String,
    objectId: String? = null,
  ) {
    add(LevelValidationIssue(ValidationSeverity.WARNING, code, fieldPath, message, objectId))
  }

  companion object {
    private val STABLE_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]*$")
    private val HEX_COLOR_REGEX = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
    private val DRAWABLE_NAME_REGEX = Regex("^[a-z][a-z0-9_]*$")
    private val ASSET_PATH_REGEX = Regex("^[a-z0-9][a-z0-9._/-]*$")
    private val EXTENSION_TYPE_REGEX = Regex("^ext:[a-z][a-z0-9_]*\\.[a-z][a-z0-9_]*$")
    private const val MAX_RECOMMENDED_SCROLL_FACTOR = 2.5f
    private const val MAX_RECOMMENDED_WIND_SPEED = 1000f
  }
}
