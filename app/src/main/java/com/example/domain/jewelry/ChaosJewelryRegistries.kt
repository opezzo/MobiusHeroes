package com.example.domain.jewelry

import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.MoveEffectScaling
import com.example.domain.model.MoveEffectType
import com.example.domain.model.MoveTargetCategory

/**
 * Structured, extensible registry of Chaos Moves granted by Chaos Jewelry items.
 *
 * - Jewelry type influences the move's category (Earrings -> Precision/Tactical,
 *   Rings -> Offensive Chaos, Bracelets -> Mobility/Energy, Necklaces -> Defensive/Support,
 *   Circlets -> Special Power/Control).
 * - Chaos Emerald alignment shapes elemental/thematic identity.
 * - Move pools intentionally allow overlap across compatible items while reserving
 *   unique signature moves for Rare+ and Ancient rarities.
 * - Every move consumes exactly 1 normal turn (`turnCost == 1`).
 */
object ChaosMoveRegistry {

  private val allColors: Set<ChaosEmeraldColor> = ChaosEmeraldColor.entries.toSet()

  private val moves: List<ChaosMoveDefinition> = listOf(
    // ── EARRINGS: Precision & Tactical ─────────────────────────────────────────
    ChaosMoveDefinition(
      id = "cm_prism_pinpoint",
      name = "Prism Pinpoint",
      description = "Precision Chaos strike that exposes a single foe's guard and reduces DEF.",
      category = ChaosMoveCategory.PRECISION_TACTICAL,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS, ChaosJewelryType.CIRCLETS),
      alignedColors = setOf(ChaosEmeraldColor.BLUE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.WHITE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 3,
      effects = listOf(
        MoveEffectScaling("cm_prism_pinpoint_dmg", "Precision Shot", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 38f, 1.35f, 4f, false),
        MoveEffectScaling("cm_prism_pinpoint_debuff", "Guard Break", MoveEffectType.DEBUFF, DefiningAttribute.WISDOM, 12f, 0.35f, 1.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_veridian_mark",
      name = "Veridian Sightline",
      description = "Wind-attuned tactical mark that boosts Counter readiness and tags a target.",
      category = ChaosMoveCategory.PRECISION_TACTICAL,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS, ChaosJewelryType.BRACELETS),
      alignedColors = setOf(ChaosEmeraldColor.GREEN, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.YELLOW),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 3,
      effects = listOf(
        MoveEffectScaling("cm_veridian_mark_dmg", "Wind Needle", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 34f, 1.25f, 3.5f, false),
        MoveEffectScaling("cm_veridian_mark_buff", "Counter Stance", MoveEffectType.SELF_ENHANCEMENT, DefiningAttribute.WISDOM, 14f, 0.45f, 1.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_crimson_feint",
      name = "Crimson Feint",
      description = "Calculated Chaos feint that pierces resistance and disrupts enemy focus.",
      category = ChaosMoveCategory.PRECISION_TACTICAL,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS, ChaosJewelryType.RINGS),
      alignedColors = setOf(ChaosEmeraldColor.RED, ChaosEmeraldColor.PURPLE, ChaosEmeraldColor.WHITE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 3,
      effects = listOf(
        MoveEffectScaling("cm_crimson_feint_dmg", "Piercing Feint", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 42f, 1.40f, 4f, false),
        MoveEffectScaling("cm_crimson_feint_status", "Focus Disrupt", MoveEffectType.STATUS_EFFECT, DefiningAttribute.WISDOM, 15f, 0.30f, 1f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_astral_crosshair",
      name = "Astral Crosshair",
      description = "Rare tactical volley painting all enemies with resonant Chaos targeting lines.",
      category = ChaosMoveCategory.PRECISION_TACTICAL,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.RARE,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_astral_crosshair_dmg", "Crosshair Volley", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 46f, 1.45f, 4.5f, false),
        MoveEffectScaling("cm_astral_crosshair_debuff", "Tactical Exposure", MoveEffectType.DEBUFF, DefiningAttribute.WISDOM, 16f, 0.40f, 1.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_ancient_chronos_eye",
      name = "Chronos Eye Judgment",
      description = "Ancient Earrings technique that reads enemy intent to land a guaranteed tactical counter-burst.",
      category = ChaosMoveCategory.PRECISION_TACTICAL,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.ANCIENT,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 5,
      effects = listOf(
        MoveEffectScaling("cm_ancient_chronos_dmg", "Chronos Pierce", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 68f, 1.75f, 6f, false),
        MoveEffectScaling("cm_ancient_chronos_buff", "Foresight Guard", MoveEffectType.SELF_ENHANCEMENT, DefiningAttribute.WISDOM, 22f, 0.55f, 2f, false),
      ),
    ),

    // ── RINGS: Offensive Chaos ─────────────────────────────────────────────────
    ChaosMoveDefinition(
      id = "cm_chaos_flare",
      name = "Chaos Flare",
      description = "Concentrated offensive Chaos blast discharged from an attuned signet ring.",
      category = ChaosMoveCategory.OFFENSIVE_CHAOS,
      allowedTypes = setOf(ChaosJewelryType.RINGS),
      alignedColors = setOf(ChaosEmeraldColor.RED, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.GREEN, ChaosEmeraldColor.WHITE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 3,
      effects = listOf(
        MoveEffectScaling("cm_chaos_flare_dmg", "Chaos Flare", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 46f, 1.55f, 5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_void_fang_arc",
      name = "Void Fang Arc",
      description = "Sweeping Chaos crescent that carves across enemy lines with elemental force.",
      category = ChaosMoveCategory.OFFENSIVE_CHAOS,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.BRACELETS),
      alignedColors = setOf(ChaosEmeraldColor.PURPLE, ChaosEmeraldColor.BLUE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.RED),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_void_fang_dmg", "Crescent Arc", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.COURAGE, 40f, 1.40f, 4.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_emerald_breaker",
      name = "Emerald Breaker",
      description = "High-impact kinetic Chaos punch shattering enemy armor and stance.",
      category = ChaosMoveCategory.OFFENSIVE_CHAOS,
      allowedTypes = setOf(ChaosJewelryType.RINGS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.RARE,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_emerald_breaker_dmg", "Breaker Impact", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 56f, 1.70f, 5.5f, false),
        MoveEffectScaling("cm_emerald_breaker_debuff", "Armor Fracture", MoveEffectType.DEBUFF, DefiningAttribute.COURAGE, 14f, 0.35f, 1.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_ancient_supernova_ring",
      name = "Sovereign Chaos Nova",
      description = "Ancient Ring unleash channeling primordial Chaos energy in a devastating battlefield blast.",
      category = ChaosMoveCategory.OFFENSIVE_CHAOS,
      allowedTypes = setOf(ChaosJewelryType.RINGS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.ANCIENT,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
      pointCost = 5,
      effects = listOf(
        MoveEffectScaling("cm_ancient_nova_dmg", "Primordial Nova", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 72f, 1.90f, 6.5f, false),
      ),
    ),

    // ── BRACELETS: Mobility & Energy ───────────────────────────────────────────
    ChaosMoveDefinition(
      id = "cm_slipstream_surge",
      name = "Slipstream Surge",
      description = "Kinetic Chaos dash that strikes swiftly while recharging personal Point Reserve.",
      category = ChaosMoveCategory.MOBILITY_ENERGY,
      allowedTypes = setOf(ChaosJewelryType.BRACELETS, ChaosJewelryType.EARRINGS),
      alignedColors = setOf(ChaosEmeraldColor.GREEN, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.BLUE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 2,
      effects = listOf(
        MoveEffectScaling("cm_slipstream_dmg", "Velocity Strike", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 32f, 1.20f, 3.5f, false),
        MoveEffectScaling("cm_slipstream_pts", "Energy Siphon", MoveEffectType.POINT_MANIPULATION, DefiningAttribute.WISDOM, 2f, 0.06f, 0.3f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_kinetic_reposition",
      name = "Chaos Flux Step",
      description = "Phase-steps through enemy fire to reposition safely and energize allied reserves.",
      category = ChaosMoveCategory.MOBILITY_ENERGY,
      allowedTypes = setOf(ChaosJewelryType.BRACELETS),
      alignedColors = setOf(ChaosEmeraldColor.RED, ChaosEmeraldColor.PURPLE, ChaosEmeraldColor.WHITE, ChaosEmeraldColor.GREEN),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SELF,
      pointCost = 2,
      effects = listOf(
        MoveEffectScaling("cm_flux_reposition", "Phase Evade", MoveEffectType.REPOSITIONING, DefiningAttribute.FORTITUDE, 18f, 0.50f, 2f, false),
        MoveEffectScaling("cm_flux_pts", "Reserve Surge", MoveEffectType.POINT_MANIPULATION, DefiningAttribute.WISDOM, 3f, 0.08f, 0.3f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_volt_cascade",
      name = "Volt Cascade",
      description = "Rare bracelet discharge chaining radiant energy across foes and energizing the squad.",
      category = ChaosMoveCategory.MOBILITY_ENERGY,
      allowedTypes = setOf(ChaosJewelryType.BRACELETS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.RARE,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_volt_cascade_dmg", "Arcing Blitz", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 44f, 1.45f, 4.5f, false),
        MoveEffectScaling("cm_volt_cascade_pts", "Kinetic Charge", MoveEffectType.POINT_MANIPULATION, DefiningAttribute.COURAGE, 2f, 0.06f, 0.25f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_ancient_tachyon_drive",
      name = "Tachyon Chaos Drive",
      description = "Ancient Bracelet technique bending momentum to unleash an omni-directional energy surge and restore reserves.",
      category = ChaosMoveCategory.MOBILITY_ENERGY,
      allowedTypes = setOf(ChaosJewelryType.BRACELETS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.ANCIENT,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
      pointCost = 5,
      effects = listOf(
        MoveEffectScaling("cm_ancient_tachyon_dmg", "Tachyon Burst", MoveEffectType.PHYSICAL_DAMAGE, DefiningAttribute.COURAGE, 62f, 1.65f, 5.5f, false),
        MoveEffectScaling("cm_ancient_tachyon_pts", "Chaos Dynamo", MoveEffectType.POINT_MANIPULATION, DefiningAttribute.WISDOM, 4f, 0.10f, 0.4f, false),
      ),
    ),

    // ── NECKLACES: Defensive & Support ─────────────────────────────────────────
    ChaosMoveDefinition(
      id = "cm_aegis_prism",
      name = "Aegis Prism",
      description = "Projects a refractive Chaos barrier shielding allies from incoming strikes.",
      category = ChaosMoveCategory.DEFENSIVE_SUPPORT,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES),
      alignedColors = setOf(ChaosEmeraldColor.WHITE, ChaosEmeraldColor.BLUE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.GREEN),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.MULTIPLE_ALLIES,
      pointCost = 3,
      effects = listOf(
        MoveEffectScaling("cm_aegis_prism_shield", "Chaos Barrier", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 36f, 1.35f, 4.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_sanctuary_pulse",
      name = "Sanctuary Pulse",
      description = "Restorative harmonic wave that heals an ally and cleanses lingering debuffs.",
      category = ChaosMoveCategory.DEFENSIVE_SUPPORT,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.CIRCLETS),
      alignedColors = setOf(ChaosEmeraldColor.GREEN, ChaosEmeraldColor.WHITE, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.RED, ChaosEmeraldColor.PURPLE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ALLY,
      pointCost = 3,
      effects = listOf(
        MoveEffectScaling("cm_sanctuary_heal", "Harmonic Mend", MoveEffectType.HEALING, DefiningAttribute.FORTITUDE, 42f, 1.40f, 5f, false),
        MoveEffectScaling("cm_sanctuary_cleanse", "Purify", MoveEffectType.CLEANSE, DefiningAttribute.WISDOM, 1f, 0.04f, 0.2f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_bastion_vow",
      name = "Bastion Vow",
      description = "Rare pendant protection intercepting damage for allies while fortifying DEF.",
      category = ChaosMoveCategory.DEFENSIVE_SUPPORT,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.RARE,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.MULTIPLE_ALLIES,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_bastion_protect", "Guardian Ward", MoveEffectType.PROTECTION, DefiningAttribute.FORTITUDE, 44f, 1.50f, 5f, false),
        MoveEffectScaling("cm_bastion_buff", "Resolve Aura", MoveEffectType.BUFF, DefiningAttribute.COURAGE, 16f, 0.45f, 1.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_ancient_sanctum_aegis",
      name = "Old Kingdom Sanctum Aegis",
      description = "Ancient Necklace blessing raising an indestructible Chaos dome and mending the entire squad.",
      category = ChaosMoveCategory.DEFENSIVE_SUPPORT,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.ANCIENT,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.MULTIPLE_ALLIES,
      pointCost = 5,
      effects = listOf(
        MoveEffectScaling("cm_ancient_aegis_shield", "Sanctum Dome", MoveEffectType.SHIELDING, DefiningAttribute.FORTITUDE, 58f, 1.75f, 6f, false),
        MoveEffectScaling("cm_ancient_aegis_heal", "Ancient Renewal", MoveEffectType.HEALING, DefiningAttribute.FORTITUDE, 38f, 1.30f, 4f, false),
      ),
    ),

    // ── CIRCLETS: Special Power & Control ──────────────────────────────────────
    ChaosMoveDefinition(
      id = "cm_harmonic_rift",
      name = "Harmonic Rift",
      description = "Distorts battlefield space around foes with special Chaos waves.",
      category = ChaosMoveCategory.SPECIAL_POWER_CONTROL,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS),
      alignedColors = setOf(ChaosEmeraldColor.PURPLE, ChaosEmeraldColor.BLUE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.WHITE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.MULTIPLE_ENEMIES,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_harmonic_rift_dmg", "Rift Wave", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 42f, 1.50f, 4.5f, false),
        MoveEffectScaling("cm_harmonic_rift_ctrl", "Field Distortion", MoveEffectType.BATTLEFIELD_MANIPULATION, DefiningAttribute.WISDOM, 14f, 0.35f, 1.5f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_solar_dominion",
      name = "Solar Dominion",
      description = "Channels radiant Chaos focus to overwhelm enemies and sap offensive momentum.",
      category = ChaosMoveCategory.SPECIAL_POWER_CONTROL,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS, ChaosJewelryType.RINGS),
      alignedColors = setOf(ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.RED, ChaosEmeraldColor.GREEN),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      targetCategory = MoveTargetCategory.SINGLE_ENEMY,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_solar_dominion_dmg", "Radiant Lance", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 48f, 1.55f, 5f, false),
        MoveEffectScaling("cm_solar_dominion_debuff", "Dazzle", MoveEffectType.STATUS_EFFECT, DefiningAttribute.WISDOM, 14f, 0.30f, 1f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_stasis_crown",
      name = "Stasis Field",
      description = "Rare circlet art warping time-space to suppress enemy pressure across the arena.",
      category = ChaosMoveCategory.SPECIAL_POWER_CONTROL,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.RARE,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
      pointCost = 4,
      effects = listOf(
        MoveEffectScaling("cm_stasis_dmg", "Temporal Pulse", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 46f, 1.55f, 5f, false),
        MoveEffectScaling("cm_stasis_ctrl", "Stasis Lock", MoveEffectType.BATTLEFIELD_MANIPULATION, DefiningAttribute.WISDOM, 18f, 0.45f, 2f, false),
      ),
    ),
    ChaosMoveDefinition(
      id = "cm_ancient_chaos_decree",
      name = "Ancient Chaos Decree",
      description = "Ancient Circlet authority rewriting battlefield resonance to deal overwhelming Special damage and control.",
      category = ChaosMoveCategory.SPECIAL_POWER_CONTROL,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS),
      alignedColors = allColors,
      minRarity = ChaosJewelryRarity.ANCIENT,
      isUniqueSignature = true,
      targetCategory = MoveTargetCategory.BATTLEFIELD_WIDE,
      pointCost = 5,
      effects = listOf(
        MoveEffectScaling("cm_ancient_decree_dmg", "Sovereign Decree", MoveEffectType.SPECIAL_DAMAGE, DefiningAttribute.WISDOM, 70f, 1.85f, 6.5f, false),
        MoveEffectScaling("cm_ancient_decree_ctrl", "Resonance Lock", MoveEffectType.BATTLEFIELD_MANIPULATION, DefiningAttribute.WISDOM, 24f, 0.55f, 2f, false),
      ),
    ),
  )

  private val movesById: Map<String, ChaosMoveDefinition> = moves.associateBy { it.id }

  fun allMoves(): List<ChaosMoveDefinition> = moves

  fun findById(moveId: String): ChaosMoveDefinition? = movesById[moveId]

  /**
   * Returns eligible Chaos Moves for the given [type], [alignment], and [rarity].
   * For Ancient items, prioritizes Ancient/unique signature moves while preserving valid pool access.
   */
  fun eligibleMovesFor(
    type: ChaosJewelryType,
    alignment: ChaosEmeraldColor,
    rarity: ChaosJewelryRarity,
  ): List<ChaosMoveDefinition> {
    val exactMatches = moves.filter { move ->
      type in move.allowedTypes &&
        alignment in move.alignedColors &&
        rarity.isAtLeast(move.minRarity)
    }
    if (exactMatches.isNotEmpty()) return exactMatches
    // Fallback to type + rarity if a future custom alignment filter leaves an empty intersection
    return moves.filter { move ->
      type in move.allowedTypes && rarity.isAtLeast(move.minRarity)
    }
  }
}

/**
 * Structured, extensible registry of categorized passive affixes for Chaos Jewelry.
 *
 * Enforces strict compatibility rules by jewelry type, Emerald alignment, and rarity so not every
 * jewelry piece can roll every affix. Every affix maps cleanly to one of the three canonical
 * secondary stats (`FORTITUDE`, `WISDOM`, `COURAGE`) for continuous stat synergy.
 */
object ChaosJewelryAffixRegistry {

  private val affixes: List<ChaosJewelryAffixDefinition> = listOf(
    // ── FORTITUDE AFFIX POOL (HP, Survival, Revival, Recovery) ─────────────────
    ChaosJewelryAffixDefinition(
      id = "affix_fort_vital_shell",
      name = "Vital Shell",
      description = "Increases Maximum HP, scaling further with the wearer's Fortitude.",
      family = ChaosJewelryAffixFamily.FORTITUDE,
      effectKind = ChaosJewelryAffixEffectKind.FLAT_MAX_HP,
      synergyAttribute = DefiningAttribute.FORTITUDE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.BRACELETS, ChaosJewelryType.RINGS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 18f,
      perLevelGrowth = 3.2f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 220f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_fort_aegis_plating",
      name = "Steadfast Ward",
      description = "Reduces incoming battle damage, strengthened by the wearer's Fortitude.",
      family = ChaosJewelryAffixFamily.COMBAT_DEFENSE,
      effectKind = ChaosJewelryAffixEffectKind.SURVIVAL_DAMAGE_REDUCTION_PCT,
      synergyAttribute = DefiningAttribute.FORTITUDE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.CIRCLETS),
      allowedAlignments = setOf(ChaosEmeraldColor.WHITE, ChaosEmeraldColor.BLUE, ChaosEmeraldColor.GREEN, ChaosEmeraldColor.PURPLE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 2.5f,
      perLevelGrowth = 0.35f,
      statSynergyRate = 0.008f,
      maxEffectiveCap = 22f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_fort_revival_beacon",
      name = "Revival Beacon",
      description = "Lowers in-battle Motivation required to revive the wearer, scaling with Fortitude.",
      family = ChaosJewelryAffixFamily.FORTITUDE,
      effectKind = ChaosJewelryAffixEffectKind.REVIVAL_MOTIVATION_DISCOUNT_PCT,
      synergyAttribute = DefiningAttribute.FORTITUDE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.EARRINGS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 4.0f,
      perLevelGrowth = 0.50f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 30f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_fort_swift_recovery",
      name = "Second Wind",
      description = "Accelerates post-battle revival recovery speed, enhanced by Fortitude.",
      family = ChaosJewelryAffixFamily.FORTITUDE,
      effectKind = ChaosJewelryAffixEffectKind.POST_BATTLE_REVIVAL_SPEED_PCT,
      synergyAttribute = DefiningAttribute.FORTITUDE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.BRACELETS),
      allowedAlignments = setOf(ChaosEmeraldColor.GREEN, ChaosEmeraldColor.WHITE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.YELLOW),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 5.0f,
      perLevelGrowth = 0.65f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 35f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_fort_mending_pulse",
      name = "Mending Pulse",
      description = "Restores a portion of Max HP at turn end, amplified by Fortitude.",
      family = ChaosJewelryAffixFamily.COMBAT_DEFENSE,
      effectKind = ChaosJewelryAffixEffectKind.END_OF_TURN_RECOVERY_PCT,
      synergyAttribute = DefiningAttribute.FORTITUDE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.BRACELETS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.RARE,
      baseValueAtLv1 = 1.8f,
      perLevelGrowth = 0.22f,
      statSynergyRate = 0.008f,
      maxEffectiveCap = 12f,
    ),

    // ── WISDOM AFFIX POOL (Special, Counter, Resistances, Tactical) ────────────
    ChaosJewelryAffixDefinition(
      id = "affix_wis_arcane_conduit",
      name = "Chaos Conduit",
      description = "Increases Special power, scaling further with the wearer's Wisdom.",
      family = ChaosJewelryAffixFamily.WISDOM,
      effectKind = ChaosJewelryAffixEffectKind.FLAT_SPECIAL,
      synergyAttribute = DefiningAttribute.WISDOM,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS, ChaosJewelryType.EARRINGS, ChaosJewelryType.RINGS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 6f,
      perLevelGrowth = 1.15f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 80f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_wis_reflex_lens",
      name = "Reflex Lens",
      description = "Increases Counter stat, sharpened by the wearer's Wisdom.",
      family = ChaosJewelryAffixFamily.WISDOM,
      effectKind = ChaosJewelryAffixEffectKind.FLAT_COUNTER,
      synergyAttribute = DefiningAttribute.WISDOM,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS, ChaosJewelryType.BRACELETS, ChaosJewelryType.CIRCLETS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 5f,
      perLevelGrowth = 1.05f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 72f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_wis_counter_mastery",
      name = "Riposte Mastery",
      description = "Boosts Counter effectiveness %, scaling with the wearer's Wisdom.",
      family = ChaosJewelryAffixFamily.TACTICAL_UTILITY,
      effectKind = ChaosJewelryAffixEffectKind.COUNTER_AMPLIFICATION_PCT,
      synergyAttribute = DefiningAttribute.WISDOM,
      allowedTypes = setOf(ChaosJewelryType.EARRINGS, ChaosJewelryType.BRACELETS),
      allowedAlignments = setOf(ChaosEmeraldColor.BLUE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.GREEN),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 4.0f,
      perLevelGrowth = 0.55f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 32f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_wis_special_ward",
      name = "Prism Insulation",
      description = "Grants Special damage resistance %, strengthened by Wisdom.",
      family = ChaosJewelryAffixFamily.WISDOM,
      effectKind = ChaosJewelryAffixEffectKind.SPECIAL_RESISTANCE_PCT,
      synergyAttribute = DefiningAttribute.WISDOM,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS, ChaosJewelryType.NECKLACES, ChaosJewelryType.EARRINGS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 3.0f,
      perLevelGrowth = 0.45f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 26f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_wis_clarity_veil",
      name = "Clarity Veil",
      description = "Grants Status Resistance % against control & debuffs, scaled by Wisdom.",
      family = ChaosJewelryAffixFamily.TACTICAL_UTILITY,
      effectKind = ChaosJewelryAffixEffectKind.STATUS_RESISTANCE_PCT,
      synergyAttribute = DefiningAttribute.WISDOM,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS, ChaosJewelryType.EARRINGS, ChaosJewelryType.NECKLACES),
      allowedAlignments = setOf(ChaosEmeraldColor.PURPLE, ChaosEmeraldColor.CYAN, ChaosEmeraldColor.WHITE, ChaosEmeraldColor.BLUE),
      minRarity = ChaosJewelryRarity.RARE,
      baseValueAtLv1 = 4.5f,
      perLevelGrowth = 0.60f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 36f,
    ),

    // ── COURAGE AFFIX POOL (ATK, DEF, Offensive, Crit, Resolve) ────────────────
    ChaosJewelryAffixDefinition(
      id = "affix_crg_striker_edge",
      name = "Striker Edge",
      description = "Increases Attack (ATK), scaling further with the wearer's Courage.",
      family = ChaosJewelryAffixFamily.COURAGE,
      effectKind = ChaosJewelryAffixEffectKind.FLAT_ATK,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.BRACELETS, ChaosJewelryType.EARRINGS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 6f,
      perLevelGrowth = 1.15f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 80f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_crg_vanguard_guard",
      name = "Vanguard Guard",
      description = "Increases Defense (DEF), reinforced by the wearer's Courage.",
      family = ChaosJewelryAffixFamily.COURAGE,
      effectKind = ChaosJewelryAffixEffectKind.FLAT_DEF,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.RINGS, ChaosJewelryType.BRACELETS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 5f,
      perLevelGrowth = 1.00f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 70f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_crg_chaos_ferocity",
      name = "Chaos Ferocity",
      description = "Increases offensive move damage %, amplified by the wearer's Courage.",
      family = ChaosJewelryAffixFamily.COMBAT_OFFENSE,
      effectKind = ChaosJewelryAffixEffectKind.OFFENSIVE_DAMAGE_BONUS_PCT,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.CIRCLETS),
      allowedAlignments = setOf(ChaosEmeraldColor.RED, ChaosEmeraldColor.GREEN, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.PURPLE),
      minRarity = ChaosJewelryRarity.UNCOMMON,
      baseValueAtLv1 = 3.5f,
      perLevelGrowth = 0.50f,
      statSynergyRate = 0.008f,
      maxEffectiveCap = 28f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_crg_keen_spark",
      name = "Keen Spark",
      description = "Raises Critical Hit Rate %, boosted by the wearer's Courage.",
      family = ChaosJewelryAffixFamily.COMBAT_OFFENSE,
      effectKind = ChaosJewelryAffixEffectKind.CRIT_RATE_PCT,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.EARRINGS, ChaosJewelryType.BRACELETS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.RARE,
      baseValueAtLv1 = 2.5f,
      perLevelGrowth = 0.35f,
      statSynergyRate = 0.008f,
      maxEffectiveCap = 22f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_crg_shatter_impact",
      name = "Shatter Impact",
      description = "Raises Critical Hit Damage %, driven by the wearer's Courage.",
      family = ChaosJewelryAffixFamily.COMBAT_OFFENSE,
      effectKind = ChaosJewelryAffixEffectKind.CRIT_DAMAGE_PCT,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.EARRINGS),
      allowedAlignments = setOf(ChaosEmeraldColor.RED, ChaosEmeraldColor.YELLOW, ChaosEmeraldColor.WHITE, ChaosEmeraldColor.PURPLE),
      minRarity = ChaosJewelryRarity.EPIC,
      baseValueAtLv1 = 6.0f,
      perLevelGrowth = 0.85f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 45f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_crg_last_stand",
      name = "Defiant Resolve",
      description = "Boosts combat damage when below 45% HP, scaled by Courage.",
      family = ChaosJewelryAffixFamily.COMBAT_OFFENSE,
      effectKind = ChaosJewelryAffixEffectKind.LOW_HP_RESOLVE_DAMAGE_PCT,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.BRACELETS, ChaosJewelryType.NECKLACES),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.EPIC,
      baseValueAtLv1 = 5.0f,
      perLevelGrowth = 0.65f,
      statSynergyRate = 0.009f,
      maxEffectiveCap = 35f,
    ),

    // ── ANCIENT-EXCLUSIVE AFFIXES (Unavailable to lower rarities) ──────────────
    ChaosJewelryAffixDefinition(
      id = "affix_ancient_sovereign_might",
      name = "Old Kingdom Overdrive",
      description = "Ancient Courage resonance surging offensive damage %, unavailable to non-Ancient jewelry.",
      family = ChaosJewelryAffixFamily.ANCIENT_RESONANCE,
      effectKind = ChaosJewelryAffixEffectKind.OFFENSIVE_DAMAGE_BONUS_PCT,
      synergyAttribute = DefiningAttribute.COURAGE,
      allowedTypes = setOf(ChaosJewelryType.RINGS, ChaosJewelryType.BRACELETS, ChaosJewelryType.EARRINGS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.ANCIENT,
      baseValueAtLv1 = 6.5f,
      perLevelGrowth = 0.75f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 36f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_ancient_aegis_heart",
      name = "Ancient Aegis Heart",
      description = "Ancient Fortitude resonance mitigating incoming damage %, unavailable to non-Ancient jewelry.",
      family = ChaosJewelryAffixFamily.ANCIENT_RESONANCE,
      effectKind = ChaosJewelryAffixEffectKind.SURVIVAL_DAMAGE_REDUCTION_PCT,
      synergyAttribute = DefiningAttribute.FORTITUDE,
      allowedTypes = setOf(ChaosJewelryType.NECKLACES, ChaosJewelryType.BRACELETS, ChaosJewelryType.CIRCLETS),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.ANCIENT,
      baseValueAtLv1 = 5.0f,
      perLevelGrowth = 0.55f,
      statSynergyRate = 0.010f,
      maxEffectiveCap = 28f,
    ),
    ChaosJewelryAffixDefinition(
      id = "affix_ancient_astral_mind",
      name = "Sovereign Astral Mind",
      description = "Ancient Wisdom resonance magnifying Special power, unavailable to non-Ancient jewelry.",
      family = ChaosJewelryAffixFamily.ANCIENT_RESONANCE,
      effectKind = ChaosJewelryAffixEffectKind.FLAT_SPECIAL,
      synergyAttribute = DefiningAttribute.WISDOM,
      allowedTypes = setOf(ChaosJewelryType.CIRCLETS, ChaosJewelryType.EARRINGS, ChaosJewelryType.NECKLACES),
      allowedAlignments = null,
      minRarity = ChaosJewelryRarity.ANCIENT,
      baseValueAtLv1 = 10f,
      perLevelGrowth = 1.50f,
      statSynergyRate = 0.011f,
      maxEffectiveCap = 105f,
    ),
  )

  private val affixesById: Map<String, ChaosJewelryAffixDefinition> = affixes.associateBy { it.id }

  fun allAffixes(): List<ChaosJewelryAffixDefinition> = affixes

  fun findById(affixId: String): ChaosJewelryAffixDefinition? = affixesById[affixId]

  /**
   * Returns all valid affixes compatible with [type], [alignment], and [rarity],
   * optionally excluding already-selected affix IDs to prevent duplicates.
   */
  fun eligibleAffixesFor(
    type: ChaosJewelryType,
    alignment: ChaosEmeraldColor,
    rarity: ChaosJewelryRarity,
    excludeAffixIds: Set<String> = emptySet(),
  ): List<ChaosJewelryAffixDefinition> = affixes.filter { def ->
    def.id !in excludeAffixIds && def.isCompatibleWith(type, alignment, rarity)
  }
}
