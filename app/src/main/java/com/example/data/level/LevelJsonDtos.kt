package com.example.data.level

import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.Moshi
import java.io.IOException

/**
 * Moshi JSON DTOs for Mobius Heroes data-driven levels.
 *
 * Every nested class uses `@JsonClass(generateAdapter = true)` so KSP generates compile-time
 * adapters with zero reflection overhead. Required fields are typed nullable in the DTO layer
 * so [LevelDtoMapper] can reject missing fields explicitly with actionable field-path diagnostics
 * instead of silently substituting placeholder values.
 */
@JsonClass(generateAdapter = true)
data class LevelDefinitionDto(
  val schemaVersion: Int? = null,
  val id: String? = null,
  val zoneId: String? = null,
  val actId: String? = null,
  val actNumber: Int? = null,
  val displayName: String? = null,
  val dimensions: LevelDimensionsDto? = null,
  val environment: LevelEnvironmentDto? = null,
  val parallaxBands: List<ParallaxBandDto>? = null,
  val terrain: LevelTerrainDto? = null,
  val objects: List<LevelObjectPlacementDto>? = null,
  val bossEncounters: List<BossEncounterReferenceDto>? = null,
  val metadata: LevelMetadataDto? = null,
)

@JsonClass(generateAdapter = true)
data class LevelDimensionsDto(
  val lengthUnits: Float? = null,
  val worldHeightUnits: Float? = null,
  val baselineGroundY: Float? = null,
  val defaultScrollSpeedUnitsPerSec: Float? = null,
)

@JsonClass(generateAdapter = true)
data class LevelPaletteDto(
  val skyTopHex: String? = null,
  val skyBottomHex: String? = null,
  val horizonAccentHex: String? = null,
  val groundTintHex: String? = null,
  val ambientTintHex: String? = null,
  val ambientTintAlpha: Float? = null,
)

@JsonClass(generateAdapter = true)
data class LevelAtmosphereDto(
  val fogEnabled: Boolean = false,
  val fogColorHex: String? = null,
  val fogDensity: Float = 0f,
  val fogNearRatio: Float = 0.25f,
  val fogFarRatio: Float = 0.95f,
  val isDarkStage: Boolean = false,
  val rimLightHex: String? = null,
  val rimLightAlpha: Float? = null,
)

@JsonClass(generateAdapter = true)
data class WeatherLayerDto(
  val type: String? = null,
  val intensity: Float? = null,
  val windVelocityX: Float = 0f,
  val tintHex: String? = null,
  val particleAssetRef: String? = null,
)

@JsonClass(generateAdapter = true)
data class LevelWeatherDto(
  val type: String? = null,
  val intensity: Float = 0f,
  val windVelocityX: Float = 0f,
  val tintHex: String? = null,
  val particleAssetRef: String? = null,
  val secondaryLayers: List<WeatherLayerDto>? = null,
)

@JsonClass(generateAdapter = true)
data class LevelEnvironmentDto(
  val environmentId: String? = null,
  val biomeId: String? = null,
  val palette: LevelPaletteDto? = null,
  val atmosphere: LevelAtmosphereDto? = null,
  val weather: LevelWeatherDto? = null,
)

@JsonClass(generateAdapter = true)
data class ParallaxBandDto(
  val id: String? = null,
  val assetRef: String? = null,
  val depthOrder: Int? = null,
  val scrollFactorX: Float? = null,
  val scrollFactorY: Float = 0f,
  val verticalAnchor: Float = 0.5f,
  val scale: Float = 1.0f,
  val repeatX: Boolean = true,
  val mirrorAlternateTiles: Boolean = false,
  val opacity: Float = 1.0f,
  val tintHex: String? = null,
)

@JsonClass(generateAdapter = true)
data class TerrainSegmentDto(
  val id: String? = null,
  val kind: String? = null,
  val startX: Float? = null,
  val endX: Float? = null,
  val startY: Float? = null,
  val endY: Float? = null,
  val oneWay: Boolean = false,
  val surfaceTag: String? = null,
)

@JsonClass(generateAdapter = true)
data class LevelTerrainDto(
  val tilemapRef: String? = null,
  val tilesetRefs: List<String>? = null,
  val tileSizeUnits: Float? = null,
  val segments: List<TerrainSegmentDto>? = null,
)

