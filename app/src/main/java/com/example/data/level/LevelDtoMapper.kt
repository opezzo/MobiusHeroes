package com.example.data.level

import com.example.domain.level.BossEncounterReference
import com.example.domain.level.CheckpointConfig
import com.example.domain.level.CollectibleConfig
import com.example.domain.level.GoalConfig
import com.example.domain.level.HazardConfig
import com.example.domain.level.LevelAtmosphereConfig
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelDimensions
import com.example.domain.level.LevelEnvironmentConfig
import com.example.domain.level.LevelMetadata
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectPlacement
import com.example.domain.level.LevelObjectProperties
import com.example.domain.level.LevelPaletteConfig
import com.example.domain.level.LevelSchemaVersion
import com.example.domain.level.LevelTerrainDefinition
import com.example.domain.level.LevelWeatherConfig
import com.example.domain.level.ParallaxBandDefinition
import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import com.example.domain.level.TraversalObjectConfig
import com.example.domain.level.WeatherLayerConfig

sealed interface LevelConversionResult {
  data class Success(val level: LevelDefinition) : LevelConversionResult

  data class UnsupportedSchemaVersion(
    val foundVersion: Int,
    val supportedVersions: Set<Int>,
  ) : LevelConversionResult

  data class Failure(
    val errors: List<String>,
  ) : LevelConversionResult
}

/**
 * Converts Moshi [LevelDefinitionDto] objects into immutable [LevelDefinition] domain models.
 * Rejects missing required fields, unsupported schema versions, and unrecognized enum tokens
 * explicitly rather than silently fabricating defaults.
 */
class LevelDtoMapper {

  fun toDomain(dto: LevelDefinitionDto): LevelConversionResult {
    val schemaVersion = dto.schemaVersion
    if (schemaVersion != null && !LevelSchemaVersion.isSupported(schemaVersion)) {
      return LevelConversionResult.UnsupportedSchemaVersion(
        foundVersion = schemaVersion,
        supportedVersions = LevelSchemaVersion.SUPPORTED_VERSIONS,
      )
    }

    val errors = mutableListOf<String>()

    if (schemaVersion == null) errors.add("Missing required field 'schemaVersion'.")
    val id = dto.id.requirePresent("id", errors)
    val zoneId = dto.zoneId.requirePresent("zoneId", errors)
    val actId = dto.actId.requirePresent("actId", errors)
    val actNumber = dto.actNumber.requirePresent("actNumber", errors)
    val displayName = dto.displayName.requirePresent("displayName", errors)

    val dimensions = mapDimensions(dto.dimensions, errors)
    val environment = mapEnvironment(dto.environment, errors)
    val parallaxBands = mapParallaxBands(dto.parallaxBands, errors)
    val terrain = mapTerrain(dto.terrain, errors)
    val objects = mapObjects(dto.objects, errors)
    val bossEncounters = mapBossEncounters(dto.bossEncounters.orEmpty(), errors)
    val metadata = dto.metadata?.let { mapMetadata(it) }

    if (
      errors.isNotEmpty() ||
      schemaVersion == null ||
      id == null ||
      zoneId == null ||
      actId == null ||
      actNumber == null ||
      displayName == null ||
      dimensions == null ||
      environment == null ||
      parallaxBands == null ||
      terrain == null ||
      objects == null
    ) {
      return LevelConversionResult.Failure(errors.toList())
    }

    return LevelConversionResult.Success(
      LevelDefinition(
        id = id,
        schemaVersion = schemaVersion,
        zoneId = zoneId,
        actId = actId,
        actNumber = actNumber,
        displayName = displayName,
        dimensions = dimensions,
        environment = environment,
        parallaxBands = parallaxBands,
        terrain = terrain,
        objects = objects,
        bossEncounters = bossEncounters,
        metadata = metadata,
      ),
    )
  }

  private fun mapDimensions(
    dto: LevelDimensionsDto?,
    errors: MutableList<String>,
  ): LevelDimensions? {
    if (dto == null) {
      errors.add("Missing required object 'dimensions'.")
      return null
    }
    val length = dto.lengthUnits.requirePresent("dimensions.lengthUnits", errors)
    val height = dto.worldHeightUnits.requirePresent("dimensions.worldHeightUnits", errors)
    val groundY = dto.baselineGroundY.requirePresent("dimensions.baselineGroundY", errors)
    val speed = dto.defaultScrollSpeedUnitsPerSec.requirePresent("dimensions.defaultScrollSpeedUnitsPerSec", errors)
    if (length == null || height == null || groundY == null || speed == null) return null
    return LevelDimensions(
      lengthUnits = length,
      worldHeightUnits = height,
      baselineGroundY = groundY,
      defaultScrollSpeedUnitsPerSec = speed,
    )
  }

