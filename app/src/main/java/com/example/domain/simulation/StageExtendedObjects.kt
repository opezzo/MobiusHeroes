package com.example.domain.simulation

import com.example.domain.level.BossEncounterReference
import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectPlacement
import com.example.domain.level.LevelObjectTypes
import kotlin.math.abs

/**
 * Breakable wall obstacle that blocks passage until a capable squad member breaks through it.
 * Once broken, the wall remains open for the remainder of the stage so trailing members pass freely.
 */
data class BreakableWallDefinition(
  val id: String,
  val x: Float,
  val minY: Float,
  val maxY: Float,
  val halfThicknessUnits: Float = DEFAULT_HALF_THICKNESS_UNITS,
  val requiredTraversalTag: String? = null,
) {
  init {
    require(id.isNotBlank()) { "BreakableWallDefinition.id must not be blank." }
    require(x.isFinite()) { "BreakableWallDefinition.x must be finite." }
    require(minY.isFinite() && maxY.isFinite() && minY < maxY) {
      "BreakableWallDefinition '$id' requires minY ($minY) < maxY ($maxY)."
    }
    require(halfThicknessUnits.isFinite() && halfThicknessUnits >= 0f) {
      "halfThicknessUnits must be finite and >= 0."
    }
  }

  val frontFaceX: Float get() = x - halfThicknessUnits

  fun overlapsVertically(characterY: Float, characterHeightUnits: Float): Boolean =
    characterY + characterHeightUnits > minY && characterY < maxY

  companion object {
    const val DEFAULT_HALF_THICKNESS_UNITS: Float = 16f
  }
}

/**
 * Elevated or sloped zip-rail supporting independent squad member attachment and traversal.
 */
data class ZipRailDefinition(
  val id: String,
  val startX: Float,
  val endX: Float,
  val startY: Float,
  val endY: Float,
  val grabToleranceY: Float = DEFAULT_GRAB_TOLERANCE_Y,
  val railSpeedBonusUnitsPerSec: Float = DEFAULT_RAIL_SPEED_BONUS,
  val regrabCooldownSeconds: Double = DEFAULT_REGRAB_COOLDOWN_SECONDS,
) {
  init {
    require(id.isNotBlank()) { "ZipRailDefinition.id must not be blank." }
    require(startX.isFinite() && endX.isFinite() && startX < endX) {
      "ZipRailDefinition '$id' requires startX ($startX) < endX ($endX)."
    }
    require(startY.isFinite() && endY.isFinite()) { "ZipRailDefinition Y values must be finite." }
    require(grabToleranceY.isFinite() && grabToleranceY > 0f) { "grabToleranceY must be > 0." }
    require(railSpeedBonusUnitsPerSec.isFinite() && railSpeedBonusUnitsPerSec >= 0f) {
      "railSpeedBonusUnitsPerSec must be finite and >= 0."
    }
    require(regrabCooldownSeconds.isFinite() && regrabCooldownSeconds >= 0.0) {
      "regrabCooldownSeconds must be finite and >= 0."
    }
  }

  fun elevationAt(worldX: Float): Float {
    val t = ((worldX.toDouble() - startX.toDouble()) / (endX.toDouble() - startX.toDouble()))
      .coerceIn(0.0, 1.0)
    return (startY.toDouble() + (endY.toDouble() - startY.toDouble()) * t).toFloat()
  }

  fun canGrab(worldX: Float, worldY: Float): Boolean =
    worldX in startX..endX && abs(worldY - elevationAt(worldX)) <= grabToleranceY

  companion object {
    const val DEFAULT_GRAB_TOLERANCE_Y: Float = 36f
    const val DEFAULT_RAIL_SPEED_BONUS: Float = 140f
    const val DEFAULT_REGRAB_COOLDOWN_SECONDS: Double = 0.25
  }
}

/**
 * Deterministic periodic projectile-firing turret hazard (`hazard.turret_badnik`).
 */
