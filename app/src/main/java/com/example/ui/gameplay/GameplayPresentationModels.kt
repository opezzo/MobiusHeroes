package com.example.ui.gameplay

import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.KnucklesAnimationCatalog
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.TailsAnimationCatalog
import com.example.domain.simulation.ActCompletionResult
import com.example.domain.simulation.AerialAbilityLifecycleState
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.CharacterAttackPhase
import com.example.domain.simulation.CharacterCombatProfile
import com.example.domain.simulation.CharacterCombatState
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.CharacterSurvivalState
import com.example.domain.simulation.JumpKind
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.SimulationCamera
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.SquadMemberState
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.WorldPoint

/**
 * Clean audio cue identifiers dispatched by [GameplayRuntimeController] from authoritative
 * [PlayableStageRuntime] events. Zero unapproved audio assets are bundled in Phase 4A.
 */
enum class GameplayAudioCue {
  JUMP,
  LAND,
  AIR_BURST,
  TAILS_FLIGHT,
  KNUCKLES_GLIDE,
  SPRING_LAUNCH,
  DASH_RING,
  SPEED_BOOSTER,
  ATTACK_SWING,
  ENEMY_HIT,
  ENEMY_DEFEAT,
  PLAYER_DAMAGE,
  RING_COLLECT,
  RING_SCATTER,
  CHECKPOINT,
  BOSS_ENTER,
  BOSS_HIT,
  BOSS_DEFEAT,
  ACT_CLEAR,
  STAGE_FAIL,
}

/**
 * Optional audio output hook. Production SFX/BGM playback can plug in here later without
 * coupling simulation or UI screens to an audio engine.
 */
fun interface GameplayAudioHook {
  fun onCue(cue: GameplayAudioCue)
}

/**
 * Default safe no-op implementation used while production audio assets are absent.
 */
object NoOpGameplayAudioHook : GameplayAudioHook {
  override fun onCue(cue: GameplayAudioCue) = Unit
}

/**
 * Visual effect burst types triggered strictly by authoritative simulation events.
 */
enum class GameplayVfxKind {
  JUMP_PUFF,
  LAND_DUST,
  AIR_BURST,
  FLIGHT_SWIRL,
  GLIDE_STREAK,
  SPRING_SPARK,
  DASH_RING_WAVE,
  BOOSTER_TRAIL,
  ATTACK_SLASH,
  ENEMY_HIT_FLASH,
  ENEMY_DEFEAT_POP,
  PLAYER_DAMAGE_SPARK,
  RING_COLLECT_GLINT,
  RING_SCATTER_BURST,
  CHECKPOINT_PULSE,
  BOSS_TELEGRAPH_RING,
  BOSS_DEFEAT_NOVA,
}

/**
 * Ephemeral world-space VFX burst owned by presentation (never affects simulation state).
 */
data class GameplayVfxBurst(
  val id: Long,
  val kind: GameplayVfxKind,
  val worldX: Float,
  val worldY: Float,
  val colorHex: Long,
  val remainingSeconds: Float,
  val totalSeconds: Float,
) {
  val progress: Float
    get() = if (totalSeconds <= 0f) 1f else (1f - (remainingSeconds / totalSeconds)).coerceIn(0f, 1f)
}

/**
 * High-level presentation phase rendered by [com.example.ui.screens.GameplayScreen].
 */
enum class GameplayScreenPhase {
  LOADING,
  READY,
  RUNNING,
  PAUSED,
  BOSS_ENCOUNTER,
  ACT_COMPLETED,
  FAILED,
  ERROR,
}

/**
 * Presentation snapshot for a single deployed character slot (Sonic, Tails, or Knuckles).
 */
