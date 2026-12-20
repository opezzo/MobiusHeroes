package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusLocationCatalog
import com.example.domain.world.MobiusRegionGroup
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.worldmap.PlanetProjection
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5BPlanetMobiusWorldMapTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun createAssetRepository(): AssetLevelRepository {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val assetSource = object : LevelAssetTextSource {
      override fun listEntries(directoryPath: String): List<String> =
        context.assets.list(directoryPath)?.sorted() ?: emptyList()

      override fun readText(assetPath: String): String =
        context.assets.open(assetPath).bufferedReader().use { it.readText() }
    }
    return AssetLevelRepository(assetTextSource = assetSource)
  }

  @Test
  fun `all 45 approved canonical location IDs exist with no duplicates`() {
    val expectedIds = setOf(
      // A. Frontier Coast (1)
      "frontier_coast",
      // B. Canyon Run (1)
      "canyon_run",
      // C. Classic Sonic (6)
      "green_hill_zone",
      "marble_zone",
      "spring_yard_zone",
      "labyrinth_zone",
      "star_light_zone",
      "scrap_brain_zone",
      // D. Sonic 2 (8)
      "emerald_hill_zone",
      "chemical_plant_zone",
      "aquatic_ruin_zone",
      "casino_night_zone",
      "hill_top_zone",
      "mystic_cave_zone",
      "oil_ocean_zone",
      "metropolis_zone",
      // E. Angel Island (12)
      "angel_island",
      "hydrocity_zone",
      "marble_garden_zone",
      "carnival_night_zone",
      "ice_cap_zone",
      "launch_base_zone",
      "mushroom_hill_zone",
      "flying_battery_zone",
      "sandopolis_zone",
      "lava_reef_zone",
      "hidden_palace_zone",
      "sky_sanctuary_zone",
      // F. Additional classic and 8-bit (17)
      "bridge_zone",
      "jungle_zone",
      "sky_base_zone",
      "underground_zone",
      "sky_high_zone",
      "aqua_lake_zone",
      "gimmick_mountain_zone",
      "scrambled_egg_zone",
      "crystal_egg_zone",
      "turquoise_hill_zone",
      "gigalopolis_zone",
      "sleeping_egg_zone",
      "mecha_green_hill_zone",
      "electric_egg_zone",
      "yellow_desert_zone",
      "blue_marine_zone",
      "red_volcano_zone",
    )

    val all = MobiusLocationCatalog.locations
    assertEquals(45, expectedIds.size)
    assertEquals(45, all.size)

    val actualIds = all.map { it.id }
    assertEquals("Duplicate location IDs found", actualIds.size, actualIds.toSet().size)
    assertEquals(expectedIds, actualIds.toSet())

    val normalizedNames = all.map { it.displayName.lowercase().trim() }
    assertEquals("Duplicate location names found", normalizedNames.size, normalizedNames.toSet().size)

    assertEquals(1, MobiusLocationCatalog.byRegion(MobiusRegionGroup.FRONTIER_COAST).size)
    assertEquals(1, MobiusLocationCatalog.byRegion(MobiusRegionGroup.CANYON_RUN).size)
    assertEquals(6, MobiusLocationCatalog.byRegion(MobiusRegionGroup.CLASSIC_SONIC).size)
    assertEquals(8, MobiusLocationCatalog.byRegion(MobiusRegionGroup.SONIC_2).size)
    assertEquals(12, MobiusLocationCatalog.byRegion(MobiusRegionGroup.ANGEL_ISLAND).size)
    assertEquals(17, MobiusLocationCatalog.byRegion(MobiusRegionGroup.CLASSIC_AND_8BIT).size)
  }

  @Test
  fun `Sonic Mania and off-world destinations are strictly excluded from catalog`() {
    val bannedTerms = listOf(
      "studiopolis",
      "press garden",
      "mirage saloon",
      "titanic monarch",
      "little planet",
      "death egg",
      "space colony ark",
      "egg carrier",
    )
    MobiusLocationCatalog.locations.forEach { loc ->
      val combined = "${loc.id} ${loc.displayName} ${loc.description.orEmpty()}".lowercase()
      bannedTerms.forEach { banned ->
        assertFalse(
          "Banned location term '$banned' found in ${loc.id}",
          combined.contains(banned),
        )
      }
    }
  }

  @Test
  fun `Frontier Coast is implemented, Canyon Run is planned, and all others are clean placeholders`() {
    val fc = MobiusLocationCatalog.findById("frontier_coast")!!
    assertEquals(LocationImplementationStatus.IMPLEMENTED, fc.implementationStatus)
    assertTrue(fc.hasPlayableContent)
    assertTrue(fc.isUnlockedByDefault)
    assertEquals("zone_1", fc.associatedZoneId)
    assertEquals("img_env_coast_parallax", fc.artworkResName)

    val cr = MobiusLocationCatalog.findById("canyon_run")!!
    assertEquals(LocationImplementationStatus.PLANNED, cr.implementationStatus)
    assertFalse(cr.hasPlayableContent)
    assertFalse(cr.isUnlockedByDefault)
    assertEquals("zone_2", cr.associatedZoneId)
    assertTrue(cr.availableActIds.isEmpty())
    assertTrue(cr.availableMissionIds.isEmpty())
    assertNull(cr.completionPercent)

    val others = MobiusLocationCatalog.locations.filter {
      it.id != "frontier_coast" && it.id != "canyon_run"
    }
    assertEquals(43, others.size)
    others.forEach { loc ->
      assertEquals("${loc.id} must be PLACEHOLDER", LocationImplementationStatus.PLACEHOLDER, loc.implementationStatus)
      assertFalse("${loc.id} must not be playable", loc.hasPlayableContent)
      assertFalse("${loc.id} must not be unlocked by default", loc.isUnlockedByDefault)
      assertNull("${loc.id} must not fabricate zoneId", loc.associatedZoneId)
      assertNull("${loc.id} must not fabricate artworkRef", loc.artworkResName)
      assertNull("${loc.id} must not fabricate completion", loc.completionPercent)
      assertTrue("${loc.id} must not fabricate acts", loc.availableActIds.isEmpty())
      assertTrue("${loc.id} must not fabricate missions", loc.availableMissionIds.isEmpty())
      assertTrue("${loc.id} must not fabricate challenges", loc.availableChallengeIds.isEmpty())
      assertTrue("${loc.id} must not fabricate secrets", loc.availableSecretIds.isEmpty())
    }
  }

  @Test
  fun `selecting placeholder or Canyon Run cannot launch gameplay while Frontier Coast enters Zone 1 acts`() = runTest {
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(createAssetRepository())

    // Try Canyon Run (planned)
    vm.selectWorldLocation("canyon_run")
    val crResolved = vm.uiState.value.selectedResolvedLocation!!
    assertEquals(LocationImplementationStatus.PLANNED, crResolved.displayStatus)
    assertFalse(crResolved.canEnterLocation)
    assertFalse(vm.enterWorldLocation("canyon_run"))
    assertNull(vm.uiState.value.selectedZoneId)
    assertNull(vm.uiState.value.activeGameplayLevelId)

    // Try placeholders
    listOf("green_hill_zone", "angel_island", "red_volcano_zone").forEach { id ->
      vm.selectWorldLocation(id)
      val resolved = vm.uiState.value.selectedResolvedLocation!!
      assertEquals(LocationImplementationStatus.PLACEHOLDER, resolved.displayStatus)
      assertFalse(resolved.canEnterLocation)
      assertFalse(vm.enterWorldLocation(id))
      assertNull(vm.uiState.value.selectedZoneId)
      assertNull(vm.uiState.value.activeGameplayLevelId)
    }

    // Frontier Coast remains enterable and launches its real playable acts
    vm.selectWorldLocation("frontier_coast")
    val fcResolved = vm.uiState.value.selectedResolvedLocation!!
    assertEquals(LocationImplementationStatus.IMPLEMENTED, fcResolved.displayStatus)
    assertTrue(fcResolved.canEnterLocation)
    assertEquals(3, fcResolved.playableActCount)
    assertTrue(vm.enterWorldLocation("frontier_coast"))
    assertEquals("zone_1", vm.uiState.value.selectedZoneId)

    vm.openGameplay("z1_a1_frontier_coast")
    assertEquals("z1_a1_frontier_coast", vm.uiState.value.activeGameplayLevelId)
  }

  @Test
  fun `campaign progression and completion state stay intact across catalog browsing and rotation`() = runTest {
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(createAssetRepository())
    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast")
    vm.recordActCompleted("z1_a2_frontier_coast", "zone_1", "z1_a3_frontier_coast")
    vm.recordActCompleted("z1_a3_frontier_coast", "zone_1", null)

    val beforeCompleted = vm.uiState.value.completedLevelIds
    val beforeUnlocked = vm.uiState.value.unlockedLevelIds
    val beforeZonePct = vm.uiState.value.zones.first { it.id == "zone_1" }.completionPercent
    assertEquals(100, beforeZonePct)

    // Rotate, filter, and inspect placeholder destinations
    vm.updatePlanetRotation(145f)
    vm.setRegionFilter(MobiusRegionGroup.ANGEL_ISLAND)
    vm.selectWorldLocation("ice_cap_zone")
    vm.enterWorldLocation("ice_cap_zone")
    vm.setRegionFilter(null)

    assertEquals(beforeCompleted, vm.uiState.value.completedLevelIds)
    assertEquals(beforeUnlocked, vm.uiState.value.unlockedLevelIds)
    assertEquals(100, vm.uiState.value.zones.first { it.id == "zone_1" }.completionPercent)
    assertTrue(vm.uiState.value.isZoneCompleted("zone_1"))
    assertEquals(
      LocationImplementationStatus.COMPLETED,
      vm.uiState.value.resolveLocation(MobiusLocationCatalog.findById("frontier_coast")!!).displayStatus,
    )
  }

  @Test
  fun `planet projection handles left and right rotation and reliable marker selection`() {
    val deltaSwipeRight = PlanetProjection.dragDeltaToLongitudeDelta(dragDeltaX = 120f, globeRadiusPx = 200f)
    val deltaSwipeLeft = PlanetProjection.dragDeltaToLongitudeDelta(dragDeltaX = -120f, globeRadiusPx = 200f)
    assertTrue("Swiping right should move camera longitude westward", deltaSwipeRight < 0f)
    assertTrue("Swiping left should move camera longitude eastward", deltaSwipeLeft > 0f)
    assertEquals(-deltaSwipeRight, deltaSwipeLeft, 0.001f)

    // Normalize wraparound
    assertEquals(-170f, PlanetProjection.normalizeLongitude(190f), 0.001f)
    assertEquals(170f, PlanetProjection.normalizeLongitude(-190f), 0.001f)

    val frontier = MobiusLocationCatalog.findById("frontier_coast")!!
    val angel = MobiusLocationCatalog.findById("angel_island")!!

    // When centered on Frontier Coast, Frontier is front-facing and Angel Island is hidden on far side
    val fcFront = PlanetProjection.project(frontier.anchor, -18f, 4f, 300f, 300f, 200f)
    val aiBack = PlanetProjection.project(angel.anchor, -18f, 4f, 300f, 300f, 200f)
    assertTrue(fcFront.isFrontFacing)
    assertFalse(aiBack.isFrontFacing)

    // After rotating to Angel Island longitude, visibility flips accurately
    val fcBack = PlanetProjection.project(frontier.anchor, -138f, 4f, 300f, 300f, 200f)
    val aiFront = PlanetProjection.project(angel.anchor, -138f, 4f, 300f, 300f, 200f)
    assertFalse(fcBack.isFrontFacing)
    assertTrue(aiFront.isFrontFacing)

    // Hit testing selects visible marker generously within hit radius and ignores back-facing ones
    val hit = PlanetProjection.findNearestMarker(
      tapX = aiFront.xPx + 18f,
      tapY = aiFront.yPx - 12f,
      projected = listOf("frontier_coast" to fcBack, "angel_island" to aiFront),
      hitRadiusPx = 42f,
    )
    assertEquals("angel_island", hit)
  }

  @Test
  fun `middle navigation tab opens rotatable Planet Mobius globe and enforces honest placeholder panel`() {
    val vm = MobiusViewModel()
    vm.enterGameFromTitle()

    composeRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeRule.waitForIdle()

    // Navigate to middle tab (Heroes / Planet Mobius)
    composeRule.onNodeWithTag("nav_tab_heroes").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("planet_mobius_globe").assertIsDisplayed()
    composeRule.onNodeWithTag("heroes_factions_button").assertIsDisplayed()
    composeRule.onNodeWithTag("location_info_panel").performScrollTo().assertIsDisplayed()
    composeRule.onNode(
      hasText("Frontier Coast") and hasAnyAncestor(hasTestTag("location_info_panel")),
    ).assertIsDisplayed()
    composeRule.onNodeWithTag("location_panel_enter_button").assertIsDisplayed()

    // Swipe globe left then right to confirm rotation state actually updates and settles
    val initialLon = vm.uiState.value.planetCenterLonDeg
    composeRule.onNodeWithTag("planet_mobius_globe").performScrollTo().performTouchInput {
      swipeLeft(startX = centerX + 120f, endX = centerX - 120f)
    }
    composeRule.mainClock.advanceTimeBy(800)
    composeRule.waitForIdle()
    val afterSwipeLeftLon = vm.uiState.value.planetCenterLonDeg
    assertTrue(
      "Expected swipeLeft to shift center longitude eastward from $initialLon, got $afterSwipeLeftLon",
      afterSwipeLeftLon != initialLon,
    )

    composeRule.onNodeWithTag("planet_mobius_globe").performTouchInput {
      swipeRight(startX = centerX - 120f, endX = centerX + 120f)
    }
    composeRule.mainClock.advanceTimeBy(800)
    composeRule.waitForIdle()
    val afterSwipeRightLon = vm.uiState.value.planetCenterLonDeg
    assertTrue(
      "Expected swipeRight to shift center longitude back westward from $afterSwipeLeftLon, got $afterSwipeRightLon",
      afterSwipeRightLon != afterSwipeLeftLon,
    )

    // Tap Canyon Run marker directly after rotation — must show planned notice and NO enter button
    composeRule.onNodeWithTag("planet_marker_canyon_run").performClick()
    composeRule.waitForIdle()
    assertEquals("canyon_run", vm.uiState.value.selectedLocationId)
    composeRule.onNodeWithTag("location_info_panel").performScrollTo()
    composeRule.onNode(
      hasText("Canyon Run") and hasAnyAncestor(hasTestTag("location_info_panel")),
    ).assertIsDisplayed()
    composeRule.onNodeWithTag("location_panel_unplayable_notice").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("location_panel_enter_button").assertDoesNotExist()

    // Tap Frontier Coast marker directly and enter Zone 1 Exploration Grid
    composeRule.onNodeWithTag("planet_mobius_globe").performScrollTo()
    composeRule.onNodeWithTag("planet_marker_frontier_coast").performClick()
    composeRule.waitForIdle()
    assertEquals("frontier_coast", vm.uiState.value.selectedLocationId)
    composeRule.onNodeWithTag("location_info_panel").performScrollTo()
    composeRule.onNode(
      hasText("Frontier Coast") and hasAnyAncestor(hasTestTag("location_info_panel")),
    ).assertIsDisplayed()
    composeRule.onNodeWithTag("location_panel_enter_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("zone_grid_back_button").assertIsDisplayed()
    assertEquals("zone_1", vm.uiState.value.selectedZoneId)
  }

  @Test
  fun `self-contained vector landmasses rotate with longitude and stay within globe radius`() {
    val cx = 300f
    val cy = 300f
    val r = 200f
    val central = com.example.ui.worldmap.PlanetMobiusSurface.primaryLandmasses
      .first { it.id == "central_frontier_continent" }
    val angel = com.example.ui.worldmap.PlanetMobiusSurface.primaryLandmasses
      .first { it.id == "angel_island_continent" }

    // At Frontier Coast center (-14°), Central continent is visible and Angel Island (-138°) is on far side
    val centralAtFrontier = com.example.ui.worldmap.PlanetMobiusSurface.projectPolygonVertices(
      vertices = central.vertices,
      centerLonDeg = MobiusLocationCatalog.DEFAULT_CENTER_LON_DEG,
      centerLatDeg = MobiusLocationCatalog.DEFAULT_CENTER_LAT_DEG,
      centerX = cx,
      centerY = cy,
      radiusPx = r,
    )
    val angelAtFrontier = com.example.ui.worldmap.PlanetMobiusSurface.projectPolygonVertices(
      vertices = angel.vertices,
      centerLonDeg = MobiusLocationCatalog.DEFAULT_CENTER_LON_DEG,
      centerLatDeg = MobiusLocationCatalog.DEFAULT_CENTER_LAT_DEG,
      centerX = cx,
      centerY = cy,
      radiusPx = r,
    )
    assertTrue("Central continent should project visibly at default longitude", centralAtFrontier.size >= 3)
    assertTrue("Angel Island should be back-facing at default longitude", angelAtFrontier.isEmpty())

    // Every projected vertex stays within the sphere radius (plus tiny floating-point tolerance)
    centralAtFrontier.forEach { pt ->
      val dist = kotlin.math.hypot(pt.x - cx, pt.y - cy)
      assertTrue("Projected vertex exceeded globe radius: $dist > $r", dist <= r + 1.5f)
    }

    // Rotating to Angel Island (-138°) brings Angel Island forward and hides Central continent
    val angelAtAngel = com.example.ui.worldmap.PlanetMobiusSurface.projectPolygonVertices(
      vertices = angel.vertices,
      centerLonDeg = -138f,
      centerLatDeg = MobiusLocationCatalog.DEFAULT_CENTER_LAT_DEG,
      centerX = cx,
      centerY = cy,
      radiusPx = r,
    )
    assertTrue("Angel Island should project visibly when rotated to -138°", angelAtAngel.size >= 3)

    // Small eastward rotation shifts Central continent vertices leftward on screen
    val centralShifted = com.example.ui.worldmap.PlanetMobiusSurface.projectPolygonVertices(
      vertices = central.vertices,
      centerLonDeg = MobiusLocationCatalog.DEFAULT_CENTER_LON_DEG + 15f,
      centerLatDeg = MobiusLocationCatalog.DEFAULT_CENTER_LAT_DEG,
      centerX = cx,
      centerY = cy,
      radiusPx = r,
    )
    val avgXBefore = centralAtFrontier.map { it.x }.average()
    val avgXAfter = centralShifted.map { it.x }.average()
    assertTrue(
      "Rotating camera eastward should shift visible continent leftward ($avgXBefore -> $avgXAfter)",
      avgXAfter < avgXBefore,
    )
  }
}
