package com.example.domain.simulation

import com.example.domain.jewelry.ChaosJewelryItem
import kotlin.math.abs

/**
 * Explicit boss encounter combat state machine phases.
 * Referenced by [CombatEvent.BossPhaseChanged] in `CombatFoundation.kt`.
 */
enum class BossCombatPhase {
  IDLE,
  TELEGRAPHING,
  ATTACKING,
  RECOVERY,
  VULNERABLE,
  DEFEATED,
}

/**
 * Configurable single attack pattern entry in a boss's deterministic rotation.
 */
data class BossAttackPattern(
  val id: String,
  val telegraphSeconds: Double = 0.60,
  val activeSeconds: Double = 0.45,
  val recoverySeconds: Double = 0.40,
  val vulnerabilitySeconds: Double = 1.20,
  val damage: Int = 25,
  val projectileSpeedUnitsPerSec: Float = 280f,
  val projectileCount: Int = 1,
  val verticalOffsetY: Float = 0f,
  val targetLowestHp: Boolean = false,
) {
  init {
    require(id.isNotBlank()) { "BossAttackPattern id must not be blank." }
    require(telegraphSeconds.isFinite() && telegraphSeconds >= 0.0) { "telegraphSeconds must be >= 0." }
    require(activeSeconds.isFinite() && activeSeconds >= 0.0) { "activeSeconds must be >= 0." }
    require(recoverySeconds.isFinite() && recoverySeconds >= 0.0) { "recoverySeconds must be >= 0." }
    require(vulnerabilitySeconds.isFinite() && vulnerabilitySeconds >= 0.0) { "vulnerabilitySeconds must be >= 0." }
    require(damage >= 0) { "damage must be >= 0." }
    require(projectileSpeedUnitsPerSec.isFinite() && projectileSpeedUnitsPerSec > 0f) {
      "projectileSpeedUnitsPerSec must be > 0."
    }
    require(projectileCount >= 0) { "projectileCount must be >= 0." }
  }
}

/**
 * Reusable data-driven boss definition.
 * Individual boss combat AI is decoupled via [behaviorId] and resolved via [BossBehaviorRegistry].
 */
data class BossDefinition(
  val bossId: String,
  val displayLabel: String,
  val maxHp: Int,
  val armorDurability: Int = 0,
  val vulnerableDamageMultiplier: Float = 1.5f,
  val patterns: List<BossAttackPattern>,
  val halfWidth: Float = 44f,
  val halfHeight: Float = 44f,
  val moveSpeedUnitsPerSec: Float = 90f,
  val defeatRingsReward: Int = 25,
  val defeatXpReward: Int = 200,
  val bonusItems: Map<String, Int> = emptyMap(),
  val behaviorId: String = DEFAULT_PATTERNED_BOSS_BEHAVIOR_ID,
  val equippedJewelry: ChaosJewelryItem? = null,
) {
  init {
    require(bossId.isNotBlank()) { "bossId must not be blank." }
    require(displayLabel.isNotBlank()) { "displayLabel must not be blank." }
    require(maxHp > 0) { "maxHp must be > 0." }
    require(armorDurability >= 0) { "armorDurability must be >= 0." }
    require(vulnerableDamageMultiplier.isFinite() && vulnerableDamageMultiplier >= 1.0f) {
      "vulnerableDamageMultiplier must be >= 1.0."
    }
    require(patterns.isNotEmpty()) { "BossDefinition must include at least one BossAttackPattern." }
    require(halfWidth.isFinite() && halfWidth > 0f) { "halfWidth must be > 0." }
    require(halfHeight.isFinite() && halfHeight > 0f) { "halfHeight must be > 0." }
    require(moveSpeedUnitsPerSec.isFinite() && moveSpeedUnitsPerSec >= 0f) { "moveSpeedUnitsPerSec must be >= 0." }
    require(defeatRingsReward >= 0) { "defeatRingsReward must be >= 0." }
    require(defeatXpReward >= 0) { "defeatXpReward must be >= 0." }
    require(behaviorId.isNotBlank()) { "behaviorId must not be blank." }
  }

  companion object {
    const val DEFAULT_PATTERNED_BOSS_BEHAVIOR_ID: String = "patterned_boss"
  }
}