data class GameplayCharacterPresentationState(
  val slotIndex: Int,
  val characterId: String,
  val displayName: String,
  val worldX: Float,
  val worldY: Float,
  val facingRight: Boolean,
  val clipId: String,
  val vfxMotif: GlassVfxMotif,
  val hp: Int,
  val maxHp: Int,
  val isAlive: Boolean,
  val isInvulnerable: Boolean,
  val isAirborne: Boolean,
  val isAttacking: Boolean,
  val abilityId: String,
  val abilityLabel: String,
  val abilityActive: Boolean,
  val abilityAvailable: Boolean,
  val abilityCooldownFraction: Float,
  val attackCooldownFraction: Float,
  val isUsingPackedAtlas: Boolean,
  val elevationNormalized: Float,
) {
  val hpFraction: Float
    get() = if (maxHp <= 0) 0f else (hp.toFloat() / maxHp.toFloat()).coerceIn(0f, 1f)
}

/**
 * Boss encounter presentation summary shown strictly during `BOSS_ENCOUNTER`.
 */
data class GameplayBossHudState(
  val encounterId: String,
  val bossId: String,
  val displayName: String,
  val currentHp: Int,
  val maxHp: Int,
  val phase: BossCombatPhase,
) {
  val hpFraction: Float
    get() = if (maxHp <= 0) 0f else (currentHp.toFloat() / maxHp.toFloat()).coerceIn(0f, 1f)
}

/**
 * Stage progress landmark kinds plotted along the HUD progress bar from real level coordinates.
 */
enum class StageLandmarkKind {
  CHECKPOINT,
  BOSS_ARENA,
  GOAL,
}

/**
 * Normalized landmark tick along [GameplayHudSnapshot.stageProgressFraction].
 */
data class StageLandmarkMarker(
  val fraction: Float,
  val kind: StageLandmarkKind,
  val label: String,
)

/**
 * Brief, auto-dismissing contextual mechanic cue shown once per encounter/run.
 * Never blocks input or covers central gameplay sightlines.
 */
data class GameplayContextualCue(
  val id: String,
  val message: String,
  val accentHex: Long,
  val remainingSeconds: Float,
  val totalSeconds: Float,
) {
  val alpha: Float
    get() = when {
      totalSeconds <= 0f -> 0f
      remainingSeconds < 0.35f -> (remainingSeconds / 0.35f).coerceIn(0f, 1f)
      totalSeconds - remainingSeconds < 0.18f -> ((totalSeconds - remainingSeconds) / 0.18f).coerceIn(0f, 1f)
      else -> 1f
    }
}

/**
 * Act-completion / failure results summary built strictly from legitimate authoritative runtime state.
 */
data class GameplayCompletionSummary(
  val ringsHeld: Int,
  val ringsEarned: Int,
  val experienceEarned: Int,
  val enemiesDefeated: Int,
  val checkpointsReached: Int,
  val totalCheckpoints: Int,
  val bossDefeated: Boolean,
  val clearTimeSeconds: Double,
  val aliveSquadCount: Int,
  val totalSquadCount: Int,
)

/**
 * Structured HUD data derived strictly from the authoritative [PlayableStageRuntime].
 */
data class GameplayHudSnapshot(
  val levelId: String,
  val levelTitle: String,
  val stageProgressFraction: Float,
  val progressionX: Float,
  val levelLengthUnits: Float,
  val ringsHeld: Int,
  val totalRingsEarned: Int,
  val totalExperienceEarned: Int,
  val checkpointLabel: String?,
  val objectiveLabel: String,
  val isSpeedBoostActive: Boolean,
  val characters: List<GameplayCharacterPresentationState>,
  val boss: GameplayBossHudState?,
  val failureReason: String?,
  val canRecoverAtCheckpoint: Boolean,
  val activeEnemyCount: Int,
  val defeatedEnemyCount: Int,
  val actLabel: String = "Act 1",
  val landmarks: List<StageLandmarkMarker> = emptyList(),
  val contextualCue: GameplayContextualCue? = null,
  val elapsedSeconds: Double = 0.0,
  val checkpointsReached: Int = 0,
  val totalCheckpoints: Int = 0,
  val bossDefeated: Boolean = false,
  val hasBossEncounter: Boolean = false,
  val attackReady: Boolean = true,
  val completionSummary: GameplayCompletionSummary? = null,
  val zoneId: String = "",
  val nextLevelId: String? = null,
  val isZoneComplete: Boolean = false,
)

/**
 * Root UI state flow snapshot emitted by [GameplayRuntimeController].
 */