data class TurretBadnikDefinition(
  val id: String,
  val x: Float,
  val y: Float,
  val fireIntervalSeconds: Double = DEFAULT_FIRE_INTERVAL_SECONDS,
  val initialDelaySeconds: Double = DEFAULT_INITIAL_DELAY_SECONDS,
  val projectileSpeedUnitsPerSec: Float = DEFAULT_PROJECTILE_SPEED,
  val projectileDirectionX: Float = -1f, // -1f fires left toward advancing squad
  val projectileRadiusUnits: Float = DEFAULT_PROJECTILE_RADIUS,
  val projectileLifetimeSeconds: Double = DEFAULT_PROJECTILE_LIFETIME_SECONDS,
  val damage: Int = 1,
  val knockbackVelocityY: Float = HazardDefinition.DEFAULT_KNOCKBACK_VELOCITY_Y,
  val invulnerabilityDurationSeconds: Double = HazardDefinition.DEFAULT_INVULNERABILITY_SECONDS,
  val activationRangeUnits: Float = DEFAULT_ACTIVATION_RANGE_UNITS,
) {
  init {
    require(id.isNotBlank()) { "TurretBadnikDefinition.id must not be blank." }
    require(x.isFinite() && y.isFinite()) { "Turret position must be finite." }
    require(fireIntervalSeconds.isFinite() && fireIntervalSeconds > 0.0) { "fireIntervalSeconds must be > 0." }
    require(initialDelaySeconds.isFinite() && initialDelaySeconds >= 0.0) { "initialDelaySeconds must be >= 0." }
    require(projectileSpeedUnitsPerSec.isFinite() && projectileSpeedUnitsPerSec > 0f) {
      "projectileSpeedUnitsPerSec must be > 0."
    }
    require(projectileDirectionX.isFinite() && projectileDirectionX != 0f) {
      "projectileDirectionX must be finite and non-zero."
    }
    require(projectileRadiusUnits.isFinite() && projectileRadiusUnits > 0f) { "projectileRadiusUnits must be > 0." }
    require(projectileLifetimeSeconds.isFinite() && projectileLifetimeSeconds > 0.0) {
      "projectileLifetimeSeconds must be > 0."
    }
    require(damage >= 0) { "damage must be >= 0." }
    require(activationRangeUnits.isFinite() && activationRangeUnits > 0f) { "activationRangeUnits must be > 0." }
  }

  companion object {
    const val DEFAULT_FIRE_INTERVAL_SECONDS: Double = 1.50
    const val DEFAULT_INITIAL_DELAY_SECONDS: Double = 0.25
    const val DEFAULT_PROJECTILE_SPEED: Float = 260f
    const val DEFAULT_PROJECTILE_RADIUS: Float = 14f
    const val DEFAULT_PROJECTILE_LIFETIME_SECONDS: Double = 3.0
    const val DEFAULT_ACTIVATION_RANGE_UNITS: Float = 1200f
  }
}

/**
 * Active turret projectile tracked deterministically across fixed simulation steps.
 */
data class ActiveTurretProjectile(
  val id: String,
  val sourceTurretId: String,
  val x: Float,
  val y: Float,
  val velocityX: Float,
  val radiusUnits: Float,
  val remainingLifetimeSeconds: Double,
  val damage: Int,
  val knockbackVelocityY: Float,
  val invulnerabilityDurationSeconds: Double,
) {
  fun overlapsCharacter(worldX: Float, worldY: Float, characterHeightUnits: Float): Boolean {
    val charCenterY = worldY + characterHeightUnits * 0.5f
    val dx = worldX - x
    val dy = charCenterY - y
    val reach = radiusUnits + characterHeightUnits * 0.35f
    return dx * dx + dy * dy <= reach * reach
  }
}

/**
 * Lifecycle phase for a dynamic falling-rock hazard (`hazard.falling_rock`).
 */
enum class FallingRockPhase {
  DORMANT,
  TELEGRAPHING,
  FALLING,
  IMPACTED,
}

/**
 * Dynamic falling rock hazard definition (`hazard.falling_rock`).
 */
