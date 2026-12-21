package com.example.domain.simulation

import com.example.domain.jewelry.ChaosJewelryItem
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Spatial domain classification for reusable enemy archetypes.
 */
enum class EnemyDomain {
  GROUND,
  AIRBORNE,
}

/**
 * Reusable data-driven enemy archetype definition.
 * Behavior logic is decoupled via [behaviorId] and resolved through [EnemyBehaviorRegistry]
 * so new enemy archetypes can be added without modifying simulation controllers.
 */
data class EnemyArchetypeDefinition(
  val id: String,
  val displayLabel: String,
  val domain: EnemyDomain,
  val maxHp: Int,
  val armorDurability: Int = 0,
  val contactDamage: Int = 20,
  val attackDamage: Int = 15,
  val detectionRangeX: Float = 260f,
  val detectionRangeY: Float = 160f,
  val patrolSpeedUnitsPerSec: Float = 60f,
  val patrolHalfDistanceUnits: Float = 100f,
  val attackCooldownSeconds: Double = 1.6,
  val projectileSpeedUnitsPerSec: Float = 240f,
  val projectileRadiusUnits: Float = 14f,
  val projectileLifetimeSeconds: Double = 2.5,
  val halfWidth: Float = 24f,
  val halfHeight: Float = 24f,
  val defeatRingsReward: Int = 3,
  val defeatXpReward: Int = 25,
  val bonusItems: Map<String, Int> = emptyMap(),
  val behaviorId: String = DEFAULT_PATROL_GROUND_BEHAVIOR_ID,
  val equippedJewelry: ChaosJewelryItem? = null,
) {
  init {
    require(id.isNotBlank()) { "Enemy archetype id must not be blank." }
    require(displayLabel.isNotBlank()) { "Enemy displayLabel must not be blank." }
    require(maxHp > 0) { "maxHp must be > 0, got $maxHp." }
    require(armorDurability >= 0) { "armorDurability must be >= 0." }
    require(contactDamage >= 0) { "contactDamage must be >= 0." }
    require(attackDamage >= 0) { "attackDamage must be >= 0." }
    require(detectionRangeX.isFinite() && detectionRangeX >= 0f) { "detectionRangeX must be >= 0." }
    require(detectionRangeY.isFinite() && detectionRangeY >= 0f) { "detectionRangeY must be >= 0." }
    require(patrolSpeedUnitsPerSec.isFinite() && patrolSpeedUnitsPerSec >= 0f) {
      "patrolSpeedUnitsPerSec must be >= 0."
    }
    require(patrolHalfDistanceUnits.isFinite() && patrolHalfDistanceUnits >= 0f) {
      "patrolHalfDistanceUnits must be >= 0."
    }
    require(attackCooldownSeconds.isFinite() && attackCooldownSeconds > 0.0) {
      "attackCooldownSeconds must be > 0."
    }
    require(projectileSpeedUnitsPerSec.isFinite() && projectileSpeedUnitsPerSec > 0f) {
      "projectileSpeedUnitsPerSec must be > 0."
    }
    require(projectileRadiusUnits.isFinite() && projectileRadiusUnits > 0f) {
      "projectileRadiusUnits must be > 0."
    }
    require(projectileLifetimeSeconds.isFinite() && projectileLifetimeSeconds > 0.0) {
      "projectileLifetimeSeconds must be > 0."
    }
    require(halfWidth.isFinite() && halfWidth > 0f) { "halfWidth must be > 0." }
    require(halfHeight.isFinite() && halfHeight > 0f) { "halfHeight must be > 0." }
    require(defeatRingsReward >= 0) { "defeatRingsReward must be >= 0." }
    require(defeatXpReward >= 0) { "defeatXpReward must be >= 0." }
    require(behaviorId.isNotBlank()) { "behaviorId must not be blank." }
  }

  companion object {
    const val DEFAULT_PATROL_GROUND_BEHAVIOR_ID: String = "patrol_ground"
    const val DEFAULT_HOVER_AIRBORNE_BEHAVIOR_ID: String = "hover_airborne"
    const val DEFAULT_RANGED_BADNIK_BEHAVIOR_ID: String = "ranged_badnik"
  }
}

/**
 * Encounter placement descriptor for spawning a reusable enemy archetype into a stage.
 */
