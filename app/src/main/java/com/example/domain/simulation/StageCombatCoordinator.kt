package com.example.domain.simulation

import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectTypes
import kotlin.math.abs

/**
 * Aggregated deterministic output emitted by [StageCombatState.advance].
 */
data class StageCombatTickResult(
  val state: StageCombatState,
  val stageTick: StageTickResult? = null,
  val stepsExecuted: Int = 0,
  val combatEvents: List<CombatEvent> = emptyList(),
  val rewardEvents: List<GameplayRewardEvent> = emptyList(),
  val xpEvents: List<XpProgressionEvent> = emptyList(),
  val bossEncounterCompleted: BossEncounterCompletedEvent? = null,
  val ignoredBecauseInactive: Boolean = false,
)

/**
 * Pure-Kotlin top-level coordinator integrating Phase 3E [StageSimulationState] with Phase 3F:
 * - Independent character combat states and attacks (Sonic, Tails, Knuckles)
 * - Reusable enemy archetypes, spawns, projectiles, and extensible behavior handlers
 * - Boss encounter combat state machine, arena clamping, vulnerability windows, and defeat completion
 * - Individual HP survival, ring-shield protection, deterministic ring scatter & recovery, revival
 * - Strictly-once gameplay reward & XP progression ledger preserved across recoveries & act transitions.
 *
 * Strictly zero Android/UI/rendering/wall-clock dependencies.
 */
