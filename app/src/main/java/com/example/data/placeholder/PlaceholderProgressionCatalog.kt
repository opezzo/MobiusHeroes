package com.example.data.placeholder

import com.example.domain.model.AttributeGrowthConfig
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.MaterialSource
import com.example.domain.model.MissionRewardBundle
import com.example.domain.model.MoveDefinition
import com.example.domain.model.MoveEffectScaling
import com.example.domain.model.MoveEffectType
import com.example.domain.model.MovePassiveDefinition
import com.example.domain.model.MoveSlot
import com.example.domain.model.MoveTargetCategory
import com.example.domain.model.MoveUpgradeConfig
import com.example.domain.model.PointReserveConfig
import com.example.domain.model.RevivalConfig
import com.example.domain.model.UpgradeMaterial

/**
 * Clearly labeled placeholder progression catalog demonstrating scalability across a growing roster.
 * All stat curves, upgrade costs, caps, passive texts, Motivation thresholds, and revival timers
 * are intentionally tunable placeholders — NOT finalized Sonic roster balance or lore.
 */
object PlaceholderProgressionCatalog {

  const val MAT_KINETIC_CORE = "mat_kinetic_core"
  const val MAT_CHAOS_PRISM = "mat_chaos_prism"
  const val MAT_TUNING_CREST = "mat_tuning_crest"

  fun getUpgradeMaterials(): List<UpgradeMaterial> = listOf(
    UpgradeMaterial(
      id = MAT_KINETIC_CORE,
      name = "Kinetic Core [Placeholder]",
      shortLabel = "Core",
      description = "Configurable standard move upgrade material earned strictly through gameplay.",
      sources = listOf(MaterialSource.SHOP, MaterialSource.MISSION_REWARD, MaterialSource.IDLE_REWARD),
      accentColorHex = 0xFF0077FF,
    ),
    UpgradeMaterial(
      id = MAT_CHAOS_PRISM,
      name = "Chaos Prism [Placeholder]",
      shortLabel = "Prism",
      description = "Configurable special/support move upgrade material earned through gameplay.",
      sources = listOf(MaterialSource.SHOP, MaterialSource.MISSION_REWARD, MaterialSource.IDLE_REWARD),
      accentColorHex = 0xFF00B86B,
    ),
    UpgradeMaterial(
      id = MAT_TUNING_CREST,
      name = "Ultimate Crest [Placeholder]",
      shortLabel = "Crest",
      description = "Configurable ultimate move upgrade material earned in shops, missions, and idle runs.",
      sources = listOf(MaterialSource.SHOP, MaterialSource.MISSION_REWARD, MaterialSource.IDLE_REWARD),
      accentColorHex = 0xFFE89B00,
    ),
  )

  fun getInitialMaterialInventory(): Map<String, Int> = mapOf(
    MAT_KINETIC_CORE to 12,
    MAT_CHAOS_PRISM to 6,
    MAT_TUNING_CREST to 3,
  )

  fun getMissionRewardBundles(): List<MissionRewardBundle> = listOf(
    MissionRewardBundle(
      id = "mission_rw_1_1",
      stageCode = "1-1",
      title = "Outpost Arrival Supply [Placeholder]",
      goldRings = 180,
      chaosShards = 5,
      materialRewards = mapOf(MAT_KINETIC_CORE to 5, MAT_CHAOS_PRISM to 2),
    ),
    MissionRewardBundle(
      id = "mission_rw_1_2",
      stageCode = "1-2",
      title = "Coastal Watch Field Cache [Placeholder]",
      goldRings = 220,
      chaosShards = 8,
      materialRewards = mapOf(MAT_KINETIC_CORE to 4, MAT_TUNING_CREST to 2),
    ),
    MissionRewardBundle(
      id = "mission_rw_2_1",
      stageCode = "2-1",
      title = "Monolith Relay Pack [Placeholder]",
      goldRings = 260,
      chaosShards = 12,
      materialRewards = mapOf(MAT_CHAOS_PRISM to 4, MAT_TUNING_CREST to 1),
    ),
  )

  /**
   * Builds per-character configurable progression definitions for all 6 placeholder slots.
   * Each character preserves a distinct stat distribution, point economy, and 15 unique passive slots.
   */
  fun getProgressionConfigs(): Map<String, CharacterProgressionConfig> = listOf(
    buildRunnerA(),
    buildAviatorB(),
    buildBrawlerC(),
    buildStrikerD(),
    buildTacticianE(),
    buildMysticF(),
    buildShadow(),
  ).associateBy { it.characterId }

