package com.example.data.placeholder

import com.example.R
import com.example.domain.model.AchievementCategory
import com.example.domain.model.AchievementEntry
import com.example.domain.model.BattlefieldSlotBlueprint
import com.example.domain.model.ChallengeEntry
import com.example.domain.model.CharacterArchetype
import com.example.domain.model.CustomizationSlot
import com.example.domain.model.EconomyWallet
import com.example.domain.model.EnemyPositionKind
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.ExplorationNode
import com.example.domain.model.ExplorationNodeType
import com.example.domain.model.FactionConcept
import com.example.domain.model.FriendAssistEntry
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleBannerState
import com.example.domain.model.PlaceholderVisualStyle
import com.example.domain.model.PlayerProfile
import com.example.domain.model.ProfileCustomizationOption
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.MissionRewardBundle
import com.example.domain.model.ShopListing
import com.example.domain.model.UpgradeMaterial
import com.example.domain.model.WorldZone

/**
 * Clean repository abstraction isolating UI & systems from content sources.
 * Can be backed by Room, Cloud Firestore, or versioned content packs later
 * without refactoring presentation layers.
 */
interface MobiusRepository {
  fun getInitialWallet(): EconomyWallet
  fun getCharacters(): List<HeroCharacter>
  fun getEnvironments(): List<EnvironmentBackdrop>
  fun getZones(): List<WorldZone>
  fun getInitialIdleBanners(): List<IdleBannerState>
  fun getFriendAssists(): List<FriendAssistEntry>
  fun getShopListings(): List<ShopListing>
  fun getInitialProfile(): PlayerProfile
  fun getAchievements(): List<AchievementEntry>
  fun getChallenges(): List<ChallengeEntry>
  fun getCustomizationOptions(): List<ProfileCustomizationOption>
  fun buildStandardEnemyFormationBlueprint(): List<BattlefieldSlotBlueprint>
  fun buildBossMultiPartBlueprint(): List<BattlefieldSlotBlueprint>
  fun getUpgradeMaterials(): List<UpgradeMaterial> = PlaceholderProgressionCatalog.getUpgradeMaterials()
  fun getInitialMaterialInventory(): Map<String, Int> = PlaceholderProgressionCatalog.getInitialMaterialInventory()
  fun getProgressionConfigs(): Map<String, CharacterProgressionConfig> = PlaceholderProgressionCatalog.getProgressionConfigs()
  fun getMissionRewardBundles(): List<MissionRewardBundle> = PlaceholderProgressionCatalog.getMissionRewardBundles()
}

/**
 * Clearly labeled placeholder dataset verifying architectural structure,
 * scalability, and navigation WITHOUT inventing finalized Sonic roster lore,
 * faction leadership, or definitive Mobius geography.
 */
class PlaceholderMobiusRepository : MobiusRepository {

  override fun getInitialWallet(): EconomyWallet = EconomyWallet(
    goldRings = 1480,
    chaosShards = 65,
  )

  override fun getEnvironments(): List<EnvironmentBackdrop> = listOf(
    EnvironmentBackdrop(
      id = "env_coast",
      code = "ENV-01",
      name = "Coastal Hills [Placeholder]",
      isUnlocked = true,
      backdropResId = R.drawable.img_env_coast_parallax,
      unlockZoneId = "zone_1",
      atmosphereLabel = "Daylight · High Visibility",
      rewardBiasLabel = "Balanced Rings (Placeholder)",
      accentColorHex = 0xFF29E3FF,
      groundTintHex = 0xFF2AF598,
    ),
    EnvironmentBackdrop(
      id = "env_ruins",
      code = "ENV-02",
      name = "Overgrown Ruins [Placeholder]",
      isUnlocked = true,
      backdropResId = R.drawable.img_env_ruins_parallax,
      unlockZoneId = "zone_2",
      atmosphereLabel = "Dusk · Ancient Monoliths",
      rewardBiasLabel = "Chaos Shard Bias (Placeholder)",
      accentColorHex = 0xFF2AF598,
      groundTintHex = 0xFF3DF5DF,
    ),
    EnvironmentBackdrop(
      id = "env_industrial",
      code = "ENV-03",
      name = "Industrial Coast [Placeholder]",
      isUnlocked = true,
      backdropResId = R.drawable.img_env_industrial_parallax,
      unlockZoneId = "zone_3",
      atmosphereLabel = "Sunset · Post-Conflict Sector",
      rewardBiasLabel = "Upgrade Material Bias (Placeholder)",
      accentColorHex = 0xFFFF9F43,
      groundTintHex = 0xFFFFC93C,
    ),
    EnvironmentBackdrop(
      id = "env_locked",
      code = "ENV-04",
      name = "Sealed Sector [Locked]",
      isUnlocked = false,
      backdropResId = R.drawable.img_env_ruins_parallax,
      unlockZoneId = "zone_4",
      atmosphereLabel = "Unlock via Zone 4 Completion",
      rewardBiasLabel = "TBD",
      accentColorHex = 0xFF9E7BFF,
      groundTintHex = 0xFF6B82A6,
    ),
  )