/**
 * Active projectile fired by a boss encounter pattern.
 */
data class BossProjectileState(
  val id: String,
  val sourceBossId: String,
  val patternId: String,
  val x: Float,
  val y: Float,
  val velocityX: Float,
  val velocityY: Float,
  val radiusUnits: Float = 18f,
  val remainingLifetimeSeconds: Double = 3.5,
  val damage: Int,
) {
  fun overlapsCharacter(worldX: Float, worldY: Float, characterHeightUnits: Float): Boolean {
    val charCenterY = worldY + characterHeightUnits * 0.5f
    val dx = worldX - x
    val dy = charCenterY - y
    val reach = radiusUnits + characterHeightUnits * 0.35f
    return dx * dx + dy * dy <= reach * reach
  }

  fun advance(stepSeconds: Double, arenaStartX: Float, arenaEndX: Float): BossProjectileState? {
    val nextLife = remainingLifetimeSeconds - stepSeconds
    if (nextLife <= 0.0) return null
    val nextX = x + (velocityX.toDouble() * stepSeconds).toFloat()
    val nextY = y + (velocityY.toDouble() * stepSeconds).toFloat()
    if (nextX < arenaStartX - 120f || nextX > arenaEndX + 120f) return null
    return copy(
      x = nextX,
      y = nextY,
      remainingLifetimeSeconds = nextLife,
    )
  }
}

/**
 * Deterministic runtime state for an active boss encounter.
 */
data class BossRuntimeState(
  val encounterId: String,
  val bossId: String,
  val arenaStartX: Float,
  val arenaEndX: Float,
  val x: Float,
  val y: Float,
  val currentHp: Int,
  val maxHp: Int,
  val armorDurability: Int,
  val phase: BossCombatPhase = BossCombatPhase.IDLE,
  val activePatternIndex: Int = 0,
  val phaseTimerRemainingSeconds: Double = 0.0,
  val attackExecutedThisCycle: Boolean = false,
  val activeProjectiles: List<BossProjectileState> = emptyList(),
  val projectileSeq: Long = 0L,
  val targetSlotIndex: Int? = null,
  val isDefeated: Boolean = false,
) {
  init {
    require(encounterId.isNotBlank()) { "encounterId must not be blank." }
    require(bossId.isNotBlank()) { "bossId must not be blank." }
    require(arenaStartX.isFinite() && arenaEndX.isFinite() && arenaStartX < arenaEndX) {
      "BossRuntimeState requires finite arenaStartX < arenaEndX."
    }
    require(maxHp > 0) { "maxHp must be > 0." }
    require(currentHp in 0..maxHp) { "currentHp must be in 0..$maxHp." }
  }

  fun clampX(candidateX: Float, halfWidth: Float): Float {
    val minX = arenaStartX + halfWidth
    val maxX = arenaEndX - halfWidth
    return if (minX <= maxX) candidateX.coerceIn(minX, maxX) else (arenaStartX + arenaEndX) * 0.5f
  }

  fun overlapsCharacter(
    worldX: Float,
    worldY: Float,
    characterHeightUnits: Float,
    definition: BossDefinition,
  ): Boolean {
    val charCenterY = worldY + characterHeightUnits * 0.5f
    val dx = abs(worldX - x)
    val dy = abs(charCenterY - y)
    return dx <= definition.halfWidth + 18f && dy <= definition.halfHeight + characterHeightUnits * 0.5f
  }

  /**
   * Resolves deterministic incoming character attack damage against the boss.
   * Applies [definition.vulnerableDamageMultiplier] strictly during [BossCombatPhase.VULNERABLE].
   */
  fun applyDamage(
    rawDamage: Int,
    armorBreakBonus: Int,
    definition: BossDefinition,
  ): BossDamageOutcome {
    if (isDefeated || rawDamage <= 0) {
      return BossDamageOutcome(
        updatedBoss = this,
        damageApplied = 0,
        wasVulnerableWindow = phase == BossCombatPhase.VULNERABLE,
        newlyDefeated = false,
      )
    }

    val isVulnerable = phase == BossCombatPhase.VULNERABLE
    val effectiveArmor = if (isVulnerable) {
      0
    } else {
      (armorDurability - armorBreakBonus.coerceAtLeast(0)).coerceAtLeast(0)
    }
    val mitigated = (rawDamage - effectiveArmor).coerceAtLeast(1)
    val multiplied = if (isVulnerable) {
      (mitigated.toFloat() * definition.vulnerableDamageMultiplier).toInt().coerceAtLeast(mitigated)
    } else {
      mitigated
    }
    val nextHp = (currentHp - multiplied).coerceAtLeast(0)
    val defeated = nextHp == 0
    val nextPhase = if (defeated) BossCombatPhase.DEFEATED else phase
    return BossDamageOutcome(
      updatedBoss = copy(
        currentHp = nextHp,
        phase = nextPhase,
        isDefeated = defeated,
        activeProjectiles = if (defeated) emptyList() else activeProjectiles,
      ),
      damageApplied = currentHp - nextHp,
      wasVulnerableWindow = isVulnerable,
      newlyDefeated = defeated,
    )
  }

  companion object {
    fun spawnForEncounter(
      encounter: BossEncounterState,
      definition: BossDefinition,
      defaultFloorY: Float,
    ): BossRuntimeState {
      val arenaSpawnX = (encounter.arenaEndX - definition.halfWidth - 60f)
        .coerceIn(encounter.arenaStartX + definition.halfWidth, encounter.arenaEndX - definition.halfWidth)
      val firstPattern = definition.patterns.first()
      return BossRuntimeState(
        encounterId = encounter.encounterId,
        bossId = definition.bossId,
        arenaStartX = encounter.arenaStartX,
        arenaEndX = encounter.arenaEndX,
        x = arenaSpawnX,
        y = defaultFloorY + definition.halfHeight,
        currentHp = definition.maxHp,
        maxHp = definition.maxHp,
        armorDurability = definition.armorDurability,
        phase = BossCombatPhase.TELEGRAPHING,
        activePatternIndex = 0,
        phaseTimerRemainingSeconds = firstPattern.telegraphSeconds,
        attackExecutedThisCycle = false,
      )
    }
  }
}

