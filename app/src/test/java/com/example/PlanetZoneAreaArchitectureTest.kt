package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelAssetTextSource
import com.example.data.level.LevelLoadResult
import com.example.data.persistence.InMemoryMobiusPersistence
import com.example.data.persistence.MobiusPersistenceCodec
import com.example.domain.level.LevelDefinition
import com.example.domain.model.PersistentMobiusState
import com.example.domain.simulation.PlayableRuntimeInitResult
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.world.AreaEntryRoute
import com.example.domain.world.AreaEntryRouter
import com.example.domain.world.AreaUnlockRequirement
import com.example.domain.world.GeographicAnchor
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusAreaDefinition
import com.example.domain.world.MobiusAreaEntryMode
import com.example.domain.world.MobiusAreaType
import com.example.domain.world.MobiusLocationCatalog
import com.example.domain.world.MobiusPlanetDefinition
import com.example.domain.world.MobiusRegionGroup
import com.example.domain.world.MobiusRoomDefinition
import com.example.domain.world.MobiusSubZoneDefinition
import com.example.domain.world.MobiusWorldRegistry
import com.example.domain.world.MobiusZoneDefinition
import com.example.domain.world.RoomNavigationResult
import com.example.domain.world.WorldHierarchyValidator
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.worldmap.ZoneSubZoneSelectorCard
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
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
class PlanetZoneAreaArchitectureTest {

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

  private suspend fun loadValidatedLevels(repo: AssetLevelRepository): List<LevelDefinition> =
    repo.listAvailableLevelIds().mapNotNull { id ->
      (repo.loadLevel(id) as? LevelLoadResult.Success)?.level
    }

  @Test
  fun `1 - Planet Mobius partitions all 45 canonical locations deterministically into 23 Primary Zones and 22 Sub-zones`() = runTest {
    val levels = loadValidatedLevels(createAssetRepository())
    val levelsById = levels.associateBy { it.id }
    val planet = MobiusWorldRegistry.buildPlanetMobius(levelsById = levelsById)
    val planetRepeat = MobiusWorldRegistry.buildPlanetMobius(levelsById = levelsById)

    assertEquals(MobiusWorldRegistry.PLANET_MOBIUS_ID, planet.id)
    assertEquals(23, planet.primaryZoneCount)
    assertEquals(22, planet.subZoneCount)
    assertEquals(45, planet.totalCatalogLocationCount)

    // Determinism check: repeated builds yield identical Zones and Sub-zone assignments
    assertEquals(planet.zones.map { it.id }, planetRepeat.zones.map { it.id })
    assertEquals(
      planet.allSubZones.map { it.id to it.parentZoneId },
      planetRepeat.allSubZones.map { it.id to it.parentZoneId },
    )

    // Parent references and catalog bijection (each of the 45 locations appears exactly once)
    assertTrue(
      "Every Primary Zone must reference parentPlanetId = planet_mobius",
      planet.zones.all { it.parentPlanetId == planet.id },
    )
    val primaryZoneIds = planet.zones.map { it.id }.toSet()
    assertTrue(
      "Every Sub-zone must reference a valid Primary Zone parentZoneId",
      planet.allSubZones.all { it.parentZoneId in primaryZoneIds },
    )
    val allCatalogIdsInHierarchy = planet.zones.map { it.locationCatalogId } +
      planet.allSubZones.map { it.locationCatalogId }
    assertEquals("No duplicate catalog entries permitted", 45, allCatalogIdsInHierarchy.size)
    assertEquals(
      MobiusLocationCatalog.locations.map { it.id }.toSet(),
      allCatalogIdsInHierarchy.toSet(),
    )

    // Varied distribution: some Primary Zones have 0 Sub-zones, some have 1, some have multiple
    val countsByZone = planet.zones.map { it.subZones.size }
    assertTrue("Expected Primary Zones with 0 Sub-zones", countsByZone.any { it == 0 })
    assertTrue("Expected Primary Zones with 1 Sub-zone", countsByZone.any { it == 1 })
    assertTrue("Expected Primary Zones with multiple Sub-zones", countsByZone.any { it >= 2 })

    val report = WorldHierarchyValidator.validateCanonicalPlanetMobius(planet)
    assertTrue(
      "Canonical Planet Mobius 23+22 hierarchy must validate cleanly: ${report.issues}",
      report.isValid,
    )
  }

