package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelLoadError
import com.example.data.level.LevelLoadResult
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelSchemaVersion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class LevelAssetRepositoryTest {

  @Test
  fun `Frontier Coast Act 1 bundled asset loads via AssetManager, parses with Moshi, and validates cleanly`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dispatcher = StandardTestDispatcher(testScheduler)
    val repo = AssetLevelRepository(
      assetManager = context.assets,
      ioDispatcher = dispatcher,
    )

    val availableIds = repo.listAvailableLevelIds()
    assertTrue(
      "Expected z1_a1_frontier_coast in bundled levels, got $availableIds",
      "z1_a1_frontier_coast" in availableIds,
    )

    val result = repo.loadLevel("z1_a1_frontier_coast")
    assertTrue("Expected LevelLoadResult.Success, got $result", result is LevelLoadResult.Success)
    val success = result as LevelLoadResult.Success
    val level = success.level

    assertEquals("z1_a1_frontier_coast", level.id)
    assertEquals(LevelSchemaVersion.CURRENT, level.schemaVersion)
    assertEquals("zone_1", level.zoneId)
    assertEquals("act_1", level.actId)
    assertEquals(1, level.actNumber)
    assertEquals("Frontier Coast — Act 1", level.displayName)

    assertEquals(4, level.parallaxBands.size)
    assertTrue(level.parallaxBands.any { it.assetRef == "drawable:img_env_coast_parallax" })
    assertNotNull(level.environment.weather)
    assertNotNull(level.environment.atmosphere)
    assertEquals(7, level.terrain.segments.size)
    assertEquals(1, level.bossEncounters.size)

    // Verify all required sample object categories exist
    val categories = level.objects.map { it.category }.toSet()
    assertTrue(LevelObjectCategory.COLLECTIBLE in categories)
    assertTrue(LevelObjectCategory.TRAVERSAL in categories)
    assertTrue(LevelObjectCategory.HAZARD in categories)
    assertTrue(LevelObjectCategory.CHECKPOINT in categories)
    assertTrue(LevelObjectCategory.GOAL in categories)
    assertTrue(LevelObjectCategory.BOSS_TRIGGER in categories)

    // Sample passes validation with zero fatal errors and surfaces expected placeholder asset warnings
    assertTrue(success.validationReport.isValid)
    assertEquals(0, success.validationReport.errors.size)
    assertTrue(
      "Expected explicit PLACEHOLDER_ASSET_REFERENCE warnings on sample placeholder refs",
      success.validationReport.warnings.any { it.code == "PLACEHOLDER_ASSET_REFERENCE" },
    )
  }

  @Test
  fun `missing bundled level returns AssetNotFound cleanly without throwing`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dispatcher = StandardTestDispatcher(testScheduler)
    val repo = AssetLevelRepository(
      assetManager = context.assets,
      ioDispatcher = dispatcher,
    )

    val result = repo.loadLevel("z99_a99_nonexistent")
    assertTrue(result is LevelLoadResult.Failure)
    val error = (result as LevelLoadResult.Failure).error
    assertTrue("Expected AssetNotFound, got $error", error is LevelLoadError.AssetNotFound)
  }
}