/**
 * Structured outcome of applying a character hit to an active boss.
 */
data class BossDamageOutcome(
  val updatedBoss: BossRuntimeState,
  val damageApplied: Int,
  val wasVulnerableWindow: Boolean,
  val newlyDefeated: Boolean,
)

/**
 * Result of advancing one boss encounter through its [BossBehaviorHandler] for a single fixed step.
 */
data class BossBehaviorStepResult(
  val updatedBoss: BossRuntimeState,
  val phaseChangedEvent: CombatEvent.BossPhaseChanged? = null,
)

/**
 * Extensible boss AI handler interface allowing custom boss mechanics without changing controllers.
 */
interface BossBehaviorHandler {
  val behaviorId: String

  fun stepBoss(
    boss: BossRuntimeState,
    definition: BossDefinition,
    aliveTargets: List<CombatSquadTarget>,
    stepSeconds: Double,
  ): BossBehaviorStepResult
}

/**
 * Default deterministic patterned boss behavior cycling cleanly through:
 * `IDLE/TELEGRAPHING -> ATTACKING -> RECOVERY -> VULNERABLE -> next pattern TELEGRAPHING`.
 * Strictly clamps boss horizontal position inside arena boundaries on every fixed step.
 */
object PatternedBossBehavior : BossBehaviorHandler {
  override val behaviorId: String = BossDefinition.DEFAULT_PATTERNED_BOSS_BEHAVIOR_ID

