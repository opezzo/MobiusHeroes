package com.example.domain.simulation

import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectPlacement
import com.example.domain.level.LevelObjectTypes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Classification of world launch devices.
 */
enum class LaunchDeviceKind {
  SPRING,
  DIRECTIONAL_LAUNCH,
  DASH_RING,
}

/**
 * Deterministic world-space launch device (spring, directional launcher, or dash ring).
 *
 * [directionDegrees] uses standard math angles in logical world space (`+X` forward, `+Y` upward):
 * - `90f` = straight upward spring
 * - `45f` = upward-forward diagonal launcher
 * - `0f..25f` = forward-biased dash ring
 * Backward trajectories (`cos(angle) < 0`) are clamped to `0` horizontal surge so launch devices
 * never violate Mobius Heroes' forward-only automatic scrolling design.
 */
data class LaunchDeviceDefinition(
  val id: String,
  val kind: LaunchDeviceKind,
  val x: Float,
  val y: Float,
  val halfWidth: Float = DEFAULT_HALF_WIDTH,
  val halfHeight: Float = DEFAULT_HALF_HEIGHT,
  val launchSpeedUnitsPerSec: Float,
  val directionDegrees: Float = 90f,
  val forwardBurstDurationSeconds: Double = DEFAULT_FORWARD_BURST_DURATION_SECONDS,
  val cooldownSeconds: Double = DEFAULT_COOLDOWN_SECONDS,
) {
  init {
    require(id.isNotBlank()) { "LaunchDeviceDefinition.id must not be blank." }
    require(x.isFinite() && y.isFinite()) { "LaunchDeviceDefinition position must be finite." }
    require(halfWidth.isFinite() && halfWidth > 0f) { "halfWidth must be finite and > 0." }
    require(halfHeight.isFinite() && halfHeight > 0f) { "halfHeight must be finite and > 0." }
    require(launchSpeedUnitsPerSec.isFinite() && launchSpeedUnitsPerSec > 0f) {
      "launchSpeedUnitsPerSec must be finite and > 0, got $launchSpeedUnitsPerSec."
    }
    require(directionDegrees.isFinite()) { "directionDegrees must be finite." }
    require(forwardBurstDurationSeconds.isFinite() && forwardBurstDurationSeconds >= 0.0) {
      "forwardBurstDurationSeconds must be finite and >= 0.0."
    }
    require(cooldownSeconds.isFinite() && cooldownSeconds >= 0.0) {
      "cooldownSeconds must be finite and >= 0.0."
    }
  }

  val verticalLaunchVelocityUnitsPerSec: Float
    get() = (launchSpeedUnitsPerSec.toDouble() * sin(directionDegrees.toDouble() * PI / 180.0)).toFloat()

  /**
   * Non-negative forward local offset surge speed (never drives backward movement).
   */
  val forwardOffsetSpeedUnitsPerSec: Float
    get() = (launchSpeedUnitsPerSec.toDouble() * cos(directionDegrees.toDouble() * PI / 180.0))
      .coerceAtLeast(0.0)
      .toFloat()

  fun overlaps(worldX: Float, worldY: Float, characterHeight: Float): Boolean {
    val charCenterY = worldY + characterHeight * 0.5f
    return abs(worldX - x) <= halfWidth &&
      abs(charCenterY - (y + halfHeight)) <= halfHeight + characterHeight * 0.5f
  }

  companion object {
    const val DEFAULT_HALF_WIDTH: Float = 32f
    const val DEFAULT_HALF_HEIGHT: Float = 28f
    const val DEFAULT_FORWARD_BURST_DURATION_SECONDS: Double = 0.25
    const val DEFAULT_COOLDOWN_SECONDS: Double = 0.25
  }
}

/**
 * Ground-based speed booster applying a temporary, bounded forward progression boost.
 * Automatic horizontal scrolling remains authoritative and strictly forward-only.
 */