  override fun getCharacters(): List<HeroCharacter> = listOf(
    HeroCharacter(
      id = "hero_slot_01",
      codeLabel = "UNIT-01",
      displayName = "Runner A [Placeholder]",
      isUnlocked = true,
      level = 12,
      archetype = CharacterArchetype.SPEED_RUNNER,
      signatureTag = "Spin-Dash Slot (TBD)",
      traversalTag = "High-Speed",
      visualStyle = PlaceholderVisualStyle(
        primaryColorHex = 0xFF2B7FFF,
        secondaryColorHex = 0xFFF2D2B6,
        accentColorHex = 0xFF29E3FF,
        shoeColorHex = 0xFFFF4757,
        silhouetteTag = "Spiky",
        bobSpeedMultiplier = 1.15f,
      ),
    ),
    HeroCharacter(
      id = "hero_slot_02",
      codeLabel = "UNIT-02",
      displayName = "Aviator B [Placeholder]",
      isUnlocked = true,
      level = 10,
      archetype = CharacterArchetype.AERIAL_SUPPORT,
      signatureTag = "Flight Assist Slot (TBD)",
      traversalTag = "Flight",
      visualStyle = PlaceholderVisualStyle(
        primaryColorHex = 0xFFFFA502,
        secondaryColorHex = 0xFFFFF8E7,
        accentColorHex = 0xFFFFC93C,
        shoeColorHex = 0xFFFF4757,
        silhouetteTag = "Twin-Tail",
        bobSpeedMultiplier = 1.0f,
      ),
    ),
    HeroCharacter(
      id = "hero_slot_03",
      codeLabel = "UNIT-03",
      displayName = "Brawler C [Placeholder]",
      isUnlocked = true,
      level = 11,
      archetype = CharacterArchetype.POWER_VANGUARD,
      signatureTag = "Breaker Strike Slot (TBD)",
      traversalTag = "Wall-Break",
      visualStyle = PlaceholderVisualStyle(
        primaryColorHex = 0xFFFF4757,
        secondaryColorHex = 0xFFF2D2B6,
        accentColorHex = 0xFF2AF598,
        shoeColorHex = 0xFFFFC93C,
        silhouetteTag = "Heavy",
        bobSpeedMultiplier = 0.92f,
      ),
    ),
    HeroCharacter(
      id = "hero_slot_04",
      codeLabel = "UNIT-04",
      displayName = "Striker D [Placeholder]",
      isUnlocked = true,
      level = 8,
      archetype = CharacterArchetype.RECON_STRIKER,
      signatureTag = "Impact Arc Slot (TBD)",
      traversalTag = "Dash",
      visualStyle = PlaceholderVisualStyle(
        primaryColorHex = 0xFFFF6B9D,
        secondaryColorHex = 0xFFF2D2B6,
        accentColorHex = 0xFFFFA8C8,
        shoeColorHex = 0xFF29E3FF,
        silhouetteTag = "Agile",
        bobSpeedMultiplier = 1.05f,
      ),
    ),
    HeroCharacter(
      id = "hero_slot_05",
      codeLabel = "UNIT-05",
      displayName = "Tactician E [Placeholder]",
      isUnlocked = true,
      level = 7,
      archetype = CharacterArchetype.TECH_TACTICIAN,
      signatureTag = "Shield Pulse Slot (TBD)",
      traversalTag = "Hack",
      visualStyle = PlaceholderVisualStyle(
        primaryColorHex = 0xFF3DF5DF,
        secondaryColorHex = 0xFFE6FFF9,
        accentColorHex = 0xFF2AF598,
        shoeColorHex = 0xFF3E8BFF,
        silhouetteTag = "Tech",
        bobSpeedMultiplier = 0.96f,
      ),
    ),
    HeroCharacter(
      id = "hero_slot_06",
      codeLabel = "UNIT-06",
      displayName = "Mystic F [Locked]",
      isUnlocked = false,
      level = 1,
      archetype = CharacterArchetype.MYSTIC_CASTER,
      signatureTag = "Chaos Channel Slot (TBD)",
      traversalTag = "Chaos",
      visualStyle = PlaceholderVisualStyle(
        primaryColorHex = 0xFF9E7BFF,
        secondaryColorHex = 0xFFEBE4FF,
        accentColorHex = 0xFF29E3FF,
        shoeColorHex = 0xFFFFC93C,
        silhouetteTag = "Mystic",
        bobSpeedMultiplier = 1.0f,
      ),
      unlockRequirementLabel = "Unlock via Deterministic Shop or Zone Encounter (TBD)",
    ),
  )