data class EnemySpawnDefinition(
  val enemyId: String,
  val archetypeId: String,
  val spawnX: Float,
  val spawnY: Float,
  val patrolHalfDistanceOverride: Float? = null,
) {
  init {
    require(enemyId.isNotBlank()) { "enemyId must not be blank." }
    require(archetypeId.isNotBlank()) { "archetypeId must not be blank." }
    require(spawnX.isFinite()) { "spawnX must be finite." }
    require(spawnY.isFinite()) { "spawnY must be finite." }
    require(patrolHalfDistanceOverride == null || (patrolHalfDistanceOverride.isFinite() && patrolHalfDistanceOverride >= 0f)) {
      "patrolHalfDistanceOverride must be null or finite >= 0."
    }
  }
}

/**
 * Active projectile fired by a ranged enemy archetype.
 */
data class EnemyProjectileState(
  val id: String,
  val sourceEnemyId: String,
  val x: Float,
  val y: Float,
  val velocityX: Float,
  val velocityY: Float,
  val radiusUnits: Float,
  val remainingLifetimeSeconds: Double,
  val damage: Int,
) {
  fun overlapsCharacter(worldX: Float, worldY: Float, characterHeightUnits: Float): Boolean {
    val charCenterY = worldY + characterHeightUnits * 0.5f
    val dx = worldX - x
    val dy = charCenterY - y
    val reach = radiusUnits + characterHeightUnits * 0.35f
    return dx * dx + dy * dy <= reach * reach
  }

  fun advance(stepSeconds: Double): EnemyProjectileState? {
    val nextLife = remainingLifetimeSeconds - stepSeconds
    if (nextLife <= 0.0) return null
    return copy(
      x = x + (velocityX.toDouble() * stepSeconds).toFloat(),
      y = y + (velocityY.toDouble() * stepSeconds).toFloat(),
      remainingLifetimeSeconds = nextLife,
    )
  }
}

/**
 * Deterministic runtime state of an active enemy instance.
 */
data class EnemyRuntimeState(
  val enemyId: String,
  val archetypeId: String,
  val domain: EnemyDomain,
  val spawnX: Float,
  val spawnY: Float,
  val x: Float,
  val y: Float,
  val currentHp: Int,
  val maxHp: Int,
  val armorDurability: Int,
  val patrolDirection: Float = 1f,
  val patrolHalfDistanceUnits: Float,
  val attackCooldownRemainingSeconds: Double = 0.0,
  val isAlerted: Boolean = false,
  val isDefeated: Boolean = false,
  val hoverPhaseSeconds: Double = 0.0,
) {
  init {
    require(enemyId.isNotBlank()) { "enemyId must not be blank." }
    require(maxHp > 0) { "maxHp must be > 0." }
    require(currentHp in 0..maxHp) { "currentHp must be in 0..$maxHp." }
    require(armorDurability >= 0) { "armorDurability must be >= 0." }
  }

  fun overlapsCharacter(
    worldX: Float,
    worldY: Float,
    characterHeightUnits: Float,
    archetype: EnemyArchetypeDefinition,
  ): Boolean {
    val charCenterY = worldY + characterHeightUnits * 0.5f
    val dx = abs(worldX - x)
    val dy = abs(charCenterY - y)
    return dx <= archetype.halfWidth + 16f && dy <= archetype.halfHeight + characterHeightUnits * 0.5f
  }

  /**
   * Resolves deterministic incoming damage against remaining [armorDurability] and [currentHp].
   * Always deals at least 1 damage on a valid hit so no enemy becomes soft-locked.
   */
  fun applyDamage(
    rawDamage: Int,
    armorBreakBonus: Int,
  ): EnemyDamageOutcome {
    if (isDefeated || rawDamage <= 0) {
      return EnemyDamageOutcome(
        updatedEnemy = this,
        damageApplied = 0,
        armorConsumed = 0,
        newlyDefeated = false,
      )
    }
    val effectiveArmor = (armorDurability - armorBreakBonus.coerceAtLeast(0)).coerceAtLeast(0)
    val damageApplied = (rawDamage - effectiveArmor).coerceAtLeast(1)
    val armorConsumed = if (armorDurability > 0) {
      minOf(armorDurability, maxOf(1, armorBreakBonus))
    } else {
      0
    }
    val nextArmor = (armorDurability - armorConsumed).coerceAtLeast(0)
    val nextHp = (currentHp - damageApplied).coerceAtLeast(0)
    val defeated = nextHp == 0
    return EnemyDamageOutcome(
      updatedEnemy = copy(
        currentHp = nextHp,
        armorDurability = nextArmor,
        isDefeated = defeated,
      ),
      damageApplied = damageApplied,
      armorConsumed = armorConsumed,
      newlyDefeated = defeated,
    )
  }

  companion object {
    fun spawnFrom(
      spawn: EnemySpawnDefinition,
      archetype: EnemyArchetypeDefinition,
    ): EnemyRuntimeState = EnemyRuntimeState(
      enemyId = spawn.enemyId,
      archetypeId = archetype.id,
      domain = archetype.domain,
      spawnX = spawn.spawnX,
      spawnY = spawn.spawnY,
      x = spawn.spawnX,
      y = spawn.spawnY,
      currentHp = archetype.maxHp,
      maxHp = archetype.maxHp,
      armorDurability = archetype.armorDurability,
      patrolDirection = -1f,
      patrolHalfDistanceUnits = spawn.patrolHalfDistanceOverride ?: archetype.patrolHalfDistanceUnits,
      attackCooldownRemainingSeconds = 0.0,
      isAlerted = false,
      isDefeated = false,
    )
  }
}

