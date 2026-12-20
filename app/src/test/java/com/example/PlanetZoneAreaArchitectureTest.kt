package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import com.example.domain.world.MobiusWorldRegistry
import com.example.domain.world.MobiusZoneDefinition
import com.example.domain.world.RoomNavigationResult
import com.example.domain.world.WorldHierarchyValidator
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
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
  fun `1 - Planet Mobius reconciles all 45 canonical locations into explicit Zones`() = runTest {
    val levels = loadValidatedLevels(createAssetRepository())
    val planet = MobiusWorldRegistry.buildPlanetMobius(
      levelsById = levels.associateBy { it.id },
    )

    assertEquals(MobiusWorldRegistry.PLANET_MOBIUS_ID, planet.id)
    assertEquals(45, planet.zones.size)
    assertTrue(
      "Every Zone must reference parentPlanetId = planet_mobius",
      planet.zones.all { it.parentPlanetId == planet.id },
    )
    assertEquals(
      MobiusLocationCatalog.locations.map { it.id }.toSet(),
      planet.zones.map { it.locationCatalogId }.toSet(),
    )

    val report = WorldHierarchyValidator.validatePlanet(planet)
    assertTrue(
      "Canonical Planet Mobius hierarchy must validate cleanly: ${report.issues}",
      report.isValid,
    )
  }

  @Test
  fun `2 - Frontier Coast generates 3 separate ACT Areas from LevelRepository with zero fabricated Areas`() = runTest {
    val repo = createAssetRepository()
    val vm = MobiusViewModel()
    vm.loadCampaignCatalog(repo)

    val planet = vm.uiState.value.planetDefinition
    val frontierZone = planet.zoneById("zone_1")
    assertNotNull(frontierZone)
    assertEquals("frontier_coast", frontierZone!!.locationCatalogId)
    assertEquals(3, frontierZone.areas.size)
    assertTrue(frontierZone.areas.all { it.parentZoneId == "zone_1" })
    assertTrue(frontierZone.areas.all { it.areaType == MobiusAreaType.ACT })
    assertTrue(frontierZone.areas.all { it.entryMode == MobiusAreaEntryMode.SIDE_SCROLL_STAGE })
    assertEquals(listOf(1, 2, 3), frontierZone.areas.map { it.actNumber })
    assertEquals(
      listOf("z1_a1_frontier_coast", "z1_a2_frontier_coast", "z1_a3_frontier_coast"),
      frontierZone.areas.map { it.playableLevelId },
    )

    // Unimplemented Zones must not fabricate Areas
    val canyonZone = planet.zoneById("zone_2")!!
    assertEquals(LocationImplementationStatus.PLANNED, canyonZone.implementationStatus)
    assertTrue("Canyon Run must have zero fabricated Areas", canyonZone.areas.isEmpty())

    val placeholderZones = planet.zones.filter { it.id != "zone_1" && it.id != "zone_2" }
    assertEquals(43, placeholderZones.size)
    assertTrue("Placeholder Zones must have zero fabricated Areas", placeholderZones.all { it.areas.isEmpty() })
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
  fun `12 - Persistence preserves v3 saves without completedAreaIds and round-trips progression cleanly`() = runTest {
    val persistence = InMemoryMobiusPersistence()
    val vm1 = MobiusViewModel(persistence = persistence)
    vm1.loadCampaignCatalog(createAssetRepository())
    vm1.recordActCompleted("z1_a1_frontier_coast", "zone_1", "z1_a2_frontier_coast", collectedRings = 25)

    val savedState = persistence.loadState()
    assertNotNull(savedState)

    // Verify backward compatibility with legacy v3 JSON that omits `completedAreaIds`
    val encoded = MobiusPersistenceCodec.encode(savedState!!)
    val legacyJson = JSONObject(encoded).apply { remove("completedAreaIds") }.toString()
    val decodedLegacy = MobiusPersistenceCodec.decodeOrNull(legacyJson)
    assertNotNull(decodedLegacy)
    assertEquals(setOf("z1_a1_frontier_coast"), decodedLegacy!!.completedLevelIds)
    assertTrue("z1_a2_frontier_coast" in decodedLegacy.unlockedLevelIds)
    assertTrue(decodedLegacy.completedAreaIds.isEmpty())

    // Verify full round-trip including non-Act completedAreaIds
    val withCustomArea = decodedLegacy.copy(completedAreaIds = setOf("area_future_town_01"))
    val reDecoded = MobiusPersistenceCodec.decodeOrNull(MobiusPersistenceCodec.encode(withCustomArea))!!
    assertEquals(setOf("area_future_town_01"), reDecoded.completedAreaIds)
    assertEquals(PersistentMobiusState.CURRENT_SCHEMA_VERSION, reDecoded.version)

    // Restarting ViewModel with persisted state retains unlocked/completed Areas without resetting
    val vm2 = MobiusViewModel(persistence = InMemoryMobiusPersistence(reDecoded))
    vm2.loadCampaignCatalog(createAssetRepository())
    val restoredAreas = vm2.uiState.value.resolvedAreasForZone("zone_1")
    assertTrue(restoredAreas[0].isCompleted)
    assertTrue(restoredAreas[1].isUnlocked)
    assertFalse(restoredAreas[2].isUnlocked)
    assertEquals(setOf("area_future_town_01"), vm2.uiState.value.completedAreaIds)
    assertTrue(vm2.uiState.value.wallet.goldRings >= 25)
  }
}