  override fun getZones(): List<WorldZone> = listOf(
    WorldZone(
      id = "zone_1",
      zoneNumber = 1,
      label = "Zone 1 · Frontier Coast",
      subtitle = "Placeholder starting region (final name TBD)",
      isUnlocked = true,
      mapPositionX = 0.30f,
      mapPositionY = 0.42f,
      linkedEnvironmentId = "env_coast",
      factionConcept = FactionConcept.UNITED_RESISTANCE,
      completionPercent = 60,
      explorationNodes = listOf(
        ExplorationNode(
          id = "n_1_1",
          stableCode = "1-1",
          title = "Outpost Arrival [Placeholder]",
          type = ExplorationNodeType.STORY,
          gridCol = 0,
          gridRow = 1,
          connectedNodeIds = listOf("n_1_2", "n_1_s1"),
          isCompleted = true,
          isUnlocked = true,
          rewardPreview = "Rings + Env Unlock (TBD)",
          enemyFormationPreviewCount = 4,
        ),
        ExplorationNode(
          id = "n_1_2",
          stableCode = "1-2",
          title = "Coastal Watch [Placeholder]",
          type = ExplorationNodeType.COMBAT_CHALLENGE,
          gridCol = 1,
          gridRow = 1,
          connectedNodeIds = listOf("n_1_3", "n_1_b"),
          isCompleted = true,
          isUnlocked = true,
          rewardPreview = "Shards + Mastery (TBD)",
          enemyFormationPreviewCount = 8,
        ),
        ExplorationNode(
          id = "n_1_3",
          stableCode = "1-3",
          title = "High Ridge Path [Placeholder]",
          type = ExplorationNodeType.CHARACTER_UNLOCK,
          gridCol = 1,
          gridRow = 0,
          connectedNodeIds = listOf("n_1_4"),
          isCompleted = false,
          isUnlocked = true,
          requiredTraversalTag = "Flight",
          rewardPreview = "Roster Clue (TBD)",
          enemyFormationPreviewCount = 6,
        ),
        ExplorationNode(
          id = "n_1_s1",
          stableCode = "1-S1",
          title = "Hidden Grotto [Secret]",
          type = ExplorationNodeType.SECRET,
          gridCol = 0,
          gridRow = 2,
          connectedNodeIds = listOf("n_1_b"),
          isCompleted = false,
          isUnlocked = true,
          isHiddenSecret = true,
          isDiscovered = false,
          requiredTraversalTag = "Wall-Break",
          rewardPreview = "Hidden Cache (TBD)",
          enemyFormationPreviewCount = 3,
        ),
        ExplorationNode(
          id = "n_1_b",
          stableCode = "1-B",
          title = "Coast Sector Gate [Placeholder]",
          type = ExplorationNodeType.SPECIAL_REWARD,
          gridCol = 2,
          gridRow = 2,
          connectedNodeIds = listOf("n_1_4"),
          isCompleted = false,
          isUnlocked = true,
          rewardPreview = "Profile Frame (TBD)",
          enemyFormationPreviewCount = 5,
        ),
        ExplorationNode(
          id = "n_1_4",
          stableCode = "1-4",
          title = "Archway Boss [Placeholder]",
          type = ExplorationNodeType.BOSS,
          gridCol = 2,
          gridRow = 1,
          connectedNodeIds = emptyList(),
          isCompleted = false,
          isUnlocked = true,
          rewardPreview = "Zone 2 Access + Rings",
          enemyFormationPreviewCount = 1,
          isBossEncounter = true,
        ),
      ),
    ),
    WorldZone(
      id = "zone_2",
      zoneNumber = 2,
      label = "Zone 2 · Ancient Monoliths",
      subtitle = "Placeholder ruins sector (final name TBD)",
      isUnlocked = true,
      mapPositionX = 0.64f,
      mapPositionY = 0.35f,
      linkedEnvironmentId = "env_ruins",
      factionConcept = FactionConcept.CHAOS_MOVEMENT,
      completionPercent = 25,
      explorationNodes = listOf(
        ExplorationNode(
          id = "n_2_1",
          stableCode = "2-1",
          title = "Sanctuary Steps [Placeholder]",
          type = ExplorationNodeType.CINEMATIC,
          gridCol = 0,
          gridRow = 1,
          connectedNodeIds = listOf("n_2_2", "n_2_t"),
          isCompleted = true,
          isUnlocked = true,
          rewardPreview = "Story Entry (TBD)",
          enemyFormationPreviewCount = 0,
        ),
        ExplorationNode(
          id = "n_2_2",
          stableCode = "2-2",
          title = "Aqueduct Clash [Placeholder]",
          type = ExplorationNodeType.COMBAT_CHALLENGE,
          gridCol = 1,
          gridRow = 1,
          connectedNodeIds = listOf("n_2_3"),
          isCompleted = false,
          isUnlocked = true,
          rewardPreview = "8-Enemy Formation Test",
          enemyFormationPreviewCount = 8,
        ),
        ExplorationNode(
          id = "n_2_t",
          stableCode = "2-T",
          title = "Emerald Trial [Placeholder]",
          type = ExplorationNodeType.EMERALD_TRIAL,
          gridCol = 1,
          gridRow = 0,
          connectedNodeIds = listOf("n_2_3"),
          isCompleted = false,
          isUnlocked = true,
          requiredTraversalTag = "High-Speed",
          rewardPreview = "Chaos Shards (TBD)",
          enemyFormationPreviewCount = 6,
        ),
        ExplorationNode(
          id = "n_2_3",
          stableCode = "2-3",
          title = "Vault Guardian [Placeholder]",
          type = ExplorationNodeType.BOSS,
          gridCol = 2,
          gridRow = 1,
          connectedNodeIds = emptyList(),
          isCompleted = false,
          isUnlocked = false,
          rewardPreview = "Multi-Part Boss Blueprint",
          enemyFormationPreviewCount = 1,
          isBossEncounter = true,
        ),
      ),
    ),
    WorldZone(
      id = "zone_3",
      zoneNumber = 3,
      label = "Zone 3 · Industrial Coast",
      subtitle = "Post-Eggman facility concept (locked)",
      isUnlocked = false,
      mapPositionX = 0.56f,
      mapPositionY = 0.67f,
      linkedEnvironmentId = "env_industrial",
      factionConcept = FactionConcept.ROBOT_DOMINION,
      completionPercent = 0,
      explorationNodes = emptyList(),
    ),
    WorldZone(
      id = "zone_4",
      zoneNumber = 4,
      label = "Zone 4 · Contested Basin",
      subtitle = "Territory control concept (locked)",
      isUnlocked = false,
      mapPositionX = 0.28f,
      mapPositionY = 0.66f,
      linkedEnvironmentId = "env_locked",
      factionConcept = FactionConcept.WORLD_GOVERNMENT,
      completionPercent = 0,
      explorationNodes = emptyList(),
    ),
    WorldZone(
      id = "zone_orbital_locked",
      zoneNumber = 99,
      label = "Orbital Installation [Off-World]",
      subtitle = "Excluded from normal planetary route · Late unlock",
      isUnlocked = false,
      isOffWorld = true,
      mapPositionX = 0.80f,
      mapPositionY = 0.16f,
      linkedEnvironmentId = "env_industrial",
      factionConcept = FactionConcept.THE_UNKNOWN,
      completionPercent = 0,
      explorationNodes = emptyList(),
    ),
  )

