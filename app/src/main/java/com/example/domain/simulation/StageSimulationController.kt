package com.example.domain.simulation

import com.example.domain.level.LevelDefinition
import kotlin.math.abs

/**
 * Pure-Kotlin result returned by a level-loading port used for deterministic act-to-act transitions.
 */
sealed interface StageLevelLoadOutcome {
  data class Loaded(
    val level: LevelDefinition,
    val validationWarningCount: Int = 0,
  ) : StageLevelLoadOutcome

  data class Failed(
    val requestedLevelId: String,
    val reason: String,
  ) : StageLevelLoadOutcome
}

/**
 * Pure-Kotlin port decoupling `com.example.domain.simulation` from Android `AssetManager`.
 * Production code bridges this to Phase 2's `LevelRepository` via `LevelRepositoryStageLoader`.
 */
interface StageLevelLoader {
  suspend fun loadValidatedLevel(levelId: String): StageLevelLoadOutcome
}

/**
 * Result of executing a [StageSimulationState.applyLifecycleEvent] command.
 */
data class StageCommandResult(
  val state: StageSimulationState,
  val transition: StageLifecycleTransitionResult,
) {
  val accepted: Boolean get() = transition is StageLifecycleTransitionResult.Transitioned
}

/**
 * Result of advancing [StageSimulationState] by an explicit elapsed duration.
 */
data class StageTickResult(
  val state: StageSimulationState,
  val terrainTick: TerrainSquadTickResult?,
  val breakableWallEvents: List<BreakableWallEvent> = emptyList(),
  val zipRailEvents: List<ZipRailEvent> = emptyList(),
  val fallingRockEvents: List<FallingRockEvent> = emptyList(),
  val spawnedProjectileIds: List<String> = emptyList(),
  val extendedHazardEvents: List<HazardHitEvent> = emptyList(),
  val bossEncounterEntered: BossEncounterEnteredEvent? = null,
  val bossEncounterCompleted: BossEncounterCompletedEvent? = null,
  val actCompletionResult: ActCompletionResult? = null,
  val ignoredBecauseNotRunning: Boolean = false,
)

/**
 * Deterministic top-level stage simulation coordinator integrating:
 * - Phase 3E [StageLifecycleMachine] (`NOT_STARTED`, `LOADING`, `READY`, `RUNNING`, `PAUSED`,
 *   `BOSS_ENCOUNTER`, `ACT_COMPLETED`, `FAILED`)
 * - Phase 3D [TerrainSquadSimulationState] (slopes, flat terrain, platforms, gaps, solid walls,
 *   springs, dash rings, speed boosters, hazards, collectibles, checkpoints, pit recovery)
 * - Phase 3E extended level objects (`BREAKABLE_WALL`, `ZIP_RAIL`, `TURRET_BADNIK`,
 *   `FALLING_ROCK`, `BOSS_ARENA_TRIGGER`, `GOAL_SIGNPOST`)
 * - Boss encounter entry/completion state transitions (no boss AI or artwork)
 * - Exactly-once act completion rewards and permanent cross-act progression preservation.
 */
