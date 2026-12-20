package com.example.domain.simulation

import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelDimensions

/**
 * Per-slot terrain and movement summary emitted for one [TerrainSquadSimulationState.advance] call.
 */
data class TerrainMemberStepReport(
  val slotIndex: Int,
  val characterId: String,
  val supportingSurfaceId: String?,
  val slopeSample: SlopeSurfaceSample? = null,
  val landedSurfaceIds: List<String> = emptyList(),
  val steppedOffSurfaceIds: List<String> = emptyList(),
  val transitions: List<MovementStateTransition> = emptyList(),
  val reachedApex: Boolean = false,
  val landed: Boolean = false,
  val abilityTerminations: List<AerialAbilityTerminationReason> = emptyList(),
  val rejoinStatus: FormationRejoinStatus,
)

/**
 * Result of routing a [TouchEvent] into [TerrainSquadSimulationState].
 */
data class TerrainSquadTouchResult(
  val state: TerrainSquadSimulationState,
  val squadTouch: SquadTouchResult,
)

/**
 * Result of advancing [TerrainSquadSimulationState] by an explicit elapsed duration.
 */
data class TerrainSquadTickResult(
  val state: TerrainSquadSimulationState,
  val foundationTick: SimulationTickResult,
  val emittedCommands: List<TraversalGestureCommand> = emptyList(),
  val jumpOutcomes: List<SquadMemberJumpOutcome> = emptyList(),
  val abilityOutcomes: List<SquadMemberAbilityOutcome> = emptyList(),
  val memberReports: List<TerrainMemberStepReport>,
  val wallCollisions: List<WallCollisionEvent> = emptyList(),
  val launchEvents: List<LaunchDeviceActivationEvent> = emptyList(),
  val boosterEvents: List<SpeedBoosterActivationEvent> = emptyList(),
  val hazardEvents: List<HazardHitEvent> = emptyList(),
  val collectibleEvents: List<CollectibleClaimEvent> = emptyList(),
  val checkpointEvents: List<CheckpointActivationEvent> = emptyList(),
  val pitFallEvents: List<PitFallEvent> = emptyList(),
  val recoveryEvent: SquadRecoveryEvent? = null,
)

/**
 * Result of dispatching a lifecycle event to [TerrainSquadSimulationState].
 */
data class TerrainSquadLifecycleResult(
  val state: TerrainSquadSimulationState,
  val commandResult: SimulationCommandResult,
) {
  val accepted: Boolean get() = commandResult.accepted
}

/**
 * Pure-Kotlin fixed-timestep coordinator integrating:
 * - Phase 3A [SimulationFoundationState] (fixed-timestep clock, forward-only auto-scroll, lifecycle)
 * - Phase 3B-1/3B-2 [SquadTraversalSimulationState] (3-character squad, gestures, jump physics, aerial abilities)
 * - Phase 3C [TerrainCollisionWorld] (flat ground, platform tops, bridges, gaps, edges)
 * - Phase 3D slopes, solid vertical walls, bottom-pit recovery, launch devices (springs/dash rings),
 *   speed boosters, hazards, collectibles, and checkpoints via [WorldInteractionEngine].
 */