data class SpeedBoosterDefinition(
  val id: String,
  val x: Float,
  val y: Float,
  val halfWidth: Float = DEFAULT_HALF_WIDTH,
  val halfHeight: Float = DEFAULT_HALF_HEIGHT,
  val speedMultiplier: Float = DEFAULT_SPEED_MULTIPLIER,
  val maxAllowedSpeedMultiplier: Float = DEFAULT_MAX_SPEED_MULTIPLIER,
  val durationSeconds: Double = DEFAULT_DURATION_SECONDS,
  val cooldownSeconds: Double = DEFAULT_COOLDOWN_SECONDS,
  val requireGrounded: Boolean = true,
) {
  init {
    require(id.isNotBlank()) { "SpeedBoosterDefinition.id must not be blank." }
    require(x.isFinite() && y.isFinite()) { "SpeedBoosterDefinition position must be finite." }
    require(halfWidth.isFinite() && halfWidth > 0f) { "halfWidth must be finite and > 0." }
    require(halfHeight.isFinite() && halfHeight > 0f) { "halfHeight must be finite and > 0." }
    require(speedMultiplier.isFinite() && speedMultiplier > 1.0f) {
      "speedMultiplier must be finite and > 1.0f (forward boost only), got $speedMultiplier."
    }
    require(maxAllowedSpeedMultiplier.isFinite() && maxAllowedSpeedMultiplier >= speedMultiplier) {
      "maxAllowedSpeedMultiplier ($maxAllowedSpeedMultiplier) must be >= speedMultiplier ($speedMultiplier)."
    }
    require(durationSeconds.isFinite() && durationSeconds > 0.0) {
      "durationSeconds must be finite and > 0.0, got $durationSeconds."
    }
    require(cooldownSeconds.isFinite() && cooldownSeconds >= 0.0) {
      "cooldownSeconds must be finite and >= 0.0, got $cooldownSeconds."
    }
  }

  val boundedSpeedMultiplier: Float
    get() = speedMultiplier.coerceIn(1.0f, maxAllowedSpeedMultiplier)

  fun overlaps(worldX: Float, worldY: Float, characterHeight: Float): Boolean {
    val charCenterY = worldY + characterHeight * 0.5f
    return abs(worldX - x) <= halfWidth &&
      abs(charCenterY - (y + halfHeight)) <= halfHeight + characterHeight * 0.5f
  }

  companion object {
    const val DEFAULT_HALF_WIDTH: Float = 48f
    const val DEFAULT_HALF_HEIGHT: Float = 20f
    const val DEFAULT_SPEED_MULTIPLIER: Float = 1.45f
    const val DEFAULT_MAX_SPEED_MULTIPLIER: Float = 2.0f
    const val DEFAULT_DURATION_SECONDS: Double = 1.2
    const val DEFAULT_COOLDOWN_SECONDS: Double = 0.35
  }
}

/**
 * World-space hazard definition supporting both static hazards (e.g., spikes) and deterministic
 * time-driven patrolling hazards (e.g., patrol badniks).
 */
data class HazardDefinition(
  val id: String,
  val hazardKind: String,
  val x: Float,
  val y: Float,
  val halfWidth: Float = DEFAULT_HALF_WIDTH,
  val halfHeight: Float = DEFAULT_HALF_HEIGHT,
  val damage: Int = 1,
  val knockbackVelocityY: Float = DEFAULT_KNOCKBACK_VELOCITY_Y,
  val invulnerabilityDurationSeconds: Double = DEFAULT_INVULNERABILITY_SECONDS,
  val patrolHalfDistanceUnits: Float = 0f,
  val patrolPeriodSeconds: Double = 0.0,
) {
  init {
    require(id.isNotBlank()) { "HazardDefinition.id must not be blank." }
    require(hazardKind.isNotBlank()) { "HazardDefinition.hazardKind must not be blank." }
    require(x.isFinite() && y.isFinite()) { "HazardDefinition position must be finite." }
    require(halfWidth.isFinite() && halfWidth > 0f) { "halfWidth must be finite and > 0." }
    require(halfHeight.isFinite() && halfHeight > 0f) { "halfHeight must be finite and > 0." }
    require(damage >= 0) { "damage must be >= 0, got $damage." }
    require(knockbackVelocityY.isFinite() && knockbackVelocityY >= 0f) {
      "knockbackVelocityY must be finite and >= 0."
    }
    require(invulnerabilityDurationSeconds.isFinite() && invulnerabilityDurationSeconds >= 0.0) {
      "invulnerabilityDurationSeconds must be finite and >= 0.0."
    }
    require(patrolHalfDistanceUnits.isFinite() && patrolHalfDistanceUnits >= 0f) {
      "patrolHalfDistanceUnits must be finite and >= 0."
    }
    require(patrolPeriodSeconds.isFinite() && patrolPeriodSeconds >= 0.0) {
      "patrolPeriodSeconds must be finite and >= 0.0."
    }
  }

  /**
   * Computes deterministic hazard X coordinate at [simulatedSeconds].
   */
  fun currentXAt(simulatedSeconds: Double): Float {
    if (patrolHalfDistanceUnits <= 0f || patrolPeriodSeconds <= 0.0) return x
    val phase = (2.0 * PI * simulatedSeconds) / patrolPeriodSeconds
    return (x.toDouble() + sin(phase) * patrolHalfDistanceUnits.toDouble()).toFloat()
  }

  fun overlapsAt(
    simulatedSeconds: Double,
    worldX: Float,
    worldY: Float,
    characterHeight: Float,
  ): Boolean {
    val activeX = currentXAt(simulatedSeconds)
    val charCenterY = worldY + characterHeight * 0.5f
    return abs(worldX - activeX) <= halfWidth &&
      abs(charCenterY - (y + halfHeight)) <= halfHeight + characterHeight * 0.5f
  }

  companion object {
    const val DEFAULT_HALF_WIDTH: Float = 36f
    const val DEFAULT_HALF_HEIGHT: Float = 24f
    const val DEFAULT_KNOCKBACK_VELOCITY_Y: Float = 320f
    const val DEFAULT_INVULNERABILITY_SECONDS: Double = 1.25
  }
}