  @Test
  fun `2 - Frontier Coast remains Primary Zone 1 with 3 ACT Areas and zero fabricated Areas elsewhere`() = runTest {
    val repo = createAssetRepository()
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(repo)

    val planet = vm.uiState.value.planetDefinition
    val frontierZone = planet.zoneById("zone_1")
    assertNotNull(frontierZone)
    assertEquals("frontier_coast", frontierZone!!.locationCatalogId)
    assertEquals(3, frontierZone.areas.size)
    assertTrue(frontierZone.areas.all { it.parentZoneId == "zone_1" })
    assertTrue(frontierZone.areas.all { it.parentSubZoneId == null })
    assertTrue(frontierZone.areas.all { it.areaType == MobiusAreaType.ACT })
    assertTrue(frontierZone.areas.all { it.entryMode == MobiusAreaEntryMode.SIDE_SCROLL_STAGE })
    assertEquals(listOf(1, 2, 3), frontierZone.areas.map { it.actNumber })
    assertEquals(
      listOf("z1_a1_frontier_coast", "z1_a2_frontier_coast", "z1_a3_frontier_coast"),
      frontierZone.areas.map { it.playableLevelId },
    )
    assertEquals(1, frontierZone.subZones.size)
    assertEquals("subzone_blue_marine_zone", frontierZone.subZones.first().id)
    assertTrue("Frontier Coast Sub-zone must not fabricate Areas", frontierZone.subZones.first().areas.isEmpty())

    // Unimplemented Primary Zones and all 22 Sub-zones must not fabricate Areas
    val canyonZone = planet.zoneById("zone_2")!!
    assertEquals(LocationImplementationStatus.PLANNED, canyonZone.implementationStatus)
    assertTrue("Canyon Run must have zero fabricated Areas", canyonZone.areas.isEmpty())
    assertEquals(2, canyonZone.subZones.size)

    val placeholderPrimaryZones = planet.zones.filter { it.id != "zone_1" && it.id != "zone_2" }
    assertEquals(21, placeholderPrimaryZones.size)
    assertTrue(
      "Placeholder Primary Zones must have zero fabricated Areas",
      placeholderPrimaryZones.all { it.areas.isEmpty() },
    )
    assertEquals(22, planet.allSubZones.size)
    assertTrue(
      "Unimplemented Sub-zones must have zero fabricated Areas",
      planet.allSubZones.all { it.areas.isEmpty() },
    )
  }

  @Test
  fun `3 - Area-to-Room validation enforces parent Area IDs and valid intra-Area connections`() {
    val brokenParentRoom = MobiusRoomDefinition(
      id = "room_wrong_parent",
      parentAreaId = "some_other_area",
      displayName = "Broken Room",
      isEntryRoom = true,
    )
    val danglingLinkRoom = MobiusRoomDefinition(
      id = "room_dangling",
      parentAreaId = "area_ruins_test",
      displayName = "Hall",
      connectedRoomIds = listOf("nonexistent_room"),
      isEntryRoom = true,
    )
    val testPlanet = MobiusPlanetDefinition(
      id = "planet_mobius",
      displayName = "Planet Mobius",
      description = "Test",
      defaultCenterLonDeg = 0f,
      defaultCenterLatDeg = 0f,
      zones = listOf(
        MobiusZoneDefinition(
          id = "zone_test",
          parentPlanetId = "planet_mobius",
          locationCatalogId = "test_loc",
          displayName = "Test Zone",
          regionGroup = MobiusRegionGroup.CLASSIC_SONIC,
          anchor = GeographicAnchor(0f, 0f),
          implementationStatus = LocationImplementationStatus.PLANNED,
          areas = listOf(
            MobiusAreaDefinition(
              id = "area_ruins_test",
              parentZoneId = "zone_test",
              displayName = "Ancient Ruins",
              areaType = MobiusAreaType.RUINS,
              entryMode = MobiusAreaEntryMode.ROOM_BASED_EXPLORATION,
              implementationStatus = LocationImplementationStatus.PLANNED,
              rooms = listOf(brokenParentRoom, danglingLinkRoom),
            ),
          ),
        ),
      ),
    )

    val report = WorldHierarchyValidator.validatePlanet(testPlanet)
    assertFalse(report.isValid)
    val codes = report.issues.map { it.code }.toSet()
    assertTrue("Expected MISMATCHED_ROOM_PARENT_AREA in $codes", "MISMATCHED_ROOM_PARENT_AREA" in codes)
    assertTrue("Expected UNRESOLVED_ROOM_CONNECTION in $codes", "UNRESOLVED_ROOM_CONNECTION" in codes)
    assertTrue("Expected MULTIPLE_ENTRY_ROOMS in $codes", "MULTIPLE_ENTRY_ROOMS" in codes)
  }

  @Test
  fun `4 - Independent per-Zone Act numbering allows Zone 1 Acts 1-4 and Zone 2 Acts 1-8 while rejecting same-Zone duplicates`() {
    fun actArea(zoneId: String, actNum: Int, idSuffix: String = ""): MobiusAreaDefinition = MobiusAreaDefinition(
      id = "area_${zoneId}_act_${actNum}$idSuffix",
      parentZoneId = zoneId,
      displayName = "$zoneId — Act $actNum",
      areaType = MobiusAreaType.ACT,
      entryMode = MobiusAreaEntryMode.SIDE_SCROLL_STAGE,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      displayOrder = actNum,
      actNumber = actNum,
      playableLevelId = "${zoneId}_a${actNum}$idSuffix",
    )

    val zone1 = MobiusZoneDefinition(
      id = "zone_1",
      parentPlanetId = "planet_mobius",
      locationCatalogId = "frontier_coast",
      displayName = "Zone 1",
      regionGroup = MobiusRegionGroup.FRONTIER_COAST,
      anchor = GeographicAnchor(6f, -18f),
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      areas = (1..4).map { actArea("zone_1", it) },
    )
    val zone2 = MobiusZoneDefinition(
      id = "zone_2",
      parentPlanetId = "planet_mobius",
      locationCatalogId = "canyon_run",
      displayName = "Zone 2",
      regionGroup = MobiusRegionGroup.CANYON_RUN,
      anchor = GeographicAnchor(-8f, 24f),
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      areas = (1..8).map { actArea("zone_2", it) },
    )

    val validPlanet = MobiusPlanetDefinition(
      id = "planet_mobius",
      displayName = "Planet Mobius",
      description = "Multi-zone test",
      defaultCenterLonDeg = 0f,
      defaultCenterLatDeg = 0f,
      zones = listOf(zone1, zone2),
    )
    val validReport = WorldHierarchyValidator.validatePlanet(validPlanet)
    assertTrue("Independent per-zone Acts 1..4 and 1..8 must be valid: ${validReport.issues}", validReport.isValid)

    // Duplicate Act number inside the SAME zone must fail validation
    val duplicateActZone = zone1.copy(
      areas = zone1.areas + actArea("zone_1", 2, idSuffix = "_dup"),
    )
    val invalidReport = WorldHierarchyValidator.validatePlanet(validPlanet.copy(zones = listOf(duplicateActZone, zone2)))
    assertFalse(invalidReport.isValid)
    assertTrue(
      invalidReport.issues.any { it.code == "DUPLICATE_ACT_NUMBER_IN_ZONE" },
    )
  }

