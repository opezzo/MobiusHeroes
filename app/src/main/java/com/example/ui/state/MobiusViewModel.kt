package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.persistence.MobiusPersistenceCodec
import com.example.data.persistence.MobiusProgressionPersistence
import com.example.data.persistence.NoOpMobiusPersistence
import com.example.data.placeholder.MobiusRepository
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.data.placeholder.PlaceholderProgressionCatalog
import com.example.domain.model.AchievementEntry
import com.example.data.level.LevelLoadResult
import com.example.data.level.LevelRepository
import com.example.domain.jewelry.ChaosJewelryEngine
import com.example.domain.jewelry.ChaosJewelryItem
import com.example.domain.jewelry.ChaosJewelryLevelUpResult
import com.example.domain.jewelry.ChaosMoveDefinition
import com.example.domain.jewelry.ChaosMoveRegistry
import com.example.domain.jewelry.OldKingdomFirstClearRewardResult
import com.example.domain.jewelry.OldKingdomRewardEngine
import com.example.domain.jewelry.OldKingdomTempleRewardState
import com.example.domain.jewelry.ResolvedChaosJewelryBonuses
import com.example.domain.level.LevelDefinition
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChallengeEntry
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterEmeraldInteractionRule
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState
import com.example.domain.model.CombatPreviewConfig
import com.example.domain.model.CustomizationSlot
import com.example.domain.model.EconomyWallet
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.EssenceTypeDefinition
import com.example.domain.model.FactionConcept
import com.example.domain.model.FriendAssistEntry
import com.example.domain.model.GameplayRewardGrant
import com.example.domain.model.GameplayRewardSourceKind
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleBannerState
import com.example.domain.model.IdleComputedOutput
import com.example.domain.model.IdleOperationRegion
import com.example.domain.model.IdleProductionCategory
import com.example.domain.model.IdleSubTab
import com.example.domain.model.MainTab
import com.example.domain.model.MissionRewardBundle
import com.example.domain.model.MoveSlot
import com.example.domain.model.PersistentMobiusState
import com.example.domain.model.PlayerProfile
import com.example.domain.model.ProfileCustomizationOption
import com.example.domain.model.ResolvedMoveView
import com.example.domain.model.SerializableProgressionSnapshot
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.ShopListing
import com.example.domain.model.ShowcaseMode
import com.example.domain.model.UpgradeMaterial
import com.example.domain.model.WorldZone
import com.example.domain.progression.ChaosEmeraldCatalog
import com.example.domain.progression.CharacterProgressionEngine
import com.example.domain.progression.EquipHeldItemResult
import com.example.domain.progression.EquipmentEngine
import com.example.domain.progression.EssenceProgressionEngine
import com.example.domain.progression.EssenceSpendResult
import com.example.domain.progression.IdleAssignResult
import com.example.domain.progression.IdleCollectionResult
import com.example.domain.progression.IdleOperationsCatalog
import com.example.domain.progression.IdleOperationsEngine
import com.example.domain.progression.MotivationResult
import com.example.domain.progression.MoveUpgradeResult
import com.example.domain.progression.PassiveSwitchResult
import com.example.domain.progression.UnequipHeldItemResult
import com.example.domain.shop.ShopPurchaseResult
import com.example.domain.shop.ShopTransactionEngine
import com.example.domain.shop.ShopTransactionSnapshot
import com.example.domain.world.AreaEntryRoute
import com.example.domain.world.AreaEntryRouter
import com.example.domain.world.MobiusAreaDefinition
import com.example.domain.world.MobiusLocationCatalog
import com.example.domain.world.MobiusLocationDefinition
import com.example.domain.world.MobiusPlanetDefinition
import com.example.domain.world.MobiusRegionGroup
import com.example.domain.world.MobiusSubZoneDefinition
import com.example.domain.world.MobiusWorldRegistry
import com.example.domain.world.MobiusZoneDefinition
import com.example.domain.world.ResolvedMobiusArea
import com.example.domain.world.ResolvedMobiusLocation
import com.example.domain.world.ResolvedMobiusSubZone
import com.example.domain.world.ResolvedMobiusZone
import com.example.domain.world.RoomNavigationResult
import com.example.domain.world.WorldHierarchyValidator
import com.example.ui.worldmap.PlanetProjection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Immutable UI state snapshot for Mobius Heroes.
 *
 * Strictly preserves independence between:
 *  - showcaseCharacterIds / showcaseMode (Team tab running showcase)
 *  - deployedCharacterIds (exactly 3 combat deployment slots)
 *  - profile.favoriteCharacterId (Player Profile favorite character)
 */
