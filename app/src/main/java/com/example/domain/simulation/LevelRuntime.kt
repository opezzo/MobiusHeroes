package com.example.domain.simulation

import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelObjectCategory
import com.example.domain.level.LevelObjectTypes

/**
 * Runtime lifecycle state of an enemy spawn record defined by level data.
 */
enum class LevelSpawnStatus {
  PENDING,
  ACTIVE,
  DEACTIVATED,
  DEFEATED,
}

/**
 * Tracked spawn record preserving encounter provenance and cleanup status.
 */
data class LevelSpawnRecord(
  val spawn: EnemySpawnDefinition,
  val status: LevelSpawnStatus = LevelSpawnStatus.PENDING,
  val lastKnownX: Float = spawn.spawnX,
  val lastKnownY: Float = spawn.spawnY,
)

/**
 * Encounter arena boundary metadata compiled directly from level data.
 */
data class LevelEncounterBoundary(
  val encounterId: String,
  val bossId: String,
  val triggerX: Float,
  val arenaStartX: Float,
  val arenaEndX: Float,
  val isActFinale: Boolean,
)

/**
 * Practical stability safeguards bounding entity updates, projectiles, and spawn windows.
 */
data class LevelRuntimeSafeguards(
  val spawnLookaheadUnits: Float = DEFAULT_SPAWN_LOOKAHEAD_UNITS,
  val despawnBehindUnits: Float = DEFAULT_DESPAWN_BEHIND_UNITS,
  val maxActiveEnemies: Int = DEFAULT_MAX_ACTIVE_ENEMIES,
  val maxActiveEnemyProjectiles: Int = DEFAULT_MAX_ACTIVE_ENEMY_PROJECTILES,
  val maxActiveBossProjectiles: Int = DEFAULT_MAX_ACTIVE_BOSS_PROJECTILES,
) {
  init {
    require(spawnLookaheadUnits.isFinite() && spawnLookaheadUnits >= 0f) {
      "spawnLookaheadUnits must be >= 0."
    }
    require(despawnBehindUnits.isFinite() && despawnBehindUnits >= 0f) {
      "despawnBehindUnits must be >= 0."
    }
    require(maxActiveEnemies > 0) { "maxActiveEnemies must be > 0." }
    require(maxActiveEnemyProjectiles > 0) { "maxActiveEnemyProjectiles must be > 0." }
    require(maxActiveBossProjectiles > 0) { "maxActiveBossProjectiles must be > 0." }
  }

  companion object {
    const val DEFAULT_SPAWN_LOOKAHEAD_UNITS: Float = 900f
    const val DEFAULT_DESPAWN_BEHIND_UNITS: Float = 450f
    const val DEFAULT_MAX_ACTIVE_ENEMIES: Int = 24
    const val DEFAULT_MAX_ACTIVE_ENEMY_PROJECTILES: Int = 32
    const val DEFAULT_MAX_ACTIVE_BOSS_PROJECTILES: Int = 24
  }
}

/**
 * Compiled, level-agnostic runtime metadata extracted from any valid Phase 2 [LevelDefinition].
 * Never hardcodes Frontier Coast or any specific zone.
 */
