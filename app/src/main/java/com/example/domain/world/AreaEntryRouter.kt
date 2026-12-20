package com.example.domain.world

/**
 * Typed runtime routing outcome returned by [AreaEntryRouter.resolveEntry].
 *
 * Ensures every Area type — whether attached directly to a Primary Zone or to one of its Sub-zones —
 * routes through a single authoritative entry contract:
 * - Implemented ACT Areas route directly into existing PlayableStageRuntime via [LaunchPlayableStage].
 * - Future Room-based, Puzzle, Interactive, and Challenge Areas have explicit typed contracts.
 * - PLANNED, PLACEHOLDER, LOCKED, or incomplete Areas return [Unavailable] honestly and never
 *   launch nonexistent gameplay.
 */
sealed interface AreaEntryRoute {
  val areaId: String
  val zoneId: String
  val subZoneId: String?

  data class LaunchPlayableStage(
    override val areaId: String,
    override val zoneId: String,
    val levelId: String,
    val actNumber: Int?,
    override val subZoneId: String? = null,
  ) : AreaEntryRoute

  data class EnterRoomExploration(
    override val areaId: String,
    override val zoneId: String,
    val entryRoomId: String,
    val rooms: List<MobiusRoomDefinition>,
    override val subZoneId: String? = null,
  ) : AreaEntryRoute

  data class LaunchPuzzleInstance(
    override val areaId: String,
    override val zoneId: String,
    val runtimeHandlerId: String,
    override val subZoneId: String? = null,
  ) : AreaEntryRoute

  data class EnterInteractionEnvironment(
    override val areaId: String,
    override val zoneId: String,
    val environmentId: String,
    val runtimeHandlerId: String,
    override val subZoneId: String? = null,
  ) : AreaEntryRoute

  data class LaunchChallengeInstance(
    override val areaId: String,
    override val zoneId: String,
    val runtimeHandlerId: String,
    override val subZoneId: String? = null,
  ) : AreaEntryRoute

  data class Unavailable(
    override val areaId: String,
    override val zoneId: String,
    val status: LocationImplementationStatus,
    val reason: String,
    override val subZoneId: String? = null,
  ) : AreaEntryRoute
}

/**
 * Result of transitioning between internal Rooms inside a single multi-room Area.
 * Retains the parent Area identity so internal Rooms never fragment into separate Zone Areas.
 */
sealed interface RoomNavigationResult {
  val areaId: String

  data class Moved(
    override val areaId: String,
    val fromRoomId: String,
    val toRoom: MobiusRoomDefinition,
  ) : RoomNavigationResult

  data class Rejected(
    override val areaId: String,
    val reason: String,
  ) : RoomNavigationResult
}

/**
 * Central, pure-Kotlin router translating a selected [ResolvedMobiusArea] into its runtime
 * experience contract and validating internal Room transitions within multi-room Areas.
 */
object AreaEntryRouter {

