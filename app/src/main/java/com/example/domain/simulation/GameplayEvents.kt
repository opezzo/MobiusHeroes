package com.example.domain.simulation

/**
 * Coarse category for unified gameplay events emitted by [PlayableStageRuntime].
 */
enum class GameplayEventCategory {
  LIFECYCLE,
  MOVEMENT,
  ABILITY,
  COMBAT,
  ENEMY,
  BOSS,
  SURVIVAL,
  INTERACTION,
  PROGRESSION,
  REWARD,
}

/**
 * Unified, pure-Kotlin gameplay event hierarchy covering every subsystem in Mobius Heroes.
 * Ordered deterministically by [SequencedGameplayEvent.sequenceNumber] and guarded against
 * duplicate emission via [SequencedGameplayEvent.dedupKey].
 */
sealed interface GameplayEvent {
  val category: GameplayEventCategory

  // Lifecycle
  data class StageLifecycleChanged(
    val previousState: StageLifecycleState,
    val newState: StageLifecycleState,
    val event: StageLifecycleEvent,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.LIFECYCLE
  }

  data class StageLoadFailed(
    val requestedLevelId: String,
    val reason: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.LIFECYCLE
  }

  // Movement & Landing
  data class CharacterMovementChanged(
    val slotIndex: Int,
    val characterId: String,
    val fromState: CharacterMovementState,
    val toState: CharacterMovementState,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.MOVEMENT
  }

  data class CharacterLanded(
    val slotIndex: Int,
    val characterId: String,
    val surfaceIds: List<String>,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.MOVEMENT
  }

  data class CharacterSteppedOffEdge(
    val slotIndex: Int,
    val characterId: String,
    val surfaceIds: List<String>,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.MOVEMENT
  }

  // Aerial Abilities
  data class AerialAbilityActivated(
    val slotIndex: Int,
    val characterId: String,
    val abilityId: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.ABILITY
  }

  data class AerialAbilityEnded(
    val slotIndex: Int,
    val characterId: String,
    val reason: AerialAbilityTerminationReason,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.ABILITY
  }

  // Enemy lifecycle
  data class EnemySpawned(
    val enemyId: String,
    val archetypeId: String,
    val worldX: Float,
    val worldY: Float,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.ENEMY
  }

  data class EnemyDeactivated(
    val enemyId: String,
    val reason: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.ENEMY
  }

  data class EnemyDefeated(
    val enemyId: String,
    val archetypeId: String,
    val defeatedBySlotIndex: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.ENEMY
  }

  // Combat & Attacks
  data class AttackStarted(
    val slotIndex: Int,
    val characterId: String,
    val attackSequence: Long,
    val whileAirborne: Boolean,
    val whileAbilityActive: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.COMBAT
  }

  data class AttackInterrupted(
    val slotIndex: Int,
    val characterId: String,
    val reason: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.COMBAT
  }

  data class DamageDealtToEnemy(
    val slotIndex: Int,
    val characterId: String,
    val enemyId: String,
    val damageApplied: Int,
    val remainingHp: Int,
    val defeated: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.COMBAT
  }

  data class DamageDealtToBoss(
    val slotIndex: Int,
    val characterId: String,
    val bossEncounterId: String,
    val damageApplied: Int,
    val remainingHp: Int,
    val wasVulnerableWindow: Boolean,
    val defeated: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.COMBAT
  }

  // Survival & Rings
  data class CharacterDamaged(
    val slotIndex: Int,
    val characterId: String,
    val sourceId: String,
    val hpLost: Int,
    val ringsLost: Int,
    val remainingHp: Int,
    val defeated: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.SURVIVAL
  }

  data class CharacterHealed(
    val slotIndex: Int,
    val characterId: String,
    val amountHealed: Int,
    val currentHp: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.SURVIVAL
  }

  data class CharacterDefeated(
    val slotIndex: Int,
    val characterId: String,
    val sourceId: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.SURVIVAL
  }

  data class CharacterRevived(
    val slotIndex: Int,
    val characterId: String,
    val restoredHp: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.SURVIVAL
  }

  data class RingCollected(
    val slotIndex: Int,
    val characterId: String,
    val ringId: String,
    val countAdded: Int,
    val totalRingsHeld: Int,
    val wasScatteredRecovery: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.SURVIVAL
  }

  data class RingsScattered(
    val slotIndex: Int,
    val characterId: String,
    val scatteredCount: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.SURVIVAL
  }