/**
 * Consequence produced by [HazardConsequenceHandler] when a squad member hits a hazard.
 */
data class HazardConsequence(
  val damageApplied: Int,
  val upwardKnockbackVelocityY: Float,
  val invulnerabilityDurationSeconds: Double,
  val consequenceTag: String = "standard_hit",
)

/**
 * Clean domain policy interface translating a hazard collision into gameplay consequences
 * without coupling the simulation engine to UI, audio, or health-bar presentation.
 */
interface HazardConsequenceHandler {
  fun resolveHit(
    hazard: HazardDefinition,
    slotIndex: Int,
    characterId: String,
    worldPosition: WorldPoint,
  ): HazardConsequence
}

object DefaultHazardConsequenceHandler : HazardConsequenceHandler {
  override fun resolveHit(
    hazard: HazardDefinition,
    slotIndex: Int,
    characterId: String,
    worldPosition: WorldPoint,
  ): HazardConsequence = HazardConsequence(
    damageApplied = hazard.damage,
    upwardKnockbackVelocityY = hazard.knockbackVelocityY,
    invulnerabilityDurationSeconds = hazard.invulnerabilityDurationSeconds,
    consequenceTag = hazard.hazardKind,
  )
}

/**
 * Collection policy governing whether a collectible is claimed once across the squad or once per character.
 */
enum class CollectibleCollectionPolicy {
  /** Once any squad member collects the item, it is claimed globally (exactly once). */
  SQUAD_SHARED,

  /** Each individual squad member may collect the item at most once. */
  INDIVIDUAL,
}

/**
 * Stable world-space collectible entry.
 */
data class CollectibleDefinition(
  val id: String,
  val itemKind: String,
  val value: Int = 1,
  val x: Float,
  val y: Float,
  val pickupRadiusUnits: Float = DEFAULT_PICKUP_RADIUS_UNITS,
  val policy: CollectibleCollectionPolicy = CollectibleCollectionPolicy.SQUAD_SHARED,
) {
  init {
    require(id.isNotBlank()) { "CollectibleDefinition.id must not be blank." }
    require(itemKind.isNotBlank()) { "CollectibleDefinition.itemKind must not be blank." }
    require(value > 0) { "CollectibleDefinition.value must be > 0, got $value." }
    require(x.isFinite() && y.isFinite()) { "CollectibleDefinition position must be finite." }
    require(pickupRadiusUnits.isFinite() && pickupRadiusUnits > 0f) {
      "pickupRadiusUnits must be finite and > 0."
    }
  }

  fun overlaps(worldX: Float, worldY: Float, characterHeight: Float): Boolean {
    val charCenterY = worldY + characterHeight * 0.5f
    val dx = worldX - x
    val dy = charCenterY - y
    val reach = pickupRadiusUnits + characterHeight * 0.35f
    return dx * dx + dy * dy <= reach * reach
  }

  companion object {
    const val DEFAULT_PICKUP_RADIUS_UNITS: Float = 32f
  }
}

/**
 * World-space checkpoint post definition with deterministic ordering and respawn offset.
 */