  override fun getInitialIdleBanners(): List<IdleBannerState> = listOf(
    IdleBannerState(
      characterId = "hero_slot_01",
      assignedEnvironmentId = "env_coast",
      pendingRings = 120,
      pendingShards = 2,
      ringsPerHourPlaceholder = 48,
      shardsPerHourPlaceholder = 1,
      progressFraction = 0.72f,
    ),
    IdleBannerState(
      characterId = "hero_slot_02",
      assignedEnvironmentId = "env_ruins",
      pendingRings = 85,
      pendingShards = 3,
      ringsPerHourPlaceholder = 40,
      shardsPerHourPlaceholder = 2,
      progressFraction = 0.54f,
    ),
    IdleBannerState(
      characterId = "hero_slot_03",
      assignedEnvironmentId = "env_industrial",
      pendingRings = 110,
      pendingShards = 1,
      ringsPerHourPlaceholder = 44,
      shardsPerHourPlaceholder = 1,
      progressFraction = 0.86f,
    ),
    IdleBannerState(
      characterId = "hero_slot_04",
      assignedEnvironmentId = "env_coast",
      pendingRings = 50,
      pendingShards = 1,
      ringsPerHourPlaceholder = 32,
      shardsPerHourPlaceholder = 1,
      progressFraction = 0.35f,
    ),
    IdleBannerState(
      characterId = "hero_slot_05",
      assignedEnvironmentId = "env_ruins",
      pendingRings = 42,
      pendingShards = 2,
      ringsPerHourPlaceholder = 28,
      shardsPerHourPlaceholder = 2,
      progressFraction = 0.48f,
    ),
  )

