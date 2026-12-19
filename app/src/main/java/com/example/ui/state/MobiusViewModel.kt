package com.example.ui.state

import androidx.lifecycle.ViewModel
import com.example.data.placeholder.MobiusRepository
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.data.placeholder.PlaceholderProgressionCatalog
import com.example.domain.model.AchievementEntry
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChallengeEntry
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState
import com.example.domain.model.CombatPreviewConfig
import com.example.domain.model.CustomizationSlot
import com.example.domain.model.EconomyWallet
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.FactionConcept
import com.example.domain.model.FriendAssistEntry
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleBannerState
import com.example.domain.model.IdleSubTab
import com.example.domain.model.MainTab
import com.example.domain.model.MissionRewardBundle
import com.example.domain.model.MoveSlot
import com.example.domain.model.PlayerProfile
import com.example.domain.model.ProfileCustomizationOption
import com.example.domain.model.SerializableProgressionSnapshot
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.ShopListing
import com.example.domain.model.ShowcaseMode
import com.example.domain.model.UpgradeMaterial
import com.example.domain.model.WorldZone
import com.example.domain.progression.CharacterProgressionEngine
import com.example.domain.progression.MotivationResult
import com.example.domain.progression.MoveUpgradeResult
import com.example.domain.progression.PassiveSwitchResult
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
  // Friend Assist — separate from the 3 permanent combat deployment slots
  val selectedFriendAssistId: String? = null,
  // Side-scrolling stage / combat architecture preview
  val combatPreview: CombatPreviewConfig? = null,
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
  fun attributesFor(id: String): AttributeSnapshot? {
    val cfg = progressionConfigs[id] ?: return null
    val st = progressionStates[id] ?: return null
    return CharacterProgressionEngine.computeAttributes(cfg, st.level)
  }
}

