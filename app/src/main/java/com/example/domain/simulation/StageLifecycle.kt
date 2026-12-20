package com.example.domain.simulation

/**
 * Deterministic high-level lifecycle states for a playable Mobius Heroes stage (Zone + Act).
 * Pure Kotlin — completely decoupled from Android Activity, Fragment, or Compose lifecycles.
 */
enum class StageLifecycleState {
  NOT_STARTED,
  LOADING,
  READY,
  RUNNING,
  PAUSED,
  BOSS_ENCOUNTER,
  ACT_COMPLETED,
  FAILED,
}

/**
 * Explicit events driving [StageLifecycleMachine] transitions.
 */
enum class StageLifecycleEvent {
  BEGIN_LOAD,
  LOAD_SUCCEEDED,
  LOAD_FAILED,
  START,
  PAUSE,
  RESUME,
  ENTER_BOSS_ENCOUNTER,
  COMPLETE_BOSS_ENCOUNTER,
  COMPLETE_ACT,
  FAIL,
  RESTART,
  PREPARE_NEXT_ACT,
}

/**
 * Explicit result returned after attempting a transition in [StageLifecycleMachine].
 */
sealed interface StageLifecycleTransitionResult {
  val currentState: StageLifecycleState

  data class Transitioned(
    val previousState: StageLifecycleState,
    override val currentState: StageLifecycleState,
    val event: StageLifecycleEvent,
  ) : StageLifecycleTransitionResult

  data class Rejected(
    override val currentState: StageLifecycleState,
    val event: StageLifecycleEvent,
    val reason: String,
  ) : StageLifecycleTransitionResult
}

/**
 * Deterministic state machine enforcing every legal transition across all 8 [StageLifecycleState]s.
 *
 * Valid transitions:
 * - `NOT_STARTED`    + `BEGIN_LOAD`              -> `LOADING`
 * - `NOT_STARTED`    + `LOAD_SUCCEEDED`          -> `READY`
 * - `LOADING`        + `LOAD_SUCCEEDED`          -> `READY`
 * - `LOADING`        + `LOAD_FAILED`             -> `FAILED`
 * - `LOADING`        + `FAIL`                    -> `FAILED`
 * - `READY`          + `START`                   -> `RUNNING`
 * - `READY`          + `BEGIN_LOAD`              -> `LOADING`
 * - `READY`          + `RESTART`                 -> `RUNNING`
 * - `READY`          + `FAIL`                    -> `FAILED`
 * - `RUNNING`        + `PAUSE`                   -> `PAUSED`
 * - `RUNNING`        + `ENTER_BOSS_ENCOUNTER`    -> `BOSS_ENCOUNTER`
 * - `RUNNING`        + `COMPLETE_ACT`            -> `ACT_COMPLETED`
 * - `RUNNING`        + `FAIL`                    -> `FAILED`
 * - `RUNNING`        + `RESTART`                 -> `RUNNING`
 * - `PAUSED`         + `RESUME`                  -> `RUNNING`
 * - `PAUSED`         + `RESTART`                 -> `RUNNING`
 * - `PAUSED`         + `FAIL`                    -> `FAILED`
 * - `PAUSED`         + `BEGIN_LOAD`              -> `LOADING`
 * - `BOSS_ENCOUNTER` + `PAUSE`                   -> `PAUSED`
 * - `BOSS_ENCOUNTER` + `COMPLETE_BOSS_ENCOUNTER` -> `RUNNING`
 * - `BOSS_ENCOUNTER` + `COMPLETE_ACT`            -> `ACT_COMPLETED`
 * - `BOSS_ENCOUNTER` + `FAIL`                    -> `FAILED`
 * - `BOSS_ENCOUNTER` + `RESTART`                 -> `RUNNING`
 * - `ACT_COMPLETED`  + `PREPARE_NEXT_ACT`        -> `LOADING`
 * - `ACT_COMPLETED`  + `RESTART`                 -> `RUNNING`
 * - `FAILED`         + `RESTART`                 -> `RUNNING`
 * - `FAILED`         + `BEGIN_LOAD`              -> `LOADING`
 *
 * Every other combination is explicitly rejected without altering state.
 */
