package com.example.domain.progression

import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleAssignmentStatus
import com.example.domain.model.IdleBalanceConfig
import com.example.domain.model.IdleComputedOutput
import com.example.domain.model.IdleOperationRegion
import com.example.domain.model.IdleProductionCategory
import kotlin.math.roundToInt

sealed interface IdleAssignResult {
  data class Assigned(
    val updatedAssignment: IdleAssignmentState,
    val previousRegionId: String?,
  ) : IdleAssignResult

  data class Rejected(val reason: String) : IdleAssignResult
}

sealed interface IdleCollectionResult {
  data class Collected(
    val claimToken: String,
    val ringsGranted: Int,
    val shardsGranted: Int,
    val essenceColor: ChaosEmeraldColor,
    val essenceGranted: Int,
    val materialId: String?,
    val materialGranted: Int,
    val updatedAssignment: IdleAssignmentState,
  ) : IdleCollectionResult

  data class DuplicateBlocked(val claimToken: String) : IdleCollectionResult

  data class NothingToCollect(val reason: String) : IdleCollectionResult
}

/**
 * Pure Kotlin engine governing Phase 6B Idle Operations:
 * - Data-driven regional & character specialty balancing
 * - Offline accumulation from persisted timestamps with max-window caps
 * - Clock rollback / invalid timestamp safety
 * - Integer overflow protection
 * - Exactly-once collection idempotency
 */
object IdleOperationsEngine {

  fun safeAddNonNegative(current: Int, delta: Int, maxCap: Int = Int.MAX_VALUE): Int {
    val a = current.coerceAtLeast(0).toLong()
    val b = delta.coerceAtLeast(0).toLong()
    return (a + b).coerceIn(0L, maxCap.toLong()).toInt()
  }

