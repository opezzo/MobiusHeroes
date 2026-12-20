package com.example.domain.simulation

import com.example.domain.level.LevelObjectPlacement
import kotlin.math.abs

/**
 * Active bounded forward offset surge for one squad member triggered by a dash ring or
 * directional launcher. Never alters [AutoScrollState] or allows backward motion.
 */
data class ActiveLaunchSurge(
  val deviceId: String,
  val forwardOffsetSpeedUnitsPerSec: Float,
  val remainingSeconds: Double,
)

/**
 * Event emitted when a squad member activates a spring, directional launcher, or dash ring.
 */
data class LaunchDeviceActivationEvent(
  val slotIndex: Int,
  val characterId: String,
  val deviceId: String,
  val kind: LaunchDeviceKind,
  val appliedVelocityY: Float,
  val forwardOffsetSpeedUnitsPerSec: Float,
)

/**
 * Event emitted when a squad member triggers a ground speed booster.
 */
data class SpeedBoosterActivationEvent(
  val slotIndex: Int,
  val characterId: String,
  val boosterId: String,
  val speedMultiplier: Float,
  val durationSeconds: Double,
)

/**
 * Event emitted when a squad member collides with a hazard and is not invulnerable.
 */
data class HazardHitEvent(
  val slotIndex: Int,
  val characterId: String,
  val hazardId: String,
  val consequence: HazardConsequence,
)

/**
 * Event emitted when a collectible is claimed (strictly once per policy).
 */
data class CollectibleClaimEvent(
  val slotIndex: Int,
  val characterId: String,
  val collectibleId: String,
  val itemKind: String,
  val value: Int,
  val policy: CollectibleCollectionPolicy,
)

/**
 * Event emitted when a checkpoint activates for the first time in forward order.
 */
data class CheckpointActivationEvent(
  val triggeringSlotIndex: Int,
  val characterId: String,
  val snapshot: CheckpointSnapshot,
)

/**
 * Immutable runtime state for all Phase 3D world interactions.
 *
 * Separates **transient** state (cooldowns, overlap sets, active boost, invulnerability timers,
 * launch surges) from **permanent** progression state (collected collectibles, active checkpoint,
 * recovery count) so checkpoint recovery restores the squad cleanly without wiping permanent rewards.
 */