data class StageSimulationState(
  val levelId: String,
  val zoneId: String,
  val actId: String,
  val actNumber: Int,
  val stageLifecycle: StageLifecycleState = StageLifecycleState.READY,
  val terrainSim: TerrainSquadSimulationState,
  val extendedCatalog: StageExtendedObjectCatalog = StageExtendedObjectCatalog(),
  val extendedState: StageExtendedObjectState = StageExtendedObjectState.initialFor(extendedCatalog),
  val permanentProgression: PermanentProgressionState = PermanentProgressionState(),
  val activeBossEncounter: BossEncounterState? = null,
  val completionResult: ActCompletionResult? = null,
  val failureReason: String? = null,
  val characterTraversalTags: Map<String, String> = DEFAULT_CHARACTER_TRAVERSAL_TAGS,
  val requireBossCompletionBeforeGoal: Boolean = true,
) {
  init {
    require(levelId.isNotBlank()) { "levelId must not be blank." }
    require(zoneId.isNotBlank()) { "zoneId must not be blank." }
    require(actId.isNotBlank()) { "actId must not be blank." }
    require(actNumber >= 1) { "actNumber must be >= 1, got $actNumber." }
  }

  val isRunningGameplay: Boolean
    get() = stageLifecycle == StageLifecycleState.RUNNING

  val isBossEncounterActive: Boolean
    get() = stageLifecycle == StageLifecycleState.BOSS_ENCOUNTER && activeBossEncounter != null && !activeBossEncounter.isDefeated

  // ---------------------------------------------------------------------------
  // Lifecycle Commands
  // ---------------------------------------------------------------------------

  fun beginLoad(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.BEGIN_LOAD)

  fun markLoadSucceeded(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.LOAD_SUCCEEDED)

  fun markLoadFailed(reason: String): StageCommandResult {
    val cmd = applyLifecycleEvent(StageLifecycleEvent.LOAD_FAILED)
    return if (cmd.accepted) cmd.copy(state = cmd.state.copy(failureReason = reason)) else cmd
  }

  fun start(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.START)

  fun pause(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.PAUSE)

  fun resume(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.RESUME)

  fun prepareNextAct(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.PREPARE_NEXT_ACT)

  fun fail(reason: String): StageCommandResult {
    val cmd = applyLifecycleEvent(StageLifecycleEvent.FAIL)
    return if (cmd.accepted) cmd.copy(state = cmd.state.copy(failureReason = reason)) else cmd
  }

  fun restart(): StageCommandResult = applyLifecycleEvent(StageLifecycleEvent.RESTART)

  fun applyLifecycleEvent(event: StageLifecycleEvent): StageCommandResult {
    val transition = StageLifecycleMachine.transition(stageLifecycle, event)
    if (transition is StageLifecycleTransitionResult.Rejected) {
      return StageCommandResult(state = this, transition = transition)
    }

    val nextLifecycle = transition.currentState
    val nextState = when (event) {
      StageLifecycleEvent.START -> {
        val startedSim = if (terrainSim.foundation.lifecycle == SimulationLifecycleState.NOT_STARTED) {
          terrainSim.start().state
        } else {
          terrainSim
        }
        copy(
          stageLifecycle = nextLifecycle,
          terrainSim = startedSim,
          failureReason = null,
        )
      }

      StageLifecycleEvent.PAUSE -> {
        val pausedSim = if (terrainSim.foundation.lifecycle == SimulationLifecycleState.RUNNING) {
          terrainSim.pause().state
        } else {
          terrainSim
        }
        copy(stageLifecycle = nextLifecycle, terrainSim = pausedSim)
      }

      StageLifecycleEvent.RESUME -> {
        val resumedSim = if (terrainSim.foundation.lifecycle == SimulationLifecycleState.PAUSED) {
          terrainSim.resume().state
        } else {
          terrainSim
        }
        copy(stageLifecycle = nextLifecycle, terrainSim = resumedSim)
      }

      StageLifecycleEvent.ENTER_BOSS_ENCOUNTER -> copy(stageLifecycle = nextLifecycle)

      StageLifecycleEvent.COMPLETE_BOSS_ENCOUNTER -> copy(stageLifecycle = nextLifecycle)

      StageLifecycleEvent.COMPLETE_ACT -> {
        val pausedSim = if (terrainSim.foundation.lifecycle == SimulationLifecycleState.RUNNING) {
          terrainSim.pause().state
        } else {
          terrainSim
        }
        copy(stageLifecycle = nextLifecycle, terrainSim = pausedSim)
      }

      StageLifecycleEvent.FAIL,
      StageLifecycleEvent.LOAD_FAILED,
      StageLifecycleEvent.PREPARE_NEXT_ACT,
      StageLifecycleEvent.BEGIN_LOAD,
      -> {
        val haltedSim = if (terrainSim.foundation.lifecycle == SimulationLifecycleState.RUNNING) {
          terrainSim.pause().state
        } else {
          terrainSim
        }
        copy(stageLifecycle = nextLifecycle, terrainSim = haltedSim)
      }

      StageLifecycleEvent.LOAD_SUCCEEDED -> copy(
        stageLifecycle = nextLifecycle,
        failureReason = null,
      )

      StageLifecycleEvent.RESTART -> {
        val restartedSim = when (terrainSim.foundation.lifecycle) {
          SimulationLifecycleState.NOT_STARTED -> terrainSim.start().state
          SimulationLifecycleState.RUNNING,
          SimulationLifecycleState.PAUSED,
          SimulationLifecycleState.STOPPED,
          -> terrainSim.restart().state
        }
        copy(
          stageLifecycle = nextLifecycle,
          terrainSim = restartedSim,
          extendedState = StageExtendedObjectState.initialFor(extendedCatalog),
          activeBossEncounter = null,
          completionResult = null,
          failureReason = null,
        )
      }
    }
    return StageCommandResult(state = nextState, transition = transition)
  }

  /**
   * Completes the currently active boss encounter, records boss defeat to prevent re-triggering,
   * grants optional [bonusRewards] once, and transitions back to [StageLifecycleState.RUNNING]
   * so automatic forward scrolling resumes toward the act goal.
   */
  fun completeActiveBossEncounter(
    bonusRewards: Map<String, Int> = emptyMap(),
  ): Pair<StageCommandResult, BossEncounterCompletedEvent?> {
    val active = activeBossEncounter
    if (stageLifecycle != StageLifecycleState.BOSS_ENCOUNTER || active == null || active.isDefeated) {
      return StageCommandResult(
        state = this,
        transition = StageLifecycleTransitionResult.Rejected(
          currentState = stageLifecycle,
          event = StageLifecycleEvent.COMPLETE_BOSS_ENCOUNTER,
          reason = "No active undefeated boss encounter to complete.",
        ),
      ) to null
    }

    val transition = StageLifecycleMachine.transition(
      stageLifecycle,
      StageLifecycleEvent.COMPLETE_BOSS_ENCOUNTER,
    )
    if (transition is StageLifecycleTransitionResult.Rejected) {
      return StageCommandResult(state = this, transition = transition) to null
    }

    val updatedExtended = extendedState.copy(
      completedBossEncounterIds = extendedState.completedBossEncounterIds + active.encounterId,
    )
    val updatedPermanent = permanentProgression
      .recordRewards(bonusRewards)
      .copy(completedBossEncounterIds = permanentProgression.completedBossEncounterIds + active.encounterId)

    val resumedSim = if (terrainSim.foundation.lifecycle == SimulationLifecycleState.PAUSED) {
      terrainSim.resume().state
    } else {
      terrainSim
    }

    val event = BossEncounterCompletedEvent(
      encounterId = active.encounterId,
      bossId = active.bossId,
      isActFinale = active.isActFinale,
      bonusRewardsApplied = bonusRewards,
    )
    val nextState = copy(
      stageLifecycle = transition.currentState,
      terrainSim = resumedSim,
      extendedState = updatedExtended,
      permanentProgression = updatedPermanent,
      activeBossEncounter = active.copy(isDefeated = true),
    )
    return StageCommandResult(state = nextState, transition = transition) to event
  }

  /**
   * Routes a raw [TouchEvent] into the underlying squad simulation when stage gameplay is active.
   * Jumping while attached to a zip rail cleanly detaches the member into airborne jump physics.
   */
  fun onTouchEvent(event: TouchEvent): Pair<StageSimulationState, TerrainSquadTouchResult?> {
    if (stageLifecycle != StageLifecycleState.RUNNING) {
      return this to null
    }
    val touchRes = terrainSim.onTouchEvent(event)
    var nextExtended = extendedState
    if (touchRes.squadTouch.jumpOutcomes.any { it.accepted }) {
      val detached = extendedState.attachedZipRailBySlot.toMutableList()
      val cooldowns = extendedState.zipRailCooldownsBySlot.map { it.toMutableMap() }
      touchRes.squadTouch.jumpOutcomes.forEach { outcome ->
        if (outcome.accepted) {
          val railId = detached[outcome.slotIndex]
          if (railId != null) {
            detached[outcome.slotIndex] = null
            cooldowns[outcome.slotIndex][railId] = ZipRailDefinition.DEFAULT_REGRAB_COOLDOWN_SECONDS
          }
        }
      }
      nextExtended = nextExtended.copy(
        attachedZipRailBySlot = detached.toList(),
        zipRailCooldownsBySlot = cooldowns.map { it.toMap() },
      )
    }
    return copy(terrainSim = touchRes.state, extendedState = nextExtended) to touchRes
  }

  // ---------------------------------------------------------------------------
  // Fixed-Timestep Simulation Step
  // ---------------------------------------------------------------------------

  /**
   * Advances stage simulation by [elapsedSeconds] strictly when [stageLifecycle] is `RUNNING`.
   * During `PAUSED`, `READY`, `LOADING`, `BOSS_ENCOUNTER`, `ACT_COMPLETED`, or `FAILED`,
   * forward scrolling and world simulation stay frozen cleanly.
   */
  fun advance(elapsedSeconds: Double): StageTickResult {
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }

    if (stageLifecycle != StageLifecycleState.RUNNING) {
      return StageTickResult(
        state = this,
        terrainTick = null,
        ignoredBecauseNotRunning = true,
      )
    }

    val prevProgressionX = terrainSim.foundation.progression.positionX
    val prevMemberXs = List(SQUAD_SIZE) { idx ->
      prevProgressionX + terrainSim.memberAt(idx).currentFormationOffsetX
    }

    val terrainTick = terrainSim.advance(elapsedSeconds)
    var nextSim = terrainTick.state
    val stepSeconds = terrainTick.foundationTick.stepsExecuted *
      terrainSim.foundation.clock.config.fixedStepSeconds
    val simulatedSeconds = nextSim.foundation.clock.totalSimulatedSeconds

    val wallEvents = mutableListOf<BreakableWallEvent>()
    val railEvents = mutableListOf<ZipRailEvent>()
    val rockEvents = mutableListOf<FallingRockEvent>()
    val spawnedProjectileIds = mutableListOf<String>()
    val extHazardEvents = mutableListOf<HazardHitEvent>()
    var bossEnteredEvent: BossEncounterEnteredEvent? = null
    var completionResultEmitted: ActCompletionResult? = null
    var nextLifecycle = stageLifecycle
    var nextBossEncounter = activeBossEncounter
    var nextCompletionResult = completionResult
    var nextPermanent = permanentProgression

    var nextExtended = extendedState
    val charHeight = nextSim.boundaryConfig.characterCollisionHeightUnits

    if (terrainTick.foundationTick.stepsExecuted > 0 && stepSeconds > 0.0) {
      // 1. Breakable Walls (independent per slot; once broken, stays open for trailing squadmates).
      val brokenWalls = nextExtended.brokenWallIds.toMutableSet()
      val postProgX = nextSim.foundation.progression.positionX
      val wallAdjustedMembers = nextSim.squad.members.mapIndexed { slotIndex, member ->
        var updated = member
        val memberX = postProgX + member.currentFormationOffsetX
        val memberY = member.verticalPhysics.positionY
        for (wall in extendedCatalog.breakableWalls) {
          if (wall.id in brokenWalls) continue
          val hitHorizontally = (prevMemberXs[slotIndex] <= wall.frontFaceX + 0.5f && memberX >= wall.frontFaceX) ||
            abs(memberX - wall.x) <= wall.halfThicknessUnits
          if (hitHorizontally && wall.overlapsVertically(memberY, charHeight)) {
            val tag = characterTraversalTags[member.characterId]
            val canBreakByTag = wall.requiredTraversalTag == null || tag == wall.requiredTraversalTag
            val canBreakByPower = canBreakByTag && (
              tag == "Wall-Break" ||
                member.abilityState.isActive ||
                nextSim.interactionState.isSpeedBoostActive
              )
            if (canBreakByPower) {
              brokenWalls.add(wall.id)
              wallEvents.add(
                BreakableWallEvent(
                  slotIndex = slotIndex,
                  characterId = member.characterId,
                  wallId = wall.id,
                  wasBroken = true,
                  blockedAtX = null,
                ),
              )
            } else {
              val blockedOffset = wall.frontFaceX - postProgX
              updated = updated.copy(currentFormationOffsetX = blockedOffset)
              wallEvents.add(
                BreakableWallEvent(
                  slotIndex = slotIndex,
                  characterId = member.characterId,
                  wallId = wall.id,
                  wasBroken = false,
                  blockedAtX = wall.frontFaceX,
                ),
              )
            }
          }
        }
        updated
      }
      nextSim = nextSim.copy(squad = nextSim.squad.copy(members = wallAdjustedMembers))
      nextExtended = nextExtended.copy(brokenWallIds = brokenWalls.toSet())

      // 2. Zip Rails (independent per slot attachment, elevation tracking, speed bonus & end dismount).
      val attachedRails = nextExtended.attachedZipRailBySlot.toMutableList()
      val railCooldowns = nextExtended.zipRailCooldownsBySlot.map { map ->
        map.mapValues { (_, rem) -> (rem - stepSeconds).coerceAtLeast(0.0) }
          .filterValues { it > 0.0 }
          .toMutableMap()
      }
      val railUpdatedMembers = nextSim.squad.members.mapIndexed { slotIndex, member ->
        var updated = member
        val memberX = nextSim.foundation.progression.positionX + member.currentFormationOffsetX
        val attachedId = attachedRails[slotIndex]
        if (attachedId != null) {
          val rail = extendedCatalog.zipRails.firstOrNull { it.id == attachedId }
          if (rail == null || memberX >= rail.endX) {
            attachedRails[slotIndex] = null
            if (rail != null) {
              railCooldowns[slotIndex][rail.id] = rail.regrabCooldownSeconds
              railEvents.add(ZipRailEvent(slotIndex, member.characterId, rail.id, ZipRailEventKind.DISMOUNTED_END))
            }
            updated = updated.copy(
              verticalPhysics = updated.verticalPhysics.copy(
                movementState = CharacterMovementState.JUMP_DESCENDING,
              ),
            )
          } else {
            val nextOffset = nextSim.squad.formationConfig.clampAbilityOffset(
              targetOffsetX = updated.targetFormationOffsetX,
              candidateOffsetX = updated.currentFormationOffsetX +
                (rail.railSpeedBonusUnitsPerSec.toDouble() * stepSeconds).toFloat(),
            )
            val newX = nextSim.foundation.progression.positionX + nextOffset
            val railY = rail.elevationAt(newX)
            updated = updated.copy(
              currentFormationOffsetX = nextOffset,
              verticalPhysics = updated.verticalPhysics.copy(
                positionY = railY,
                velocityY = 0f,
                movementState = CharacterMovementState.GROUNDED,
                aerialExtension = null,
              ),
            )
          }
        } else {
          for (rail in extendedCatalog.zipRails) {
            val onCooldown = (railCooldowns[slotIndex][rail.id] ?: 0.0) > 0.0
            if (!onCooldown && rail.canGrab(memberX, member.verticalPhysics.positionY)) {
              attachedRails[slotIndex] = rail.id
              val railY = rail.elevationAt(memberX)
              updated = updated.copy(
                verticalPhysics = updated.verticalPhysics.copy(
                  positionY = railY,
                  velocityY = 0f,
                  movementState = CharacterMovementState.GROUNDED,
                  aerialExtension = null,
                ),
              )
              railEvents.add(ZipRailEvent(slotIndex, member.characterId, rail.id, ZipRailEventKind.ATTACHED))
              break
            }
          }
        }
        updated
      }
      nextSim = nextSim.copy(squad = nextSim.squad.copy(members = railUpdatedMembers))
      nextExtended = nextExtended.copy(
        attachedZipRailBySlot = attachedRails.toList(),
        zipRailCooldownsBySlot = railCooldowns.map { it.toMap() },
      )

      // 3. Turret Badnik Projectiles (deterministic firing cadence + lifetime + per-slot hazard hits).
      val nextFireMap = nextExtended.turretNextFireSeconds.toMutableMap()
      var projCounter = nextExtended.projectileSequenceCounter
      val projectiles = nextExtended.activeProjectiles.mapNotNull { proj ->
        val newLife = proj.remainingLifetimeSeconds - stepSeconds
        if (newLife <= 0.0) {
          null
        } else {
          proj.copy(
            x = proj.x + (proj.velocityX.toDouble() * stepSeconds).toFloat(),
            remainingLifetimeSeconds = newLife,
          )
        }
      }.toMutableList()

      val leadX = nextSim.worldPositionOf(0).x
      for (turret in extendedCatalog.turrets) {
        val nextFireAt = nextFireMap[turret.id] ?: turret.initialDelaySeconds
        if (abs(turret.x - leadX) <= turret.activationRangeUnits && simulatedSeconds >= nextFireAt) {
          projCounter += 1L
          val projId = "${turret.id}_proj_$projCounter"
          val dirSign = if (turret.projectileDirectionX >= 0f) 1f else -1f
          projectiles.add(
            ActiveTurretProjectile(
              id = projId,
              sourceTurretId = turret.id,
              x = turret.x,
              y = turret.y,
              velocityX = turret.projectileSpeedUnitsPerSec * dirSign,
              radiusUnits = turret.projectileRadiusUnits,
              remainingLifetimeSeconds = turret.projectileLifetimeSeconds,
              damage = turret.damage,
              knockbackVelocityY = turret.knockbackVelocityY,
              invulnerabilityDurationSeconds = turret.invulnerabilityDurationSeconds,
            ),
          )
          spawnedProjectileIds.add(projId)
          nextFireMap[turret.id] = simulatedSeconds + turret.fireIntervalSeconds
        }
      }

      // Check projectile hits independently per slot honoring invulnerability timers.
      val invuln = nextSim.interactionState.invulnerabilityRemainingBySlot.toMutableList()
      val dmg = nextSim.interactionState.hazardDamageTakenBySlot.toMutableList()
      val hits = nextSim.interactionState.hazardHitCountBySlot.toMutableList()
      val projMembers = nextSim.squad.members.toMutableList()
      val survivingProjectiles = mutableListOf<ActiveTurretProjectile>()

      for (proj in projectiles) {
        var consumed = false
        for (slotIndex in 0 until SQUAD_SIZE) {
          if (invuln[slotIndex] > 0.0) continue
          val m = projMembers[slotIndex]
          val mx = nextSim.foundation.progression.positionX + m.currentFormationOffsetX
          if (proj.overlapsCharacter(mx, m.verticalPhysics.positionY, charHeight)) {
            val hazardDef = HazardDefinition(
              id = proj.id,
              hazardKind = "turret_projectile",
              x = proj.x,
              y = proj.y,
              damage = proj.damage,
              knockbackVelocityY = proj.knockbackVelocityY,
              invulnerabilityDurationSeconds = proj.invulnerabilityDurationSeconds,
            )
            val consequence = nextSim.hazardConsequenceHandler.resolveHit(
              hazard = hazardDef,
              slotIndex = slotIndex,
              characterId = m.characterId,
              worldPosition = WorldPoint(mx, m.verticalPhysics.positionY),
            )
            dmg[slotIndex] += consequence.damageApplied
            hits[slotIndex] += 1
            invuln[slotIndex] = consequence.invulnerabilityDurationSeconds
            projMembers[slotIndex] = m.copy(
              verticalPhysics = m.verticalPhysics.copy(
                velocityY = maxOf(m.verticalPhysics.velocityY, consequence.upwardKnockbackVelocityY),
                movementState = CharacterMovementState.JUMP_ASCENDING,
                aerialExtension = null,
              ),
            )
            extHazardEvents.add(HazardHitEvent(slotIndex, m.characterId, proj.id, consequence))
            consumed = true
            break
          }
        }
        if (!consumed) survivingProjectiles.add(proj)
      }

      // 4. Falling Rocks (proximity trigger -> telegraph -> gravity fall -> impact + independent hits).
      val rockStates = nextExtended.fallingRockStates.toMutableMap()
      for (rock in extendedCatalog.fallingRocks) {
        val current = rockStates[rock.id] ?: FallingRockRuntimeState(rock.id, FallingRockPhase.DORMANT, rock.spawnY)
        val updatedRock = when (current.phase) {
          FallingRockPhase.DORMANT -> {
            val anyClose = (0 until SQUAD_SIZE).any { slot ->
              val mx = nextSim.foundation.progression.positionX + projMembers[slot].currentFormationOffsetX
              abs(rock.x - mx) <= rock.triggerDistanceUnits
            }
            if (anyClose) {
              rockEvents.add(FallingRockEvent(rock.id, FallingRockPhase.TELEGRAPHING))
              current.copy(
                phase = FallingRockPhase.TELEGRAPHING,
                telegraphRemainingSeconds = rock.telegraphSeconds,
              )
            } else {
              current
            }
          }

          FallingRockPhase.TELEGRAPHING -> {
            val rem = (current.telegraphRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
            if (rem <= 0.0) {
              rockEvents.add(FallingRockEvent(rock.id, FallingRockPhase.FALLING))
              current.copy(phase = FallingRockPhase.FALLING, telegraphRemainingSeconds = 0.0)
            } else {
              current.copy(telegraphRemainingSeconds = rem)
            }
          }

          FallingRockPhase.FALLING -> {
            val nextVy = (current.velocityY.toDouble() - rock.gravityUnitsPerSecSq.toDouble() * stepSeconds)
              .coerceAtLeast(-rock.maxFallSpeedUnitsPerSec.toDouble())
            val nextY = (current.currentY.toDouble() + nextVy * stepSeconds).toFloat()
            if (nextY <= rock.impactFloorY) {
              rockEvents.add(FallingRockEvent(rock.id, FallingRockPhase.IMPACTED))
              current.copy(phase = FallingRockPhase.IMPACTED, currentY = rock.impactFloorY, velocityY = 0f)
            } else {
              current.copy(currentY = nextY, velocityY = nextVy.toFloat())
            }
          }

          FallingRockPhase.IMPACTED -> current
        }
        rockStates[rock.id] = updatedRock

        if (updatedRock.phase == FallingRockPhase.FALLING) {
          for (slotIndex in 0 until SQUAD_SIZE) {
            if (invuln[slotIndex] > 0.0) continue
            val m = projMembers[slotIndex]
            val mx = nextSim.foundation.progression.positionX + m.currentFormationOffsetX
            val my = m.verticalPhysics.positionY + charHeight * 0.5f
            val overlapX = abs(mx - rock.x) <= rock.halfWidth
            val overlapY = abs(my - updatedRock.currentY) <= rock.halfHeight + charHeight * 0.5f
            if (overlapX && overlapY) {
              val hazardDef = HazardDefinition(
                id = rock.id,
                hazardKind = "falling_rock",
                x = rock.x,
                y = updatedRock.currentY,
                damage = rock.damage,
                knockbackVelocityY = rock.knockbackVelocityY,
                invulnerabilityDurationSeconds = rock.invulnerabilityDurationSeconds,
              )
              val consequence = nextSim.hazardConsequenceHandler.resolveHit(
                hazard = hazardDef,
                slotIndex = slotIndex,
                characterId = m.characterId,
                worldPosition = WorldPoint(mx, m.verticalPhysics.positionY),
              )
              dmg[slotIndex] += consequence.damageApplied
              hits[slotIndex] += 1
              invuln[slotIndex] = consequence.invulnerabilityDurationSeconds
              extHazardEvents.add(HazardHitEvent(slotIndex, m.characterId, rock.id, consequence))
            }
          }
        }
      }

      nextSim = nextSim.copy(
        squad = nextSim.squad.copy(members = projMembers.toList()),
        interactionState = nextSim.interactionState.copy(
          invulnerabilityRemainingBySlot = invuln.toList(),
          hazardDamageTakenBySlot = dmg.toList(),
          hazardHitCountBySlot = hits.toList(),
        ),
      )
      nextExtended = nextExtended.copy(
        turretNextFireSeconds = nextFireMap.toMap(),
        activeProjectiles = survivingProjectiles,
        projectileSequenceCounter = projCounter,
        fallingRockStates = rockStates.toMap(),
      )

      // 5. Boss Arena Triggers (enter BOSS_ENCOUNTER, move into arena, restore formation).
      for (trigger in extendedCatalog.bossArenaTriggers) {
        if (trigger.encounterId in nextExtended.completedBossEncounterIds) continue
        if (nextBossEncounter?.encounterId == trigger.encounterId) continue
        val triggeringSlot = (0 until SQUAD_SIZE).firstOrNull { slot ->
          val mx = nextSim.foundation.progression.positionX + nextSim.memberAt(slot).currentFormationOffsetX
          prevMemberXs[slot] <= trigger.triggerX && mx >= trigger.triggerX
        }
        if (triggeringSlot != null) {
          val transition = StageLifecycleMachine.transition(
            nextLifecycle,
            StageLifecycleEvent.ENTER_BOSS_ENCOUNTER,
          )
          if (transition is StageLifecycleTransitionResult.Transitioned) {
            val minArenaProgX = trigger.arenaStartX +
              TerrainSquadSimulationState.defaultStartXForFormation(nextSim.squad.formationConfig) + 40f
            val arenaProgX = nextSim.foundation.progression.positionX
              .coerceIn(minArenaProgX, trigger.arenaEndX)
            val restoredMembers = nextSim.squad.members.mapIndexed { idx, m ->
              val targetOffset = nextSim.squad.formationConfig.targetOffsetForSlot(idx)
              val memberX = arenaProgX + targetOffset
              val support = nextSim.terrainWorld.findSupportingSurfaceAt(memberX, m.verticalPhysics.positionY)
                ?: nextSim.terrainWorld.surfacesAtX(memberX).firstOrNull()
              val y = support?.surfaceY ?: nextSim.squad.initialGroundY
              m.copy(
                targetFormationOffsetX = targetOffset,
                currentFormationOffsetX = targetOffset,
                verticalPhysics = m.verticalPhysics.copy(
                  positionY = y,
                  velocityY = 0f,
                  movementState = if (support != null) CharacterMovementState.GROUNDED else CharacterMovementState.JUMP_DESCENDING,
                  aerialExtension = null,
                ),
                abilityState = nextSim.squad.abilityRegistry.initialStateFor(m.characterId),
                rejoinStatus = FormationRejoinStatus.IN_FORMATION,
              )
            }
            nextSim = nextSim.copy(
              squad = nextSim.squad.copy(
                foundation = nextSim.foundation.copy(
                  progression = nextSim.foundation.progression.copy(positionX = arenaProgX),
                  camera = nextSim.foundation.camera.movedTo(
                    WorldPoint(
                      x = arenaProgX + nextSim.foundation.cameraLeadOffsetX,
                      y = nextSim.foundation.camera.position.y,
                    ),
                  ),
                ),
                members = restoredMembers,
              ).pause().state,
              supportingSurfaceIds = restoredMembers.mapIndexed { idx, m ->
                nextSim.terrainWorld.findSupportingSurfaceAt(arenaProgX + m.currentFormationOffsetX, m.verticalPhysics.positionY)?.id
              },
            )
            nextLifecycle = transition.currentState
            nextBossEncounter = BossEncounterState(
              encounterId = trigger.encounterId,
              bossId = trigger.bossId,
              arenaStartX = trigger.arenaStartX,
              arenaEndX = trigger.arenaEndX,
              cameraPreset = trigger.cameraPreset,
              isActFinale = trigger.isActFinale,
              enteredAtSimulatedSeconds = simulatedSeconds,
              formationRestored = true,
              isDefeated = false,
            )
            bossEnteredEvent = BossEncounterEnteredEvent(
              encounterId = trigger.encounterId,
              bossId = trigger.bossId,
              arenaStartX = trigger.arenaStartX,
              arenaEndX = trigger.arenaEndX,
              triggeringSlotIndex = triggeringSlot,
            )
            break
          }
        }
      }

      // 6. Goal Signpost Activation (exactly-once completion & rewards).
      if (nextLifecycle == StageLifecycleState.RUNNING && nextCompletionResult == null) {
        val activatedGoals = nextExtended.activatedGoalIds.toMutableSet()
        for (goal in extendedCatalog.goalSignposts) {
          if (goal.id in activatedGoals) continue
          val requiredBossOk = !requireBossCompletionBeforeGoal ||
            goal.triggerBossEncounterId == null ||
            goal.triggerBossEncounterId in nextExtended.completedBossEncounterIds
          if (!requiredBossOk) continue

          val reachedByAnySlot = (0 until SQUAD_SIZE).any { slot ->
            val m = nextSim.memberAt(slot)
            val mx = nextSim.foundation.progression.positionX + m.currentFormationOffsetX
            goal.overlapsOrCrossed(prevMemberXs[slot], mx, m.verticalPhysics.positionY, charHeight)
          }
          if (reachedByAnySlot) {
            val transition = StageLifecycleMachine.transition(nextLifecycle, StageLifecycleEvent.COMPLETE_ACT)
            if (transition is StageLifecycleTransitionResult.Transitioned) {
              activatedGoals.add(goal.id)
              nextExtended = nextExtended.copy(activatedGoalIds = activatedGoals.toSet())
              val combinedRewards = mutableMapOf<String, Int>()
              nextSim.interactionState.rewardTotalsByItemKind.forEach { (k, v) ->
                combinedRewards[k] = (combinedRewards[k] ?: 0) + v
              }
              goal.completionRewards.forEach { (k, v) ->
                combinedRewards[k] = (combinedRewards[k] ?: 0) + v
              }
              val result = ActCompletionResult(
                levelId = levelId,
                zoneId = zoneId,
                actId = actId,
                actNumber = actNumber,
                goalId = goal.id,
                nextLevelId = goal.nextLevelId,
                completionRewardTag = goal.completionRewardTag,
                collectedItemTotals = nextSim.interactionState.rewardTotalsByItemKind.toMap(),
                totalCollectiblesClaimed = nextSim.interactionState.totalCollectiblesClaimed,
                stageCompletionRewardsApplied = combinedRewards.toMap(),
                lastCheckpoint = nextSim.interactionState.activeCheckpoint,
                completedBossEncounterIds = nextExtended.completedBossEncounterIds.toSet(),
                finalProgressionX = nextSim.foundation.progression.positionX,
                totalSimulatedSeconds = simulatedSeconds,
              )
              nextLifecycle = transition.currentState
              nextCompletionResult = result
              completionResultEmitted = result
              nextPermanent = nextPermanent.recordStageCompletion(result)
              nextSim = nextSim.pause().state
              break
            }
          }
        }
      }
    }

    return StageTickResult(
      state = copy(
        stageLifecycle = nextLifecycle,
        terrainSim = nextSim,
        extendedState = nextExtended,
        permanentProgression = nextPermanent,
        activeBossEncounter = nextBossEncounter,
        completionResult = nextCompletionResult,
      ),
      terrainTick = terrainTick,
      breakableWallEvents = wallEvents.toList(),
      zipRailEvents = railEvents.toList(),
      fallingRockEvents = rockEvents.toList(),
      spawnedProjectileIds = spawnedProjectileIds.toList(),
      extendedHazardEvents = extHazardEvents.toList(),
      bossEncounterEntered = bossEnteredEvent,
      actCompletionResult = completionResultEmitted,
    )
  }

  /**
   * Executes a deterministic act-to-act transition loading and validating [request.nextLevelId]
   * through [levelLoader] (bridged to Phase 2's `LevelRepository`).
   *
   * - Preserves [request.permanentProgression] regardless of success or failure.
   * - On failure, returns [ActTransitionResult.Failure] with explicit reason and safe `FAILED` state.
   * - On success, returns a fresh `READY` [StageSimulationState] with all transient state reset.
   */
  suspend fun transitionToNextAct(
    request: ActTransitionRequest,
    levelLoader: StageLevelLoader,
    viewport: ViewportDimensions,
    clockConfig: FixedTimestepConfig = terrainSim.foundation.clock.config,
  ): ActTransitionResult {
    val loadingState = if (stageLifecycle == StageLifecycleState.ACT_COMPLETED) {
      prepareNextAct().state
    } else if (stageLifecycle != StageLifecycleState.LOADING) {
      beginLoad().state
    } else {
      this
    }

    return when (val loadOutcome = levelLoader.loadValidatedLevel(request.nextLevelId)) {
      is StageLevelLoadOutcome.Loaded -> {
        val nextStage = forLevelDefinition(
          level = loadOutcome.level,
          viewport = viewport,
          permanentProgression = request.permanentProgression,
          clockConfig = clockConfig,
        )
        ActTransitionResult.Success(
          nextStageState = nextStage,
          loadedLevelId = loadOutcome.level.id,
          validationWarningCount = loadOutcome.validationWarningCount,
          preservedProgression = request.permanentProgression,
        )
      }

      is StageLevelLoadOutcome.Failed -> {
        val failedState = loadingState.markLoadFailed(loadOutcome.reason).state
        ActTransitionResult.Failure(
          requestedLevelId = loadOutcome.requestedLevelId,
          reason = loadOutcome.reason,
          previousStageState = failedState,
          preservedProgression = request.permanentProgression,
        )
      }
    }
  }

  companion object {
    /** Canonical traversal tags verified from `PlaceholderRepository.kt`. */
    val DEFAULT_CHARACTER_TRAVERSAL_TAGS: Map<String, String> = mapOf(
      SquadCharacterIds.SONIC to "High-Speed",
      SquadCharacterIds.TAILS to "Flight",
      SquadCharacterIds.KNUCKLES to "Wall-Break",
    )

    fun forLevelDefinition(
      level: LevelDefinition,
      viewport: ViewportDimensions,
      permanentProgression: PermanentProgressionState = PermanentProgressionState(),
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      initialStartX: Float = TerrainSquadSimulationState.defaultStartXForFormation(SquadFormationConfig()),
      boundaryConfig: WorldBoundaryConfig = WorldBoundaryConfig(),
      hazardConsequenceHandler: HazardConsequenceHandler = DefaultHazardConsequenceHandler,
    ): StageSimulationState {
      val terrainSim = TerrainSquadSimulationState.forLevelDefinition(
        level = level,
        viewport = viewport,
        clockConfig = clockConfig,
        boundaryConfig = boundaryConfig,
        hazardConsequenceHandler = hazardConsequenceHandler,
        initialStartX = initialStartX,
      )
      val extendedCatalog = StageExtendedObjectCatalog.fromLevelDefinition(level)
      return StageSimulationState(
        levelId = level.id,
        zoneId = level.zoneId,
        actId = level.actId,
        actNumber = level.actNumber,
        stageLifecycle = StageLifecycleState.READY,
        terrainSim = terrainSim,
        extendedCatalog = extendedCatalog,
        extendedState = StageExtendedObjectState.initialFor(extendedCatalog),
        permanentProgression = permanentProgression,
      )
    }
  }
}