data class GameplayUiSnapshot(
  val phase: GameplayScreenPhase = GameplayScreenPhase.LOADING,
  val runtime: PlayableStageRuntime? = null,
  val hud: GameplayHudSnapshot? = null,
  val vfxBursts: List<GameplayVfxBurst> = emptyList(),
  val errorMessage: String? = null,
  val lastAudioCue: GameplayAudioCue? = null,
  val dispatchedAudioCueCount: Int = 0,
  val isUsingTempEnemyArt: Boolean = true,
  val recentDeviceActivationSeconds: Map<String, Double> = emptyMap(),
  val recentEnemyHitSeconds: Map<String, Double> = emptyMap(),
  val recentBossHitSeconds: Double? = null,
  val lastActCompletion: ActCompletionResult? = null,
  val transitionErrorMessage: String? = null,
)

/**
 * Read-only presentation camera projection reading directly from the authoritative
 * [SimulationCamera]. Never stores or modifies world position or physics.
 */
object GameplayCameraMapper {
  fun worldToScreenX(
    camera: SimulationCamera,
    worldX: Float,
    canvasWidthPx: Float = camera.viewport.widthPx,
  ): Float {
    val scale = camera.effectivePixelsPerWorldUnit
    return (worldX - camera.position.x) * scale + canvasWidthPx * 0.5f
  }

  fun worldToScreenY(
    camera: SimulationCamera,
    worldY: Float,
    canvasHeightPx: Float = camera.viewport.heightPx,
    verticalBaselineRatio: Float = 0.72f,
  ): Float {
    val scale = camera.effectivePixelsPerWorldUnit
    return canvasHeightPx * verticalBaselineRatio - (worldY - camera.position.y) * scale
  }

  fun worldToScreen(
    camera: SimulationCamera,
    point: WorldPoint,
    canvasWidthPx: Float = camera.viewport.widthPx,
    canvasHeightPx: Float = camera.viewport.heightPx,
    verticalBaselineRatio: Float = 0.72f,
  ): Pair<Float, Float> = Pair(
    worldToScreenX(camera, point.x, canvasWidthPx),
    worldToScreenY(camera, point.y, canvasHeightPx, verticalBaselineRatio),
  )

  fun worldUnitsToPx(camera: SimulationCamera, worldUnits: Float): Float =
    worldUnits * camera.effectivePixelsPerWorldUnit

  /**
   * Computes a responsive pixels-per-world-unit scale keeping roughly [targetVisibleWorldWidth]
   * horizontal units framed cleanly across phones and tablets.
   */
  fun computeResponsiveScale(
    viewportWidthPx: Float,
    targetVisibleWorldWidth: Float = 760f,
  ): Float = (viewportWidthPx.coerceAtLeast(1f) / targetVisibleWorldWidth).coerceIn(0.65f, 3.0f)
}

/**
 * Maps authoritative movement, combat, aerial ability, damage, survival, and lifecycle states
 * to animation clips and beveled-glass VFX motifs.
 *
 * All three deployed squad members now resolve to dedicated multi-frame packed production clips:
 * - Sonic (`hero_slot_01`): 4 reused Wave 1 clips (`sonic_idle`, `sonic_mission_run`,
 *   `sonic_emo_low_health`, `sonic_emo_victory`) + 7 Phase 4D gameplay clips
 *   (`sonic_short_jump`, `sonic_long_jump`, `sonic_air_burst`, `sonic_landing`,
 *   `sonic_atk_h01_m1`, `sonic_react_hit_light`, `sonic_emo_defeat`)
 * - Tails (`hero_slot_02`): Phase 4C multi-frame animations across all 11 core gameplay states
 * - Knuckles (`hero_slot_03`): Phase 4C multi-frame animations across all 11 core gameplay states
 */