data class FallingRockDefinition(
  val id: String,
  val x: Float,
  val spawnY: Float,
  val halfWidth: Float = DEFAULT_HALF_WIDTH,
  val halfHeight: Float = DEFAULT_HALF_HEIGHT,
  val triggerDistanceUnits: Float = DEFAULT_TRIGGER_DISTANCE_UNITS,
  val telegraphSeconds: Double = DEFAULT_TELEGRAPH_SECONDS,
  val gravityUnitsPerSecSq: Float = DEFAULT_GRAVITY,
  val maxFallSpeedUnitsPerSec: Float = DEFAULT_MAX_FALL_SPEED,
  val impactFloorY: Float = 0f,
  val damage: Int = 1,
  val knockbackVelocityY: Float = HazardDefinition.DEFAULT_KNOCKBACK_VELOCITY_Y,
  val invulnerabilityDurationSeconds: Double = HazardDefinition.DEFAULT_INVULNERABILITY_SECONDS,
) {
  init {
    require(id.isNotBlank()) { "FallingRockDefinition.id must not be blank." }
    require(x.isFinite() && spawnY.isFinite() && impactFloorY.isFinite()) {
      "FallingRock coordinates must be finite."
    }
    require(halfWidth.isFinite() && halfWidth > 0f && halfHeight.isFinite() && halfHeight > 0f) {
      "FallingRock dimensions must be > 0."
    }
    require(triggerDistanceUnits.isFinite() && triggerDistanceUnits >= 0f) {
      "triggerDistanceUnits must be >= 0."
    }
    require(telegraphSeconds.isFinite() && telegraphSeconds >= 0.0) { "telegraphSeconds must be >= 0." }
    require(gravityUnitsPerSecSq.isFinite() && gravityUnitsPerSecSq > 0f) { "gravity must be > 0." }
    require(maxFallSpeedUnitsPerSec.isFinite() && maxFallSpeedUnitsPerSec > 0f) { "maxFallSpeed must be > 0." }
    require(damage >= 0) { "damage must be >= 0." }
  }

  companion object {
    const val DEFAULT_HALF_WIDTH: Float = 28f
    const val DEFAULT_HALF_HEIGHT: Float = 28f
    const val DEFAULT_TRIGGER_DISTANCE_UNITS: Float = 280f
    const val DEFAULT_TELEGRAPH_SECONDS: Double = 0.25
    const val DEFAULT_GRAVITY: Float = 1600f
    const val DEFAULT_MAX_FALL_SPEED: Float = 980f
  }
}

/**
 * Deterministic runtime state for one [FallingRockDefinition].
 */
data class FallingRockRuntimeState(
  val id: String,
  val phase: FallingRockPhase = FallingRockPhase.DORMANT,
  val currentY: Float,
  val velocityY: Float = 0f,
  val telegraphRemainingSeconds: Double = 0.0,
)

/**
 * Goal signpost activation target (`progression.goal_signpost`).
 */
data class GoalSignpostDefinition(
  val id: String,
  val x: Float,
  val y: Float,
  val halfWidth: Float = DEFAULT_HALF_WIDTH,
  val halfHeight: Float = DEFAULT_HALF_HEIGHT,
  val goalKind: String = "act_goal",
  val nextLevelId: String? = null,
  val triggerBossEncounterId: String? = null,
  val completionRewardTag: String? = null,
  val completionRewards: Map<String, Int> = DEFAULT_COMPLETION_REWARDS,
) {
  init {
    require(id.isNotBlank()) { "GoalSignpostDefinition.id must not be blank." }
    require(x.isFinite() && y.isFinite()) { "GoalSignpost position must be finite." }
    require(halfWidth.isFinite() && halfWidth > 0f && halfHeight.isFinite() && halfHeight > 0f) {
      "GoalSignpost dimensions must be > 0."
    }
  }

  fun overlapsOrCrossed(prevX: Float, nextX: Float, worldY: Float, characterHeightUnits: Float): Boolean {
    val crossedHorizontally = (prevX <= x && nextX >= x) || abs(nextX - x) <= halfWidth
    if (!crossedHorizontally) return false
    val charCenterY = worldY + characterHeightUnits * 0.5f
    return abs(charCenterY - (y + halfHeight)) <= halfHeight + characterHeightUnits * 0.75f
  }

  companion object {
    const val DEFAULT_HALF_WIDTH: Float = 36f
    const val DEFAULT_HALF_HEIGHT: Float = 64f
    val DEFAULT_COMPLETION_REWARDS: Map<String, Int> = mapOf("gold_ring" to 100)
  }
}

/**
 * Boss arena entry trigger compiled from Phase 2 `BossEncounterReference` and `BOSS_ARENA_TRIGGER`.
 */
data class BossArenaTriggerDefinition(
  val encounterId: String,
  val bossId: String,
  val triggerX: Float,
  val arenaStartX: Float,
  val arenaEndX: Float,
  val cameraPreset: String? = null,
  val isActFinale: Boolean = false,
) {
  init {
    require(encounterId.isNotBlank()) { "encounterId must not be blank." }
    require(bossId.isNotBlank()) { "bossId must not be blank." }
    require(triggerX.isFinite() && arenaStartX.isFinite() && arenaEndX.isFinite() && arenaStartX < arenaEndX) {
      "BossArenaTriggerDefinition requires finite triggerX and arenaStartX < arenaEndX."
    }
  }
}