/**
 * Structured outcome of applying a character attack hit to an enemy.
 */
data class EnemyDamageOutcome(
  val updatedEnemy: EnemyRuntimeState,
  val damageApplied: Int,
  val armorConsumed: Int,
  val newlyDefeated: Boolean,
)

/**
 * Snapshot of an alive squad member passed to enemy behaviors without coupling to full stage state.
 */
data class CombatSquadTarget(
  val slotIndex: Int,
  val characterId: String,
  val worldX: Float,
  val worldY: Float,
  val centerY: Float,
  val currentHp: Int,
)

/**
 * Deterministic melee hit intent emitted by an enemy behavior during one fixed step.
 */
data class EnemyMeleeIntent(
  val sourceEnemyId: String,
  val targetSlotIndex: Int,
  val damage: Int,
)

/**
 * Result of advancing one enemy instance through its [EnemyBehaviorHandler] for a single fixed step.
 */
data class EnemyBehaviorStepResult(
  val updatedEnemy: EnemyRuntimeState,
  val spawnedProjectile: EnemyProjectileState? = null,
  val meleeIntent: EnemyMeleeIntent? = null,
  val nextProjectileSequence: Long,
)

/**
 * Extensible behavior handler interface enabling new enemy AI patterns without hardcoding
 * individual enemies into the simulation controller.
 */
interface EnemyBehaviorHandler {
  val behaviorId: String

  fun stepEnemy(
    enemy: EnemyRuntimeState,
    archetype: EnemyArchetypeDefinition,
    aliveTargets: List<CombatSquadTarget>,
    stepSeconds: Double,
    projectileSequence: Long,
  ): EnemyBehaviorStepResult
}

/**
 * Ground-based patrol behavior: paces deterministically between `[spawnX - patrolHalf, spawnX + patrolHalf]`,
 * alerts when an alive squad member enters detection range, and emits melee intents when close on cooldown.
 */
object PatrolGroundEnemyBehavior : EnemyBehaviorHandler {
  override val behaviorId: String = EnemyArchetypeDefinition.DEFAULT_PATROL_GROUND_BEHAVIOR_ID