object GameplayAnimationResolver {
  fun resolveClipId(
    movementState: CharacterMovementState,
    attackPhase: CharacterAttackPhase,
    isAbilityActive: Boolean,
    isAlive: Boolean,
    isInvulnerable: Boolean,
    hpFraction: Float,
    lifecycleState: StageLifecycleState,
    jumpKind: JumpKind? = null,
    isLanding: Boolean = false,
  ): String {
    if (!isAlive) return SonicAnimationCatalog.CLIP_DEFEAT
    return when (lifecycleState) {
      StageLifecycleState.ACT_COMPLETED -> SonicAnimationCatalog.CLIP_VICTORY
      StageLifecycleState.FAILED -> SonicAnimationCatalog.CLIP_DEFEAT
      StageLifecycleState.NOT_STARTED,
      StageLifecycleState.LOADING,
      StageLifecycleState.READY,
      StageLifecycleState.PAUSED,
      -> SonicAnimationCatalog.CLIP_IDLE
      StageLifecycleState.RUNNING,
      StageLifecycleState.BOSS_ENCOUNTER,
      -> when {
        isInvulnerable -> SonicAnimationCatalog.CLIP_HIT_LIGHT
        attackPhase == CharacterAttackPhase.ACTIVE -> SonicAnimationCatalog.CLIP_ATK_H01_M1
        isAbilityActive -> SonicAnimationCatalog.CLIP_AIR_BURST
        movementState == CharacterMovementState.JUMP_ASCENDING ||
          movementState == CharacterMovementState.JUMP_DESCENDING ->
          if (jumpKind == JumpKind.LONG) SonicAnimationCatalog.CLIP_LONG_JUMP else SonicAnimationCatalog.CLIP_SHORT_JUMP
        isLanding -> SonicAnimationCatalog.CLIP_LANDING
        hpFraction <= 0.3f -> SonicAnimationCatalog.CLIP_LOW_HEALTH
        else -> SonicAnimationCatalog.CLIP_MISSION_RUN
      }
    }
  }

  /**
   * Character-aware animation resolver honoring each hero's packed production sprite atlas:
   * - Sonic (`hero_slot_01`): Wave 1 preserved clips + Phase 4D gameplay clips (all 11 states packed)
   * - Tails (`hero_slot_02`): Phase 4C multi-frame animations across all 11 core gameplay states
   * - Knuckles (`hero_slot_03`): Phase 4C multi-frame animations across all 11 core gameplay states
   */
  fun resolveClipIdForCharacter(
    characterId: String,
    movementState: CharacterMovementState,
    attackPhase: CharacterAttackPhase,
    isAbilityActive: Boolean,
    isAlive: Boolean,
    isInvulnerable: Boolean,
    hpFraction: Float,
    lifecycleState: StageLifecycleState,
    jumpKind: JumpKind? = null,
    isLanding: Boolean = false,
  ): String = when (characterId) {
    SquadCharacterIds.TAILS -> when {
      !isAlive || lifecycleState == StageLifecycleState.FAILED -> TailsAnimationCatalog.CLIP_DEFEAT
      lifecycleState == StageLifecycleState.ACT_COMPLETED -> TailsAnimationCatalog.CLIP_VICTORY
      lifecycleState == StageLifecycleState.NOT_STARTED ||
        lifecycleState == StageLifecycleState.LOADING ||
        lifecycleState == StageLifecycleState.READY ||
        lifecycleState == StageLifecycleState.PAUSED -> TailsAnimationCatalog.CLIP_IDLE
      isInvulnerable -> TailsAnimationCatalog.CLIP_HIT_REACT
      attackPhase == CharacterAttackPhase.ACTIVE -> TailsAnimationCatalog.CLIP_ATTACK
      isAbilityActive -> TailsAnimationCatalog.CLIP_FLIGHT
      movementState == CharacterMovementState.JUMP_ASCENDING ||
        movementState == CharacterMovementState.JUMP_DESCENDING ->
        if (jumpKind == JumpKind.LONG) TailsAnimationCatalog.CLIP_LONG_JUMP else TailsAnimationCatalog.CLIP_SHORT_JUMP
      isLanding -> TailsAnimationCatalog.CLIP_LANDING
      hpFraction <= 0.3f -> TailsAnimationCatalog.CLIP_LOW_HEALTH
      else -> TailsAnimationCatalog.CLIP_RUN
    }

    SquadCharacterIds.KNUCKLES -> when {
      !isAlive || lifecycleState == StageLifecycleState.FAILED -> KnucklesAnimationCatalog.CLIP_DEFEAT
      lifecycleState == StageLifecycleState.ACT_COMPLETED -> KnucklesAnimationCatalog.CLIP_VICTORY
      lifecycleState == StageLifecycleState.NOT_STARTED ||
        lifecycleState == StageLifecycleState.LOADING ||
        lifecycleState == StageLifecycleState.READY ||
        lifecycleState == StageLifecycleState.PAUSED -> KnucklesAnimationCatalog.CLIP_IDLE
      isInvulnerable -> KnucklesAnimationCatalog.CLIP_HIT_REACT
      attackPhase == CharacterAttackPhase.ACTIVE -> KnucklesAnimationCatalog.CLIP_ATTACK
      isAbilityActive -> KnucklesAnimationCatalog.CLIP_GLIDE
      movementState == CharacterMovementState.JUMP_ASCENDING ||
        movementState == CharacterMovementState.JUMP_DESCENDING ->
        if (jumpKind == JumpKind.LONG) KnucklesAnimationCatalog.CLIP_LONG_JUMP else KnucklesAnimationCatalog.CLIP_SHORT_JUMP
      isLanding -> KnucklesAnimationCatalog.CLIP_LANDING
      hpFraction <= 0.3f -> KnucklesAnimationCatalog.CLIP_LOW_HEALTH
      else -> KnucklesAnimationCatalog.CLIP_RUN
    }

    else -> resolveClipId(
      movementState = movementState,
      attackPhase = attackPhase,
      isAbilityActive = isAbilityActive,
      isAlive = isAlive,
      isInvulnerable = isInvulnerable,
      hpFraction = hpFraction,
      lifecycleState = lifecycleState,
      jumpKind = jumpKind,
      isLanding = isLanding,
    )
  }

