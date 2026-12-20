package com.example.domain.simulation

import com.example.domain.level.LevelDefinition

/**
 * Explicit result returned when initializing a [PlayableStageRuntime] from a level definition
 * or loading one via [StageLevelLoader].
 */
sealed interface PlayableRuntimeInitResult {
  data class Ready(
    val runtime: PlayableStageRuntime,
    val warnings: List<String>,
  ) : PlayableRuntimeInitResult

  data class Failed(
    val requestedLevelId: String,
    val reason: String,
  ) : PlayableRuntimeInitResult
}

/**
 * Explicit result returned by [PlayableStageRuntime.transitionToNextAct].
 */
sealed interface PlayableActTransitionResult {
  val preservedProgression: PermanentProgressionState

  data class Success(
    val nextRuntime: PlayableStageRuntime,
    val loadedLevelId: String,
    val warnings: List<String>,
    override val preservedProgression: PermanentProgressionState,
  ) : PlayableActTransitionResult

  data class Failure(
    val requestedLevelId: String,
    val reason: String,
    val fallbackRuntime: PlayableStageRuntime,
    override val preservedProgression: PermanentProgressionState,
  ) : PlayableActTransitionResult
}

/**
 * Aggregated result of a single authoritative [PlayableStageRuntime.advance] call.
 */
data class RuntimeStepResult(
  val runtime: PlayableStageRuntime,
  val events: List<SequencedGameplayEvent>,
  val droppedEventCount: Int,
  val stepsExecuted: Int,
  val actCompletionResult: ActCompletionResult?,
  val bossEncounterCompleted: BossEncounterCompletedEvent?,
  val ignoredBecauseInactive: Boolean,
)

/**
 * Unified, pure-Kotlin playable stage runtime for Mobius Heroes (Phase 3G).
 *
 * Single authoritative simulation state and single fixed-timestep clock:
 * `combat.stage.terrainSim.foundation.clock`.
 *
 * Coordinates without duplicating state authorities:
 * - Phase 2 level contract loading & validation via [StageLevelLoader] / [LevelRuntimeState]
 * - Phase 3A fixed-timestep clock, world coordinates, camera & forward-only auto-scroll
 * - Phase 3B-1/3B-2 gesture recognition, jump physics, aerial abilities & 3-character squad
 * - Phase 3C/3D terrain, slopes, platforms, walls, springs, dash rings, boosters, hazards,
 *   collectibles, checkpoints & pit recovery
 * - Phase 3E stage lifecycle, breakable walls, zip rails, falling rocks, boss triggers & act completion
 * - Phase 3F combat, enemy AI/projectiles, boss combat, character survival/rings & reward ledger
 * - Phase 3G unified ordered/deduplicated/bounded gameplay event stream & stability safeguards.
 */