  // World & Hazard Interactions
  data class LaunchDeviceActivated(
    val slotIndex: Int,
    val characterId: String,
    val deviceId: String,
    val kind: LaunchDeviceKind,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class SpeedBoosterActivated(
    val slotIndex: Int,
    val characterId: String,
    val boosterId: String,
    val speedMultiplier: Float,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class HazardHit(
    val slotIndex: Int,
    val characterId: String,
    val hazardId: String,
    val damageApplied: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class CollectibleClaimed(
    val slotIndex: Int,
    val characterId: String,
    val collectibleId: String,
    val itemKind: String,
    val value: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class BreakableWallInteracted(
    val slotIndex: Int,
    val characterId: String,
    val wallId: String,
    val wasBroken: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class ZipRailInteracted(
    val slotIndex: Int,
    val characterId: String,
    val railId: String,
    val eventKind: ZipRailEventKind,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class FallingRockPhaseChanged(
    val rockId: String,
    val phase: FallingRockPhase,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  data class PitFall(
    val slotIndex: Int,
    val characterId: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.INTERACTION
  }

  // Boss Encounters
  data class BossEncounterEntered(
    val encounterId: String,
    val bossId: String,
    val arenaStartX: Float,
    val arenaEndX: Float,
    val triggeringSlotIndex: Int,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.BOSS
  }

  data class BossPhaseChanged(
    val encounterId: String,
    val bossId: String,
    val newPhase: BossCombatPhase,
    val activePatternId: String?,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.BOSS
  }

  data class BossEncounterCompleted(
    val encounterId: String,
    val bossId: String,
    val isActFinale: Boolean,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.BOSS
  }

  // Progression & Checkpoints
  data class CheckpointActivated(
    val checkpointId: String,
    val orderIndex: Int,
    val triggeringSlotIndex: Int,
    val respawnProgressionX: Float,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.PROGRESSION
  }

  data class CheckpointRecovered(
    val checkpointId: String?,
    val restoredProgressionX: Float,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.PROGRESSION
  }

  data class ActCompleted(
    val result: ActCompletionResult,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.PROGRESSION
  }

  data class SquadFailure(
    val reason: String,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.PROGRESSION
  }

  // Rewards & XP
  data class RewardGranted(
    val reward: GameplayRewardEvent,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.REWARD
  }

  data class XpAwarded(
    val xpEvent: XpProgressionEvent,
  ) : GameplayEvent {
    override val category: GameplayEventCategory get() = GameplayEventCategory.REWARD
  }
}

/**
 * Deterministically sequenced wrapper around a [GameplayEvent].
 * [dedupKey] prevents duplicate processing of one-shot or repeated events within a session.
 */
data class SequencedGameplayEvent(
  val sequenceNumber: Long,
  val simulatedSeconds: Double,
  val dedupKey: String,
  val event: GameplayEvent,
)

/**
 * Configuration bounds guarding against runaway event queues in long or stalled sessions.
 */
data class GameplayEventQueueConfig(
  val maxEventsPerAdvance: Int = DEFAULT_MAX_EVENTS_PER_ADVANCE,
  val maxRetainedEvents: Int = DEFAULT_MAX_RETAINED_EVENTS,
  val maxTrackedDedupKeys: Int = DEFAULT_MAX_TRACKED_DEDUP_KEYS,
) {
  init {
    require(maxEventsPerAdvance > 0) { "maxEventsPerAdvance must be > 0." }
    require(maxRetainedEvents > 0) { "maxRetainedEvents must be > 0." }
    require(maxTrackedDedupKeys > 0) { "maxTrackedDedupKeys must be > 0." }
  }

  companion object {
    const val DEFAULT_MAX_EVENTS_PER_ADVANCE: Int = 256
    const val DEFAULT_MAX_RETAINED_EVENTS: Int = 512
    const val DEFAULT_MAX_TRACKED_DEDUP_KEYS: Int = 2048
  }
}

/**
 * Deterministic, bounded event collector ensuring strictly increasing sequence numbers,
 * one-shot duplicate protection, and safe truncation when runaway spikes occur.
 */
class GameplayEventEmitter(
  initialSequence: Long,
  private val simulatedSeconds: Double,
  private val config: GameplayEventQueueConfig,
  existingOneShotKeys: Set<String>,
) {
  private var nextSeq: Long = initialSequence
  private val emitted = mutableListOf<SequencedGameplayEvent>()
  private val seenInAdvance = mutableSetOf<String>()
  private val oneShotKeys = LinkedHashSet(existingOneShotKeys)
  var droppedCount: Int = 0
    private set

  fun emit(
    event: GameplayEvent,
    dedupKey: String,
    isOneShot: Boolean = false,
  ) {
    if (dedupKey in seenInAdvance) return
    if (isOneShot && dedupKey in oneShotKeys) return

    if (emitted.size >= config.maxEventsPerAdvance) {
      droppedCount += 1
      return
    }

    nextSeq += 1L
    seenInAdvance.add(dedupKey)
    if (isOneShot) {
      oneShotKeys.add(dedupKey)
      while (oneShotKeys.size > config.maxTrackedDedupKeys) {
        val iterator = oneShotKeys.iterator()
        if (iterator.hasNext()) {
          iterator.next()
          iterator.remove()
        }
      }
    }
    emitted.add(
      SequencedGameplayEvent(
        sequenceNumber = nextSeq,
        simulatedSeconds = simulatedSeconds,
        dedupKey = dedupKey,
        event = event,
      ),
    )
  }

  fun currentSequence(): Long = nextSeq

  fun events(): List<SequencedGameplayEvent> = emitted.toList()

  fun oneShotDedupKeys(): Set<String> = oneShotKeys.toSet()
}