  fun resolveVfxMotif(
    attackPhase: CharacterAttackPhase,
    isAbilityActive: Boolean,
    isInvulnerable: Boolean,
    isAlive: Boolean,
    lifecycleState: StageLifecycleState,
  ): GlassVfxMotif {
    if (!isAlive) return GlassVfxMotif.NONE
    if (lifecycleState == StageLifecycleState.ACT_COMPLETED) return GlassVfxMotif.S_RANK_PRISM_GLINT
    return when {
      attackPhase == CharacterAttackPhase.ACTIVE -> GlassVfxMotif.SLASH_CRESCENT
      isInvulnerable -> GlassVfxMotif.IMPACT_SHARD_LIGHT
      isAbilityActive -> GlassVfxMotif.CHEVRON_SURGE
      else -> GlassVfxMotif.NONE
    }
  }

  fun displayNameFor(characterId: String): String = when (characterId) {
    SquadCharacterIds.SONIC -> "Sonic"
    SquadCharacterIds.TAILS -> "Tails"
    SquadCharacterIds.KNUCKLES -> "Knuckles"
    else -> characterId
  }

  fun abilityLabelFor(characterId: String, abilityId: String): String = when (characterId) {
    SquadCharacterIds.SONIC -> "Air Burst"
    SquadCharacterIds.TAILS -> "Flight"
    SquadCharacterIds.KNUCKLES -> "Glide"
    else -> abilityId.replace('_', ' ')
  }