object StageLifecycleMachine {

  fun transition(
    current: StageLifecycleState,
    event: StageLifecycleEvent,
  ): StageLifecycleTransitionResult {
    val next = when (current) {
      StageLifecycleState.NOT_STARTED -> when (event) {
        StageLifecycleEvent.BEGIN_LOAD -> StageLifecycleState.LOADING
        StageLifecycleEvent.LOAD_SUCCEEDED -> StageLifecycleState.READY
        else -> null
      }

      StageLifecycleState.LOADING -> when (event) {
        StageLifecycleEvent.LOAD_SUCCEEDED -> StageLifecycleState.READY
        StageLifecycleEvent.LOAD_FAILED,
        StageLifecycleEvent.FAIL,
        -> StageLifecycleState.FAILED
        else -> null
      }

      StageLifecycleState.READY -> when (event) {
        StageLifecycleEvent.START,
        StageLifecycleEvent.RESTART,
        -> StageLifecycleState.RUNNING
        StageLifecycleEvent.BEGIN_LOAD -> StageLifecycleState.LOADING
        StageLifecycleEvent.FAIL -> StageLifecycleState.FAILED
        else -> null
      }

      StageLifecycleState.RUNNING -> when (event) {
        StageLifecycleEvent.PAUSE -> StageLifecycleState.PAUSED
        StageLifecycleEvent.ENTER_BOSS_ENCOUNTER -> StageLifecycleState.BOSS_ENCOUNTER
        StageLifecycleEvent.COMPLETE_ACT -> StageLifecycleState.ACT_COMPLETED
        StageLifecycleEvent.FAIL -> StageLifecycleState.FAILED
        StageLifecycleEvent.RESTART -> StageLifecycleState.RUNNING
        else -> null
      }

      StageLifecycleState.PAUSED -> when (event) {
        StageLifecycleEvent.RESUME,
        StageLifecycleEvent.RESTART,
        -> StageLifecycleState.RUNNING
        StageLifecycleEvent.FAIL -> StageLifecycleState.FAILED
        StageLifecycleEvent.BEGIN_LOAD -> StageLifecycleState.LOADING
        else -> null
      }

      StageLifecycleState.BOSS_ENCOUNTER -> when (event) {
        StageLifecycleEvent.PAUSE -> StageLifecycleState.PAUSED
        StageLifecycleEvent.COMPLETE_BOSS_ENCOUNTER,
        StageLifecycleEvent.RESTART,
        -> StageLifecycleState.RUNNING
        StageLifecycleEvent.COMPLETE_ACT -> StageLifecycleState.ACT_COMPLETED
        StageLifecycleEvent.FAIL -> StageLifecycleState.FAILED
        else -> null
      }

      StageLifecycleState.ACT_COMPLETED -> when (event) {
        StageLifecycleEvent.PREPARE_NEXT_ACT -> StageLifecycleState.LOADING
        StageLifecycleEvent.RESTART -> StageLifecycleState.RUNNING
        else -> null
      }

      StageLifecycleState.FAILED -> when (event) {
        StageLifecycleEvent.RESTART -> StageLifecycleState.RUNNING
        StageLifecycleEvent.BEGIN_LOAD -> StageLifecycleState.LOADING
        else -> null
      }
    }

    return if (next != null) {
      StageLifecycleTransitionResult.Transitioned(
        previousState = current,
        currentState = next,
        event = event,
      )
    } else {
      StageLifecycleTransitionResult.Rejected(
        currentState = current,
        event = event,
        reason = "Cannot apply $event while stage lifecycle is $current.",
      )
    }
  }
}

/**
 * Permanent cross-act progression preserved across stage transitions and checkpoint recoveries.
 */