// =============================================================================
// Phase 3E Events & Catalog
// =============================================================================

data class BreakableWallEvent(
  val slotIndex: Int,
  val characterId: String,
  val wallId: String,
  val wasBroken: Boolean,
  val blockedAtX: Float?,
)

data class ZipRailEvent(
  val slotIndex: Int,
  val characterId: String,
  val railId: String,
  val eventKind: ZipRailEventKind,
)

enum class ZipRailEventKind {
  ATTACHED,
  DISMOUNTED_END,
  DISMOUNTED_JUMP,
}

data class FallingRockEvent(
  val rockId: String,
  val phase: FallingRockPhase,
)

/**
 * Immutable catalog of Phase 3E extended level objects compiled directly from Phase 2 [LevelDefinition].
 */
data class StageExtendedObjectCatalog(
  val breakableWalls: List<BreakableWallDefinition> = emptyList(),
  val zipRails: List<ZipRailDefinition> = emptyList(),
  val turrets: List<TurretBadnikDefinition> = emptyList(),
  val fallingRocks: List<FallingRockDefinition> = emptyList(),
  val goalSignposts: List<GoalSignpostDefinition> = emptyList(),
  val bossArenaTriggers: List<BossArenaTriggerDefinition> = emptyList(),
) {
  companion object {
    fun fromLevelDefinition(
      level: LevelDefinition,
      defaultCompletionRewards: Map<String, Int> = GoalSignpostDefinition.DEFAULT_COMPLETION_REWARDS,
    ): StageExtendedObjectCatalog {
      val walls = mutableListOf<BreakableWallDefinition>()
      val rails = mutableListOf<ZipRailDefinition>()
      val turrets = mutableListOf<TurretBadnikDefinition>()
      val rocks = mutableListOf<FallingRockDefinition>()
      val goals = mutableListOf<GoalSignpostDefinition>()
      val bossTriggers = mutableListOf<BossArenaTriggerDefinition>()

      val bossRefsById = level.bossEncounters.associateBy { it.id }

      for (obj in level.objects) {
        when {
          obj.type == LevelObjectTypes.BREAKABLE_WALL -> {
            val h = obj.height ?: 128f
            val w = obj.width ?: 32f
            walls.add(
              BreakableWallDefinition(
                id = obj.id,
                x = obj.x,
                minY = obj.y,
                maxY = obj.y + h,
                halfThicknessUnits = w * 0.5f,
                requiredTraversalTag = obj.properties.traversal?.requiredTraversalTag,
              ),
            )
          }

          obj.type == LevelObjectTypes.ZIP_RAIL -> {
            val w = obj.width ?: 320f
            val endYOffset = obj.properties.extraParams["endYOffset"]?.toFloatOrNull() ?: 0f
            rails.add(
              ZipRailDefinition(
                id = obj.id,
                startX = obj.x,
                endX = obj.x + w,
                startY = obj.y,
                endY = obj.y + endYOffset,
              ),
            )
          }

          obj.type == LevelObjectTypes.TURRET_BADNIK -> {
            val cfg = obj.properties.hazard
            turrets.add(
              TurretBadnikDefinition(
                id = obj.id,
                x = obj.x,
                y = obj.y,
                fireIntervalSeconds = (cfg?.periodSeconds ?: 1.50f).toDouble(),
                damage = cfg?.damage ?: 1,
                knockbackVelocityY = cfg?.knockbackPower ?: HazardDefinition.DEFAULT_KNOCKBACK_VELOCITY_Y,
              ),
            )
          }

          obj.type == LevelObjectTypes.FALLING_ROCK -> {
            val cfg = obj.properties.hazard
            rocks.add(
              FallingRockDefinition(
                id = obj.id,
                x = obj.x,
                spawnY = obj.y,
                halfWidth = (obj.width ?: 56f) * 0.5f,
                halfHeight = (obj.height ?: 56f) * 0.5f,
                telegraphSeconds = (cfg?.telegraphSeconds ?: 0.25f).toDouble(),
                impactFloorY = level.dimensions.baselineGroundY,
                damage = cfg?.damage ?: 1,
                knockbackVelocityY = cfg?.knockbackPower ?: HazardDefinition.DEFAULT_KNOCKBACK_VELOCITY_Y,
              ),
            )
          }

          obj.category == LevelObjectCategory.GOAL || obj.type == LevelObjectTypes.GOAL_SIGNPOST -> {
            val cfg = obj.properties.goal
            goals.add(
              GoalSignpostDefinition(
                id = obj.id,
                x = obj.x,
                y = obj.y,
                halfWidth = (obj.width ?: 72f) * 0.5f,
                halfHeight = (obj.height ?: 128f) * 0.5f,
                goalKind = cfg?.goalKind ?: "act_goal",
                nextLevelId = cfg?.nextLevelId,
                triggerBossEncounterId = cfg?.triggerBossEncounterId,
                completionRewardTag = cfg?.completionRewardTag,
                completionRewards = defaultCompletionRewards,
              ),
            )
          }

          obj.category == LevelObjectCategory.BOSS_TRIGGER || obj.type == LevelObjectTypes.BOSS_ARENA_TRIGGER -> {
            val encId = obj.properties.bossEncounterId
            val ref: BossEncounterReference? = encId?.let { bossRefsById[it] }
            if (ref != null) {
              bossTriggers.add(
                BossArenaTriggerDefinition(
                  encounterId = ref.id,
                  bossId = ref.bossId,
                  triggerX = obj.x,
                  arenaStartX = ref.arenaStartX,
                  arenaEndX = ref.arenaEndX,
                  cameraPreset = ref.cameraPreset,
                  isActFinale = ref.isActFinale,
                ),
              )
            }
          }
        }
      }

      // Include any boss encounters referenced in level.bossEncounters that did not have a separate trigger object.
      val existingEncounterIds = bossTriggers.map { it.encounterId }.toSet()
      for (ref in level.bossEncounters) {
        if (ref.id !in existingEncounterIds) {
          bossTriggers.add(
            BossArenaTriggerDefinition(
              encounterId = ref.id,
              bossId = ref.bossId,
              triggerX = ref.triggerX,
              arenaStartX = ref.arenaStartX,
              arenaEndX = ref.arenaEndX,
              cameraPreset = ref.cameraPreset,
              isActFinale = ref.isActFinale,
            ),
          )
        }
      }

      return StageExtendedObjectCatalog(
        breakableWalls = walls.sortedBy { it.x },
        zipRails = rails.sortedBy { it.startX },
        turrets = turrets.sortedBy { it.x },
        fallingRocks = rocks.sortedBy { it.x },
        goalSignposts = goals.sortedBy { it.x },
        bossArenaTriggers = bossTriggers.sortedBy { it.triggerX },
      )
    }
  }
}