  private fun mapEnvironment(
    dto: LevelEnvironmentDto?,
    errors: MutableList<String>,
  ): LevelEnvironmentConfig? {
    if (dto == null) {
      errors.add("Missing required object 'environment'.")
      return null
    }
    val environmentId = dto.environmentId.requirePresent("environment.environmentId", errors)
    val biomeId = dto.biomeId.requirePresent("environment.biomeId", errors)
    val palette = mapPalette(dto.palette, errors)
    val atmosphere = dto.atmosphere?.let {
      LevelAtmosphereConfig(
        fogEnabled = it.fogEnabled,
        fogColorHex = it.fogColorHex,
        fogDensity = it.fogDensity,
        fogNearRatio = it.fogNearRatio,
        fogFarRatio = it.fogFarRatio,
        isDarkStage = it.isDarkStage,
        rimLightHex = it.rimLightHex,
        rimLightAlpha = it.rimLightAlpha,
      )
    }
    val weather = dto.weather?.let { mapWeather(it, errors) }

    if (environmentId == null || biomeId == null || palette == null) return null
    return LevelEnvironmentConfig(
      environmentId = environmentId,
      biomeId = biomeId,
      palette = palette,
      atmosphere = atmosphere,
      weather = weather,
    )
  }

  private fun mapPalette(
    dto: LevelPaletteDto?,
    errors: MutableList<String>,
  ): LevelPaletteConfig? {
    if (dto == null) {
      errors.add("Missing required object 'environment.palette'.")
      return null
    }
    val skyTop = dto.skyTopHex.requirePresent("environment.palette.skyTopHex", errors)
    val skyBottom = dto.skyBottomHex.requirePresent("environment.palette.skyBottomHex", errors)
    val horizon = dto.horizonAccentHex.requirePresent("environment.palette.horizonAccentHex", errors)
    val ground = dto.groundTintHex.requirePresent("environment.palette.groundTintHex", errors)
    if (skyTop == null || skyBottom == null || horizon == null || ground == null) return null
    return LevelPaletteConfig(
      skyTopHex = skyTop,
      skyBottomHex = skyBottom,
      horizonAccentHex = horizon,
      groundTintHex = ground,
      ambientTintHex = dto.ambientTintHex,
      ambientTintAlpha = dto.ambientTintAlpha,
    )
  }

  private fun mapWeather(
    dto: LevelWeatherDto,
    errors: MutableList<String>,
  ): LevelWeatherConfig? {
    val type = dto.type.requirePresent("environment.weather.type", errors)
    val layers = dto.secondaryLayers.orEmpty().mapIndexedNotNull { idx, layerDto ->
      val prefix = "environment.weather.secondaryLayers[$idx]"
      val layerType = layerDto.type.requirePresent("$prefix.type", errors)
      val layerIntensity = layerDto.intensity.requirePresent("$prefix.intensity", errors)
      if (layerType == null || layerIntensity == null) {
        null
      } else {
        WeatherLayerConfig(
          type = layerType,
          intensity = layerIntensity,
          windVelocityX = layerDto.windVelocityX,
          tintHex = layerDto.tintHex,
          particleAssetRef = layerDto.particleAssetRef,
        )
      }
    }
    if (type == null) return null
    return LevelWeatherConfig(
      type = type,
      intensity = dto.intensity,
      windVelocityX = dto.windVelocityX,
      tintHex = dto.tintHex,
      particleAssetRef = dto.particleAssetRef,
      secondaryLayers = layers,
    )
  }

  private fun mapParallaxBands(
    dtos: List<ParallaxBandDto>?,
    errors: MutableList<String>,
  ): List<ParallaxBandDefinition>? {
    if (dtos == null) {
      errors.add("Missing required array 'parallaxBands'.")
      return null
    }
    val mapped = mutableListOf<ParallaxBandDefinition>()
    dtos.forEachIndexed { idx, band ->
      val prefix = "parallaxBands[$idx]"
      val id = band.id.requirePresent("$prefix.id", errors)
      val assetRef = band.assetRef.requirePresent("$prefix.assetRef", errors)
      val depthOrder = band.depthOrder.requirePresent("$prefix.depthOrder", errors)
      val scrollX = band.scrollFactorX.requirePresent("$prefix.scrollFactorX", errors)
      if (id != null && assetRef != null && depthOrder != null && scrollX != null) {
        mapped.add(
          ParallaxBandDefinition(
            id = id,
            assetRef = assetRef,
            depthOrder = depthOrder,
            scrollFactorX = scrollX,
            scrollFactorY = band.scrollFactorY,
            verticalAnchor = band.verticalAnchor,
            scale = band.scale,
            repeatX = band.repeatX,
            mirrorAlternateTiles = band.mirrorAlternateTiles,
            opacity = band.opacity,
            tintHex = band.tintHex,
          ),
        )
      }
    }
    return mapped
  }