  override fun stepBoss(
    boss: BossRuntimeState,
    definition: BossDefinition,
    aliveTargets: List<CombatSquadTarget>,
    stepSeconds: Double,
  ): BossBehaviorStepResult {
    if (boss.isDefeated || boss.phase == BossCombatPhase.DEFEATED) {
      return BossBehaviorStepResult(boss)
    }

    val advancedProjectiles = boss.activeProjectiles.mapNotNull { proj ->
      proj.advance(stepSeconds, boss.arenaStartX, boss.arenaEndX)
    }

    val patternIndex = boss.activePatternIndex.coerceIn(0, definition.patterns.lastIndex)
    val pattern = definition.patterns[patternIndex]

    val selectedTarget = if (pattern.targetLowestHp) {
      aliveTargets.minWithOrNull(compareBy({ it.currentHp }, { it.slotIndex }))
    } else {
      aliveTargets.minWithOrNull(compareBy({ abs(it.worldX - boss.x) }, { it.slotIndex }))
    }

    // Subtle deterministic horizontal drift toward arena center or away from target, always clamped.
    var nextX = boss.x
    if (definition.moveSpeedUnitsPerSec > 0f && boss.phase == BossCombatPhase.ATTACKING && selectedTarget != null) {
      val desiredX = (boss.arenaStartX + boss.arenaEndX) * 0.5f +
        if (selectedTarget.worldX < (boss.arenaStartX + boss.arenaEndX) * 0.5f) {
          (boss.arenaEndX - boss.arenaStartX) * 0.25f
        } else {
          -(boss.arenaEndX - boss.arenaStartX) * 0.25f
        }
      val delta = desiredX - nextX
      val maxMove = (definition.moveSpeedUnitsPerSec.toDouble() * stepSeconds).toFloat()
      nextX = if (abs(delta) <= maxMove) desiredX else nextX + (if (delta > 0f) maxMove else -maxMove)
    }
    nextX = boss.clampX(nextX, definition.halfWidth)

    var nextPhase = boss.phase
    var nextTimer = (boss.phaseTimerRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
    var nextPatternIdx = patternIndex
    var attackExecuted = boss.attackExecutedThisCycle
    var nextSeq = boss.projectileSeq
    val spawnedProjectiles = mutableListOf<BossProjectileState>()
    var emittedEvent: CombatEvent.BossPhaseChanged? = null

    if (nextPhase == BossCombatPhase.IDLE) {
      nextPhase = BossCombatPhase.TELEGRAPHING
      nextTimer = pattern.telegraphSeconds
      attackExecuted = false
      emittedEvent = CombatEvent.BossPhaseChanged(
        encounterId = boss.encounterId,
        bossId = boss.bossId,
        newPhase = nextPhase,
        activePatternId = pattern.id,
      )
    } else if (nextPhase == BossCombatPhase.ATTACKING && !attackExecuted) {
      attackExecuted = true
      if (pattern.projectileCount > 0 && pattern.damage > 0) {
        val dirX = if (selectedTarget != null && selectedTarget.worldX > nextX) 1f else -1f
        val count = pattern.projectileCount
        for (i in 0 until count) {
          nextSeq += 1L
          val spreadY = if (count == 1) 0f else ((i.toFloat() / (count - 1).toFloat()) * 2f - 1f) * 65f
          spawnedProjectiles.add(
            BossProjectileState(
              id = "${boss.encounterId}_bproj_$nextSeq",
              sourceBossId = boss.bossId,
              patternId = pattern.id,
              x = nextX + dirX * definition.halfWidth,
              y = boss.y + pattern.verticalOffsetY,
              velocityX = dirX * pattern.projectileSpeedUnitsPerSec,
              velocityY = spreadY,
              damage = pattern.damage,
            ),
          )
        }
      }
    }

    if (nextTimer <= 0.0) {
      when (nextPhase) {
        BossCombatPhase.TELEGRAPHING -> {
          nextPhase = BossCombatPhase.ATTACKING
          nextTimer = pattern.activeSeconds
          attackExecuted = false
          emittedEvent = CombatEvent.BossPhaseChanged(
            encounterId = boss.encounterId,
            bossId = boss.bossId,
            newPhase = nextPhase,
            activePatternId = pattern.id,
          )
        }

        BossCombatPhase.ATTACKING -> {
          // Execute immediately if activeSeconds was 0.0 and attack hadn't fired yet.
          if (!attackExecuted && pattern.projectileCount > 0 && pattern.damage > 0) {
            attackExecuted = true
            val dirX = if (selectedTarget != null && selectedTarget.worldX > nextX) 1f else -1f
            nextSeq += 1L
            spawnedProjectiles.add(
              BossProjectileState(
                id = "${boss.encounterId}_bproj_$nextSeq",
                sourceBossId = boss.bossId,
                patternId = pattern.id,
                x = nextX + dirX * definition.halfWidth,
                y = boss.y + pattern.verticalOffsetY,
                velocityX = dirX * pattern.projectileSpeedUnitsPerSec,
                velocityY = 0f,
                damage = pattern.damage,
              ),
            )
          }
          nextPhase = BossCombatPhase.RECOVERY
          nextTimer = pattern.recoverySeconds
          emittedEvent = CombatEvent.BossPhaseChanged(
            encounterId = boss.encounterId,
            bossId = boss.bossId,
            newPhase = nextPhase,
            activePatternId = pattern.id,
          )
        }

        BossCombatPhase.RECOVERY -> {
          nextPhase = BossCombatPhase.VULNERABLE
          nextTimer = pattern.vulnerabilitySeconds
          emittedEvent = CombatEvent.BossPhaseChanged(
            encounterId = boss.encounterId,
            bossId = boss.bossId,
            newPhase = nextPhase,
            activePatternId = pattern.id,
          )
        }

        BossCombatPhase.VULNERABLE -> {
          nextPatternIdx = (patternIndex + 1) % definition.patterns.size
          val nextPat = definition.patterns[nextPatternIdx]
          nextPhase = BossCombatPhase.TELEGRAPHING
          nextTimer = nextPat.telegraphSeconds
          attackExecuted = false
          emittedEvent = CombatEvent.BossPhaseChanged(
            encounterId = boss.encounterId,
            bossId = boss.bossId,
            newPhase = nextPhase,
            activePatternId = nextPat.id,
          )
        }

        BossCombatPhase.IDLE,
        BossCombatPhase.DEFEATED,
        -> Unit
      }
    }

    return BossBehaviorStepResult(
      updatedBoss = boss.copy(
        x = nextX,
        phase = nextPhase,
        activePatternIndex = nextPatternIdx,
        phaseTimerRemainingSeconds = nextTimer,
        attackExecutedThisCycle = attackExecuted,
        activeProjectiles = advancedProjectiles + spawnedProjectiles,
        projectileSeq = nextSeq,
        targetSlotIndex = selectedTarget?.slotIndex,
      ),
      phaseChangedEvent = emittedEvent,
    )
  }
}

/**
 * Immutable registry mapping behavior IDs to [BossBehaviorHandler] implementations.
 */
class BossBehaviorRegistry(
  handlersById: Map<String, BossBehaviorHandler>,
) {
  private val handlers: Map<String, BossBehaviorHandler> = handlersById.toMap()

  fun handlerFor(behaviorId: String): BossBehaviorHandler? = handlers[behaviorId]

  fun registeredBehaviorIds(): Set<String> = handlers.keys

  fun withHandler(handler: BossBehaviorHandler): BossBehaviorRegistry {
    val updated = handlers.toMutableMap()
    updated[handler.behaviorId] = handler
    return BossBehaviorRegistry(updated)
  }

  companion object {
    fun default(): BossBehaviorRegistry = BossBehaviorRegistry(
      mapOf(PatternedBossBehavior.behaviorId to PatternedBossBehavior),
    )

    /**
     * Reusable generic boss definition fallback when a stage trigger references a boss ID
     * not explicitly registered by caller configuration.
     */
    fun genericBossDefinition(bossId: String): BossDefinition = BossDefinition(
      bossId = bossId,
      displayLabel = "Boss Encounter ($bossId)",
      maxHp = 180,
      armorDurability = 4,
      vulnerableDamageMultiplier = 1.5f,
      patterns = listOf(
        BossAttackPattern(
          id = "burst_shot",
          telegraphSeconds = 0.60,
          activeSeconds = 0.40,
          recoverySeconds = 0.40,
          vulnerabilitySeconds = 1.25,
          damage = 22,
          projectileSpeedUnitsPerSec = 260f,
          projectileCount = 1,
        ),
        BossAttackPattern(
          id = "spread_volley",
          telegraphSeconds = 0.75,
          activeSeconds = 0.50,
          recoverySeconds = 0.45,
          vulnerabilitySeconds = 1.40,
          damage = 20,
          projectileSpeedUnitsPerSec = 240f,
          projectileCount = 3,
          targetLowestHp = true,
        ),
      ),
    )
  }
}