  @Test
  fun `5 - Heterogeneous Area types coexist cleanly within a single Zone`() {
    val allTypesAreas = MobiusAreaType.entries.mapIndexed { idx, type ->
      val isAct = type == MobiusAreaType.ACT
      val entryMode = when (type) {
        MobiusAreaType.ACT -> MobiusAreaEntryMode.SIDE_SCROLL_STAGE
        MobiusAreaType.CITY,
        MobiusAreaType.TOWN,
        MobiusAreaType.VILLAGE,
        MobiusAreaType.RUINS,
        -> MobiusAreaEntryMode.ROOM_BASED_EXPLORATION
        MobiusAreaType.PUZZLE -> MobiusAreaEntryMode.PUZZLE_INSTANCE
        MobiusAreaType.ALTAR,
        MobiusAreaType.SPECIAL_LOCATION,
        MobiusAreaType.STORY_LOCATION,
        -> MobiusAreaEntryMode.INTERACTION_ENVIRONMENT
        MobiusAreaType.CHALLENGE -> MobiusAreaEntryMode.CHALLENGE_INSTANCE
      }
      MobiusAreaDefinition(
        id = "area_mixed_${type.name.lowercase()}",
        parentZoneId = "zone_mixed",
        displayName = "Mixed ${type.displayLabel}",
        areaType = type,
        entryMode = entryMode,
        implementationStatus = LocationImplementationStatus.PLANNED,
        displayOrder = idx + 1,
        actNumber = if (isAct) 1 else null,
      )
    }

    val mixedPlanet = MobiusPlanetDefinition(
      id = "planet_mobius",
      displayName = "Planet Mobius",
      description = "Heterogeneous Zone test",
      defaultCenterLonDeg = 0f,
      defaultCenterLatDeg = 0f,
      zones = listOf(
        MobiusZoneDefinition(
          id = "zone_mixed",
          parentPlanetId = "planet_mobius",
          locationCatalogId = "mixed_zone_loc",
          displayName = "Mixed Region",
          regionGroup = MobiusRegionGroup.ANGEL_ISLAND,
          anchor = GeographicAnchor(26f, -138f),
          implementationStatus = LocationImplementationStatus.PLANNED,
          areas = allTypesAreas,
        ),
      ),
    )

    val report = WorldHierarchyValidator.validatePlanet(mixedPlanet)
    assertTrue("All 10 Area types should coexist cleanly in one Zone: ${report.issues}", report.isValid)
    assertEquals(10, mixedPlanet.areasForZone("zone_mixed").size)
    assertEquals(MobiusAreaType.entries.toSet(), mixedPlanet.areasForZone("zone_mixed").map { it.areaType }.toSet())
  }

