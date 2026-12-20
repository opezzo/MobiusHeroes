package com.example.domain.simulation

import kotlin.math.abs

/**
 * Policy governing when the 3-character squad enters failure / game-over state.
 */
enum class SquadFailurePolicy {
  /** Squad fails only when all 3 deployed characters are defeated simultaneously. */
  ALL_MEMBERS_DEFEATED,

  /** Squad fails as soon as any single deployed character is defeated. */
  ANY_MEMBER_DEFEATED,
}

/**
 * Configurable survival rules for character HP, ring protection, ring scatter, and revival.
 */
data class SurvivalConfig(
  val defaultMaxHp: Int = DEFAULT_MAX_HP,
  val defaultInvulnerabilitySeconds: Double = DEFAULT_INVULNERABILITY_SECONDS,
  val maxScatteredRingsPerHit: Int = DEFAULT_MAX_SCATTERED_RINGS_PER_HIT,
  val scatteredRingLifetimeSeconds: Double = DEFAULT_SCATTERED_RING_LIFETIME_SECONDS,
  val scatteredRingPickupDelaySeconds: Double = DEFAULT_SCATTERED_RING_PICKUP_DELAY_SECONDS,
  val scatteredRingGravityUnitsPerSecSq: Float = DEFAULT_SCATTERED_RING_GRAVITY,
  val revivalHpFraction: Float = DEFAULT_REVIVAL_HP_FRACTION,
  val squadFailurePolicy: SquadFailurePolicy = SquadFailurePolicy.ALL_MEMBERS_DEFEATED,
) {
  init {
    require(defaultMaxHp > 0) { "defaultMaxHp must be > 0." }
    require(defaultInvulnerabilitySeconds.isFinite() && defaultInvulnerabilitySeconds >= 0.0) {
      "defaultInvulnerabilitySeconds must be >= 0."
    }
    require(maxScatteredRingsPerHit >= 0) { "maxScatteredRingsPerHit must be >= 0." }
    require(scatteredRingLifetimeSeconds.isFinite() && scatteredRingLifetimeSeconds > 0.0) {
      "scatteredRingLifetimeSeconds must be > 0."
    }
    require(scatteredRingPickupDelaySeconds.isFinite() && scatteredRingPickupDelaySeconds >= 0.0) {
      "scatteredRingPickupDelaySeconds must be >= 0."
    }
    require(revivalHpFraction.isFinite() && revivalHpFraction in 0.1f..1.0f) {
      "revivalHpFraction must be in [0.1, 1.0]."
    }
  }

  companion object {
    const val DEFAULT_MAX_HP: Int = 100
    const val DEFAULT_INVULNERABILITY_SECONDS: Double = 1.25
    const val DEFAULT_MAX_SCATTERED_RINGS_PER_HIT: Int = 12
    const val DEFAULT_SCATTERED_RING_LIFETIME_SECONDS: Double = 4.0
    const val DEFAULT_SCATTERED_RING_PICKUP_DELAY_SECONDS: Double = 0.35
    const val DEFAULT_SCATTERED_RING_GRAVITY: Float = 1100f
    const val DEFAULT_REVIVAL_HP_FRACTION: Float = 0.50f
  }
}

/**
 * Recoverable ring dropped deterministically when a squad member takes a hit while holding rings.
 */
data class ScatteredRing(
  val id: String,
  val x: Float,
  val y: Float,
  val velocityX: Float,
  val velocityY: Float,
  val remainingLifetimeSeconds: Double,
  val pickupDelayRemainingSeconds: Double,
  val value: Int = 1,
) {
  val canBePickedUp: Boolean get() = pickupDelayRemainingSeconds <= 0.0 && remainingLifetimeSeconds > 0.0

  fun overlapsCharacter(worldX: Float, worldY: Float, characterHeightUnits: Float): Boolean {
    val charCenterY = worldY + characterHeightUnits * 0.5f
    val dx = worldX - x
    val dy = charCenterY - y
    val reach = 28f + characterHeightUnits * 0.35f
    return dx * dx + dy * dy <= reach * reach
  }
}

/**
 * Independent survival state for one deployed character.
 * One character taking damage never modifies another character's HP or invulnerability.
 */