  override fun getFriendAssists(): List<FriendAssistEntry> = listOf(
    FriendAssistEntry(
      friendId = "fr_01",
      playerHandle = "DemoAlly_01 [Placeholder]",
      accountLevel = 24,
      favoriteCharacterId = "hero_slot_01",
      powerRatingPlaceholder = 480,
      statusLabel = "Eligible for Replay Missions",
    ),
    FriendAssistEntry(
      friendId = "fr_02",
      playerHandle = "DemoAlly_02 [Placeholder]",
      accountLevel = 19,
      favoriteCharacterId = "hero_slot_03",
      powerRatingPlaceholder = 415,
      statusLabel = "Eligible for Replay Missions",
    ),
    FriendAssistEntry(
      friendId = "fr_03",
      playerHandle = "DemoAlly_03 [Placeholder]",
      accountLevel = 27,
      favoriteCharacterId = "hero_slot_05",
      powerRatingPlaceholder = 520,
      statusLabel = "Eligible for Replay Missions",
    ),
  )

  override fun getShopListings(): List<ShopListing> = listOf(
    ShopListing(
      id = "shop_01",
      title = "Kinetic Core ×5 [Placeholder]",
      description = "Move upgrade material earned strictly via gameplay Gold Rings.",
      category = ShopItemCategory.LEVELING_MATERIAL,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 250,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_KINETIC_CORE,
      rewardMaterialQuantity = 5,
    ),
    ShopListing(
      id = "shop_02",
      title = "Chaos Prism ×4 [Placeholder]",
      description = "Support & special move upgrade material earned via Chaos Shards.",
      category = ShopItemCategory.LEVELING_MATERIAL,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 15,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_CHAOS_PRISM,
      rewardMaterialQuantity = 4,
    ),
    ShopListing(
      id = "shop_05",
      title = "Ultimate Crest ×2 [Placeholder]",
      description = "Ultimate move upgrade material earned with gameplay Gold Rings (zero MTX).",
      category = ShopItemCategory.LEVELING_MATERIAL,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 320,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_TUNING_CREST,
      rewardMaterialQuantity = 2,
    ),
    ShopListing(
      id = "shop_03",
      title = "Unlock UNIT-06 [Placeholder]",
      description = "Deterministic unlock demonstrating non-gacha character acquisition.",
      category = ShopItemCategory.CHARACTER_UNLOCK,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 40,
    ),
    ShopListing(
      id = "shop_04",
      title = "Emerald Horizon Frame [Placeholder]",
      description = "In-game earned profile card frame cosmetic (zero microtransactions).",
      category = ShopItemCategory.PROFILE_COSMETIC,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 400,
    ),
  )