data class LevelRuntimeState(
  val levelId: String,
  val zoneId: String,
  val actId: String,
  val actNumber: Int,
  val displayName: String,
  val lengthUnits: Float,
  val enemySpawnRecords: Map<String, LevelSpawnRecord> = emptyMap(),
  val encounterBoundaries: List<LevelEncounterBoundary> = emptyList(),
  val runtimeWarnings: List<String> = emptyList(),
  val safeguards: LevelRuntimeSafeguards = LevelRuntimeSafeguards(),
  val deactivatedEnemyCount: Int = 0,
  val defeatedEnemyCount: Int = 0,
  val prunedProjectileCount: Int = 0,
) {
  val activeSpawnCount: Int
    get() = enemySpawnRecords.values.count { it.status == LevelSpawnStatus.ACTIVE }

  val pendingSpawnCount: Int
    get() = enemySpawnRecords.values.count { it.status == LevelSpawnStatus.PENDING }

  /**
   * Synchronizes spawn record statuses and enforces deterministic deactivation of enemies that
   * scrolled behind the squad past [LevelRuntimeSafeguards.despawnBehindUnits], as well as
   * practical projectile/entity caps.
   */
  fun synchronizeAndPrune(
    combatState: StageCombatState,
    progressionX: Float,
    justDefeatedEnemyIds: Set<String>,
  ): Triple<StageCombatState, LevelRuntimeState, List<GameplayEvent.EnemyDeactivated>> {
    val updatedRecords = enemySpawnRecords.toMutableMap()
    val deactivatedEvents = mutableListOf<GameplayEvent.EnemyDeactivated>()
    var newlyDeactivated = 0
    var newlyDefeated = 0

    // Mark newly spawned enemies ACTIVE.
    for (enemy in combatState.activeEnemies) {
      val rec = updatedRecords[enemy.enemyId]
      if (rec != null) {
        updatedRecords[enemy.enemyId] = rec.copy(
          status = LevelSpawnStatus.ACTIVE,
          lastKnownX = enemy.x,
          lastKnownY = enemy.y,
        )
      }
    }

    // Mark defeated enemies permanently DEFEATED for this act run.
    for (defeatedId in justDefeatedEnemyIds) {
      val rec = updatedRecords[defeatedId]
      if (rec != null && rec.status != LevelSpawnStatus.DEFEATED) {
        updatedRecords[defeatedId] = rec.copy(status = LevelSpawnStatus.DEFEATED)
        newlyDefeated += 1
      }
    }

    // Deactivate enemies scrolled safely behind the forward-scrolling camera.
    val despawnCutoffX = progressionX - safeguards.despawnBehindUnits
    val keptEnemies = mutableListOf<EnemyRuntimeState>()
    for (enemy in combatState.activeEnemies) {
      if (enemy.x < despawnCutoffX) {
        val rec = updatedRecords[enemy.enemyId]
        if (rec != null) {
          updatedRecords[enemy.enemyId] = rec.copy(
            status = LevelSpawnStatus.DEACTIVATED,
            lastKnownX = enemy.x,
            lastKnownY = enemy.y,
          )
        }
        newlyDeactivated += 1
        deactivatedEvents.add(
          GameplayEvent.EnemyDeactivated(
            enemyId = enemy.enemyId,
            reason = "scrolled_behind_cutoff",
          ),
        )
      } else {
        keptEnemies.add(enemy)
      }
    }

    // Cap active enemy projectiles deterministically (drop oldest first).
    var prunedProj = 0
    val keptEnemyProjectiles = if (combatState.activeEnemyProjectiles.size > safeguards.maxActiveEnemyProjectiles) {
      prunedProj += combatState.activeEnemyProjectiles.size - safeguards.maxActiveEnemyProjectiles
      combatState.activeEnemyProjectiles.takeLast(safeguards.maxActiveEnemyProjectiles)
    } else {
      combatState.activeEnemyProjectiles
    }

    // Also prune projectiles far outside progression view.
    val filteredEnemyProjectiles = keptEnemyProjectiles.filter { proj ->
      val keep = proj.x >= despawnCutoffX - 200f && proj.x <= progressionX + safeguards.spawnLookaheadUnits + 300f
      if (!keep) prunedProj += 1
      keep
    }

    // Enforce boss projectile cap safely.
    val cappedBoss = combatState.activeBoss?.let { boss ->
      if (boss.activeProjectiles.size > safeguards.maxActiveBossProjectiles) {
        prunedProj += boss.activeProjectiles.size - safeguards.maxActiveBossProjectiles
        boss.copy(activeProjectiles = boss.activeProjectiles.takeLast(safeguards.maxActiveBossProjectiles))
      } else {
        boss
      }
    }

    val updatedCombat = combatState.copy(
      activeEnemies = keptEnemies,
      activeEnemyProjectiles = filteredEnemyProjectiles,
      activeBoss = cappedBoss,
    )
    val updatedRuntime = copy(
      enemySpawnRecords = updatedRecords.toMap(),
      deactivatedEnemyCount = deactivatedEnemyCount + newlyDeactivated,
      defeatedEnemyCount = defeatedEnemyCount + newlyDefeated,
      prunedProjectileCount = prunedProjectileCount + prunedProj,
    )
    return Triple(updatedCombat, updatedRuntime, deactivatedEvents)
  }

  /**
   * Resets transient spawn statuses cleanly for a full stage restart.
   */
  fun resetForRestart(): LevelRuntimeState = copy(
    enemySpawnRecords = enemySpawnRecords.mapValues { (_, rec) ->
      rec.copy(
        status = LevelSpawnStatus.PENDING,
        lastKnownX = rec.spawn.spawnX,
        lastKnownY = rec.spawn.spawnY,
      )
    },
    deactivatedEnemyCount = 0,
    defeatedEnemyCount = 0,
    prunedProjectileCount = 0,
  )

  companion object {
    /**
     * Compiles any Phase 2 [LevelDefinition] into a unified [StageCombatState] + [LevelRuntimeState],
     * resolving enemy spawns, preventing duplicate badnik hazard hitboxes, validating encounter
     * boundaries, and capturing non-fatal warnings safely.
     */
    fun compileLevel(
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
      targetSelectionPolicy: TargetSelectionPolicy = TargetSelectionPolicy.NEAREST_DISTANCE,
      initialRings: Int = 0,
      validationWarningCount: Int = 0,
    ): LevelCompileResult {
      if (level.dimensions.lengthUnits <= 0f || !level.dimensions.lengthUnits.isFinite()) {
        return LevelCompileResult.Failed(
          levelId = level.id,
          reason = "Invalid level lengthUnits: ${level.dimensions.lengthUnits}.",
        )
      }
      if (level.dimensions.defaultScrollSpeedUnitsPerSec <= 0f || !level.dimensions.defaultScrollSpeedUnitsPerSec.isFinite()) {
        return LevelCompileResult.Failed(
          levelId = level.id,
          reason = "Invalid defaultScrollSpeedUnitsPerSec: ${level.dimensions.defaultScrollSpeedUnitsPerSec}.",
        )
      }

      val warnings = mutableListOf<String>()
      if (validationWarningCount > 0) {
        warnings.add("Loaded with $validationWarningCount validation warning(s).")
      }

      // Extract combat enemy spawns declaratively from level objects.
      val spawns = mutableListOf<EnemySpawnDefinition>()
      val combatEnemyIds = mutableSetOf<String>()
      for (obj in level.objects) {
        if (obj.category != LevelObjectCategory.HAZARD) continue
        val archId = when (obj.type) {
          LevelObjectTypes.PATROL_BADNIK -> "badnik_ground_patrol"
          LevelObjectTypes.TURRET_BADNIK -> "badnik_ranged_turret"
          else -> null
        } ?: continue
        if (archId !in enemyArchetypes) {
          warnings.add("Skipping enemy '${obj.id}': missing archetype '$archId'.")
          continue
        }
        val patrolHalf = obj.properties.hazard?.patrolDistanceUnits?.times(0.5f)
        spawns.add(
          EnemySpawnDefinition(
            enemyId = obj.id,
            archetypeId = archId,
            spawnX = obj.x,
            spawnY = obj.y,
            patrolHalfDistanceOverride = patrolHalf,
          ),
        )
        combatEnemyIds.add(obj.id)
      }

      // Compile world objects WITHOUT duplicating combat-managed badniks as phantom static hazards!
      val rawObjectCatalog = WorldInteractiveObjectCatalog.fromLevelDefinition(level)
      val dedupedObjectCatalog = rawObjectCatalog.copy(
        hazards = rawObjectCatalog.hazards.filterNot { it.id in combatEnemyIds },
      )

      val rawExtendedCatalog = StageExtendedObjectCatalog.fromLevelDefinition(level)
      val dedupedExtendedCatalog = rawExtendedCatalog.copy(
        turrets = rawExtendedCatalog.turrets.filterNot { it.id in combatEnemyIds },
      )

      // Safely validate encounter boundaries from level boss definitions.
      val encounterBoundaries = mutableListOf<LevelEncounterBoundary>()
      val resolvedBossDefs = bossDefinitions.toMutableMap()
      for (ref in level.bossEncounters) {
        if (ref.arenaStartX >= ref.arenaEndX || !ref.arenaStartX.isFinite() || !ref.arenaEndX.isFinite()) {
          warnings.add("Skipping invalid boss encounter '${ref.id}': invalid arena bounds.")
          continue
        }
        encounterBoundaries.add(
          LevelEncounterBoundary(
            encounterId = ref.id,
            bossId = ref.bossId,
            triggerX = ref.triggerX,
            arenaStartX = ref.arenaStartX,
            arenaEndX = ref.arenaEndX,
            isActFinale = ref.isActFinale,
          ),
        )
        if (ref.bossId !in resolvedBossDefs) {
          warnings.add("Using generic fallback boss definition for '${ref.bossId}'.")
          resolvedBossDefs[ref.bossId] = BossBehaviorRegistry.genericBossDefinition(ref.bossId)
        }
      }

      val terrainWorld = TerrainCollisionWorld.fromLevelDefinition(
        level = level,
        slopeResolver = WorldInteractionEngine.defaultRegistry().slopeResolver,
      )
      val terrainSim = TerrainSquadSimulationState.forTerrainWorld(
        dimensions = level.dimensions,
        viewport = viewport,
        terrainWorld = terrainWorld,
        clockConfig = clockConfig,
        objectCatalog = dedupedObjectCatalog,
      )

      val stage = StageSimulationState(
        levelId = level.id,
        zoneId = level.zoneId,
        actId = level.actId,
        actNumber = level.actNumber,
        stageLifecycle = StageLifecycleState.READY,
        terrainSim = terrainSim,
        extendedCatalog = dedupedExtendedCatalog,
        extendedState = StageExtendedObjectState.initialFor(dedupedExtendedCatalog),
        permanentProgression = permanentProgression,
      )

      val combatState = StageCombatState.forStage(
        stage = stage,
        combatRegistry = combatRegistry,
        survivalConfig = survivalConfig,
        enemyArchetypes = enemyArchetypes,
        enemyBehaviorRegistry = enemyBehaviorRegistry,
        pendingSpawns = spawns.sortedBy { it.spawnX },
        bossDefinitions = resolvedBossDefs.toMap(),
        bossBehaviorRegistry = bossBehaviorRegistry,
        rewardLedger = rewardLedger,
        targetSelectionPolicy = targetSelectionPolicy,
        initialRings = initialRings,
      ).copy(enemySpawnLookaheadUnits = safeguards.spawnLookaheadUnits)

      val spawnRecords = spawns.associate { spawn ->
        spawn.enemyId to LevelSpawnRecord(spawn = spawn, status = LevelSpawnStatus.PENDING)
      }

      val runtimeState = LevelRuntimeState(
        levelId = level.id,
        zoneId = level.zoneId,
        actId = level.actId,
        actNumber = level.actNumber,
        displayName = level.displayName,
        lengthUnits = level.dimensions.lengthUnits,
        enemySpawnRecords = spawnRecords,
        encounterBoundaries = encounterBoundaries,
        runtimeWarnings = warnings.toList(),
        safeguards = safeguards,
      )

      return LevelCompileResult.Ready(
        combatState = combatState,
        levelRuntime = runtimeState,
      )
    }
  }
}

/**
 * Explicit outcome of compiling a Phase 2 [LevelDefinition] into runtime state.
 */
sealed interface LevelCompileResult {
  data class Ready(
    val combatState: StageCombatState,
    val levelRuntime: LevelRuntimeState,
  ) : LevelCompileResult

  data class Failed(
    val levelId: String,
    val reason: String,
  ) : LevelCompileResult
}