  @Test
  fun `6 - Multi-room City Area retains one parent Area identity and navigates internal Rooms cleanly`() {
    val cityAreaId = "area_station_city"
    val rooms = listOf(
      MobiusRoomDefinition(
        id = "room_central_plaza",
        parentAreaId = cityAreaId,
        displayName = "Central Plaza",
        displayOrder = 1,
        connectedRoomIds = listOf("room_marketplace", "room_residential_district"),
        isEntryRoom = true,
        roomKind = "plaza",
      ),
      MobiusRoomDefinition(
        id = "room_marketplace",
        parentAreaId = cityAreaId,
        displayName = "Marketplace",
        displayOrder = 2,
        connectedRoomIds = listOf("room_central_plaza", "room_gear_shop"),
        roomKind = "marketplace",
      ),
      MobiusRoomDefinition(
        id = "room_residential_district",
        parentAreaId = cityAreaId,
        displayName = "Residential District",
        displayOrder = 3,
        connectedRoomIds = listOf("room_central_plaza", "room_civic_hall"),
        roomKind = "residential",
      ),
      MobiusRoomDefinition(
        id = "room_gear_shop",
        parentAreaId = cityAreaId,
        displayName = "Gear Shop Interior",
        displayOrder = 4,
        connectedRoomIds = listOf("room_marketplace"),
        roomKind = "shop",
      ),
      MobiusRoomDefinition(
        id = "room_civic_hall",
        parentAreaId = cityAreaId,
        displayName = "Civic Hall Interior",
        displayOrder = 5,
        connectedRoomIds = listOf("room_residential_district"),
        roomKind = "interior",
      ),
    )

    val cityArea = MobiusAreaDefinition(
      id = cityAreaId,
      parentZoneId = "zone_city_demo",
      displayName = "Harbor City",
      areaType = MobiusAreaType.CITY,
      entryMode = MobiusAreaEntryMode.ROOM_BASED_EXPLORATION,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      rooms = rooms,
    )
    val zone = MobiusZoneDefinition(
      id = "zone_city_demo",
      parentPlanetId = "planet_mobius",
      locationCatalogId = "harbor_zone",
      displayName = "Harbor Zone",
      regionGroup = MobiusRegionGroup.CLASSIC_SONIC,
      anchor = GeographicAnchor(12f, -45f),
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      areas = listOf(cityArea),
    )
    val planet = MobiusPlanetDefinition(
      id = "planet_mobius",
      displayName = "Planet Mobius",
      description = "City room test",
      defaultCenterLonDeg = 0f,
      defaultCenterLatDeg = 0f,
      zones = listOf(zone),
    )

    // 5 rooms exist inside ONE single Area entry on the Zone map
    assertTrue(WorldHierarchyValidator.validatePlanet(planet).isValid)
    assertEquals(1, planet.areasForZone("zone_city_demo").size)
    assertEquals(5, cityArea.rooms.size)
    assertTrue(cityArea.isMultiRoom)

    // Entering the City Area routes to ROOM_BASED_EXPLORATION starting at Central Plaza
    val resolvedCity = MobiusWorldRegistry.resolveArea(
      area = cityArea,
      completedLevelIds = emptySet(),
      unlockedLevelIds = emptySet(),
      completedAreaIds = emptySet(),
      completedZoneIds = emptySet(),
    )
    val entryRoute = AreaEntryRouter.resolveEntry(resolvedCity)
    assertTrue(entryRoute is AreaEntryRoute.EnterRoomExploration)
    val roomEntry = entryRoute as AreaEntryRoute.EnterRoomExploration
    assertEquals(cityAreaId, roomEntry.areaId)
    assertEquals("room_central_plaza", roomEntry.entryRoomId)
    assertEquals(5, roomEntry.rooms.size)

    // Navigating Plaza -> Marketplace -> Gear Shop stays inside the same parent Area ID
    val step1 = AreaEntryRouter.navigateBetweenRooms(cityArea, "room_central_plaza", "room_marketplace")
    assertTrue(step1 is RoomNavigationResult.Moved)
    assertEquals(cityAreaId, step1.areaId)
    assertEquals("room_marketplace", (step1 as RoomNavigationResult.Moved).toRoom.id)

    val step2 = AreaEntryRouter.navigateBetweenRooms(cityArea, "room_marketplace", "room_gear_shop")
    assertTrue(step2 is RoomNavigationResult.Moved)
    assertEquals(cityAreaId, step2.areaId)

    // Jumping directly from Plaza to unconnected Gear Shop is rejected cleanly
    val invalidJump = AreaEntryRouter.navigateBetweenRooms(cityArea, "room_central_plaza", "room_gear_shop")
    assertTrue(invalidJump is RoomNavigationResult.Rejected)
  }

  @Test
  fun `7 - ACT Areas route through AreaEntryRouter to existing Frontier Coast level IDs`() = runTest {
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(createAssetRepository())
    assertTrue(vm.enterWorldLocation("frontier_coast"))

    val areas = vm.uiState.value.resolvedAreasForZone("zone_1")
    assertEquals(3, areas.size)

    // Act 1 Area is unlocked and launches z1_a1_frontier_coast
    val route1 = vm.enterArea(areas[0].id)
    assertTrue(route1 is AreaEntryRoute.LaunchPlayableStage)
    assertEquals("z1_a1_frontier_coast", (route1 as AreaEntryRoute.LaunchPlayableStage).levelId)
    assertEquals("z1_a1_frontier_coast", vm.uiState.value.activeGameplayLevelId)
    vm.closeGameplay()

    // Act 2 is locked before Act 1 completes
    val lockedRoute2 = vm.enterArea(areas[1].id)
    assertTrue(lockedRoute2 is AreaEntryRoute.Unavailable)
    assertEquals(LocationImplementationStatus.LOCKED, (lockedRoute2 as AreaEntryRoute.Unavailable).status)
    assertNull(vm.uiState.value.activeGameplayLevelId)

    // Completing Act 1 unlocks Act 2 Area, which then routes cleanly to z1_a2_frontier_coast
    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast")
    val route2 = vm.enterArea(areas[1].id)
    assertTrue(route2 is AreaEntryRoute.LaunchPlayableStage)
    assertEquals("z1_a2_frontier_coast", (route2 as AreaEntryRoute.LaunchPlayableStage).levelId)
    assertEquals("z1_a2_frontier_coast", vm.uiState.value.activeGameplayLevelId)
  }