data class PlayableStageRuntime(
  val combat: StageCombatState,
  val levelRuntime: LevelRuntimeState,
  val eventQueueConfig: GameplayEventQueueConfig = GameplayEventQueueConfig(),
  val eventSequenceCounter: Long = 0L,
  val recentEvents: List<SequencedGameplayEvent> = emptyList(),
  val oneShotDedupKeys: Set<String> = emptySet(),
  val totalDroppedEvents: Int = 0,
) {
  val lifecycleState: StageLifecycleState get() = combat.stage.stageLifecycle
  val progressionX: Float get() = combat.stage.terrainSim.foundation.progression.positionX
  val simulatedSeconds: Double get() = combat.stage.terrainSim.foundation.clock.totalSimulatedSeconds
  val permanentProgression: PermanentProgressionState get() = combat.stage.permanentProgression
  val rewardLedger: GameplayRewardLedger get() = combat.rewardLedger
  val ringsHeld: Int get() = combat.survival.ringsHeld
  val aliveSquadCount: Int get() = combat.survival.aliveCount
  val isRunningOrBoss: Boolean
    get() = lifecycleState == StageLifecycleState.RUNNING || lifecycleState == StageLifecycleState.BOSS_ENCOUNTER

  // ---------------------------------------------------------------------------
  // Lifecycle Commands
  // ---------------------------------------------------------------------------

  fun start(): RuntimeStepResult {
    val (nextCombat, cmd) = combat.start()
    return emitLifecycleResult(nextCombat, cmd)
  }

  fun pause(): RuntimeStepResult {
    val (nextCombat, cmd) = combat.pause()
    return emitLifecycleResult(nextCombat, cmd)
  }

  fun resume(): RuntimeStepResult {
    val (nextCombat, cmd) = combat.resume()
    return emitLifecycleResult(nextCombat, cmd)
  }

  fun fail(reason: String): RuntimeStepResult {
    val cmd = combat.stage.fail(reason)
    val nextCombat = combat.copy(stage = cmd.state)
    return emitLifecycleResult(nextCombat, cmd, failureReason = reason)
  }

  fun restart(): RuntimeStepResult {
    val prevLifecycle = lifecycleState
    val restartedCombat = combat.restart()
    val restartedLevelRuntime = levelRuntime.resetForRestart()
    val emitter = newEmitter()
    emitter.emit(
      GameplayEvent.StageLifecycleChanged(
        previousState = prevLifecycle,
        newState = restartedCombat.stage.stageLifecycle,
        event = StageLifecycleEvent.RESTART,
      ),
      dedupKey = "lifecycle:restart:${eventSequenceCounter + 1L}",
    )
    return finalizeStep(
      nextCombat = restartedCombat,
      nextLevelRuntime = restartedLevelRuntime,
      emitter = emitter,
      stepsExecuted = 0,
      actCompletionResult = null,
      bossEncounterCompleted = null,
      ignoredBecauseInactive = false,
      clearRecentEvents = true,
    )
  }

  fun recoverAtCheckpoint(): RuntimeStepResult {
    val recoveredCombat = combat.recoverAtCheckpoint()
    val restoredX = recoveredCombat.stage.terrainSim.foundation.progression.positionX
    val cpId = recoveredCombat.stage.terrainSim.interactionState.activeCheckpoint?.checkpointId
    val emitter = newEmitter()
    emitter.emit(
      GameplayEvent.CheckpointRecovered(
        checkpointId = cpId,
        restoredProgressionX = restoredX,
      ),
      dedupKey = "checkpoint_recovered:${cpId ?: "start"}:${eventSequenceCounter + 1L}",
    )
    return finalizeStep(
      nextCombat = recoveredCombat,
      nextLevelRuntime = levelRuntime,
      emitter = emitter,
      stepsExecuted = 0,
      actCompletionResult = null,
      bossEncounterCompleted = null,
      ignoredBecauseInactive = false,
    )
  }

  // ---------------------------------------------------------------------------
  // Player Input & Character Actions
  // ---------------------------------------------------------------------------

  fun onTouchEvent(event: TouchEvent): PlayableStageRuntime {
    val (nextStage, _) = combat.stage.onTouchEvent(event)
    return copy(combat = combat.copy(stage = nextStage))
  }

  fun requestAttack(slotIndex: Int): Pair<PlayableStageRuntime, AttackRequestResult> {
    val (nextCombat, pair) = combat.requestCharacterAttack(slotIndex)
    val (result, combatEvent) = pair
    if (combatEvent == null) {
      return copy(combat = nextCombat) to result
    }
    val emitter = newEmitter()
    mapCombatEvent(combatEvent, emitter)
    val stepRes = finalizeStep(
      nextCombat = nextCombat,
      nextLevelRuntime = levelRuntime,
      emitter = emitter,
      stepsExecuted = 0,
      actCompletionResult = null,
      bossEncounterCompleted = null,
      ignoredBecauseInactive = false,
    )
    return stepRes.runtime to result
  }

  fun healCharacter(slotIndex: Int, amount: Int): PlayableStageRuntime {
    val (nextCombat, event) = combat.healCharacter(slotIndex, amount)
    if (event == null) return this
    val emitter = newEmitter()
    mapCombatEvent(event, emitter)
    return finalizeStep(nextCombat, levelRuntime, emitter, 0, null, null, false).runtime
  }

  fun reviveCharacter(
    slotIndex: Int,
    hpFraction: Float = combat.survivalConfig.revivalHpFraction,
  ): PlayableStageRuntime {
    val (nextCombat, event) = combat.reviveCharacter(slotIndex, hpFraction)
    if (event == null) return this
    val emitter = newEmitter()
    mapCombatEvent(event, emitter)
    return finalizeStep(nextCombat, levelRuntime, emitter, 0, null, null, false).runtime
  }

  // ---------------------------------------------------------------------------
  // Authoritative Fixed-Timestep Advance
  // ---------------------------------------------------------------------------

  /**
   * Advances the entire game simulation by [elapsedSeconds] through the single authoritative
   * fixed-timestep clock, enforcing entity caps, spawn activation/deactivation, cleanup,
   * and emitting a unified deterministically ordered, deduplicated event stream.
   */
  fun advance(elapsedSeconds: Double): RuntimeStepResult {
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }

    if (!isRunningOrBoss) {
      return RuntimeStepResult(
        runtime = this,
        events = emptyList(),
        droppedEventCount = 0,
        stepsExecuted = 0,
        actCompletionResult = null,
        bossEncounterCompleted = null,
        ignoredBecauseInactive = true,
      )
    }

    // Bound pending spawns handed to combat if active enemy cap is reached.
    val preBoundedCombat = applyActiveEnemyCapForSpawning(combat)

    // Single authoritative simulation advance (Phase 3A..3F).
    val tick = preBoundedCombat.advance(elapsedSeconds)
    val postCombatWithRestoredPending = restoreDeferredSpawns(
      originalFullPending = combat.pendingSpawns,
      tickCombat = tick.state,
    )

    val defeatedIdsThisTick = tick.combatEvents
      .filterIsInstance<CombatEvent.EnemyDefeated>()
      .map { it.enemyId }
      .toSet()

    // Enforce deterministic deactivation & projectile pruning safeguards.
    val (prunedCombat, nextLevelRuntime, deactivatedEvents) = levelRuntime.synchronizeAndPrune(
      combatState = postCombatWithRestoredPending,
      progressionX = postCombatWithRestoredPending.stage.terrainSim.foundation.progression.positionX,
      justDefeatedEnemyIds = defeatedIdsThisTick,
    )

    // Emit unified ordered, deduplicated gameplay events.
    val emitter = newEmitter(
      simulatedSecondsOverride = prunedCombat.stage.terrainSim.foundation.clock.totalSimulatedSeconds,
    )
    collectStageEvents(tick.stageTick, emitter)
    tick.combatEvents.forEach { mapCombatEvent(it, emitter) }
    deactivatedEvents.forEach { deact ->
      emitter.emit(deact, dedupKey = "enemy_deactivated:${deact.enemyId}", isOneShot = true)
    }
    tick.rewardEvents.forEach { reward ->
      emitter.emit(
        GameplayEvent.RewardGranted(reward),
        dedupKey = "reward:${reward.rewardKey}",
        isOneShot = true,
      )
    }
    tick.xpEvents.forEach { xp ->
      emitter.emit(
        GameplayEvent.XpAwarded(xp),
        dedupKey = "xp:${xp.sourceRewardKey}:${xp.characterId}",
        isOneShot = true,
      )
    }
    tick.bossEncounterCompleted?.let { bossDone ->
      emitter.emit(
        GameplayEvent.BossEncounterCompleted(
          encounterId = bossDone.encounterId,
          bossId = bossDone.bossId,
          isActFinale = bossDone.isActFinale,
        ),
        dedupKey = "boss_completed:${bossDone.encounterId}",
        isOneShot = true,
      )
    }
    tick.stageTick?.actCompletionResult?.let { actDone ->
      emitter.emit(
        GameplayEvent.ActCompleted(actDone),
        dedupKey = "act_completed:${actDone.levelId}",
        isOneShot = true,
      )
    }

    return finalizeStep(
      nextCombat = prunedCombat,
      nextLevelRuntime = nextLevelRuntime,
      emitter = emitter,
      stepsExecuted = tick.stepsExecuted,
      actCompletionResult = tick.stageTick?.actCompletionResult,
      bossEncounterCompleted = tick.bossEncounterCompleted,
      ignoredBecauseInactive = tick.ignoredBecauseInactive,
    )
  }

  // ---------------------------------------------------------------------------
  // Next-Act Loading & Transition
  // ---------------------------------------------------------------------------

  /**
   * Loads and validates the next Act via [levelLoader] (e.g., Phase 2's `LevelRepositoryStageLoader`),
   * resetting all temporary runtime state while strictly preserving permanent progression and
   * reward uniqueness ledger.
   */
  suspend fun transitionToNextAct(
    request: ActTransitionRequest,
    levelLoader: StageLevelLoader,
    viewport: ViewportDimensions,
  ): PlayableActTransitionResult {
    return when (val loadOutcome = levelLoader.loadValidatedLevel(request.nextLevelId)) {
      is StageLevelLoadOutcome.Loaded -> {
        val compiled = LevelRuntimeState.compileLevel(
          level = loadOutcome.level,
          viewport = viewport,
          permanentProgression = request.permanentProgression,
          clockConfig = combat.stage.terrainSim.foundation.clock.config,
          combatRegistry = combat.combatRegistry,
          survivalConfig = combat.survivalConfig,
          enemyArchetypes = combat.enemyArchetypes,
          enemyBehaviorRegistry = combat.enemyBehaviorRegistry,
          bossDefinitions = combat.bossDefinitions,
          bossBehaviorRegistry = combat.bossBehaviorRegistry,
          rewardLedger = combat.rewardLedger,
          safeguards = levelRuntime.safeguards,
          targetSelectionPolicy = combat.targetSelectionPolicy,
          initialRings = 0,
          validationWarningCount = loadOutcome.validationWarningCount,
        )
        when (compiled) {
          is LevelCompileResult.Ready -> {
            val nextRuntime = PlayableStageRuntime(
              combat = compiled.combatState,
              levelRuntime = compiled.levelRuntime,
              eventQueueConfig = eventQueueConfig,
              eventSequenceCounter = eventSequenceCounter,
              recentEvents = emptyList(),
              oneShotDedupKeys = oneShotDedupKeys,
            )
            PlayableActTransitionResult.Success(
              nextRuntime = nextRuntime,
              loadedLevelId = loadOutcome.level.id,
              warnings = compiled.levelRuntime.runtimeWarnings,
              preservedProgression = request.permanentProgression,
            )
          }

          is LevelCompileResult.Failed -> {
            val failedStep = fail(compiled.reason)
            PlayableActTransitionResult.Failure(
              requestedLevelId = loadOutcome.level.id,
              reason = compiled.reason,
              fallbackRuntime = failedStep.runtime,
              preservedProgression = request.permanentProgression,
            )
          }
        }
      }

      is StageLevelLoadOutcome.Failed -> {
        val emitter = newEmitter()
        emitter.emit(
          GameplayEvent.StageLoadFailed(
            requestedLevelId = loadOutcome.requestedLevelId,
            reason = loadOutcome.reason,
          ),
          dedupKey = "load_failed:${loadOutcome.requestedLevelId}:${eventSequenceCounter + 1L}",
        )
        val failedStage = combat.stage.markLoadFailed(loadOutcome.reason).state
        val nextRuntime = finalizeStep(
          nextCombat = combat.copy(stage = failedStage),
          nextLevelRuntime = levelRuntime,
          emitter = emitter,
          stepsExecuted = 0,
          actCompletionResult = null,
          bossEncounterCompleted = null,
          ignoredBecauseInactive = false,
        ).runtime
        PlayableActTransitionResult.Failure(
          requestedLevelId = loadOutcome.requestedLevelId,
          reason = loadOutcome.reason,
          fallbackRuntime = nextRuntime,
          preservedProgression = request.permanentProgression,
        )
      }
    }
  }

  // ---------------------------------------------------------------------------
  // Internal Helpers
  // ---------------------------------------------------------------------------

  private fun applyActiveEnemyCapForSpawning(state: StageCombatState): StageCombatState {
    val availableSlots = (levelRuntime.safeguards.maxActiveEnemies - state.activeEnemies.size).coerceAtLeast(0)
    if (availableSlots == 0 && state.pendingSpawns.isNotEmpty()) {
      return state.copy(pendingSpawns = emptyList())
    }
    if (state.pendingSpawns.size <= availableSlots) return state
    return state.copy(pendingSpawns = state.pendingSpawns.take(availableSlots))
  }

  private fun restoreDeferredSpawns(
    originalFullPending: List<EnemySpawnDefinition>,
    tickCombat: StageCombatState,
  ): StageCombatState {
    val remaining = originalFullPending.filterNot { it.enemyId in tickCombat.spawnedEnemyIds }
    return if (remaining.size == tickCombat.pendingSpawns.size) {
      tickCombat
    } else {
      tickCombat.copy(pendingSpawns = remaining)
    }
  }

  private fun emitLifecycleResult(
    nextCombat: StageCombatState,
    cmd: StageCommandResult,
    failureReason: String? = null,
  ): RuntimeStepResult {
    val emitter = newEmitter()
    if (cmd.transition is StageLifecycleTransitionResult.Transitioned) {
      val tr = cmd.transition
      emitter.emit(
        GameplayEvent.StageLifecycleChanged(
          previousState = tr.previousState,
          newState = tr.currentState,
          event = tr.event,
        ),
        dedupKey = "lifecycle:${tr.previousState}->${tr.currentState}:${eventSequenceCounter + 1L}",
      )
      if (failureReason != null && tr.currentState == StageLifecycleState.FAILED) {
        emitter.emit(
          GameplayEvent.SquadFailure(reason = failureReason),
          dedupKey = "failure:${eventSequenceCounter + 2L}",
        )
      }
    }
    return finalizeStep(
      nextCombat = nextCombat,
      nextLevelRuntime = levelRuntime,
      emitter = emitter,
      stepsExecuted = 0,
      actCompletionResult = null,
      bossEncounterCompleted = null,
      ignoredBecauseInactive = !cmd.accepted,
    )
  }

  private fun collectStageEvents(
    stageTick: StageTickResult?,
    emitter: GameplayEventEmitter,
  ) {
    if (stageTick == null) return
    val terrain = stageTick.terrainTick
    if (terrain != null) {
      terrain.memberReports.forEach { report ->
        report.transitions.forEachIndexed { idx, tr ->
          emitter.emit(
            GameplayEvent.CharacterMovementChanged(
              slotIndex = report.slotIndex,
              characterId = report.characterId,
              fromState = tr.from,
              toState = tr.to,
            ),
            dedupKey = "move:${report.slotIndex}:${tr.from}->${tr.to}:$idx:${emitter.currentSequence()}",
          )
        }
        if (report.landed) {
          emitter.emit(
            GameplayEvent.CharacterLanded(
              slotIndex = report.slotIndex,
              characterId = report.characterId,
              surfaceIds = report.landedSurfaceIds,
            ),
            dedupKey = "land:${report.slotIndex}:${emitter.currentSequence()}",
          )
        }
        if (report.steppedOffSurfaceIds.isNotEmpty()) {
          emitter.emit(
            GameplayEvent.CharacterSteppedOffEdge(
              slotIndex = report.slotIndex,
              characterId = report.characterId,
              surfaceIds = report.steppedOffSurfaceIds,
            ),
            dedupKey = "step_off:${report.slotIndex}:${report.steppedOffSurfaceIds.joinToString(",")}:${emitter.currentSequence()}",
          )
        }
        report.abilityTerminations.forEachIndexed { idx, reason ->
          emitter.emit(
            GameplayEvent.AerialAbilityEnded(
              slotIndex = report.slotIndex,
              characterId = report.characterId,
              reason = reason,
            ),
            dedupKey = "ability_end:${report.slotIndex}:$reason:$idx:${emitter.currentSequence()}",
          )
        }
      }
      terrain.abilityOutcomes.forEachIndexed { idx, outcome ->
        val activated = outcome.result as? AerialAbilityActivationResult.Activated
        if (activated != null) {
          emitter.emit(
            GameplayEvent.AerialAbilityActivated(
              slotIndex = outcome.slotIndex,
              characterId = outcome.characterId,
              abilityId = activated.abilityId,
            ),
            dedupKey = "ability_start:${outcome.slotIndex}:${activated.abilityId}:$idx:${emitter.currentSequence()}",
          )
        }
      }
      terrain.launchEvents.forEachIndexed { idx, ev ->
        emitter.emit(
          GameplayEvent.LaunchDeviceActivated(ev.slotIndex, ev.characterId, ev.deviceId, ev.kind),
          dedupKey = "launch:${ev.slotIndex}:${ev.deviceId}:$idx:${emitter.currentSequence()}",
        )
      }
      terrain.boosterEvents.forEachIndexed { idx, ev ->
        emitter.emit(
          GameplayEvent.SpeedBoosterActivated(ev.slotIndex, ev.characterId, ev.boosterId, ev.speedMultiplier),
          dedupKey = "booster:${ev.slotIndex}:${ev.boosterId}:$idx:${emitter.currentSequence()}",
        )
      }
      terrain.hazardEvents.forEachIndexed { idx, ev ->
        emitter.emit(
          GameplayEvent.HazardHit(ev.slotIndex, ev.characterId, ev.hazardId, ev.consequence.damageApplied),
          dedupKey = "hazard:${ev.slotIndex}:${ev.hazardId}:$idx:${emitter.currentSequence()}",
        )
      }
      terrain.collectibleEvents.forEach { ev ->
        emitter.emit(
          GameplayEvent.CollectibleClaimed(ev.slotIndex, ev.characterId, ev.collectibleId, ev.itemKind, ev.value),
          dedupKey = "collectible_claimed:${ev.collectibleId}:${ev.slotIndex}",
          isOneShot = ev.policy == CollectibleCollectionPolicy.SQUAD_SHARED,
        )
      }
      terrain.checkpointEvents.forEach { ev ->
        emitter.emit(
          GameplayEvent.CheckpointActivated(
            checkpointId = ev.snapshot.checkpointId,
            orderIndex = ev.snapshot.orderIndex,
            triggeringSlotIndex = ev.triggeringSlotIndex,
            respawnProgressionX = ev.snapshot.respawnProgressionX,
          ),
          dedupKey = "checkpoint_activated:${ev.snapshot.checkpointId}",
          isOneShot = true,
        )
      }
      terrain.pitFallEvents.forEachIndexed { idx, ev ->
        emitter.emit(
          GameplayEvent.PitFall(ev.slotIndex, ev.characterId),
          dedupKey = "pitfall:${ev.slotIndex}:$idx:${emitter.currentSequence()}",
        )
      }
    }
    stageTick.breakableWallEvents.forEachIndexed { idx, ev ->
      emitter.emit(
        GameplayEvent.BreakableWallInteracted(ev.slotIndex, ev.characterId, ev.wallId, ev.wasBroken),
        dedupKey = "wall_break:${ev.slotIndex}:${ev.wallId}:${ev.wasBroken}:$idx:${emitter.currentSequence()}",
      )
    }
    stageTick.zipRailEvents.forEachIndexed { idx, ev ->
      emitter.emit(
        GameplayEvent.ZipRailInteracted(ev.slotIndex, ev.characterId, ev.railId, ev.eventKind),
        dedupKey = "zip_rail:${ev.slotIndex}:${ev.railId}:${ev.eventKind}:$idx:${emitter.currentSequence()}",
      )
    }
    stageTick.fallingRockEvents.forEach { ev ->
      emitter.emit(
        GameplayEvent.FallingRockPhaseChanged(ev.rockId, ev.phase),
        dedupKey = "rock:${ev.rockId}:${ev.phase}",
        isOneShot = true,
      )
    }
    stageTick.extendedHazardEvents.forEachIndexed { idx, ev ->
      emitter.emit(
        GameplayEvent.HazardHit(ev.slotIndex, ev.characterId, ev.hazardId, ev.consequence.damageApplied),
        dedupKey = "ext_hazard:${ev.slotIndex}:${ev.hazardId}:$idx:${emitter.currentSequence()}",
      )
    }
    stageTick.bossEncounterEntered?.let { ev ->
      emitter.emit(
        GameplayEvent.BossEncounterEntered(
          encounterId = ev.encounterId,
          bossId = ev.bossId,
          arenaStartX = ev.arenaStartX,
          arenaEndX = ev.arenaEndX,
          triggeringSlotIndex = ev.triggeringSlotIndex,
        ),
        dedupKey = "boss_entered:${ev.encounterId}",
        isOneShot = true,
      )
    }
  }

  private fun mapCombatEvent(event: CombatEvent, emitter: GameplayEventEmitter) {
    when (event) {
      is CombatEvent.AttackStarted -> emitter.emit(
        GameplayEvent.AttackStarted(
          event.slotIndex,
          event.characterId,
          event.attackSequence,
          event.whileAirborne,
          event.whileAbilityActive,
        ),
        dedupKey = "attack_started:${event.slotIndex}:${event.attackSequence}",
        isOneShot = true,
      )

      is CombatEvent.AttackInterrupted -> emitter.emit(
        GameplayEvent.AttackInterrupted(event.slotIndex, event.characterId, event.reason),
        dedupKey = "attack_int:${event.slotIndex}:${emitter.currentSequence()}",
      )

      is CombatEvent.DamageDealtToEnemy -> emitter.emit(
        GameplayEvent.DamageDealtToEnemy(
          event.slotIndex,
          event.characterId,
          event.enemyId,
          event.damageApplied,
          event.remainingHp,
          event.defeated,
        ),
        dedupKey = "dmg_enemy:${event.slotIndex}:${event.enemyId}:${event.remainingHp}:${emitter.currentSequence()}",
      )

      is CombatEvent.DamageDealtToBoss -> emitter.emit(
        GameplayEvent.DamageDealtToBoss(
          event.slotIndex,
          event.characterId,
          event.bossEncounterId,
          event.damageApplied,
          event.remainingHp,
          event.wasVulnerableWindow,
          event.defeated,
        ),
        dedupKey = "dmg_boss:${event.slotIndex}:${event.bossEncounterId}:${event.remainingHp}:${emitter.currentSequence()}",
      )

      is CombatEvent.CharacterDamaged -> emitter.emit(
        GameplayEvent.CharacterDamaged(
          event.slotIndex,
          event.characterId,
          event.sourceId,
          event.hpLost,
          event.ringsLost,
          event.remainingHp,
          event.defeated,
        ),
        dedupKey = "char_dmg:${event.slotIndex}:${event.sourceId}:${emitter.currentSequence()}",
      )

      is CombatEvent.CharacterHealed -> emitter.emit(
        GameplayEvent.CharacterHealed(event.slotIndex, event.characterId, event.amountHealed, event.currentHp),
        dedupKey = "char_heal:${event.slotIndex}:${emitter.currentSequence()}",
      )

      is CombatEvent.CharacterDefeated -> emitter.emit(
        GameplayEvent.CharacterDefeated(event.slotIndex, event.characterId, event.sourceId),
        dedupKey = "char_defeat:${event.slotIndex}:${event.sourceId}:${emitter.currentSequence()}",
      )

      is CombatEvent.CharacterRevived -> emitter.emit(
        GameplayEvent.CharacterRevived(event.slotIndex, event.characterId, event.restoredHp),
        dedupKey = "char_revive:${event.slotIndex}:${emitter.currentSequence()}",
      )

      is CombatEvent.RingCollected -> emitter.emit(
        GameplayEvent.RingCollected(
          event.slotIndex,
          event.characterId,
          event.ringId,
          event.countAdded,
          event.totalRingsHeld,
          event.wasScatteredRecovery,
        ),
        dedupKey = if (event.wasScatteredRecovery) {
          "ring_recover:${event.ringId}"
        } else {
          "ring_collect:${event.ringId}"
        },
        isOneShot = true,
      )

      is CombatEvent.RingsScattered -> emitter.emit(
        GameplayEvent.RingsScattered(event.slotIndex, event.characterId, event.scatteredCount),
        dedupKey = "rings_scatter:${event.slotIndex}:${emitter.currentSequence()}",
      )

      is CombatEvent.EnemySpawned -> emitter.emit(
        GameplayEvent.EnemySpawned(event.enemyId, event.archetypeId, event.worldX, event.worldY),
        dedupKey = "enemy_spawned:${event.enemyId}",
        isOneShot = true,
      )

      is CombatEvent.EnemyDefeated -> emitter.emit(
        GameplayEvent.EnemyDefeated(event.enemyId, event.archetypeId, event.defeatedBySlotIndex),
        dedupKey = "enemy_defeated:${event.enemyId}",
        isOneShot = true,
      )

      is CombatEvent.BossPhaseChanged -> emitter.emit(
        GameplayEvent.BossPhaseChanged(event.encounterId, event.bossId, event.newPhase, event.activePatternId),
        dedupKey = "boss_phase:${event.encounterId}:${event.newPhase}:${event.activePatternId}:${emitter.currentSequence()}",
      )

      is CombatEvent.SquadFailure -> emitter.emit(
        GameplayEvent.SquadFailure(event.reason),
        dedupKey = "squad_failure:${event.reason}:${emitter.currentSequence()}",
      )
    }
  }

  private fun newEmitter(simulatedSecondsOverride: Double = simulatedSeconds): GameplayEventEmitter =
    GameplayEventEmitter(
      initialSequence = eventSequenceCounter,
      simulatedSeconds = simulatedSecondsOverride,
      config = eventQueueConfig,
      existingOneShotKeys = oneShotDedupKeys,
    )

  private fun finalizeStep(
    nextCombat: StageCombatState,
    nextLevelRuntime: LevelRuntimeState,
    emitter: GameplayEventEmitter,
    stepsExecuted: Int,
    actCompletionResult: ActCompletionResult?,
    bossEncounterCompleted: BossEncounterCompletedEvent?,
    ignoredBecauseInactive: Boolean,
    clearRecentEvents: Boolean = false,
  ): RuntimeStepResult {
    val newEvents = emitter.events()
    val mergedRecent = if (clearRecentEvents) {
      newEvents.takeLast(eventQueueConfig.maxRetainedEvents)
    } else {
      (recentEvents + newEvents).takeLast(eventQueueConfig.maxRetainedEvents)
    }
    val nextRuntime = copy(
      combat = nextCombat,
      levelRuntime = nextLevelRuntime,
      eventSequenceCounter = emitter.currentSequence(),
      recentEvents = mergedRecent,
      oneShotDedupKeys = emitter.oneShotDedupKeys(),
      totalDroppedEvents = totalDroppedEvents + emitter.droppedCount,
    )
    return RuntimeStepResult(
      runtime = nextRuntime,
      events = newEvents,
      droppedEventCount = emitter.droppedCount,
      stepsExecuted = stepsExecuted,
      actCompletionResult = actCompletionResult,
      bossEncounterCompleted = bossEncounterCompleted,
      ignoredBecauseInactive = ignoredBecauseInactive,
    )
  }

  companion object {
    /**
     * Initializes a playable runtime directly from any validated Phase 2 [LevelDefinition].
     */
    fun initializeFromLevel(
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
      safeguards: LevelRuntimeSafeguards = LevelRuntimeSafeguards(),
      eventQueueConfig: GameplayEventQueueConfig = GameplayEventQueueConfig(),
      targetSelectionPolicy: TargetSelectionPolicy = TargetSelectionPolicy.NEAREST_DISTANCE,
      initialRings: Int = 0,
      validationWarningCount: Int = 0,
    ): PlayableRuntimeInitResult = when (
      val compiled = LevelRuntimeState.compileLevel(
        level = level,
        viewport = viewport,
        permanentProgression = permanentProgression,
        clockConfig = clockConfig,
        combatRegistry = combatRegistry,
        survivalConfig = survivalConfig,
        enemyArchetypes = enemyArchetypes,
        enemyBehaviorRegistry = enemyBehaviorRegistry,
        bossDefinitions = bossDefinitions,
        bossBehaviorRegistry = bossBehaviorRegistry,
        rewardLedger = rewardLedger,
        safeguards = safeguards,
        targetSelectionPolicy = targetSelectionPolicy,
        initialRings = initialRings,
        validationWarningCount = validationWarningCount,
      )
    ) {
      is LevelCompileResult.Ready -> PlayableRuntimeInitResult.Ready(
        runtime = PlayableStageRuntime(
          combat = compiled.combatState,
          levelRuntime = compiled.levelRuntime,
          eventQueueConfig = eventQueueConfig,
        ),
        warnings = compiled.levelRuntime.runtimeWarnings,
      )

      is LevelCompileResult.Failed -> PlayableRuntimeInitResult.Failed(
        requestedLevelId = compiled.levelId,
        reason = compiled.reason,
      )
    }

    /**
     * Loads and validates any level ID through [StageLevelLoader] (bridged to Phase 2 `LevelRepository`).
     */
    suspend fun loadLevel(
      levelId: String,
      levelLoader: StageLevelLoader,
      viewport: ViewportDimensions,
      permanentProgression: PermanentProgressionState = PermanentProgressionState(),
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      bossDefinitions: Map<String, BossDefinition> = emptyMap(),
      safeguards: LevelRuntimeSafeguards = LevelRuntimeSafeguards(),
      eventQueueConfig: GameplayEventQueueConfig = GameplayEventQueueConfig(),
    ): PlayableRuntimeInitResult = when (val loaded = levelLoader.loadValidatedLevel(levelId)) {
      is StageLevelLoadOutcome.Loaded -> initializeFromLevel(
        level = loaded.level,
        viewport = viewport,
        permanentProgression = permanentProgression,
        clockConfig = clockConfig,
        bossDefinitions = bossDefinitions,
        safeguards = safeguards,
        eventQueueConfig = eventQueueConfig,
        validationWarningCount = loaded.validationWarningCount,
      )

      is StageLevelLoadOutcome.Failed -> PlayableRuntimeInitResult.Failed(
        requestedLevelId = loaded.requestedLevelId,
        reason = loaded.reason,
      )
    }
  }
}
