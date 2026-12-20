package com.example.data.level

import android.content.res.AssetManager
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelValidationReport
import com.example.domain.level.LevelValidator
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Structured error diagnostics returned by [LevelRepository.loadLevel] without crashing the app.
 */
sealed interface LevelLoadError {
  val message: String

  data class InvalidLevelId(
    val requestedId: String,
    override val message: String,
  ) : LevelLoadError

  data class AssetNotFound(
    val assetPath: String,
    override val message: String,
  ) : LevelLoadError

  data class IoFailure(
    val assetPath: String,
    override val message: String,
  ) : LevelLoadError

  data class MalformedJson(
    override val message: String,
  ) : LevelLoadError

  data class UnsupportedSchemaVersion(
    val foundVersion: Int,
    val supportedVersions: Set<Int>,
    override val message: String,
  ) : LevelLoadError

  data class MappingFailure(
    val errors: List<String>,
    override val message: String,
  ) : LevelLoadError

  data class ValidationFailure(
    val report: LevelValidationReport,
    override val message: String,
  ) : LevelLoadError
}

/**
 * Structured result of loading and validating a data-driven level definition.
 */
sealed interface LevelLoadResult {
  data class Success(
    val level: LevelDefinition,
    val validationReport: LevelValidationReport,
  ) : LevelLoadResult

  data class Failure(
    val levelId: String,
    val error: LevelLoadError,
  ) : LevelLoadResult
}

/**
 * Minimal repository contract for retrieving validated level definitions.
 * Does not load or decode artwork bitmaps.
 */
interface LevelRepository {
  suspend fun loadLevel(levelId: String): LevelLoadResult
  suspend fun listAvailableLevelIds(): List<String>
}

/**
 * Text asset source abstraction isolating Android [AssetManager] from repository parsing logic.
 */
interface LevelAssetTextSource {
  fun readText(assetPath: String): String
  fun listEntries(directoryPath: String): List<String>
}

/**
 * Android [AssetManager]-backed text reader for bundled level JSON assets.
 */
class AndroidAssetLevelTextSource(
  private val assetManager: AssetManager,
) : LevelAssetTextSource {

  override fun readText(assetPath: String): String =
    assetManager.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }

  override fun listEntries(directoryPath: String): List<String> =
    assetManager.list(directoryPath)?.sorted().orEmpty()
}

/**
 * Asset-backed [LevelRepository] using Moshi KSP adapters, [LevelDtoMapper], and [LevelValidator].
 * Designed for plain constructor injection (no global singleton).
 */
class AssetLevelRepository(
  private val assetTextSource: LevelAssetTextSource,
  private val jsonParser: LevelJsonParser = LevelJsonParser(),
  private val dtoMapper: LevelDtoMapper = LevelDtoMapper(),
  private val validator: LevelValidator = LevelValidator(),
  private val levelsDirectory: String = DEFAULT_LEVELS_DIRECTORY,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LevelRepository {

  constructor(
    assetManager: AssetManager,
    jsonParser: LevelJsonParser = LevelJsonParser(),
    dtoMapper: LevelDtoMapper = LevelDtoMapper(),
    validator: LevelValidator = LevelValidator(),
    levelsDirectory: String = DEFAULT_LEVELS_DIRECTORY,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  ) : this(
    assetTextSource = AndroidAssetLevelTextSource(assetManager),
    jsonParser = jsonParser,
    dtoMapper = dtoMapper,
    validator = validator,
    levelsDirectory = levelsDirectory,
    ioDispatcher = ioDispatcher,
  )

  override suspend fun loadLevel(levelId: String): LevelLoadResult = withContext(ioDispatcher) {
    if (!SAFE_LEVEL_ID_REGEX.matches(levelId)) {
      return@withContext LevelLoadResult.Failure(
        levelId = levelId,
        error = LevelLoadError.InvalidLevelId(
          requestedId = levelId,
          message = "Requested levelId '$levelId' must match lowercase slug format [a-z0-9][a-z0-9_-]*.",
        ),
      )
    }

    val assetPath = "$levelsDirectory/$levelId.json"
    val rawJson = try {
      assetTextSource.readText(assetPath)
    } catch (_: FileNotFoundException) {
      return@withContext LevelLoadResult.Failure(
        levelId = levelId,
        error = LevelLoadError.AssetNotFound(
          assetPath = assetPath,
          message = "Level asset not found at '$assetPath'.",
        ),
      )
    } catch (e: IOException) {
      return@withContext LevelLoadResult.Failure(
        levelId = levelId,
        error = LevelLoadError.IoFailure(
          assetPath = assetPath,
          message = "Failed to read level asset '$assetPath': ${e.message ?: "unknown I/O error"}",
        ),
      )
    }

    loadFromJson(levelId = levelId, rawJson = rawJson)
  }

  /**
   * Parses, converts, and validates a JSON payload directly through the same repository pipeline.
   */
  fun loadFromJson(levelId: String, rawJson: String): LevelLoadResult {
    val dto = when (val parsed = jsonParser.parse(rawJson)) {
      is LevelJsonParseResult.Success -> parsed.dto
      is LevelJsonParseResult.MalformedJson -> {
        return LevelLoadResult.Failure(
          levelId = levelId,
          error = LevelLoadError.MalformedJson(parsed.message),
        )
      }
    }

    val domain = when (val converted = dtoMapper.toDomain(dto)) {
      is LevelConversionResult.Success -> converted.level
      is LevelConversionResult.UnsupportedSchemaVersion -> {
        return LevelLoadResult.Failure(
          levelId = levelId,
          error = LevelLoadError.UnsupportedSchemaVersion(
            foundVersion = converted.foundVersion,
            supportedVersions = converted.supportedVersions,
            message = "Unsupported level schemaVersion ${converted.foundVersion}. Supported: ${converted.supportedVersions}.",
          ),
        )
      }
      is LevelConversionResult.Failure -> {
        return LevelLoadResult.Failure(
          levelId = levelId,
          error = LevelLoadError.MappingFailure(
            errors = converted.errors,
            message = "Level DTO mapping failed with ${converted.errors.size} error(s): ${converted.errors.firstOrNull().orEmpty()}",
          ),
        )
      }
    }

    val report = validator.validate(domain)
    if (!report.isValid) {
      return LevelLoadResult.Failure(
        levelId = levelId,
        error = LevelLoadError.ValidationFailure(
          report = report,
          message = "Level '${domain.id}' failed validation with ${report.errors.size} error(s): ${report.errors.firstOrNull()?.message.orEmpty()}",
        ),
      )
    }

    return LevelLoadResult.Success(level = domain, validationReport = report)
  }

  override suspend fun listAvailableLevelIds(): List<String> = withContext(ioDispatcher) {
    try {
      assetTextSource
        .listEntries(levelsDirectory)
        .filter { it.endsWith(".json") }
        .map { it.removeSuffix(".json") }
        .filter { SAFE_LEVEL_ID_REGEX.matches(it) }
    } catch (_: IOException) {
      emptyList()
    }
  }

  companion object {
    const val DEFAULT_LEVELS_DIRECTORY: String = "levels"
    private val SAFE_LEVEL_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]*$")
  }
}