data class PermanentProgressionState(
  val completedLevelIds: Set<String> = emptySet(),
  val collectedRewardTotals: Map<String, Int> = emptyMap(),
  val earnedRewardTags: Set<String> = emptySet(),
  val completedBossEncounterIds: Set<String> = emptySet(),
  val highestActNumberByZone: Map<String, Int> = emptyMap(),
) {
  fun recordRewards(rewards: Map<String, Int>): PermanentProgressionState {
    if (rewards.isEmpty()) return this
    val merged = collectedRewardTotals.toMutableMap()
    rewards.forEach { (kind, amount) ->
      if (amount > 0) {
        merged[kind] = (merged[kind] ?: 0) + amount
      }
    }
    return copy(collectedRewardTotals = merged.toMap())
  }

  fun recordStageCompletion(result: ActCompletionResult): PermanentProgressionState {
    val withRewards = recordRewards(result.stageCompletionRewardsApplied)
    val nextTags = if (result.completionRewardTag != null) {
      withRewards.earnedRewardTags + result.completionRewardTag
    } else {
      withRewards.earnedRewardTags
    }
    val nextZoneActs = withRewards.highestActNumberByZone.toMutableMap()
    val prevAct = nextZoneActs[result.zoneId] ?: 0
    if (result.actNumber > prevAct) {
      nextZoneActs[result.zoneId] = result.actNumber
    }
    return withRewards.copy(
      completedLevelIds = withRewards.completedLevelIds + result.levelId,
      earnedRewardTags = nextTags,
      completedBossEncounterIds = withRewards.completedBossEncounterIds + result.completedBossEncounterIds,
      highestActNumberByZone = nextZoneActs.toMap(),
    )
  }
}

/**
 * Explicit outcome recorded exactly once when a stage reaches [StageLifecycleState.ACT_COMPLETED].
 */
data class ActCompletionResult(
  val levelId: String,
  val zoneId: String,
  val actId: String,
  val actNumber: Int,
  val goalId: String,
  val nextLevelId: String?,
  val completionRewardTag: String?,
  val collectedItemTotals: Map<String, Int>,
  val totalCollectiblesClaimed: Int,
  val stageCompletionRewardsApplied: Map<String, Int>,
  val lastCheckpoint: CheckpointSnapshot?,
  val completedBossEncounterIds: Set<String>,
  val finalProgressionX: Float,
  val totalSimulatedSeconds: Double,
)

/**
 * Active or completed boss encounter state integrated with stage lifecycle.
 * Boss combat AI and artwork are intentionally outside Phase 3E scope.
 */
data class BossEncounterState(
  val encounterId: String,
  val bossId: String,
  val arenaStartX: Float,
  val arenaEndX: Float,
  val cameraPreset: String?,
  val isActFinale: Boolean,
  val enteredAtSimulatedSeconds: Double,
  val formationRestored: Boolean,
  val isDefeated: Boolean = false,
) {
  init {
    require(encounterId.isNotBlank()) { "encounterId must not be blank." }
    require(bossId.isNotBlank()) { "bossId must not be blank." }
    require(arenaStartX.isFinite() && arenaEndX.isFinite() && arenaStartX < arenaEndX) {
      "BossEncounterState requires finite arenaStartX ($arenaStartX) < arenaEndX ($arenaEndX)."
    }
  }
}

data class BossEncounterEnteredEvent(
  val encounterId: String,
  val bossId: String,
  val arenaStartX: Float,
  val arenaEndX: Float,
  val triggeringSlotIndex: Int,
)

data class BossEncounterCompletedEvent(
  val encounterId: String,
  val bossId: String,
  val isActFinale: Boolean,
  val bonusRewardsApplied: Map<String, Int>,
)

/**
 * Deterministic request to load and transition to the next Act.
 */
data class ActTransitionRequest(
  val fromLevelId: String,
  val nextLevelId: String,
  val permanentProgression: PermanentProgressionState,
)

/**
 * Explicit outcome of loading and validating the next Act via Phase 2's `LevelRepository`.
 */
sealed interface ActTransitionResult {
  val preservedProgression: PermanentProgressionState

  data class Success(
    val nextStageState: StageSimulationState,
    val loadedLevelId: String,
    val validationWarningCount: Int,
    override val preservedProgression: PermanentProgressionState,
  ) : ActTransitionResult

  data class Failure(
    val requestedLevelId: String,
    val reason: String,
    val previousStageState: StageSimulationState,
    override val preservedProgression: PermanentProgressionState,
  ) : ActTransitionResult
}