  private fun fiveUniquePassives(
    moveId: String,
    moveLabel: String,
    compatTags: List<String>,
  ): List<MovePassiveDefinition> = (0 until MoveDefinition.PASSIVES_PER_MOVE).map { idx ->
    val tag = compatTags[idx % compatTags.size]
    MovePassiveDefinition(
      id = "${moveId}_p${idx + 1}",
      moveId = moveId,
      slotIndex = idx,
      title = "$moveLabel Passive ${idx + 1} [TBD]",
      summary = "Configurable placeholder option ${idx + 1} tailored to $moveLabel ($tag).",
      compatibilityTag = tag,
      isPlaceholder = true,
    )
  }

  private fun standardUpgradeConfig(
    materialId: String,
    matCount: Int,
    ringCost: Int,
    maxLevel: Int? = null, // Intentionally configurable / undecided
  ) = MoveUpgradeConfig(
    maxUpgradeLevel = maxLevel,
    materialCostsPerLevel = mapOf(materialId to matCount),
    goldRingCostPerLevel = ringCost,
    costGrowthMultiplier = 1.25f,
    isConfigurablePlaceholder = true,
  )

  private fun buildRunnerA() = CharacterProgressionConfig(
    characterId = "hero_slot_01",
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 110, atk = 24, special = 16, def = 15, counter = 20,
        wisdom = 12, courage = 18, fortitude = 14,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 14, atk = 3, special = 2, def = 2, counter = 2,
        wisdom = 1, courage = 2, fortitude = 1,
      ),
      fortitudeToHpFactor = 4.0f,
      wisdomToSpecialFactor = 1.5f,
      wisdomToCounterFactor = 1.2f,
      courageToAtkFactor = 1.6f,
      courageToDefFactor = 1.0f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 8,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 10,
      recoveryPerRound = 2,
      critBonusPoints = 1,
      specialConditionBonusPoints = 1,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 60,
      fortitudeMotivationStep = 1.2f,
      basePostBattleSeconds = 180,
      fortitudeSecondsReductionStep = 2.0f,
      minPostBattleSeconds = 30,
    ),
    moves = listOf(
      MoveDefinition(
        id = "h01_m1",
        characterId = "hero_slot_01",
        slot = MoveSlot.STANDARD_1,
        name = "Momentum Strike [TBD]",
        description = "Single-enemy physical strike with self-reposition placeholder.",
        targetCategory = MoveTargetCategory.SINGLE_ENEMY,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("h01_m1_dmg", "Impact Damage", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 28f, 1.4f, 6f),
          MoveEffectScaling("h01_m1_repo", "Evade Window", MoveEffectType.REPOSITIONING, DefiningAttribute.WISDOM, 10f, 0.5f, 2f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_KINETIC_CORE, 2, 40),
        passives = fiveUniquePassives("h01_m1", "Momentum Strike", listOf("Offense", "Reposition", "Crit Bonus", "Point Refund", "Breaker")),
      ),
      MoveDefinition(
        id = "h01_m2",
        characterId = "hero_slot_01",
        slot = MoveSlot.STANDARD_2,
        name = "Vector Surge [TBD]",
        description = "Self-enhancement boost preparing the next offensive action.",
        targetCategory = MoveTargetCategory.SELF,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("h01_m2_buff", "Offense Boost", MoveEffectType.SELF_ENHANCEMENT, DefiningAttribute.COURAGE, 18f, 0.9f, 4f),
          MoveEffectScaling("h01_m2_pts", "Point Gain", MoveEffectType.POINT_MANIPULATION, DefiningAttribute.WISDOM, 1f, 0.05f, 0.25f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 50),
        passives = fiveUniquePassives("h01_m2", "Vector Surge", listOf("Buff", "Point Gen", "Cleanse", "Counter", "Guard")),
      ),
      MoveDefinition(
        id = "h01_ult",
        characterId = "hero_slot_01",
        slot = MoveSlot.ULTIMATE,
        name = "Overdrive Volley [TBD]",
        description = "Multi-enemy hybrid physical & special burst placeholder.",
        targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
        pointCost = 6,
        effects = listOf(
          MoveEffectScaling("h01_ult_phys", "Burst Damage", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 52f, 1.9f, 12f),
          MoveEffectScaling("h01_ult_spec", "Shockwave", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 30f, 1.2f, 8f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 1, 90),
        passives = fiveUniquePassives("h01_ult", "Overdrive Volley", listOf("Multi-Hit", "Shockwave", "Debuff", "Overflow", "Finisher")),
      ),
    ),
  )

  private fun buildAviatorB() = CharacterProgressionConfig(
    characterId = "hero_slot_02",
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 104, atk = 15, special = 24, def = 16, counter = 22,
        wisdom = 19, courage = 11, fortitude = 15,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 13, atk = 1, special = 3, def = 2, counter = 3,
        wisdom = 3, courage = 1, fortitude = 1,
      ),
      fortitudeToHpFactor = 3.8f,
      wisdomToSpecialFactor = 1.7f,
      wisdomToCounterFactor = 1.4f,
      courageToAtkFactor = 1.1f,
      courageToDefFactor = 1.1f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 10,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 8,
      recoveryPerRound = 3,
      critBonusPoints = 1,
      specialConditionBonusPoints = 2,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 55,
      fortitudeMotivationStep = 1.1f,
      basePostBattleSeconds = 170,
      fortitudeSecondsReductionStep = 2.2f,
      minPostBattleSeconds = 30,
    ),
    moves = listOf(
      MoveDefinition(
        id = "h02_m1",
        characterId = "hero_slot_02",
        slot = MoveSlot.STANDARD_1,
        name = "Field Patch [TBD]",
        description = "Single-ally healing & status cleanse placeholder.",
        targetCategory = MoveTargetCategory.SINGLE_ALLY,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("h02_m1_heal", "Restore HP", MoveEffectType.HEALING, DefiningAttribute.FORTITUDE, 36f, 1.8f, 9f),
          MoveEffectScaling("h02_m1_cln", "Cleanse Power", MoveEffectType.CLEANSE, DefiningAttribute.WISDOM, 1f, 0.04f, 0.2f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 40),
        passives = fiveUniquePassives("h02_m1", "Field Patch", listOf("Healing", "Cleanse", "Shield Overflow", "Point Aid", "Protect")),
      ),
      MoveDefinition(
        id = "h02_m2",
        characterId = "hero_slot_02",
        slot = MoveSlot.STANDARD_2,
        name = "Scan Pulse [TBD]",
        description = "Multi-enemy debuff & special damage placeholder.",
        targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("h02_m2_dmg", "Pulse Damage", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 26f, 1.4f, 6f),
          MoveEffectScaling("h02_m2_deb", "Sensor Debuff", MoveEffectType.DEBUFF, DefiningAttribute.WISDOM, 14f, 0.6f, 3f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_KINETIC_CORE, 2, 50),
        passives = fiveUniquePassives("h02_m2", "Scan Pulse", listOf("Debuff", "Special", "Mark", "Condition", "Team Buff")),
      ),
      MoveDefinition(
        id = "h02_ult",
        characterId = "hero_slot_02",
        slot = MoveSlot.ULTIMATE,
        name = "Aero Relay [TBD]",
        description = "Battlefield-wide ally barrier, point restoration & field shift placeholder.",
        targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
        pointCost = 6,
        effects = listOf(
          MoveEffectScaling("h02_ult_shd", "Team Barrier", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 48f, 1.9f, 11f),
          MoveEffectScaling("h02_ult_fld", "Field Control", MoveEffectType.BATTLEFIELD_MANIPULATION, DefiningAttribute.WISDOM, 22f, 1.1f, 5f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 1, 90),
        passives = fiveUniquePassives("h02_ult", "Aero Relay", listOf("Barrier", "Battlefield", "Point Relay", "Cleanse", "Haste-Free Utility")),
      ),
    ),
  )

  private fun buildBrawlerC() = CharacterProgressionConfig(
    characterId = "hero_slot_03",
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 138, atk = 26, special = 12, def = 24, counter = 16,
        wisdom = 10, courage = 20, fortitude = 22,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 18, atk = 3, special = 1, def = 3, counter = 2,
        wisdom = 1, courage = 3, fortitude = 3,
      ),
      fortitudeToHpFactor = 4.6f,
      wisdomToSpecialFactor = 1.2f,
      wisdomToCounterFactor = 1.3f,
      courageToAtkFactor = 1.7f,
      courageToDefFactor = 1.5f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 7,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 12,
      recoveryPerRound = 2,
      critBonusPoints = 1,
      specialConditionBonusPoints = 1,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 70,
      fortitudeMotivationStep = 1.4f,
      basePostBattleSeconds = 160,
      fortitudeSecondsReductionStep = 2.6f,
      minPostBattleSeconds = 25,
    ),
    moves = listOf(
      MoveDefinition(
        id = "h03_m1",
        characterId = "hero_slot_03",
        slot = MoveSlot.STANDARD_1,
        name = "Bastion Blow [TBD]",
        description = "Single-enemy heavy impact that also raises self guard.",
        targetCategory = MoveTargetCategory.SINGLE_ENEMY,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("h03_m1_dmg", "Heavy Damage", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 32f, 1.5f, 7f),
          MoveEffectScaling("h03_m1_shd", "Guard Shell", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 18f, 0.9f, 4f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_KINETIC_CORE, 2, 40),
        passives = fiveUniquePassives("h03_m1", "Bastion Blow", listOf("Offense", "Guard", "Armor Break", "Counter", "Stagger")),
      ),
      MoveDefinition(
        id = "h03_m2",
        characterId = "hero_slot_03",
        slot = MoveSlot.STANDARD_2,
        name = "Anchor Stance [TBD]",
        description = "Multiple-ally protection & taunt placeholder.",
        targetCategory = MoveTargetCategory.MULTIPLE_ALLIES,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("h03_m2_prt", "Cover Strength", MoveEffectType.PROTECTION, DefiningAttribute.FORTITUDE, 30f, 1.4f, 7f),
          MoveEffectScaling("h03_m2_buf", "Guard Buff", MoveEffectType.BUFF, DefiningAttribute.COURAGE, 16f, 0.8f, 3.5f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 50),
        passives = fiveUniquePassives("h03_m2", "Anchor Stance", listOf("Protection", "Counter", "Defend", "Fortify", "Cleanse")),
      ),
      MoveDefinition(
        id = "h03_ult",
        characterId = "hero_slot_03",
        slot = MoveSlot.ULTIMATE,
        name = "Quake Breaker [TBD]",
        description = "Battlefield-wide physical rupture & defense debuff placeholder.",
        targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
        pointCost = 5,
        effects = listOf(
          MoveEffectScaling("h03_ult_dmg", "Seismic Damage", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 58f, 2.0f, 13f),
          MoveEffectScaling("h03_ult_deb", "Armor Debuff", MoveEffectType.DEBUFF, DefiningAttribute.FORTITUDE, 20f, 0.8f, 4f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 1, 90),
        passives = fiveUniquePassives("h03_ult", "Quake Breaker", listOf("AOE Impact", "Debuff", "Breaker", "Fortitude", "Knockback")),
      ),
    ),
  )

  private fun buildStrikerD() = CharacterProgressionConfig(
    characterId = "hero_slot_04",
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 116, atk = 22, special = 18, def = 18, counter = 19,
        wisdom = 14, courage = 19, fortitude = 16,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 15, atk = 3, special = 2, def = 2, counter = 2,
        wisdom = 2, courage = 2, fortitude = 2,
      ),
      fortitudeToHpFactor = 4.1f,
      wisdomToSpecialFactor = 1.4f,
      wisdomToCounterFactor = 1.3f,
      courageToAtkFactor = 1.5f,
      courageToDefFactor = 1.2f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 8,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 10,
      recoveryPerRound = 2,
      critBonusPoints = 2,
      specialConditionBonusPoints = 1,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 58,
      fortitudeMotivationStep = 1.2f,
      basePostBattleSeconds = 175,
      fortitudeSecondsReductionStep = 2.1f,
      minPostBattleSeconds = 30,
    ),
    moves = listOf(
      MoveDefinition(
        id = "h04_m1",
        characterId = "hero_slot_04",
        slot = MoveSlot.STANDARD_1,
        name = "Arc Swing [TBD]",
        description = "Multiple-enemy physical sweep placeholder.",
        targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("h04_m1_dmg", "Sweep Damage", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 24f, 1.3f, 5.5f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_KINETIC_CORE, 2, 40),
        passives = fiveUniquePassives("h04_m1", "Arc Swing", listOf("Sweep", "Crit", "Point Gain", "Debuff", "Breaker")),
      ),
      MoveDefinition(
        id = "h04_m2",
        characterId = "hero_slot_04",
        slot = MoveSlot.STANDARD_2,
        name = "Rally Pulse [TBD]",
        description = "Multiple-ally morale buff & light heal placeholder.",
        targetCategory = MoveTargetCategory.MULTIPLE_ALLIES,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("h04_m2_heal", "Light Heal", MoveEffectType.HEALING, DefiningAttribute.FORTITUDE, 24f, 1.3f, 6f),
          MoveEffectScaling("h04_m2_buf", "Attack Buff", MoveEffectType.BUFF, DefiningAttribute.COURAGE, 14f, 0.8f, 3f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 50),
        passives = fiveUniquePassives("h04_m2", "Rally Pulse", listOf("Heal", "Buff", "Cleanse", "Shield", "Point Aid")),
      ),
      MoveDefinition(
        id = "h04_ult",
        characterId = "hero_slot_04",
        slot = MoveSlot.ULTIMATE,
        name = "Tempest Arc [TBD]",
        description = "High-impact single-enemy strike with ally Courage boost placeholder.",
        targetCategory = MoveTargetCategory.SINGLE_ENEMY,
        pointCost = 5,
        effects = listOf(
          MoveEffectScaling("h04_ult_dmg", "Finisher Damage", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 60f, 2.1f, 14f),
          MoveEffectScaling("h04_ult_buf", "Team Morale", MoveEffectType.BUFF, DefiningAttribute.FORTITUDE, 18f, 0.9f, 4f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 1, 90),
        passives = fiveUniquePassives("h04_ult", "Tempest Arc", listOf("Single Target", "Team Buff", "Status", "Crit", "Re-position")),
      ),
    ),
  )

  private fun buildTacticianE() = CharacterProgressionConfig(
    characterId = "hero_slot_05",
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 112, atk = 16, special = 25, def = 20, counter = 24,
        wisdom = 21, courage = 13, fortitude = 17,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 14, atk = 2, special = 3, def = 2, counter = 3,
        wisdom = 3, courage = 1, fortitude = 2,
      ),
      fortitudeToHpFactor = 4.0f,
      wisdomToSpecialFactor = 1.6f,
      wisdomToCounterFactor = 1.6f,
      courageToAtkFactor = 1.2f,
      courageToDefFactor = 1.3f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 9,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 9,
      recoveryPerRound = 3,
      critBonusPoints = 1,
      specialConditionBonusPoints = 2,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 62,
      fortitudeMotivationStep = 1.25f,
      basePostBattleSeconds = 168,
      fortitudeSecondsReductionStep = 2.3f,
      minPostBattleSeconds = 28,
    ),
    moves = listOf(
      MoveDefinition(
        id = "h05_m1",
        characterId = "hero_slot_05",
        slot = MoveSlot.STANDARD_1,
        name = "Tactical Bolt [TBD]",
        description = "Single-enemy special strike applying status effect placeholder.",
        targetCategory = MoveTargetCategory.SINGLE_ENEMY,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("h05_m1_dmg", "Special Damage", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 28f, 1.5f, 6.5f),
          MoveEffectScaling("h05_m1_sts", "Status Potency", MoveEffectType.STATUS_EFFECT, DefiningAttribute.WISDOM, 12f, 0.7f, 2.5f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_KINETIC_CORE, 2, 40),
        passives = fiveUniquePassives("h05_m1", "Tactical Bolt", listOf("Status", "Special", "Point Gain", "Debuff", "Pierce")),
      ),
      MoveDefinition(
        id = "h05_m2",
        characterId = "hero_slot_05",
        slot = MoveSlot.STANDARD_2,
        name = "Matrix Barrier [TBD]",
        description = "Single-ally shield, cleanse & point transfer placeholder.",
        targetCategory = MoveTargetCategory.SINGLE_ALLY,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("h05_m2_shd", "Barrier", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 34f, 1.6f, 8f),
          MoveEffectScaling("h05_m2_pts", "Point Boost", MoveEffectType.POINT_MANIPULATION, DefiningAttribute.WISDOM, 1f, 0.05f, 0.25f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 50),
        passives = fiveUniquePassives("h05_m2", "Matrix Barrier", listOf("Shield", "Cleanse", "Point Transfer", "Counter", "Guard")),
      ),
      MoveDefinition(
        id = "h05_ult",
        characterId = "hero_slot_05",
        slot = MoveSlot.ULTIMATE,
        name = "Override Grid [TBD]",
        description = "Battlefield-wide enemy disruption & ally protection placeholder.",
        targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
        pointCost = 6,
        effects = listOf(
          MoveEffectScaling("h05_ult_fld", "Grid Control", MoveEffectType.BATTLEFIELD_MANIPULATION, DefiningAttribute.WISDOM, 38f, 1.6f, 8f),
          MoveEffectScaling("h05_ult_deb", "System Debuff", MoveEffectType.DEBUFF, DefiningAttribute.WISDOM, 26f, 1.2f, 5f),
          MoveEffectScaling("h05_ult_shd", "Safety Shell", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 24f, 1.1f, 6f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 1, 90),
        passives = fiveUniquePassives("h05_ult", "Override Grid", listOf("Control", "Debuff", "Protection", "Point Drain", "Status")),
      ),
    ),
  )

  private fun buildMysticF() = CharacterProgressionConfig(
    characterId = "hero_slot_06",
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 108, atk = 17, special = 28, def = 16, counter = 23,
        wisdom = 22, courage = 14, fortitude = 16,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 13, atk = 2, special = 4, def = 2, counter = 3,
        wisdom = 3, courage = 1, fortitude = 2,
      ),
      fortitudeToHpFactor = 3.9f,
      wisdomToSpecialFactor = 1.9f,
      wisdomToCounterFactor = 1.4f,
      courageToAtkFactor = 1.2f,
      courageToDefFactor = 1.1f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 11,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 8,
      recoveryPerRound = 3,
      critBonusPoints = 1,
      specialConditionBonusPoints = 2,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 60,
      fortitudeMotivationStep = 1.2f,
      basePostBattleSeconds = 185,
      fortitudeSecondsReductionStep = 2.4f,
      minPostBattleSeconds = 30,
    ),
    moves = listOf(
      MoveDefinition(
        id = "h06_m1",
        characterId = "hero_slot_06",
        slot = MoveSlot.STANDARD_1,
        name = "Resonance Shard [TBD]",
        description = "Single-enemy special attack scaling with Wisdom.",
        targetCategory = MoveTargetCategory.SINGLE_ENEMY,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("h06_m1_dmg", "Chaos Damage", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 30f, 1.7f, 7.5f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 45),
        passives = fiveUniquePassives("h06_m1", "Resonance Shard", listOf("Special", "Condition", "Crit", "Debuff", "Point Gain")),
      ),
      MoveDefinition(
        id = "h06_m2",
        characterId = "hero_slot_06",
        slot = MoveSlot.STANDARD_2,
        name = "Phase Shift [TBD]",
        description = "Self reposition, cleanse & barrier placeholder.",
        targetCategory = MoveTargetCategory.SELF,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("h06_m2_repo", "Phase Evade", MoveEffectType.REPOSITIONING, DefiningAttribute.WISDOM, 20f, 1.0f, 4f),
          MoveEffectScaling("h06_m2_shd", "Phase Barrier", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 26f, 1.3f, 6f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 50),
        passives = fiveUniquePassives("h06_m2", "Phase Shift", listOf("Reposition", "Barrier", "Cleanse", "Counter", "Enhance")),
      ),
      MoveDefinition(
        id = "h06_ult",
        characterId = "hero_slot_06",
        slot = MoveSlot.ULTIMATE,
        name = "Astral Convergence [TBD]",
        description = "Multiple-enemy special burst & ally recovery placeholder.",
        targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
        pointCost = 7,
        effects = listOf(
          MoveEffectScaling("h06_ult_dmg", "Astral Damage", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 64f, 2.2f, 15f),
          MoveEffectScaling("h06_ult_heal", "Resonant Mend", MoveEffectType.HEALING, DefiningAttribute.FORTITUDE, 30f, 1.4f, 7f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 2, 100),
        passives = fiveUniquePassives("h06_ult", "Astral Convergence", listOf("Special AOE", "Heal", "Status", "Battlefield", "Overflow")),
      ),
    ),
  )

  private fun buildShadow() = CharacterProgressionConfig(
    characterId = com.example.domain.progression.ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
    growthConfig = AttributeGrowthConfig(
      baseAttributes = AttributeSnapshot(
        hp = 114, atk = 25, special = 26, def = 17, counter = 23,
        wisdom = 19, courage = 20, fortitude = 15,
      ),
      perLevelGrowth = AttributeSnapshot(
        hp = 14, atk = 3, special = 3, def = 2, counter = 3,
        wisdom = 2, courage = 2, fortitude = 1,
      ),
      fortitudeToHpFactor = 4.0f,
      wisdomToSpecialFactor = 1.8f,
      wisdomToCounterFactor = 1.5f,
      courageToAtkFactor = 1.7f,
      courageToDefFactor = 1.1f,
    ),
    pointReserveConfig = PointReserveConfig(
      baseMaxCapacity = 10,
      capacityIncreasePerLevels = 1,
      levelsPerCapacityStep = 9,
      recoveryPerRound = 3,
      critBonusPoints = 1,
      specialConditionBonusPoints = 2,
    ),
    revivalConfig = RevivalConfig(
      baseMotivationRequired = 64,
      fortitudeMotivationStep = 1.25f,
      basePostBattleSeconds = 172,
      fortitudeSecondsReductionStep = 2.2f,
      minPostBattleSeconds = 28,
    ),
    moves = listOf(
      MoveDefinition(
        id = "shadow_m1",
        characterId = com.example.domain.progression.ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
        slot = MoveSlot.STANDARD_1,
        name = "Chaos Spear",
        description = "Precision Chaos energy lance piercing single-target defenses.",
        targetCategory = MoveTargetCategory.SINGLE_ENEMY,
        pointCost = 2,
        effects = listOf(
          MoveEffectScaling("shadow_m1_dmg", "Spear Impact", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 31f, 1.6f, 7f),
          MoveEffectScaling("shadow_m1_deb", "Shock Debuff", MoveEffectType.DEBUFF, DefiningAttribute.COURAGE, 10f, 0.5f, 2f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_KINETIC_CORE, 2, 45),
        passives = fiveUniquePassives("shadow_m1", "Chaos Spear", listOf("Pierce", "Special", "Crit", "Shock", "Point Gain")),
        isPlaceholder = false,
      ),
      MoveDefinition(
        id = com.example.domain.progression.ChaosEmeraldCatalog.SHADOW_MOVE_CHAOS_CONTROL_ID,
        characterId = com.example.domain.progression.ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
        slot = MoveSlot.STANDARD_2,
        name = "Chaos Control",
        description = "Spatial-temporal distortion that repositions allies and disrupts enemy formations.",
        targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
        pointCost = 3,
        effects = listOf(
          MoveEffectScaling("shadow_m2_ctrl", "Chaos Distortion", MoveEffectType.BATTLEFIELD_MANIPULATION, DefiningAttribute.WISDOM, 28f, 1.5f, 6.5f),
          MoveEffectScaling("shadow_m2_shd", "Warp Guard", MoveEffectType.REPOSITIONING, DefiningAttribute.COURAGE, 18f, 0.9f, 4f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_CHAOS_PRISM, 2, 55),
        passives = fiveUniquePassives("shadow_m2", "Chaos Control", listOf("Spatial Warp", "Reposition", "Turn Shift", "Counter", "Guard")),
        isPlaceholder = false,
      ),
      MoveDefinition(
        id = "shadow_ult",
        characterId = com.example.domain.progression.ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
        slot = MoveSlot.ULTIMATE,
        name = "Chaos Blast",
        description = "Unleashes concentrated crimson Chaos energy across all enemies.",
        targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
        pointCost = 6,
        effects = listOf(
          MoveEffectScaling("shadow_ult_dmg", "Crimson Burst", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 60f, 2.0f, 14f),
          MoveEffectScaling("shadow_ult_phys", "Shock Impact", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 28f, 1.2f, 7f),
        ),
        upgradeConfig = standardUpgradeConfig(MAT_TUNING_CREST, 1, 95),
        passives = fiveUniquePassives("shadow_ult", "Chaos Blast", listOf("Crimson Burst", "Armor Break", "Counter", "Overflow", "Finisher")),
        isPlaceholder = false,
      ),
    ),
  )
}