data class MobiusUiState(
  val showTitleScreen: Boolean = true,
  val isBootLoading: Boolean = false,
  val currentTab: MainTab = MainTab.TEAM,
  val idleSubTab: IdleSubTab = IdleSubTab.BANNERS,
  val isProfileOpen: Boolean = false,
  val isFactionGuideOpen: Boolean = false,
  val wallet: EconomyWallet,
  val characters: List<HeroCharacter>,
  val environments: List<EnvironmentBackdrop>,
  val zones: List<WorldZone>,
  val idleBanners: List<IdleBannerState>,
  val friendAssists: List<FriendAssistEntry>,
  val shopListings: List<ShopListing>,
  val profile: PlayerProfile,
  val achievements: List<AchievementEntry>,
  val challenges: List<ChallengeEntry>,
  val customizationOptions: List<ProfileCustomizationOption>,
  val factionConcepts: List<FactionConcept> = FactionConcept.entries,
  // Team Tab — independent states
  val selectedTeamEnvironmentId: String = "env_coast",
  val showcaseMode: ShowcaseMode = ShowcaseMode.ALL_UNLOCKED,
  val customShowcaseCharacterIds: Set<String> = setOf("hero_slot_01", "hero_slot_02", "hero_slot_03"),
  val deployedCharacterIds: List<String> = listOf("hero_slot_01", "hero_slot_02", "hero_slot_03"),
  // Heroes Tab — zone & grid exploration
  val selectedZoneId: String? = null,
  val selectedNodeId: String? = null,
  // Planet Mobius World Map & Canonical Location Catalog
  val locationCatalog: List<MobiusLocationDefinition> = MobiusLocationCatalog.locations,
  val selectedLocationId: String? = MobiusLocationCatalog.FRONTIER_COAST_ID,
  val selectedRegionFilter: MobiusRegionGroup? = null,
  val planetCenterLonDeg: Float = MobiusLocationCatalog.DEFAULT_CENTER_LON_DEG,
  // Canonical Planet -> 23 Primary Zones -> 22 Optional Sub-zones -> Areas -> Rooms hierarchy
  val planetDefinition: MobiusPlanetDefinition = MobiusWorldRegistry.buildPlanetMobius(),
  val selectedSubZoneId: String? = null,
  val selectedAreaId: String? = null,
  val activeRoomIdByArea: Map<String, String> = emptyMap(),
  val completedAreaIds: Set<String> = emptySet(),
  val unlockedSubZoneIds: Set<String> = emptySet(),
  val completedSubZoneIds: Set<String> = emptySet(),
  // Friend Assist — separate from the 3 permanent combat deployment slots
  val selectedFriendAssistId: String? = null,
  // Side-scrolling stage / combat architecture preview
  val combatPreview: CombatPreviewConfig? = null,
  // Phase 4A playable stage runtime route
  val activeGameplayLevelId: String? = null,
  // Phase 5A repository-backed multi-act campaign progression
  val zonePlayableActs: Map<String, List<PlayableActSummary>> = emptyMap(),
  val unlockedLevelIds: Set<String> = emptySet(),
  val completedLevelIds: Set<String> = emptySet(),
  val completedZoneIds: Set<String> = emptySet(),
  // Character Progression, Roster & Move Customization
  val isRosterOpen: Boolean = false,
  val isProgressionOpen: Boolean = false,
  val selectedProgressionCharacterId: String? = null,
  val isInBattle: Boolean = false,
  val upgradeMaterials: List<UpgradeMaterial> = emptyList(),
  val materialInventory: Map<String, Int> = emptyMap(),
  val progressionConfigs: Map<String, CharacterProgressionConfig> = emptyMap(),
  val progressionStates: Map<String, CharacterProgressionState> = emptyMap(),
  val missionRewardBundles: List<MissionRewardBundle> = emptyList(),
  val claimedMissionRewardIds: Set<String> = emptySet(),
  // Phase 6A: Seven Chaos Emerald Essence types, Affinities & Held Equipment
  val essenceDefinitions: List<EssenceTypeDefinition> = emptyList(),
  val essenceInventory: Map<ChaosEmeraldColor, Int> = emptyMap(),
  val heldEquipmentCatalog: List<HeldEquipmentItem> = emptyList(),
  val heldItemInventory: Map<String, Int> = emptyMap(),
  val equippedItemByCharacter: Map<String, String> = emptyMap(),
  val selectedEssenceByCharacter: Map<String, ChaosEmeraldColor> = emptyMap(),
  val acquiredGrantIds: Set<String> = emptySet(),
  val purchasedShopListingIds: Set<String> = emptySet(),
  val processedShopTransactionTokens: Set<String> = emptySet(),
  val processedUpgradeTokens: Set<String> = emptySet(),
  // Chaos Jewelry individual inventory, progression, and Old Kingdom first-clear reward state
  val chaosJewelryInventory: List<ChaosJewelryItem> = emptyList(),
  val oldKingdomRewardState: OldKingdomTempleRewardState = OldKingdomTempleRewardState(),
  val processedJewelryUpgradeTokens: Set<String> = emptySet(),
  // Phase 6B: Character Idle Operations, Themed Banners & Offline Accumulation
  val idleOperationRegions: List<IdleOperationRegion> = IdleOperationsCatalog.regions,
  val idleAssignments: Map<String, IdleAssignmentState> = emptyMap(),
  val processedIdleClaimTokens: Set<String> = emptySet(),
  val idleEvaluationEpochMillis: Long = 0L,
  // Non-blocking feedback toast
  val statusMessage: String? = null,
) {
  val unlockedCharacters: List<HeroCharacter>
    get() = characters.filter { it.isUnlocked }

  val unlockedEnvironments: List<EnvironmentBackdrop>
    get() = environments.filter { it.isUnlocked }

  val activeShowcaseCharacters: List<HeroCharacter>
    get() = when (showcaseMode) {
      ShowcaseMode.ALL_UNLOCKED -> unlockedCharacters
      ShowcaseMode.CUSTOM -> unlockedCharacters.filter { it.id in customShowcaseCharacterIds }
        .ifEmpty { unlockedCharacters.take(1) }
    }

  val selectedTeamEnvironment: EnvironmentBackdrop
    get() = environments.firstOrNull { it.id == selectedTeamEnvironmentId } ?: environments.first()

  val selectedZone: WorldZone?
    get() = zones.firstOrNull { it.id == selectedZoneId }

  val selectedFriendAssist: FriendAssistEntry?
    get() = friendAssists.firstOrNull { it.friendId == selectedFriendAssistId }

  fun characterById(id: String): HeroCharacter? = characters.firstOrNull { it.id == id }
  fun environmentById(id: String): EnvironmentBackdrop? = environments.firstOrNull { it.id == id }
  fun materialById(id: String): UpgradeMaterial? = upgradeMaterials.firstOrNull { it.id == id }
  fun progressionConfigFor(id: String): CharacterProgressionConfig? = progressionConfigs[id]
  fun progressionStateFor(id: String): CharacterProgressionState? = progressionStates[id]

  fun baseAttributesFor(id: String): AttributeSnapshot? {
    val cfg = progressionConfigs[id] ?: return null
    val st = progressionStates[id] ?: return null
    return CharacterProgressionEngine.computeAttributes(cfg, st.level)
  }

  fun attributesFor(id: String): AttributeSnapshot? {
    val base = baseAttributesFor(id) ?: return null
    val jewelry = equippedJewelryFor(id)
    val heldItem = if (jewelry != null) null else equippedHeldItemFor(id)
    return EquipmentEngine.applyHeldAttributeBonuses(
      base = base,
      characterId = id,
      equippedItem = heldItem,
      equippedJewelry = jewelry,
    )
  }

  fun essenceCount(color: ChaosEmeraldColor): Int = (essenceInventory[color] ?: 0).coerceAtLeast(0)

  fun jewelryById(itemId: String): ChaosJewelryItem? =
    chaosJewelryInventory.firstOrNull { it.id == itemId }

  fun equippedJewelryFor(characterId: String): ChaosJewelryItem? =
    equippedItemByCharacter[characterId]?.let(::jewelryById)

  fun evaluateJewelryForCharacter(
    jewelry: ChaosJewelryItem,
    characterId: String,
  ): ResolvedChaosJewelryBonuses? {
    val base = baseAttributesFor(characterId) ?: return null
    return ChaosJewelryEngine.evaluateBonuses(jewelry, base)
  }

  fun resolvedJewelryBonusesFor(characterId: String): ResolvedChaosJewelryBonuses? {
    val jewelry = equippedJewelryFor(characterId) ?: return null
    return evaluateJewelryForCharacter(jewelry, characterId)
  }

  fun activeChaosMoveFor(characterId: String): ChaosMoveDefinition? =
    resolvedJewelryBonusesFor(characterId)?.grantedChaosMove

  fun heldItemById(itemId: String): HeldEquipmentItem? =
    heldEquipmentCatalog.firstOrNull { it.id == itemId }
      ?: jewelryById(itemId)?.toHeldEquipmentItem()

  fun equippedHeldItemFor(characterId: String): HeldEquipmentItem? {
    val itemId = equippedItemByCharacter[characterId] ?: return null
    val jewelry = jewelryById(itemId)
    if (jewelry != null) {
      return jewelry.toHeldEquipmentItem(evaluateJewelryForCharacter(jewelry, characterId))
    }
    return heldEquipmentCatalog.firstOrNull { it.id == itemId }
  }

  fun allEquippableCatalogById(): Map<String, HeldEquipmentItem> = buildMap {
    heldEquipmentCatalog.forEach { put(it.id, it) }
    chaosJewelryInventory.filterNot { it.isEnemyOnly }.forEach { j ->
      put(j.id, j.toHeldEquipmentItem())
    }
  }

  fun allEquippableInventoryCounts(): Map<String, Int> = buildMap {
    putAll(heldItemInventory)
    chaosJewelryInventory.filterNot { it.isEnemyOnly }.forEach { j ->
      put(j.id, 1)
    }
  }

  fun heldPowerBonusFor(characterId: String): Int {
    val jewelry = equippedJewelryFor(characterId)
    if (jewelry != null) {
      return EquipmentEngine.computeHeldPowerBonus(
        characterId = characterId,
        equippedItem = null,
        baseAttributes = baseAttributesFor(characterId),
        equippedJewelry = jewelry,
      )
    }
    return EquipmentEngine.computeHeldPowerBonus(characterId, equippedHeldItemFor(characterId))
  }

  fun activeEmeraldInteractionFor(characterId: String): CharacterEmeraldInteractionRule? =
    equippedHeldItemFor(characterId)?.interactionFor(characterId)

  fun effectiveAuraFor(characterId: String): EmeraldAuraSpec? =
    EquipmentEngine.resolveEffectiveAura(characterId, equippedHeldItemFor(characterId))

  fun resolvedMovesFor(characterId: String): List<ResolvedMoveView> {
    val cfg = progressionConfigs[characterId] ?: return emptyList()
    return EquipmentEngine.resolveMoves(
      characterId = characterId,
      baseMoves = cfg.moves,
      equippedItem = equippedHeldItemFor(characterId),
    )
  }

  fun selectedEssenceColorFor(characterId: String): ChaosEmeraldColor =
    selectedEssenceByCharacter[characterId]
      ?: characterById(characterId)?.affinity?.preferredEssenceColor
      ?: ChaosEmeraldColor.GREEN

  fun idleComputedOutputFor(characterId: String): IdleComputedOutput? {
    val ch = characterById(characterId) ?: return null
    if (!ch.isUnlocked) return null
    val evalNow = if (idleEvaluationEpochMillis > 0L) idleEvaluationEpochMillis else System.currentTimeMillis()
    return IdleOperationsEngine.evaluateProduction(
      assignment = idleAssignments[characterId],
      character = ch,
      nowMillis = evalNow,
      equippedItem = equippedHeldItemFor(characterId),
    )
  }

  val allIdleOutputs: List<IdleComputedOutput>
    get() = unlockedCharacters.mapNotNull { idleComputedOutputFor(it.id) }

  fun actsForZone(zoneId: String): List<PlayableActSummary> = zonePlayableActs[zoneId].orEmpty()
  fun isLevelUnlocked(levelId: String): Boolean =
    levelId in unlockedLevelIds || levelId in completedLevelIds
  fun isLevelCompleted(levelId: String): Boolean = levelId in completedLevelIds
  fun isZoneCompleted(zoneId: String): Boolean = zoneId in completedZoneIds

  fun locationById(locationId: String): MobiusLocationDefinition? =
    locationCatalog.firstOrNull { it.id == locationId }

  fun zoneDefinitionById(zoneId: String): MobiusZoneDefinition? =
    planetDefinition.zoneById(zoneId) ?: planetDefinition.zoneByLegacyWorldZoneId(zoneId)

  fun subZoneDefinitionById(subZoneId: String): MobiusSubZoneDefinition? =
    planetDefinition.subZoneById(subZoneId)

  fun resolveArea(area: MobiusAreaDefinition): ResolvedMobiusArea =
    MobiusWorldRegistry.resolveArea(
      area = area,
      completedLevelIds = completedLevelIds,
      unlockedLevelIds = unlockedLevelIds,
      completedAreaIds = completedAreaIds,
      completedZoneIds = completedZoneIds,
      completedSubZoneIds = completedSubZoneIds,
      activeRoomIdByArea = activeRoomIdByArea,
    )

  fun resolveSubZone(subZone: MobiusSubZoneDefinition): ResolvedMobiusSubZone =
    MobiusWorldRegistry.resolveSubZone(
      subZone = subZone,
      completedLevelIds = completedLevelIds,
      unlockedLevelIds = unlockedLevelIds,
      completedAreaIds = completedAreaIds,
      completedZoneIds = completedZoneIds,
      unlockedSubZoneIds = unlockedSubZoneIds,
      completedSubZoneIds = completedSubZoneIds,
      activeRoomIdByArea = activeRoomIdByArea,
    )

  fun resolveZone(zone: MobiusZoneDefinition): ResolvedMobiusZone {
    val legacyZone = zone.legacyWorldZoneId?.let { zid -> zones.firstOrNull { it.id == zid } }
      ?: zones.firstOrNull { it.id == zone.id }
    return MobiusWorldRegistry.resolveZone(
      zone = zone,
      completedLevelIds = completedLevelIds,
      unlockedLevelIds = unlockedLevelIds,
      completedAreaIds = completedAreaIds,
      completedZoneIds = completedZoneIds,
      unlockedSubZoneIds = unlockedSubZoneIds,
      completedSubZoneIds = completedSubZoneIds,
      activeRoomIdByArea = activeRoomIdByArea,
      legacyWorldZone = legacyZone,
    )
  }

  val resolvedZones: List<ResolvedMobiusZone>
    get() = planetDefinition.zones.map(::resolveZone)

  val selectedResolvedZone: ResolvedMobiusZone?
    get() = selectedZoneId?.let { zid -> zoneDefinitionById(zid)?.let(::resolveZone) }

  val selectedResolvedSubZone: ResolvedMobiusSubZone?
    get() {
      val subId = selectedSubZoneId ?: return null
      val activeZone = selectedResolvedZone ?: return subZoneDefinitionById(subId)?.let(::resolveSubZone)
      return activeZone.subZones.firstOrNull { it.id == subId }
    }

  fun resolvedAreasForZone(zoneId: String): List<ResolvedMobiusArea> {
    val resolvedFromPlanet = zoneDefinitionById(zoneId)?.let(::resolveZone)?.areas.orEmpty()
    if (resolvedFromPlanet.isNotEmpty()) return resolvedFromPlanet
    val fallbackActs = actsForZone(zoneId)
    if (fallbackActs.isEmpty()) return emptyList()
    val envId = zones.firstOrNull { it.id == zoneId }?.linkedEnvironmentId
    return fallbackActs.mapIndexed { idx, act ->
      val def = MobiusWorldRegistry.buildActAreaFromSummary(
        summary = act,
        previousLevelId = fallbackActs.getOrNull(idx - 1)?.levelId,
        environmentId = envId,
      )
      resolveArea(def)
    }
  }

  /**
   * Resolves the Areas belonging to the currently selected geographical location:
   * - When [subZoneId] is null, returns Areas attached directly to the Primary Zone.
   * - When [subZoneId] is non-null, returns Areas attached strictly to that Sub-zone.
   */
  fun resolvedAreasForActiveGeography(
    zoneId: String,
    subZoneId: String? = selectedSubZoneId,
  ): List<ResolvedMobiusArea> {
    if (subZoneId == null) return resolvedAreasForZone(zoneId)
    val zone = zoneDefinitionById(zoneId) ?: return emptyList()
    val subZone = zone.subZoneById(subZoneId) ?: return emptyList()
    return resolveSubZone(subZone).areas
  }

  val selectedResolvedArea: ResolvedMobiusArea?
    get() {
      val activeAreas = selectedZoneId?.let { zid ->
        resolvedAreasForActiveGeography(zid, selectedSubZoneId)
      }.orEmpty()
      if (activeAreas.isNotEmpty()) {
        return selectedAreaId?.let { aid -> activeAreas.firstOrNull { it.id == aid } }
          ?: activeAreas.firstOrNull()
      }
      return selectedAreaId?.let { aid -> planetDefinition.areaById(aid)?.let(::resolveArea) }
    }

  fun resolveLocation(definition: MobiusLocationDefinition): ResolvedMobiusLocation {
    val zone = definition.associatedZoneId?.let { zid -> zones.firstOrNull { it.id == zid } }
    val acts = definition.associatedZoneId?.let { actsForZone(it) }.orEmpty()
    val primaryZoneDef = planetDefinition.zoneByLocationCatalogId(definition.id)
    val subZoneDef = if (primaryZoneDef == null) {
      planetDefinition.subZoneByLocationCatalogId(definition.id)
    } else {
      null
    }
    val parentPrimaryZoneForSub = subZoneDef?.let { planetDefinition.zoneById(it.parentZoneId) }
    val resolvedHierarchyZone = primaryZoneDef?.let(::resolveZone)
    val resolvedHierarchySubZone = subZoneDef?.let(::resolveSubZone)
    val hasRealPlayable = definition.hasPlayableContent
    val isCompleted = if (hasRealPlayable && definition.associatedZoneId != null) {
      isZoneCompleted(definition.associatedZoneId)
    } else {
      resolvedHierarchySubZone?.isCompleted ?: false
    }
    val isUnlocked = if (hasRealPlayable) {
      zone?.isUnlocked ?: resolvedHierarchySubZone?.isUnlocked ?: definition.isUnlockedByDefault
    } else {
      false
    }
    val completion = if (hasRealPlayable) {
      zone?.completionPercent ?: resolvedHierarchySubZone?.completionPercent
    } else {
      null
    }
    val destinationCount = if (hasRealPlayable && zone != null) {
      zone.explorationNodes.count { !it.isHiddenSecret || it.isDiscovered }
    } else {
      0
    }
    val areaCount = if (hasRealPlayable) {
      resolvedHierarchyZone?.playableAreaCount?.takeIf { it > 0 }
        ?: resolvedHierarchySubZone?.playableAreaCount
        ?: acts.size
    } else {
      0
    }
    return ResolvedMobiusLocation(
      definition = if (acts.isNotEmpty() && hasRealPlayable) {
        definition.copy(availableActIds = acts.map { it.levelId })
      } else {
        definition
      },
      displayStatus = definition.resolveDisplayStatus(
        isUnlocked = isUnlocked,
        isCompleted = isCompleted,
      ),
      isUnlocked = isUnlocked,
      isCompleted = isCompleted,
      completionPercent = completion,
      playableActCount = if (hasRealPlayable) acts.size else 0,
      availableDestinationCount = destinationCount,
      playableAreaCount = areaCount,
      isSubZone = subZoneDef != null,
      parentZoneDisplayName = parentPrimaryZoneForSub?.displayName,
      subZoneCount = primaryZoneDef?.subZones?.size ?: 0,
    )
  }

  val resolvedLocations: List<ResolvedMobiusLocation>
    get() = locationCatalog.map(::resolveLocation)

  val filteredLocations: List<ResolvedMobiusLocation>
    get() {
      val filter = selectedRegionFilter ?: return resolvedLocations
      return resolvedLocations.filter { it.definition.regionGroup == filter }
    }

  val selectedResolvedLocation: ResolvedMobiusLocation?
    get() = selectedLocationId?.let { id ->
      locationById(id)?.let(::resolveLocation)
    }
}

/**
 * Lightweight, repository-derived summary of a playable act in a zone campaign.
 */
data class PlayableActSummary(
  val levelId: String,
  val zoneId: String,
  val actNumber: Int,
  val displayName: String,
  val nextLevelId: String?,
  val hasBossEncounter: Boolean,
)

