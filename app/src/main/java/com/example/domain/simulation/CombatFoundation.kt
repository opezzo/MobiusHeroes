package com.example.domain.simulation

/**
 * Character-specific combat capability profile for one deployed squad member.
 * Tuned strictly for gameplay-balanced deterministic combat simulation.
 */
data class CharacterCombatProfile(
  val characterId: String,
  val displayLabel: String,
  val baseAttackDamage: Int,
  val aerialAttackBonusDamage: Int = 0,
  val attackRangeX: Float,
  val attackRangeY: Float,
  val attackActiveSeconds: Double,
  val attackCooldownSeconds: Double,
  val canHitAirborneTargets: Boolean = true,
  val maxTargetsPerAttack: Int = 1,
  val armorBreakBonus: Int = 0,
) {
  init {
    require(characterId.isNotBlank()) { "characterId must not be blank." }
    require(displayLabel.isNotBlank()) { "displayLabel must not be blank." }
    require(baseAttackDamage > 0) { "baseAttackDamage must be > 0, got $baseAttackDamage." }
    require(aerialAttackBonusDamage >= 0) { "aerialAttackBonusDamage must be >= 0." }
    require(attackRangeX.isFinite() && attackRangeX > 0f) { "attackRangeX must be > 0." }
    require(attackRangeY.isFinite() && attackRangeY > 0f) { "attackRangeY must be > 0." }
    require(attackActiveSeconds.isFinite() && attackActiveSeconds > 0.0) { "attackActiveSeconds must be > 0." }
    require(attackCooldownSeconds.isFinite() && attackCooldownSeconds >= 0.0) { "attackCooldownSeconds must be >= 0." }
    require(maxTargetsPerAttack >= 1) { "maxTargetsPerAttack must be >= 1." }
    require(armorBreakBonus >= 0) { "armorBreakBonus must be >= 0." }
  }
}

/**
 * Extensible immutable registry mapping canonical character IDs to [CharacterCombatProfile]s.
 */
class CharacterCombatRegistry(
  profilesByCharacterId: Map<String, CharacterCombatProfile>,
) {
  private val profiles: Map<String, CharacterCombatProfile> = profilesByCharacterId.toMap()

  fun profileFor(characterId: String): CharacterCombatProfile? = profiles[characterId]

  fun registeredCharacterIds(): Set<String> = profiles.keys

  fun withProfile(profile: CharacterCombatProfile): CharacterCombatRegistry {
    val updated = profiles.toMutableMap()
    updated[profile.characterId] = profile
    return CharacterCombatRegistry(updated)
  }

  companion object {
    /**
     * Default Mobius Heroes Phase 3F combat profiles using verified canonical IDs:
     * - `hero_slot_01` (Sonic): fast, agile strike with strong aerial burst follow-through.
     * - `hero_slot_02` (Tails): longer-reach aerial-friendly multi-target strike.
     * - `hero_slot_03` (Knuckles): heavy high-damage armor-breaking vanguard strike.
     */
    fun default(): CharacterCombatRegistry = CharacterCombatRegistry(
      mapOf(
        SquadCharacterIds.SONIC to CharacterCombatProfile(
          characterId = SquadCharacterIds.SONIC,
          displayLabel = "Sonic Strike",
          baseAttackDamage = 18,
          aerialAttackBonusDamage = 6,
          attackRangeX = 110f,
          attackRangeY = 72f,
          attackActiveSeconds = 0.14,
          attackCooldownSeconds = 0.30,
          canHitAirborneTargets = true,
          maxTargetsPerAttack = 2,
          armorBreakBonus = 2,
        ),
        SquadCharacterIds.TAILS to CharacterCombatProfile(
          characterId = SquadCharacterIds.TAILS,
          displayLabel = "Tails Tech Sweep",
          baseAttackDamage = 14,
          aerialAttackBonusDamage = 8,
          attackRangeX = 140f,
          attackRangeY = 96f,
          attackActiveSeconds = 0.18,
          attackCooldownSeconds = 0.36,
          canHitAirborneTargets = true,
          maxTargetsPerAttack = 3,
          armorBreakBonus = 0,
        ),
        SquadCharacterIds.KNUCKLES to CharacterCombatProfile(
          characterId = SquadCharacterIds.KNUCKLES,
          displayLabel = "Knuckles Vanguard Punch",
          baseAttackDamage = 28,
          aerialAttackBonusDamage = 4,
          attackRangeX = 96f,
          attackRangeY = 64f,
          attackActiveSeconds = 0.20,
          attackCooldownSeconds = 0.48,
          canHitAirborneTargets = true,
          maxTargetsPerAttack = 1,
          armorBreakBonus = 8,
        ),
      ),
    )
  }
}