data class CharacterSurvivalState(
  val slotIndex: Int,
  val characterId: String,
  val maxHp: Int = SurvivalConfig.DEFAULT_MAX_HP,
  val currentHp: Int = maxHp,
  val invulnerabilityRemainingSeconds: Double = 0.0,
  val isDefeated: Boolean = false,
  val totalDamageTaken: Int = 0,
  val totalHealingReceived: Int = 0,
  val hitSourceCooldowns: Map<String, Double> = emptyMap(),
) {
  init {
    require(maxHp > 0) { "maxHp must be > 0." }
    require(currentHp in 0..maxHp) { "currentHp ($currentHp) must be in 0..$maxHp." }
    require(invulnerabilityRemainingSeconds.isFinite() && invulnerabilityRemainingSeconds >= 0.0) {
      "invulnerabilityRemainingSeconds must be >= 0."
    }
  }

  val isAlive: Boolean get() = !isDefeated && currentHp > 0
  val isInvulnerable: Boolean get() = invulnerabilityRemainingSeconds > 0.0

  fun heal(amount: Int): Pair<CharacterSurvivalState, Int> {
    if (!isAlive || amount <= 0) return this to 0
    val nextHp = (currentHp + amount).coerceAtMost(maxHp)
    val gained = nextHp - currentHp
    return copy(
      currentHp = nextHp,
      totalHealingReceived = totalHealingReceived + gained,
    ) to gained
  }

  fun revive(hpFraction: Float): Pair<CharacterSurvivalState, Int> {
    if (!isDefeated && currentHp > 0) return this to 0
    val restoredHp = (maxHp * hpFraction).toInt().coerceIn(1, maxHp)
    return copy(
      currentHp = restoredHp,
      isDefeated = false,
      invulnerabilityRemainingSeconds = SurvivalConfig.DEFAULT_INVULNERABILITY_SECONDS,
    ) to restoredHp
  }

  fun decayTimers(stepSeconds: Double): CharacterSurvivalState {
    val nextInvuln = (invulnerabilityRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
    val nextSourceCooldowns = hitSourceCooldowns
      .mapValues { (_, rem) -> (rem - stepSeconds).coerceAtLeast(0.0) }
      .filterValues { it > 0.0 }
    return copy(
      invulnerabilityRemainingSeconds = nextInvuln,
      hitSourceCooldowns = nextSourceCooldowns,
    )
  }
}

/**
 * Result of applying an incoming hit to a single squad member under ring-loss + HP rules.
 */
data class IncomingHitResult(
  val updatedSurvival: CharacterSurvivalState,
  val updatedRingsHeld: Int,
  val newScatteredRings: List<ScatteredRing>,
  val hpLost: Int,
  val ringsLost: Int,
  val wasBlockedByInvulnerability: Boolean,
  val newlyDefeated: Boolean,
)

/**
 * Squad-wide survival state managing independent per-character HP, shared gameplay ring pool,
 * deterministic scattered rings, and failure/game-over state.
 */
data class SquadSurvivalState(
  val members: List<CharacterSurvivalState>,
  val ringsHeld: Int = 0,
  val scatteredRings: List<ScatteredRing> = emptyList(),
  val scatterSequenceCounter: Long = 0L,
  val isSquadFailed: Boolean = false,
  val failureReason: String? = null,
) {
  init {
    require(members.size == SQUAD_SIZE) { "SquadSurvivalState requires exactly $SQUAD_SIZE members." }
    require(ringsHeld >= 0) { "ringsHeld must be >= 0." }
  }

  val aliveCount: Int get() = members.count { it.isAlive }

  fun checkFailure(policy: SquadFailurePolicy): Boolean = when (policy) {
    SquadFailurePolicy.ALL_MEMBERS_DEFEATED -> members.all { it.isDefeated }
    SquadFailurePolicy.ANY_MEMBER_DEFEATED -> members.any { it.isDefeated }
  }

  /**
   * Applies incoming damage strictly to [slotIndex] using classic Sonic ring-shield protection:
   * - If the character is defeated or invulnerable (or the same [sourceId] is on duplicate-hit cooldown),
   *   the hit is blocked cleanly.
   * - If [ringsHeld] > 0 and [useRingProtection] is true, the squad drops up to
   *   [config.maxScatteredRingsPerHit] rings as deterministic recoverable [ScatteredRing]s
   *   and the character takes **0** HP damage.
   * - Otherwise HP damage is applied to [slotIndex] only.
   */
  fun applyHitToSlot(
    slotIndex: Int,
    sourceId: String,
    damageAmount: Int,
    worldX: Float,
    worldY: Float,
    config: SurvivalConfig,
    useRingProtection: Boolean = true,
    sourceDuplicateCooldownSeconds: Double = 0.25,
  ): Pair<SquadSurvivalState, IncomingHitResult> {
    val target = members[slotIndex]
    val duplicateBlocked = (target.hitSourceCooldowns[sourceId] ?: 0.0) > 0.0
    if (!target.isAlive || target.isInvulnerable || duplicateBlocked || damageAmount <= 0) {
      return this to IncomingHitResult(
        updatedSurvival = target,
        updatedRingsHeld = ringsHeld,
        newScatteredRings = emptyList(),
        hpLost = 0,
        ringsLost = 0,
        wasBlockedByInvulnerability = target.isInvulnerable || duplicateBlocked,
        newlyDefeated = false,
      )
    }

    val nextSourceCooldowns = target.hitSourceCooldowns + (sourceId to sourceDuplicateCooldownSeconds)
    if (useRingProtection && ringsHeld > 0) {
      val dropCount = minOf(ringsHeld, config.maxScatteredRingsPerHit)
      var seq = scatterSequenceCounter
      val dropped = List(dropCount) { idx ->
        seq += 1L
        val spread = if (dropCount == 1) 0f else ((idx.toFloat() / (dropCount - 1).toFloat()) * 2f - 1f)
        val vx = spread * 180f
        val vy = 260f + (1f - abs(spread)) * 140f
        ScatteredRing(
          id = "scatter_ring_$seq",
          x = worldX,
          y = worldY + 24f,
          velocityX = vx,
          velocityY = vy,
          remainingLifetimeSeconds = config.scatteredRingLifetimeSeconds,
          pickupDelayRemainingSeconds = config.scatteredRingPickupDelaySeconds,
          value = 1,
        )
      }
      val updatedMember = target.copy(
        invulnerabilityRemainingSeconds = config.defaultInvulnerabilitySeconds,
        hitSourceCooldowns = nextSourceCooldowns,
      )
      val updatedMembers = members.toMutableList().apply { this[slotIndex] = updatedMember }
      val nextState = copy(
        members = updatedMembers.toList(),
        ringsHeld = (ringsHeld - dropCount).coerceAtLeast(0),
        scatteredRings = scatteredRings + dropped,
        scatterSequenceCounter = seq,
      )
      return nextState to IncomingHitResult(
        updatedSurvival = updatedMember,
        updatedRingsHeld = nextState.ringsHeld,
        newScatteredRings = dropped,
        hpLost = 0,
        ringsLost = dropCount,
        wasBlockedByInvulnerability = false,
        newlyDefeated = false,
      )
    }

    val nextHp = (target.currentHp - damageAmount).coerceAtLeast(0)
    val hpLost = target.currentHp - nextHp
    val defeated = nextHp == 0
    val updatedMember = target.copy(
      currentHp = nextHp,
      isDefeated = defeated,
      invulnerabilityRemainingSeconds = config.defaultInvulnerabilitySeconds,
      totalDamageTaken = target.totalDamageTaken + hpLost,
      hitSourceCooldowns = nextSourceCooldowns,
    )
    val updatedMembers = members.toMutableList().apply { this[slotIndex] = updatedMember }
    val baseNext = copy(members = updatedMembers.toList())
    val failed = baseNext.checkFailure(config.squadFailurePolicy)
    val finalState = if (failed) {
      baseNext.copy(
        isSquadFailed = true,
        failureReason = "Squad defeated by $sourceId.",
      )
    } else {
      baseNext
    }
    return finalState to IncomingHitResult(
      updatedSurvival = updatedMember,
      updatedRingsHeld = ringsHeld,
      newScatteredRings = emptyList(),
      hpLost = hpLost,
      ringsLost = 0,
      wasBlockedByInvulnerability = false,
      newlyDefeated = defeated,
    )
  }

  /**
   * Advances invulnerability timers, duplicate-hit cooldowns, and scattered ring physics.
   */
  fun advanceTimersAndRings(
    stepSeconds: Double,
    floorY: Float,
    config: SurvivalConfig,
  ): SquadSurvivalState {
    val updatedMembers = members.map { it.decayTimers(stepSeconds) }
    val updatedRings = scatteredRings.mapNotNull { ring ->
      val nextLife = ring.remainingLifetimeSeconds - stepSeconds
      if (nextLife <= 0.0) {
        null
      } else {
        val nextVy = ring.velocityY - (config.scatteredRingGravityUnitsPerSecSq.toDouble() * stepSeconds).toFloat()
        var nextY = ring.y + (nextVy.toDouble() * stepSeconds).toFloat()
        var finalVy = nextVy
        if (nextY < floorY) {
          nextY = floorY
          finalVy = abs(nextVy) * 0.45f // Deterministic soft floor bounce
        }
        ring.copy(
          x = ring.x + (ring.velocityX.toDouble() * stepSeconds).toFloat(),
          y = nextY,
          velocityY = finalVy,
          remainingLifetimeSeconds = nextLife,
          pickupDelayRemainingSeconds = (ring.pickupDelayRemainingSeconds - stepSeconds).coerceAtLeast(0.0),
        )
      }
    }
    return copy(
      members = updatedMembers,
      scatteredRings = updatedRings,
    )
  }

  /**
   * Restores defeated or injured characters cleanly on checkpoint recovery.
   */
  fun restoreForCheckpointRecovery(config: SurvivalConfig): SquadSurvivalState {
    val restoredMembers = members.map { m ->
      val restoredHp = if (m.isDefeated) {
        (m.maxHp * config.revivalHpFraction).toInt().coerceIn(1, m.maxHp)
      } else {
        m.currentHp
      }
      m.copy(
        currentHp = restoredHp,
        isDefeated = false,
        invulnerabilityRemainingSeconds = config.defaultInvulnerabilitySeconds,
        hitSourceCooldowns = emptyMap(),
      )
    }
    return copy(
      members = restoredMembers,
      scatteredRings = emptyList(),
      isSquadFailed = false,
      failureReason = null,
    )
  }

  companion object {
    fun initialFor(
      characterIds: List<String> = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
      config: SurvivalConfig = SurvivalConfig(),
      initialRings: Int = 0,
    ): SquadSurvivalState = SquadSurvivalState(
      members = characterIds.mapIndexed { idx, id ->
        CharacterSurvivalState(
          slotIndex = idx,
          characterId = id,
          maxHp = config.defaultMaxHp,
          currentHp = config.defaultMaxHp,
        )
      },
      ringsHeld = initialRings.coerceAtLeast(0),
    )
  }
}