  /**
   * Computes hourly rates + currently available uncollected yields at [nowMillis].
   * Notice [equippedItem] does NOT boost or duplicate idle yields unless
   * [balance.allowEquipmentIdleMultiplier] is explicitly enabled.
   */
  fun evaluateProduction(
    assignment: IdleAssignmentState?,
    character: HeroCharacter,
    nowMillis: Long,
    balance: IdleBalanceConfig = IdleOperationsCatalog.balanceConfig,
    equippedItem: HeldEquipmentItem? = null,
  ): IdleComputedOutput {
    val region = IdleOperationsCatalog.findRegion(assignment?.regionId)
    val profile = IdleOperationsCatalog.profileFor(character.id)
    val chosenEssence = assignment?.assignedEssenceColor ?: region?.primaryEssenceColor
      ?: character.affinity.preferredEssenceColor
      ?: ChaosEmeraldColor.GREEN

    if (assignment == null || !assignment.isAssigned || region == null || !character.isUnlocked) {
      val carryRings = (assignment?.accumulatedCarryRings ?: 0).coerceIn(0, balance.maxSingleClaimRings)
      val carryShards = (assignment?.accumulatedCarryShards ?: 0).coerceIn(0, balance.maxSingleClaimShards)
      val carryEssence = (assignment?.accumulatedCarryEssence ?: 0).coerceIn(0, balance.maxSingleClaimEssence)
      val hasCarry = carryRings > 0 || carryShards > 0 || carryEssence > 0
      return IdleComputedOutput(
        characterId = character.id,
        region = null,
        status = if (hasCarry) IdleAssignmentStatus.READY_TO_COLLECT else IdleAssignmentStatus.UNASSIGNED,
        essenceColor = chosenEssence,
        ringsPerHour = 0,
        shardsPerHour = 0,
        essencePerHour = 0f,
        uncollectedRings = carryRings,
        uncollectedShards = carryShards,
        uncollectedEssence = carryEssence,
        elapsedMillis = 0L,
        progressFraction = if (hasCarry) 1f else 0f,
        isAffinityBoostActive = false,
        isSpecialtyBoostActive = false,
        isMaxAccumulationReached = false,
        clockAnomalous = false,
        hasCollectableRewards = hasCarry,
        collectionEligible = hasCarry,
        effectiveRateLabel = "Unassigned · Assign a Sector to Begin",
      )
    }

    val levelFactorRings = 1f + (character.level - 1).coerceAtLeast(0) * balance.levelRingBonusPerLevel
    val levelFactorShards = 1f + (character.level - 1).coerceAtLeast(0) * balance.levelShardBonusPerLevel
    val levelFactorEssence = 1f + (character.level - 1).coerceAtLeast(0) * balance.levelEssenceBonusPerLevel

    val isAffinityMatch = !character.affinity.isPending &&
      character.affinity.preferredEssenceColor == chosenEssence
    val isSpecialtyMatch = assignment.category == profile.specialtyCategory

    val affinityEssenceMult = if (isAffinityMatch) balance.affinityEssenceMultiplier else 1.0f
    val affinityRingMult = if (isAffinityMatch) balance.affinityRingMultiplier else 1.0f
    val specialtyMult = if (isSpecialtyMatch) profile.specialtyBonusMultiplier else 1.0f

    // Equipment bonuses must NEVER silently multiply idle output unless explicitly opted in.
    val equipmentMult = if (balance.allowEquipmentIdleMultiplier && equippedItem != null) 1.0f else 1.0f

    val effectiveRingsPerHourFloat = (
      profile.baseRingsPerHour *
        levelFactorRings *
        region.ringOutputMultiplier *
        assignment.category.ringFocusMultiplier *
        affinityRingMult *
        specialtyMult *
        equipmentMult
      ).coerceAtLeast(1f)

    val effectiveShardsPerHourFloat = (
      profile.baseShardsPerHour *
        levelFactorShards *
        region.shardOutputMultiplier *
        assignment.category.shardFocusMultiplier *
        specialtyMult *
        equipmentMult
      ).coerceAtLeast(0.25f)

    val effectiveEssencePerHourFloat = (
      profile.baseEssencePerHour *
        levelFactorEssence *
        region.essenceOutputMultiplier *
        assignment.category.essenceFocusMultiplier *
        affinityEssenceMult *
        specialtyMult *
        equipmentMult
      ).coerceAtLeast(0.2f)

    // Clock rollback & invalid timestamp safety
    val lastAnchor = assignment.lastCollectedAtMillis
    val maxWindow = assignment.maxAccumulationMillis
      .coerceIn(60_000L, balance.maxAccumulationWindowMillis)
    val clockAnomalous = nowMillis <= 0L || lastAnchor <= 0L || nowMillis < lastAnchor
    val validElapsedMillis = if (clockAnomalous) {
      0L
    } else {
      (nowMillis - lastAnchor).coerceIn(0L, maxWindow)
    }

    val elapsedHours = validElapsedMillis.toDouble() / 3_600_000.0
    val earnedRingsLong = (elapsedHours * effectiveRingsPerHourFloat.toDouble()).toLong() +
      assignment.accumulatedCarryRings.coerceAtLeast(0).toLong()
    val earnedShardsLong = (elapsedHours * effectiveShardsPerHourFloat.toDouble()).toLong() +
      assignment.accumulatedCarryShards.coerceAtLeast(0).toLong()
    val earnedEssenceLong = (elapsedHours * effectiveEssencePerHourFloat.toDouble()).toLong() +
      assignment.accumulatedCarryEssence.coerceAtLeast(0).toLong()

    val clampedRings = earnedRingsLong.coerceIn(0L, balance.maxSingleClaimRings.toLong()).toInt()
    val clampedShards = earnedShardsLong.coerceIn(0L, balance.maxSingleClaimShards.toLong()).toInt()
    val clampedEssence = earnedEssenceLong.coerceIn(0L, balance.maxSingleClaimEssence.toLong()).toInt()

    val progress = (validElapsedMillis.toFloat() / maxWindow.toFloat()).coerceIn(0f, 1f)
    val hasRewards = clampedRings > 0 || clampedShards > 0 || clampedEssence > 0
    val isMaxed = validElapsedMillis >= maxWindow
    val status = when {
      isMaxed -> IdleAssignmentStatus.MAXED_CAP
      hasRewards -> IdleAssignmentStatus.READY_TO_COLLECT
      else -> IdleAssignmentStatus.PRODUCING
    }

    val ringsHrInt = effectiveRingsPerHourFloat.roundToInt().coerceAtLeast(1)
    val shardsHrInt = effectiveShardsPerHourFloat.roundToInt().coerceAtLeast(1)

    return IdleComputedOutput(
      characterId = character.id,
      region = region,
      status = status,
      essenceColor = chosenEssence,
      ringsPerHour = ringsHrInt,
      shardsPerHour = shardsHrInt,
      essencePerHour = effectiveEssencePerHourFloat,
      uncollectedRings = clampedRings,
      uncollectedShards = clampedShards,
      uncollectedEssence = clampedEssence,
      elapsedMillis = validElapsedMillis,
      progressFraction = progress,
      isAffinityBoostActive = isAffinityMatch,
      isSpecialtyBoostActive = isSpecialtyMatch,
      isMaxAccumulationReached = isMaxed,
      clockAnomalous = clockAnomalous,
      hasCollectableRewards = hasRewards,
      collectionEligible = hasRewards,
      effectiveRateLabel = "+$ringsHrInt Rings/hr · +$shardsHrInt Shards/hr · ${"%.2f".format(effectiveEssencePerHourFloat)} ${chosenEssence.shortLabel}/hr",
    )
  }