@JsonClass(generateAdapter = true)
data class CollectibleConfigDto(
  val itemKind: String? = null,
  val value: Int = 1,
  val count: Int = 1,
  val pattern: String? = null,
  val spacingUnits: Float? = null,
)

@JsonClass(generateAdapter = true)
data class TraversalObjectConfigDto(
  val mechanic: String? = null,
  val directionDegrees: Float? = null,
  val impulsePower: Float? = null,
  val durationSeconds: Float? = null,
  val requiredTraversalTag: String? = null,
)

@JsonClass(generateAdapter = true)
data class HazardConfigDto(
  val hazardKind: String? = null,
  val damage: Int? = null,
  val knockbackPower: Float? = null,
  val telegraphSeconds: Float? = null,
  val periodSeconds: Float? = null,
  val patrolDistanceUnits: Float? = null,
)

@JsonClass(generateAdapter = true)
data class CheckpointConfigDto(
  val orderIndex: Int? = null,
  val respawnOffsetX: Float = 0f,
  val respawnOffsetY: Float = 0f,
)

@JsonClass(generateAdapter = true)
data class GoalConfigDto(
  val goalKind: String? = null,
  val nextLevelId: String? = null,
  val triggerBossEncounterId: String? = null,
  val completionRewardTag: String? = null,
)

@JsonClass(generateAdapter = true)
data class LevelObjectPropertiesDto(
  val collectible: CollectibleConfigDto? = null,
  val traversal: TraversalObjectConfigDto? = null,
  val hazard: HazardConfigDto? = null,
  val checkpoint: CheckpointConfigDto? = null,
  val goal: GoalConfigDto? = null,
  val bossEncounterId: String? = null,
  val extraParams: Map<String, String>? = null,
)

@JsonClass(generateAdapter = true)
data class LevelObjectPlacementDto(
  val id: String? = null,
  val type: String? = null,
  val category: String? = null,
  val x: Float? = null,
  val y: Float? = null,
  val width: Float? = null,
  val height: Float? = null,
  val assetRef: String? = null,
  val tags: List<String>? = null,
  val properties: LevelObjectPropertiesDto? = null,
)

@JsonClass(generateAdapter = true)
data class BossEncounterReferenceDto(
  val id: String? = null,
  val bossId: String? = null,
  val triggerX: Float? = null,
  val arenaStartX: Float? = null,
  val arenaEndX: Float? = null,
  val cameraPreset: String? = null,
  val isActFinale: Boolean = false,
  val assetManifestRef: String? = null,
)

@JsonClass(generateAdapter = true)
data class LevelMetadataDto(
  val author: String? = null,
  val description: String? = null,
  val recommendedPower: Int? = null,
  val targetDurationSeconds: Int? = null,
  val musicTrackRef: String? = null,
  val ambientAudioRef: String? = null,
  val tags: List<String>? = null,
  val extra: Map<String, String>? = null,
)

sealed interface LevelJsonParseResult {
  data class Success(val dto: LevelDefinitionDto) : LevelJsonParseResult
  data class MalformedJson(val message: String) : LevelJsonParseResult
}

/**
 * Moshi JSON serializer/parser using KSP-generated adapters directly (no reflection factory).
 */
class LevelJsonParser(
  moshi: Moshi = Moshi.Builder().build(),
) {
  private val adapter = moshi.adapter(LevelDefinitionDto::class.java).failOnUnknown()

  fun parse(json: String): LevelJsonParseResult {
    if (json.isBlank()) {
      return LevelJsonParseResult.MalformedJson("Level JSON content is empty or blank.")
    }
    return try {
      val parsed = adapter.fromJson(json)
      if (parsed == null) {
        LevelJsonParseResult.MalformedJson("Level JSON decoded to null.")
      } else {
        LevelJsonParseResult.Success(parsed)
      }
    } catch (e: JsonEncodingException) {
      LevelJsonParseResult.MalformedJson("Malformed JSON syntax: ${e.message ?: "unexpected token"}")
    } catch (e: JsonDataException) {
      LevelJsonParseResult.MalformedJson("Invalid JSON structure or unknown field: ${e.message ?: "type mismatch"}")
    } catch (e: IOException) {
      LevelJsonParseResult.MalformedJson("I/O error while reading JSON: ${e.message ?: "unknown error"}")
    }
  }

  fun toJson(dto: LevelDefinitionDto): String = adapter.toJson(dto)
}