data class WorldInteractionState(
  val activeSpeedBoostMultiplier: Float = 1.0f,
  val speedBoostRemainingSeconds: Double = 0.0,
  val cooldownsBySlot: List<Map<String, Double>> = List(SQUAD_SIZE) { emptyMap() },
  val activeOverlapsBySlot: List<Set<String>> = List(SQUAD_SIZE) { emptySet() },
  val activeLaunchSurgeBySlot: List<ActiveLaunchSurge?> = List(SQUAD_SIZE) { null },
  val invulnerabilityRemainingBySlot: List<Double> = List(SQUAD_SIZE) { 0.0 },
  val hazardDamageTakenBySlot: List<Int> = List(SQUAD_SIZE) { 0 },
  val hazardHitCountBySlot: List<Int> = List(SQUAD_SIZE) { 0 },
  val collectedSharedIds: Set<String> = emptySet(),
  val collectedIndividualBySlot: List<Set<String>> = List(SQUAD_SIZE) { emptySet() },
  val rewardTotalsByItemKind: Map<String, Int> = emptyMap(),
  val totalCollectiblesClaimed: Int = 0,
  val activeCheckpoint: CheckpointSnapshot? = null,
  val recoveryCount: Int = 0,
) {
  init {
    require(activeSpeedBoostMultiplier.isFinite() && activeSpeedBoostMultiplier >= 1.0f) {
      "activeSpeedBoostMultiplier must be finite and >= 1.0f."
    }
    require(speedBoostRemainingSeconds.isFinite() && speedBoostRemainingSeconds >= 0.0) {
      "speedBoostRemainingSeconds must be finite and >= 0.0."
    }
    require(cooldownsBySlot.size == SQUAD_SIZE) { "cooldownsBySlot must have size $SQUAD_SIZE." }
    require(activeOverlapsBySlot.size == SQUAD_SIZE) { "activeOverlapsBySlot must have size $SQUAD_SIZE." }
    require(activeLaunchSurgeBySlot.size == SQUAD_SIZE) { "activeLaunchSurgeBySlot must have size $SQUAD_SIZE." }
    require(invulnerabilityRemainingBySlot.size == SQUAD_SIZE) { "invulnerabilityRemainingBySlot must have size $SQUAD_SIZE." }
    require(hazardDamageTakenBySlot.size == SQUAD_SIZE) { "hazardDamageTakenBySlot must have size $SQUAD_SIZE." }
    require(hazardHitCountBySlot.size == SQUAD_SIZE) { "hazardHitCountBySlot must have size $SQUAD_SIZE." }
    require(collectedIndividualBySlot.size == SQUAD_SIZE) { "collectedIndividualBySlot must have size $SQUAD_SIZE." }
  }

  val isSpeedBoostActive: Boolean get() = speedBoostRemainingSeconds > 0.0 && activeSpeedBoostMultiplier > 1.0f

  fun isInvulnerable(slotIndex: Int): Boolean = invulnerabilityRemainingBySlot[slotIndex] > 0.0

  fun hasCollected(collectibleId: String, slotIndex: Int? = null): Boolean {
    if (collectibleId in collectedSharedIds) return true
    if (slotIndex != null && collectibleId in collectedIndividualBySlot[slotIndex]) return true
    return false
  }

  /**
   * Clears transient interaction timers on checkpoint recovery while preserving permanent
   * collectibles, checkpoint progress, and cumulative recovery count.
   */
  fun resetTransientForCheckpointRecovery(): WorldInteractionState = copy(
    activeSpeedBoostMultiplier = 1.0f,
    speedBoostRemainingSeconds = 0.0,
    cooldownsBySlot = List(SQUAD_SIZE) { emptyMap() },
    activeOverlapsBySlot = List(SQUAD_SIZE) { emptySet() },
    activeLaunchSurgeBySlot = List(SQUAD_SIZE) { null },
    invulnerabilityRemainingBySlot = List(SQUAD_SIZE) { 0.0 },
    recoveryCount = recoveryCount + 1,
  )

  /**
   * Full clean reset used on explicit simulation `RESTART`.
   */
  fun resetAllForRestart(): WorldInteractionState = WorldInteractionState()
}

/**
 * Outcome returned by [WorldInteractionEngine.processFixedStep] for one fixed simulation step.
 */
data class WorldInteractionStepResult(
  val interactionState: WorldInteractionState,
  val members: List<SquadMemberState>,
  val supportingSurfaceIds: List<String?>,
  val launchEvents: List<LaunchDeviceActivationEvent> = emptyList(),
  val boosterEvents: List<SpeedBoosterActivationEvent> = emptyList(),
  val hazardEvents: List<HazardHitEvent> = emptyList(),
  val collectibleEvents: List<CollectibleClaimEvent> = emptyList(),
  val checkpointEvents: List<CheckpointActivationEvent> = emptyList(),
)

// =============================================================================
// Concrete Phase 3C Extension Hook Implementations
// =============================================================================