  /**
   * Assigns or switches an unlocked character to an approved operational region.
   *
   * - Rejects locked characters.
   * - Rejects invalid/unapproved/placeholder Planet Mobius destinations.
   * - Prevents incompatible duplicate simultaneous assignments if [allowReassignment] is false.
   * - Banks any valid accrued rewards into carry before switching so neither rewards nor timestamps are lost.
   */
  fun assignCharacter(
    character: HeroCharacter,
    currentAssignment: IdleAssignmentState?,
    regionId: String,
    category: IdleProductionCategory,
    essenceColor: ChaosEmeraldColor?,
    nowMillis: Long,
    allowReassignment: Boolean = true,
    balance: IdleBalanceConfig = IdleOperationsCatalog.balanceConfig,
  ): IdleAssignResult {
    if (!character.isUnlocked) {
      return IdleAssignResult.Rejected("${character.codeLabel} is locked and cannot be assigned to idle operations.")
    }
    if (!IdleOperationsCatalog.isApprovedOperationRegion(regionId)) {
      return IdleAssignResult.Rejected("Region '$regionId' is not an approved idle operation sector.")
    }
    val region = IdleOperationsCatalog.findRegion(regionId)
      ?: return IdleAssignResult.Rejected("Unknown idle region: $regionId.")

    if (!allowReassignment && currentAssignment != null && currentAssignment.isAssigned &&
      (currentAssignment.regionId != regionId || currentAssignment.category != category)
    ) {
      return IdleAssignResult.Rejected(
        "${character.codeLabel} is already assigned to ${currentAssignment.regionId}; reassign explicitly.",
      )
    }

    val chosenColor = essenceColor ?: region.primaryEssenceColor
    if (!region.supportsEssenceColor(chosenColor)) {
      return IdleAssignResult.Rejected(
        "${region.title} produces ${region.supportedEssenceColors.joinToString("/") { it.colorName }} Essence, not ${chosenColor.colorName}.",
      )
    }

    val safeNow = nowMillis.coerceAtLeast(1L)
    val prevOutput = if (currentAssignment != null && currentAssignment.isAssigned) {
      evaluateProduction(currentAssignment, character, safeNow, balance)
    } else null

    val updated = IdleAssignmentState(
      characterId = character.id,
      regionId = region.id,
      environmentId = region.linkedEnvironmentId,
      category = category,
      assignedEssenceColor = chosenColor,
      assignmentDurationMillis = region.defaultDurationHours * 3_600_000L,
      maxAccumulationMillis = balance.maxAccumulationWindowMillis,
      startedAtMillis = safeNow,
      lastCollectedAtMillis = safeNow,
      accumulatedCarryRings = (prevOutput?.uncollectedRings ?: currentAssignment?.accumulatedCarryRings ?: 0)
        .coerceIn(0, balance.maxSingleClaimRings),
      accumulatedCarryShards = (prevOutput?.uncollectedShards ?: currentAssignment?.accumulatedCarryShards ?: 0)
        .coerceIn(0, balance.maxSingleClaimShards),
      accumulatedCarryEssence = (prevOutput?.uncollectedEssence ?: currentAssignment?.accumulatedCarryEssence ?: 0)
        .coerceIn(0, balance.maxSingleClaimEssence),
      collectionNonce = currentAssignment?.collectionNonce ?: 0L,
      lastClaimToken = currentAssignment?.lastClaimToken,
      customModifierNote = IdleOperationsCatalog.profileFor(character.id).modifierNote,
    )
    return IdleAssignResult.Assigned(
      updatedAssignment = updated,
      previousRegionId = currentAssignment?.regionId,
    )
  }