data class TerrainSquadSimulationState(
  val squad: SquadTraversalSimulationState,
  val terrainWorld: TerrainCollisionWorld,
  val supportingSurfaceIds: List<String?>,
  val extensions: WorldInteractionExtensionRegistry = WorldInteractionExtensionRegistry(),
  val objectCatalog: WorldInteractiveObjectCatalog = WorldInteractiveObjectCatalog(),
  val interactionState: WorldInteractionState = WorldInteractionState(),
  val boundaryConfig: WorldBoundaryConfig = WorldBoundaryConfig(),
  val hazardConsequenceHandler: HazardConsequenceHandler = DefaultHazardConsequenceHandler,
  val slopeSamplesBySlot: List<SlopeSurfaceSample?> = List(SQUAD_SIZE) { null },
) {
  init {
    require(supportingSurfaceIds.size == SQUAD_SIZE) {
      "supportingSurfaceIds must contain exactly $SQUAD_SIZE entries, got ${supportingSurfaceIds.size}."
    }
    require(slopeSamplesBySlot.size == SQUAD_SIZE) {
      "slopeSamplesBySlot must contain exactly $SQUAD_SIZE entries, got ${slopeSamplesBySlot.size}."
    }
  }

  val foundation: SimulationFoundationState get() = squad.foundation

  fun memberAt(slotIndex: Int): SquadMemberState = squad.memberAt(slotIndex)

  fun worldPositionOf(slotIndex: Int): WorldPoint = squad.worldPositionOf(slotIndex)

  fun supportingSurfaceFor(slotIndex: Int): TerrainSurface? {
    val surfaceId = supportingSurfaceIds[slotIndex] ?: return null
    terrainWorld.surfaces.firstOrNull { it.id == surfaceId }?.let { return it }
    val slopeSeg = terrainWorld.slopeSegments.firstOrNull { it.id == surfaceId } ?: return null
    val sample = slopeSamplesBySlot[slotIndex] ?: return null
    return TerrainSurface(
      id = slopeSeg.id,
      kind = CollidableSurfaceKind.SLOPE,
      startX = slopeSeg.startX,
      endX = slopeSeg.endX,
      surfaceY = sample.surfaceY,
      oneWay = slopeSeg.oneWay,
      surfaceTag = slopeSeg.surfaceTag,
    )
  }

  fun start(): TerrainSquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.START)

  fun pause(): TerrainSquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.PAUSE)

  fun resume(): TerrainSquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.RESUME)

  fun stop(): TerrainSquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.STOP)

  fun restart(): TerrainSquadLifecycleResult = applyLifecycleEvent(SimulationLifecycleEvent.RESTART)

  fun applyLifecycleEvent(event: SimulationLifecycleEvent): TerrainSquadLifecycleResult {
    val res = squad.applyLifecycleEvent(event)
    if (!res.accepted) {
      return TerrainSquadLifecycleResult(state = this, commandResult = res.commandResult)
    }
    return when (event) {
      SimulationLifecycleEvent.RESTART -> {
        val resetSurfaceIds = resolveInitialSurfaceIds(res.state, terrainWorld)
        TerrainSquadLifecycleResult(
          state = copy(
            squad = res.state,
            supportingSurfaceIds = resetSurfaceIds,
            interactionState = interactionState.resetAllForRestart(),
            slopeSamplesBySlot = List(SQUAD_SIZE) { null },
          ),
          commandResult = res.commandResult,
        )
      }

      else -> TerrainSquadLifecycleResult(
        state = copy(squad = res.state),
        commandResult = res.commandResult,
      )
    }
  }

  /**
   * Explicitly cancels an active aerial ability for the squad member at [slotIndex].
   */
  fun cancelMemberAbility(slotIndex: Int): TerrainSquadSimulationState =
    copy(squad = squad.cancelMemberAbility(slotIndex))

  /**
   * Routes a raw [TouchEvent] into the shared squad gesture recognizer.
   */
  fun onTouchEvent(event: TouchEvent): TerrainSquadTouchResult {
    val touchRes = squad.onTouchEvent(event)
    val updatedSurfaceIds = supportingSurfaceIds.mapIndexed { idx, surfaceId ->
      if (touchRes.state.memberAt(idx).verticalPhysics.isGrounded) surfaceId else null
    }
    val updatedSlopes = slopeSamplesBySlot.mapIndexed { idx, sample ->
      if (touchRes.state.memberAt(idx).verticalPhysics.isGrounded) sample else null
    }
    return TerrainSquadTouchResult(
      state = copy(
        squad = touchRes.state,
        supportingSurfaceIds = updatedSurfaceIds,
        slopeSamplesBySlot = updatedSlopes,
      ),
      squadTouch = touchRes,
    )
  }

  /**
   * Advances progression, slopes, flat terrain, vertical walls, interactive objects, vertical
   * physics, aerial abilities, bounded squad rejoining, and pit/checkpoint recovery strictly
   * through Phase 3A's deterministic fixed-timestep clock.
   */
  fun advance(elapsedSeconds: Double): TerrainSquadTickResult {
    require(elapsedSeconds.isFinite() && elapsedSeconds >= 0.0) {
      "elapsedSeconds must be finite and >= 0.0, got $elapsedSeconds."
    }

    if (squad.foundation.lifecycle != SimulationLifecycleState.RUNNING) {
      val ignoredTick = squad.advance(elapsedSeconds)
      return TerrainSquadTickResult(
        state = copy(squad = ignoredTick.state),
        foundationTick = ignoredTick.foundationTick,
        memberReports = squad.members.mapIndexed { idx, member ->
          TerrainMemberStepReport(
            slotIndex = idx,
            characterId = member.characterId,
            supportingSurfaceId = supportingSurfaceIds[idx],
            slopeSample = slopeSamplesBySlot[idx],
            rejoinStatus = member.rejoinStatus,
          )
        },
      )
    }

    val clockAdvance = squad.foundation.clock.advanceSeconds(elapsedSeconds)
    val stepSeconds = squad.foundation.clock.config.fixedStepSeconds
    val stepNanos = squad.foundation.clock.config.fixedStepNanos
    val startPosX = squad.foundation.progression.positionX

    var currentSquad = squad.copy(
      foundation = squad.foundation.copy(clock = squad.foundation.clock.clearAccumulator()),
    )
    var currentInteraction = interactionState
    val currentSurfaceIds = supportingSurfaceIds.toMutableList()
    val currentSlopes = slopeSamplesBySlot.toMutableList()
    var simulatedNanosCursor = squad.foundation.clock.totalSimulatedNanos

    val allCommands = mutableListOf<TraversalGestureCommand>()
    val allJumpOutcomes = mutableListOf<SquadMemberJumpOutcome>()
    val allAbilityOutcomes = mutableListOf<SquadMemberAbilityOutcome>()
    val allWallCollisions = mutableListOf<WallCollisionEvent>()
    val allLaunchEvents = mutableListOf<LaunchDeviceActivationEvent>()
    val allBoosterEvents = mutableListOf<SpeedBoosterActivationEvent>()
    val allHazardEvents = mutableListOf<HazardHitEvent>()
    val allCollectibleEvents = mutableListOf<CollectibleClaimEvent>()
    val allCheckpointEvents = mutableListOf<CheckpointActivationEvent>()
    val allPitFallEvents = mutableListOf<PitFallEvent>()
    var recoveryEvent: SquadRecoveryEvent? = null

    val transitionsPerSlot = List(SQUAD_SIZE) { mutableListOf<MovementStateTransition>() }
    val landedSurfacesPerSlot = List(SQUAD_SIZE) { mutableListOf<String>() }
    val steppedOffPerSlot = List(SQUAD_SIZE) { mutableListOf<String>() }
    val apexPerSlot = BooleanArray(SQUAD_SIZE)
    val landedPerSlot = BooleanArray(SQUAD_SIZE)
    val terminationsPerSlot = List(SQUAD_SIZE) { mutableListOf<AerialAbilityTerminationReason>() }

    val minValidStartX = defaultStartXForFormation(squad.formationConfig)

    repeat(clockAdvance.stepsToExecute) {
      simulatedNanosCursor += stepNanos
      val simulatedSeconds = simulatedNanosCursor / FixedTimestepConfig.NANOS_PER_SECOND_DOUBLE
      val prevProgressionX = currentSquad.foundation.progression.positionX
      val prevMemberXs = List(SQUAD_SIZE) { idx ->
        prevProgressionX + currentSquad.memberAt(idx).currentFormationOffsetX
      }

      // Apply bounded temporary forward speed-booster bonus strictly forward-only on AutoScrollState.
      val boostBonusStepSeconds = if (currentInteraction.isSpeedBoostActive) {
        stepSeconds * (currentInteraction.activeSpeedBoostMultiplier.toDouble() - 1.0)
      } else {
        0.0
      }
      if (boostBonusStepSeconds > 0.0) {
        val boostedProgression = currentSquad.foundation.progression.advanceStep(boostBonusStepSeconds)
        val boostedCamera = currentSquad.foundation.camera.movedTo(
          WorldPoint(
            x = boostedProgression.positionX + currentSquad.foundation.cameraLeadOffsetX,
            y = currentSquad.foundation.camera.position.y,
          ),
        )
        currentSquad = currentSquad.copy(
          foundation = currentSquad.foundation.copy(
            progression = boostedProgression,
            camera = boostedCamera,
          ),
        )
      }

      // Predict next horizontal progression X for this fixed step to resolve slopes & flat surfaces.
      val nextProgressionX = currentSquad.foundation.progression.advanceStep(stepSeconds).positionX

      val resolutions = List(SQUAD_SIZE) { slotIndex ->
        val member = currentSquad.memberAt(slotIndex)
        val memberNextX = nextProgressionX + member.currentFormationOffsetX
        terrainWorld.resolveGroundContact(
          nextWorldX = memberNextX,
          currentY = member.verticalPhysics.positionY,
          isGrounded = member.verticalPhysics.isGrounded,
          previousSurfaceId = currentSurfaceIds[slotIndex],
          previousWorldX = prevMemberXs[slotIndex],
        )
      }

      val stepContacts = SquadGroundContactInput(resolutions.map { it.groundContact })
      val stepTick = currentSquad.advance(stepSeconds, stepContacts)
      currentSquad = stepTick.state

      allCommands.addAll(stepTick.emittedCommands)
      allJumpOutcomes.addAll(stepTick.jumpOutcomes)
      allAbilityOutcomes.addAll(stepTick.abilityOutcomes)

      for (slotIndex in 0 until SQUAD_SIZE) {
        val summary = stepTick.memberSummaries[slotIndex]
        val postMember = currentSquad.memberAt(slotIndex)
        val resolution = resolutions[slotIndex]

        transitionsPerSlot[slotIndex].addAll(summary.transitions)
        if (summary.reachedApex) apexPerSlot[slotIndex] = true
        if (summary.landed) landedPerSlot[slotIndex] = true
        terminationsPerSlot[slotIndex].addAll(summary.abilityTerminations)

        if (postMember.verticalPhysics.isGrounded) {
          val surfaceId = resolution.supportingSurface?.id
          currentSurfaceIds[slotIndex] = surfaceId
          currentSlopes[slotIndex] = resolution.slopeSample
          if (summary.landed && surfaceId != null) {
            landedSurfacesPerSlot[slotIndex].add(surfaceId)
          }
        } else {
          if (resolution.contactKind == SurfaceContactKind.STEPPED_OFF_EDGE) {
            resolution.steppedOffSurfaceId?.let { steppedOffPerSlot[slotIndex].add(it) }
          }
          currentSurfaceIds[slotIndex] = null
          currentSlopes[slotIndex] = null
        }
      }

      // Enforce configured solid vertical walls per slot cleanly without breaking auto-scroll.
      if (terrainWorld.solidWalls.isNotEmpty()) {
        val postProgX = currentSquad.foundation.progression.positionX
        val wallCheckedMembers = currentSquad.members.mapIndexed { slotIndex, member ->
          val postMemberX = postProgX + member.currentFormationOffsetX
          val blockingWall = terrainWorld.findBlockingWall(
            prevWorldX = prevMemberXs[slotIndex],
            nextWorldX = postMemberX,
            worldY = member.verticalPhysics.positionY,
            characterHeightUnits = boundaryConfig.characterCollisionHeightUnits,
          )
          if (blockingWall != null) {
            val blockedOffset = (blockingWall.frontFaceX - postProgX)
            allWallCollisions.add(
              WallCollisionEvent(
                slotIndex = slotIndex,
                characterId = member.characterId,
                wallId = blockingWall.id,
                blockedAtX = blockingWall.frontFaceX,
                worldY = member.verticalPhysics.positionY,
              ),
            )
            member.copy(currentFormationOffsetX = blockedOffset)
          } else {
            member
          }
        }
        currentSquad = currentSquad.copy(members = wallCheckedMembers)
      }

      // Process Phase 3D interactive objects (springs, dash rings, boosters, hazards, collectibles, checkpoints).
      val interactionOutcome = WorldInteractionEngine.processFixedStep(
        catalog = objectCatalog,
        interactionState = currentInteraction,
        members = currentSquad.members,
        supportingSurfaceIds = currentSurfaceIds,
        prevProgressionX = prevProgressionX,
        currentProgressionX = currentSquad.foundation.progression.positionX,
        stepSeconds = stepSeconds,
        totalSimulatedSeconds = simulatedSeconds,
        formationConfig = currentSquad.formationConfig,
        abilityRegistry = currentSquad.abilityRegistry,
        boundaryConfig = boundaryConfig,
        hazardConsequenceHandler = hazardConsequenceHandler,
        minValidStartX = minValidStartX,
      )
      currentInteraction = interactionOutcome.interactionState
      currentSquad = currentSquad.copy(members = interactionOutcome.members)
      for (slotIndex in 0 until SQUAD_SIZE) {
        currentSurfaceIds[slotIndex] = interactionOutcome.supportingSurfaceIds[slotIndex]
        if (currentSurfaceIds[slotIndex] == null) {
          currentSlopes[slotIndex] = null
        }
      }
      allLaunchEvents.addAll(interactionOutcome.launchEvents)
      allBoosterEvents.addAll(interactionOutcome.boosterEvents)
      allHazardEvents.addAll(interactionOutcome.hazardEvents)
      allCollectibleEvents.addAll(interactionOutcome.collectibleEvents)
      allCheckpointEvents.addAll(interactionOutcome.checkpointEvents)

      // Bottom-pit detection and deterministic checkpoint recovery.
      val fallenSlots = mutableListOf<Int>()
      for (slotIndex in 0 until SQUAD_SIZE) {
        val member = currentSquad.memberAt(slotIndex)
        if (member.verticalPhysics.positionY < boundaryConfig.pitFloorY) {
          fallenSlots.add(slotIndex)
          allPitFallEvents.add(
            PitFallEvent(
              slotIndex = slotIndex,
              characterId = member.characterId,
              worldPosition = currentSquad.worldPositionOf(slotIndex),
              pitFloorY = boundaryConfig.pitFloorY,
            ),
          )
        }
      }

      val shouldRecover = when (boundaryConfig.pitRecoveryPolicy) {
        PitRecoveryPolicy.ON_ANY_MEMBER_PIT_FALL -> fallenSlots.isNotEmpty()
        PitRecoveryPolicy.ON_ALL_MEMBERS_PIT_FALL -> fallenSlots.size == SQUAD_SIZE
      }

      if (shouldRecover) {
        val snapshot = currentInteraction.activeCheckpoint
        val restoreX = (snapshot?.respawnProgressionX ?: currentSquad.foundation.progression.config.startX)
          .coerceAtLeast(currentSquad.foundation.progression.config.startX)
        val restoreY = snapshot?.respawnY ?: currentSquad.initialGroundY

        val restoredProgression = currentSquad.foundation.progression.copy(positionX = restoreX)
        val restoredCamera = currentSquad.foundation.camera.movedTo(
          WorldPoint(
            x = restoreX + currentSquad.foundation.cameraLeadOffsetX,
            y = currentSquad.foundation.camera.position.y,
          ),
        )
        val restoredMembers = currentSquad.members.mapIndexed { idx, member ->
          val targetOffset = currentSquad.formationConfig.targetOffsetForSlot(idx)
          val memberX = restoreX + targetOffset
          val support = terrainWorld.findSupportingSurfaceAt(memberX, restoreY)
            ?: terrainWorld.surfacesAtX(memberX).firstOrNull()
          val memberY = support?.surfaceY ?: restoreY
          val grounded = support != null
          currentSurfaceIds[idx] = support?.id
          currentSlopes[idx] = null
          member.copy(
            targetFormationOffsetX = targetOffset,
            currentFormationOffsetX = targetOffset,
            verticalPhysics = member.verticalPhysics.copy(
              positionY = memberY,
              velocityY = 0f,
              movementState = if (grounded) CharacterMovementState.GROUNDED else CharacterMovementState.JUMP_DESCENDING,
              activeJumpKind = null,
              aerialExtension = null,
            ),
            abilityState = currentSquad.abilityRegistry.initialStateFor(member.characterId),
            rejoinStatus = FormationRejoinStatus.IN_FORMATION,
          )
        }
        currentSquad = currentSquad.copy(
          foundation = currentSquad.foundation.copy(
            progression = restoredProgression,
            camera = restoredCamera,
          ),
          gesture = currentSquad.gesture.clearPending(resetTimestampHistory = false),
          members = restoredMembers,
        )
        currentInteraction = currentInteraction.resetTransientForCheckpointRecovery()
        recoveryEvent = SquadRecoveryEvent(
          checkpointId = snapshot?.checkpointId,
          checkpointOrderIndex = snapshot?.orderIndex ?: -1,
          restoredProgressionX = restoreX,
          restoredY = restoreY,
          triggeringSlots = fallenSlots.toList(),
        )
      }
    }

    val finalFoundation = currentSquad.foundation.copy(clock = clockAdvance.nextState)
    val finalSquad = currentSquad.copy(foundation = finalFoundation)
    val consolidatedFoundationTick = SimulationTickResult(
      state = finalFoundation,
      stepsExecuted = clockAdvance.stepsToExecute,
      droppedSteps = clockAdvance.droppedSteps,
      wasDeltaClamped = clockAdvance.wasDeltaClamped,
      distanceAdvanced = (finalFoundation.progression.positionX - startPosX).coerceAtLeast(0f),
      ignoredBecauseNotRunning = false,
    )

    val reports = List(SQUAD_SIZE) { slotIndex ->
      val member = finalSquad.memberAt(slotIndex)
      TerrainMemberStepReport(
        slotIndex = slotIndex,
        characterId = member.characterId,
        supportingSurfaceId = currentSurfaceIds[slotIndex],
        slopeSample = currentSlopes[slotIndex],
        landedSurfaceIds = landedSurfacesPerSlot[slotIndex].toList(),
        steppedOffSurfaceIds = steppedOffPerSlot[slotIndex].toList(),
        transitions = transitionsPerSlot[slotIndex].toList(),
        reachedApex = apexPerSlot[slotIndex],
        landed = landedPerSlot[slotIndex],
        abilityTerminations = terminationsPerSlot[slotIndex].toList(),
        rejoinStatus = member.rejoinStatus,
      )
    }

    return TerrainSquadTickResult(
      state = copy(
        squad = finalSquad,
        supportingSurfaceIds = currentSurfaceIds.toList(),
        interactionState = currentInteraction,
        slopeSamplesBySlot = currentSlopes.toList(),
      ),
      foundationTick = consolidatedFoundationTick,
      emittedCommands = allCommands.toList(),
      jumpOutcomes = allJumpOutcomes.toList(),
      abilityOutcomes = allAbilityOutcomes.toList(),
      memberReports = reports,
      wallCollisions = allWallCollisions.toList(),
      launchEvents = allLaunchEvents.toList(),
      boosterEvents = allBoosterEvents.toList(),
      hazardEvents = allHazardEvents.toList(),
      collectibleEvents = allCollectibleEvents.toList(),
      checkpointEvents = allCheckpointEvents.toList(),
      pitFallEvents = allPitFallEvents.toList(),
      recoveryEvent = recoveryEvent,
    )
  }

  companion object {
    /**
     * Computes a safe opening progression X so all 3 squad formation slots begin at `worldX >= 0`.
     */
    fun defaultStartXForFormation(formationConfig: SquadFormationConfig): Float {
      val minOffset = formationConfig.slotOffsetsX.minOrNull() ?: 0f
      return if (minOffset < 0f) -minOffset else 0f
    }

    /**
     * Constructs a [TerrainSquadSimulationState] directly from a Phase 2 [LevelDefinition],
     * compiling both its terrain/slopes and its interactive world objects automatically.
     */
    fun forLevelDefinition(
      level: LevelDefinition,
      viewport: ViewportDimensions,
      deployedCharacterIds: List<String> = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      gestureConfig: TraversalGestureConfig = TraversalGestureConfig(),
      jumpPhysicsConfig: JumpPhysicsConfig = JumpPhysicsConfig(),
      formationConfig: SquadFormationConfig = SquadFormationConfig(),
      abilityRegistry: AerialAbilityRegistry = AerialAbilityRegistry.default(),
      collisionConfig: TerrainCollisionConfig = TerrainCollisionConfig(),
      extensions: WorldInteractionExtensionRegistry = WorldInteractionEngine.defaultRegistry(),
      boundaryConfig: WorldBoundaryConfig = WorldBoundaryConfig(),
      hazardConsequenceHandler: HazardConsequenceHandler = DefaultHazardConsequenceHandler,
      solidWalls: List<SolidVerticalWall> = emptyList(),
      initialStartX: Float = defaultStartXForFormation(formationConfig),
    ): TerrainSquadSimulationState {
      val terrainWorld = TerrainCollisionWorld.fromLevelDefinition(
        level = level,
        config = collisionConfig,
        slopeResolver = extensions.slopeResolver,
        solidWalls = solidWalls,
      )
      val catalog = WorldInteractiveObjectCatalog.fromLevelDefinition(level)
      return forTerrainWorld(
        dimensions = level.dimensions,
        viewport = viewport,
        terrainWorld = terrainWorld,
        deployedCharacterIds = deployedCharacterIds,
        clockConfig = clockConfig,
        gestureConfig = gestureConfig,
        jumpPhysicsConfig = jumpPhysicsConfig,
        formationConfig = formationConfig,
        abilityRegistry = abilityRegistry,
        extensions = extensions,
        objectCatalog = catalog,
        boundaryConfig = boundaryConfig,
        hazardConsequenceHandler = hazardConsequenceHandler,
        initialStartX = initialStartX,
      )
    }

    /**
     * Constructs a [TerrainSquadSimulationState] backed by any explicit [TerrainCollisionWorld]
     * and optional [WorldInteractiveObjectCatalog].
     */
    fun forTerrainWorld(
      dimensions: LevelDimensions,
      viewport: ViewportDimensions,
      terrainWorld: TerrainCollisionWorld,
      deployedCharacterIds: List<String> = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
      clockConfig: FixedTimestepConfig = FixedTimestepConfig(),
      gestureConfig: TraversalGestureConfig = TraversalGestureConfig(),
      jumpPhysicsConfig: JumpPhysicsConfig = JumpPhysicsConfig(),
      formationConfig: SquadFormationConfig = SquadFormationConfig(),
      abilityRegistry: AerialAbilityRegistry = AerialAbilityRegistry.default(),
      extensions: WorldInteractionExtensionRegistry = WorldInteractionEngine.defaultRegistry(),
      objectCatalog: WorldInteractiveObjectCatalog = WorldInteractiveObjectCatalog(),
      boundaryConfig: WorldBoundaryConfig = WorldBoundaryConfig(),
      hazardConsequenceHandler: HazardConsequenceHandler = DefaultHazardConsequenceHandler,
      initialStartX: Float = defaultStartXForFormation(formationConfig),
    ): TerrainSquadSimulationState {
      val baseSquad = SquadTraversalSimulationState.forLevelDimensions(
        dimensions = dimensions,
        viewport = viewport,
        deployedCharacterIds = deployedCharacterIds,
        clockConfig = clockConfig,
        gestureConfig = gestureConfig,
        jumpPhysicsConfig = jumpPhysicsConfig,
        formationConfig = formationConfig,
        abilityRegistry = abilityRegistry,
      )

      val alignedScrollConfig = AutoScrollConfig.fromLevelDimensions(
        dimensions = dimensions,
        startX = initialStartX,
      )
      val alignedProgression = AutoScrollState(config = alignedScrollConfig)
      val alignedCamera = baseSquad.foundation.camera.movedTo(
        WorldPoint(
          x = alignedProgression.positionX + baseSquad.foundation.cameraLeadOffsetX,
          y = baseSquad.foundation.camera.position.y,
        ),
      )
      val alignedSquad = baseSquad.copy(
        foundation = baseSquad.foundation.copy(
          progression = alignedProgression,
          camera = alignedCamera,
        ),
      )

      val initialSurfaces = resolveInitialSurfaceIds(alignedSquad, terrainWorld)
      val syncedMembers = alignedSquad.members.mapIndexed { idx, member ->
        val surfaceId = initialSurfaces[idx]
        if (surfaceId != null) {
          val memberX = alignedProgression.positionX + member.currentFormationOffsetX
          val surface = terrainWorld.findSupportingSurfaceAt(memberX, member.verticalPhysics.positionY, surfaceId)
          val surfaceY = surface?.surfaceY ?: member.verticalPhysics.positionY
          member.copy(
            verticalPhysics = member.verticalPhysics.copy(
              positionY = surfaceY,
              velocityY = 0f,
              movementState = CharacterMovementState.GROUNDED,
            ),
          )
        } else {
          member.copy(
            verticalPhysics = member.verticalPhysics.copy(
              movementState = CharacterMovementState.JUMP_DESCENDING,
            ),
          )
        }
      }

      return TerrainSquadSimulationState(
        squad = alignedSquad.copy(members = syncedMembers),
        terrainWorld = terrainWorld,
        supportingSurfaceIds = initialSurfaces,
        extensions = extensions,
        objectCatalog = objectCatalog,
        interactionState = WorldInteractionState(),
        boundaryConfig = boundaryConfig,
        hazardConsequenceHandler = hazardConsequenceHandler,
      )
    }

    private fun resolveInitialSurfaceIds(
      squad: SquadTraversalSimulationState,
      terrainWorld: TerrainCollisionWorld,
    ): List<String?> {
      val progressionX = squad.foundation.progression.positionX
      return squad.members.map { member ->
        val memberX = progressionX + member.currentFormationOffsetX
        terrainWorld.findSupportingSurfaceAt(
          worldX = memberX,
          surfaceY = member.verticalPhysics.positionY,
        )?.id
      }
    }
  }
}