  @Test
  fun `8 - Planned, Placeholder, and Locked Areas return Unavailable and never launch gameplay`() {
    val plannedPuzzle = MobiusAreaDefinition(
      id = "area_future_puzzle",
      parentZoneId = "zone_2",
      displayName = "Canyon Glyph Chamber",
      areaType = MobiusAreaType.PUZZLE,
      entryMode = MobiusAreaEntryMode.PUZZLE_INSTANCE,
      implementationStatus = LocationImplementationStatus.PLANNED,
    )
    val placeholderAltar = MobiusAreaDefinition(
      id = "area_future_altar",
      parentZoneId = "zone_angel_island",
      displayName = "Emerald Altar",
      areaType = MobiusAreaType.ALTAR,
      entryMode = MobiusAreaEntryMode.INTERACTION_ENVIRONMENT,
      implementationStatus = LocationImplementationStatus.PLACEHOLDER,
    )
    val lockedChallenge = MobiusAreaDefinition(
      id = "area_locked_challenge",
      parentZoneId = "zone_1",
      displayName = "Time Attack Trial",
      areaType = MobiusAreaType.CHALLENGE,
      entryMode = MobiusAreaEntryMode.CHALLENGE_INSTANCE,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      unlockRequirement = AreaUnlockRequirement.RequiresZoneCompleted("zone_1"),
      runtimeHandlerId = "challenge_time_trial",
    )

    listOf(plannedPuzzle, placeholderAltar, lockedChallenge).forEach { def ->
      val resolved = MobiusWorldRegistry.resolveArea(
        area = def,
        completedLevelIds = emptySet(),
        unlockedLevelIds = emptySet(),
        completedAreaIds = emptySet(),
        completedZoneIds = emptySet(),
      )
      assertFalse("${def.id} must not be enterable", resolved.canEnterArea)
      val route = AreaEntryRouter.resolveEntry(resolved)
      assertTrue("${def.id} must route to Unavailable, got $route", route is AreaEntryRoute.Unavailable)
    }
  }

  @Test
  fun `9 - Area completion and Zone progression stay synchronized without duplicating campaign records`() = runTest {
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(createAssetRepository())

    vm.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast")
    val afterAct1Areas = vm.uiState.value.resolvedAreasForZone("zone_1")
    assertTrue(afterAct1Areas[0].isCompleted)
    assertTrue(afterAct1Areas[1].isUnlocked)
    assertFalse(afterAct1Areas[1].isCompleted)
    assertFalse(afterAct1Areas[2].isUnlocked)
    assertTrue(
      "ACT completion must derive from completedLevelIds without duplicating into completedAreaIds",
      vm.uiState.value.completedAreaIds.isEmpty(),
    )

    vm.recordActCompleted("z1_a2_frontier_coast", "zone_1", "z1_a3_frontier_coast")
    vm.recordActCompleted("z1_a3_frontier_coast", "zone_1", null)

    val resolvedZone = vm.uiState.value.zoneDefinitionById("zone_1")!!.let(vm.uiState.value::resolveZone)
    assertTrue(resolvedZone.isCompleted)
    assertEquals(100, resolvedZone.completionPercent)
    assertEquals(LocationImplementationStatus.COMPLETED, resolvedZone.displayStatus)
    assertTrue(resolvedZone.areas.all { it.isCompleted })
  }

  @Test
  fun `10 - Compose UI flow traverses Planet Mobius to Frontier Coast Zone Areas and launches gameplay`() {
    val vm = MobiusViewModel()
    kotlinx.coroutines.runBlocking { vm.loadCampaignCatalog(createAssetRepository()) }
    vm.enterGameFromTitle()

    composeRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeRule.waitForIdle()

    // Planet Mobius globe tab
    composeRule.onNodeWithTag("nav_tab_heroes").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("planet_mobius_globe").assertIsDisplayed()

    // Enter Frontier Coast Zone from LocationInfoPanel
    composeRule.onNodeWithTag("location_panel_enter_button").performScrollTo().performClick()
    composeRule.waitForIdle()

    // Zone Areas section renders all 3 Frontier Coast ACT Areas
    composeRule.onNodeWithTag("zone_areas_section").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_playable_acts_card").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_area_card_area_zone_1_act_1").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("zone_area_card_area_zone_1_act_2").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("zone_area_card_area_zone_1_act_3").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("zone_act_play_z1_a1_frontier_coast").performScrollTo().assertIsEnabled()
    composeRule.onNodeWithTag("zone_act_play_z1_a2_frontier_coast").performScrollTo().assertIsNotEnabled()

    // Select Act 1 Area and enter via selected-Area CTA -> launches Gameplay
    composeRule.onNodeWithTag("zone_area_card_area_zone_1_act_1").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("zone_selected_area_enter_button").performScrollTo().performClick()
    composeRule.waitForIdle()