class MobiusViewModel(
  private val repository: MobiusRepository = PlaceholderMobiusRepository(),
) : ViewModel() {

  private val _uiState = MutableStateFlow(buildInitialState(repository))
  val uiState: StateFlow<MobiusUiState> = _uiState.asStateFlow()

  private companion object {
    fun buildInitialState(repo: MobiusRepository): MobiusUiState {
      val chars = repo.getCharacters()
      val configs = repo.getProgressionConfigs()
      val initialStates = chars.mapNotNull { ch ->
        configs[ch.id]?.let { cfg ->
          ch.id to CharacterProgressionEngine.createInitialState(cfg, ch.level)
        }
      }.toMap()
      return MobiusUiState(
        wallet = repo.getInitialWallet(),
        characters = chars,
        environments = repo.getEnvironments(),
        zones = repo.getZones(),
        idleBanners = repo.getInitialIdleBanners(),
        friendAssists = repo.getFriendAssists(),
        shopListings = repo.getShopListings(),
        profile = repo.getInitialProfile(),
        achievements = repo.getAchievements(),
        challenges = repo.getChallenges(),
        customizationOptions = repo.getCustomizationOptions(),
        upgradeMaterials = repo.getUpgradeMaterials(),
        materialInventory = repo.getInitialMaterialInventory(),
        progressionConfigs = configs,
        progressionStates = initialStates,
        missionRewardBundles = repo.getMissionRewardBundles(),
      )
    }

    fun idleRewardMaterialForEnvironment(envId: String): Pair<String, Int> = when (envId) {
      "env_ruins" -> PlaceholderProgressionCatalog.MAT_CHAOS_PRISM to 1
      "env_industrial" -> PlaceholderProgressionCatalog.MAT_TUNING_CREST to 1
      else -> PlaceholderProgressionCatalog.MAT_KINETIC_CORE to 2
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
    _uiState.update { state ->
      val targetChar = state.characters.firstOrNull { it.id == characterId && it.isUnlocked } ?: return@update state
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
    _uiState.update { state ->
      val target = state.characters.firstOrNull { it.id == characterId && it.isUnlocked } ?: return@update state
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
    _uiState.update {
      it.copy(
        selectedZoneId = zone.id,
        selectedNodeId = zone.explorationNodes.firstOrNull()?.id,
      )
    }
  }

  fun exitZoneGrid() {
    _uiState.update { it.copy(selectedZoneId = null, selectedNodeId = null) }
  }

  fun selectExplorationNode(nodeId: String) {
    _uiState.update { it.copy(selectedNodeId = nodeId) }
  }

  /**
   * Demonstrates how secret nodes transition from hidden to discovered
   * without changing stable stage numbering (1-1, 1-2, 1-3, etc.).
   */
  fun discoverSecretNodesInSelectedZone() {
    val activeZoneId = _uiState.value.selectedZoneId ?: return
    _uiState.update { state ->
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
      state.copy(
        zones = updatedZones,
        profile = state.profile.copy(secretsFound = state.profile.secretsFound + newlyFound),
        statusMessage = if (newlyFound > 0) {
          "Secret node discovered! Existing numbering unchanged."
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

  // --- Idle Tab: Banners ---
  fun assignBannerEnvironment(characterId: String, environmentId: String) {
    val env = _uiState.value.environments.firstOrNull { it.id == environmentId && it.isUnlocked } ?: return
    _uiState.update { state ->
      state.copy(
        idleBanners = state.idleBanners.map { banner ->
          if (banner.characterId == characterId) banner.copy(assignedEnvironmentId = env.id)
          else banner
        },
        statusMessage = "Idle banner environment switched to ${env.code}",
      )
    }
  }

  fun claimIdleBanner(characterId: String) {
    _uiState.update { state ->
      val banner = state.idleBanners.firstOrNull { it.characterId == characterId } ?: return@update state
      if (banner.pendingRings == 0 && banner.pendingShards == 0) return@update state
      val (matId, matQty) = idleRewardMaterialForEnvironment(banner.assignedEnvironmentId)
      val nextMaterials = state.materialInventory.toMutableMap().apply {
        this[matId] = (this[matId] ?: 0) + matQty
      }
      val matLabel = state.materialById(matId)?.shortLabel ?: matId
      val nextWallet = state.wallet.copy(
        goldRings = state.wallet.goldRings + banner.pendingRings,
        chaosShards = state.wallet.chaosShards + banner.pendingShards,
      )
      state.copy(
        wallet = nextWallet,
        materialInventory = nextMaterials,
        idleBanners = state.idleBanners.map {
          if (it.characterId == characterId) {
            it.copy(pendingRings = 0, pendingShards = 0, progressFraction = 0.08f)
          } else it
        },
        statusMessage = "Collected +${banner.pendingRings} Rings, +${banner.pendingShards} Shards & +$matQty $matLabel",
      )
    }
  }

  fun claimAllIdleBanners() {
    _uiState.update { state ->
      val claimable = state.idleBanners.filter { it.pendingRings > 0 || it.pendingShards > 0 }
      val rings = claimable.sumOf { it.pendingRings }
      val shards = claimable.sumOf { it.pendingShards }
      if (rings == 0 && shards == 0) return@update state
      val nextMaterials = state.materialInventory.toMutableMap()
      var totalMatCount = 0
      claimable.forEach { bn ->
        val (matId, matQty) = idleRewardMaterialForEnvironment(bn.assignedEnvironmentId)
        nextMaterials[matId] = (nextMaterials[matId] ?: 0) + matQty
        totalMatCount += matQty
      }
      state.copy(
        wallet = state.wallet.copy(
          goldRings = state.wallet.goldRings + rings,
          chaosShards = state.wallet.chaosShards + shards,
        ),
        materialInventory = nextMaterials,
        idleBanners = state.idleBanners.map {
          it.copy(pendingRings = 0, pendingShards = 0, progressFraction = 0.08f)
        },
        statusMessage = "Collected +$rings Rings, +$shards Shards & +$totalMatCount materials from banners",
      )
    }
  }

  /**
   * Leveling a character levels its linked Idle Banner, raises placeholder output,
   * and updates its attributes & point capacity (capped at Level 100).
   * Explicitly does NOT auto-max or modify move upgrade levels.
   */
  fun levelUpCharacterFromBanner(characterId: String) {
    val upgradeCost = 100
    _uiState.update { state ->
      val target = state.characters.firstOrNull { it.id == characterId } ?: return@update state
      val cfg = state.progressionConfigs[characterId]
      val maxLv = cfg?.maxLevel ?: CharacterProgressionConfig.MAX_CHARACTER_LEVEL
      if (target.level >= maxLv) {
        return@update state.copy(statusMessage = "${target.codeLabel} is already at max Level $maxLv.")
      }
      if (state.wallet.goldRings < upgradeCost) {
        return@update state.copy(statusMessage = "Need $upgradeCost Gold Rings (placeholder cost)")
      }
      val nextLevel = (target.level + 1).coerceAtMost(maxLv)
      val updatedChars = state.characters.map { ch ->
        if (ch.id == characterId) ch.copy(level = nextLevel) else ch
      }
      val updatedBanners = state.idleBanners.map { bn ->
        if (bn.characterId == characterId) {
          bn.copy(ringsPerHourPlaceholder = bn.ringsPerHourPlaceholder + 6)
        } else bn
      }
      val updatedProgression = state.progressionStates.toMutableMap()
      val existingProg = updatedProgression[characterId]
      if (cfg != null && existingProg != null) {
        updatedProgression[characterId] = CharacterProgressionEngine.levelUpCharacter(cfg, existingProg, 1)
      }
      state.copy(
        wallet = state.wallet.copy(goldRings = state.wallet.goldRings - upgradeCost),
        characters = updatedChars,
        idleBanners = updatedBanners,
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

  // --- Idle Tab: Deterministic Shop (zero microtransactions) ---
  fun purchaseShopItem(listingId: String) {
    _uiState.update { state ->
      val item = state.shopListings.firstOrNull { it.id == listingId && !it.isPurchased } ?: return@update state
      val affordable = when (item.currency) {
        ShopCurrency.GOLD_RINGS -> state.wallet.goldRings >= item.cost
        ShopCurrency.CHAOS_SHARDS -> state.wallet.chaosShards >= item.cost
      }
      if (!affordable) {
        val label = if (item.currency == ShopCurrency.GOLD_RINGS) "Gold Rings" else "Chaos Shards"
        return@update state.copy(statusMessage = "Not enough $label (earn via gameplay).")
      }

      val nextWallet = when (item.currency) {
        ShopCurrency.GOLD_RINGS -> state.wallet.copy(goldRings = state.wallet.goldRings - item.cost)
        ShopCurrency.CHAOS_SHARDS -> state.wallet.copy(chaosShards = state.wallet.chaosShards - item.cost)
      }

      var updatedChars = state.characters
      var updatedBanners = state.idleBanners
      val updatedMaterials = state.materialInventory.toMutableMap()
      if (item.category == ShopItemCategory.LEVELING_MATERIAL && item.rewardMaterialId != null && item.rewardMaterialQuantity > 0) {
        updatedMaterials[item.rewardMaterialId] =
          (updatedMaterials[item.rewardMaterialId] ?: 0) + item.rewardMaterialQuantity
      }
      if (item.category == ShopItemCategory.CHARACTER_UNLOCK) {
        updatedChars = updatedChars.map {
          if (it.id == "hero_slot_06") it.copy(isUnlocked = true) else it
        }
        if (updatedBanners.none { it.characterId == "hero_slot_06" }) {
          updatedBanners = updatedBanners + IdleBannerState(
            characterId = "hero_slot_06",
            assignedEnvironmentId = "env_ruins",
            pendingRings = 30,
            pendingShards = 1,
            ringsPerHourPlaceholder = 36,
            shardsPerHourPlaceholder = 2,
            progressFraction = 0.2f,
          )
        }
      }

      state.copy(
        wallet = nextWallet,
        characters = updatedChars,
        idleBanners = updatedBanners,
        materialInventory = updatedMaterials,
        shopListings = state.shopListings.map {
          if (it.id == item.id) it.copy(isPurchased = true) else it
        },
        statusMessage = if (item.category == ShopItemCategory.CHARACTER_UNLOCK) {
          "Unlocked UNIT-06 & added its full-size Idle Banner!"
        } else if (item.rewardMaterialId != null) {
          "Claimed ${item.title} into upgrade inventory."
        } else {
          "Claimed ${item.title} with earned currency."
        },
      )
    }
  }

  // --- Character Progression, Move Upgrades & Five Passives ---
  fun levelUpCharacterProgression(characterId: String, levels: Int = 1) {
    _uiState.update { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@update state
      val prog = state.progressionStates[characterId] ?: return@update state
      if (prog.level >= cfg.maxLevel) {
        return@update state.copy(statusMessage = "Already at max Level ${cfg.maxLevel}.")
      }
      val nextProg = CharacterProgressionEngine.levelUpCharacter(cfg, prog, levels)
      val updatedChars = state.characters.map { ch ->
        if (ch.id == characterId) ch.copy(level = nextProg.level) else ch
      }
      val updatedBanners = state.idleBanners.map { bn ->
        if (bn.characterId == characterId) {
          bn.copy(ringsPerHourPlaceholder = bn.ringsPerHourPlaceholder + (nextProg.level - prog.level) * 6)
        } else bn
      }
      state.copy(
        characters = updatedChars,
        idleBanners = updatedBanners,
        progressionStates = state.progressionStates + (characterId to nextProg),
        statusMessage = "Advanced to Lv.${nextProg.level} / ${cfg.maxLevel} (moves stay independent)",
      )
    }
  }

  fun upgradeCharacterMove(characterId: String, slot: MoveSlot) {
    _uiState.update { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@update state
      val prog = state.progressionStates[characterId] ?: return@update state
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
          state.copy(statusMessage = "Need ${result.required} Gold Rings (have ${result.owned}).")
        }
        is MoveUpgradeResult.MaxLevelReached -> {
          state.copy(statusMessage = "${slot.label} reached configured cap Lv.${result.maxLevel}.")
        }
      }
    }
  }

  fun selectMovePassive(characterId: String, slot: MoveSlot, passiveId: String) {
    _uiState.update { state ->
      val cfg = state.progressionConfigs[characterId] ?: return@update state
      val prog = state.progressionStates[characterId] ?: return@update state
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
    _uiState.update { state ->
      if (bundleId in state.claimedMissionRewardIds) return@update state
      val bundle = state.missionRewardBundles.firstOrNull { it.id == bundleId } ?: return@update state
      val nextMaterials = state.materialInventory.toMutableMap()
      bundle.materialRewards.forEach { (matId, qty) ->
        nextMaterials[matId] = (nextMaterials[matId] ?: 0) + qty
      }
      state.copy(
        wallet = state.wallet.copy(
          goldRings = state.wallet.goldRings + bundle.goldRings,
          chaosShards = state.wallet.chaosShards + bundle.chaosShards,
        ),
        materialInventory = nextMaterials,
        claimedMissionRewardIds = state.claimedMissionRewardIds + bundleId,
        statusMessage = "Claimed ${bundle.stageCode} reward: +${bundle.goldRings} Rings & upgrade materials.",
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
}