/**
 * High-level attack execution phase for one squad member.
 */
enum class CharacterAttackPhase {
  READY,
  ACTIVE,
  COOLDOWN,
  INTERRUPTED,
}

/**
 * Independent combat runtime state for one deployed squad member.
 */
data class CharacterCombatState(
  val slotIndex: Int,
  val characterId: String,
  val phase: CharacterAttackPhase = CharacterAttackPhase.READY,
  val activeRemainingSeconds: Double = 0.0,
  val cooldownRemainingSeconds: Double = 0.0,
  val interruptRecoveryRemainingSeconds: Double = 0.0,
  val currentAttackSequence: Long = 0L,
  val hitTargetIdsThisAttack: Set<String> = emptySet(),
  val totalAttacksPerformed: Int = 0,
  val totalDamageDealt: Int = 0,
  val enemiesDefeated: Int = 0,
) {
  val canStartAttack: Boolean
    get() = phase == CharacterAttackPhase.READY &&
      cooldownRemainingSeconds <= 0.0 &&
      interruptRecoveryRemainingSeconds <= 0.0

  val isAttackActive: Boolean
    get() = phase == CharacterAttackPhase.ACTIVE && activeRemainingSeconds > 0.0
}

/**
 * Structured attack-request outcome preventing invalid or duplicate attack activations.
 */
sealed interface AttackRequestResult {
  val slotIndex: Int
  val characterId: String

  data class Started(
    override val slotIndex: Int,
    override val characterId: String,
    val attackSequence: Long,
    val activeDurationSeconds: Double,
  ) : AttackRequestResult

  data class Rejected(
    override val slotIndex: Int,
    override val characterId: String,
    val reason: String,
  ) : AttackRequestResult
}

/**
 * Deterministic target priority ordering used when selecting targets in range.
 */
enum class TargetSelectionPolicy {
  NEAREST_DISTANCE,
  LOWEST_HP,
  BOSS_PRIORITY,
}

/**
 * Pure-Kotlin gameplay-only reward event emitted strictly once per unique [rewardKey].
 * Zero premium currencies, zero microtransactions, zero paid items.
 */
data class GameplayRewardEvent(
  val rewardKey: String,
  val sourceKind: String,
  val sourceId: String,
  val ringsAwarded: Int = 0,
  val experienceAwarded: Int = 0,
  val bonusItems: Map<String, Int> = emptyMap(),
)

/**
 * Pure-Kotlin experience progression contract for gameplay XP earned by defeating enemies/bosses.
 */
data class XpProgressionEvent(
  val characterId: String,
  val sourceRewardKey: String,
  val xpAmount: Int,
)

/**
 * Strictly-once reward ledger ensuring no enemy, boss, ring, or stage completion can ever grant
 * duplicate rewards even across repeated collision frames, recoveries, or replays within a session.
 */