data class StageCombatState(
  val stage: StageSimulationState,
  val survival: SquadSurvivalState,
  val combatStates: List<CharacterCombatState>,
  val combatRegistry: CharacterCombatRegistry = CharacterCombatRegistry.default(),
  val survivalConfig: SurvivalConfig = SurvivalConfig(),
  val enemyArchetypes: Map<String, EnemyArchetypeDefinition> = EnemyBehaviorRegistry.defaultArchetypes(),
  val enemyBehaviorRegistry: EnemyBehaviorRegistry = EnemyBehaviorRegistry.default(),
  val pendingSpawns: List<EnemySpawnDefinition> = emptyList(),
  val spawnedEnemyIds: Set<String> = emptySet(),
  val activeEnemies: List<EnemyRuntimeState> = emptyList(),
  val activeEnemyProjectiles: List<EnemyProjectileState> = emptyList(),
  val bossDefinitions: Map<String, BossDefinition> = emptyMap(),
  val bossBehaviorRegistry: BossBehaviorRegistry = BossBehaviorRegistry.default(),
  val activeBoss: BossRuntimeState? = null,
  val rewardLedger: GameplayRewardLedger = GameplayRewardLedger(),
  val targetSelectionPolicy: TargetSelectionPolicy = TargetSelectionPolicy.NEAREST_DISTANCE,
  val projectileSeq: Long = 0L,
  val enemySpawnLookaheadUnits: Float = DEFAULT_ENEMY_SPAWN_LOOKAHEAD_UNITS,
) {
  init {
    require(combatStates.size == SQUAD_SIZE) {
      "combatStates must contain exactly $SQUAD_SIZE entries."
    }
    require(enemySpawnLookaheadUnits.isFinite() && enemySpawnLookaheadUnits >= 0f) {
      "enemySpawnLookaheadUnits must be finite and >= 0."
    }
  }

  val isBossCombatActive: Boolean
    get() = stage.stageLifecycle == StageLifecycleState.BOSS_ENCOUNTER && activeBoss != null && !activeBoss.isDefeated

  /**
   * Starts the underlying stage lifecycle cleanly.
   */
  fun start(): Pair<StageCombatState, StageCommandResult> {
    val cmd = stage.start()
    return copy(stage = cmd.state) to cmd
  }

  fun pause(): Pair<StageCombatState, StageCommandResult> {
    val cmd = stage.pause()
    return copy(stage = cmd.state) to cmd
  }

  fun resume(): Pair<StageCombatState, StageCommandResult> {
    val cmd = stage.resume()
    return copy(stage = cmd.state) to cmd
  }

  /**
   * Requests an attack for [slotIndex]. Allowed while running, jumping, gliding, or using aerial
   * abilities, provided the stage is active (`RUNNING` or `BOSS_ENCOUNTER`), the character is alive,
   * and their combat state is ready.
   */
  fun requestCharacterAttack(
    slotIndex: Int,
  ): Pair<StageCombatState, Pair<AttackRequestResult, CombatEvent?>> {
    require(slotIndex in 0 until SQUAD_SIZE) { "slotIndex must be in 0 until $SQUAD_SIZE." }
    val member = stage.terrainSim.memberAt(slotIndex)
    val survivalMember = survival.members[slotIndex]
    val combatMember = combatStates[slotIndex]

    if (stage.stageLifecycle != StageLifecycleState.RUNNING &&
      stage.stageLifecycle != StageLifecycleState.BOSS_ENCOUNTER
    ) {
      return this to (
        AttackRequestResult.Rejected(
          slotIndex = slotIndex,
          characterId = member.characterId,
          reason = "Stage lifecycle ${stage.stageLifecycle} does not allow attacks.",
        ) to null
        )
    }

    if (!survivalMember.isAlive) {
      return this to (
        AttackRequestResult.Rejected(
          slotIndex = slotIndex,
          characterId = member.characterId,
          reason = "Character is defeated.",
        ) to null
        )
    }

    val profile = combatRegistry.profileFor(member.characterId)
      ?: return this to (
        AttackRequestResult.Rejected(
          slotIndex = slotIndex,
          characterId = member.characterId,
          reason = "No combat profile registered for ${member.characterId}.",
        ) to null
        )

    if (!combatMember.canStartAttack) {
      return this to (
        AttackRequestResult.Rejected(
          slotIndex = slotIndex,
          characterId = member.characterId,
          reason = "Attack unavailable in phase ${combatMember.phase}.",
        ) to null
        )
    }

    val nextSeq = combatMember.currentAttackSequence + 1L
    val updatedCombat = combatMember.copy(
      phase = CharacterAttackPhase.ACTIVE,
      activeRemainingSeconds = profile.attackActiveSeconds,
      cooldownRemainingSeconds = profile.attackCooldownSeconds,
      interruptRecoveryRemainingSeconds = 0.0,
      currentAttackSequence = nextSeq,
      hitTargetIdsThisAttack = emptySet(),
      totalAttacksPerformed = combatMember.totalAttacksPerformed + 1,
    )
    val nextCombatStates = combatStates.toMutableList().apply { this[slotIndex] = updatedCombat }
    val whileAirborne = !member.verticalPhysics.isGrounded
    val whileAbilityActive = member.abilityState.isActive

    val event = CombatEvent.AttackStarted(
      slotIndex = slotIndex,
      characterId = member.characterId,
      attackSequence = nextSeq,
      whileAirborne = whileAirborne,
      whileAbilityActive = whileAbilityActive,
    )
    val result = AttackRequestResult.Started(
      slotIndex = slotIndex,
      characterId = member.characterId,
      attackSequence = nextSeq,
      activeDurationSeconds = profile.attackActiveSeconds,
    )
    return copy(combatStates = nextCombatStates.toList()) to (result to event)
  }

  /**
   * Independently heals a single alive squad member at [slotIndex].
   */
  fun healCharacter(
    slotIndex: Int,
    amount: Int,
  ): Pair<StageCombatState, CombatEvent.CharacterHealed?> {
    require(slotIndex in 0 until SQUAD_SIZE) { "slotIndex must be in 0 until $SQUAD_SIZE." }
    val (updatedMember, gained) = survival.members[slotIndex].heal(amount)
    if (gained <= 0) return this to null
    val nextMembers = survival.members.toMutableList().apply { this[slotIndex] = updatedMember }
    val event = CombatEvent.CharacterHealed(
      slotIndex = slotIndex,
      characterId = updatedMember.characterId,
      amountHealed = gained,
      currentHp = updatedMember.currentHp,
    )
    return copy(survival = survival.copy(members = nextMembers.toList())) to event
  }

  /**
   * Independently revives a defeated squad member at [slotIndex] using [hpFraction].
   */
  fun reviveCharacter(
    slotIndex: Int,
    hpFraction: Float = survivalConfig.revivalHpFraction,
  ): Pair<StageCombatState, CombatEvent.CharacterRevived?> {
    require(slotIndex in 0 until SQUAD_SIZE) { "slotIndex must be in 0 until $SQUAD_SIZE." }
    val (updatedMember, restoredHp) = survival.members[slotIndex].revive(hpFraction)
    if (restoredHp <= 0) return this to null
    val nextMembers = survival.members.toMutableList().apply { this[slotIndex] = updatedMember }
    val nextSurvival = survival.copy(
      members = nextMembers.toList(),
      isSquadFailed = false,
      failureReason = null,
    )
    val event = CombatEvent.CharacterRevived(
      slotIndex = slotIndex,
      characterId = updatedMember.characterId,
      restoredHp = restoredHp,
    )
    return copy(survival = nextSurvival) to event
  }

  /**
   * Spawns any pending enemy definitions whose `spawnX` falls within [enemySpawnLookaheadUnits]
   * of [progressionX]. Safe to call repeatedly — each `enemyId` spawns strictly once.
   */
  fun spawnEnemiesNear(progressionX: Float): Pair<StageCombatState, List<CombatEvent.EnemySpawned>> {
    if (pendingSpawns.isEmpty()) return this to emptyList()
    val spawnedEvents = mutableListOf<CombatEvent.EnemySpawned>()
    val remainingPending = mutableListOf<EnemySpawnDefinition>()
    val newEnemies = mutableListOf<EnemyRuntimeState>()
    val nextSpawnedIds = spawnedEnemyIds.toMutableSet()

    for (spawn in pendingSpawns) {
      if (spawn.enemyId in nextSpawnedIds) continue
      val archetype = enemyArchetypes[spawn.archetypeId]
      if (archetype == null) {
        remainingPending.add(spawn)
        continue
      }
      if (spawn.spawnX <= progressionX + enemySpawnLookaheadUnits) {
        val runtime = EnemyRuntimeState.spawnFrom(spawn, archetype)
        newEnemies.add(runtime)
        nextSpawnedIds.add(spawn.enemyId)
        spawnedEvents.add(
          CombatEvent.EnemySpawned(
            enemyId = runtime.enemyId,
            archetypeId = runtime.archetypeId,
            worldX = runtime.x,
            worldY = runtime.y,
          ),
        )
      } else {
        remainingPending.add(spawn)
      }
    }

    if (newEnemies.isEmpty()) return this to emptyList()
    return copy(
      pendingSpawns = remainingPending.toList(),
      spawnedEnemyIds = nextSpawnedIds.toSet(),
      activeEnemies = activeEnemies + newEnemies,
    ) to spawnedEvents.toList()
  }

  /**
   * Advances stage simulation, combat, enemies, boss encounter AI, survival timers, scattered
   * rings, and strictly-once rewards deterministically through fixed-timestep execution.
   *
   * - In `RUNNING`: executes Phase 3E [StageSimulationState.advance] first, then runs combat resolution
   *   across every executed fixed step.
   * - In `BOSS_ENCOUNTER`: keeps forward auto-scrolling locked inside the arena while stepping the
   *   fixed-timestep clock for combat, boss attack patterns, projectiles, ring scatter/recovery,
   *   and boss defeat completion back to `RUNNING`.
   */
  fun advance(elapsedSeconds: Double): StageCombatTickResult {
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }

    val lifecycle = stage.stageLifecycle
    if (lifecycle != StageLifecycleState.RUNNING && lifecycle != StageLifecycleState.BOSS_ENCOUNTER) {
      return StageCombatTickResult(
        state = this,
        ignoredBecauseInactive = true,
      )
    }

    val combatEvents = mutableListOf<CombatEvent>()
    val rewardEvents = mutableListOf<GameplayRewardEvent>()
    val xpEvents = mutableListOf<XpProgressionEvent>()
    var bossCompletedEvent: BossEncounterCompletedEvent? = null

    val stepSeconds = stage.terrainSim.foundation.clock.config.fixedStepSeconds
    var workingState = this
    var stageTick: StageTickResult? = null
    val stepsToRun: Int
    val pendingHazardHits: List<HazardHitEvent>

    if (lifecycle == StageLifecycleState.RUNNING) {
      val tick = stage.advance(elapsedSeconds)
      stageTick = tick
      stepsToRun = tick.terrainTick?.foundationTick?.stepsExecuted ?: 0
      workingState = workingState.copy(stage = tick.state)

      // 1. Sync ring collectibles from Phase 3D/3E strictly once into survival & reward ledger.
      val collectibles = tick.terrainTick?.collectibleEvents.orEmpty()
      for (col in collectibles) {
        if (col.itemKind.equals("ring", ignoreCase = true) ||
          col.itemKind.equals("gold_ring", ignoreCase = true)
        ) {
          val (nextLedger, claimed) = workingState.rewardLedger.claimOnce(
            event = GameplayRewardEvent(
              rewardKey = "collectible:${col.collectibleId}",
              sourceKind = "collectible_ring",
              sourceId = col.collectibleId,
              ringsAwarded = col.value,
              experienceAwarded = 0,
            ),
          )
          if (claimed.first != null) {
            val nextRings = workingState.survival.ringsHeld + col.value
            workingState = workingState.copy(
              survival = workingState.survival.copy(ringsHeld = nextRings),
              rewardLedger = nextLedger,
            )
            rewardEvents.add(claimed.first!!)
            combatEvents.add(
              CombatEvent.RingCollected(
                slotIndex = col.slotIndex,
                characterId = col.characterId,
                ringId = col.collectibleId,
                countAdded = col.value,
                totalRingsHeld = nextRings,
                wasScatteredRecovery = false,
              ),
            )
          }
        }
      }

      // 2. If entering a boss encounter on this tick, spawn the boss runtime immediately.
      if (tick.bossEncounterEntered != null) {
        val enc = workingState.stage.activeBossEncounter
        if (enc != null) {
          val bossDef = workingState.bossDefinitions[enc.bossId]
            ?: BossBehaviorRegistry.genericBossDefinition(enc.bossId)
          val spawnedBoss = BossRuntimeState.spawnForEncounter(
            encounter = enc,
            definition = bossDef,
            defaultFloorY = workingState.stage.terrainSim.squad.initialGroundY,
          )
          workingState = workingState.copy(
            bossDefinitions = if (enc.bossId in workingState.bossDefinitions) {
              workingState.bossDefinitions
            } else {
              workingState.bossDefinitions + (enc.bossId to bossDef)
            },
            activeBoss = spawnedBoss,
          )
          combatEvents.add(
            CombatEvent.BossPhaseChanged(
              encounterId = spawnedBoss.encounterId,
              bossId = spawnedBoss.bossId,
              newPhase = spawnedBoss.phase,
              activePatternId = bossDef.patterns.firstOrNull()?.id,
            ),
          )
        }
      }

      pendingHazardHits = tick.terrainTick?.hazardEvents.orEmpty() + tick.extendedHazardEvents
    } else {
      // BOSS_ENCOUNTER: stage scrolling remains locked; advance fixed-timestep clock directly.
      val clockAdvance = stage.terrainSim.foundation.clock.advanceSeconds(elapsedSeconds)
      stepsToRun = clockAdvance.stepsToExecute
      val updatedFoundation = stage.terrainSim.foundation.copy(clock = clockAdvance.nextState)
      workingState = workingState.copy(
        stage = stage.copy(
          terrainSim = stage.terrainSim.copy(
            squad = stage.terrainSim.squad.copy(foundation = updatedFoundation),
          ),
        ),
      )

      // Ensure activeBoss exists even if caller entered BOSS_ENCOUNTER externally.
      val activeEnc = workingState.stage.activeBossEncounter
      if (workingState.activeBoss == null && activeEnc != null && !activeEnc.isDefeated) {
        val bossDef = workingState.bossDefinitions[activeEnc.bossId]
          ?: BossBehaviorRegistry.genericBossDefinition(activeEnc.bossId)
        workingState = workingState.copy(
          bossDefinitions = workingState.bossDefinitions + (activeEnc.bossId to bossDef),
          activeBoss = BossRuntimeState.spawnForEncounter(
            encounter = activeEnc,
            definition = bossDef,
            defaultFloorY = workingState.stage.terrainSim.squad.initialGroundY,
          ),
        )
      }
      pendingHazardHits = emptyList()
    }

    // Apply any Phase 3D/3E hazard hits emitted during this advance cleanly through survival rules.
    for (hit in pendingHazardHits) {
      workingState = workingState.applyIncomingDamage(
        slotIndex = hit.slotIndex,
        sourceId = hit.hazardId,
        damageAmount = hit.consequence.damageApplied.coerceAtLeast(1),
        useRingProtection = true,
        combatEvents = combatEvents,
      )
    }

    if (workingState.survival.isSquadFailed && workingState.stage.stageLifecycle != StageLifecycleState.FAILED) {
      val reason = workingState.survival.failureReason ?: "Squad defeated."
      val failCmd = workingState.stage.fail(reason)
      workingState = workingState.copy(stage = failCmd.state)
      combatEvents.add(CombatEvent.SquadFailure(reason = reason))
    }

    // Execute combat, AI, attacks, projectiles, ring physics & failure checks per fixed step.
    val effectiveSteps = stepsToRun.coerceAtLeast(0)
    for (stepIdx in 0 until effectiveSteps) {
      if (workingState.survival.isSquadFailed) break
      if (workingState.stage.stageLifecycle == StageLifecycleState.ACT_COMPLETED ||
        workingState.stage.stageLifecycle == StageLifecycleState.FAILED
      ) {
        break
      }

      val (nextAfterStep, stepBossDone) = workingState.executeSingleCombatStep(
        stepSeconds = stepSeconds,
        combatEvents = combatEvents,
        rewardEvents = rewardEvents,
        xpEvents = xpEvents,
      )
      workingState = nextAfterStep
      if (stepBossDone != null) {
        bossCompletedEvent = stepBossDone
      }
    }

    return StageCombatTickResult(
      state = workingState,
      stageTick = stageTick,
      stepsExecuted = effectiveSteps,
      combatEvents = combatEvents.toList(),
      rewardEvents = rewardEvents.toList(),
      xpEvents = xpEvents.toList(),
      bossEncounterCompleted = bossCompletedEvent,
    )
  }

  private fun executeSingleCombatStep(
    stepSeconds: Double,
    combatEvents: MutableList<CombatEvent>,
    rewardEvents: MutableList<GameplayRewardEvent>,
    xpEvents: MutableList<XpProgressionEvent>,
  ): Pair<StageCombatState, BossEncounterCompletedEvent?> {
    var working = this
    val floorY = working.stage.terrainSim.squad.initialGroundY
    val charHeight = working.stage.terrainSim.boundaryConfig.characterCollisionHeightUnits
    val progressionX = working.stage.terrainSim.foundation.progression.positionX

    // 1. Spawn enemies approaching lookahead window.
    val (afterSpawn, spawnEvents) = working.spawnEnemiesNear(progressionX)
    working = afterSpawn
    combatEvents.addAll(spawnEvents)

    // 2. Tick survival timers + scattered ring physics.
    working = working.copy(
      survival = working.survival.advanceTimersAndRings(
        stepSeconds = stepSeconds,
        floorY = floorY,
        config = working.survivalConfig,
      ),
    )

    // 3. Tick per-character combat active/cooldown/interrupt timers.
    val tickedCombat = working.combatStates.map { cs ->
      val nextActive = (cs.activeRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
      val nextCooldown = (cs.cooldownRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
      val nextInterrupt = (cs.interruptRecoveryRemainingSeconds - stepSeconds).coerceAtLeast(0.0)
      val nextPhase = when (cs.phase) {
        CharacterAttackPhase.ACTIVE -> if (nextActive > 0.0) CharacterAttackPhase.ACTIVE else {
          if (nextCooldown > 0.0) CharacterAttackPhase.COOLDOWN else CharacterAttackPhase.READY
        }

        CharacterAttackPhase.INTERRUPTED -> if (nextInterrupt > 0.0) CharacterAttackPhase.INTERRUPTED else {
          if (nextCooldown > 0.0) CharacterAttackPhase.COOLDOWN else CharacterAttackPhase.READY
        }

        CharacterAttackPhase.COOLDOWN -> if (nextCooldown > 0.0) CharacterAttackPhase.COOLDOWN else CharacterAttackPhase.READY
        CharacterAttackPhase.READY -> CharacterAttackPhase.READY
      }
      cs.copy(
        phase = nextPhase,
        activeRemainingSeconds = nextActive,
        cooldownRemainingSeconds = nextCooldown,
        interruptRecoveryRemainingSeconds = nextInterrupt,
        hitTargetIdsThisAttack = if (nextPhase == CharacterAttackPhase.ACTIVE) cs.hitTargetIdsThisAttack else emptySet(),
      )
    }
    working = working.copy(combatStates = tickedCombat)

    val aliveTargets = (0 until SQUAD_SIZE)
      .filter { working.survival.members[it].isAlive }
      .map { slot ->
        val pos = working.stage.terrainSim.worldPositionOf(slot)
        CombatSquadTarget(
          slotIndex = slot,
          characterId = working.survival.members[slot].characterId,
          worldX = pos.x,
          worldY = pos.y,
          centerY = pos.y + charHeight * 0.5f,
          currentHp = working.survival.members[slot].currentHp,
        )
      }

    // 4. Advance active enemies via EnemyBehaviorRegistry & move enemy projectiles.
    val updatedEnemies = mutableListOf<EnemyRuntimeState>()
    val spawnedProjectiles = mutableListOf<EnemyProjectileState>()
    val meleeIntents = mutableListOf<EnemyMeleeIntent>()
    var projSeqCursor = working.projectileSeq

    for (enemy in working.activeEnemies) {
      if (enemy.isDefeated) continue
      val arch = working.enemyArchetypes[enemy.archetypeId] ?: continue
      val handler = working.enemyBehaviorRegistry.handlerFor(arch.behaviorId) ?: continue
      val stepRes = handler.stepEnemy(
        enemy = enemy,
        archetype = arch,
        aliveTargets = aliveTargets,
        stepSeconds = stepSeconds,
        projectileSequence = projSeqCursor,
      )
      projSeqCursor = stepRes.nextProjectileSequence
      updatedEnemies.add(stepRes.updatedEnemy)
      stepRes.spawnedProjectile?.let { spawnedProjectiles.add(it) }
      stepRes.meleeIntent?.let { meleeIntents.add(it) }
    }
    val advancedEnemyProjectiles = (working.activeEnemyProjectiles.mapNotNull { it.advance(stepSeconds) }) +
      spawnedProjectiles

    working = working.copy(
      activeEnemies = updatedEnemies,
      activeEnemyProjectiles = advancedEnemyProjectiles,
      projectileSeq = projSeqCursor,
    )

    // 5. Advance active boss encounter AI via BossBehaviorRegistry (clamped inside arena).
    val currentBoss = working.activeBoss
    if (currentBoss != null && !currentBoss.isDefeated) {
      val bossDef = working.bossDefinitions[currentBoss.bossId]
        ?: BossBehaviorRegistry.genericBossDefinition(currentBoss.bossId)
      val bossHandler = working.bossBehaviorRegistry.handlerFor(bossDef.behaviorId)
      if (bossHandler != null) {
        val bossStep = bossHandler.stepBoss(
          boss = currentBoss,
          definition = bossDef,
          aliveTargets = aliveTargets,
          stepSeconds = stepSeconds,
        )
        working = working.copy(activeBoss = bossStep.updatedBoss)
        bossStep.phaseChangedEvent?.let { combatEvents.add(it) }
      }
    }

    // 6. Resolve active character attacks against enemies and boss (strictly duplicate-hit prevented).
    val attackCombatStates = working.combatStates.toMutableList()
    var attackEnemies = working.activeEnemies.toMutableList()
    var attackBoss = working.activeBoss
    val aliveCharIds = aliveTargets.map { it.characterId }

    for (slotIndex in 0 until SQUAD_SIZE) {
      val cs = attackCombatStates[slotIndex]
      if (!cs.isAttackActive) continue
      if (!working.survival.members[slotIndex].isAlive) continue
      val profile = working.combatRegistry.profileFor(cs.characterId) ?: continue
      val member = working.stage.terrainSim.memberAt(slotIndex)
      val memberPos = working.stage.terrainSim.worldPositionOf(slotIndex)
      val memberCenterY = memberPos.y + charHeight * 0.5f
      val rawDamage = profile.baseAttackDamage +
        if (!member.verticalPhysics.isGrounded || member.abilityState.isActive) profile.aerialAttackBonusDamage else 0

      // Build candidate targets in attack range not yet hit by this attack sequence.
      val candidates = mutableListOf<AttackCandidate>()
      if (attackBoss != null && !attackBoss.isDefeated && attackBoss.encounterId !in cs.hitTargetIdsThisAttack) {
        val bossDef = working.bossDefinitions[attackBoss.bossId]
          ?: BossBehaviorRegistry.genericBossDefinition(attackBoss.bossId)
        val dx = abs(attackBoss.x - memberPos.x)
        val dy = abs(attackBoss.y - memberCenterY)
        if (dx <= profile.attackRangeX + bossDef.halfWidth && dy <= profile.attackRangeY + bossDef.halfHeight) {
          candidates.add(
            AttackCandidate(
              targetId = attackBoss.encounterId,
              isBoss = true,
              distSq = dx * dx + dy * dy,
              currentHp = attackBoss.currentHp,
            ),
          )
        }
      }
      for (enemy in attackEnemies) {
        if (enemy.isDefeated || enemy.enemyId in cs.hitTargetIdsThisAttack) continue
        if (enemy.domain == EnemyDomain.AIRBORNE && !profile.canHitAirborneTargets) continue
        val arch = working.enemyArchetypes[enemy.archetypeId] ?: continue
        val dx = abs(enemy.x - memberPos.x)
        val dy = abs(enemy.y - memberCenterY)
        if (dx <= profile.attackRangeX + arch.halfWidth && dy <= profile.attackRangeY + arch.halfHeight) {
          candidates.add(
            AttackCandidate(
              targetId = enemy.enemyId,
              isBoss = false,
              distSq = dx * dx + dy * dy,
              currentHp = enemy.currentHp,
            ),
          )
        }
      }

      val comparator = when (working.targetSelectionPolicy) {
        TargetSelectionPolicy.NEAREST_DISTANCE -> compareBy<AttackCandidate>({ it.distSq }, { it.targetId })
        TargetSelectionPolicy.LOWEST_HP -> compareBy<AttackCandidate>({ it.currentHp }, { it.distSq }, { it.targetId })
        TargetSelectionPolicy.BOSS_PRIORITY -> compareBy<AttackCandidate>({ !it.isBoss }, { it.distSq }, { it.targetId })
      }
      val selected = candidates.sortedWith(comparator).take(profile.maxTargetsPerAttack)
      val hitIds = cs.hitTargetIdsThisAttack.toMutableSet()
      var dmgTotal = cs.totalDamageDealt
      var killsTotal = cs.enemiesDefeated

      for (cand in selected) {
        hitIds.add(cand.targetId)
        if (cand.isBoss && attackBoss != null && !attackBoss.isDefeated) {
          val bossDef = working.bossDefinitions[attackBoss.bossId]
            ?: BossBehaviorRegistry.genericBossDefinition(attackBoss.bossId)
          val outcome = attackBoss.applyDamage(
            rawDamage = rawDamage,
            armorBreakBonus = profile.armorBreakBonus,
            definition = bossDef,
          )
          attackBoss = outcome.updatedBoss
          dmgTotal += outcome.damageApplied
          combatEvents.add(
            CombatEvent.DamageDealtToBoss(
              slotIndex = slotIndex,
              characterId = cs.characterId,
              bossEncounterId = attackBoss.encounterId,
              damageApplied = outcome.damageApplied,
              remainingHp = attackBoss.currentHp,
              wasVulnerableWindow = outcome.wasVulnerableWindow,
              defeated = outcome.newlyDefeated,
            ),
          )
        } else {
          val idx = attackEnemies.indexOfFirst { it.enemyId == cand.targetId }
          if (idx >= 0) {
            val targetEnemy = attackEnemies[idx]
            val outcome = targetEnemy.applyDamage(rawDamage, profile.armorBreakBonus)
            attackEnemies[idx] = outcome.updatedEnemy
            dmgTotal += outcome.damageApplied
            combatEvents.add(
              CombatEvent.DamageDealtToEnemy(
                slotIndex = slotIndex,
                characterId = cs.characterId,
                enemyId = targetEnemy.enemyId,
                damageApplied = outcome.damageApplied,
                remainingHp = outcome.updatedEnemy.currentHp,
                defeated = outcome.newlyDefeated,
              ),
            )
            if (outcome.newlyDefeated) {
              killsTotal += 1
              combatEvents.add(
                CombatEvent.EnemyDefeated(
                  enemyId = targetEnemy.enemyId,
                  archetypeId = targetEnemy.archetypeId,
                  defeatedBySlotIndex = slotIndex,
                ),
              )
              val arch = working.enemyArchetypes[targetEnemy.archetypeId]
              if (arch != null) {
                val rewardEvent = GameplayRewardEvent(
                  rewardKey = "enemy_defeat:${targetEnemy.enemyId}",
                  sourceKind = "enemy_defeat",
                  sourceId = targetEnemy.enemyId,
                  ringsAwarded = arch.defeatRingsReward,
                  experienceAwarded = arch.defeatXpReward,
                  bonusItems = arch.bonusItems,
                )
                val (nextLedger, claimed) = working.rewardLedger.claimOnce(
                  event = rewardEvent,
                  xpRecipients = aliveCharIds,
                )
                if (claimed.first != null) {
                  val permanentWithRewards = working.stage.permanentProgression.recordRewards(
                    arch.bonusItems + mapOf(
                      "rings" to arch.defeatRingsReward,
                      "xp" to arch.defeatXpReward,
                    ).filterValues { it > 0 },
                  )
                  working = working.copy(
                    rewardLedger = nextLedger,
                    survival = working.survival.copy(
                      ringsHeld = working.survival.ringsHeld + arch.defeatRingsReward,
                    ),
                    stage = working.stage.copy(permanentProgression = permanentWithRewards),
                  )
                  rewardEvents.add(claimed.first!!)
                  xpEvents.addAll(claimed.second)
                }
              }
            }
          }
        }
      }

      attackCombatStates[slotIndex] = cs.copy(
        hitTargetIdsThisAttack = hitIds.toSet(),
        totalDamageDealt = dmgTotal,
        enemiesDefeated = killsTotal,
      )
    }

    // Remove defeated enemies cleanly from active simulation immediately.
    val survivingEnemies = attackEnemies.filter { !it.isDefeated }
    working = working.copy(
      combatStates = attackCombatStates.toList(),
      activeEnemies = survivingEnemies,
      activeBoss = attackBoss,
    )

    // 7. Resolve incoming damage from enemy melee intents, enemy contact, enemy projectiles,
    //    boss contact, and boss projectiles.
    for (intent in meleeIntents) {
      working = working.applyIncomingDamage(
        slotIndex = intent.targetSlotIndex,
        sourceId = "${intent.sourceEnemyId}:melee",
        damageAmount = intent.damage,
        useRingProtection = true,
        combatEvents = combatEvents,
      )
    }

    val remainingEnemyProjectiles = mutableListOf<EnemyProjectileState>()
    for (proj in working.activeEnemyProjectiles) {
      var consumed = false
      for (slotIndex in 0 until SQUAD_SIZE) {
        if (!working.survival.members[slotIndex].isAlive) continue
        val pos = working.stage.terrainSim.worldPositionOf(slotIndex)
        if (proj.overlapsCharacter(pos.x, pos.y, charHeight)) {
          working = working.applyIncomingDamage(
            slotIndex = slotIndex,
            sourceId = proj.id,
            damageAmount = proj.damage,
            useRingProtection = true,
            combatEvents = combatEvents,
          )
          consumed = true
          break
        }
      }
      if (!consumed) remainingEnemyProjectiles.add(proj)
    }
    working = working.copy(activeEnemyProjectiles = remainingEnemyProjectiles)

    for (enemy in working.activeEnemies) {
      val arch = working.enemyArchetypes[enemy.archetypeId] ?: continue
      if (arch.contactDamage <= 0) continue
      for (slotIndex in 0 until SQUAD_SIZE) {
        if (!working.survival.members[slotIndex].isAlive) continue
        val pos = working.stage.terrainSim.worldPositionOf(slotIndex)
        if (enemy.overlapsCharacter(pos.x, pos.y, charHeight, arch)) {
          working = working.applyIncomingDamage(
            slotIndex = slotIndex,
            sourceId = "${enemy.enemyId}:contact",
            damageAmount = arch.contactDamage,
            useRingProtection = true,
            combatEvents = combatEvents,
          )
        }
      }
    }

    val bossAfterAttacks = working.activeBoss
    if (bossAfterAttacks != null && !bossAfterAttacks.isDefeated) {
      val bossDef = working.bossDefinitions[bossAfterAttacks.bossId]
        ?: BossBehaviorRegistry.genericBossDefinition(bossAfterAttacks.bossId)
      val remainingBossProjectiles = mutableListOf<BossProjectileState>()
      for (bproj in bossAfterAttacks.activeProjectiles) {
        var consumed = false
        for (slotIndex in 0 until SQUAD_SIZE) {
          if (!working.survival.members[slotIndex].isAlive) continue
          val pos = working.stage.terrainSim.worldPositionOf(slotIndex)
          if (bproj.overlapsCharacter(pos.x, pos.y, charHeight)) {
            working = working.applyIncomingDamage(
              slotIndex = slotIndex,
              sourceId = bproj.id,
              damageAmount = bproj.damage,
              useRingProtection = true,
              combatEvents = combatEvents,
            )
            consumed = true
            break
          }
        }
        if (!consumed) remainingBossProjectiles.add(bproj)
      }
      working = working.copy(
        activeBoss = bossAfterAttacks.copy(activeProjectiles = remainingBossProjectiles),
      )

      // Boss body contact damage (disabled during VULNERABLE window for classic readable play).
      if (bossAfterAttacks.phase != BossCombatPhase.VULNERABLE &&
        bossAfterAttacks.phase != BossCombatPhase.DEFEATED
      ) {
        val contactDmg = bossDef.patterns.getOrNull(bossAfterAttacks.activePatternIndex)?.damage ?: 20
        if (contactDmg > 0) {
          for (slotIndex in 0 until SQUAD_SIZE) {
            if (!working.survival.members[slotIndex].isAlive) continue
            val pos = working.stage.terrainSim.worldPositionOf(slotIndex)
            if (bossAfterAttacks.overlapsCharacter(pos.x, pos.y, charHeight, bossDef)) {
              working = working.applyIncomingDamage(
                slotIndex = slotIndex,
                sourceId = "${bossAfterAttacks.encounterId}:contact",
                damageAmount = contactDmg,
                useRingProtection = true,
                combatEvents = combatEvents,
              )
            }
          }
        }
      }
    }

    // 8. Re-collect recoverable scattered rings once pickup delay expires.
    if (working.survival.scatteredRings.isNotEmpty()) {
      val remainingRings = mutableListOf<ScatteredRing>()
      var ringsHeld = working.survival.ringsHeld
      for (ring in working.survival.scatteredRings) {
        if (!ring.canBePickedUp) {
          remainingRings.add(ring)
          continue
        }
        val pickerSlot = (0 until SQUAD_SIZE).firstOrNull { slot ->
          if (!working.survival.members[slot].isAlive) return@firstOrNull false
          val pos = working.stage.terrainSim.worldPositionOf(slot)
          ring.overlapsCharacter(pos.x, pos.y, charHeight)
        }
        if (pickerSlot != null) {
          ringsHeld += ring.value
          combatEvents.add(
            CombatEvent.RingCollected(
              slotIndex = pickerSlot,
              characterId = working.survival.members[pickerSlot].characterId,
              ringId = ring.id,
              countAdded = ring.value,
              totalRingsHeld = ringsHeld,
              wasScatteredRecovery = true,
            ),
          )
        } else {
          remainingRings.add(ring)
        }
      }
      working = working.copy(
        survival = working.survival.copy(
          ringsHeld = ringsHeld,
          scatteredRings = remainingRings,
        ),
      )
    }

    // 9. Boss defeat -> strictly-once rewards + Phase 3E encounter completion back to RUNNING.
    var completedBossEvent: BossEncounterCompletedEvent? = null
    val finalBoss = working.activeBoss
    if (finalBoss != null && finalBoss.isDefeated && working.stage.stageLifecycle == StageLifecycleState.BOSS_ENCOUNTER) {
      val bossDef = working.bossDefinitions[finalBoss.bossId]
        ?: BossBehaviorRegistry.genericBossDefinition(finalBoss.bossId)
      val rewardEvent = GameplayRewardEvent(
        rewardKey = "boss_defeat:${finalBoss.encounterId}",
        sourceKind = "boss_defeat",
        sourceId = finalBoss.encounterId,
        ringsAwarded = bossDef.defeatRingsReward,
        experienceAwarded = bossDef.defeatXpReward,
        bonusItems = bossDef.bonusItems,
      )
      val (nextLedger, claimed) = working.rewardLedger.claimOnce(
        event = rewardEvent,
        xpRecipients = aliveCharIds,
      )
      val bonusMap = bossDef.bonusItems + mapOf(
        "rings" to bossDef.defeatRingsReward,
        "xp" to bossDef.defeatXpReward,
      ).filterValues { it > 0 }
      val (stageCmd, bossDone) = working.stage.completeActiveBossEncounter(bonusRewards = bonusMap)
      if (claimed.first != null) {
        rewardEvents.add(claimed.first!!)
        xpEvents.addAll(claimed.second)
      }
      completedBossEvent = bossDone
      working = working.copy(
        stage = stageCmd.state,
        rewardLedger = nextLedger,
        survival = working.survival.copy(
          ringsHeld = working.survival.ringsHeld + if (claimed.first != null) bossDef.defeatRingsReward else 0,
        ),
        activeBoss = null,
      )
    }

    // 10. Squad failure -> transition stage lifecycle cleanly to FAILED.
    if (working.survival.isSquadFailed && working.stage.stageLifecycle != StageLifecycleState.FAILED) {
      val reason = working.survival.failureReason ?: "Squad defeated."
      val failCmd = working.stage.fail(reason)
      working = working.copy(stage = failCmd.state)
      combatEvents.add(CombatEvent.SquadFailure(reason = reason))
    }

    return working to completedBossEvent
  }

  private fun applyIncomingDamage(
    slotIndex: Int,
    sourceId: String,
    damageAmount: Int,
    useRingProtection: Boolean,
    combatEvents: MutableList<CombatEvent>,
  ): StageCombatState {
    val pos = stage.terrainSim.worldPositionOf(slotIndex)
    val (nextSurvival, hitResult) = survival.applyHitToSlot(
      slotIndex = slotIndex,
      sourceId = sourceId,
      damageAmount = damageAmount,
      worldX = pos.x,
      worldY = pos.y,
      config = survivalConfig,
      useRingProtection = useRingProtection,
    )
    if (hitResult.wasBlockedByInvulnerability || (hitResult.hpLost == 0 && hitResult.ringsLost == 0)) {
      return this
    }

    combatEvents.add(
      CombatEvent.CharacterDamaged(
        slotIndex = slotIndex,
        characterId = hitResult.updatedSurvival.characterId,
        sourceId = sourceId,
        hpLost = hitResult.hpLost,
        ringsLost = hitResult.ringsLost,
        remainingHp = hitResult.updatedSurvival.currentHp,
        defeated = hitResult.newlyDefeated,
      ),
    )
    if (hitResult.ringsLost > 0) {
      combatEvents.add(
        CombatEvent.RingsScattered(
          slotIndex = slotIndex,
          characterId = hitResult.updatedSurvival.characterId,
          scatteredCount = hitResult.ringsLost,
        ),
      )
    }
    if (hitResult.newlyDefeated) {
      combatEvents.add(
        CombatEvent.CharacterDefeated(
          slotIndex = slotIndex,
          characterId = hitResult.updatedSurvival.characterId,
          sourceId = sourceId,
        ),
      )
    }

    // Taking damage interrupts any active attack cleanly.
    val nextCombatStates = combatStates.toMutableList()
    val cs = nextCombatStates[slotIndex]
    if (cs.phase == CharacterAttackPhase.ACTIVE) {
      nextCombatStates[slotIndex] = cs.copy(
        phase = CharacterAttackPhase.INTERRUPTED,
        activeRemainingSeconds = 0.0,
        interruptRecoveryRemainingSeconds = ATTACK_INTERRUPT_RECOVERY_SECONDS,
        hitTargetIdsThisAttack = emptySet(),
      )
      combatEvents.add(
        CombatEvent.AttackInterrupted(
          slotIndex = slotIndex,
          characterId = cs.characterId,
          reason = "Damaged by $sourceId.",
        ),
      )
    }

    return copy(
      survival = nextSurvival,
      combatStates = nextCombatStates.toList(),
    )
  }

  /**
   * Deterministically restores the squad at the active checkpoint (or stage start),
   * reviving defeated members, clearing transient projectiles/attacks/scattered rings,
   * and preserving permanent rewards & [rewardLedger].
   */
  fun recoverAtCheckpoint(): StageCombatState {
    val snapshot = stage.terrainSim.interactionState.activeCheckpoint
    val startX = stage.terrainSim.foundation.progression.config.startX
    val restoreX = (snapshot?.respawnProgressionX ?: startX).coerceAtLeast(startX)
    val restoreY = snapshot?.respawnY ?: stage.terrainSim.squad.initialGroundY

    val restoredProgression = stage.terrainSim.foundation.progression.copy(positionX = restoreX)
    val restoredCamera = stage.terrainSim.foundation.camera.movedTo(
      WorldPoint(
        x = restoreX + stage.terrainSim.foundation.cameraLeadOffsetX,
        y = stage.terrainSim.foundation.camera.position.y,
      ),
    )
    val restoredMembers = stage.terrainSim.squad.members.mapIndexed { idx, m ->
      val targetOffset = stage.terrainSim.squad.formationConfig.targetOffsetForSlot(idx)
      val mx = restoreX + targetOffset
      val support = stage.terrainSim.terrainWorld.findSupportingSurfaceAt(mx, restoreY)
        ?: stage.terrainSim.terrainWorld.surfacesAtX(mx).firstOrNull()
      m.copy(
        targetFormationOffsetX = targetOffset,
        currentFormationOffsetX = targetOffset,
        verticalPhysics = m.verticalPhysics.copy(
          positionY = support?.surfaceY ?: restoreY,
          velocityY = 0f,
          movementState = if (support != null) CharacterMovementState.GROUNDED else CharacterMovementState.JUMP_DESCENDING,
          aerialExtension = null,
        ),
        abilityState = stage.terrainSim.squad.abilityRegistry.initialStateFor(m.characterId),
        rejoinStatus = FormationRejoinStatus.IN_FORMATION,
      )
    }
    val nextLifecycle = if (stage.stageLifecycle == StageLifecycleState.FAILED) {
      StageLifecycleState.RUNNING
    } else {
      stage.stageLifecycle
    }
    val restoredTerrain = stage.terrainSim.copy(
      squad = stage.terrainSim.squad.copy(
        foundation = stage.terrainSim.foundation.copy(
          progression = restoredProgression,
          camera = restoredCamera,
          lifecycle = SimulationLifecycleState.RUNNING,
        ),
        members = restoredMembers,
      ),
      interactionState = stage.terrainSim.interactionState.resetTransientForCheckpointRecovery(),
      supportingSurfaceIds = restoredMembers.mapIndexed { idx, m ->
        stage.terrainSim.terrainWorld.findSupportingSurfaceAt(
          restoreX + m.currentFormationOffsetX,
          m.verticalPhysics.positionY,
        )?.id
      },
    )
    return copy(
      stage = stage.copy(
        stageLifecycle = nextLifecycle,
        terrainSim = restoredTerrain,
        failureReason = null,
      ),
      survival = survival.restoreForCheckpointRecovery(survivalConfig),
      combatStates = initialCombatStates(stage.terrainSim.squad.members.map { it.characterId }),
      activeEnemyProjectiles = emptyList(),
      activeBoss = activeBoss?.let { boss ->
        val def = bossDefinitions[boss.bossId] ?: BossBehaviorRegistry.genericBossDefinition(boss.bossId)
        BossRuntimeState.spawnForEncounter(
          encounter = stage.activeBossEncounter ?: BossEncounterState(
            encounterId = boss.encounterId,
            bossId = boss.bossId,
            arenaStartX = boss.arenaStartX,
            arenaEndX = boss.arenaEndX,
            cameraPreset = null,
            isActFinale = false,
            enteredAtSimulatedSeconds = 0.0,
            formationRestored = true,
          ),
          definition = def,
          defaultFloorY = stage.terrainSim.squad.initialGroundY,
        )
      },
    )
  }

  /**
   * Full stage restart resetting transient enemies/boss/HP/rings while preserving permanent
   * rewards and [rewardLedger] uniqueness keys.
   */
  fun restart(): StageCombatState {
    val restarted = stage.restart().state
    val charIds = restarted.terrainSim.squad.members.map { it.characterId }
    return copy(
      stage = restarted,
      survival = SquadSurvivalState.initialFor(charIds, survivalConfig, initialRings = 0),
      combatStates = initialCombatStates(charIds),
      spawnedEnemyIds = emptySet(),
      activeEnemies = emptyList(),
      activeEnemyProjectiles = emptyList(),
      activeBoss = null,
      projectileSeq = 0L,
    )
  }

  /**
   * Bridges cleanly to Phase 3E [StageSimulationState.transitionToNextAct] while preserving
   * permanent progression AND [rewardLedger] across act boundaries.
   */
  suspend fun transitionToNextAct(
    request: ActTransitionRequest,
    levelLoader: StageLevelLoader,
    viewport: ViewportDimensions,
  ): Pair<ActTransitionResult, StageCombatState?> = when (
    val outcome = stage.transitionToNextAct(request, levelLoader, viewport)
  ) {
    is ActTransitionResult.Success -> {
      val nextCombat = forStage(
        stage = outcome.nextStageState,
        combatRegistry = combatRegistry,
        survivalConfig = survivalConfig,
        enemyArchetypes = enemyArchetypes,
        enemyBehaviorRegistry = enemyBehaviorRegistry,
        bossDefinitions = bossDefinitions,
        bossBehaviorRegistry = bossBehaviorRegistry,
        rewardLedger = rewardLedger,
        targetSelectionPolicy = targetSelectionPolicy,
      )
      outcome to nextCombat
    }

    is ActTransitionResult.Failure -> outcome to null
  }

  private data class AttackCandidate(
    val targetId: String,
    val isBoss: Boolean,
    val distSq: Float,
    val currentHp: Int,
  )

  companion object {
    const val DEFAULT_ENEMY_SPAWN_LOOKAHEAD_UNITS: Float = 900f
    const val ATTACK_INTERRUPT_RECOVERY_SECONDS: Double = 0.20

    fun initialCombatStates(
      characterIds: List<String> = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
    ): List<CharacterCombatState> = characterIds.mapIndexed { idx, id ->
      CharacterCombatState(slotIndex = idx, characterId = id)
    }

    fun forStage(
      stage: StageSimulationState,
      combatRegistry: CharacterCombatRegistry = CharacterCombatRegistry.default(),
      survivalConfig: SurvivalConfig = SurvivalConfig(),
      enemyArchetypes: Map<String, EnemyArchetypeDefinition> = EnemyBehaviorRegistry.defaultArchetypes(),
      enemyBehaviorRegistry: EnemyBehaviorRegistry = EnemyBehaviorRegistry.default(),
      pendingSpawns: List<EnemySpawnDefinition> = emptyList(),
      bossDefinitions: Map<String, BossDefinition> = emptyMap(),
      bossBehaviorRegistry: BossBehaviorRegistry = BossBehaviorRegistry.default(),
      rewardLedger: GameplayRewardLedger = GameplayRewardLedger(),
      targetSelectionPolicy: TargetSelectionPolicy = TargetSelectionPolicy.NEAREST_DISTANCE,
      initialRings: Int = 0,
    ): StageCombatState {
      val charIds = stage.terrainSim.squad.members.map { it.characterId }
      return StageCombatState(
        stage = stage,
        survival = SquadSurvivalState.initialFor(charIds, survivalConfig, initialRings),
        combatStates = initialCombatStates(charIds),
        combatRegistry = combatRegistry,
        survivalConfig = survivalConfig,
        enemyArchetypes = enemyArchetypes,
        enemyBehaviorRegistry = enemyBehaviorRegistry,
        pendingSpawns = pendingSpawns,
        bossDefinitions = bossDefinitions,
        bossBehaviorRegistry = bossBehaviorRegistry,
        rewardLedger = rewardLedger,
        targetSelectionPolicy = targetSelectionPolicy,
      )
    }

    /**
     * Convenience factory extracting enemy spawns declaratively from Phase 2 [LevelDefinition]
     * (`HAZARD` entries of type `PATROL_BADNIK` / `TURRET_BADNIK`) without modifying Phase 2 models.
     */
    fun forLevelDefinition(
      level: LevelDefinition,
      viewport: ViewportDimensions,
      permanentProgression: PermanentProgressionState = PermanentProgressionState(),
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      combatRegistry: CharacterCombatRegistry = CharacterCombatRegistry.default(),
      survivalConfig: SurvivalConfig = SurvivalConfig(),
      enemyArchetypes: Map<String, EnemyArchetypeDefinition> = EnemyBehaviorRegistry.defaultArchetypes(),
      enemyBehaviorRegistry: EnemyBehaviorRegistry = EnemyBehaviorRegistry.default(),
      bossDefinitions: Map<String, BossDefinition> = emptyMap(),
      bossBehaviorRegistry: BossBehaviorRegistry = BossBehaviorRegistry.default(),
      rewardLedger: GameplayRewardLedger = GameplayRewardLedger(),
      initialRings: Int = 0,
    ): StageCombatState {
      val stage = StageSimulationState.forLevelDefinition(
        level = level,
        viewport = viewport,
        permanentProgression = permanentProgression,
        clockConfig = clockConfig,
      )
      val spawns = level.objects.mapNotNull { obj ->
        if (obj.category != LevelObjectCategory.HAZARD) return@mapNotNull null
        val archId = when (obj.type) {
          LevelObjectTypes.PATROL_BADNIK -> "badnik_ground_patrol"
          LevelObjectTypes.TURRET_BADNIK -> "badnik_ranged_turret"
          else -> null
        } ?: return@mapNotNull null
        if (archId !in enemyArchetypes) return@mapNotNull null
        EnemySpawnDefinition(
          enemyId = obj.id,
          archetypeId = archId,
          spawnX = obj.x,
          spawnY = obj.y,
          patrolHalfDistanceOverride = obj.properties.hazard?.patrolDistanceUnits?.times(0.5f),
        )
      }
      return forStage(
        stage = stage,
        combatRegistry = combatRegistry,
        survivalConfig = survivalConfig,
        enemyArchetypes = enemyArchetypes,
        enemyBehaviorRegistry = enemyBehaviorRegistry,
        pendingSpawns = spawns,
        bossDefinitions = bossDefinitions,
        bossBehaviorRegistry = bossBehaviorRegistry,
        rewardLedger = rewardLedger,
        initialRings = initialRings,
      )
    }
  }
}
