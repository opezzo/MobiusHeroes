package com.example.ui.gameplay

import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.level.LevelDefinition
import com.example.domain.simulation.ActCompletionResult
import com.example.domain.simulation.ActTransitionRequest
import com.example.domain.simulation.AttackRequestResult
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.BossDefinition
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.GameplayEvent
import com.example.domain.simulation.LaunchDeviceKind
import com.example.domain.simulation.PlayableActTransitionResult
import com.example.domain.simulation.PlayableRuntimeInitResult
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.SequencedGameplayEvent
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLevelLoader
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.ViewportDimensions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Presentation-layer controller bridging Compose UI to ONE authoritative [PlayableStageRuntime].
 *
 * Guarantees:
 * - Zero competing simulation clocks: only [advanceByFrameNanos] advances `runtime.advance(...)`
 *   using clamped monotonic frame deltas.
 * - Zero duplicated physics or position state: HUD/camera/entities read directly from `runtime`.
 * - Bounded, deduplicated event-driven VFX bursts and audio hook cues keyed on `sequenceNumber`.
 */
class GameplayRuntimeController(
  private val audioHook: GameplayAudioHook = NoOpGameplayAudioHook,
  private val maxActiveVfxBursts: Int = DEFAULT_MAX_VFX_BURSTS,
  private val packedAtlasCharacterIds: Set<String> = CharacterSpriteRegistry.registeredCharacterIds(),
) {
  private val _uiState = MutableStateFlow(GameplayUiSnapshot())
  val uiState: StateFlow<GameplayUiSnapshot> = _uiState.asStateFlow()

  private var lastProcessedEventSeq: Long = 0L
  private var nextVfxBurstId: Long = 1L
  private var activeVfxBursts: MutableList<GameplayVfxBurst> = mutableListOf()
  private var lastAudioCue: GameplayAudioCue? = null
  private var dispatchedAudioCueCount: Int = 0
  private var lastErrorMessage: String? = null
  private val landingRemainingBySlot: MutableMap<Int, Float> = mutableMapOf()
  private val recentDeviceActivationSeconds: MutableMap<String, Double> = mutableMapOf()
  private val recentEnemyHitSeconds: MutableMap<String, Double> = mutableMapOf()
  private var recentBossHitSeconds: Double? = null
  private val shownCueIds: MutableSet<String> = mutableSetOf()
  private var activeContextualCue: GameplayContextualCue? = null
  private var lastActCompletion: ActCompletionResult? = null
  private var transitionErrorMessage: String? = null

  /**
   * Loads and validates [levelId] via [StageLevelLoader] into the single authoritative runtime.
   */
  suspend fun loadLevel(
    levelId: String,
    levelLoader: StageLevelLoader,
    viewport: ViewportDimensions = DEFAULT_VIEWPORT,
    bossDefinitions: Map<String, BossDefinition> = emptyMap(),
  ): Boolean {
    _uiState.value = GameplayUiSnapshot(phase = GameplayScreenPhase.LOADING)
    return when (
      val result = PlayableStageRuntime.loadLevel(
        levelId = levelId,
        levelLoader = levelLoader,
        viewport = viewport,
        bossDefinitions = bossDefinitions,
      )
    ) {
      is PlayableRuntimeInitResult.Ready -> {
        attachRuntime(applyResponsiveCamera(result.runtime, viewport))
        true
      }
      is PlayableRuntimeInitResult.Failed -> {
        lastErrorMessage = result.reason
        _uiState.value = GameplayUiSnapshot(
          phase = GameplayScreenPhase.ERROR,
          errorMessage = "Could not load '$levelId': ${result.reason}",
        )
        false
      }
    }
  }

  /**
   * Initializes directly from an already-loaded [LevelDefinition] (useful for tests or preloaded stages).
   */
  fun initializeWithLevel(
    level: LevelDefinition,
    viewport: ViewportDimensions = DEFAULT_VIEWPORT,
    bossDefinitions: Map<String, BossDefinition> = emptyMap(),
    initialRings: Int = 0,
  ): Boolean {
    return when (
      val result = PlayableStageRuntime.initializeFromLevel(
        level = level,
        viewport = viewport,
        bossDefinitions = bossDefinitions,
        initialRings = initialRings,
      )
    ) {
      is PlayableRuntimeInitResult.Ready -> {
        attachRuntime(applyResponsiveCamera(result.runtime, viewport))
        true
      }
      is PlayableRuntimeInitResult.Failed -> {
        lastErrorMessage = result.reason
        _uiState.value = GameplayUiSnapshot(
          phase = GameplayScreenPhase.ERROR,
          errorMessage = "Could not initialize '${level.id}': ${result.reason}",
        )
        false
      }
    }
  }

  /**
   * Attaches a pre-constructed [PlayableStageRuntime] directly (useful for focused controller tests).
   */
  fun attachRuntime(runtime: PlayableStageRuntime) {
    lastProcessedEventSeq = runtime.eventSequenceCounter
    activeVfxBursts.clear()
    lastAudioCue = null
    dispatchedAudioCueCount = 0
    lastErrorMessage = null
    lastActCompletion = null
    transitionErrorMessage = null
    clearPresentationTimers()
    publish(runtime)
  }

  private fun clearPresentationTimers(clearShownCues: Boolean = true) {
    landingRemainingBySlot.clear()
    recentDeviceActivationSeconds.clear()
    recentEnemyHitSeconds.clear()
    recentBossHitSeconds = null
    activeContextualCue = null
    if (clearShownCues) {
      shownCueIds.clear()
    }
  }

  /**
   * Updates only the presentation viewport size and responsive zoom scale on the camera
   * without touching simulation progression, positions, or physics.
   */
  fun updateViewport(widthPx: Float, heightPx: Float) {
    if (!widthPx.isFinite() || !heightPx.isFinite() || widthPx <= 0f || heightPx <= 0f) return
    val current = _uiState.value.runtime ?: return
    val updated = applyResponsiveCamera(current, ViewportDimensions(widthPx, heightPx))
    if (updated != current) {
      publish(updated)
    }
  }

  fun start() {
    val current = _uiState.value.runtime ?: return
    val step = current.start()
    processNewEvents(step.events, step.runtime)
    publish(step.runtime)
  }

  fun pause() {
    val current = _uiState.value.runtime ?: return
    val step = current.pause()
    processNewEvents(step.events, step.runtime)
    publish(step.runtime)
  }

  fun resume() {
    val current = _uiState.value.runtime ?: return
    val step = current.resume()
    processNewEvents(step.events, step.runtime)
    publish(step.runtime)
  }

  fun restart() {
    val current = _uiState.value.runtime ?: return
    val step = current.restart()
    activeVfxBursts.clear()
    clearPresentationTimers(clearShownCues = true)
    lastActCompletion = null
    transitionErrorMessage = null
    lastProcessedEventSeq = (step.runtime.eventSequenceCounter - step.events.size).coerceAtLeast(0L)
    processNewEvents(step.events, step.runtime)
    lastProcessedEventSeq = maxOf(lastProcessedEventSeq, step.runtime.eventSequenceCounter)
    publish(step.runtime)
  }

  /**
   * Transitions seamlessly from the completed act to [nextLevelId] via the single authoritative
   * [PlayableStageRuntime.transitionToNextAct] path, preserving permanent progression,
   * reward ledger, and exact-once dedup keys across acts.
   */
  suspend fun transitionToNextAct(
    nextLevelId: String,
    levelLoader: StageLevelLoader,
    viewport: ViewportDimensions = _uiState.value.runtime?.combat?.stage?.terrainSim?.foundation?.camera?.viewport
      ?: DEFAULT_VIEWPORT,
  ): Boolean {
    val current = _uiState.value.runtime ?: return false
    transitionErrorMessage = null
    val request = ActTransitionRequest(
      fromLevelId = current.levelRuntime.levelId,
      nextLevelId = nextLevelId,
      permanentProgression = current.combat.stage.permanentProgression,
    )
    return when (
      val outcome = current.transitionToNextAct(
        request = request,
        levelLoader = levelLoader,
        viewport = viewport,
      )
    ) {
      is PlayableActTransitionResult.Success -> {
        val nextRuntime = applyResponsiveCamera(outcome.nextRuntime, viewport)
        activeVfxBursts.clear()
        clearPresentationTimers(clearShownCues = true)
        lastActCompletion = null
        transitionErrorMessage = null
        lastProcessedEventSeq = nextRuntime.eventSequenceCounter
        publish(nextRuntime)
        true
      }

      is PlayableActTransitionResult.Failure -> {
        transitionErrorMessage = "Could not load next act '$nextLevelId': ${outcome.reason}"
        publish(current)
        false
      }
    }
  }

  fun recoverAtCheckpoint() {
    val current = _uiState.value.runtime ?: return
    val step = current.recoverAtCheckpoint()
    activeVfxBursts.clear()
    clearPresentationTimers(clearShownCues = false)
    processNewEvents(step.events, step.runtime)
    lastProcessedEventSeq = maxOf(lastProcessedEventSeq, step.runtime.eventSequenceCounter)
    publish(step.runtime)
  }

  /**
   * Forwards a raw pointer DOWN event into the authoritative gesture recognizer.
   */
  fun onPointerDown(timestampNanos: Long) {
    val current = _uiState.value.runtime ?: return
    if (!current.isRunningOrBoss) return
    val updated = current.onTouchEvent(TouchEvent(TouchEventType.DOWN, timestampNanos))
    dispatchTouchTransitionFeedback(previous = current, updated = updated)
    publish(updated)
  }

  /**
   * Forwards a raw pointer UP event into the authoritative gesture recognizer.
   */
  fun onPointerUp(timestampNanos: Long) {
    val current = _uiState.value.runtime ?: return
    if (!current.isRunningOrBoss) return
    val updated = current.onTouchEvent(TouchEvent(TouchEventType.UP, timestampNanos))
    dispatchTouchTransitionFeedback(previous = current, updated = updated)
    publish(updated)
  }

  private fun dispatchTouchTransitionFeedback(
    previous: PlayableStageRuntime,
    updated: PlayableStageRuntime,
  ) {
    val prevMembers = previous.combat.stage.terrainSim.squad.members
    val nextMembers = updated.combat.stage.terrainSim.squad.members
    val progX = updated.progressionX
    for (idx in nextMembers.indices) {
      val prev = prevMembers[idx]
      val next = nextMembers[idx]
      val pos = next.worldPosition(progX)
      if (prev.verticalPhysics.movementState == CharacterMovementState.GROUNDED &&
        next.verticalPhysics.movementState == CharacterMovementState.JUMP_ASCENDING
      ) {
        dispatchCue(GameplayAudioCue.JUMP)
        spawnBurst(GameplayVfxKind.JUMP_PUFF, pos.x, pos.y, 0xFF8FE8FFL, 0.30f)
      }
      if (!prev.abilityState.isActive && next.abilityState.isActive) {
        when (next.characterId) {
          SquadCharacterIds.SONIC -> {
            dispatchCue(GameplayAudioCue.AIR_BURST)
            spawnBurst(GameplayVfxKind.AIR_BURST, pos.x, pos.y + 24f, 0xFF1E6BFFL, 0.36f)
          }
          SquadCharacterIds.TAILS -> {
            dispatchCue(GameplayAudioCue.TAILS_FLIGHT)
            spawnBurst(GameplayVfxKind.FLIGHT_SWIRL, pos.x, pos.y + 18f, 0xFFFFB020L, 0.42f)
          }
          SquadCharacterIds.KNUCKLES -> {
            dispatchCue(GameplayAudioCue.KNUCKLES_GLIDE)
            spawnBurst(GameplayVfxKind.GLIDE_STREAK, pos.x, pos.y + 24f, 0xFFE53935L, 0.42f)
          }
        }
      }
    }
  }

  /**
   * Requests an attack for [slotIndex], or for all alive squad members when `null`.
   */
  fun requestAttack(slotIndex: Int? = null): List<AttackRequestResult> {
    var runtime = _uiState.value.runtime ?: return emptyList()
    if (!runtime.isRunningOrBoss) return emptyList()
    val slots = if (slotIndex != null) listOf(slotIndex) else listOf(0, 1, 2)
    val results = mutableListOf<AttackRequestResult>()
    for (slot in slots) {
      val (nextRuntime, result) = runtime.requestAttack(slot)
      runtime = nextRuntime
      results.add(result)
    }
    val newEvents = runtime.recentEvents.filter { it.sequenceNumber > lastProcessedEventSeq }
    processNewEvents(newEvents, runtime)
    publish(runtime)
    return results
  }

  /**
   * Advances the single authoritative [PlayableStageRuntime] clock by a monotonic frame delta.
   * Large frame spikes are safely clamped to [MAX_FRAME_DELTA_SECONDS] so pausing/backgrounding
   * never teleports the squad.
   */
  fun advanceByFrameNanos(deltaNanos: Long) {
    if (deltaNanos <= 0L) return
    val deltaSeconds = (deltaNanos.toDouble() / 1_000_000_000.0).coerceAtMost(MAX_FRAME_DELTA_SECONDS)
    advanceBySeconds(deltaSeconds)
  }

  /**
   * Advances the authoritative runtime and ephemeral VFX timers by [elapsedSeconds].
   */
  fun advanceBySeconds(elapsedSeconds: Double) {
    val current = _uiState.value.runtime ?: return
    if (elapsedSeconds <= 0.0) return

    val dtFloat = elapsedSeconds.toFloat()
    if (current.isRunningOrBoss) {
      decayVfxBursts(dtFloat)
      decayLandingTimers(dtFloat)
      decayContextualCue(dtFloat)
      val step = current.advance(elapsedSeconds)
      if (step.actCompletionResult != null) {
        lastActCompletion = step.actCompletionResult
      }
      processNewEvents(step.events, step.runtime)
      evaluateContextualApproachCues(step.runtime)
      pruneOldActivationTimestamps(step.runtime.simulatedSeconds)
      publish(step.runtime)
    } else if (activeVfxBursts.isNotEmpty() && current.lifecycleState.toScreenPhase() != GameplayScreenPhase.PAUSED) {
      decayVfxBursts(dtFloat)
      publish(current)
    }
  }

  private fun decayContextualCue(deltaSeconds: Float) {
    val cue = activeContextualCue ?: return
    val next = cue.remainingSeconds - deltaSeconds
    activeContextualCue = if (next <= 0f) null else cue.copy(remainingSeconds = next)
  }

  private fun showCue(
    id: String,
    message: String,
    accentHex: Long,
    durationSeconds: Float = DEFAULT_CUE_DURATION_SECONDS,
    oncePerRun: Boolean = true,
    overrideActive: Boolean = false,
  ) {
    if (oncePerRun && id in shownCueIds) return
    if (!overrideActive && activeContextualCue != null) return
    if (oncePerRun) shownCueIds.add(id)
    activeContextualCue = GameplayContextualCue(
      id = id,
      message = message,
      accentHex = accentHex,
      remainingSeconds = durationSeconds,
      totalSeconds = durationSeconds,
    )
  }

  /**
   * Level-agnostic approach cues derived purely from authoritative terrain/object/encounter coordinates.
   * Each mechanic cue shows once per run and fades automatically without cluttering the HUD.
   */
  private fun evaluateContextualApproachCues(runtime: PlayableStageRuntime) {
    val progX = runtime.progressionX
    val terrainWorld = runtime.combat.stage.terrainSim.terrainWorld
    val catalog = runtime.combat.stage.terrainSim.objectCatalog

    // First gap ahead
    val firstGap = terrainWorld.gaps.firstOrNull()
    if (firstGap != null && progX in (firstGap.startX - 420f)..(firstGap.startX - 10f)) {
      showCue(
        id = "cue_gap_${firstGap.id}",
        message = "Gap Ahead · Tap to Jump",
        accentHex = 0xFF1E6BFFL,
      )
    }

    // First spring or directional launcher ahead
    val firstSpring = catalog.launchDevices.firstOrNull {
      it.kind == LaunchDeviceKind.SPRING || it.kind == LaunchDeviceKind.DIRECTIONAL_LAUNCH
    }
    if (firstSpring != null && progX in (firstSpring.x - 320f)..(firstSpring.x + 20f)) {
      showCue(
        id = "cue_spring_${firstSpring.id}",
        message = "Spring Ahead · Ride to Upper Route",
        accentHex = 0xFFE53935L,
      )
    }

    // First dash ring ahead
    val firstDashRing = catalog.launchDevices.firstOrNull { it.kind == LaunchDeviceKind.DASH_RING }
    if (firstDashRing != null && progX in (firstDashRing.x - 280f)..(firstDashRing.x + 20f)) {
      showCue(
        id = "cue_dash_ring_${firstDashRing.id}",
        message = "Dash Ring · 2x Tap for Aerial Ability",
        accentHex = 0xFFFFB020L,
      )
    }

    // First spikes hazard ahead
    val firstHazard = catalog.hazards.firstOrNull()
    if (firstHazard != null && progX in (firstHazard.x - 260f)..(firstHazard.x - 10f)) {
      showCue(
        id = "cue_hazard_${firstHazard.id}",
        message = "Spikes · Hold for Long Jump",
        accentHex = 0xFFD84315L,
      )
    }

    // First speed booster ahead
    val firstBooster = catalog.speedBoosters.firstOrNull()
    if (firstBooster != null && progX in (firstBooster.x - 280f)..(firstBooster.x + 20f)) {
      showCue(
        id = "cue_booster_${firstBooster.id}",
        message = "Speed Booster Ahead!",
        accentHex = 0xFF00ACC1L,
      )
    }

    // First active enemy encounter
    val firstEnemy = runtime.combat.activeEnemies.firstOrNull { !it.isDefeated }
    if (firstEnemy != null && firstEnemy.x - progX < 380f) {
      showCue(
        id = "cue_enemy_first",
        message = "Badnik Ahead · Tap ATTACK",
        accentHex = 0xFF1E6BFFL,
      )
    }

    // Boss arena approach warning
    val completedBossIds = runtime.combat.stage.extendedState.completedBossEncounterIds
    val upcomingBoss = runtime.levelRuntime.encounterBoundaries.firstOrNull {
      it.encounterId !in completedBossIds && progX in (it.arenaStartX - 420f)..(it.arenaStartX - 10f)
    }
    if (upcomingBoss != null) {
      showCue(
        id = "cue_boss_approach_${upcomingBoss.encounterId}",
        message = "Boss Arena Ahead!",
        accentHex = 0xFFD32F2FL,
        overrideActive = true,
      )
    }
  }

  private fun decayLandingTimers(deltaSeconds: Float) {
    val it = landingRemainingBySlot.iterator()
    while (it.hasNext()) {
      val entry = it.next()
      val next = entry.value - deltaSeconds
      if (next <= 0f) it.remove() else entry.setValue(next)
    }
  }

  private fun pruneOldActivationTimestamps(nowSeconds: Double) {
    recentDeviceActivationSeconds.entries.removeAll { (_, t) -> nowSeconds - t > 1.2 }
    recentEnemyHitSeconds.entries.removeAll { (_, t) -> nowSeconds - t > 0.5 }
    val bossHit = recentBossHitSeconds
    if (bossHit != null && nowSeconds - bossHit > 0.5) {
      recentBossHitSeconds = null
    }
  }

  private fun decayVfxBursts(deltaSeconds: Float) {
    val iterator = activeVfxBursts.iterator()
    while (iterator.hasNext()) {
      val burst = iterator.next()
      val nextRemaining = burst.remainingSeconds - deltaSeconds
      if (nextRemaining <= 0f) {
        iterator.remove()
      } else {
        val index = activeVfxBursts.indexOf(burst)
        if (index >= 0) {
          activeVfxBursts[index] = burst.copy(remainingSeconds = nextRemaining)
        }
      }
    }
  }

  private fun processNewEvents(
    events: List<SequencedGameplayEvent>,
    runtime: PlayableStageRuntime,
  ) {
    if (events.isEmpty()) return
    val progX = runtime.progressionX
    val members = runtime.combat.stage.terrainSim.squad.members

    for (seqEvent in events) {
      if (seqEvent.sequenceNumber <= lastProcessedEventSeq) continue
      lastProcessedEventSeq = seqEvent.sequenceNumber

      when (val ev = seqEvent.event) {
        is GameplayEvent.CharacterMovementChanged -> {
          val member = members.getOrNull(ev.slotIndex)
          if (member != null && ev.toState == CharacterMovementState.JUMP_ASCENDING &&
            ev.fromState == CharacterMovementState.GROUNDED
          ) {
            val pos = member.worldPosition(progX)
            dispatchCue(GameplayAudioCue.JUMP)
            spawnBurst(GameplayVfxKind.JUMP_PUFF, pos.x, pos.y, 0xFF8FE8FFL, 0.30f)
          }
        }

        is GameplayEvent.CharacterLanded -> {
          val member = members.getOrNull(ev.slotIndex)
          if (member != null) {
            landingRemainingBySlot[ev.slotIndex] = LANDING_RECOVERY_DURATION_SECONDS
            val pos = member.worldPosition(progX)
            dispatchCue(GameplayAudioCue.LAND)
            spawnBurst(GameplayVfxKind.LAND_DUST, pos.x, pos.y, 0xFFE5EDF8L, 0.28f)
          }
        }

        is GameplayEvent.AerialAbilityActivated -> {
          val member = members.getOrNull(ev.slotIndex)
          val pos = member?.worldPosition(progX)
          when (ev.characterId) {
            SquadCharacterIds.SONIC -> {
              dispatchCue(GameplayAudioCue.AIR_BURST)
              if (pos != null) spawnBurst(GameplayVfxKind.AIR_BURST, pos.x, pos.y + 24f, 0xFF1E6BFFL, 0.36f)
            }
            SquadCharacterIds.TAILS -> {
              dispatchCue(GameplayAudioCue.TAILS_FLIGHT)
              if (pos != null) spawnBurst(GameplayVfxKind.FLIGHT_SWIRL, pos.x, pos.y + 18f, 0xFFFFB020L, 0.42f)
            }
            SquadCharacterIds.KNUCKLES -> {
              dispatchCue(GameplayAudioCue.KNUCKLES_GLIDE)
              if (pos != null) spawnBurst(GameplayVfxKind.GLIDE_STREAK, pos.x, pos.y + 24f, 0xFFE53935L, 0.42f)
            }
          }
        }

        is GameplayEvent.LaunchDeviceActivated -> {
          recentDeviceActivationSeconds[ev.deviceId] = runtime.simulatedSeconds
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          if (ev.kind == LaunchDeviceKind.DASH_RING) {
            dispatchCue(GameplayAudioCue.DASH_RING)
            if (pos != null) spawnBurst(GameplayVfxKind.DASH_RING_WAVE, pos.x, pos.y + 24f, 0xFFFFCA2CL, 0.42f)
          } else {
            dispatchCue(GameplayAudioCue.SPRING_LAUNCH)
            if (pos != null) spawnBurst(GameplayVfxKind.SPRING_SPARK, pos.x, pos.y, 0xFFFF5252L, 0.38f)
          }
        }

        is GameplayEvent.SpeedBoosterActivated -> {
          recentDeviceActivationSeconds[ev.boosterId] = runtime.simulatedSeconds
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          dispatchCue(GameplayAudioCue.SPEED_BOOSTER)
          if (pos != null) spawnBurst(GameplayVfxKind.BOOSTER_TRAIL, pos.x, pos.y + 10f, 0xFF00E5FFL, 0.40f)
        }

        is GameplayEvent.AttackStarted -> {
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          dispatchCue(GameplayAudioCue.ATTACK_SWING)
          if (pos != null) spawnBurst(GameplayVfxKind.ATTACK_SLASH, pos.x + 28f, pos.y + 26f, 0xFF8FE8FFL, 0.24f)
        }

        is GameplayEvent.DamageDealtToEnemy -> {
          recentEnemyHitSeconds[ev.enemyId] = runtime.simulatedSeconds
          val enemy = runtime.combat.activeEnemies.firstOrNull { it.enemyId == ev.enemyId }
          dispatchCue(GameplayAudioCue.ENEMY_HIT)
          if (enemy != null) {
            spawnBurst(GameplayVfxKind.ENEMY_HIT_FLASH, enemy.x, enemy.y, 0xFFFFCA2CL, 0.22f)
          }
        }

        is GameplayEvent.EnemyDefeated -> {
          val rec = runtime.levelRuntime.enemySpawnRecords[ev.enemyId]
          dispatchCue(GameplayAudioCue.ENEMY_DEFEAT)
          spawnBurst(
            kind = GameplayVfxKind.ENEMY_DEFEAT_POP,
            worldX = rec?.lastKnownX ?: progX + 120f,
            worldY = rec?.lastKnownY ?: 28f,
            colorHex = 0xFFFF7043L,
            durationSeconds = 0.48f,
          )
          showCue(
            id = "cue_enemy_defeat_${ev.enemyId}",
            message = "Badnik Defeated!",
            accentHex = 0xFF00C853L,
            durationSeconds = 1.6f,
            oncePerRun = true,
            overrideActive = false,
          )
        }

        is GameplayEvent.CharacterDamaged -> {
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          dispatchCue(GameplayAudioCue.PLAYER_DAMAGE)
          if (pos != null) spawnBurst(GameplayVfxKind.PLAYER_DAMAGE_SPARK, pos.x, pos.y + 24f, 0xFFFF5252L, 0.36f)
        }

        is GameplayEvent.RingCollected -> {
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          dispatchCue(GameplayAudioCue.RING_COLLECT)
          if (pos != null) spawnBurst(GameplayVfxKind.RING_COLLECT_GLINT, pos.x, pos.y + 28f, 0xFFFFD54FL, 0.26f)
        }

        is GameplayEvent.CollectibleClaimed -> {
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          dispatchCue(GameplayAudioCue.RING_COLLECT)
          if (pos != null) spawnBurst(GameplayVfxKind.RING_COLLECT_GLINT, pos.x, pos.y + 28f, 0xFFFFD54FL, 0.30f)
        }

        is GameplayEvent.RingsScattered -> {
          val pos = members.getOrNull(ev.slotIndex)?.worldPosition(progX)
          dispatchCue(GameplayAudioCue.RING_SCATTER)
          if (pos != null) spawnBurst(GameplayVfxKind.RING_SCATTER_BURST, pos.x, pos.y + 26f, 0xFFFFB300L, 0.45f)
          showCue(
            id = "cue_rings_scattered_hint",
            message = "Rings Scattered · Recover Quickly!",
            accentHex = 0xFFFFA000L,
            durationSeconds = 2.0f,
            oncePerRun = true,
            overrideActive = false,
          )
        }

        is GameplayEvent.CheckpointActivated -> {
          dispatchCue(GameplayAudioCue.CHECKPOINT)
          spawnBurst(GameplayVfxKind.CHECKPOINT_PULSE, ev.respawnProgressionX, 40f, 0xFF00E676L, 0.55f)
          showCue(
            id = "cue_cp_${ev.checkpointId}",
            message = "Checkpoint Reached!",
            accentHex = 0xFF00C853L,
            durationSeconds = 2.1f,
            oncePerRun = true,
            overrideActive = true,
          )
        }

        is GameplayEvent.BossEncounterEntered -> {
          dispatchCue(GameplayAudioCue.BOSS_ENTER)
          val bossX = (ev.arenaStartX + ev.arenaEndX) * 0.5f
          spawnBurst(GameplayVfxKind.BOSS_TELEGRAPH_RING, bossX, 80f, 0xFFE53935L, 0.70f)
          showCue(
            id = "cue_boss_enter_${ev.encounterId}",
            message = "Strike ${formatBossDisplayName(ev.bossId)} When Vulnerable!",
            accentHex = 0xFFD32F2FL,
            durationSeconds = 2.6f,
            oncePerRun = true,
            overrideActive = true,
          )
        }

        is GameplayEvent.BossPhaseChanged -> {
          if (ev.newPhase == BossCombatPhase.TELEGRAPHING) {
            val boss = runtime.combat.activeBoss
            if (boss != null) {
              spawnBurst(GameplayVfxKind.BOSS_TELEGRAPH_RING, boss.x, boss.y, 0xFFFFB300L, 0.50f)
            }
          } else if (ev.newPhase == BossCombatPhase.VULNERABLE) {
            showCue(
              id = "cue_boss_vulnerable_once",
              message = "Opening! Tap ATTACK Now!",
              accentHex = 0xFF00C853L,
              durationSeconds = 2.0f,
              oncePerRun = true,
              overrideActive = true,
            )
          }
        }

        is GameplayEvent.DamageDealtToBoss -> {
          recentBossHitSeconds = runtime.simulatedSeconds
          val boss = runtime.combat.activeBoss
          dispatchCue(GameplayAudioCue.BOSS_HIT)
          if (boss != null) {
            spawnBurst(GameplayVfxKind.ENEMY_HIT_FLASH, boss.x, boss.y, 0xFFFFEB3BL, 0.28f)
          }
        }

        is GameplayEvent.BossEncounterCompleted -> {
          dispatchCue(GameplayAudioCue.BOSS_DEFEAT)
          val boss = runtime.combat.activeBoss
          spawnBurst(
            kind = GameplayVfxKind.BOSS_DEFEAT_NOVA,
            worldX = boss?.x ?: progX + 200f,
            worldY = boss?.y ?: 80f,
            colorHex = 0xFFFFCA2CL,
            durationSeconds = 0.85f,
          )
          showCue(
            id = "cue_boss_defeat_${ev.encounterId}",
            message = "Boss Defeated! Sprint to Goal!",
            accentHex = 0xFF00C853L,
            durationSeconds = 3.0f,
            oncePerRun = true,
            overrideActive = true,
          )
        }

        is GameplayEvent.ActCompleted -> dispatchCue(GameplayAudioCue.ACT_CLEAR)
        is GameplayEvent.SquadFailure -> dispatchCue(GameplayAudioCue.STAGE_FAIL)
        else -> Unit
      }
    }
  }

  private fun dispatchCue(cue: GameplayAudioCue) {
    lastAudioCue = cue
    dispatchedAudioCueCount += 1
    audioHook.onCue(cue)
  }

  private fun spawnBurst(
    kind: GameplayVfxKind,
    worldX: Float,
    worldY: Float,
    colorHex: Long,
    durationSeconds: Float,
  ) {
    if (activeVfxBursts.size >= maxActiveVfxBursts) {
      activeVfxBursts.removeAt(0)
    }
    activeVfxBursts.add(
      GameplayVfxBurst(
        id = nextVfxBurstId++,
        kind = kind,
        worldX = worldX,
        worldY = worldY,
        colorHex = colorHex,
        remainingSeconds = durationSeconds,
        totalSeconds = durationSeconds,
      ),
    )
  }

  private fun applyResponsiveCamera(
    runtime: PlayableStageRuntime,
    viewport: ViewportDimensions,
  ): PlayableStageRuntime {
    val foundation = runtime.combat.stage.terrainSim.foundation
    val currentCam = foundation.camera
    val targetScale = GameplayCameraMapper.computeResponsiveScale(viewport.widthPx)
    val targetCamPos = com.example.domain.simulation.WorldPoint(
      x = runtime.progressionX + foundation.cameraLeadOffsetX,
      y = runtime.combat.stage.terrainSim.squad.initialGroundY,
    )
    val nextCam = currentCam.copy(
      viewport = viewport,
      pixelsPerWorldUnit = targetScale,
    ).movedTo(targetCamPos)
    if (nextCam == currentCam) {
      return runtime
    }
    val nextFoundation = foundation.copy(camera = nextCam)
    val nextSquad = runtime.combat.stage.terrainSim.squad.copy(foundation = nextFoundation)
    val nextTerrain = runtime.combat.stage.terrainSim.copy(squad = nextSquad)
    val nextStage = runtime.combat.stage.copy(terrainSim = nextTerrain)
    return runtime.copy(combat = runtime.combat.copy(stage = nextStage))
  }

  private fun publish(runtime: PlayableStageRuntime) {
    val hud = buildGameplayHudSnapshot(
      runtime = runtime,
      packedAtlasCharacterIds = packedAtlasCharacterIds,
      landingSlotIndices = landingRemainingBySlot.keys.toSet(),
      contextualCue = activeContextualCue,
    )
    _uiState.value = GameplayUiSnapshot(
      phase = runtime.lifecycleState.toScreenPhase(),
      runtime = runtime,
      hud = hud,
      vfxBursts = activeVfxBursts.toList(),
      errorMessage = lastErrorMessage,
      lastAudioCue = lastAudioCue,
      dispatchedAudioCueCount = dispatchedAudioCueCount,
      isUsingTempEnemyArt = com.example.domain.animation.ProductionAssetRegistry.validateAll().hasErrors,
      recentDeviceActivationSeconds = recentDeviceActivationSeconds.toMap(),
      recentEnemyHitSeconds = recentEnemyHitSeconds.toMap(),
      recentBossHitSeconds = recentBossHitSeconds,
      lastActCompletion = lastActCompletion,
      transitionErrorMessage = transitionErrorMessage,
    )
  }

  companion object {
    const val MAX_FRAME_DELTA_SECONDS: Double = 0.05
    const val DEFAULT_MAX_VFX_BURSTS: Int = 24
    const val LANDING_RECOVERY_DURATION_SECONDS: Float = 0.18f
    const val DEFAULT_CUE_DURATION_SECONDS: Float = 2.4f
    val DEFAULT_VIEWPORT: ViewportDimensions = ViewportDimensions(widthPx = 1080f, heightPx = 720f)
  }
}