  override fun getInitialProfile(): PlayerProfile = PlayerProfile(
    playerName = "Mobius Explorer",
    accountLevel = 14,
    accountXpFraction = 0.62f,
    favoriteCharacterId = "hero_slot_02", // Deliberately different from slot 0 deployment to prove independence
    equippedBackgroundId = "bg_holo_cobalt",
    equippedPoseId = "pose_sprint",
    equippedFrameId = "frame_cyan_grid",
    equippedEffectId = "fx_ring_shimmer",
    equippedTitleId = "title_pioneer",
    equippedNameplateId = "plate_mobius",
    zonesDiscovered = 2,
    secretsFound = 0,
    battlesClearedPlaceholder = 12,
  )

  override fun getAchievements(): List<AchievementEntry> = listOf(
    AchievementEntry("ach_1", AchievementCategory.ADVENTURE, "First Footsteps [TBD]", "Enter Zone 1 placeholder map.", 1, 1, "100 Rings", true),
    AchievementEntry("ach_2", AchievementCategory.COLLECTION, "Growing Squad [TBD]", "Unlock 5 placeholder character slots.", 5, 5, "10 Shards", true),
    AchievementEntry("ach_3", AchievementCategory.COMBAT, "Swarm Breaker [TBD]", "Clear an 8-enemy encounter.", 0, 1, "Frame TBD", false),
    AchievementEntry("ach_4", AchievementCategory.MASTERY, "Triple Crown [TBD]", "Max score on 3 replay missions.", 1, 3, "Title TBD", false),
    AchievementEntry("ach_5", AchievementCategory.EXPLORATION, "Hidden Signal [TBD]", "Discover a secret grid node.", 0, 1, "Effect TBD", false),
    AchievementEntry("ach_6", AchievementCategory.SOCIAL, "Allied Assist [TBD]", "Borrow a Friend's favorite hero.", 0, 1, "150 Rings", false),
    AchievementEntry("ach_7", AchievementCategory.ENDGAME, "Orbital Horizon [TBD]", "Reach off-world endgame sectors.", 0, 1, "Nameplate TBD", false),
  )

  override fun getChallenges(): List<ChallengeEntry> = listOf(
    ChallengeEntry("chl_1", "Banner Architect [TBD]", "Assign 3 distinct environments across Idle Banners.", 3, 3, "5 Chaos Shards"),
    ChallengeEntry("chl_2", "Independent Identity [TBD]", "Keep Showcase, Combat Deployment, and Favorite distinct.", 1, 1, "120 Gold Rings"),
    ChallengeEntry("chl_3", "Pathfinder [TBD]", "Discover the hidden branch in Zone 1.", 0, 1, "15 Chaos Shards"),
  )