    assertEquals("z1_a1_frontier_coast", vm.uiState.value.activeGameplayLevelId)
  }

  @Test
  fun `11 - Frontier Coast Acts 1 to 3 remain playable through AssetLevelRepository and PlayableStageRuntime`() = runTest {
    val repo = createAssetRepository()
    val expectedIds = listOf("z1_a1_frontier_coast", "z1_a2_frontier_coast", "z1_a3_frontier_coast")

    expectedIds.forEachIndexed { idx, levelId ->
      val result = repo.loadLevel(levelId)
      assertTrue("Expected $levelId to load cleanly: $result", result is LevelLoadResult.Success)
      val level = (result as LevelLoadResult.Success).level
      assertEquals("zone_1", level.zoneId)
      assertEquals(idx + 1, level.actNumber)

      val initResult = PlayableStageRuntime.initializeFromLevel(
        level = level,
        viewport = ViewportDimensions(1280f, 720f),
      )
      assertTrue("Expected $levelId runtime to initialize cleanly: $initResult", initResult is PlayableRuntimeInitResult.Ready)
      val started = (initResult as PlayableRuntimeInitResult.Ready).runtime.start().runtime
      val stepped = started.advance(0.1).runtime
      assertEquals(levelId, stepped.levelRuntime.levelId)
      assertTrue("Stage should advance forward when running", stepped.progressionX > 0f)
    }
  }

  @Test
  fun `12 - Persistence migrates legacy v3 saves cleanly and round-trips Area and Sub-zone state without resetting progress`() = runTest {
    val persistence = InMemoryMobiusPersistence()
    val vm1 = MobiusViewModel(persistence = persistence)
    vm1.loadCampaignCatalog(createAssetRepository())
    vm1.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast", collectedRings = 25)

    val savedState = persistence.loadState()
    assertNotNull(savedState)

    // Verify backward compatibility with legacy v3 JSON that omits `completedAreaIds`, `unlockedSubZoneIds`, and `completedSubZoneIds`
    val encoded = MobiusPersistenceCodec.encode(savedState!!)
    val legacyJson = JSONObject(encoded).apply {
      remove("completedAreaIds")
      remove("unlockedSubZoneIds")
      remove("completedSubZoneIds")
    }.toString()
    val decodedLegacy = MobiusPersistenceCodec.decodeOrNull(legacyJson)
    assertNotNull(decodedLegacy)
    assertEquals(setOf("z1_a1_frontier_coast"), decodedLegacy!!.completedLevelIds)
    assertTrue("z1_a2_frontier_coast" in decodedLegacy.unlockedLevelIds)
    assertTrue(decodedLegacy.completedAreaIds.isEmpty())
    assertTrue(decodedLegacy.unlockedSubZoneIds.isEmpty())
    assertTrue(decodedLegacy.completedSubZoneIds.isEmpty())

    // Verify full round-trip including non-Act Area completion and Sub-zone unlock/completion via ViewModel
    val subZonePersistence = InMemoryMobiusPersistence(decodedLegacy)
    val vmSubZone = MobiusViewModel(persistence = subZonePersistence)
    vmSubZone.loadCampaignCatalog(createAssetRepository())
    vmSubZone.unlockSubZone("subzone_blue_marine_zone")
    vmSubZone.recordSubZoneCompleted("subzone_blue_marine_zone")

    val persistedAfterSubZone = subZonePersistence.loadState()!!
    val withCustomAreaAndSubZone = persistedAfterSubZone.copy(
      completedAreaIds = setOf("area_future_town_01"),
    )
    val reDecoded = MobiusPersistenceCodec.decodeOrNull(MobiusPersistenceCodec.encode(withCustomAreaAndSubZone))!!
    assertEquals(setOf("area_future_town_01"), reDecoded.completedAreaIds)
    assertEquals(setOf("subzone_blue_marine_zone"), reDecoded.unlockedSubZoneIds)
    assertEquals(setOf("subzone_blue_marine_zone"), reDecoded.completedSubZoneIds)
    assertEquals(PersistentMobiusState.CURRENT_SCHEMA_VERSION, reDecoded.version)

    // Restarting ViewModel with persisted state retains all progression without resetting
    val vm2 = MobiusViewModel(persistence = InMemoryMobiusPersistence(reDecoded))
    vm2.loadCampaignCatalog(createAssetRepository())
    val restoredAreas = vm2.uiState.value.resolvedAreasForZone("zone_1")
    assertTrue(restoredAreas[0].isCompleted)
    assertTrue(restoredAreas[1].isUnlocked)
    assertFalse(restoredAreas[2].isUnlocked)
    assertEquals(setOf("area_future_town_01"), vm2.uiState.value.completedAreaIds)
    assertTrue("subzone_blue_marine_zone" in vm2.uiState.value.unlockedSubZoneIds)
    assertTrue("subzone_blue_marine_zone" in vm2.uiState.value.completedSubZoneIds)
    assertTrue(vm2.uiState.value.wallet.goldRings >= 25)
  }

  @Test
  fun `13 - Validator enforces 23+22 counts, valid Sub-zone parents, no ID collisions, and Area-to-geography integrity`() {
    val wrongParentSubZone = MobiusSubZoneDefinition(
      id = "subzone_bad_parent",
      parentZoneId = "zone_nonexistent",
      locationCatalogId = "bad_parent_loc",
      displayName = "Orphan Sub-zone",
      regionGroup = MobiusRegionGroup.CLASSIC_SONIC,
      anchor = GeographicAnchor(1f, 1f),
      implementationStatus = LocationImplementationStatus.PLACEHOLDER,
      areas = listOf(
        MobiusAreaDefinition(
          id = "area_wrong_subzone_ref",
          parentZoneId = "zone_other",
          parentSubZoneId = "subzone_unrelated",
          displayName = "Miswired Area",
          areaType = MobiusAreaType.RUINS,
          entryMode = MobiusAreaEntryMode.ROOM_BASED_EXPLORATION,
          implementationStatus = LocationImplementationStatus.PLANNED,
        ),
      ),
    )
    val collidingSubZone = MobiusSubZoneDefinition(
      id = "zone_alpha", // Collides with Primary Zone ID
      parentZoneId = "zone_alpha",
      locationCatalogId = "colliding_loc",
      displayName = "Colliding Sub-zone",
      regionGroup = MobiusRegionGroup.CLASSIC_SONIC,
      anchor = GeographicAnchor(2f, 2f),
      implementationStatus = LocationImplementationStatus.PLACEHOLDER,
    )
    val directAreaWithSubZoneRef = MobiusAreaDefinition(
      id = "area_unexpected_subzone",
      parentZoneId = "zone_alpha",
      parentSubZoneId = "subzone_bad_parent",
      displayName = "Confused Direct Area",
      areaType = MobiusAreaType.TOWN,
      entryMode = MobiusAreaEntryMode.ROOM_BASED_EXPLORATION,
      implementationStatus = LocationImplementationStatus.PLANNED,
    )
    val brokenPlanet = MobiusPlanetDefinition(
      id = "planet_mobius",
      displayName = "Planet Mobius",
      description = "Broken validation test",
      defaultCenterLonDeg = 0f,
      defaultCenterLatDeg = 0f,
      zones = listOf(
        MobiusZoneDefinition(
          id = "zone_alpha",
          parentPlanetId = "planet_mobius",
          locationCatalogId = "alpha_loc",
          displayName = "Alpha Zone",
          regionGroup = MobiusRegionGroup.CLASSIC_SONIC,
          anchor = GeographicAnchor(0f, 0f),
          implementationStatus = LocationImplementationStatus.PLANNED,
          areas = listOf(directAreaWithSubZoneRef),
          subZones = listOf(wrongParentSubZone, collidingSubZone),
        ),
      ),
    )

    val canonicalReport = WorldHierarchyValidator.validateCanonicalPlanetMobius(brokenPlanet)
    assertFalse(canonicalReport.isValid)
    val codes = canonicalReport.issues.map { it.code }.toSet()
    assertTrue("Expected INVALID_PRIMARY_ZONE_COUNT in $codes", "INVALID_PRIMARY_ZONE_COUNT" in codes)
    assertTrue("Expected INVALID_SUB_ZONE_COUNT in $codes", "INVALID_SUB_ZONE_COUNT" in codes)
    assertTrue("Expected CATALOG_LOCATION_MISMATCH in $codes", "CATALOG_LOCATION_MISMATCH" in codes)
    assertTrue("Expected MISMATCHED_SUB_ZONE_PARENT_ZONE in $codes", "MISMATCHED_SUB_ZONE_PARENT_ZONE" in codes)
    assertTrue("Expected SUB_ZONE_ZONE_ID_COLLISION in $codes", "SUB_ZONE_ZONE_ID_COLLISION" in codes)
    assertTrue("Expected UNEXPECTED_AREA_PARENT_SUB_ZONE in $codes", "UNEXPECTED_AREA_PARENT_SUB_ZONE" in codes)
    assertTrue("Expected MISMATCHED_AREA_PARENT_SUB_ZONE in $codes", "MISMATCHED_AREA_PARENT_SUB_ZONE" in codes)
    assertTrue("Expected MISMATCHED_AREA_PARENT_ZONE in $codes", "MISMATCHED_AREA_PARENT_ZONE" in codes)
  }

  @Test
  fun `14 - Sub-zone Areas route with subZoneId, respect RequiresSubZoneCompleted, and keep per-Zone Act numbering`() {
    val subZoneActArea = MobiusAreaDefinition(
      id = "area_subzone_marine_act_4",
      parentZoneId = "zone_1",
      parentSubZoneId = "subzone_blue_marine_zone",
      displayName = "Blue Marine — Act 4",
      areaType = MobiusAreaType.ACT,
      entryMode = MobiusAreaEntryMode.SIDE_SCROLL_STAGE,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      displayOrder = 1,
      actNumber = 4,
      playableLevelId = "z1_a4_blue_marine",
    )
    val subZoneLockedRuins = MobiusAreaDefinition(
      id = "area_subzone_marine_ruins",
      parentZoneId = "zone_1",
      parentSubZoneId = "subzone_blue_marine_zone",
      displayName = "Sunken Harbor Ruins",
      areaType = MobiusAreaType.RUINS,
      entryMode = MobiusAreaEntryMode.ROOM_BASED_EXPLORATION,
      implementationStatus = LocationImplementationStatus.IMPLEMENTED,
      displayOrder = 2,
      unlockRequirement = AreaUnlockRequirement.RequiresSubZoneCompleted("subzone_blue_marine_zone"),
      rooms = listOf(
        MobiusRoomDefinition(
          id = "room_sunken_gate",
          parentAreaId = "area_subzone_marine_ruins",
          displayName = "Sunken Gate",
          isEntryRoom = true,
        ),
      ),
    )

    val planetWithSubZoneAreas = MobiusWorldRegistry.buildPlanetMobius(
      additionalSubZoneAreas = mapOf(
        "subzone_blue_marine_zone" to listOf(subZoneActArea, subZoneLockedRuins),
      ),
    )
    assertTrue(
      "Planet Mobius with valid Sub-zone Areas must validate cleanly",
      WorldHierarchyValidator.validateCanonicalPlanetMobius(planetWithSubZoneAreas).isValid,
    )

    // Duplicate Act number across Primary Zone + its Sub-zone is rejected
    val conflictingAct = subZoneActArea.copy(
      id = "area_subzone_marine_act_1_conflict",
      actNumber = 1,
      playableLevelId = "z1_a1_conflict",
    )
    val levels = kotlinx.coroutines.runBlocking { loadValidatedLevels(createAssetRepository()) }
    val conflictPlanet = MobiusWorldRegistry.buildPlanetMobius(
      levelsById = levels.associateBy { it.id },
      additionalSubZoneAreas = mapOf("subzone_blue_marine_zone" to listOf(conflictingAct)),
    )
    val conflictReport = WorldHierarchyValidator.validateCanonicalPlanetMobius(conflictPlanet)
    assertFalse(conflictReport.isValid)
    assertTrue(conflictReport.issues.any { it.code == "DUPLICATE_ACT_NUMBER_IN_ZONE" })

    // Routing a Sub-zone ACT Area propagates subZoneId cleanly
    val resolvedAct = MobiusWorldRegistry.resolveArea(
      area = subZoneActArea,
      completedLevelIds = emptySet(),
      unlockedLevelIds = setOf("z1_a4_blue_marine"),
      completedAreaIds = emptySet(),
      completedZoneIds = emptySet(),
      completedSubZoneIds = emptySet(),
    )
    val actRoute = AreaEntryRouter.resolveEntry(resolvedAct)
    assertTrue(actRoute is AreaEntryRoute.LaunchPlayableStage)
    assertEquals("subzone_blue_marine_zone", actRoute.subZoneId)
    assertEquals("z1_a4_blue_marine", (actRoute as AreaEntryRoute.LaunchPlayableStage).levelId)

    // RequiresSubZoneCompleted gates entry until the Sub-zone is completed
    val lockedRuins = MobiusWorldRegistry.resolveArea(
      area = subZoneLockedRuins,
      completedLevelIds = emptySet(),
      unlockedLevelIds = emptySet(),
      completedAreaIds = emptySet(),
      completedZoneIds = emptySet(),
      completedSubZoneIds = emptySet(),
    )
    assertFalse(lockedRuins.canEnterArea)
    assertTrue(AreaEntryRouter.resolveEntry(lockedRuins) is AreaEntryRoute.Unavailable)

    val unlockedRuins = MobiusWorldRegistry.resolveArea(
      area = subZoneLockedRuins,
      completedLevelIds = emptySet(),
      unlockedLevelIds = emptySet(),
      completedAreaIds = emptySet(),
      completedZoneIds = emptySet(),
      completedSubZoneIds = setOf("subzone_blue_marine_zone"),
    )
    assertTrue(unlockedRuins.canEnterArea)
    val ruinsRoute = AreaEntryRouter.resolveEntry(unlockedRuins)
    assertTrue(ruinsRoute is AreaEntryRoute.EnterRoomExploration)
    assertEquals("subzone_blue_marine_zone", ruinsRoute.subZoneId)
    assertEquals("room_sunken_gate", (ruinsRoute as AreaEntryRoute.EnterRoomExploration).entryRoomId)
  }

  @Test
  fun `15 - Compose UI shows Sub-zone parent badge, toggles Frontier Coast Sub-zones, and omits selector when 0 Sub-zones`() {
    val vm = MobiusViewModel()
    kotlinx.coroutines.runBlocking { vm.loadCampaignCatalog(createAssetRepository()) }
    vm.enterGameFromTitle()

    composeRule.setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp(viewModel = vm)
      }
    }
    composeRule.waitForIdle()

    // Navigate to Planet Mobius and select a Sub-zone location directly on the globe
    composeRule.onNodeWithTag("nav_tab_heroes").performClick()
    composeRule.waitForIdle()
    vm.selectWorldLocation("blue_marine_zone")
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("location_panel_subzone_parent_badge")
      .performScrollTo()
      .assertIsDisplayed()
      .assertTextContains("SUB-ZONE OF FRONTIER COAST", substring = true)

    // Switch back to Frontier Coast Primary Zone and enter it
    vm.selectWorldLocation("frontier_coast")
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("location_panel_primary_zone_badge")
      .performScrollTo()
      .assertIsDisplayed()
    composeRule.onNodeWithTag("location_panel_enter_button")
      .performScrollTo()
      .performClick()
    composeRule.waitForIdle()

    // Sub-zone selector is visible inside Frontier Coast (which has 1 Sub-zone)
    composeRule.onNodeWithTag("zone_subzone_selector").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_subzone_chip_main").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_subzone_chip_subzone_blue_marine_zone").assertIsDisplayed()

    // Selecting Blue Marine Zone Sub-zone displays honest empty-Areas notice (no fabricated Areas)
    composeRule.onNodeWithTag("zone_subzone_chip_subzone_blue_marine_zone").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("zone_subzone_empty_notice").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_areas_section").assertDoesNotExist()

    // Switching back to Main Zone restores Frontier Coast's 3 playable ACT Areas
    composeRule.onNodeWithTag("zone_subzone_chip_main").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("zone_areas_section").assertIsDisplayed()
    composeRule.onNodeWithTag("zone_area_card_area_zone_1_act_1").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `16 - Primary Zones with zero Sub-zones omit ZoneSubZoneSelectorCard cleanly`() {
    composeRule.setContent {
      MobiusHeroesTheme {
        ZoneSubZoneSelectorCard(
          zoneDisplayName = "Chemical Plant Zone",
          subZones = emptyList(),
          selectedSubZoneId = null,
          zoneAccent = MobiusLightPalette.ElectricBlue,
          onSelectSubZone = {},
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("zone_subzone_selector").assertDoesNotExist()
  }
}