  private fun mapTerrain(
    dto: LevelTerrainDto?,
    errors: MutableList<String>,
  ): LevelTerrainDefinition? {
    if (dto == null) {
      errors.add("Missing required object 'terrain'.")
      return null
    }
    val tilemapRef = dto.tilemapRef.requirePresent("terrain.tilemapRef", errors)
    val tileSize = dto.tileSizeUnits.requirePresent("terrain.tileSizeUnits", errors)
    val segments = dto.segments.orEmpty().mapIndexedNotNull { idx, seg ->
      val prefix = "terrain.segments[$idx]"
      val id = seg.id.requirePresent("$prefix.id", errors)
      val kindRaw = seg.kind.requirePresent("$prefix.kind", errors)
      val kind = kindRaw?.let { parseTerrainSegmentKind(it, "$prefix.kind", errors) }
      val startX = seg.startX.requirePresent("$prefix.startX", errors)
      val endX = seg.endX.requirePresent("$prefix.endX", errors)
      val startY = seg.startY.requirePresent("$prefix.startY", errors)
      val endY = seg.endY.requirePresent("$prefix.endY", errors)
      if (id == null || kind == null || startX == null || endX == null || startY == null || endY == null) {
        null
      } else {
        TerrainSegmentDefinition(
          id = id,
          kind = kind,
          startX = startX,
          endX = endX,
          startY = startY,
          endY = endY,
          oneWay = seg.oneWay,
          surfaceTag = seg.surfaceTag,
        )
      }
    }
    if (tilemapRef == null || tileSize == null) return null
    return LevelTerrainDefinition(
      tilemapRef = tilemapRef,
      tilesetRefs = dto.tilesetRefs.orEmpty(),
      tileSizeUnits = tileSize,
      segments = segments,
    )
  }

  private fun mapObjects(
    dtos: List<LevelObjectPlacementDto>?,
    errors: MutableList<String>,
  ): List<LevelObjectPlacement>? {
    if (dtos == null) {
      errors.add("Missing required array 'objects'.")
      return null
    }
    val mapped = mutableListOf<LevelObjectPlacement>()
    dtos.forEachIndexed { idx, obj ->
      val prefix = "objects[$idx]"
      val id = obj.id.requirePresent("$prefix.id", errors)
      val type = obj.type.requirePresent("$prefix.type", errors)
      val categoryRaw = obj.category.requirePresent("$prefix.category", errors)
      val category = categoryRaw?.let { parseObjectCategory(it, "$prefix.category", errors) }
      val x = obj.x.requirePresent("$prefix.x", errors)
      val y = obj.y.requirePresent("$prefix.y", errors)
      val props = mapObjectProperties(obj.properties, prefix, errors)
      if (id != null && type != null && category != null && x != null && y != null) {
        mapped.add(
          LevelObjectPlacement(
            id = id,
            type = type,
            category = category,
            x = x,
            y = y,
            width = obj.width,
            height = obj.height,
            assetRef = obj.assetRef,
            tags = obj.tags.orEmpty().toSet(),
            properties = props,
          ),
        )
      }
    }
    return mapped
  }