  override fun getCustomizationOptions(): List<ProfileCustomizationOption> = listOf(
    ProfileCustomizationOption("bg_holo_cobalt", CustomizationSlot.BACKGROUND, "Cobalt Grid", "Default", 0xFF29E3FF),
    ProfileCustomizationOption("bg_emerald_dusk", CustomizationSlot.BACKGROUND, "Emerald Dusk", "Zone 2 Reward", 0xFF2AF598),
    ProfileCustomizationOption("bg_amber_coast", CustomizationSlot.BACKGROUND, "Amber Coast", "Zone 3 Reward", 0xFFFF9F43),
    ProfileCustomizationOption("pose_sprint", CustomizationSlot.POSE, "Dynamic Sprint", "Default", 0xFF3E8BFF),
    ProfileCustomizationOption("pose_guard", CustomizationSlot.POSE, "Ready Stance", "Mastery TBD", 0xFFFFC93C),
    ProfileCustomizationOption("frame_cyan_grid", CustomizationSlot.FRAME, "Holo Cyan", "Default", 0xFF29E3FF),
    ProfileCustomizationOption("frame_gold_ring", CustomizationSlot.FRAME, "Golden Ring", "Shop / Play", 0xFFFFC93C),
    ProfileCustomizationOption("fx_ring_shimmer", CustomizationSlot.EFFECT, "Ring Shimmer", "Default", 0xFFFFC93C),
    ProfileCustomizationOption("fx_chaos_spark", CustomizationSlot.EFFECT, "Chaos Spark", "Trial TBD", 0xFF2AF598),
    ProfileCustomizationOption("title_pioneer", CustomizationSlot.TITLE, "Mobius Pioneer", "Default", 0xFF29E3FF),
    ProfileCustomizationOption("title_pathfinder", CustomizationSlot.TITLE, "Pathfinder", "Explore TBD", 0xFF2AF598),
    ProfileCustomizationOption("plate_mobius", CustomizationSlot.NAMEPLATE, "Standard Holo", "Default", 0xFF3E8BFF),
    ProfileCustomizationOption("plate_emerald", CustomizationSlot.NAMEPLATE, "Emerald Crest", "Endgame TBD", 0xFF2AF598),
  )

  /**
   * Demonstrates scalable battlefield supporting 8+ enemies simultaneously
   * across ground, flying, and large archetypes.
   */
  override fun buildStandardEnemyFormationBlueprint(): List<BattlefieldSlotBlueprint> = listOf(
    BattlefieldSlotBlueprint("e1", "Ground 1", EnemyPositionKind.GROUND, 0.56f, 0.66f, 0.9f),
    BattlefieldSlotBlueprint("e2", "Ground 2", EnemyPositionKind.GROUND, 0.66f, 0.72f, 0.95f),
    BattlefieldSlotBlueprint("e3", "Ground 3", EnemyPositionKind.GROUND, 0.76f, 0.67f, 0.9f),
    BattlefieldSlotBlueprint("e4", "Ground 4", EnemyPositionKind.GROUND, 0.87f, 0.74f, 0.95f),
    BattlefieldSlotBlueprint("e5", "Flying 1", EnemyPositionKind.FLYING, 0.61f, 0.36f, 0.85f),
    BattlefieldSlotBlueprint("e6", "Flying 2", EnemyPositionKind.FLYING, 0.74f, 0.30f, 0.85f),
    BattlefieldSlotBlueprint("e7", "Flying 3", EnemyPositionKind.FLYING, 0.86f, 0.39f, 0.85f),
    BattlefieldSlotBlueprint("e8", "Heavy Unit", EnemyPositionKind.LARGE, 0.80f, 0.54f, 1.45f),
  )

  /**
   * Demonstrates scalable multi-part boss encounter blueprint
   * with individually targetable components + reinforcements.
   */
  override fun buildBossMultiPartBlueprint(): List<BattlefieldSlotBlueprint> = listOf(
    BattlefieldSlotBlueprint("b_core", "Core Node", EnemyPositionKind.BOSS_CORE, 0.77f, 0.50f, 1.85f, isBossPart = true),
    BattlefieldSlotBlueprint("b_upper", "Upper Turret", EnemyPositionKind.BOSS_PART, 0.67f, 0.32f, 1.0f, isBossPart = true),
    BattlefieldSlotBlueprint("b_arm", "Forward Shield", EnemyPositionKind.BOSS_PART, 0.61f, 0.58f, 1.15f, isBossPart = true),
    BattlefieldSlotBlueprint("b_base", "Thruster Unit", EnemyPositionKind.BOSS_PART, 0.84f, 0.73f, 1.0f, isBossPart = true),
    BattlefieldSlotBlueprint("b_add1", "Escort Drone", EnemyPositionKind.FLYING, 0.55f, 0.28f, 0.75f, isBossPart = false),
  )
}