/**
 * Immutable runtime state for Phase 3E extended level objects.
 * All fields are stage-transient and cleanly reset on restart or next-act transition.
 */
data class StageExtendedObjectState(
  val brokenWallIds: Set<String> = emptySet(),
  val attachedZipRailBySlot: List<String?> = List(SQUAD_SIZE) { null },
  val zipRailCooldownsBySlot: List<Map<String, Double>> = List(SQUAD_SIZE) { emptyMap() },
  val turretNextFireSeconds: Map<String, Double> = emptyMap(),
  val activeProjectiles: List<ActiveTurretProjectile> = emptyList(),
  val projectileSequenceCounter: Long = 0L,
  val fallingRockStates: Map<String, FallingRockRuntimeState> = emptyMap(),
  val activatedGoalIds: Set<String> = emptySet(),
  val completedBossEncounterIds: Set<String> = emptySet(),
) {
  init {
    require(attachedZipRailBySlot.size == SQUAD_SIZE) { "attachedZipRailBySlot must have size $SQUAD_SIZE." }
    require(zipRailCooldownsBySlot.size == SQUAD_SIZE) { "zipRailCooldownsBySlot must have size $SQUAD_SIZE." }
  }

  companion object {
    fun initialFor(catalog: StageExtendedObjectCatalog): StageExtendedObjectState = StageExtendedObjectState(
      turretNextFireSeconds = catalog.turrets.associate { it.id to it.initialDelaySeconds },
      fallingRockStates = catalog.fallingRocks.associate { rock ->
        rock.id to FallingRockRuntimeState(
          id = rock.id,
          phase = FallingRockPhase.DORMANT,
          currentY = rock.spawnY,
        )
      },
    )
  }
}