class MobiusViewModel(
  private val repository: MobiusRepository = PlaceholderMobiusRepository(),
  private val persistence: MobiusProgressionPersistence = NoOpMobiusPersistence(),
  private val clockMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val _uiState = MutableStateFlow(buildInitialState(repository, persistence, clockMillis()))
  val uiState: StateFlow<MobiusUiState> = _uiState.asStateFlow()

  private fun updateState(persistChanges: Boolean = false, transform: (MobiusUiState) -> MobiusUiState) {
    _uiState.update { current ->
      val updated = transform(current)
      if (persistChanges && updated !== current) {
        persistence.saveState(toPersistentState(updated))
      }
      updated
    }
  }

  private fun persistCurrentState() {
    persistence.saveState(toPersistentState(_uiState.value))
  }

  private companion object {
    const val DEFAULT_GAMEPLAY_LEVEL_ID = "z1_a1_frontier_coast"
    const val MAX_STORED_CLAIM_TOKENS = 150

    fun buildInitialState(
      repo: MobiusRepository,
      persistence: MobiusProgressionPersistence,
      initialNowMillis: Long,
    ): MobiusUiState {
      val safeNow = initialNowMillis.coerceAtLeast(1L)
      val saved = persistence.loadState()
      val baseChars = repo.getCharacters()
      val configs = repo.getProgressionConfigs()
      val heldCatalog = repo.getHeldEquipmentCatalog()
      val heldCatalogById = heldCatalog.associateBy { it.id }

      val canonicalAffinities = ChaosEmeraldCatalog.defaultAffinities()
      val mergedChars = baseChars.map { ch ->
        val isUnlocked = if (saved != null && ch.id in saved.unlockedCharacterIds) true else ch.isUnlocked
        val savedRec = saved?.progressionCharacters?.firstOrNull { it.characterId == ch.id }
        val maxLv = configs[ch.id]?.maxLevel ?: CharacterProgressionConfig.MAX_CHARACTER_LEVEL
        val restoredLevel = savedRec?.level?.coerceIn(CharacterProgressionConfig.MIN_CHARACTER_LEVEL, maxLv) ?: ch.level
        // Enforce canonical affinity integrity (Sonic = Green, Shadow = Red, others explicitly pending)
        val canonicalAffinity = canonicalAffinities[ch.id] ?: ch.affinity
        ch.copy(
          isUnlocked = isUnlocked,
          level = restoredLevel,
          affinity = canonicalAffinity,
        )
      }

      val initialStates = mergedChars.mapNotNull { ch ->
        configs[ch.id]?.let { cfg ->
          val baseState = CharacterProgressionEngine.createInitialState(cfg, ch.level)
          val savedRec = saved?.progressionCharacters?.firstOrNull { it.characterId == ch.id }
          if (savedRec == null) {
            ch.id to baseState
          } else {
            val restoredMoves = cfg.moves.associate { move ->
              val savedMoveLv = savedRec.moveUpgradeLevels[move.slot.name]?.coerceAtLeast(1) ?: 1
              val savedPassiveId = savedRec.selectedPassiveIds[move.slot.name]
                ?.takeIf { pid -> move.passives.any { it.id == pid } }
                ?: move.passives.first().id
              move.slot to baseState.moveStates[move.slot]!!.copy(
                upgradeLevel = savedMoveLv,
                selectedPassiveId = savedPassiveId,
              )
            }
            val synced = baseState.copy(
              moveStates = restoredMoves,
              pointReserve = baseState.pointReserve.copy(
                currentPoints = savedRec.currentPoints.coerceIn(0, baseState.pointReserve.maxCapacity),
              ),
              postBattleRevival = baseState.postBattleRevival.copy(
                isAwaitingRevival = savedRec.postBattleRemainingSeconds > 0,
                remainingSeconds = savedRec.postBattleRemainingSeconds.coerceAtLeast(0),
                totalDurationSeconds = savedRec.postBattleTotalSeconds.coerceAtLeast(0),
              ),
            )
            ch.id to synced
          }
        }
      }.toMap()

      val rawEssence = saved?.essenceInventory ?: repo.getInitialEssenceInventory()
      val normalizedEssence = ChaosEmeraldColor.entries.associateWith { color ->
        (rawEssence[color] ?: 0).coerceAtLeast(0)
      }

      val restoredJewelry = (saved?.chaosJewelryInventory ?: emptyList()).filterNot { it.isEnemyOnly }
      val restoredOldKingdom = saved?.oldKingdomRewardState ?: OldKingdomTempleRewardState()

      val unlockedCharIds = mergedChars.filter { it.isUnlocked }.map { it.id }.toSet()
      val (sanitizedHeldInventory, sanitizedEquippedByCharacter) = MobiusPersistenceCodec.sanitizeEquipmentAssignments(
        rawHeldInventory = saved?.heldItemInventory ?: repo.getInitialHeldItemInventory(),
        rawEquippedByCharacter = saved?.equippedItemByCharacter ?: emptyMap(),
        catalogById = heldCatalogById,
        validCharacterIds = unlockedCharIds,
        ownedJewelry = restoredJewelry,
      )

      val validPurchasableShopIds = repo.getShopListings()
        .filter { it.isPurchasable }
        .mapTo(mutableSetOf()) { it.id }
      val purchasedShopIds = (saved?.purchasedShopListingIds ?: emptySet())
        .filterTo(mutableSetOf()) { it in validPurchasableShopIds }
      val mergedShopListings = ShopTransactionEngine.resolveEffectiveListings(
        catalog = repo.getShopListings(),
        purchasedShopListingIds = purchasedShopIds,
        heldItemInventory = sanitizedHeldInventory,
        characters = mergedChars,
      )
      val initialAssignments = if (saved != null && saved.idleAssignments.isNotEmpty()) {
        MobiusPersistenceCodec.sanitizeIdleAssignments(
          rawAssignments = saved.idleAssignments,
          unlockedCharacterIds = unlockedCharIds,
          nowMillis = safeNow,
        )
      } else {
        IdleOperationsCatalog.defaultAssignments(
          nowMillis = safeNow,
          unlockedCharacterIds = unlockedCharIds,
        )
      }
      val restoredClaimTokens = saved?.processedIdleClaimTokens
        ?.take(MAX_STORED_CLAIM_TOKENS)
        ?.toSet()
        ?: emptySet()

      val effectiveCatalogById = heldCatalogById + restoredJewelry.associate { it.id to it.toHeldEquipmentItem() }
      val baseBanners = syncIdleBanners(
        characters = mergedChars,
        assignments = initialAssignments,
        equippedByCharacter = sanitizedEquippedByCharacter,
        catalogById = effectiveCatalogById,
        nowMillis = safeNow,
      )

      val wallet = if (saved != null) {
        EconomyWallet(goldRings = saved.goldRings, chaosShards = saved.chaosShards)
      } else {
        repo.getInitialWallet()
      }

      val baseProfile = repo.getInitialProfile()
      val restoredFavorite = saved?.favoriteCharacterId
        ?.takeIf { fid -> mergedChars.any { it.id == fid && it.isUnlocked } }
        ?: baseProfile.favoriteCharacterId

      val restoredDeployed = saved?.deployedCharacterIds
        ?.filter { did -> mergedChars.any { it.id == did && it.isUnlocked } }
        ?.distinct()
        ?.takeIf { it.size == 3 }
        ?: listOf("hero_slot_01", "hero_slot_02", "hero_slot_03")

      val completedLevels = saved?.completedLevelIds ?: emptySet()
      val unlockedLevels = saved?.unlockedLevelIds ?: emptySet()
      val completedZones = saved?.completedZoneIds ?: emptySet()

      val restoredZones = repo.getZones().map { z ->
        if (z.id in completedZones) z.copy(completionPercent = 100) else z
      }

      return MobiusUiState(
        wallet = wallet,
        characters = mergedChars,
        environments = repo.getEnvironments(),
        zones = restoredZones,
        idleBanners = baseBanners,
        friendAssists = repo.getFriendAssists(),
        shopListings = mergedShopListings,
        profile = baseProfile.copy(favoriteCharacterId = restoredFavorite),
        achievements = repo.getAchievements(),
        challenges = repo.getChallenges(),
        customizationOptions = repo.getCustomizationOptions(),
        deployedCharacterIds = restoredDeployed,
        unlockedLevelIds = unlockedLevels,
        completedLevelIds = completedLevels,
        completedZoneIds = completedZones,
        completedAreaIds = saved?.completedAreaIds ?: emptySet(),
        unlockedSubZoneIds = saved?.unlockedSubZoneIds ?: emptySet(),
        completedSubZoneIds = saved?.completedSubZoneIds ?: emptySet(),
        upgradeMaterials = repo.getUpgradeMaterials(),
        materialInventory = saved?.materialInventory ?: repo.getInitialMaterialInventory(),
        progressionConfigs = configs,
        progressionStates = initialStates,
        missionRewardBundles = repo.getMissionRewardBundles(),
        claimedMissionRewardIds = saved?.claimedMissionRewardIds ?: emptySet(),
        essenceDefinitions = repo.getEssenceDefinitions(),
        essenceInventory = normalizedEssence,
        heldEquipmentCatalog = heldCatalog,
        heldItemInventory = sanitizedHeldInventory,
        equippedItemByCharacter = sanitizedEquippedByCharacter,
        acquiredGrantIds = saved?.acquiredGrantIds ?: emptySet(),
        purchasedShopListingIds = purchasedShopIds,
        processedShopTransactionTokens = saved?.processedShopTransactionTokens ?: emptySet(),
        chaosJewelryInventory = restoredJewelry,
        oldKingdomRewardState = restoredOldKingdom,
        idleOperationRegions = IdleOperationsCatalog.regions,
        idleAssignments = initialAssignments,
        processedIdleClaimTokens = restoredClaimTokens,
        idleEvaluationEpochMillis = safeNow,
      )
    }

    fun syncIdleBanners(
      characters: List<HeroCharacter>,
      assignments: Map<String, IdleAssignmentState>,
      equippedByCharacter: Map<String, String>,
      catalogById: Map<String, HeldEquipmentItem>,
      nowMillis: Long,
    ): List<IdleBannerState> = characters.filter { it.isUnlocked }.map { ch ->
      val assignment = assignments[ch.id]
      val output = IdleOperationsEngine.evaluateProduction(
        assignment = assignment,
        character = ch,
        nowMillis = nowMillis,
        equippedItem = equippedByCharacter[ch.id]?.let { catalogById[it] },
      )
      IdleBannerState(
        characterId = ch.id,
        assignedEnvironmentId = output.region?.linkedEnvironmentId
          ?: assignment?.environmentId
          ?: "env_coast",
        pendingRings = output.uncollectedRings,
        pendingShards = output.uncollectedShards,
        ringsPerHourPlaceholder = output.ringsPerHour,
        shardsPerHourPlaceholder = output.shardsPerHour,
        progressFraction = output.progressFraction,
      )
    }

    fun toPersistentState(state: MobiusUiState): PersistentMobiusState {
      val snapshot = CharacterProgressionEngine.exportSnapshot(
        states = state.progressionStates,
        materialInventory = state.materialInventory,
        claimedMissionRewardIds = state.claimedMissionRewardIds,
      )
      return PersistentMobiusState(
        goldRings = state.wallet.goldRings,
        chaosShards = state.wallet.chaosShards,
        essenceInventory = state.essenceInventory,
        materialInventory = state.materialInventory,
        heldItemInventory = state.heldItemInventory,
        equippedItemByCharacter = state.equippedItemByCharacter,
        characterAffinities = state.characters.associate { it.id to it.affinity },
        acquiredGrantIds = state.acquiredGrantIds,
        claimedMissionRewardIds = state.claimedMissionRewardIds,
        purchasedShopListingIds = state.purchasedShopListingIds,
        unlockedCharacterIds = state.unlockedCharacters.map { it.id }.toSet(),
        completedLevelIds = state.completedLevelIds,
        unlockedLevelIds = state.unlockedLevelIds,
        completedZoneIds = state.completedZoneIds,
        deployedCharacterIds = state.deployedCharacterIds,
        favoriteCharacterId = state.profile.favoriteCharacterId,
        progressionCharacters = snapshot.characters,
        idleAssignments = state.idleAssignments,
        processedIdleClaimTokens = state.processedIdleClaimTokens.toList().takeLast(MAX_STORED_CLAIM_TOKENS).toSet(),
        idleLastSavedEpochMillis = state.idleEvaluationEpochMillis.coerceAtLeast(0L),
        processedShopTransactionTokens = state.processedShopTransactionTokens.toList().takeLast(MAX_STORED_CLAIM_TOKENS).toSet(),
        completedAreaIds = state.completedAreaIds,
        unlockedSubZoneIds = state.unlockedSubZoneIds,
        completedSubZoneIds = state.completedSubZoneIds,
        chaosJewelryInventory = state.chaosJewelryInventory.filterNot { it.isEnemyOnly },
        oldKingdomRewardState = state.oldKingdomRewardState,
      )
    }
  }

  fun enterGameFromTitle() {
    _uiState.update {
      it.copy(showTitleScreen = false, isBootLoading = false, currentTab = MainTab.TEAM)
    }
  }

  fun returnToTitle() {
    _uiState.update {
      it.copy(
        showTitleScreen = true,
        activeGameplayLevelId = null,
        isProfileOpen = false,
        isRosterOpen = false,
        isProgressionOpen = false,
        combatPreview = null,
      )
    }
  }

  fun selectTab(tab: MainTab) {
    _uiState.update {
      it.copy(
        currentTab = tab,
        isProfileOpen = false,
        isRosterOpen = false,
        isProgressionOpen = false,
        combatPreview = null,
      )
    }
  }

  fun selectIdleSubTab(subTab: IdleSubTab) {
    _uiState.update { it.copy(idleSubTab = subTab) }
  }

  fun openProfile() {
    _uiState.update {
      it.copy(
        isProfileOpen = true,
        isRosterOpen = false,
        isProgressionOpen = false,
        isFactionGuideOpen = false,
      )
    }
  }

  fun closeProfile() {
    _uiState.update { it.copy(isProfileOpen = false) }
  }

  fun openRoster() {
    _uiState.update {
      it.copy(
        isRosterOpen = true,
        isProgressionOpen = false,
        isProfileOpen = false,
        isFactionGuideOpen = false,
      )
    }
  }

  fun closeRoster() {
    _uiState.update { it.copy(isRosterOpen = false) }
  }

  fun openProgressionFromRoster(characterId: String) {
    _uiState.update { state ->
      if (state.characters.none { it.id == characterId && it.isUnlocked }) return@update state
      state.copy(
        isRosterOpen = true,
        isProgressionOpen = true,
        isProfileOpen = false,
        isFactionGuideOpen = false,
        selectedProgressionCharacterId = characterId,
      )
    }
  }

  fun openCharacterProgression(characterId: String? = null) {
    _uiState.update { state ->
      val chosen = characterId
        ?.takeIf { id -> state.characters.any { it.id == id && it.isUnlocked } }
        ?: state.deployedCharacterIds.firstOrNull()
        ?: state.unlockedCharacters.firstOrNull()?.id
      state.copy(
        isRosterOpen = false,
        isProgressionOpen = true,
        isProfileOpen = false,
        isFactionGuideOpen = false,
        selectedProgressionCharacterId = chosen,
      )
    }
  }

  fun closeCharacterProgression() {
    _uiState.update { it.copy(isProgressionOpen = false) }
  }

  fun selectProgressionCharacter(characterId: String) {
    _uiState.update { state ->
      if (state.characters.none { it.id == characterId && it.isUnlocked }) return@update state
      state.copy(selectedProgressionCharacterId = characterId)
    }
  }

  fun setFactionGuideOpen(open: Boolean) {
    _uiState.update { it.copy(isFactionGuideOpen = open) }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  // --- Team Tab: Environment (independent) ---
  fun selectTeamEnvironment(envId: String) {
    val env = _uiState.value.environments.firstOrNull { it.id == envId && it.isUnlocked } ?: return
    _uiState.update {
      it.copy(
        selectedTeamEnvironmentId = env.id,
        statusMessage = "Team background set to ${env.name}",
      )
    }
  }

  // --- Team Tab: Running Showcase (independent from Deployment & Favorite) ---
  fun setShowcaseMode(mode: ShowcaseMode) {
    _uiState.update { it.copy(showcaseMode = mode) }
  }

  fun toggleShowcaseCharacter(characterId: String) {
    _uiState.update { state ->
      val char = state.characters.firstOrNull { it.id == characterId && it.isUnlocked } ?: return@update state
      val nextSet = state.customShowcaseCharacterIds.toMutableSet()
      if (char.id in nextSet) {
        if (nextSet.size > 1) nextSet.remove(char.id)
      } else {
        nextSet.add(char.id)
      }
      state.copy(
        showcaseMode = ShowcaseMode.CUSTOM,
        customShowcaseCharacterIds = nextSet,
      )
    }
  }

  // --- Team Tab: Combat Deployment (strictly 3 slots, independent) ---
  fun assignCombatSlot(slotIndex: Int, characterId: String) {
    if (slotIndex !in 0..2) return
    updateState(persistChanges = true) { state ->
      val targetChar = state.characters.firstOrNull { it.id == characterId && it.isUnlocked } ?: return@updateState state
      val currentSlots = state.deployedCharacterIds.toMutableList()
      val existingIndex = currentSlots.indexOf(targetChar.id)
      if (existingIndex != -1 && existingIndex != slotIndex) {
        // Swap positions so all 3 slots stay unique and occupied
        val displaced = currentSlots[slotIndex]
        currentSlots[slotIndex] = targetChar.id
        currentSlots[existingIndex] = displaced
      } else {
        currentSlots[slotIndex] = targetChar.id
      }
      state.copy(
        deployedCharacterIds = currentSlots.take(3),
        statusMessage = "Slot ${slotIndex + 1} assigned to ${targetChar.codeLabel} (showcase unchanged)",
      )
    }
  }

  // --- Profile: Favorite Character (strictly independent) ---
  fun setProfileFavoriteCharacter(characterId: String) {
    updateState(persistChanges = true) { state ->
      val target = state.characters.firstOrNull { it.id == characterId && it.isUnlocked } ?: return@updateState state
      state.copy(
        profile = state.profile.copy(favoriteCharacterId = target.id),
        statusMessage = "Profile favorite set to ${target.codeLabel} (deployment unchanged)",
      )
    }
  }

  fun equipProfileCustomization(option: ProfileCustomizationOption) {
    if (!option.isUnlocked) return
    _uiState.update { state ->
      val p = state.profile
      val updated = when (option.slot) {
        CustomizationSlot.BACKGROUND -> p.copy(equippedBackgroundId = option.id)
        CustomizationSlot.POSE -> p.copy(equippedPoseId = option.id)
        CustomizationSlot.FRAME -> p.copy(equippedFrameId = option.id)
        CustomizationSlot.EFFECT -> p.copy(equippedEffectId = option.id)
        CustomizationSlot.TITLE -> p.copy(equippedTitleId = option.id)
        CustomizationSlot.NAMEPLATE -> p.copy(equippedNameplateId = option.id)
      }
      state.copy(profile = updated)
    }
  }

  // --- Heroes Tab: World Map & Grid Exploration ---
  fun selectZone(zoneId: String) {
    val zone = _uiState.value.zones.firstOrNull { it.id == zoneId } ?: return
    if (!zone.isUnlocked) {
      _uiState.update {
        it.copy(
          statusMessage = if (zone.isOffWorld) {
            "Orbital sector locked — reserved for late-game progression."
          } else {
            "${zone.label} is locked until prior zones are completed."
          },
        )
      }
      return
    }
    _uiState.update { state ->
      val areas = state.resolvedAreasForZone(zone.id)
      val initialAreaId = areas.firstOrNull { it.canEnterArea }?.id ?: areas.firstOrNull()?.id
      state.copy(
        selectedZoneId = zone.id,
        selectedSubZoneId = null,
        selectedNodeId = zone.explorationNodes.firstOrNull()?.id,
        selectedAreaId = initialAreaId,
      )
    }
  }

  fun exitZoneGrid() {
    _uiState.update {
      it.copy(
        selectedZoneId = null,
        selectedSubZoneId = null,
        selectedNodeId = null,
        selectedAreaId = null,
      )
    }
  }

  fun selectExplorationNode(nodeId: String) {
    _uiState.update { it.copy(selectedNodeId = nodeId) }
  }

  // --- Planet -> Primary Zone -> Optional Sub-zone -> Area -> Room Navigation & Routing ---
  fun selectSubZone(subZoneId: String?) {
    val state = _uiState.value
    val activeZoneId = state.selectedZoneId ?: return
    if (subZoneId == null) {
      val zoneAreas = state.resolvedAreasForZone(activeZoneId)
      val nextAreaId = zoneAreas.firstOrNull { it.canEnterArea }?.id ?: zoneAreas.firstOrNull()?.id
      _uiState.update {
        it.copy(
          selectedSubZoneId = null,
          selectedAreaId = nextAreaId,
        )
      }
      return
    }
    val subZone = state.zoneDefinitionById(activeZoneId)?.subZoneById(subZoneId) ?: return
    val subAreas = state.resolveSubZone(subZone).areas
    val nextAreaId = subAreas.firstOrNull { it.canEnterArea }?.id ?: subAreas.firstOrNull()?.id
    _uiState.update {
      it.copy(
        selectedSubZoneId = subZone.id,
        selectedAreaId = nextAreaId,
      )
    }
  }

  fun unlockSubZone(subZoneId: String) {
    val subZone = _uiState.value.subZoneDefinitionById(subZoneId) ?: return
    updateState(persistChanges = true) { state ->
      state.copy(unlockedSubZoneIds = state.unlockedSubZoneIds + subZone.id)
    }
  }

  fun recordSubZoneCompleted(subZoneId: String) {
    val subZone = _uiState.value.subZoneDefinitionById(subZoneId) ?: return
    updateState(persistChanges = true) { state ->
      state.copy(
        unlockedSubZoneIds = state.unlockedSubZoneIds + subZone.id,
        completedSubZoneIds = state.completedSubZoneIds + subZone.id,
      )
    }
  }

  fun selectArea(areaId: String) {
    val state = _uiState.value
    val exists = state.planetDefinition.areaById(areaId) != null ||
      state.selectedZoneId?.let { zid ->
        state.resolvedAreasForActiveGeography(zid, state.selectedSubZoneId).any { it.id == areaId }
      } == true
    if (!exists) return
    _uiState.update { it.copy(selectedAreaId = areaId) }
  }

  /**
   * Routes a selected Area through [AreaEntryRouter] into its appropriate runtime experience.
   * - Implemented ACT Areas launch existing PlayableStageRuntime via [openGameplay].
   * - PLANNED / PLACEHOLDER / LOCKED Areas return [AreaEntryRoute.Unavailable] honestly without
   *   launching nonexistent gameplay.
   */
  fun enterArea(areaId: String? = _uiState.value.selectedAreaId): AreaEntryRoute {
    val state = _uiState.value
    val targetId = areaId ?: state.selectedResolvedArea?.id
    val resolvedArea = if (targetId != null) {
      state.selectedZoneId
        ?.let { zid -> state.resolvedAreasForActiveGeography(zid, state.selectedSubZoneId).firstOrNull { it.id == targetId } }
        ?: state.planetDefinition.areaById(targetId)?.let(state::resolveArea)
    } else {
      null
    }

    if (resolvedArea == null) {
      val fallback = AreaEntryRoute.Unavailable(
        areaId = targetId.orEmpty(),
        zoneId = state.selectedZoneId.orEmpty(),
        subZoneId = state.selectedSubZoneId,
        status = com.example.domain.world.LocationImplementationStatus.PLACEHOLDER,
        reason = "Area destination is not available.",
      )
      _uiState.update { it.copy(statusMessage = fallback.reason) }
      return fallback
    }

    val route = AreaEntryRouter.resolveEntry(resolvedArea)
    when (route) {
      is AreaEntryRoute.LaunchPlayableStage -> {
        _uiState.update { it.copy(selectedAreaId = resolvedArea.id) }
        openGameplay(route.levelId)
      }
      is AreaEntryRoute.EnterRoomExploration -> {
        _uiState.update {
          it.copy(
            selectedAreaId = resolvedArea.id,
            activeRoomIdByArea = it.activeRoomIdByArea + (resolvedArea.id to route.entryRoomId),
          )
        }
      }
      is AreaEntryRoute.LaunchPuzzleInstance,
      is AreaEntryRoute.EnterInteractionEnvironment,
      is AreaEntryRoute.LaunchChallengeInstance,
      -> {
        _uiState.update { it.copy(selectedAreaId = resolvedArea.id) }
      }
      is AreaEntryRoute.Unavailable -> {
        _uiState.update { it.copy(statusMessage = route.reason) }
      }
    }
    return route
  }

  /**
   * Transitions between connected internal Rooms within a single parent Area without creating
   * additional Zone Areas.
   */
  fun navigateWithinArea(areaId: String, targetRoomId: String): RoomNavigationResult {
    val state = _uiState.value
    val areaDef = state.planetDefinition.areaById(areaId)
      ?: return RoomNavigationResult.Rejected(areaId, "Area '$areaId' not found.")
    val currentRoomId = state.activeRoomIdByArea[areaId]
      ?: areaDef.entryRoom?.id
      ?: return RoomNavigationResult.Rejected(areaId, "Area '$areaId' defines no rooms.")
    val result = AreaEntryRouter.navigateBetweenRooms(
      area = areaDef,
      currentRoomId = currentRoomId,
      targetRoomId = targetRoomId,
    )
    if (result is RoomNavigationResult.Moved) {
      _uiState.update {
        it.copy(activeRoomIdByArea = it.activeRoomIdByArea + (areaId to result.toRoom.id))
      }
    }
    return result
  }

  /**
   * Persists completion for non-ACT Areas (e.g., future City/Puzzle/Altar Areas).
   * ACT Areas derive completion solely from `completedLevelIds` to prevent duplicate campaign records.
   */
  fun recordNonActAreaCompleted(areaId: String) {
    val areaDef = _uiState.value.planetDefinition.areaById(areaId) ?: return
    if (areaDef.playableLevelId != null) return
    updateState(persistChanges = true) { state ->
      state.copy(completedAreaIds = state.completedAreaIds + areaId)
    }
  }

  // --- Planet Mobius World Map: Rotation & Canonical Location Selection ---
  fun selectWorldLocation(locationId: String) {
    val def = _uiState.value.locationById(locationId) ?: return
    _uiState.update { it.copy(selectedLocationId = def.id) }
  }

  fun clearSelectedWorldLocation() {
    _uiState.update { it.copy(selectedLocationId = null) }
  }

  fun setRegionFilter(regionGroup: MobiusRegionGroup?) {
    _uiState.update { it.copy(selectedRegionFilter = regionGroup) }
  }

  fun updatePlanetRotation(centerLonDeg: Float) {
    val normalized = PlanetProjection.normalizeLongitude(centerLonDeg)
    _uiState.update { it.copy(planetCenterLonDeg = normalized) }
  }

  /**
   * Attempts to enter the selected location's Exploration Grid.
   * Strictly rejects `PLANNED` (e.g., Canyon Run) and `PLACEHOLDER` destinations
   * so unimplemented entries can never launch nonexistent gameplay.
   */
  fun enterWorldLocation(locationId: String? = _uiState.value.selectedLocationId): Boolean {
    val id = locationId ?: return false
    val resolved = _uiState.value.resolvedLocations.firstOrNull { it.id == id } ?: return false
    if (!resolved.canEnterLocation) {
      val msg = when {
        resolved.definition.implementationStatus == com.example.domain.world.LocationImplementationStatus.PLANNED ->
          "${resolved.displayName} is planned for a future update — production levels are not yet available."
        resolved.definition.implementationStatus == com.example.domain.world.LocationImplementationStatus.PLACEHOLDER ->
          "${resolved.displayName} is a future destination and is not yet playable."
        else ->
          "${resolved.displayName} is currently locked."
      }
      _uiState.update { it.copy(statusMessage = msg) }
      return false
    }
    val zoneId = resolved.definition.associatedZoneId ?: return false
    selectZone(zoneId)
    return _uiState.value.selectedZoneId == zoneId
  }

  /**
   * Demonstrates how secret nodes transition from hidden to discovered
   * without changing stable stage numbering (1-1, 1-2, 1-3, etc.).
   */
  fun discoverSecretNodesInSelectedZone() {
    val activeZoneId = _uiState.value.selectedZoneId ?: return
    updateState(persistChanges = true) { state ->
      var newlyFound = 0
      val updatedZones = state.zones.map { zone ->
        if (zone.id != activeZoneId) zone
        else zone.copy(
          explorationNodes = zone.explorationNodes.map { node ->
            if (node.isHiddenSecret && !node.isDiscovered) {
              newlyFound++
              node.copy(isDiscovered = true)
            } else node
          },
        )
      }
      val nextEssence = state.essenceInventory.toMutableMap()
      if (newlyFound > 0) {
        nextEssence[ChaosEmeraldColor.PURPLE] = (nextEssence[ChaosEmeraldColor.PURPLE] ?: 0) + newlyFound
      }
      state.copy(
        zones = updatedZones,
        essenceInventory = nextEssence,
        profile = state.profile.copy(secretsFound = state.profile.secretsFound + newlyFound),
        statusMessage = if (newlyFound > 0) {
          "Secret node discovered! +$newlyFound Purple Essence · Existing numbering unchanged."
        } else {
          "No hidden secrets remaining in this zone."
        },
      )
    }
  }

  // --- Side-Scrolling Stage & Battlefield Architecture Preview ---
  fun openCombatPreview(
    stageCode: String = "1-2",
    stageTitle: String = "Side-Scrolling → Battlefield Scaffold",
    environmentId: String? = null,
    isBossMode: Boolean = false,
  ) {
    val envId = environmentId ?: _uiState.value.selectedTeamEnvironmentId
    val blueprint = if (isBossMode) {
      repository.buildBossMultiPartBlueprint()
    } else {
      repository.buildStandardEnemyFormationBlueprint()
    }
    _uiState.update {
      it.copy(
        combatPreview = CombatPreviewConfig(
          stageCode = stageCode,
          stageTitle = stageTitle,
          environmentId = envId,
          isBossMode = isBossMode,
          enemySlots = blueprint,
        ),
      )
    }
  }

  fun toggleCombatPreviewMode() {
    val current = _uiState.value.combatPreview ?: return
    openCombatPreview(
      stageCode = if (current.isBossMode) "1-2" else "1-4",
      stageTitle = if (current.isBossMode) "8-Enemy Formation Scaffold" else "Multi-Part Boss Scaffold",
      environmentId = current.environmentId,
      isBossMode = !current.isBossMode,
    )
  }

  fun closeCombatPreview() {
    _uiState.update { it.copy(combatPreview = null) }
  }

  // --- Phase 4A / 5A Playable Stage Runtime & Multi-Act Campaign Progression ---
  fun openGameplay(levelId: String = DEFAULT_GAMEPLAY_LEVEL_ID) {
    val current = _uiState.value
    if (current.unlockedLevelIds.isNotEmpty() && !current.isLevelUnlocked(levelId)) {
      _uiState.update { it.copy(statusMessage = "Complete the previous act to unlock this stage.") }
      return
    }
    _uiState.update { it.copy(activeGameplayLevelId = levelId) }
  }

  fun closeGameplay() {
    _uiState.update { it.copy(activeGameplayLevelId = null) }
  }

  /**
   * Loads validated playable level metadata directly from the production [LevelRepository].
   * Zero level IDs or act chains are hardcoded in Compose UI.
   */
  suspend fun loadCampaignCatalog(levelRepository: LevelRepository) {
    val ids = levelRepository.listAvailableLevelIds()
    val loadedLevels = mutableListOf<LevelDefinition>()
    val summaries = ids.mapNotNull { id ->
      when (val result = levelRepository.loadLevel(id)) {
        is LevelLoadResult.Success -> {
          val lvl = result.level
          loadedLevels.add(lvl)
          PlayableActSummary(
            levelId = lvl.id,
            zoneId = lvl.zoneId,
            actNumber = lvl.actNumber,
            displayName = lvl.displayName,
            nextLevelId = lvl.objects.lastOrNull { it.properties.goal != null }?.properties?.goal?.nextLevelId,
            hasBossEncounter = lvl.bossEncounters.isNotEmpty(),
          )
        }
        is LevelLoadResult.Failure -> null
      }
    }
    if (summaries.isNotEmpty()) {
      val actValidation = WorldHierarchyValidator.validatePerZoneActNumbering(loadedLevels)
      val validatedLevels = if (actValidation.isValid) loadedLevels else emptyList()
      registerLevelCatalog(summaries, validatedLevels)
    }
  }

  /**
   * Registers repository-derived acts grouped by `zoneId`, rebuilds the canonical Planet -> Zone -> Area
   * registry from validated level data, and unlocks the opening act of each zone without altering
   * any existing completed/unlocked progression.
   */
  fun registerLevelCatalog(
    acts: List<PlayableActSummary>,
    levels: List<LevelDefinition> = emptyList(),
  ) {
    val grouped = acts
      .groupBy { it.zoneId }
      .mapValues { (_, list) -> list.sortedBy { it.actNumber } }
    val openingIds = grouped.values.mapNotNull { it.firstOrNull()?.levelId }.toSet()
    val updatedPlanet = MobiusWorldRegistry.buildPlanetMobius(
      zonePlayableActs = grouped,
      levelsById = levels.associateBy { it.id },
    )
    _uiState.update { state ->
      val nextSelectedAreaId = if (state.selectedZoneId != null && state.selectedAreaId == null) {
        updatedPlanet.areasForZone(state.selectedZoneId).firstOrNull()?.id
      } else {
        state.selectedAreaId
      }
      state.copy(
        zonePlayableActs = grouped,
        unlockedLevelIds = state.unlockedLevelIds + openingIds,
        planetDefinition = updatedPlanet,
        selectedAreaId = nextSelectedAreaId,
      )
    }
  }

  /**
   * Idempotently records act completion, unlocks [nextLevelId] when present, or marks [zoneId]
   * complete (100%) when the final act clears. Restarting never calls this method.
   */
  fun recordActCompleted(
    levelId: String,
    zoneId: String,
    nextLevelId: String?,
    collectedRings: Int = 0,
  ) {
    updateState(persistChanges = true) { state ->
      val nextCompletedLevels = state.completedLevelIds + levelId
      val nextUnlockedLevels = buildSet {
        addAll(state.unlockedLevelIds)
        add(levelId)
        if (!nextLevelId.isNullOrBlank()) {
          add(nextLevelId)
        }
      }
      val zoneComplete = nextLevelId.isNullOrBlank()
      val nextCompletedZones = if (zoneComplete) state.completedZoneIds + zoneId else state.completedZoneIds
      val zoneActs = state.zonePlayableActs[zoneId].orEmpty()
      val computedPercent = when {
        zoneComplete -> 100
        zoneActs.isNotEmpty() -> {
          val doneCount = zoneActs.count { it.levelId in nextCompletedLevels }
          ((doneCount.toFloat() / zoneActs.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
        }
        else -> null
      }
      val updatedZones = if (computedPercent != null) {
        state.zones.map { z ->
          if (z.id == zoneId) z.copy(completionPercent = maxOf(z.completionPercent, computedPercent)) else z
        }
      } else {
        state.zones
      }

      // Grant gameplay-linked Coins, Shards, Essence & Held Chaos Emeralds without duplicating first-clear rewards
      val nextEssence = state.essenceInventory.toMutableMap()
      val nextHeld = state.heldItemInventory.toMutableMap()
      val nextGrants = state.acquiredGrantIds.toMutableSet()
      val firstClearGrant = ChaosEmeraldCatalog.stageClearRewardsForLevel(levelId)
      val isFirstClear = firstClearGrant != null && firstClearGrant.grantId !in nextGrants
      if (isFirstClear) {
        firstClearGrant.essenceRewards.forEach { (color, qty) ->
          if (qty > 0) nextEssence[color] = IdleOperationsEngine.safeAddNonNegative(nextEssence[color] ?: 0, qty)
        }
        firstClearGrant.heldItemRewards.forEach { (itemId, qty) ->
          val heldDef = state.heldItemById(itemId)
          if (qty > 0 && heldDef?.isConsumable == false) {
            val current = nextHeld[itemId] ?: 0
            nextHeld[itemId] = maxOf(current, 1)
          }
        }
        nextGrants.add(firstClearGrant.grantId)
      } else {
        ChaosEmeraldCatalog.stageReplayEssence(levelId).forEach { (color, qty) ->
          if (qty > 0) nextEssence[color] = IdleOperationsEngine.safeAddNonNegative(nextEssence[color] ?: 0, qty)
        }
      }

      val stageWalletBonus = ChaosEmeraldCatalog.stageClearWalletRewards(levelId, isFirstClear)
      val safeCollectedRings = collectedRings.coerceIn(0, 500)
      val coinsGained = IdleOperationsEngine.safeAddNonNegative(stageWalletBonus.goldRings, safeCollectedRings)
      val shardsGained = stageWalletBonus.chaosShards.coerceAtLeast(0)
      val nextWallet = state.wallet.copy(
        goldRings = IdleOperationsEngine.safeAddNonNegative(state.wallet.goldRings, coinsGained),
        chaosShards = IdleOperationsEngine.safeAddNonNegative(state.wallet.chaosShards, shardsGained),
      )

      val toast = if (zoneComplete) {
        val zoneName = state.zones.firstOrNull { it.id == zoneId }?.label ?: zoneId
        "$zoneName Complete! +$coinsGained Coins, +$shardsGained Shards"
      } else {
        val nextActTitle = zoneActs.firstOrNull { it.levelId == nextLevelId }?.displayName ?: "Next Act"
        "Unlocked $nextActTitle · +$coinsGained Coins, +$shardsGained Shards"
      }
      state.copy(
        wallet = nextWallet,
        completedLevelIds = nextCompletedLevels,
        unlockedLevelIds = nextUnlockedLevels,
        completedZoneIds = nextCompletedZones,
        zones = updatedZones,
        essenceInventory = nextEssence,
        heldItemInventory = nextHeld,
        shopListings = ShopTransactionEngine.resolveEffectiveListings(
          catalog = state.shopListings,
          purchasedShopListingIds = state.purchasedShopListingIds,
          heldItemInventory = nextHeld,
          characters = state.characters,
        ),
        acquiredGrantIds = nextGrants,
        statusMessage = toast,
      )
    }
  }

  // --- Idle Tab: Phase 6B Idle Operations, Offline Accumulation & Banner Controls ---
  fun refreshIdleProduction(nowMillis: Long = clockMillis()) {
    val safeNow = nowMillis.coerceAtLeast(1L)
    _uiState.update { state ->
      val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
      state.copy(
        idleEvaluationEpochMillis = safeNow,
        idleBanners = syncIdleBanners(
          characters = state.characters,
          assignments = state.idleAssignments,
          equippedByCharacter = state.equippedItemByCharacter,
          catalogById = catalogById,
          nowMillis = safeNow,
        ),
      )
    }
  }

  fun assignIdleCharacter(
    characterId: String,
    regionId: String,
    category: IdleProductionCategory,
    essenceColor: ChaosEmeraldColor? = null,
    allowReassignment: Boolean = true,
  ) {
    val safeNow = clockMillis().coerceAtLeast(1L)
    updateState(persistChanges = true) { state ->
      val hero = state.characterById(characterId) ?: return@updateState state
      when (
        val res = IdleOperationsEngine.assignCharacter(
          character = hero,
          currentAssignment = state.idleAssignments[characterId],
          regionId = regionId,
          category = category,
          essenceColor = essenceColor,
          nowMillis = safeNow,
          allowReassignment = allowReassignment,
        )
      ) {
        is IdleAssignResult.Assigned -> {
          val nextAssignments = state.idleAssignments + (characterId to res.updatedAssignment)
          val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
          val region = IdleOperationsCatalog.findRegion(regionId)
          state.copy(
            idleAssignments = nextAssignments,
            idleEvaluationEpochMillis = safeNow,
            idleBanners = syncIdleBanners(
              characters = state.characters,
              assignments = nextAssignments,
              equippedByCharacter = state.equippedItemByCharacter,
              catalogById = catalogById,
              nowMillis = safeNow,
            ),
            statusMessage = "${hero.displayName.substringBefore("[").trim()} assigned to ${region?.title ?: regionId} (${res.updatedAssignment.assignedEssenceColor.colorName} Essence).",
          )
        }
        is IdleAssignResult.Rejected -> state.copy(statusMessage = res.reason)
      }
    }
  }

  fun unassignIdleCharacter(characterId: String) {
    val safeNow = clockMillis().coerceAtLeast(1L)
    updateState(persistChanges = true) { state ->
      val hero = state.characterById(characterId) ?: return@updateState state
      val updatedAssignment = IdleOperationsEngine.unassignCharacter(
        character = hero,
        currentAssignment = state.idleAssignments[characterId],
        nowMillis = safeNow,
      )
      val nextAssignments = state.idleAssignments + (characterId to updatedAssignment)
      val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
      state.copy(
        idleAssignments = nextAssignments,
        idleEvaluationEpochMillis = safeNow,
        idleBanners = syncIdleBanners(
          characters = state.characters,
          assignments = nextAssignments,
          equippedByCharacter = state.equippedItemByCharacter,
          catalogById = catalogById,
          nowMillis = safeNow,
        ),
        statusMessage = "${hero.displayName.substringBefore("[").trim()} unassigned from idle duty.",
      )
    }
  }

  fun assignBannerEnvironment(characterId: String, environmentId: String) {
    val env = _uiState.value.environments.firstOrNull { it.id == environmentId && it.isUnlocked } ?: return
    val region = IdleOperationsCatalog.findRegionForEnvironment(env.id)
    val existing = _uiState.value.idleAssignments[characterId]
    val profile = IdleOperationsCatalog.profileFor(characterId)
    val category = existing?.category ?: profile.specialtyCategory
    val desiredEssence = existing?.assignedEssenceColor?.takeIf { region.supportsEssenceColor(it) }
      ?: region.primaryEssenceColor
    assignIdleCharacter(
      characterId = characterId,
      regionId = region.id,
      category = category,
      essenceColor = desiredEssence,
      allowReassignment = true,
    )
  }

  fun claimIdleBanner(characterId: String) {
    claimIdleBannerAt(characterId, clockMillis())
  }

  fun claimIdleBannerAt(characterId: String, nowMillis: Long) {
    val safeNow = nowMillis.coerceAtLeast(1L)
    updateState(persistChanges = true) { state ->
      val hero = state.characterById(characterId) ?: return@updateState state
      val assignment = state.idleAssignments[characterId]
      when (
        val res = IdleOperationsEngine.collectAssignment(
          character = hero,
          assignment = assignment,
          nowMillis = safeNow,
          processedTokens = state.processedIdleClaimTokens,
        )
      ) {
        is IdleCollectionResult.Collected -> {
          val nextMaterials = state.materialInventory.toMutableMap()
          if (res.materialId != null && res.materialGranted > 0) {
            nextMaterials[res.materialId] = IdleOperationsEngine.safeAddNonNegative(
              nextMaterials[res.materialId] ?: 0,
              res.materialGranted,
            )
          }
          val nextEssence = state.essenceInventory.toMutableMap()
          if (res.essenceGranted > 0) {
            nextEssence[res.essenceColor] = IdleOperationsEngine.safeAddNonNegative(
              nextEssence[res.essenceColor] ?: 0,
              res.essenceGranted,
            )
          }
          val nextWallet = state.wallet.copy(
            goldRings = IdleOperationsEngine.safeAddNonNegative(state.wallet.goldRings, res.ringsGranted),
            chaosShards = IdleOperationsEngine.safeAddNonNegative(state.wallet.chaosShards, res.shardsGranted),
          )
          val nextAssignments = state.idleAssignments + (characterId to res.updatedAssignment)
          val nextTokens = (state.processedIdleClaimTokens + res.claimToken)
            .toList()
            .takeLast(MAX_STORED_CLAIM_TOKENS)
            .toSet()
          val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
          val matPart = if (res.materialId != null && res.materialGranted > 0) {
            val matLabel = state.materialById(res.materialId)?.shortLabel ?: res.materialId
            " · +${res.materialGranted} $matLabel"
          } else ""
          val essPart = if (res.essenceGranted > 0) {
            " · +${res.essenceGranted} ${res.essenceColor.shortLabel} Essence"
          } else ""
          state.copy(
            wallet = nextWallet,
            materialInventory = nextMaterials,
            essenceInventory = nextEssence,
            idleAssignments = nextAssignments,
            processedIdleClaimTokens = nextTokens,
            idleEvaluationEpochMillis = safeNow,
            idleBanners = syncIdleBanners(
              characters = state.characters,
              assignments = nextAssignments,
              equippedByCharacter = state.equippedItemByCharacter,
              catalogById = catalogById,
              nowMillis = safeNow,
            ),
            statusMessage = "Collected +${res.ringsGranted} Coins, +${res.shardsGranted} Shards$essPart$matPart",
          )
        }
        is IdleCollectionResult.DuplicateBlocked -> state.copy(
          statusMessage = "Idle payout already claimed (duplicate blocked).",
        )
        is IdleCollectionResult.NothingToCollect -> state.copy(
          statusMessage = res.reason,
        )
      }
    }
  }

  fun claimAllIdleBanners() {
    claimAllIdleBannersAt(clockMillis())
  }

  fun claimAllIdleBannersAt(nowMillis: Long) {
    val safeNow = nowMillis.coerceAtLeast(1L)
    updateState(persistChanges = true) { state ->
      val nextMaterials = state.materialInventory.toMutableMap()
      val nextEssence = state.essenceInventory.toMutableMap()
      val nextAssignments = state.idleAssignments.toMutableMap()
      val nextTokens = state.processedIdleClaimTokens.toMutableSet()

      var totalRings = 0
      var totalShards = 0
      var totalEssence = 0
      var totalMaterials = 0
      var collectedCount = 0

      state.unlockedCharacters.forEach { hero ->
        val assignment = nextAssignments[hero.id]
        val res = IdleOperationsEngine.collectAssignment(
          character = hero,
          assignment = assignment,
          nowMillis = safeNow,
          processedTokens = nextTokens,
        )
        if (res is IdleCollectionResult.Collected) {
          collectedCount++
          totalRings = IdleOperationsEngine.safeAddNonNegative(totalRings, res.ringsGranted)
          totalShards = IdleOperationsEngine.safeAddNonNegative(totalShards, res.shardsGranted)
          if (res.essenceGranted > 0) {
            nextEssence[res.essenceColor] = IdleOperationsEngine.safeAddNonNegative(
              nextEssence[res.essenceColor] ?: 0,
              res.essenceGranted,
            )
            totalEssence = IdleOperationsEngine.safeAddNonNegative(totalEssence, res.essenceGranted)
          }
          if (res.materialId != null && res.materialGranted > 0) {
            nextMaterials[res.materialId] = IdleOperationsEngine.safeAddNonNegative(
              nextMaterials[res.materialId] ?: 0,
              res.materialGranted,
            )
            totalMaterials = IdleOperationsEngine.safeAddNonNegative(totalMaterials, res.materialGranted)
          }
          nextAssignments[hero.id] = res.updatedAssignment
          nextTokens.add(res.claimToken)
        }
      }

      if (collectedCount == 0) {
        return@updateState state.copy(statusMessage = "No idle rewards ready to collect yet.")
      }

      val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
      state.copy(
        wallet = state.wallet.copy(
          goldRings = IdleOperationsEngine.safeAddNonNegative(state.wallet.goldRings, totalRings),
          chaosShards = IdleOperationsEngine.safeAddNonNegative(state.wallet.chaosShards, totalShards),
        ),
        materialInventory = nextMaterials,
        essenceInventory = nextEssence,
        idleAssignments = nextAssignments,
        processedIdleClaimTokens = nextTokens.toList().takeLast(MAX_STORED_CLAIM_TOKENS).toSet(),
        idleEvaluationEpochMillis = safeNow,
        idleBanners = syncIdleBanners(
          characters = state.characters,
          assignments = nextAssignments,
          equippedByCharacter = state.equippedItemByCharacter,
          catalogById = catalogById,
          nowMillis = safeNow,
        ),
        statusMessage = "Collected +$totalRings Coins, +$totalShards Shards, +$totalEssence Essence & +$totalMaterials materials from $collectedCount idle operations.",
      )
    }
  }

  /**
   * Leveling a character levels its linked Idle Banner, raises calculated hourly output,
   * and updates its attributes & point capacity (capped at Level 100).
   * Explicitly does NOT auto-max or modify move upgrade levels.
   */
  fun levelUpCharacterFromBanner(characterId: String) {
    val upgradeCost = 100
    val safeNow = clockMillis().coerceAtLeast(1L)
    updateState(persistChanges = true) { state ->
      val target = state.characters.firstOrNull { it.id == characterId } ?: return@updateState state
      val cfg = state.progressionConfigs[characterId]
      val maxLv = cfg?.maxLevel ?: CharacterProgressionConfig.MAX_CHARACTER_LEVEL
      if (target.level >= maxLv) {
        return@updateState state.copy(statusMessage = "${target.codeLabel} is already at max Level $maxLv.")
      }
      if (state.wallet.goldRings < upgradeCost) {
        return@updateState state.copy(statusMessage = "Need $upgradeCost Coins (placeholder cost)")
      }
      val nextLevel = (target.level + 1).coerceAtMost(maxLv)
      val updatedChars = state.characters.map { ch ->
        if (ch.id == characterId) ch.copy(level = nextLevel) else ch
      }
      val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
      val updatedProgression = state.progressionStates.toMutableMap()
      val existingProg = updatedProgression[characterId]
      if (cfg != null && existingProg != null) {
        updatedProgression[characterId] = CharacterProgressionEngine.levelUpCharacter(cfg, existingProg, 1)
      }
      state.copy(
        wallet = state.wallet.copy(goldRings = state.wallet.goldRings - upgradeCost),
        characters = updatedChars,
        idleBanners = syncIdleBanners(
          characters = updatedChars,
          assignments = state.idleAssignments,
          equippedByCharacter = state.equippedItemByCharacter,
          catalogById = catalogById,
          nowMillis = safeNow,
        ),
        progressionStates = updatedProgression,
        statusMessage = "${target.codeLabel} reached Lv.$nextLevel (moves stay independent)",
      )
    }
  }

  // --- Idle Tab: Friend Assist (independent 4th replay slot) ---
  fun toggleFriendAssist(friendId: String) {
    _uiState.update { state ->
      val nextId = if (state.selectedFriendAssistId == friendId) null else friendId
      val friend = state.friendAssists.firstOrNull { it.friendId == friendId }
      state.copy(
        selectedFriendAssistId = nextId,
        statusMessage = if (nextId != null && friend != null) {
          "${friend.playerHandle} slotted as temporary 4th replay assist"
        } else {
          "Friend assist slot cleared (3-character core team unchanged)"
        },
      )
    }
  }

  // --- Idle Tab: Deterministic Gameplay-Funded Shop (zero microtransactions) ---
  fun purchaseShopItem(listingId: String) {
    purchaseShopItemWithToken(listingId = listingId, transactionToken = null)
  }

  fun purchaseShopItemWithToken(listingId: String, transactionToken: String?): Boolean {
    var succeeded = false
    updateState(persistChanges = true) { state ->
      val listing = state.shopListings.firstOrNull { it.id == listingId }
      val result = ShopTransactionEngine.executePurchase(
        listing = listing,
        snapshot = ShopTransactionSnapshot(
          wallet = state.wallet,
          essenceInventory = state.essenceInventory,
          materialInventory = state.materialInventory,
          heldItemInventory = state.heldItemInventory,
          characters = state.characters,
          purchasedShopListingIds = state.purchasedShopListingIds,
          processedTransactionTokens = state.processedShopTransactionTokens,
        ),
        transactionToken = transactionToken,
      )

      when (result) {
        is ShopPurchaseResult.Rejected -> {
          state.copy(statusMessage = result.reason)
        }
        is ShopPurchaseResult.Success -> {
          succeeded = true
          var updatedChars = state.characters
          val nextAssignments = state.idleAssignments.toMutableMap()
          val safeNow = clockMillis().coerceAtLeast(1L)
          val unlockedId = result.unlockedCharacterId
          if (unlockedId != null) {
            updatedChars = updatedChars.map {
              if (it.id == unlockedId) it.copy(isUnlocked = true) else it
            }
            val unlockedHero = updatedChars.firstOrNull { it.id == unlockedId }
            if (unlockedHero != null && !nextAssignments.containsKey(unlockedId)) {
              val assigned = IdleOperationsEngine.assignCharacter(
                character = unlockedHero,
                currentAssignment = null,
                regionId = IdleOperationsCatalog.REGION_EMERALD_VANGUARD,
                category = IdleOperationsCatalog.profileFor(unlockedId).specialtyCategory,
                essenceColor = ChaosEmeraldColor.WHITE,
                nowMillis = safeNow,
              )
              if (assigned is IdleAssignResult.Assigned) {
                nextAssignments[unlockedId] = assigned.updatedAssignment.copy(
                  accumulatedCarryRings = 24,
                  accumulatedCarryShards = 1,
                )
              }
            }
          }
          val catalogById = state.heldEquipmentCatalog.associateBy { it.id }

          state.copy(
            wallet = result.updatedWallet,
            characters = updatedChars,
            idleAssignments = nextAssignments,
            idleEvaluationEpochMillis = safeNow,
            idleBanners = syncIdleBanners(
              characters = updatedChars,
              assignments = nextAssignments,
              equippedByCharacter = state.equippedItemByCharacter,
              catalogById = catalogById,
              nowMillis = safeNow,
            ),
            essenceInventory = result.updatedEssenceInventory,
            materialInventory = result.updatedMaterialInventory,
            heldItemInventory = result.updatedHeldItemInventory,
            purchasedShopListingIds = result.updatedPurchasedListingIds,
            processedShopTransactionTokens = result.updatedProcessedTokens,
            shopListings = ShopTransactionEngine.resolveEffectiveListings(
              catalog = state.shopListings,
              purchasedShopListingIds = result.updatedPurchasedListingIds,
              heldItemInventory = result.updatedHeldItemInventory,
              characters = updatedChars,
            ),
            statusMessage = result.summaryMessage,
          )
        }
      }
    }
    return succeeded
  }

  // --- Character Progression, Essence Leveling, Held Equipment, Move Upgrades & Five Passives ---
  fun selectProgressionEssenceColor(characterId: String, color: ChaosEmeraldColor) {
    _uiState.update { state ->
      state.copy(selectedEssenceByCharacter = state.selectedEssenceByCharacter + (characterId to color))
    }
  }

  fun levelUpCharacterWithEssence(
    characterId: String,
    color: ChaosEmeraldColor = _uiState.value.selectedEssenceColorFor(characterId),
  ) {
    levelUpCharacterWithEssenceWithToken(characterId = characterId, color = color, transactionToken = null)
  }

  fun levelUpCharacterWithEssenceWithToken(
    characterId: String,
    color: ChaosEmeraldColor = _uiState.value.selectedEssenceColorFor(characterId),
    transactionToken: String?,
  ): Boolean {
    var succeeded = false
    updateState(persistChanges = true) { state ->
      val normalizedToken = transactionToken?.trim()?.takeIf { it.isNotEmpty() }
      if (normalizedToken != null && normalizedToken in state.processedUpgradeTokens) {
        return@updateState state.copy(statusMessage = "Upgrade transaction already processed.")
      }
      val hero = state.characterById(characterId) ?: return@updateState state
      val cfg = state.progressionConfigs[characterId] ?: return@updateState state
      val prog = state.progressionStates[characterId] ?: return@updateState state
      when (
        val result = EssenceProgressionEngine.levelUpWithEssence(
          config = cfg,
          state = prog,
          affinity = hero.affinity,
          chosenColor = color,
          essenceInventory = state.essenceInventory,
        )
      ) {
        is EssenceSpendResult.Success -> {
          succeeded = true
          val safeNow = clockMillis().coerceAtLeast(1L)
          val updatedChars = state.characters.map { ch ->
            if (ch.id == characterId) ch.copy(level = result.newLevel) else ch
          }
          val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
          val resonanceNote = if (result.wasPreferredAffinity) " · Affinity Resonance (-1 cost)!" else ""
          val nextUpgradeTokens = if (normalizedToken != null) {
            (state.processedUpgradeTokens + normalizedToken).toList().takeLast(MAX_STORED_CLAIM_TOKENS).toSet()
          } else {
            state.processedUpgradeTokens
          }
          state.copy(
            characters = updatedChars,
            idleBanners = syncIdleBanners(
              characters = updatedChars,
              assignments = state.idleAssignments,
              equippedByCharacter = state.equippedItemByCharacter,
              catalogById = catalogById,
              nowMillis = safeNow,
            ),
            progressionStates = state.progressionStates + (characterId to result.updatedState),
            essenceInventory = result.updatedEssenceInventory,
            processedUpgradeTokens = nextUpgradeTokens,
            statusMessage = "Lv.${result.newLevel} reached using ${result.amountSpent} ${result.spentColor.colorName} Essence$resonanceNote",
          )
        }
        is EssenceSpendResult.InsufficientEssence -> state.copy(
          statusMessage = "Need ${result.required} ${result.color.colorName} Essence (have ${result.owned}).",
        )
        is EssenceSpendResult.MaxLevelReached -> state.copy(
          statusMessage = "Already at max Level ${result.maxLevel}.",
        )
      }
    }
    return succeeded
  }

  fun equipHeldItem(characterId: String, itemId: String) {
    updateState(persistChanges = true) { state ->
      val hero = state.characterById(characterId) ?: return@updateState state
      val catalogById = state.allEquippableCatalogById()
      val effectiveInventory = state.allEquippableInventoryCounts()
      val previousJewelry = state.equippedJewelryFor(characterId)
      val incomingJewelry = state.jewelryById(itemId)
      when (
        val result = EquipmentEngine.equipItem(
          character = hero,
          itemId = itemId,
          catalogById = catalogById,
          heldItemInventory = effectiveInventory,
          equippedByCharacter = state.equippedItemByCharacter,
        )
      ) {
        is EquipHeldItemResult.Equipped -> {
          val interactionNote = result.activeInteraction?.let { " · ${it.summaryTitle} active!" } ?: ""
          val chaosMoveNote = when {
            incomingJewelry != null -> {
              val moveName = ChaosMoveRegistry.findById(incomingJewelry.chaosMoveId)?.name ?: incomingJewelry.chaosMoveId
              " · Chaos Move '$moveName' now available"
            }
            previousJewelry != null -> {
              val oldMoveName = ChaosMoveRegistry.findById(previousJewelry.chaosMoveId)?.name ?: previousJewelry.chaosMoveId
              " · Chaos Move '$oldMoveName' unavailable"
            }
            else -> ""
          }
          val replacedNote = result.replacedItemId?.let { prevId ->
            val prevName = catalogById[prevId]?.name ?: prevId
            " ($prevName returned to bag)"
          }.orEmpty()
          state.copy(
            equippedItemByCharacter = result.updatedEquippedByCharacter,
            statusMessage = "Equipped ${result.item.name} on ${hero.displayName}$replacedNote$interactionNote$chaosMoveNote",
          )
        }
        is EquipHeldItemResult.Rejected -> state.copy(statusMessage = result.reason)
      }
    }
  }

  fun unequipHeldItem(characterId: String) {
    updateState(persistChanges = true) { state ->
      val hero = state.characterById(characterId) ?: return@updateState state
      val removedJewelry = state.equippedJewelryFor(characterId)
      when (val result = EquipmentEngine.unequipItem(characterId, state.equippedItemByCharacter)) {
        is UnequipHeldItemResult.Unequipped -> {
          val removedName = state.heldItemById(result.removedItemId)?.name ?: result.removedItemId
          val chaosMoveRemovedNote = removedJewelry?.let { j ->
            val moveName = ChaosMoveRegistry.findById(j.chaosMoveId)?.name ?: j.chaosMoveId
            " Chaos Move '$moveName' is no longer available."
          }.orEmpty()
          state.copy(
            equippedItemByCharacter = result.updatedEquippedByCharacter,
            statusMessage = "Unequipped $removedName from ${hero.displayName} (kept in inventory).$chaosMoveRemovedNote",
          )
        }
        is UnequipHeldItemResult.NothingEquipped -> state.copy(
          statusMessage = "${hero.displayName} has no held equipment to unequip.",
        )
      }
    }
  }

  /**
   * Adds an individual player-owned [ChaosJewelryItem] instance to persistent inventory.
   * Rejects enemy-only items and duplicate item IDs.
   */
  fun acquireChaosJewelry(item: ChaosJewelryItem): Boolean {
    if (item.isEnemyOnly) return false
    var added = false
    updateState(persistChanges = true) { state ->
      if (state.chaosJewelryInventory.any { it.id == item.id }) {
        return@updateState state
      }
      added = true
      state.copy(
        chaosJewelryInventory = state.chaosJewelryInventory + item,
        statusMessage = "Acquired ${item.rarity.displayName} Chaos Jewelry: ${item.name}!",
      )
    }
    return added
  }

  /**
   * Independently levels up one owned [ChaosJewelryItem] by +1 (max Level 20) using existing
   * Gold Rings and Chaos Shards without modifying affix identities or unlock levels.
   */
  fun levelUpChaosJewelry(
    jewelryId: String,
    transactionToken: String? = null,
  ): Boolean {
    var leveled = false
    updateState(persistChanges = true) { state ->
      val currentItem = state.jewelryById(jewelryId) ?: return@updateState state
      when (
        val result = ChaosJewelryEngine.levelUpItem(
          item = currentItem,
          wallet = state.wallet,
          transactionToken = transactionToken,
          processedTokens = state.processedJewelryUpgradeTokens,
        )
      ) {
        is ChaosJewelryLevelUpResult.LeveledUp -> {
          leveled = true
          val updatedInventory = state.chaosJewelryInventory.map { existing ->
            if (existing.id == jewelryId) result.updatedItem else existing
          }
          val nextTokens = if (transactionToken != null) {
            (state.processedJewelryUpgradeTokens + transactionToken).toList().takeLast(MAX_STORED_CLAIM_TOKENS).toSet()
          } else {
            state.processedJewelryUpgradeTokens
          }
          val unlockNote = when (result.newlyUnlockedAffixSlot) {
            1 -> " · Affix 1 unlocked!"
            2 -> " · Affix 2 unlocked!"
            else -> ""
          }
          state.copy(
            wallet = result.updatedWallet,
            chaosJewelryInventory = updatedInventory,
            processedJewelryUpgradeTokens = nextTokens,
            statusMessage = "${result.updatedItem.name} reached Lv.${result.updatedItem.level}/${result.updatedItem.maxLevel}$unlockNote",
          )
        }
        is ChaosJewelryLevelUpResult.MaxLevelReached -> state.copy(
          statusMessage = "${currentItem.name} is already at Max Level ${result.maxLevel}.",
        )
        is ChaosJewelryLevelUpResult.InsufficientRings -> state.copy(
          statusMessage = "Need ${result.required} Gold Rings to level ${currentItem.name} (have ${result.owned}).",
        )
        is ChaosJewelryLevelUpResult.InsufficientShards -> state.copy(
          statusMessage = "Need ${result.required} Chaos Shards to level ${currentItem.name} (have ${result.owned}).",
        )
        is ChaosJewelryLevelUpResult.DuplicateTransaction -> state
      }
    }
    return leveled
  }

  /**
   * Idempotent first-clear reward transaction for the Old Kingdom Final Temple Puzzle.
   * Awards ONE randomized Ancient Chaos Jewelry item across all 5 types on first completion,
   * persists it immediately, and never rerolls or duplicates on reopen, reload, or replay.
   */
  fun completeOldKingdomFinalTemplePuzzle(
    nowEpochMillis: Long = System.currentTimeMillis(),
    transactionId: String = "tx_old_kingdom_first_clear_$nowEpochMillis",
    random: kotlin.random.Random = kotlin.random.Random.Default,
  ): OldKingdomFirstClearRewardResult {
    var outcome: OldKingdomFirstClearRewardResult = OldKingdomFirstClearRewardResult.AlreadyClaimed(
      existingRewardItem = null,
      currentRewardState = _uiState.value.oldKingdomRewardState,
    )
    updateState(persistChanges = true) { state ->
      val result = OldKingdomRewardEngine.claimFinalTempleFirstClearReward(
        currentRewardState = state.oldKingdomRewardState,
        currentJewelryInventory = state.chaosJewelryInventory,
        nowEpochMillis = nowEpochMillis,
        transactionId = transactionId,
        random = random,
      )
      outcome = result
      when (result) {
        is OldKingdomFirstClearRewardResult.NewlyGranted -> state.copy(
          chaosJewelryInventory = result.updatedJewelryInventory,
          oldKingdomRewardState = result.updatedRewardState,
          statusMessage = "Old Kingdom Treasure Earned: ${result.rewardItem.name} (Ancient ${result.rewardItem.type.displayName})!",
        )
        is OldKingdomFirstClearRewardResult.AlreadyClaimed -> state.copy(
          statusMessage = result.existingRewardItem?.let {
            "Old Kingdom first-clear treasure already claimed: ${it.name}."
          } ?: "Old Kingdom first-clear treasure already claimed.",
        )
      }
    }
    return outcome
  }

  /**
   * Idempotently grants Chaos Emerald Essence and/or non-consumable Held Equipment from
   * verified gameplay milestones while protecting one-time grants against duplicate redemption.
   */
  fun grantGameplayRewards(grant: GameplayRewardGrant): Boolean {
    var granted = false
    updateState(persistChanges = true) { state ->
      if (!grant.isRepeatable && grant.grantId in state.acquiredGrantIds) {
        return@updateState state
      }
      granted = true
      val nextEssence = state.essenceInventory.toMutableMap()
      grant.essenceRewards.forEach { (color, qty) ->
        if (qty > 0) nextEssence[color] = (nextEssence[color] ?: 0) + qty
      }
      val nextHeld = state.heldItemInventory.toMutableMap()
      grant.heldItemRewards.forEach { (itemId, qty) ->
        if (qty > 0 && state.heldItemById(itemId)?.isConsumable == false) {
          val current = nextHeld[itemId] ?: 0
          nextHeld[itemId] = maxOf(current, 1)
        }
      }
      val nextGrants = if (grant.isRepeatable) state.acquiredGrantIds else state.acquiredGrantIds + grant.grantId
      state.copy(
        essenceInventory = nextEssence,
        heldItemInventory = nextHeld,
        shopListings = ShopTransactionEngine.resolveEffectiveListings(
          catalog = state.shopListings,
          purchasedShopListingIds = state.purchasedShopListingIds,
          heldItemInventory = nextHeld,
          characters = state.characters,
        ),
        acquiredGrantIds = nextGrants,
        statusMessage = "Earned ${grant.title} rewards!",
      )
    }
    return granted
  }

  fun levelUpCharacterProgression(characterId: String, levels: Int = 1) {
    updateState(persistChanges = true) { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@updateState state
      val prog = state.progressionStates[characterId] ?: return@updateState state
      if (prog.level >= cfg.maxLevel) {
        return@updateState state.copy(statusMessage = "Already at max Level ${cfg.maxLevel}.")
      }
      val safeNow = clockMillis().coerceAtLeast(1L)
      val nextProg = CharacterProgressionEngine.levelUpCharacter(cfg, prog, levels)
      val updatedChars = state.characters.map { ch ->
        if (ch.id == characterId) ch.copy(level = nextProg.level) else ch
      }
      val catalogById = state.heldEquipmentCatalog.associateBy { it.id }
      state.copy(
        characters = updatedChars,
        idleBanners = syncIdleBanners(
          characters = updatedChars,
          assignments = state.idleAssignments,
          equippedByCharacter = state.equippedItemByCharacter,
          catalogById = catalogById,
          nowMillis = safeNow,
        ),
        progressionStates = state.progressionStates + (characterId to nextProg),
        statusMessage = "Advanced to Lv.${nextProg.level} / ${cfg.maxLevel} (moves stay independent)",
      )
    }
  }

  fun upgradeCharacterMove(characterId: String, slot: MoveSlot) {
    updateState(persistChanges = true) { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@updateState state
      val prog = state.progressionStates[characterId] ?: return@updateState state
      when (
        val result = CharacterProgressionEngine.upgradeMove(
          config = cfg,
          state = prog,
          slot = slot,
          materialInventory = state.materialInventory,
          availableGoldRings = state.wallet.goldRings,
        )
      ) {
        is MoveUpgradeResult.Success -> state.copy(
          wallet = state.wallet.copy(goldRings = result.remainingGoldRings),
          materialInventory = result.updatedMaterials,
          progressionStates = state.progressionStates + (characterId to result.updatedState),
          statusMessage = "${slot.label} upgraded to Lv.${result.newUpgradeLevel}!",
        )
        is MoveUpgradeResult.InsufficientMaterials -> {
          val matName = state.materialById(result.missingMaterialId)?.shortLabel ?: result.missingMaterialId
          state.copy(statusMessage = "Need ${result.required} $matName (have ${result.owned}).")
        }
        is MoveUpgradeResult.InsufficientRings -> {
          state.copy(statusMessage = "Need ${result.required} Coins (have ${result.owned}).")
        }
        is MoveUpgradeResult.MaxLevelReached -> {
          state.copy(statusMessage = "${slot.label} reached configured cap Lv.${result.maxLevel}.")
        }
      }
    }
  }

  fun selectMovePassive(characterId: String, slot: MoveSlot, passiveId: String) {
    updateState(persistChanges = true) { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@updateState state
      val prog = state.progressionStates[characterId] ?: return@updateState state
      when (
        val result = CharacterProgressionEngine.switchPassive(
          config = cfg,
          state = prog,
          slot = slot,
          passiveId = passiveId,
          isInBattle = state.isInBattle,
        )
      ) {
        is PassiveSwitchResult.Success -> state.copy(
          progressionStates = state.progressionStates + (characterId to result.updatedState),
          statusMessage = "${slot.shortLabel} passive switched (free · no cooldown).",
        )
        is PassiveSwitchResult.BlockedInBattle -> state.copy(
          statusMessage = result.reason,
        )
        is PassiveSwitchResult.InvalidPassive -> state.copy(
          statusMessage = result.reason,
        )
      }
    }
  }

  fun claimMissionReward(bundleId: String) {
    updateState(persistChanges = true) { state ->
      if (bundleId in state.claimedMissionRewardIds) return@updateState state
      val bundle = state.missionRewardBundles.firstOrNull { it.id == bundleId } ?: return@updateState state
      val nextMaterials = state.materialInventory.toMutableMap()
      bundle.materialRewards.forEach { (matId, qty) ->
        nextMaterials[matId] = (nextMaterials[matId] ?: 0) + qty
      }
      val (essenceMap, heldMap) = ChaosEmeraldCatalog.missionEssenceAndItemRewards(bundleId)
      val nextEssence = state.essenceInventory.toMutableMap()
      essenceMap.forEach { (color, qty) ->
        if (qty > 0) nextEssence[color] = (nextEssence[color] ?: 0) + qty
      }
      val nextHeld = state.heldItemInventory.toMutableMap()
      val grantKey = "mission_grant_$bundleId"
      val nextGrants = state.acquiredGrantIds.toMutableSet()
      if (grantKey !in nextGrants) {
        heldMap.forEach { (itemId, qty) ->
          if (qty > 0 && state.heldItemById(itemId)?.isConsumable == false) {
            val current = nextHeld[itemId] ?: 0
            nextHeld[itemId] = maxOf(current, 1)
          }
        }
        nextGrants.add(grantKey)
      }
      state.copy(
        wallet = state.wallet.copy(
          goldRings = state.wallet.goldRings + bundle.goldRings,
          chaosShards = state.wallet.chaosShards + bundle.chaosShards,
        ),
        materialInventory = nextMaterials,
        essenceInventory = nextEssence,
        heldItemInventory = nextHeld,
        shopListings = ShopTransactionEngine.resolveEffectiveListings(
          catalog = state.shopListings,
          purchasedShopListingIds = state.purchasedShopListingIds,
          heldItemInventory = nextHeld,
          characters = state.characters,
        ),
        acquiredGrantIds = nextGrants,
        claimedMissionRewardIds = state.claimedMissionRewardIds + bundleId,
        statusMessage = "Claimed ${bundle.stageCode} reward: +${bundle.goldRings} Coins, materials & Chaos Essence.",
      )
    }
  }

  // --- Battle Flag & Revival Foundation ---
  fun setBattleState(inBattle: Boolean) {
    _uiState.update {
      it.copy(
        isInBattle = inBattle,
        statusMessage = if (inBattle) {
          "Battle active — move passive switching locked."
        } else {
          "Outside battle — move passives can be switched freely."
        },
      )
    }
  }

  fun simulateCharacterFallen(characterId: String) {
    _uiState.update { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@update state
      val prog = state.progressionStates[characterId] ?: return@update state
      val attrs = CharacterProgressionEngine.computeAttributes(cfg, prog.level)
      val fallen = CharacterProgressionEngine.markCharacterFallen(
        current = prog.inBattleRevival,
        maxHp = attrs.hp,
        fortitude = attrs.fortitude,
        revivalConfig = cfg.revivalConfig,
      )
      state.copy(
        progressionStates = state.progressionStates + (
          characterId to prog.copy(inBattleRevival = fallen)
        ),
        statusMessage = "${characterId} fallen — needs ${fallen.motivationRequired} Motivation to revive at 50% HP.",
      )
    }
  }

  fun applyMotivationAction(
    targetCharacterId: String,
    contributorCharacterId: String,
    motivationAmount: Int,
  ) {
    _uiState.update { state ->
      val cfg = state.progressionConfigs[targetCharacterId] ?: return@update state
      val prog = state.progressionStates[targetCharacterId] ?: return@update state
      when (
        val result = CharacterProgressionEngine.applyMotivation(
          state = prog.inBattleRevival,
          contributorCharacterId = contributorCharacterId,
          motivationAmount = motivationAmount,
          reviveHpFraction = cfg.revivalConfig.reviveHpFraction,
        )
      ) {
        is MotivationResult.ProgressAdded -> state.copy(
          progressionStates = state.progressionStates + (
            targetCharacterId to prog.copy(inBattleRevival = result.updatedState)
          ),
          statusMessage = "Motivation ${result.updatedState.motivationAccumulated}/${result.updatedState.motivationRequired} (turn used).",
        )
        is MotivationResult.Revived -> state.copy(
          progressionStates = state.progressionStates + (
            targetCharacterId to prog.copy(inBattleRevival = result.updatedState)
          ),
          statusMessage = "Revived at 50% HP (${result.revivedHp} HP)! Once per battle used.",
        )
        is MotivationResult.Rejected -> state.copy(statusMessage = result.reason)
      }
    }
  }

  fun finishBattleForCharacter(characterId: String) {
    _uiState.update { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@update state
      val prog = state.progressionStates[characterId] ?: return@update state
      val attrs = CharacterProgressionEngine.computeAttributes(cfg, prog.level)
      val nextPostBattle = if (prog.inBattleRevival.isFallen) {
        CharacterProgressionEngine.beginPostBattleRevival(attrs.fortitude, cfg.revivalConfig)
      } else {
        prog.postBattleRevival
      }
      state.copy(
        isInBattle = false,
        progressionStates = state.progressionStates + (
          characterId to prog.copy(postBattleRevival = nextPostBattle)
        ),
        statusMessage = if (nextPostBattle.isAwaitingRevival) {
          "Battle ended defeated — entered ${nextPostBattle.totalDurationSeconds}s post-battle revival timer."
        } else {
          "Battle ended — passives unlocked."
        },
      )
    }
  }

  fun advancePostBattleRevivalTimer(characterId: String, elapsedSeconds: Int) {
    _uiState.update { state ->
      val prog = state.progressionStates[characterId] ?: return@update state
      val nextTimer = CharacterProgressionEngine.advancePostBattleRevival(prog.postBattleRevival, elapsedSeconds)
      val nextInBattle = if (!nextTimer.isAwaitingRevival && prog.inBattleRevival.isFallen) {
        prog.inBattleRevival.copy(isFallen = false, currentHp = prog.inBattleRevival.maxHp)
      } else prog.inBattleRevival
      state.copy(
        progressionStates = state.progressionStates + (
          characterId to prog.copy(inBattleRevival = nextInBattle, postBattleRevival = nextTimer)
        ),
      )
    }
  }

  fun exportProgressionSnapshot(): SerializableProgressionSnapshot =
    CharacterProgressionEngine.exportSnapshot(
      states = _uiState.value.progressionStates,
      materialInventory = _uiState.value.materialInventory,
      claimedMissionRewardIds = _uiState.value.claimedMissionRewardIds,
    )

  fun exportPersistentMobiusState(): PersistentMobiusState = toPersistentState(_uiState.value)
}

class MobiusViewModelFactory(
  private val persistence: MobiusProgressionPersistence,
  private val repository: MobiusRepository = PlaceholderMobiusRepository(),
  private val clockMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    if (modelClass.isAssignableFrom(MobiusViewModel::class.java)) {
      return MobiusViewModel(
        repository = repository,
        persistence = persistence,
        clockMillis = clockMillis,
      ) as T
    }
    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
  }
}