  private fun mapObjectProperties(
    dto: LevelObjectPropertiesDto?,
    prefix: String,
    errors: MutableList<String>,
  ): LevelObjectProperties {
    if (dto == null) return LevelObjectProperties()

    val collectible = dto.collectible?.let { col ->
      val itemKind = col.itemKind.requirePresent("$prefix.properties.collectible.itemKind", errors)
      itemKind?.let {
        CollectibleConfig(
          itemKind = it,
          value = col.value,
          count = col.count,
          pattern = col.pattern,
          spacingUnits = col.spacingUnits,
        )
      }
    }
    val traversal = dto.traversal?.let { tr ->
      val mechanic = tr.mechanic.requirePresent("$prefix.properties.traversal.mechanic", errors)
      mechanic?.let {
        TraversalObjectConfig(
          mechanic = it,
          directionDegrees = tr.directionDegrees,
          impulsePower = tr.impulsePower,
          durationSeconds = tr.durationSeconds,
          requiredTraversalTag = tr.requiredTraversalTag,
        )
      }
    }
    val hazard = dto.hazard?.let { hz ->
      val kind = hz.hazardKind.requirePresent("$prefix.properties.hazard.hazardKind", errors)
      val damage = hz.damage.requirePresent("$prefix.properties.hazard.damage", errors)
      if (kind != null && damage != null) {
        HazardConfig(
          hazardKind = kind,
          damage = damage,
          knockbackPower = hz.knockbackPower,
          telegraphSeconds = hz.telegraphSeconds,
          periodSeconds = hz.periodSeconds,
          patrolDistanceUnits = hz.patrolDistanceUnits,
        )
      } else {
        null
      }
    }
    val checkpoint = dto.checkpoint?.let { cp ->
      val order = cp.orderIndex.requirePresent("$prefix.properties.checkpoint.orderIndex", errors)
      order?.let {
        CheckpointConfig(
          orderIndex = it,
          respawnOffsetX = cp.respawnOffsetX,
          respawnOffsetY = cp.respawnOffsetY,
        )
      }
    }
    val goal = dto.goal?.let { g ->
      val goalKind = g.goalKind.requirePresent("$prefix.properties.goal.goalKind", errors)
      goalKind?.let {
        GoalConfig(
          goalKind = it,
          nextLevelId = g.nextLevelId,
          triggerBossEncounterId = g.triggerBossEncounterId,
          completionRewardTag = g.completionRewardTag,
        )
      }
    }

    return LevelObjectProperties(
      collectible = collectible,
      traversal = traversal,
      hazard = hazard,
      checkpoint = checkpoint,
      goal = goal,
      bossEncounterId = dto.bossEncounterId,
      extraParams = dto.extraParams.orEmpty(),
    )
  }

  private fun mapBossEncounters(
    dtos: List<BossEncounterReferenceDto>,
    errors: MutableList<String>,
  ): List<BossEncounterReference> {
    val mapped = mutableListOf<BossEncounterReference>()
    dtos.forEachIndexed { idx, boss ->
      val prefix = "bossEncounters[$idx]"
      val id = boss.id.requirePresent("$prefix.id", errors)
      val bossId = boss.bossId.requirePresent("$prefix.bossId", errors)
      val triggerX = boss.triggerX.requirePresent("$prefix.triggerX", errors)
      val arenaStartX = boss.arenaStartX.requirePresent("$prefix.arenaStartX", errors)
      val arenaEndX = boss.arenaEndX.requirePresent("$prefix.arenaEndX", errors)
      if (id != null && bossId != null && triggerX != null && arenaStartX != null && arenaEndX != null) {
        mapped.add(
          BossEncounterReference(
            id = id,
            bossId = bossId,
            triggerX = triggerX,
            arenaStartX = arenaStartX,
            arenaEndX = arenaEndX,
            cameraPreset = boss.cameraPreset,
            isActFinale = boss.isActFinale,
            assetManifestRef = boss.assetManifestRef,
          ),
        )
      }
    }
    return mapped
  }

  private fun mapMetadata(dto: LevelMetadataDto): LevelMetadata =
    LevelMetadata(
      author = dto.author,
      description = dto.description,
      recommendedPower = dto.recommendedPower,
      targetDurationSeconds = dto.targetDurationSeconds,
      musicTrackRef = dto.musicTrackRef,
      ambientAudioRef = dto.ambientAudioRef,
      tags = dto.tags.orEmpty().toSet(),
      extra = dto.extra.orEmpty(),
    )

  private fun parseObjectCategory(
    raw: String,
    fieldPath: String,
    errors: MutableList<String>,
  ): LevelObjectCategory? =
    LevelObjectCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
      ?: run {
        errors.add("Unsupported object category '$raw' at '$fieldPath'.")
        null
      }

  private fun parseTerrainSegmentKind(
    raw: String,
    fieldPath: String,
    errors: MutableList<String>,
  ): TerrainSegmentKind? =
    TerrainSegmentKind.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
      ?: run {
        errors.add("Unsupported terrain segment kind '$raw' at '$fieldPath'.")
        null
      }

  private fun <T> T?.requirePresent(fieldPath: String, errors: MutableList<String>): T? {
    if (this == null) {
      errors.add("Missing required field '$fieldPath'.")
    }
    return this
  }
}