  fun toPresentationState(
    member: SquadMemberState,
    survival: CharacterSurvivalState,
    combat: CharacterCombatState,
    profile: CharacterCombatProfile?,
    sharedProgressionX: Float,
    baselineGroundY: Float,
    lifecycleState: StageLifecycleState,
    isUsingPackedAtlas: Boolean,
    isLanding: Boolean = false,
  ): GameplayCharacterPresentationState {
    val worldPos = member.worldPosition(sharedProgressionX)
    val hpFraction = if (survival.maxHp <= 0) 0f else survival.currentHp.toFloat() / survival.maxHp.toFloat()
    val ability = member.abilityState
    val abilityActive = ability.isActive
    val abilityAvailable = survival.isAlive &&
      ability.lifecycleState != AerialAbilityLifecycleState.UNAVAILABLE &&
      ability.lifecycleState != AerialAbilityLifecycleState.EXHAUSTED &&
      ability.lifecycleState != AerialAbilityLifecycleState.COMPLETED &&
      !ability.usedInCurrentAirbornePhase
    val abilityCooldownFraction = when {
      ability.lifecycleState == AerialAbilityLifecycleState.UNAVAILABLE -> 1f
      abilityActive && ability.maxDurationSeconds > 0.0 ->
        (ability.elapsedSeconds / ability.maxDurationSeconds).toFloat().coerceIn(0f, 1f)
      ability.usedInCurrentAirbornePhase ||
        ability.lifecycleState == AerialAbilityLifecycleState.EXHAUSTED ||
        ability.lifecycleState == AerialAbilityLifecycleState.COMPLETED -> 1f
      else -> (1f - ability.remainingEnergy).coerceIn(0f, 1f)
    }
    val maxAtkCd = profile?.attackCooldownSeconds ?: 0.5
    val atkCooldownFraction = if (maxAtkCd <= 0.0) 0f else {
      (combat.cooldownRemainingSeconds / maxAtkCd).toFloat().coerceIn(0f, 1f)
    }
    val elevationNormalized = ((worldPos.y - baselineGroundY) / 220f).coerceIn(0f, 1f)

    val resolvedClip = resolveClipIdForCharacter(
      characterId = member.characterId,
      movementState = member.verticalPhysics.movementState,
      attackPhase = combat.phase,
      isAbilityActive = abilityActive,
      isAlive = survival.isAlive,
      isInvulnerable = survival.isInvulnerable,
      hpFraction = hpFraction,
      lifecycleState = lifecycleState,
      jumpKind = member.verticalPhysics.activeJumpKind,
      isLanding = isLanding,
    )
    val hasPackedClip = isUsingPackedAtlas &&
      (CharacterSpriteRegistry.manifestFor(member.characterId)?.hasPackedAtlasFor(resolvedClip) == true)

    return GameplayCharacterPresentationState(
      slotIndex = member.slotIndex,
      characterId = member.characterId,
      displayName = displayNameFor(member.characterId),
      worldX = worldPos.x,
      worldY = worldPos.y,
      facingRight = true,
      clipId = resolvedClip,
      vfxMotif = resolveVfxMotif(
        attackPhase = combat.phase,
        isAbilityActive = abilityActive,
        isInvulnerable = survival.isInvulnerable,
        isAlive = survival.isAlive,
        lifecycleState = lifecycleState,
      ),
      hp = survival.currentHp,
      maxHp = survival.maxHp,
      isAlive = survival.isAlive,
      isInvulnerable = survival.isInvulnerable,
      isAirborne = member.verticalPhysics.isAirborne,
      isAttacking = combat.isAttackActive,
      abilityId = ability.abilityId,
      abilityLabel = abilityLabelFor(member.characterId, ability.abilityId),
      abilityActive = abilityActive,
      abilityAvailable = abilityAvailable,
      abilityCooldownFraction = abilityCooldownFraction,
      attackCooldownFraction = atkCooldownFraction,
      isUsingPackedAtlas = hasPackedClip,
      elevationNormalized = elevationNormalized,
    )
  }
}

/**
 * Pure mapping helper turning [StageLifecycleState] into presentation [GameplayScreenPhase].
 */
fun StageLifecycleState.toScreenPhase(): GameplayScreenPhase = when (this) {
  StageLifecycleState.NOT_STARTED,
  StageLifecycleState.LOADING,
  -> GameplayScreenPhase.LOADING
  StageLifecycleState.READY -> GameplayScreenPhase.READY
  StageLifecycleState.RUNNING -> GameplayScreenPhase.RUNNING
  StageLifecycleState.PAUSED -> GameplayScreenPhase.PAUSED
  StageLifecycleState.BOSS_ENCOUNTER -> GameplayScreenPhase.BOSS_ENCOUNTER
  StageLifecycleState.ACT_COMPLETED -> GameplayScreenPhase.ACT_COMPLETED
  StageLifecycleState.FAILED -> GameplayScreenPhase.FAILED
}