data class GameplayRewardLedger(
  val claimedRewardKeys: Set<String> = emptySet(),
  val totalRingsEarned: Int = 0,
  val totalExperienceEarned: Int = 0,
  val bonusItemTotals: Map<String, Int> = emptyMap(),
  val xpByCharacterId: Map<String, Int> = emptyMap(),
) {
  fun claimOnce(
    event: GameplayRewardEvent,
    xpRecipients: List<String> = emptyList(),
  ): Pair<GameplayRewardLedger, Pair<GameplayRewardEvent?, List<XpProgressionEvent>>> {
    if (event.rewardKey in claimedRewardKeys) {
      return this to (null to emptyList())
    }
    val nextItems = bonusItemTotals.toMutableMap()
    event.bonusItems.forEach { (k, v) ->
      if (v > 0) nextItems[k] = (nextItems[k] ?: 0) + v
    }
    val nextXpMap = xpByCharacterId.toMutableMap()
    val xpEvents = mutableListOf<XpProgressionEvent>()
    if (event.experienceAwarded > 0 && xpRecipients.isNotEmpty()) {
      for (charId in xpRecipients) {
        nextXpMap[charId] = (nextXpMap[charId] ?: 0) + event.experienceAwarded
        xpEvents.add(
          XpProgressionEvent(
            characterId = charId,
            sourceRewardKey = event.rewardKey,
            xpAmount = event.experienceAwarded,
          ),
        )
      }
    }
    val updated = copy(
      claimedRewardKeys = claimedRewardKeys + event.rewardKey,
      totalRingsEarned = totalRingsEarned + event.ringsAwarded.coerceAtLeast(0),
      totalExperienceEarned = totalExperienceEarned + event.experienceAwarded.coerceAtLeast(0),
      bonusItemTotals = nextItems.toMap(),
      xpByCharacterId = nextXpMap.toMap(),
    )
    return updated to (event to xpEvents.toList())
  }
}

/**
 * Structured combat events emitted deterministically during each fixed simulation step.
 */
sealed interface CombatEvent {
  data class AttackStarted(
    val slotIndex: Int,
    val characterId: String,
    val attackSequence: Long,
    val whileAirborne: Boolean,
    val whileAbilityActive: Boolean,
  ) : CombatEvent

  data class AttackInterrupted(
    val slotIndex: Int,
    val characterId: String,
    val reason: String,
  ) : CombatEvent

  data class DamageDealtToEnemy(
    val slotIndex: Int,
    val characterId: String,
    val enemyId: String,
    val damageApplied: Int,
    val remainingHp: Int,
    val defeated: Boolean,
  ) : CombatEvent

  data class DamageDealtToBoss(
    val slotIndex: Int,
    val characterId: String,
    val bossEncounterId: String,
    val damageApplied: Int,
    val remainingHp: Int,
    val wasVulnerableWindow: Boolean,
    val defeated: Boolean,
  ) : CombatEvent

  data class CharacterDamaged(
    val slotIndex: Int,
    val characterId: String,
    val sourceId: String,
    val hpLost: Int,
    val ringsLost: Int,
    val remainingHp: Int,
    val defeated: Boolean,
  ) : CombatEvent

  data class CharacterHealed(
    val slotIndex: Int,
    val characterId: String,
    val amountHealed: Int,
    val currentHp: Int,
  ) : CombatEvent

  data class CharacterDefeated(
    val slotIndex: Int,
    val characterId: String,
    val sourceId: String,
  ) : CombatEvent

  data class CharacterRevived(
    val slotIndex: Int,
    val characterId: String,
    val restoredHp: Int,
  ) : CombatEvent

  data class RingCollected(
    val slotIndex: Int,
    val characterId: String,
    val ringId: String,
    val countAdded: Int,
    val totalRingsHeld: Int,
    val wasScatteredRecovery: Boolean,
  ) : CombatEvent

  data class RingsScattered(
    val slotIndex: Int,
    val characterId: String,
    val scatteredCount: Int,
  ) : CombatEvent

  data class EnemySpawned(
    val enemyId: String,
    val archetypeId: String,
    val worldX: Float,
    val worldY: Float,
  ) : CombatEvent

  data class EnemyDefeated(
    val enemyId: String,
    val archetypeId: String,
    val defeatedBySlotIndex: Int,
  ) : CombatEvent

  data class BossPhaseChanged(
    val encounterId: String,
    val bossId: String,
    val newPhase: BossCombatPhase,
    val activePatternId: String?,
  ) : CombatEvent

  data class SquadFailure(
    val reason: String,
  ) : CombatEvent
}
