package com.example.domain.jewelry

import kotlin.random.Random

sealed interface OldKingdomFirstClearRewardResult {
  /**
   * First successful completion generated and persisted a brand-new randomized Ancient Chaos Jewelry item.
   */
  data class NewlyGranted(
    val rewardItem: ChaosJewelryItem,
    val updatedRewardState: OldKingdomTempleRewardState,
    val updatedJewelryInventory: List<ChaosJewelryItem>,
  ) : OldKingdomFirstClearRewardResult

  /**
   * First-clear reward was already claimed (reopen, reload, replay, or repeated completion callback).
   * Returns the EXACT previously generated & persisted item without rerolling or duplicating.
   */
  data class AlreadyClaimed(
    val existingRewardItem: ChaosJewelryItem?,
    val currentRewardState: OldKingdomTempleRewardState,
  ) : OldKingdomFirstClearRewardResult
}

/**
 * Idempotent reward transaction engine for the planned Old Kingdom — Final Temple Puzzle.
 *
 * Rules enforced:
 * - First successful completion awards ONE randomized [ChaosJewelryRarity.ANCIENT] Chaos Jewelry item.
 * - Any of the five jewelry types (Earrings, Rings, Bracelets, Necklaces, Circlets) can be rolled
 *   — never a predetermined bracelet or fixed item.
 * - Randomizes jewelry type, Emerald alignment, eligible Ancient Chaos Move, two valid passive affixes,
 *   and individual affix unlock levels (Slot 1: 2..9, Slot 2: 10..17).
 * - Strictly idempotent: reopening the reward screen, reloading saves, replaying the temple,
 *   or firing duplicate completion callbacks returns the exact persisted reward item with zero rerolling.
 */
object OldKingdomRewardEngine {

  const val FINAL_TEMPLE_PUZZLE_ID: String = "old_kingdom_final_temple_puzzle"
  const val FINAL_TEMPLE_REWARD_SOURCE: String = "Old Kingdom — Final Temple Puzzle (First Clear)"

  fun claimFinalTempleFirstClearReward(
    currentRewardState: OldKingdomTempleRewardState,
    currentJewelryInventory: List<ChaosJewelryItem>,
    nowEpochMillis: Long = System.currentTimeMillis(),
    transactionId: String = "tx_old_kingdom_first_clear_$nowEpochMillis",
    random: Random = Random.Default,
  ): OldKingdomFirstClearRewardResult {
    // Idempotency guard: if already claimed OR reward item already recorded, NEVER reroll or duplicate!
    if (currentRewardState.isFirstClearClaimed || currentRewardState.firstClearRewardItemId != null) {
      val existingItem = currentRewardState.firstClearRewardItemId?.let { id ->
        currentJewelryInventory.firstOrNull { it.id == id }
      }
      return OldKingdomFirstClearRewardResult.AlreadyClaimed(
        existingRewardItem = existingItem,
        currentRewardState = currentRewardState,
      )
    }

    val generatedAncientItem = ChaosJewelryGenerator.generateItem(
      rarity = ChaosJewelryRarity.ANCIENT,
      acquisitionSource = FINAL_TEMPLE_REWARD_SOURCE,
      forcedType = null, // All 5 jewelry types eligible
      forcedAlignment = null, // All 7 Emerald alignments eligible
      forcedMoveId = null,
      initialLevel = ChaosJewelryItem.MIN_LEVEL,
      createdEpochMillis = nowEpochMillis,
      isEnemyOnly = false,
      random = random,
    )

    val nextState = OldKingdomTempleRewardState(
      isFirstClearClaimed = true,
      firstClearClaimedEpochMillis = nowEpochMillis,
      firstClearRewardItemId = generatedAncientItem.id,
      rewardClaimTransactionId = transactionId,
    )

    return OldKingdomFirstClearRewardResult.NewlyGranted(
      rewardItem = generatedAncientItem,
      updatedRewardState = nextState,
      updatedJewelryInventory = currentJewelryInventory + generatedAncientItem,
    )
  }

  /**
   * Resolves the persisted first-clear treasure for reopening the reward screen cleanly without rerolling.
   */
  fun resolvePersistedFirstClearReward(
    rewardState: OldKingdomTempleRewardState,
    jewelryInventory: List<ChaosJewelryItem>,
  ): ChaosJewelryItem? {
    if (!rewardState.isFirstClearClaimed) return null
    val itemId = rewardState.firstClearRewardItemId ?: return null
    return jewelryInventory.firstOrNull { it.id == itemId }
  }
}