  override fun stepEnemy(
    enemy: EnemyRuntimeState,
    archetype: EnemyArchetypeDefinition,
    aliveTargets: List<CombatSquadTarget>,
    stepSeconds: Double,
    projectileSequence: Long,
  ): EnemyBehaviorStepResult {
    if (enemy.isDefeated) {
      return EnemyBehaviorStepResult(enemy, nextProjectileSequence = projectileSequence)
    }

    val nextCooldown = (enemy.attackCooldownRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
    val nearestTarget = findNearestDetectedTarget(enemy, archetype, aliveTargets)
    var nextX = enemy.x
    var nextDir = enemy.patrolDirection
    var meleeIntent: EnemyMeleeIntent? = null
    var finalCooldown = nextCooldown

    if (nearestTarget != null) {
      val dx = nearestTarget.worldX - enemy.x
      val chaseSign = if (dx >= 0f) 1f else -1f
      nextDir = chaseSign
      val move = (archetype.patrolSpeedUnitsPerSec.toDouble() * stepSeconds).toFloat()
      val candidateX = nextX + chaseSign * move
      val minX = enemy.spawnX - enemy.patrolHalfDistanceUnits
      val maxX = enemy.spawnX + enemy.patrolHalfDistanceUnits
      nextX = if (enemy.patrolHalfDistanceUnits > 0f) candidateX.coerceIn(minX, maxX) else enemy.spawnX

      val closeX = abs(nearestTarget.worldX - nextX) <= archetype.halfWidth + 24f
      val closeY = abs(nearestTarget.centerY - enemy.y) <= archetype.halfHeight + 36f
      if (closeX && closeY && nextCooldown <= 0.0 && archetype.attackDamage > 0) {
        meleeIntent = EnemyMeleeIntent(
          sourceEnemyId = enemy.enemyId,
          targetSlotIndex = nearestTarget.slotIndex,
          damage = archetype.attackDamage,
        )
        finalCooldown = archetype.attackCooldownSeconds
      }
    } else if (enemy.patrolHalfDistanceUnits > 0f && archetype.patrolSpeedUnitsPerSec > 0f) {
      val minX = enemy.spawnX - enemy.patrolHalfDistanceUnits
      val maxX = enemy.spawnX + enemy.patrolHalfDistanceUnits
      var candidateX = nextX + nextDir * (archetype.patrolSpeedUnitsPerSec.toDouble() * stepSeconds).toFloat()
      if (candidateX <= minX) {
        candidateX = minX
        nextDir = 1f
      } else if (candidateX >= maxX) {
        candidateX = maxX
        nextDir = -1f
      }
      nextX = candidateX
    }

    return EnemyBehaviorStepResult(
      updatedEnemy = enemy.copy(
        x = nextX,
        patrolDirection = nextDir,
        attackCooldownRemainingSeconds = finalCooldown,
        isAlerted = nearestTarget != null,
      ),
      meleeIntent = meleeIntent,
      nextProjectileSequence = projectileSequence,
    )
  }
}

/**
 * Airborne hovering patrol behavior: patrols horizontally with deterministic triangular vertical
 * bobbing (no trig/platform variance) and fires a aimed projectile when a target is detected.
 */
object HoverAirborneEnemyBehavior : EnemyBehaviorHandler {
  override val behaviorId: String = EnemyArchetypeDefinition.DEFAULT_HOVER_AIRBORNE_BEHAVIOR_ID

  private const val BOB_CYCLE_SECONDS = 2.0
  private const val BOB_AMPLITUDE_UNITS = 18f

  override fun stepEnemy(
    enemy: EnemyRuntimeState,
    archetype: EnemyArchetypeDefinition,
    aliveTargets: List<CombatSquadTarget>,
    stepSeconds: Double,
    projectileSequence: Long,
  ): EnemyBehaviorStepResult {
    if (enemy.isDefeated) {
      return EnemyBehaviorStepResult(enemy, nextProjectileSequence = projectileSequence)
    }

    val nextPhase = (enemy.hoverPhaseSeconds + stepSeconds) % BOB_CYCLE_SECONDS
    val normalizedTri = (nextPhase / (BOB_CYCLE_SECONDS * 0.5)).toFloat()
    val triWave = if (normalizedTri <= 1f) normalizedTri * 2f - 1f else 3f - normalizedTri * 2f
    val nextY = enemy.spawnY + triWave * BOB_AMPLITUDE_UNITS

    var nextX = enemy.x
    var nextDir = enemy.patrolDirection
    if (enemy.patrolHalfDistanceUnits > 0f && archetype.patrolSpeedUnitsPerSec > 0f) {
      val minX = enemy.spawnX - enemy.patrolHalfDistanceUnits
      val maxX = enemy.spawnX + enemy.patrolHalfDistanceUnits
      var candidateX = nextX + nextDir * (archetype.patrolSpeedUnitsPerSec.toDouble() * stepSeconds).toFloat()
      if (candidateX <= minX) {
        candidateX = minX
        nextDir = 1f
      } else if (candidateX >= maxX) {
        candidateX = maxX
        nextDir = -1f
      }
      nextX = candidateX
    }

    val nextCooldown = (enemy.attackCooldownRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
    val target = findNearestDetectedTarget(enemy.copy(x = nextX, y = nextY), archetype, aliveTargets)
    var spawnedProj: EnemyProjectileState? = null
    var nextSeq = projectileSequence
    var finalCooldown = nextCooldown

    if (target != null && nextCooldown <= 0.0 && archetype.attackDamage > 0) {
      val dx = target.worldX - nextX
      val dy = target.centerY - nextY
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      nextSeq += 1L
      spawnedProj = EnemyProjectileState(
        id = "${enemy.enemyId}_proj_$nextSeq",
        sourceEnemyId = enemy.enemyId,
        x = nextX,
        y = nextY,
        velocityX = (dx / dist) * archetype.projectileSpeedUnitsPerSec,
        velocityY = (dy / dist) * archetype.projectileSpeedUnitsPerSec,
        radiusUnits = archetype.projectileRadiusUnits,
        remainingLifetimeSeconds = archetype.projectileLifetimeSeconds,
        damage = archetype.attackDamage,
      )
      finalCooldown = archetype.attackCooldownSeconds
    }

    return EnemyBehaviorStepResult(
      updatedEnemy = enemy.copy(
        x = nextX,
        y = nextY,
        patrolDirection = nextDir,
        attackCooldownRemainingSeconds = finalCooldown,
        isAlerted = target != null,
        hoverPhaseSeconds = nextPhase,
      ),
      spawnedProjectile = spawnedProj,
      nextProjectileSequence = nextSeq,
    )
  }
}

/**
 * Stationary or slow-patrol ranged badnik behavior that fires horizontal/aimed projectiles
 * deterministically on cooldown whenever an alive squad member enters detection range.
 */
object RangedBadnikEnemyBehavior : EnemyBehaviorHandler {
  override val behaviorId: String = EnemyArchetypeDefinition.DEFAULT_RANGED_BADNIK_BEHAVIOR_ID