  /**
   * Unassigns a character from active production while safely retaining any valid banked rewards
   * so uncollected items can still be claimed once without double-granting.
   */
  fun unassignCharacter(
    character: HeroCharacter,
    currentAssignment: IdleAssignmentState?,
    nowMillis: Long,
    balance: IdleBalanceConfig = IdleOperationsCatalog.balanceConfig,
  ): IdleAssignmentState {
    val safeNow = nowMillis.coerceAtLeast(1L)
    val output = evaluateProduction(currentAssignment, character, safeNow, balance)
    return IdleAssignmentState(
      characterId = character.id,
      regionId = null,
      environmentId = currentAssignment?.environmentId ?: "env_coast",
      category = currentAssignment?.category ?: IdleOperationsCatalog.profileFor(character.id).specialtyCategory,
      assignedEssenceColor = currentAssignment?.assignedEssenceColor ?: output.essenceColor,
      assignmentDurationMillis = currentAssignment?.assignmentDurationMillis ?: 4L * 3_600_000L,
      maxAccumulationMillis = balance.maxAccumulationWindowMillis,
      startedAtMillis = safeNow,
      lastCollectedAtMillis = safeNow,
      accumulatedCarryRings = output.uncollectedRings.coerceIn(0, balance.maxSingleClaimRings),
      accumulatedCarryShards = output.uncollectedShards.coerceIn(0, balance.maxSingleClaimShards),
      accumulatedCarryEssence = output.uncollectedEssence.coerceIn(0, balance.maxSingleClaimEssence),
      collectionNonce = currentAssignment?.collectionNonce ?: 0L,
      lastClaimToken = currentAssignment?.lastClaimToken,
    )
  }

  /**
   * Builds a deterministic claim token for idempotency checks.
   */
  fun buildClaimToken(assignment: IdleAssignmentState): String =
    "idle_${assignment.characterId}_${assignment.lastCollectedAtMillis}_${assignment.collectionNonce}"

  /**
   * Collects uncollected rewards from [assignment] cleanly once.
   * Prevents duplicate grants via [processedTokens] + monotonic [IdleAssignmentState.collectionNonce].
   */
  fun collectAssignment(
    character: HeroCharacter,
    assignment: IdleAssignmentState?,
    nowMillis: Long,
    processedTokens: Set<String> = emptySet(),
    balance: IdleBalanceConfig = IdleOperationsCatalog.balanceConfig,
  ): IdleCollectionResult {
    if (assignment == null) {
      return IdleCollectionResult.NothingToCollect("No idle assignment exists for ${character.codeLabel}.")
    }
    val claimToken = buildClaimToken(assignment)
    if (claimToken in processedTokens || assignment.lastClaimToken == claimToken) {
      return IdleCollectionResult.DuplicateBlocked(claimToken)
    }
    val computed = evaluateProduction(assignment, character, nowMillis, balance)
    if (!computed.hasCollectableRewards) {
      return IdleCollectionResult.NothingToCollect("No idle rewards ready to collect yet.")
    }

    val safeNow = nowMillis.coerceAtLeast(assignment.lastCollectedAtMillis.coerceAtLeast(1L))
    val region = computed.region
    val materialId = region?.rewardMaterialId
    val materialQty = if (materialId != null && (computed.uncollectedShards > 0 || computed.uncollectedEssence > 0 || computed.uncollectedRings >= 25)) {
      region.rewardMaterialQuantity.coerceIn(0, balance.maxSingleClaimMaterial)
    } else 0

    val updatedAssignment = assignment.copy(
      lastCollectedAtMillis = safeNow,
      accumulatedCarryRings = 0,
      accumulatedCarryShards = 0,
      accumulatedCarryEssence = 0,
      collectionNonce = assignment.collectionNonce + 1L,
      lastClaimToken = claimToken,
    )
    return IdleCollectionResult.Collected(
      claimToken = claimToken,
      ringsGranted = computed.uncollectedRings.coerceIn(0, balance.maxSingleClaimRings),
      shardsGranted = computed.uncollectedShards.coerceIn(0, balance.maxSingleClaimShards),
      essenceColor = computed.essenceColor,
      essenceGranted = computed.uncollectedEssence.coerceIn(0, balance.maxSingleClaimEssence),
      materialId = materialId,
      materialGranted = materialQty,
      updatedAssignment = updatedAssignment,
    )
  }
}