/**
 * Helper computing an attractive human-readable boss title from any boss ID.
 */
fun formatBossDisplayName(bossId: String): String = bossId
  .removePrefix("boss_")
  .split('_')
  .filter { it.isNotBlank() }
  .joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }
  .ifBlank { "Zone Boss" }

/**
 * Formats authoritative simulation seconds as compact `mm:ss` text for the HUD and summary.
 */
fun formatRunTime(seconds: Double): String {
  val totalSec = seconds.coerceAtLeast(0.0).toInt()
  val mins = totalSec / 60
  val secs = totalSec % 60
  return "%d:%02d".format(mins, secs)
}

/**
 * Computes a clean HUD snapshot directly from the authoritative [PlayableStageRuntime].
 */
fun buildGameplayHudSnapshot(
  runtime: PlayableStageRuntime,
  packedAtlasCharacterIds: Set<String>,
  landingSlotIndices: Set<Int> = emptySet(),
  contextualCue: GameplayContextualCue? = null,
): GameplayHudSnapshot {
  val stage = runtime.combat.stage
  val terrainSim = stage.terrainSim
  val progX = runtime.progressionX
  val levelLen = runtime.levelRuntime.lengthUnits.coerceAtLeast(1f)
  val progress = (progX / levelLen).coerceIn(0f, 1f)
  val baselineY = terrainSim.terrainWorld.surfaces.minOfOrNull { it.surfaceY } ?: 0f

  val charStates = List(terrainSim.squad.members.size) { slot ->
    val member = terrainSim.squad.members[slot]
    val survival = runtime.combat.survival.members[slot]
    val combat = runtime.combat.combatStates[slot]
    val profile = runtime.combat.combatRegistry.profileFor(member.characterId)
    GameplayAnimationResolver.toPresentationState(
      member = member,
      survival = survival,
      combat = combat,
      profile = profile,
      sharedProgressionX = progX,
      baselineGroundY = baselineY,
      lifecycleState = runtime.lifecycleState,
      isUsingPackedAtlas = member.characterId in packedAtlasCharacterIds,
      isLanding = slot in landingSlotIndices,
    )
  }

  val activeBoss = runtime.combat.activeBoss
  val bossHud = if (runtime.lifecycleState == StageLifecycleState.BOSS_ENCOUNTER && activeBoss != null) {
    GameplayBossHudState(
      encounterId = activeBoss.encounterId,
      bossId = activeBoss.bossId,
      displayName = formatBossDisplayName(activeBoss.bossId),
      currentHp = activeBoss.currentHp,
      maxHp = activeBoss.maxHp,
      phase = activeBoss.phase,
    )
  } else {
    null
  }

  val allCheckpoints = terrainSim.objectCatalog.checkpoints
  val activeCheckpoint = terrainSim.interactionState.activeCheckpoint
  val activeCpOrder = activeCheckpoint?.orderIndex ?: -1
  val checkpointsReached = allCheckpoints.count { it.orderIndex <= activeCpOrder }
  val cpLabel = activeCheckpoint?.let { "CP ${checkpointsReached.coerceAtLeast(1)}" }

  val encounterBoundaries = runtime.levelRuntime.encounterBoundaries
  val completedBossIds = stage.extendedState.completedBossEncounterIds
  val hasBossEncounter = encounterBoundaries.isNotEmpty()
  val bossDefeated = hasBossEncounter && encounterBoundaries.any { it.encounterId in completedBossIds }
  val hasUpcomingBoss = encounterBoundaries.any { it.encounterId !in completedBossIds && progX < it.arenaEndX }

  val landmarks = buildList {
    allCheckpoints.forEachIndexed { idx, cp ->
      add(
        StageLandmarkMarker(
          fraction = (cp.x / levelLen).coerceIn(0f, 1f),
          kind = StageLandmarkKind.CHECKPOINT,
          label = "CP ${idx + 1}",
        ),
      )
    }
    for (enc in encounterBoundaries) {
      add(
        StageLandmarkMarker(
          fraction = (enc.arenaStartX / levelLen).coerceIn(0f, 1f),
          kind = StageLandmarkKind.BOSS_ARENA,
          label = "Boss Arena",
        ),
      )
    }
    for (goal in stage.extendedCatalog.goalSignposts) {
      add(
        StageLandmarkMarker(
          fraction = (goal.x / levelLen).coerceIn(0f, 1f),
          kind = StageLandmarkKind.GOAL,
          label = "Goal Signpost",
        ),
      )
    }
  }.sortedBy { it.fraction }

  val objectiveLabel = when (runtime.lifecycleState) {
    StageLifecycleState.BOSS_ENCOUNTER -> "Defeat ${bossHud?.displayName ?: "Boss"}"
    StageLifecycleState.ACT_COMPLETED -> "Act Clear!"
    StageLifecycleState.FAILED -> "Squad Down"
    StageLifecycleState.READY -> "Tap Start to Run"
    StageLifecycleState.PAUSED -> "Paused"
    else -> when {
      bossHud != null -> "Defeat ${bossHud.displayName}"
      bossDefeated -> "Sprint to Goal!"
      hasUpcomingBoss -> "Reach Boss Arena"
      else -> "Reach Goal Signpost"
    }
  }

  val aliveCount = charStates.count { it.isAlive }
  val attackReady = charStates.any { it.isAlive && it.attackCooldownFraction <= 0.05f }

  val summary = if (runtime.lifecycleState == StageLifecycleState.ACT_COMPLETED ||
    runtime.lifecycleState == StageLifecycleState.FAILED
  ) {
    GameplayCompletionSummary(
      ringsHeld = runtime.ringsHeld,
      ringsEarned = runtime.rewardLedger.totalRingsEarned,
      experienceEarned = runtime.rewardLedger.totalExperienceEarned,
      enemiesDefeated = runtime.levelRuntime.defeatedEnemyCount,
      checkpointsReached = checkpointsReached,
      totalCheckpoints = allCheckpoints.size,
      bossDefeated = bossDefeated,
      clearTimeSeconds = runtime.simulatedSeconds,
      aliveSquadCount = aliveCount,
      totalSquadCount = charStates.size,
    )
  } else {
    null
  }

  val primaryGoal = stage.extendedCatalog.goalSignposts.lastOrNull()
  val resolvedNextLevelId = primaryGoal?.nextLevelId
  val isZoneComplete = runtime.lifecycleState == StageLifecycleState.ACT_COMPLETED && resolvedNextLevelId == null

  return GameplayHudSnapshot(
    levelId = runtime.levelRuntime.levelId,
    levelTitle = runtime.levelRuntime.displayName,
    stageProgressFraction = progress,
    progressionX = progX,
    levelLengthUnits = levelLen,
    ringsHeld = runtime.ringsHeld,
    totalRingsEarned = runtime.rewardLedger.totalRingsEarned,
    totalExperienceEarned = runtime.rewardLedger.totalExperienceEarned,
    checkpointLabel = cpLabel,
    objectiveLabel = objectiveLabel,
    isSpeedBoostActive = terrainSim.interactionState.isSpeedBoostActive,
    characters = charStates,
    boss = bossHud,
    failureReason = stage.failureReason,
    canRecoverAtCheckpoint = activeCheckpoint != null || progX > 0f,
    activeEnemyCount = runtime.combat.activeEnemies.size,
    defeatedEnemyCount = runtime.levelRuntime.defeatedEnemyCount,
    actLabel = "Act ${runtime.levelRuntime.actNumber.coerceAtLeast(1)}",
    landmarks = landmarks,
    contextualCue = contextualCue,
    elapsedSeconds = runtime.simulatedSeconds,
    checkpointsReached = checkpointsReached,
    totalCheckpoints = allCheckpoints.size,
    bossDefeated = bossDefeated,
    hasBossEncounter = hasBossEncounter,
    attackReady = attackReady,
    completionSummary = summary,
    zoneId = runtime.levelRuntime.zoneId,
    nextLevelId = resolvedNextLevelId,
    isZoneComplete = isZoneComplete,
  )
}
