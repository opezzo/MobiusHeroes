package com.example

import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelConversionResult
import com.example.data.level.LevelDtoMapper
import com.example.data.level.LevelJsonParseResult
import com.example.data.level.LevelJsonParser
import com.example.data.level.LevelLoadError
import com.example.data.level.LevelLoadResult
import com.example.domain.level.CheckpointConfig
import com.example.domain.level.CollectibleConfig
import com.example.domain.level.GoalConfig
import com.example.domain.level.HazardConfig
import com.example.domain.level.LevelAtmosphereConfig
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelDimensions
import com.example.domain.level.LevelEnvironmentConfig
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectPlacement
import com.example.domain.level.LevelObjectProperties
import com.example.domain.level.LevelObjectTypes
import com.example.domain.level.LevelPaletteConfig
import com.example.domain.level.LevelSchemaVersion
import com.example.domain.level.LevelTerrainDefinition
import com.example.domain.level.LevelValidator
import com.example.domain.level.LevelWeatherConfig
import com.example.domain.level.LevelWeatherTypes
import com.example.domain.level.ParallaxBandDefinition
import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import com.example.domain.level.TraversalObjectConfig
import com.example.domain.level.ValidationSeverity
import com.example.domain.level.WeatherLayerConfig
import java.io.FileNotFoundException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LevelDataContractTest {

  private val parser = LevelJsonParser()
  private val mapper = LevelDtoMapper()
  private val validator = LevelValidator()

  // ---- JSON PARSING ----

  @Test
  fun `valid minimal JSON parses, converts, and validates cleanly with optional fields omitted`() {
    val json = minimalValidLevelJson()
    val parsed = parser.parse(json)
    assertTrue("Expected parse success, got $parsed", parsed is LevelJsonParseResult.Success)
    val dto = (parsed as LevelJsonParseResult.Success).dto

    val converted = mapper.toDomain(dto)
    assertTrue("Expected conversion success, got $converted", converted is LevelConversionResult.Success)
    val level = (converted as LevelConversionResult.Success).level

    assertEquals("z2_a1_minimal", level.id)
    assertEquals(LevelSchemaVersion.CURRENT, level.schemaVersion)
    assertNull(level.environment.atmosphere)
    assertNull(level.environment.weather)
    assertNull(level.metadata)
    assertTrue(level.bossEncounters.isEmpty())
    assertEquals(true, level.parallaxBands.first().repeatX)
    assertEquals(1.0f, level.parallaxBands.first().opacity, 0.0001f)

    val report = validator.validate(level)
    assertTrue("Expected valid report, errors: ${report.errors}", report.isValid)
    assertEquals(0, report.errors.size)
  }

  @Test
  fun `missing required fields are rejected with explicit mapping diagnostics`() {
    val jsonMissingRequired = """
      {
        "schemaVersion": 1,
        "zoneId": "zone_1",
        "actId": "act_1",
        "actNumber": 1,
        "displayName": "Incomplete Stage"
      }
    """.trimIndent()

    val parsed = parser.parse(jsonMissingRequired) as LevelJsonParseResult.Success
    val converted = mapper.toDomain(parsed.dto)

    assertTrue("Expected Failure, got $converted", converted is LevelConversionResult.Failure)
    val errors = (converted as LevelConversionResult.Failure).errors
    assertTrue(errors.any { it.contains("'id'") })
    assertTrue(errors.any { it.contains("'dimensions'") })
    assertTrue(errors.any { it.contains("'environment'") })
    assertTrue(errors.any { it.contains("'parallaxBands'") })
    assertTrue(errors.any { it.contains("'terrain'") })
    assertTrue(errors.any { it.contains("'objects'") })
  }

  @Test
  fun `malformed JSON and unknown properties produce controlled MalformedJson errors`() {
    val brokenSyntax = parser.parse("{ \"schemaVersion\": 1, \"id\": ")
    assertTrue(brokenSyntax is LevelJsonParseResult.MalformedJson)

    val emptyPayload = parser.parse("   ")
    assertTrue(emptyPayload is LevelJsonParseResult.MalformedJson)

    val unknownField = parser.parse("""{"schemaVersion": 1, "executableScript": "run()"}""")
    assertTrue(
      "Unknown JSON fields must fail strictly via failOnUnknown()",
      unknownField is LevelJsonParseResult.MalformedJson,
    )
  }

  @Test
  fun `unsupported schemaVersion is rejected explicitly`() {
    val jsonFutureSchema = minimalValidLevelJson().replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
    val parsed = parser.parse(jsonFutureSchema) as LevelJsonParseResult.Success
    val converted = mapper.toDomain(parsed.dto)

    assertTrue(converted is LevelConversionResult.UnsupportedSchemaVersion)
    val unsupported = converted as LevelConversionResult.UnsupportedSchemaVersion
    assertEquals(99, unsupported.foundVersion)
    assertEquals(LevelSchemaVersion.SUPPORTED_VERSIONS, unsupported.supportedVersions)
  }

  @Test
  fun `invalid enum strings in DTO fail conversion without creating misleading domain objects`() {
    val badCategoryJson = minimalValidLevelJson().replace("\"GOAL\"", "\"FLYING_SAUCER\"")
    val parsed = parser.parse(badCategoryJson) as LevelJsonParseResult.Success
    val converted = mapper.toDomain(parsed.dto)

    assertTrue(converted is LevelConversionResult.Failure)
    val errors = (converted as LevelConversionResult.Failure).errors
    assertTrue(errors.any { it.contains("FLYING_SAUCER") })
  }

  // ---- EXTENSIBILITY (NON-COAST ENVIRONMENT) ----

  @Test
  fun `contract supports multi-weather dark industrial zone with extension object type`() {
    val industrialLevel = baseValidLevel().copy(
      id = "z2_a2_iron_foundry",
      zoneId = "zone_2",
      actId = "act_2",
      actNumber = 2,
      displayName = "Iron Foundry — Act 2",
      environment = LevelEnvironmentConfig(
        environmentId = "env_industrial",
        biomeId = "industrial_steel",
        palette = LevelPaletteConfig(
          skyTopHex = "#101628",
          skyBottomHex = "#24304E",
          horizonAccentHex = "#FF6D2C",
          groundTintHex = "#3A4254",
          ambientTintHex = "#1B2238",
          ambientTintAlpha = 0.24f,
        ),
        atmosphere = LevelAtmosphereConfig(
          fogEnabled = true,
          fogColorHex = "#26314A",
          fogDensity = 0.35f,
          fogNearRatio = 0.30f,
          fogFarRatio = 0.90f,
          isDarkStage = true,
          rimLightHex = "#8B6BFF",
          rimLightAlpha = 0.16f,
        ),
        weather = LevelWeatherConfig(
          type = LevelWeatherTypes.RAIN,
          intensity = 0.65f,
          windVelocityX = -180f,
          tintHex = "#9EC8FF",
          secondaryLayers = listOf(
            WeatherLayerConfig(
              type = LevelWeatherTypes.SPARKS,
              intensity = 0.3f,
              windVelocityX = -40f,
              tintHex = "#FFAA33",
            ),
          ),
        ),
      ),
      parallaxBands = listOf(
        ParallaxBandDefinition("band_night_sky", "asset:levels/z2/sky.png", -120, 0.05f),
        ParallaxBandDefinition("band_smokestacks", "asset:levels/z2/stacks.png", -80, 0.18f),
        ParallaxBandDefinition("band_factory_mid", "drawable:img_env_industrial_parallax", -40, 0.40f),
        ParallaxBandDefinition("band_girders_near", "asset:levels/z2/girders.png", -15, 0.75f),
        ParallaxBandDefinition("band_fg_pipes", "asset:levels/z2/fg_pipes.png", 50, 1.30f),
      ),
      objects = baseValidLevel().objects + LevelObjectPlacement(
        id = "obj_foundry_crusher",
        type = "ext:industrial.crusher_piston",
        category = LevelObjectCategory.EXTENSION,
        x = 1800f,
        y = 220f,
        properties = LevelObjectProperties(extraParams = mapOf("cycleSeconds" to "3.0")),
      ),
    )

    val report = validator.validate(industrialLevel)
    assertTrue("Expected valid industrial level, errors: ${report.errors}", report.isValid)
    assertTrue(report.warnings.any { it.code == "EXTENSION_OBJECT_TYPE" })
  }

  // ---- VALIDATION ----

  @Test
  fun `invalid identifiers fail validation with actionable field paths`() {
    val bad = baseValidLevel().copy(
      id = "Invalid Level ID!",
      zoneId = "",
      actId = "Act 1",
      actNumber = 0,
      displayName = "   ",
    )
    val report = validator.validate(bad)
    assertFalse(report.isValid)
    assertTrue(report.errors.any { it.fieldPath == "id" })
    assertTrue(report.errors.any { it.fieldPath == "zoneId" })
    assertTrue(report.errors.any { it.fieldPath == "actId" })
    assertTrue(report.errors.any { it.fieldPath == "actNumber" })
    assertTrue(report.errors.any { it.fieldPath == "displayName" })
  }

  @Test
  fun `invalid hex colors fail validation`() {
    val bad = baseValidLevel().copy(
      environment = baseValidLevel().environment.copy(
        palette = LevelPaletteConfig(
          skyTopHex = "blue",
          skyBottomHex = "#12345",
          horizonAccentHex = "#ZZZZZZ",
          groundTintHex = "#11223344", // valid 8-digit ARGB
        ),
      ),
    )
    val report = validator.validate(bad)
    assertFalse(report.isValid)
    val colorErrors = report.errors.filter { it.code == "INVALID_HEX_COLOR" }
    assertEquals(3, colorErrors.size)
  }

  @Test
  fun `invalid numeric ranges fail validation`() {
    val bad = baseValidLevel().copy(
      dimensions = LevelDimensions(
        lengthUnits = -100f,
        worldHeightUnits = 0f,
        baselineGroundY = 500f,
        defaultScrollSpeedUnitsPerSec = Float.NaN,
      ),
      environment = baseValidLevel().environment.copy(
        atmosphere = LevelAtmosphereConfig(
          fogEnabled = true,
          fogColorHex = "#FFFFFF",
          fogDensity = 1.5f,
          fogNearRatio = 0.8f,
          fogFarRatio = 0.4f,
        ),
      ),
      parallaxBands = listOf(
        ParallaxBandDefinition(
          id = "band_bad",
          assetRef = "drawable:img_env_coast_parallax",
          depthOrder = -10,
          scrollFactorX = -0.2f,
          scale = 0f,
          opacity = 1.4f,
        ),
      ),
    )
    val report = validator.validate(bad)
    assertFalse(report.isValid)
    assertTrue(report.errors.any { it.fieldPath == "dimensions.lengthUnits" })
    assertTrue(report.errors.any { it.fieldPath == "dimensions.worldHeightUnits" })
    assertTrue(report.errors.any { it.fieldPath == "dimensions.defaultScrollSpeedUnitsPerSec" })
    assertTrue(report.errors.any { it.code == "VALUE_OUT_OF_RANGE" && it.fieldPath.contains("fogDensity") })
    assertTrue(report.errors.any { it.code == "INVALID_FOG_RANGE" })
    assertTrue(report.errors.any { it.code == "INVALID_PARALLAX_SCROLL_FACTOR" })
    assertTrue(report.errors.any { it.code == "INVALID_PARALLAX_SCALE" })
  }

  @Test
  fun `duplicate object identifiers fail and report affected objectId`() {
    val ring = LevelObjectPlacement(
      id = "obj_dup_ring",
      type = LevelObjectTypes.RING,
      category = LevelObjectCategory.COLLECTIBLE,
      x = 400f,
      y = 200f,
      properties = LevelObjectProperties(collectible = CollectibleConfig("gold_ring")),
    )
    val bad = baseValidLevel().copy(
      objects = baseValidLevel().objects + ring + ring.copy(x = 500f),
    )
    val report = validator.validate(bad)
    assertFalse(report.isValid)
    assertTrue(report.errors.any { it.code == "DUPLICATE_OBJECT_ID" && it.objectId == "obj_dup_ring" })
  }

  @Test
  fun `invalid object types and contradictory categories fail validation`() {
    val badObjects = baseValidLevel().objects + listOf(
      LevelObjectPlacement(
        id = "obj_unknown",
        type = "mystery.teleporter",
        category = LevelObjectCategory.TRAVERSAL,
        x = 600f,
        y = 200f,
        properties = LevelObjectProperties(traversal = TraversalObjectConfig("warp")),
      ),
      LevelObjectPlacement(
        id = "obj_mismatch",
        type = LevelObjectTypes.SPIKES,
        category = LevelObjectCategory.COLLECTIBLE,
        x = 700f,
        y = 200f,
        properties = LevelObjectProperties(collectible = CollectibleConfig("gold_ring")),
      ),
    )
    val report = validator.validate(baseValidLevel().copy(objects = badObjects))
    assertFalse(report.isValid)
    assertTrue(report.errors.any { it.code == "UNSUPPORTED_OBJECT_TYPE" && it.objectId == "obj_unknown" })
    assertTrue(report.errors.any { it.code == "CONTRADICTORY_OBJECT_CATEGORY" && it.objectId == "obj_mismatch" })
  }

  @Test
  fun `invalid asset references are reported across parallax, terrain, and objects`() {
    val bad = baseValidLevel().copy(
      parallaxBands = listOf(
        ParallaxBandDefinition("band_bad_scheme", "http://example.com/bg.png", -10, 0.2f),
        ParallaxBandDefinition("band_traversal", "asset:../secrets.json", -5, 0.3f),
        ParallaxBandDefinition("band_bad_drawable", "drawable:InvalidUpperCase", -2, 0.4f),
      ),
      terrain = baseValidLevel().terrain.copy(
        tilemapRef = "no_scheme_tilemap.tmj",
      ),
    )
    val report = validator.validate(bad)
    assertFalse(report.isValid)
    assertTrue(report.errors.any { it.code == "INVALID_ASSET_REF_SCHEME" && it.objectId == "band_bad_scheme" })
    assertTrue(report.errors.any { it.code == "INVALID_ASSET_REF" && it.objectId == "band_traversal" })
    assertTrue(report.errors.any { it.code == "INVALID_ASSET_REF" && it.objectId == "band_bad_drawable" })
    assertTrue(report.errors.any { it.code == "INVALID_ASSET_REF_SCHEME" && it.fieldPath == "terrain.tilemapRef" })
  }

  @Test
  fun `missing required object properties and contradictory terrain or progression fail validation`() {
    val bad = baseValidLevel().copy(
      terrain = baseValidLevel().terrain.copy(
        segments = listOf(
          TerrainSegmentDefinition("seg_ground", TerrainSegmentKind.GROUND, 0f, 1000f, 192f, 192f),
          TerrainSegmentDefinition("seg_bad_gap", TerrainSegmentKind.GAP, 500f, 700f, 0f, 0f),
        ),
      ),
      objects = listOf(
        // Multi-ring missing spacingUnits
        LevelObjectPlacement(
          id = "obj_rings_no_spacing",
          type = LevelObjectTypes.RING_LINE,
          category = LevelObjectCategory.COLLECTIBLE,
          x = 300f,
          y = 220f,
          properties = LevelObjectProperties(
            collectible = CollectibleConfig("gold_ring", value = 1, count = 5, spacingUnits = null),
          ),
        ),
        // Spring missing impulsePower
        LevelObjectPlacement(
          id = "obj_spring_no_impulse",
          type = LevelObjectTypes.SPRING_UP,
          category = LevelObjectCategory.TRAVERSAL,
          x = 600f,
          y = 192f,
          properties = LevelObjectProperties(traversal = TraversalObjectConfig("vertical_launch", impulsePower = null)),
        ),
        // Patrol badnik missing patrolDistanceUnits
        LevelObjectPlacement(
          id = "obj_patrol_no_dist",
          type = LevelObjectTypes.PATROL_BADNIK,
          category = LevelObjectCategory.HAZARD,
          x = 900f,
          y = 192f,
          properties = LevelObjectProperties(hazard = HazardConfig("patrol_badnik", damage = 1, patrolDistanceUnits = null)),
        ),
        // Checkpoint placed AFTER goal
        LevelObjectPlacement(
          id = "obj_late_cp",
          type = LevelObjectTypes.CHECKPOINT_POST,
          category = LevelObjectCategory.CHECKPOINT,
          x = 3800f,
          y = 192f,
          properties = LevelObjectProperties(checkpoint = CheckpointConfig(orderIndex = 1)),
        ),
        LevelObjectPlacement(
          id = "obj_goal",
          type = LevelObjectTypes.GOAL_SIGNPOST,
          category = LevelObjectCategory.GOAL,
          x = 3600f,
          y = 192f,
          properties = LevelObjectProperties(goal = GoalConfig("act_goal")),
        ),
      ),
    )

    val report = validator.validate(bad)
    assertFalse(report.isValid)
    assertTrue(report.errors.any { it.code == "CONTRADICTORY_TERRAIN_GAP_OVERLAP" })
    assertTrue(report.errors.any { it.code == "MISSING_REQUIRED_OBJECT_PROPERTY" && it.objectId == "obj_rings_no_spacing" })
    assertTrue(report.errors.any { it.code == "MISSING_REQUIRED_OBJECT_PROPERTY" && it.objectId == "obj_spring_no_impulse" })
    assertTrue(report.errors.any { it.code == "MISSING_REQUIRED_OBJECT_PROPERTY" && it.objectId == "obj_patrol_no_dist" })
    assertTrue(report.errors.any { it.code == "CHECKPOINT_AFTER_GOAL" && it.objectId == "obj_late_cp" })
  }

  @Test
  fun `warnings are strictly distinguishable from fatal errors`() {
    val warningOnlyLevel = baseValidLevel().copy(
      environment = baseValidLevel().environment.copy(
        atmosphere = LevelAtmosphereConfig(fogEnabled = false, fogDensity = 0.3f),
      ),
      parallaxBands = listOf(
        ParallaxBandDefinition("band_a", "placeholder:levels/bg_a.png", depthOrder = -20, scrollFactorX = 0.2f),
        ParallaxBandDefinition("band_b", "drawable:img_env_coast_parallax", depthOrder = -20, scrollFactorX = 0.5f),
      ),
      objects = listOf(
        LevelObjectPlacement(
          id = "obj_goal_only",
          type = LevelObjectTypes.GOAL_SIGNPOST,
          category = LevelObjectCategory.GOAL,
          x = 3600f,
          y = 192f,
          properties = LevelObjectProperties(goal = GoalConfig("act_goal")),
        ),
      ),
    )

    val report = validator.validate(warningOnlyLevel)
    assertTrue("Warnings must not make a valid level fail validation", report.isValid)
    assertEquals(0, report.errors.size)
    assertTrue(report.warnings.all { it.severity == ValidationSeverity.WARNING })
    assertTrue(report.warnings.any { it.code == "PLACEHOLDER_ASSET_REFERENCE" })
    assertTrue(report.warnings.any { it.code == "DUPLICATE_PARALLAX_DEPTH" })
    assertTrue(report.warnings.any { it.code == "FOG_PARAMS_IGNORED" })
    assertTrue(report.warnings.any { it.code == "NO_COLLECTIBLES" })
    assertTrue(report.warnings.any { it.code == "NO_CHECKPOINTS" })
  }

  // ---- REPOSITORY PIPELINE ----

  @Test
  fun `AssetLevelRepository returns structured errors for invalid id, missing file, and validation failure`() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val fakeSource = InMemoryLevelAssetSource(
      mapOf(
        "levels/z2_a1_minimal.json" to minimalValidLevelJson(),
        "levels/z2_a1_broken.json" to "{ not valid json",
        "levels/z2_a1_bad_color.json" to minimalValidLevelJson().replace("#1A7BE8", "not-a-hex"),
      ),
    )
    val repo = AssetLevelRepository(
      assetTextSource = fakeSource,
      ioDispatcher = dispatcher,
    )

    val available = repo.listAvailableLevelIds()
    assertEquals(listOf("z2_a1_bad_color", "z2_a1_broken", "z2_a1_minimal"), available)

    val ok = repo.loadLevel("z2_a1_minimal")
    assertTrue(ok is LevelLoadResult.Success)
    assertNotNull((ok as LevelLoadResult.Success).level)

    val traversal = repo.loadLevel("../etc/passwd")
    assertTrue(traversal is LevelLoadResult.Failure)
    assertTrue((traversal as LevelLoadResult.Failure).error is LevelLoadError.InvalidLevelId)

    val missing = repo.loadLevel("z9_a9_missing")
    assertTrue(missing is LevelLoadResult.Failure)
    assertTrue((missing as LevelLoadResult.Failure).error is LevelLoadError.AssetNotFound)

    val malformed = repo.loadLevel("z2_a1_broken")
    assertTrue(malformed is LevelLoadResult.Failure)
    assertTrue((malformed as LevelLoadResult.Failure).error is LevelLoadError.MalformedJson)

    val invalid = repo.loadLevel("z2_a1_bad_color")
    assertTrue(invalid is LevelLoadResult.Failure)
    assertTrue((invalid as LevelLoadResult.Failure).error is LevelLoadError.ValidationFailure)
  }

  // ---- HELPERS ----

  private fun baseValidLevel(): LevelDefinition = LevelDefinition(
    id = "z1_a1_test_base",
    schemaVersion = LevelSchemaVersion.CURRENT,
    zoneId = "zone_1",
    actId = "act_1",
    actNumber = 1,
    displayName = "Test Stage — Act 1",
    dimensions = LevelDimensions(
      lengthUnits = 4000f,
      worldHeightUnits = 1000f,
      baselineGroundY = 192f,
      defaultScrollSpeedUnitsPerSec = 400f,
    ),
    environment = LevelEnvironmentConfig(
      environmentId = "env_coast",
      biomeId = "coast_sand",
      palette = LevelPaletteConfig(
        skyTopHex = "#1A7BE8",
        skyBottomHex = "#8FD8FF",
        horizonAccentHex = "#38D1FF",
        groundTintHex = "#E6B86A",
      ),
    ),
    parallaxBands = listOf(
      ParallaxBandDefinition(
        id = "band_main",
        assetRef = "drawable:img_env_coast_parallax",
        depthOrder = -30,
        scrollFactorX = 0.45f,
      ),
    ),
    terrain = LevelTerrainDefinition(
      tilemapRef = "asset:levels/tilemaps/z1_a1.tmj",
      tilesetRefs = listOf("asset:levels/tilesets/z1.png"),
      tileSizeUnits = 64f,
      segments = listOf(
        TerrainSegmentDefinition("seg_ground_main", TerrainSegmentKind.GROUND, 0f, 4000f, 192f, 192f),
      ),
    ),
    objects = listOf(
      LevelObjectPlacement(
        id = "obj_ring_1",
        type = LevelObjectTypes.RING,
        category = LevelObjectCategory.COLLECTIBLE,
        x = 600f,
        y = 240f,
        properties = LevelObjectProperties(collectible = CollectibleConfig("gold_ring")),
      ),
      LevelObjectPlacement(
        id = "obj_cp_1",
        type = LevelObjectTypes.CHECKPOINT_POST,
        category = LevelObjectCategory.CHECKPOINT,
        x = 2000f,
        y = 192f,
        properties = LevelObjectProperties(checkpoint = CheckpointConfig(orderIndex = 1)),
      ),
      LevelObjectPlacement(
        id = "obj_goal_1",
        type = LevelObjectTypes.GOAL_SIGNPOST,
        category = LevelObjectCategory.GOAL,
        x = 3800f,
        y = 192f,
        properties = LevelObjectProperties(goal = GoalConfig("act_goal")),
      ),
    ),
  )

  private fun minimalValidLevelJson(): String = """
    {
      "schemaVersion": 1,
      "id": "z2_a1_minimal",
      "zoneId": "zone_2",
      "actId": "act_1",
      "actNumber": 1,
      "displayName": "Minimal Stage — Act 1",
      "dimensions": {
        "lengthUnits": 3000.0,
        "worldHeightUnits": 900.0,
        "baselineGroundY": 160.0,
        "defaultScrollSpeedUnitsPerSec": 380.0
      },
      "environment": {
        "environmentId": "env_coast",
        "biomeId": "coast_sand",
        "palette": {
          "skyTopHex": "#1A7BE8",
          "skyBottomHex": "#8FD8FF",
          "horizonAccentHex": "#38D1FF",
          "groundTintHex": "#E6B86A"
        }
      },
      "parallaxBands": [
        {
          "id": "band_vista",
          "assetRef": "drawable:img_env_coast_parallax",
          "depthOrder": -30,
          "scrollFactorX": 0.45
        }
      ],
      "terrain": {
        "tilemapRef": "asset:levels/tilemaps/z2_a1.tmj",
        "tileSizeUnits": 64.0
      },
      "objects": [
        {
          "id": "obj_ring_start",
          "type": "collectible.ring",
          "category": "COLLECTIBLE",
          "x": 400.0,
          "y": 220.0,
          "properties": {
            "collectible": {
              "itemKind": "gold_ring"
            }
          }
        },
        {
          "id": "obj_cp_mid",
          "type": "progression.checkpoint_post",
          "category": "CHECKPOINT",
          "x": 1500.0,
          "y": 160.0,
          "properties": {
            "checkpoint": {
              "orderIndex": 1
            }
          }
        },
        {
          "id": "obj_goal_end",
          "type": "progression.goal_signpost",
          "category": "GOAL",
          "x": 2800.0,
          "y": 160.0,
          "properties": {
            "goal": {
              "goalKind": "act_goal"
            }
          }
        }
      ]
    }
  """.trimIndent()

  private class InMemoryLevelAssetSource(
    private val files: Map<String, String>,
  ) : LevelAssetTextSource {
    override fun readText(assetPath: String): String =
      files[assetPath] ?: throw FileNotFoundException(assetPath)

    override fun listEntries(directoryPath: String): List<String> {
      val prefix = "$directoryPath/"
      return files.keys
        .filter { it.startsWith(prefix) }
        .map { it.removePrefix(prefix) }
        .sorted()
    }
  }
}