data class CheckpointDefinition(
  val id: String,
  val orderIndex: Int,
  val x: Float,
  val y: Float,
  val halfWidth: Float = DEFAULT_HALF_WIDTH,
  val halfHeight: Float = DEFAULT_HALF_HEIGHT,
  val respawnOffsetX: Float = 0f,
  val respawnOffsetY: Float = 0f,
) {
  init {
    require(id.isNotBlank()) { "CheckpointDefinition.id must not be blank." }
    require(orderIndex >= 0) { "orderIndex must be >= 0, got $orderIndex." }
    require(x.isFinite() && y.isFinite()) { "CheckpointDefinition position must be finite." }
    require(halfWidth.isFinite() && halfWidth > 0f) { "halfWidth must be finite and > 0." }
    require(halfHeight.isFinite() && halfHeight > 0f) { "halfHeight must be finite and > 0." }
    require(respawnOffsetX.isFinite() && respawnOffsetY.isFinite()) {
      "Checkpoint respawn offsets must be finite."
    }
  }

  fun overlapsOrCrossed(prevX: Float, nextX: Float, worldY: Float, characterHeight: Float): Boolean {
    val crossedHorizontally = (prevX <= x && nextX >= x) || abs(nextX - x) <= halfWidth
    if (!crossedHorizontally) return false
    val charCenterY = worldY + characterHeight * 0.5f
    return abs(charCenterY - (y + halfHeight)) <= halfHeight + characterHeight * 0.75f
  }

  companion object {
    const val DEFAULT_HALF_WIDTH: Float = 36f
    const val DEFAULT_HALF_HEIGHT: Float = 64f
  }
}

/**
 * Persistent snapshot saved when a checkpoint activates.
 */
data class CheckpointSnapshot(
  val checkpointId: String,
  val orderIndex: Int,
  val respawnProgressionX: Float,
  val respawnY: Float,
)

/**
 * Immutable catalog of all interactive world objects compiled from Phase 2 [LevelDefinition]
 * or constructed directly for deterministic simulation scenarios.
 */