  fun resolveEntry(area: ResolvedMobiusArea): AreaEntryRoute {
    val def = area.definition

    if (!def.hasPlayableContent) {
      val reason = when (def.implementationStatus) {
        LocationImplementationStatus.PLANNED ->
          "${def.displayName} is planned for a future update and is not yet playable."
        LocationImplementationStatus.PLACEHOLDER ->
          "${def.displayName} is a future destination and is not yet implemented."
        else ->
          "${def.displayName} is currently unavailable."
      }
      return AreaEntryRoute.Unavailable(
        areaId = def.id,
        zoneId = def.parentZoneId,
        subZoneId = def.parentSubZoneId,
        status = def.implementationStatus,
        reason = reason,
      )
    }

    if (!area.isUnlocked) {
      val reason = when (val req = def.unlockRequirement) {
        is AreaUnlockRequirement.RequiresLevelCompleted ->
          "Complete the previous act to unlock ${def.displayName}."
        is AreaUnlockRequirement.RequiresAreaCompleted ->
          "Complete the prerequisite area to unlock ${def.displayName}."
        is AreaUnlockRequirement.RequiresZoneCompleted ->
          "Complete the prerequisite zone to unlock ${def.displayName}."
        is AreaUnlockRequirement.RequiresSubZoneCompleted ->
          "Complete the prerequisite sub-zone to unlock ${def.displayName}."
        is AreaUnlockRequirement.CustomRule -> req.summary
        AreaUnlockRequirement.AlwaysUnlocked ->
          "${def.displayName} is currently locked."
      }
      return AreaEntryRoute.Unavailable(
        areaId = def.id,
        zoneId = def.parentZoneId,
        subZoneId = def.parentSubZoneId,
        status = LocationImplementationStatus.LOCKED,
        reason = reason,
      )
    }

    return when (def.entryMode) {
      MobiusAreaEntryMode.SIDE_SCROLL_STAGE -> {
        val levelId = def.playableLevelId?.takeIf { it.isNotBlank() }
        if (levelId == null) {
          AreaEntryRoute.Unavailable(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            status = LocationImplementationStatus.PLANNED,
            reason = "${def.displayName} does not have a validated stage definition yet.",
          )
        } else {
          AreaEntryRoute.LaunchPlayableStage(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            levelId = levelId,
            actNumber = def.actNumber,
          )
        }
      }

      MobiusAreaEntryMode.ROOM_BASED_EXPLORATION -> {
        val entryRoom = area.activeRoomId?.let { def.roomById(it) } ?: def.entryRoom
        if (entryRoom == null) {
          AreaEntryRoute.Unavailable(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            status = LocationImplementationStatus.PLANNED,
            reason = "${def.displayName} has no implemented rooms yet.",
          )
        } else {
          AreaEntryRoute.EnterRoomExploration(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            entryRoomId = entryRoom.id,
            rooms = def.rooms.sortedBy { it.displayOrder },
          )
        }
      }

      MobiusAreaEntryMode.PUZZLE_INSTANCE -> {
        val handlerId = def.runtimeHandlerId?.takeIf { it.isNotBlank() }
        if (handlerId == null) {
          AreaEntryRoute.Unavailable(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            status = LocationImplementationStatus.PLANNED,
            reason = "${def.displayName} puzzle runtime is not yet implemented.",
          )
        } else {
          AreaEntryRoute.LaunchPuzzleInstance(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            runtimeHandlerId = handlerId,
          )
        }
      }

      MobiusAreaEntryMode.INTERACTION_ENVIRONMENT -> {
        val handlerId = def.runtimeHandlerId?.takeIf { it.isNotBlank() }
        val envId = def.environmentId?.takeIf { it.isNotBlank() }
        if (handlerId == null || envId == null) {
          AreaEntryRoute.Unavailable(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            status = LocationImplementationStatus.PLANNED,
            reason = "${def.displayName} interactive environment is not yet implemented.",
          )
        } else {
          AreaEntryRoute.EnterInteractionEnvironment(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            environmentId = envId,
            runtimeHandlerId = handlerId,
          )
        }
      }

      MobiusAreaEntryMode.CHALLENGE_INSTANCE -> {
        val handlerId = def.runtimeHandlerId?.takeIf { it.isNotBlank() }
        if (handlerId == null) {
          AreaEntryRoute.Unavailable(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            status = LocationImplementationStatus.PLANNED,
            reason = "${def.displayName} challenge runtime is not yet implemented.",
          )
        } else {
          AreaEntryRoute.LaunchChallengeInstance(
            areaId = def.id,
            zoneId = def.parentZoneId,
            subZoneId = def.parentSubZoneId,
            runtimeHandlerId = handlerId,
          )
        }
      }
    }
  }

  /**
   * Moves between connected Rooms inside a single parent Area while preserving the Area identity.
   */
  fun navigateBetweenRooms(
    area: MobiusAreaDefinition,
    currentRoomId: String,
    targetRoomId: String,
  ): RoomNavigationResult {
    val current = area.roomById(currentRoomId)
      ?: return RoomNavigationResult.Rejected(
        areaId = area.id,
        reason = "Room '$currentRoomId' does not belong to area '${area.id}'.",
      )
    val target = area.roomById(targetRoomId)
      ?: return RoomNavigationResult.Rejected(
        areaId = area.id,
        reason = "Target room '$targetRoomId' does not belong to area '${area.id}'.",
      )
    if (target.parentAreaId != area.id || current.parentAreaId != area.id) {
      return RoomNavigationResult.Rejected(
        areaId = area.id,
        reason = "Room navigation cannot cross parent area boundaries.",
      )
    }
    if (currentRoomId != targetRoomId && targetRoomId !in current.connectedRoomIds) {
      return RoomNavigationResult.Rejected(
        areaId = area.id,
        reason = "Room '${current.displayName}' is not directly connected to '${target.displayName}'.",
      )
    }
    return RoomNavigationResult.Moved(
      areaId = area.id,
      fromRoomId = currentRoomId,
      toRoom = target,
    )
  }
}