class DefaultSpringInteractionHook(
  private val characterHeightUnits: Float = WorldBoundaryConfig.DEFAULT_CHARACTER_HEIGHT_UNITS,
) : SpringInteractionHook {
  override fun evaluateSpring(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean {
    val halfW = (placement.width ?: 64f) * 0.5f
    val halfH = (placement.height ?: 48f) * 0.5f
    val charCenterY = context.worldPosition.y + characterHeightUnits * 0.5f
    return abs(context.worldPosition.x - placement.x) <= halfW &&
      abs(charCenterY - (placement.y + halfH)) <= halfH + characterHeightUnits * 0.5f
  }
}

class DefaultBoosterInteractionHook(
  private val characterHeightUnits: Float = WorldBoundaryConfig.DEFAULT_CHARACTER_HEIGHT_UNITS,
) : BoosterInteractionHook {
  override fun evaluateBooster(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean {
    if (!context.isGrounded) return false
    val halfW = (placement.width ?: 96f) * 0.5f
    val halfH = (placement.height ?: 24f) * 0.5f
    val charCenterY = context.worldPosition.y + characterHeightUnits * 0.5f
    return abs(context.worldPosition.x - placement.x) <= halfW &&
      abs(charCenterY - (placement.y + halfH)) <= halfH + characterHeightUnits * 0.5f
  }
}

class DefaultHazardInteractionHook(
  private val characterHeightUnits: Float = WorldBoundaryConfig.DEFAULT_CHARACTER_HEIGHT_UNITS,
) : HazardInteractionHook {
  override fun evaluateHazard(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean {
    val halfW = (placement.width ?: 72f) * 0.5f
    val halfH = (placement.height ?: 48f) * 0.5f
    val charCenterY = context.worldPosition.y + characterHeightUnits * 0.5f
    return abs(context.worldPosition.x - placement.x) <= halfW &&
      abs(charCenterY - (placement.y + halfH)) <= halfH + characterHeightUnits * 0.5f
  }
}

class DefaultCollectibleInteractionHook(
  private val characterHeightUnits: Float = WorldBoundaryConfig.DEFAULT_CHARACTER_HEIGHT_UNITS,
) : CollectibleInteractionHook {
  override fun evaluateCollectible(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean {
    val dx = context.worldPosition.x - placement.x
    val dy = (context.worldPosition.y + characterHeightUnits * 0.5f) - placement.y
    val reach = CollectibleDefinition.DEFAULT_PICKUP_RADIUS_UNITS + characterHeightUnits * 0.35f
    return dx * dx + dy * dy <= reach * reach
  }
}

class DefaultCheckpointInteractionHook(
  private val characterHeightUnits: Float = WorldBoundaryConfig.DEFAULT_CHARACTER_HEIGHT_UNITS,
) : CheckpointInteractionHook {
  override fun evaluateCheckpoint(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean {
    val halfW = (placement.width ?: 48f) * 0.5f
    val halfH = (placement.height ?: 96f) * 0.5f
    val charCenterY = context.worldPosition.y + characterHeightUnits * 0.5f
    return abs(context.worldPosition.x - placement.x) <= halfW &&
      abs(charCenterY - (yOf(placement) + halfH)) <= halfH + characterHeightUnits * 0.75f
  }

  private fun yOf(placement: LevelObjectPlacement): Float = placement.y
}

/**
 * Deterministic fixed-step processor for Phase 3D world interactions (launch devices, speed
 * boosters, hazards, collectibles, and checkpoints).
 */
object WorldInteractionEngine {

  /**
   * Builds a [WorldInteractionExtensionRegistry] configured with Phase 3D's working linear slope
   * resolver and default interactive object hooks.
   */
  fun defaultRegistry(
    characterHeightUnits: Float = WorldBoundaryConfig.DEFAULT_CHARACTER_HEIGHT_UNITS,
  ): WorldInteractionExtensionRegistry = WorldInteractionExtensionRegistry(
    slopeResolver = LinearSlopeSurfaceResolver(),
    springHook = DefaultSpringInteractionHook(characterHeightUnits),
    boosterHook = DefaultBoosterInteractionHook(characterHeightUnits),
    hazardHook = DefaultHazardInteractionHook(characterHeightUnits),
    collectibleHook = DefaultCollectibleInteractionHook(characterHeightUnits),
    checkpointHook = DefaultCheckpointInteractionHook(characterHeightUnits),
  )

  fun processFixedStep(
    catalog: WorldInteractiveObjectCatalog,
    interactionState: WorldInteractionState,
    members: List<SquadMemberState>,
    supportingSurfaceIds: List<String?>,
    prevProgressionX: Float,
    currentProgressionX: Float,
    stepSeconds: Double,
    totalSimulatedSeconds: Double,
    formationConfig: SquadFormationConfig,
    abilityRegistry: AerialAbilityRegistry,
    boundaryConfig: WorldBoundaryConfig,
    hazardConsequenceHandler: HazardConsequenceHandler,
    minValidStartX: Float,
  ): WorldInteractionStepResult {
    // 1. Decay timers deterministically by exact stepSeconds.
    val decayedBoostRemaining = (interactionState.speedBoostRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
    var activeBoostMultiplier = if (decayedBoostRemaining > 0.0) interactionState.activeSpeedBoostMultiplier else 1.0f
    var boostRemaining = decayedBoostRemaining

    val cooldownsBySlot = interactionState.cooldownsBySlot.map { slotMap ->
      slotMap.mapValues { (_, remaining) -> (remaining - stepSeconds).coerceAtLeast(0.0) }
        .filterValues { it > 0.0 }
        .toMutableMap()
    }
    val invulnBySlot = interactionState.invulnerabilityRemainingBySlot.map {
      (it - stepSeconds).coerceAtLeast(0.0)
    }.toMutableList()
    val damageBySlot = interactionState.hazardDamageTakenBySlot.toMutableList()
    val hitCountBySlot = interactionState.hazardHitCountBySlot.toMutableList()
    val surgesBySlot = interactionState.activeLaunchSurgeBySlot.toMutableList()
    val nextOverlapsBySlot = List(SQUAD_SIZE) { mutableSetOf<String>() }

    val collectedShared = interactionState.collectedSharedIds.toMutableSet()
    val collectedIndividual = interactionState.collectedIndividualBySlot.map { it.toMutableSet() }
    val rewardTotals = interactionState.rewardTotalsByItemKind.toMutableMap()
    var totalCollected = interactionState.totalCollectiblesClaimed
    var activeCheckpoint = interactionState.activeCheckpoint

    val updatedMembers = members.toMutableList()
    val updatedSurfaces = supportingSurfaceIds.toMutableList()

    val launchEvents = mutableListOf<LaunchDeviceActivationEvent>()
    val boosterEvents = mutableListOf<SpeedBoosterActivationEvent>()
    val hazardEvents = mutableListOf<HazardHitEvent>()
    val collectibleEvents = mutableListOf<CollectibleClaimEvent>()
    val checkpointEvents = mutableListOf<CheckpointActivationEvent>()

    val charHeight = boundaryConfig.characterCollisionHeightUnits

    for (slotIndex in 0 until SQUAD_SIZE) {
      var member = updatedMembers[slotIndex]
      val prevOverlaps = interactionState.activeOverlapsBySlot[slotIndex]

      // Apply any active bounded forward dash/launch surge for this member.
      val existingSurge = surgesBySlot[slotIndex]
      if (existingSurge != null) {
        val activeDt = minOf(stepSeconds, existingSurge.remainingSeconds)
        val deltaOffset = (existingSurge.forwardOffsetSpeedUnitsPerSec.toDouble() * activeDt).toFloat()
        val nextOffset = formationConfig.clampAbilityOffset(
          targetOffsetX = member.targetFormationOffsetX,
          candidateOffsetX = member.currentFormationOffsetX + deltaOffset,
        )
        member = member.copy(currentFormationOffsetX = nextOffset)
        val rem = (existingSurge.remainingSeconds - stepSeconds).coerceAtLeast(0.0)
        surgesBySlot[slotIndex] = if (rem > 0.0) existingSurge.copy(remainingSeconds = rem) else null
      }

      val prevMemberX = prevProgressionX + member.currentFormationOffsetX
      val memberX = currentProgressionX + member.currentFormationOffsetX
      val memberY = member.verticalPhysics.positionY

      // 2. Launch Devices (Springs, Directional Launchers, Dash Rings) — independent per slot.
      for (device in catalog.launchDevices) {
        val overlapping = device.overlaps(memberX, memberY, charHeight)
        if (overlapping) {
          nextOverlapsBySlot[slotIndex].add(device.id)
          val onCooldown = (cooldownsBySlot[slotIndex][device.id] ?: 0.0) > 0.0
          val alreadyInside = device.id in prevOverlaps
          if (!onCooldown && !alreadyInside) {
            val launchVy = device.verticalLaunchVelocityUnitsPerSec
            val forwardSpeed = device.forwardOffsetSpeedUnitsPerSec
            val nextVy = if (launchVy > 0f) maxOf(member.verticalPhysics.velocityY, launchVy) else member.verticalPhysics.velocityY
            val nextMoveState = if (nextVy > 0f) {
              CharacterMovementState.JUMP_ASCENDING
            } else {
              CharacterMovementState.JUMP_DESCENDING
            }

            // Launching from a spring or dash ring refreshes the character's aerial ability cleanly.
            val refreshedAbility = abilityRegistry.initialStateFor(member.characterId)
            member = member.copy(
              verticalPhysics = member.verticalPhysics.copy(
                velocityY = nextVy,
                movementState = nextMoveState,
                aerialExtension = null,
              ),
              abilityState = refreshedAbility,
            )
            updatedSurfaces[slotIndex] = null
            if (device.cooldownSeconds > 0.0) {
              cooldownsBySlot[slotIndex][device.id] = device.cooldownSeconds
            }
            if (forwardSpeed > 0f && device.forwardBurstDurationSeconds > 0.0) {
              surgesBySlot[slotIndex] = ActiveLaunchSurge(
                deviceId = device.id,
                forwardOffsetSpeedUnitsPerSec = forwardSpeed,
                remainingSeconds = device.forwardBurstDurationSeconds,
              )
            }
            launchEvents.add(
              LaunchDeviceActivationEvent(
                slotIndex = slotIndex,
                characterId = member.characterId,
                deviceId = device.id,
                kind = device.kind,
                appliedVelocityY = nextVy,
                forwardOffsetSpeedUnitsPerSec = forwardSpeed,
              ),
            )
          }
        }
      }

      // 3. Speed Boosters — edge-triggered with cooldown; temporary bounded forward progression boost.
      for (booster in catalog.speedBoosters) {
        val overlapping = booster.overlaps(memberX, member.verticalPhysics.positionY, charHeight)
        if (overlapping) {
          nextOverlapsBySlot[slotIndex].add(booster.id)
          val onCooldown = (cooldownsBySlot[slotIndex][booster.id] ?: 0.0) > 0.0
          val alreadyInside = booster.id in prevOverlaps
          val groundedOk = !booster.requireGrounded || member.verticalPhysics.isGrounded
          if (!onCooldown && !alreadyInside && groundedOk) {
            val multiplier = booster.boundedSpeedMultiplier
            activeBoostMultiplier = maxOf(activeBoostMultiplier, multiplier)
            boostRemaining = maxOf(boostRemaining, booster.durationSeconds)
            if (booster.cooldownSeconds > 0.0) {
              cooldownsBySlot[slotIndex][booster.id] = booster.cooldownSeconds
            }
            boosterEvents.add(
              SpeedBoosterActivationEvent(
                slotIndex = slotIndex,
                characterId = member.characterId,
                boosterId = booster.id,
                speedMultiplier = multiplier,
                durationSeconds = booster.durationSeconds,
              ),
            )
          }
        }
      }

      // 4. Hazards — strictly independent per slot with invulnerability repeat-hit protection.
      if (invulnBySlot[slotIndex] <= 0.0) {
        for (hazard in catalog.hazards) {
          if (hazard.overlapsAt(totalSimulatedSeconds, memberX, member.verticalPhysics.positionY, charHeight)) {
            val consequence = hazardConsequenceHandler.resolveHit(
              hazard = hazard,
              slotIndex = slotIndex,
              characterId = member.characterId,
              worldPosition = WorldPoint(memberX, member.verticalPhysics.positionY),
            )
            damageBySlot[slotIndex] += consequence.damageApplied
            hitCountBySlot[slotIndex] += 1
            invulnBySlot[slotIndex] = consequence.invulnerabilityDurationSeconds

            if (consequence.upwardKnockbackVelocityY > 0f) {
              // Cancel active aerial ability on hit and apply upward recoil to THIS member only.
              val handler = abilityRegistry.handlerFor(member.characterId)
              val (postAbility, postPhysicsBase) = if (handler != null && member.abilityState.isActive) {
                handler.cancel(member.abilityState, member.verticalPhysics)
              } else {
                member.abilityState to member.verticalPhysics
              }
              member = member.copy(
                verticalPhysics = postPhysicsBase.copy(
                  velocityY = consequence.upwardKnockbackVelocityY,
                  movementState = CharacterMovementState.JUMP_ASCENDING,
                  aerialExtension = null,
                ),
                abilityState = postAbility,
              )
              updatedSurfaces[slotIndex] = null
            }

            hazardEvents.add(
              HazardHitEvent(
                slotIndex = slotIndex,
                characterId = member.characterId,
                hazardId = hazard.id,
                consequence = consequence,
              ),
            )
            break // One hit grants invulnerability for this step.
          }
        }
      }

      // 5. Collectibles — strictly once per policy (SQUAD_SHARED or INDIVIDUAL).
      for (collectible in catalog.collectibles) {
        val alreadyClaimed = when (collectible.policy) {
          CollectibleCollectionPolicy.SQUAD_SHARED -> collectible.id in collectedShared
          CollectibleCollectionPolicy.INDIVIDUAL -> collectible.id in collectedIndividual[slotIndex]
        }
        if (!alreadyClaimed && collectible.overlaps(memberX, member.verticalPhysics.positionY, charHeight)) {
          when (collectible.policy) {
            CollectibleCollectionPolicy.SQUAD_SHARED -> collectedShared.add(collectible.id)
            CollectibleCollectionPolicy.INDIVIDUAL -> collectedIndividual[slotIndex].add(collectible.id)
          }
          rewardTotals[collectible.itemKind] = (rewardTotals[collectible.itemKind] ?: 0) + collectible.value
          totalCollected += 1
          collectibleEvents.add(
            CollectibleClaimEvent(
              slotIndex = slotIndex,
              characterId = member.characterId,
              collectibleId = collectible.id,
              itemKind = collectible.itemKind,
              value = collectible.value,
              policy = collectible.policy,
            ),
          )
        }
      }

      // 6. Checkpoints — forward-only ordered activation & squad progression snapshot.
      for (cp in catalog.checkpoints) {
        val currentOrder = activeCheckpoint?.orderIndex ?: -1
        if (cp.orderIndex > currentOrder &&
          cp.overlapsOrCrossed(prevMemberX, memberX, member.verticalPhysics.positionY, charHeight)
        ) {
          val safeRespawnX = (cp.x + cp.respawnOffsetX).coerceAtLeast(minValidStartX)
          val snapshot = CheckpointSnapshot(
            checkpointId = cp.id,
            orderIndex = cp.orderIndex,
            respawnProgressionX = safeRespawnX,
            respawnY = cp.y + cp.respawnOffsetY,
          )
          activeCheckpoint = snapshot
          checkpointEvents.add(
            CheckpointActivationEvent(
              triggeringSlotIndex = slotIndex,
              characterId = member.characterId,
              snapshot = snapshot,
            ),
          )
        }
      }

      updatedMembers[slotIndex] = member
    }

    val nextInteractionState = interactionState.copy(
      activeSpeedBoostMultiplier = activeBoostMultiplier,
      speedBoostRemainingSeconds = boostRemaining,
      cooldownsBySlot = cooldownsBySlot.map { it.toMap() },
      activeOverlapsBySlot = nextOverlapsBySlot.map { it.toSet() },
      activeLaunchSurgeBySlot = surgesBySlot.toList(),
      invulnerabilityRemainingBySlot = invulnBySlot.toList(),
      hazardDamageTakenBySlot = damageBySlot.toList(),
      hazardHitCountBySlot = hitCountBySlot.toList(),
      collectedSharedIds = collectedShared.toSet(),
      collectedIndividualBySlot = collectedIndividual.map { it.toSet() },
      rewardTotalsByItemKind = rewardTotals.toMap(),
      totalCollectiblesClaimed = totalCollected,
      activeCheckpoint = activeCheckpoint,
    )

    return WorldInteractionStepResult(
      interactionState = nextInteractionState,
      members = updatedMembers.toList(),
      supportingSurfaceIds = updatedSurfaces.toList(),
      launchEvents = launchEvents.toList(),
      boosterEvents = boosterEvents.toList(),
      hazardEvents = hazardEvents.toList(),
      collectibleEvents = collectibleEvents.toList(),
      checkpointEvents = checkpointEvents.toList(),
    )
  }
}