data class WorldInteractiveObjectCatalog(
  val launchDevices: List<LaunchDeviceDefinition> = emptyList(),
  val speedBoosters: List<SpeedBoosterDefinition> = emptyList(),
  val hazards: List<HazardDefinition> = emptyList(),
  val collectibles: List<CollectibleDefinition> = emptyList(),
  val checkpoints: List<CheckpointDefinition> = emptyList(),
) {
  companion object {
    /**
     * Compiles interactive world objects from a Phase 2 [LevelDefinition] without mutating it.
     * Patterned collectibles (`RING_LINE`, `RING_ARC`) expand deterministically into stable IDs.
     */
    fun fromLevelDefinition(
      level: LevelDefinition,
      defaultCollectiblePolicy: CollectibleCollectionPolicy = CollectibleCollectionPolicy.SQUAD_SHARED,
    ): WorldInteractiveObjectCatalog {
      val launchDevices = mutableListOf<LaunchDeviceDefinition>()
      val boosters = mutableListOf<SpeedBoosterDefinition>()
      val hazards = mutableListOf<HazardDefinition>()
      val collectibles = mutableListOf<CollectibleDefinition>()
      val checkpoints = mutableListOf<CheckpointDefinition>()

      for (obj in level.objects) {
        when (obj.category) {
          LevelObjectCategory.TRAVERSAL -> compileTraversalObject(obj, launchDevices, boosters)
          LevelObjectCategory.HAZARD -> compileHazardObject(obj, hazards)
          LevelObjectCategory.COLLECTIBLE -> compileCollectibleObject(obj, defaultCollectiblePolicy, collectibles)
          LevelObjectCategory.CHECKPOINT -> compileCheckpointObject(obj, checkpoints)
          LevelObjectCategory.GOAL,
          LevelObjectCategory.BOSS_TRIGGER,
          LevelObjectCategory.DECOR,
          LevelObjectCategory.EXTENSION,
          -> Unit
        }
      }

      return WorldInteractiveObjectCatalog(
        launchDevices = launchDevices.sortedBy { it.x },
        speedBoosters = boosters.sortedBy { it.x },
        hazards = hazards.sortedBy { it.x },
        collectibles = collectibles.sortedBy { it.x },
        checkpoints = checkpoints.sortedBy { it.orderIndex },
      )
    }

    private fun compileTraversalObject(
      obj: LevelObjectPlacement,
      launchDevices: MutableList<LaunchDeviceDefinition>,
      boosters: MutableList<SpeedBoosterDefinition>,
    ) {
      val cfg = obj.properties.traversal ?: return
      val halfW = (obj.width ?: 64f) * 0.5f
      val halfH = (obj.height ?: 48f) * 0.5f
      when (obj.type) {
        LevelObjectTypes.SPRING_UP -> launchDevices.add(
          LaunchDeviceDefinition(
            id = obj.id,
            kind = LaunchDeviceKind.SPRING,
            x = obj.x,
            y = obj.y,
            halfWidth = halfW,
            halfHeight = halfH,
            launchSpeedUnitsPerSec = cfg.impulsePower ?: 780f,
            directionDegrees = cfg.directionDegrees ?: 90f,
            forwardBurstDurationSeconds = 0.0,
          ),
        )

        LevelObjectTypes.SPRING_DIAGONAL,
        LevelObjectTypes.JUMP_RAMP,
        -> launchDevices.add(
          LaunchDeviceDefinition(
            id = obj.id,
            kind = LaunchDeviceKind.DIRECTIONAL_LAUNCH,
            x = obj.x,
            y = obj.y,
            halfWidth = halfW,
            halfHeight = halfH,
            launchSpeedUnitsPerSec = cfg.impulsePower ?: 760f,
            directionDegrees = cfg.directionDegrees ?: 45f,
            forwardBurstDurationSeconds = (cfg.durationSeconds ?: 0.25f).toDouble(),
          ),
        )

        LevelObjectTypes.DASH_RING -> launchDevices.add(
          LaunchDeviceDefinition(
            id = obj.id,
            kind = LaunchDeviceKind.DASH_RING,
            x = obj.x,
            y = obj.y,
            halfWidth = halfW,
            halfHeight = halfH,
            launchSpeedUnitsPerSec = cfg.impulsePower ?: 640f,
            directionDegrees = cfg.directionDegrees ?: 10f,
            forwardBurstDurationSeconds = (cfg.durationSeconds ?: 0.35f).toDouble(),
          ),
        )

        LevelObjectTypes.SPEED_BOOSTER -> {
          val impulse = cfg.impulsePower ?: 560f
          val computedMultiplier = (1.0f + (impulse / 1200f)).coerceIn(1.15f, 1.85f)
          boosters.add(
            SpeedBoosterDefinition(
              id = obj.id,
              x = obj.x,
              y = obj.y,
              halfWidth = halfW,
              halfHeight = halfH,
              speedMultiplier = computedMultiplier,
              durationSeconds = (cfg.durationSeconds ?: 1.2f).toDouble(),
            ),
          )
        }
      }
    }

    private fun compileHazardObject(
      obj: LevelObjectPlacement,
      hazards: MutableList<HazardDefinition>,
    ) {
      val cfg = obj.properties.hazard ?: return
      hazards.add(
        HazardDefinition(
          id = obj.id,
          hazardKind = cfg.hazardKind,
          x = obj.x,
          y = obj.y,
          halfWidth = (obj.width ?: 72f) * 0.5f,
          halfHeight = (obj.height ?: 48f) * 0.5f,
          damage = cfg.damage,
          knockbackVelocityY = cfg.knockbackPower ?: HazardDefinition.DEFAULT_KNOCKBACK_VELOCITY_Y,
          patrolHalfDistanceUnits = (cfg.patrolDistanceUnits ?: 0f) * 0.5f,
          patrolPeriodSeconds = (cfg.periodSeconds ?: 0.0f).toDouble(),
        ),
      )
    }

    private fun compileCollectibleObject(
      obj: LevelObjectPlacement,
      policy: CollectibleCollectionPolicy,
      collectibles: MutableList<CollectibleDefinition>,
    ) {
      val cfg = obj.properties.collectible ?: return
      val count = cfg.count.coerceAtLeast(1)
      if (count == 1) {
        collectibles.add(
          CollectibleDefinition(
            id = obj.id,
            itemKind = cfg.itemKind,
            value = cfg.value,
            x = obj.x,
            y = obj.y,
            policy = policy,
          ),
        )
        return
      }
      val spacing = cfg.spacingUnits ?: 60f
      val isArc = cfg.pattern == "parabolic_arc" || obj.type == LevelObjectTypes.RING_ARC
      for (i in 0 until count) {
        val offsetX = i * spacing
        val offsetY = if (isArc && count > 1) {
          val normalized = (i.toDouble() / (count - 1).toDouble()) * 2.0 - 1.0
          ((1.0 - normalized * normalized) * 64.0).toFloat()
        } else {
          0f
        }
        collectibles.add(
          CollectibleDefinition(
            id = "${obj.id}#$i",
            itemKind = cfg.itemKind,
            value = cfg.value,
            x = obj.x + offsetX,
            y = obj.y + offsetY,
            policy = policy,
          ),
        )
      }
    }

    private fun compileCheckpointObject(
      obj: LevelObjectPlacement,
      checkpoints: MutableList<CheckpointDefinition>,
    ) {
      val cfg = obj.properties.checkpoint ?: return
      checkpoints.add(
        CheckpointDefinition(
          id = obj.id,
          orderIndex = cfg.orderIndex,
          x = obj.x,
          y = obj.y,
          halfWidth = (obj.width ?: 48f) * 0.5f,
          halfHeight = (obj.height ?: 96f) * 0.5f,
          respawnOffsetX = cfg.respawnOffsetX,
          respawnOffsetY = cfg.respawnOffsetY,
        ),
      )
    }
  }
}