  override fun stepEnemy(
    enemy: EnemyRuntimeState,
    archetype: EnemyArchetypeDefinition,
    aliveTargets: List<CombatSquadTarget>,
    stepSeconds: Double,
    projectileSequence: Long,
  ): EnemyBehaviorStepResult {
    if (enemy.isDefeated) {
      return EnemyBehaviorStepResult(enemy, nextProjectileSequence = projectileSequence)
    }

    val nextCooldown = (enemy.attackCooldownRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
    val target = findNearestDetectedTarget(enemy, archetype, aliveTargets)
    var spawnedProj: EnemyProjectileState? = null
    var nextSeq = projectileSequence
    var finalCooldown = nextCooldown
    var nextDir = enemy.patrolDirection

    if (target != null) {
      val dirSign = if (target.worldX >= enemy.x) 1f else -1f
      nextDir = dirSign
      if (nextCooldown <= 0.0 && archetype.attackDamage > 0) {
        nextSeq += 1L
        spawnedProj = EnemyProjectileState(
          id = "${enemy.enemyId}_proj_$nextSeq",
          sourceEnemyId = enemy.enemyId,
          x = enemy.x + dirSign * archetype.halfWidth,
          y = enemy.y,
          velocityX = dirSign * archetype.projectileSpeedUnitsPerSec,
          velocityY = 0f,
          radiusUnits = archetype.projectileRadiusUnits,
          remainingLifetimeSeconds = archetype.projectileLifetimeSeconds,
          damage = archetype.attackDamage,
        )
        finalCooldown = archetype.attackCooldownSeconds
      }
    }

    return EnemyBehaviorStepResult(
      updatedEnemy = enemy.copy(
        patrolDirection = nextDir,
        attackCooldownRemainingSeconds = finalCooldown,
        isAlerted = target != null,
      ),
      spawnedProjectile = spawnedProj,
      nextProjectileSequence = nextSeq,
    )
  }
}

private fun findNearestDetectedTarget(
  enemy: EnemyRuntimeState,
  archetype: EnemyArchetypeDefinition,
  aliveTargets: List<CombatSquadTarget>,
): CombatSquadTarget? = aliveTargets
  .filter { target ->
    abs(target.worldX - enemy.x) <= archetype.detectionRangeX &&
      abs(target.centerY - enemy.y) <= archetype.detectionRangeY
  }
  .minWithOrNull(
    compareBy<CombatSquadTarget>(
      { abs(it.worldX - enemy.x) * abs(it.worldX - enemy.x) + abs(it.centerY - enemy.y) * abs(it.centerY - enemy.y) },
      { it.slotIndex },
    ),
  )

/**
 * Immutable registry mapping behavior IDs to [EnemyBehaviorHandler] implementations.
 */
class EnemyBehaviorRegistry(
  handlersById: Map<String, EnemyBehaviorHandler>,
) {
  private val handlers: Map<String, EnemyBehaviorHandler> = handlersById.toMap()

  fun handlerFor(behaviorId: String): EnemyBehaviorHandler? = handlers[behaviorId]

  fun registeredBehaviorIds(): Set<String> = handlers.keys

  fun withHandler(handler: EnemyBehaviorHandler): EnemyBehaviorRegistry {
    val updated = handlers.toMutableMap()
    updated[handler.behaviorId] = handler
    return EnemyBehaviorRegistry(updated)
  }

  companion object {
    fun default(): EnemyBehaviorRegistry = EnemyBehaviorRegistry(
      mapOf(
        PatrolGroundEnemyBehavior.behaviorId to PatrolGroundEnemyBehavior,
        HoverAirborneEnemyBehavior.behaviorId to HoverAirborneEnemyBehavior,
        RangedBadnikEnemyBehavior.behaviorId to RangedBadnikEnemyBehavior,
      ),
    )

    /**
     * Reusable starter archetype library covering ground patrol, airborne hover,
     * and ranged turret archetypes — referenced by ID without hardcoding enemies in controllers.
     */
    fun defaultArchetypes(): Map<String, EnemyArchetypeDefinition> = mapOf(
      "badnik_ground_patrol" to EnemyArchetypeDefinition(
        id = "badnik_ground_patrol",
        displayLabel = "Ground Patrol Badnik",
        domain = EnemyDomain.GROUND,
        maxHp = 36,
        armorDurability = 0,
        contactDamage = 18,
        attackDamage = 16,
        detectionRangeX = 240f,
        detectionRangeY = 120f,
        patrolSpeedUnitsPerSec = 65f,
        patrolHalfDistanceUnits = 90f,
        attackCooldownSeconds = 1.4,
        defeatRingsReward = 3,
        defeatXpReward = 25,
        behaviorId = EnemyArchetypeDefinition.DEFAULT_PATROL_GROUND_BEHAVIOR_ID,
      ),
      "badnik_armored_beetle" to EnemyArchetypeDefinition(
        id = "badnik_armored_beetle",
        displayLabel = "Armored Beetle Badnik",
        domain = EnemyDomain.GROUND,
        maxHp = 54,
        armorDurability = 8,
        contactDamage = 24,
        attackDamage = 22,
        detectionRangeX = 220f,
        detectionRangeY = 110f,
        patrolSpeedUnitsPerSec = 45f,
        patrolHalfDistanceUnits = 70f,
        attackCooldownSeconds = 1.8,
        defeatRingsReward = 5,
        defeatXpReward = 40,
        behaviorId = EnemyArchetypeDefinition.DEFAULT_PATROL_GROUND_BEHAVIOR_ID,
      ),
      "badnik_air_hover" to EnemyArchetypeDefinition(
        id = "badnik_air_hover",
        displayLabel = "Hover Drone Badnik",
        domain = EnemyDomain.AIRBORNE,
        maxHp = 28,
        armorDurability = 0,
        contactDamage = 15,
        attackDamage = 14,
        detectionRangeX = 320f,
        detectionRangeY = 220f,
        patrolSpeedUnitsPerSec = 70f,
        patrolHalfDistanceUnits = 110f,
        attackCooldownSeconds = 1.6,
        projectileSpeedUnitsPerSec = 260f,
        defeatRingsReward = 4,
        defeatXpReward = 35,
        behaviorId = EnemyArchetypeDefinition.DEFAULT_HOVER_AIRBORNE_BEHAVIOR_ID,
      ),
      "badnik_ranged_turret" to EnemyArchetypeDefinition(
        id = "badnik_ranged_turret",
        displayLabel = "Ranged Turret Badnik",
        domain = EnemyDomain.GROUND,
        maxHp = 40,
        armorDurability = 4,
        contactDamage = 15,
        attackDamage = 18,
        detectionRangeX = 420f,
        detectionRangeY = 160f,
        patrolSpeedUnitsPerSec = 0f,
        patrolHalfDistanceUnits = 0f,
        attackCooldownSeconds = 1.8,
        projectileSpeedUnitsPerSec = 280f,
        defeatRingsReward = 4,
        defeatXpReward = 35,
        behaviorId = EnemyArchetypeDefinition.DEFAULT_RANGED_BADNIK_BEHAVIOR_ID,
      ),
    )
  }
}
