package com.example

import com.example.domain.level.LevelDimensions
import com.example.domain.simulation.AttackRequestResult
import com.example.domain.simulation.BossArenaTriggerDefinition
import com.example.domain.simulation.BossAttackPattern
import com.example.domain.simulation.BossBehaviorHandler
import com.example.domain.simulation.BossBehaviorRegistry
import com.example.domain.simulation.BossBehaviorStepResult
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.BossDefinition
import com.example.domain.simulation.BossRuntimeState
import com.example.domain.simulation.CharacterAttackPhase
import com.example.domain.simulation.CharacterCombatProfile
import com.example.domain.simulation.CharacterCombatRegistry
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.CheckpointSnapshot
import com.example.domain.simulation.CollidableSurfaceKind
import com.example.domain.simulation.CollectibleDefinition
import com.example.domain.simulation.CombatEvent
import com.example.domain.simulation.CombatSquadTarget
import com.example.domain.simulation.EnemyArchetypeDefinition
import com.example.domain.simulation.EnemyBehaviorHandler
import com.example.domain.simulation.EnemyBehaviorRegistry
import com.example.domain.simulation.EnemyBehaviorStepResult
import com.example.domain.simulation.EnemyDomain
import com.example.domain.simulation.EnemyRuntimeState
import com.example.domain.simulation.EnemySpawnDefinition
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.GameplayRewardEvent
import com.example.domain.simulation.GameplayRewardLedger
import com.example.domain.simulation.HazardDefinition
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.SquadFailurePolicy
import com.example.domain.simulation.SquadFormationConfig
import com.example.domain.simulation.StageCombatState
import com.example.domain.simulation.StageExtendedObjectCatalog
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.StageSimulationState
import com.example.domain.simulation.SurvivalConfig
import com.example.domain.simulation.TargetSelectionPolicy
import com.example.domain.simulation.TerrainCollisionWorld
import com.example.domain.simulation.TerrainSquadSimulationState
import com.example.domain.simulation.TerrainSurface
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.simulation.WorldInteractiveObjectCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3FCombatAndSurvivalTest {

  private val viewport = ViewportDimensions(widthPx = 1280f, heightPx = 720f)
  private val fixed60Hz = FixedTimestepConfig(
    fixedStepNanos = 16_666_667L,
    maxFrameDeltaNanos = 250_000_000L,
    maxCatchUpStepsPerAdvance = 5,
  )
  private val stepSec = fixed60Hz.fixedStepSeconds

  private fun buildFlatStage(
    lengthUnits: Float = 5000f,
    scrollSpeed: Float = 300f,
    groundY: Float = 160f,
    objectCatalog: WorldInteractiveObjectCatalog = WorldInteractiveObjectCatalog(),
    extendedCatalog: StageExtendedObjectCatalog = StageExtendedObjectCatalog(),
  ): StageSimulationState {
    val dimensions = LevelDimensions(
      lengthUnits = lengthUnits,
      worldHeightUnits = 900f,
      baselineGroundY = groundY,
      defaultScrollSpeedUnitsPerSec = scrollSpeed,
    )
    val terrainWorld = TerrainCollisionWorld(
      surfaces = listOf(
        TerrainSurface(
          id = "flat_ground",
          kind = CollidableSurfaceKind.GROUND,
          startX = -500f,
          endX = lengthUnits + 1000f,
          surfaceY = groundY,
        ),
      ),
    )
    val terrainSim = TerrainSquadSimulationState.forTerrainWorld(
      dimensions = dimensions,
      viewport = viewport,
      terrainWorld = terrainWorld,
      clockConfig = fixed60Hz,
      formationConfig = SquadFormationConfig(),
      objectCatalog = objectCatalog,
    )
    return StageSimulationState(
      levelId = "test_phase3f_stage",
      zoneId = "zone_test",
      actId = "act_1",
      actNumber = 1,
      stageLifecycle = StageLifecycleState.READY,
      terrainSim = terrainSim,
      extendedCatalog = extendedCatalog,
    )
  }

  // ---------------------------------------------------------------------------
  // 1. Character Attacks, Profiles, Cooldowns & Duplicate-Hit Prevention
  // ---------------------------------------------------------------------------

  @Test
  fun characterAttacks_honorProfilesCooldownsAndPreventDuplicateHitsPerAttack() {
    val stage = buildFlatStage(scrollSpeed = 10f)
    val startX = stage.terrainSim.worldPositionOf(0).x
    val groundY = stage.terrainSim.squad.initialGroundY

    val durableEnemy = EnemyArchetypeDefinition(
      id = "test_dummy",
      displayLabel = "Durable Dummy",
      domain = EnemyDomain.GROUND,
      maxHp = 200,
      armorDurability = 0,
      contactDamage = 0,
      attackDamage = 0,
      patrolSpeedUnitsPerSec = 0f,
      patrolHalfDistanceUnits = 0f,
    )
    var state = StageCombatState.forStage(
      stage = stage,
      enemyArchetypes = mapOf("test_dummy" to durableEnemy),
      pendingSpawns = listOf(
        EnemySpawnDefinition("dummy_1", "test_dummy", spawnX = startX + 60f, spawnY = groundY + 24f),
      ),
    ).start().first

    // Verify canonical Sonic / Tails / Knuckles profiles are registered with distinct stats.
    val sonicProfile = state.combatRegistry.profileFor(SquadCharacterIds.SONIC)!!
    val tailsProfile = state.combatRegistry.profileFor(SquadCharacterIds.TAILS)!!
    val knucklesProfile = state.combatRegistry.profileFor(SquadCharacterIds.KNUCKLES)!!
    assertTrue(knucklesProfile.baseAttackDamage > sonicProfile.baseAttackDamage)
    assertTrue(sonicProfile.baseAttackDamage > tailsProfile.baseAttackDamage)
    assertTrue(tailsProfile.attackRangeX > sonicProfile.attackRangeX)
    assertTrue(knucklesProfile.armorBreakBonus > sonicProfile.armorBreakBonus)

    // Start Sonic attack (slot 0).
    val (afterAttack, attackPair) = state.requestCharacterAttack(0)
    state = afterAttack
    assertTrue(attackPair.first is AttackRequestResult.Started)
    assertTrue(attackPair.second is CombatEvent.AttackStarted)

    // Immediate second attack request on slot 0 must be rejected (independent cooldown).
    val (_, rejectedPair) = state.requestCharacterAttack(0)
    assertTrue(rejectedPair.first is AttackRequestResult.Rejected)

    // Meanwhile slot 1 (Tails) and slot 2 (Knuckles) remain completely free to attack.
    val (_, tailsPair) = state.requestCharacterAttack(1)
    assertTrue(tailsPair.first is AttackRequestResult.Started)

    // Advance across multiple fixed steps while Sonic's attack remains active.
    val hits = mutableListOf<CombatEvent.DamageDealtToEnemy>()
    repeat(10) {
      val tick = state.advance(stepSec)
      state = tick.state
      hits.addAll(tick.combatEvents.filterIsInstance<CombatEvent.DamageDealtToEnemy>())
    }
    // Exactly ONE hit must be applied for Sonic's entire active attack window!
    assertEquals(1, hits.size)
    assertEquals(sonicProfile.baseAttackDamage, hits.single().damageApplied)
    assertEquals(200 - sonicProfile.baseAttackDamage, state.activeEnemies.single().currentHp)

    // Advance past Sonic's cooldown and confirm slot 0 becomes READY again.
    repeat(20) { state = state.advance(stepSec).state }
    assertTrue(state.combatStates[0].canStartAttack)
  }

  // ---------------------------------------------------------------------------
  // 2. Attacking While Running, Jumping, Gliding / Aerial Abilities
  // ---------------------------------------------------------------------------

  @Test
  fun characterCanAttackWhileAirborneAndGetsAerialBonusDamage() {
    val stage = buildFlatStage(scrollSpeed = 10f)
    val startX = stage.terrainSim.worldPositionOf(0).x
    val groundY = stage.terrainSim.squad.initialGroundY

    val airEnemy = EnemyArchetypeDefinition(
      id = "air_dummy",
      displayLabel = "Air Dummy",
      domain = EnemyDomain.AIRBORNE,
      maxHp = 100,
      contactDamage = 0,
      attackDamage = 0,
      patrolSpeedUnitsPerSec = 0f,
      patrolHalfDistanceUnits = 0f,
    )

    // Put Sonic airborne via a jump touch event.
    val runningStage = stage.start().state
    val (downStage, _) = runningStage.onTouchEvent(TouchEvent(TouchEventType.DOWN, 10_000_000L))
    val (upStage, _) = downStage.onTouchEvent(TouchEvent(TouchEventType.UP, 60_000_000L))
    val jumpedStage = upStage.advance(stepSec * 3).state
    assertFalse(jumpedStage.terrainSim.memberAt(0).verticalPhysics.isGrounded)

    val sonicPos = jumpedStage.terrainSim.worldPositionOf(0)
    var combat = StageCombatState.forStage(
      stage = jumpedStage,
      enemyArchetypes = mapOf("air_dummy" to airEnemy),
      pendingSpawns = listOf(
        EnemySpawnDefinition("air_1", "air_dummy", spawnX = sonicPos.x + 50f, spawnY = sonicPos.y + 30f),
      ),
    )

    val (afterReq, reqPair) = combat.requestCharacterAttack(0)
    combat = afterReq
    val started = reqPair.second as CombatEvent.AttackStarted
    assertTrue(started.whileAirborne)

    val tick = combat.advance(stepSec)
    val dmgEvent = tick.combatEvents.filterIsInstance<CombatEvent.DamageDealtToEnemy>().single()
    val sonicProfile = combat.combatRegistry.profileFor(SquadCharacterIds.SONIC)!!
    assertEquals(sonicProfile.baseAttackDamage + sonicProfile.aerialAttackBonusDamage, dmgEvent.damageApplied)
    assertTrue(startX.isFinite() && groundY.isFinite())
  }

  // ---------------------------------------------------------------------------
  // 3. Enemy System: Patrol, Airborne Projectile, Armor, Defeat & Extensibility
  // ---------------------------------------------------------------------------

  @Test
  fun enemySystem_supportsPatrolProjectilesArmorDefeatRemovalAndCustomBehaviors() {
    val stage = buildFlatStage(scrollSpeed = 10f)
    val startX = stage.terrainSim.worldPositionOf(0).x
    val groundY = stage.terrainSim.squad.initialGroundY

    // Custom behavior verifying extensibility with ZERO changes to StageCombatCoordinator.
    var customBehaviorSteps = 0
    val customBehavior = object : EnemyBehaviorHandler {
      override val behaviorId: String = "custom_spinner"
      override fun stepEnemy(
        enemy: EnemyRuntimeState,
        archetype: EnemyArchetypeDefinition,
        aliveTargets: List<CombatSquadTarget>,
        stepSeconds: Double,
        projectileSequence: Long,
      ): EnemyBehaviorStepResult {
        customBehaviorSteps += 1
        return EnemyBehaviorStepResult(
          updatedEnemy = enemy.copy(hoverPhaseSeconds = enemy.hoverPhaseSeconds + stepSeconds),
          nextProjectileSequence = projectileSequence,
        )
      }
    }

    val customArchetype = EnemyArchetypeDefinition(
      id = "custom_spinner_arch",
      displayLabel = "Custom Spinner",
      domain = EnemyDomain.GROUND,
      maxHp = 20,
      armorDurability = 10,
      contactDamage = 0,
      attackDamage = 0,
      patrolSpeedUnitsPerSec = 0f,
      patrolHalfDistanceUnits = 0f,
      defeatRingsReward = 7,
      defeatXpReward = 50,
      behaviorId = "custom_spinner",
    )

    val archetypes = EnemyBehaviorRegistry.defaultArchetypes() + ("custom_spinner_arch" to customArchetype)
    val registry = EnemyBehaviorRegistry.default().withHandler(customBehavior)

    var state = StageCombatState.forStage(
      stage = stage,
      enemyArchetypes = archetypes,
      enemyBehaviorRegistry = registry,
      pendingSpawns = listOf(
        EnemySpawnDefinition("ground_1", "badnik_ground_patrol", spawnX = startX + 350f, spawnY = groundY + 24f),
        EnemySpawnDefinition("ranged_1", "badnik_ranged_turret", spawnX = startX + 300f, spawnY = groundY + 24f),
        EnemySpawnDefinition("armored_1", "custom_spinner_arch", spawnX = startX + 55f, spawnY = groundY + 24f),
      ),
    ).start().first

    val initialGroundX = startX + 350f
    // Advance several steps: custom behavior ticks, ground patrols, ranged fires projectile!
    var spawnedEnemyProj = false
    repeat(10) {
      val tick = state.advance(stepSec)
      state = tick.state
      if (state.activeEnemyProjectiles.isNotEmpty()) spawnedEnemyProj = true
    }
    assertTrue("Custom enemy behavior handler must be invoked.", customBehaviorSteps >= 10)
    assertTrue("Ranged turret badnik must emit deterministic projectile.", spawnedEnemyProj)
    val patrolEnemy = state.activeEnemies.first { it.enemyId == "ground_1" }
    assertTrue("Patrol ground badnik must move from spawnX.", patrolEnemy.x != initialGroundX)

    // Knuckles (slot 2, baseDamage 28, armorBreakBonus 8) strikes armored custom spinner cleanly.
    val knucklesStartPos = state.stage.terrainSim.worldPositionOf(2)
    state = state.copy(
      activeEnemies = state.activeEnemies.map {
        if (it.enemyId == "armored_1") it.copy(x = knucklesStartPos.x + 50f) else it
      },
      targetSelectionPolicy = TargetSelectionPolicy.NEAREST_DISTANCE,
    )
    val (afterKnucklesAtk, _) = state.requestCharacterAttack(2)
    state = afterKnucklesAtk
    val defeatTick = state.advance(stepSec)
    state = defeatTick.state

    assertTrue(defeatTick.combatEvents.any { it is CombatEvent.EnemyDefeated && it.enemyId == "armored_1" })
    assertFalse("Defeated enemy must be removed from active simulation.", state.activeEnemies.any { it.enemyId == "armored_1" })
    assertEquals(1, defeatTick.rewardEvents.count { it.rewardKey == "enemy_defeat:armored_1" })
    assertEquals(7, state.survival.ringsHeld)
    assertEquals(3, defeatTick.xpEvents.size) // all 3 alive squad members receive gameplay XP
    assertEquals(50, state.rewardLedger.xpByCharacterId[SquadCharacterIds.SONIC])
    assertEquals(50, state.stage.permanentProgression.collectedRewardTotals["xp"])
  }

  // ---------------------------------------------------------------------------
  // 4. Boss Combat: Pattern Scheduling, Arena Clamp, Vulnerability & Completion
  // ---------------------------------------------------------------------------

  @Test
  fun bossCombat_cyclesPhasesClampsToArenaAppliesVulnerabilityAndCompletesEncounter() {
    val arenaStart = 200f
    val arenaEnd = 900f
    val trigger = BossArenaTriggerDefinition(
      encounterId = "boss_enc_1",
      bossId = "test_boss",
      triggerX = 300f,
      arenaStartX = arenaStart,
      arenaEndX = arenaEnd,
      isActFinale = true,
    )
    val stage = buildFlatStage(
      scrollSpeed = 400f,
      extendedCatalog = StageExtendedObjectCatalog(bossArenaTriggers = listOf(trigger)),
    )

    val bossDef = BossDefinition(
      bossId = "test_boss",
      displayLabel = "Test Boss",
      maxHp = 80,
      armorDurability = 6,
      vulnerableDamageMultiplier = 2.0f,
      patterns = listOf(
        BossAttackPattern(
          id = "pat_a",
          telegraphSeconds = 0.05,
          activeSeconds = 0.05,
          recoverySeconds = 0.05,
          vulnerabilitySeconds = 0.25,
          damage = 0, // isolate phase/vulnerability verification
          projectileCount = 0,
        ),
      ),
      defeatRingsReward = 25,
      defeatXpReward = 200,
      bonusItems = mapOf("chaos_medal" to 1),
    )

    var state = StageCombatState.forStage(
      stage = stage,
      bossDefinitions = mapOf("test_boss" to bossDef),
    ).start().first

    // Advance forward until boss trigger fires.
    var entered = false
    var steps = 0
    while (steps < 60 && !entered) {
      val tick = state.advance(stepSec)
      state = tick.state
      steps += 1
      if (state.stage.stageLifecycle == StageLifecycleState.BOSS_ENCOUNTER) {
        entered = true
      }
    }
    assertTrue("Squad must enter BOSS_ENCOUNTER.", entered)
    val spawnedBoss = state.activeBoss!!
    assertTrue(
      "Boss must start in TELEGRAPHING or ATTACKING (depending on single-step transition), got ${spawnedBoss.phase}.",
      spawnedBoss.phase == BossCombatPhase.TELEGRAPHING || spawnedBoss.phase == BossCombatPhase.ATTACKING,
    )

    // Walk through TELEGRAPHING -> ATTACKING -> RECOVERY -> VULNERABLE and verify arena clamp.
    val observedPhases = mutableSetOf(spawnedBoss.phase)
    var phaseSteps = 0
    while (phaseSteps < 40 && state.activeBoss?.phase != BossCombatPhase.VULNERABLE) {
      val tick = state.advance(stepSec)
      state = tick.state
      state.activeBoss?.let { boss ->
        observedPhases.add(boss.phase)
        assertTrue(boss.x >= arenaStart + bossDef.halfWidth)
        assertTrue(boss.x <= arenaEnd - bossDef.halfWidth)
      }
      phaseSteps += 1
    }
    assertTrue(BossCombatPhase.ATTACKING in observedPhases)
    assertTrue(BossCombatPhase.RECOVERY in observedPhases)
    assertEquals(BossCombatPhase.VULNERABLE, state.activeBoss!!.phase)

    // Position boss between Sonic (slot 0) and Knuckles (slot 2) during VULNERABLE so both connect!
    val sonicPos = state.stage.terrainSim.worldPositionOf(0)
    val knucklesPos = state.stage.terrainSim.worldPositionOf(2)
    val midX = (sonicPos.x + knucklesPos.x) * 0.5f
    state = state.copy(
      activeBoss = state.activeBoss.copy(x = midX, y = sonicPos.y + 40f),
    )
    // Sonic base damage 18 * 2.0 vulnerable multiplier = 36; Knuckles 28 * 2.0 = 56 -> total 92 >= 80 -> DEFEATED!
    state = state.requestCharacterAttack(0).first
    state = state.requestCharacterAttack(1).first
    state = state.requestCharacterAttack(2).first
    val killTick = state.advance(stepSec)
    state = killTick.state

    val bossHits = killTick.combatEvents.filterIsInstance<CombatEvent.DamageDealtToBoss>()
    assertTrue(bossHits.any { it.wasVulnerableWindow })
    assertNotNull(killTick.bossEncounterCompleted)
    assertEquals(StageLifecycleState.RUNNING, state.stage.stageLifecycle)
    assertNull(state.activeBoss)
    assertEquals(25, state.survival.ringsHeld)
    assertEquals(1, state.stage.permanentProgression.collectedRewardTotals["chaos_medal"])
    assertEquals(200, state.rewardLedger.xpByCharacterId[SquadCharacterIds.TAILS])
  }

  @Test
  fun bossBehaviorRegistry_supportsCustomBossHandler() {
    var invoked = false
    val customBossHandler = object : BossBehaviorHandler {
      override val behaviorId: String = "custom_boss_ai"
      override fun stepBoss(
        boss: BossRuntimeState,
        definition: BossDefinition,
        aliveTargets: List<CombatSquadTarget>,
        stepSeconds: Double,
      ): BossBehaviorStepResult {
        invoked = true
        return BossBehaviorStepResult(
          updatedBoss = boss.copy(x = boss.clampX(boss.x + 5000f, definition.halfWidth)),
        )
      }
    }
    val def = BossDefinition(
      bossId = "custom_boss",
      displayLabel = "Custom Boss",
      maxHp = 100,
      patterns = listOf(BossAttackPattern(id = "noop", damage = 0, projectileCount = 0)),
      behaviorId = "custom_boss_ai",
    )
    val trigger = BossArenaTriggerDefinition("enc_c", "custom_boss", 200f, 150f, 700f)
    val stage = buildFlatStage(
      scrollSpeed = 400f,
      extendedCatalog = StageExtendedObjectCatalog(bossArenaTriggers = listOf(trigger)),
    )
    var state = StageCombatState.forStage(
      stage = stage,
      bossDefinitions = mapOf("custom_boss" to def),
      bossBehaviorRegistry = BossBehaviorRegistry.default().withHandler(customBossHandler),
    ).start().first

    repeat(30) { state = state.advance(stepSec).state }
    assertTrue(invoked)
    assertTrue(state.activeBoss!!.x <= 700f - def.halfWidth)
  }

  // ---------------------------------------------------------------------------
  // 5. Survival: Damage Isolation, Ring Protection, Scatter & Recovery, Revival
  // ---------------------------------------------------------------------------

  @Test
  fun survival_isolatesPerCharacterDamageHandlesRingScatterRecoveryAndRevival() {
    val cfg = SurvivalConfig(
      defaultMaxHp = 100,
      defaultInvulnerabilitySeconds = 0.5,
      maxScatteredRingsPerHit = 5,
      scatteredRingLifetimeSeconds = 3.0,
      scatteredRingPickupDelaySeconds = 0.15,
      squadFailurePolicy = SquadFailurePolicy.ALL_MEMBERS_DEFEATED,
    )
    val stage = buildFlatStage(scrollSpeed = 10f)
    val combat = StageCombatState.forStage(stage = stage, survivalConfig = cfg, initialRings = 8)

    // Hit slot 0 while holding 8 rings: drops 5 scattered rings, 0 HP lost, slots 1/2 untouched.
    val (afterRingHit, ringRes) = combat.survival.applyHitToSlot(
      slotIndex = 0,
      sourceId = "spike_1",
      damageAmount = 40,
      worldX = combat.stage.terrainSim.worldPositionOf(0).x,
      worldY = combat.stage.terrainSim.worldPositionOf(0).y,
      config = cfg,
    )
    assertEquals(0, ringRes.hpLost)
    assertEquals(5, ringRes.ringsLost)
    assertEquals(3, afterRingHit.ringsHeld)
    assertEquals(5, afterRingHit.scatteredRings.size)
    assertEquals(100, afterRingHit.members[0].currentHp)
    assertEquals(100, afterRingHit.members[1].currentHp)
    assertEquals(100, afterRingHit.members[2].currentHp)

    // Duplicate hit immediately during invulnerability window must be blocked cleanly.
    val (_, blockedRes) = afterRingHit.applyHitToSlot(
      slotIndex = 0,
      sourceId = "spike_1",
      damageAmount = 50,
      worldX = 0f,
      worldY = 0f,
      config = cfg,
    )
    assertTrue(blockedRes.wasBlockedByInvulnerability)
    assertEquals(0, blockedRes.hpLost)

    // Verify scattered rings become recoverable after pickupDelay elapses.
    var recoveredState = combat.copy(survival = afterRingHit.copy(ringsHeld = 0)).start().first
    val slot0Pos = recoveredState.stage.terrainSim.worldPositionOf(0)
    recoveredState = recoveredState.copy(
      survival = recoveredState.survival.copy(
        scatteredRings = listOf(
          recoveredState.survival.scatteredRings.first().copy(
            x = slot0Pos.x,
            y = slot0Pos.y + 20f,
            velocityX = 0f,
            velocityY = 0f,
            pickupDelayRemainingSeconds = 0.05,
          ),
        ),
      ),
    )
    var recoveredEvents = 0
    repeat(10) {
      val tick = recoveredState.advance(stepSec)
      recoveredState = tick.state
      recoveredEvents += tick.combatEvents.count {
        it is CombatEvent.RingCollected && it.wasScatteredRecovery
      }
    }
    assertEquals(1, recoveredEvents)
    assertEquals(1, recoveredState.survival.ringsHeld)

    // Direct HP hit on slot 0 with 0 rings leaves slots 1 and 2 at full HP; healing & revival work.
    val (afterDirectHit, directRes) = recoveredState.survival.copy(
      ringsHeld = 0,
      members = recoveredState.survival.members.map { it.copy(invulnerabilityRemainingSeconds = 0.0, hitSourceCooldowns = emptyMap()) },
    ).applyHitToSlot(0, "hazard_a", 120, 0f, 0f, cfg)
    assertTrue(directRes.newlyDefeated)
    assertEquals(0, afterDirectHit.members[0].currentHp)
    assertEquals(100, afterDirectHit.members[1].currentHp)
    assertEquals(100, afterDirectHit.members[2].currentHp)
    assertFalse(afterDirectHit.isSquadFailed) // ALL_MEMBERS_DEFEATED policy

    // Revive slot 0 cleanly.
    val (afterRevive, revivedEvent) = recoveredState.copy(survival = afterDirectHit).reviveCharacter(0, 0.6f)
    assertNotNull(revivedEvent)
    assertEquals(60, afterRevive.survival.members[0].currentHp)
    assertTrue(afterRevive.survival.members[0].isAlive)

    // Heal slot 0 independently.
    val (afterHeal, healedEvent) = afterRevive.healCharacter(0, 25)
    assertNotNull(healedEvent)
    assertEquals(85, afterHeal.survival.members[0].currentHp)
    assertEquals(100, afterHeal.survival.members[1].currentHp)
  }

  // ---------------------------------------------------------------------------
  // 6. Squad Failure, Attack Interruption, Checkpoint Recovery & Determinism
  // ---------------------------------------------------------------------------

  @Test
  fun simultaneousAttackAndDamage_interruptsAttackTriggersSquadFailureAndRecoversAtCheckpoint() {
    val cfg = SurvivalConfig(
      defaultMaxHp = 30,
      squadFailurePolicy = SquadFailurePolicy.ANY_MEMBER_DEFEATED,
    )
    val startStage = buildFlatStage(
      scrollSpeed = 10f,
      objectCatalog = WorldInteractiveObjectCatalog(
        hazards = listOf(
          HazardDefinition(
            id = "lethal_spike",
            hazardKind = "spikes",
            x = 0f, // updated below to Sonic's exact X
            y = 160f,
            damage = 40,
          ),
        ),
      ),
    )
    val sonicPos = startStage.terrainSim.worldPositionOf(0)
    val stageWithCheckpoint = startStage.copy(
      terrainSim = startStage.terrainSim.copy(
        objectCatalog = WorldInteractiveObjectCatalog(
          hazards = listOf(
            HazardDefinition(
              id = "lethal_spike",
              hazardKind = "spikes",
              x = sonicPos.x,
              y = sonicPos.y,
              damage = 40,
            ),
          ),
        ),
        interactionState = startStage.terrainSim.interactionState.copy(
          activeCheckpoint = CheckpointSnapshot(
            checkpointId = "cp_1",
            orderIndex = 0,
            respawnProgressionX = 450f,
            respawnY = 160f,
          ),
        ),
      ),
    )
    var state = StageCombatState.forStage(
      stage = stageWithCheckpoint,
      survivalConfig = cfg,
      initialRings = 0,
    ).start().first

    // Start Sonic attacking right as he hits the lethal spike in the same fixed step.
    state = state.requestCharacterAttack(0).first
    assertEquals(CharacterAttackPhase.ACTIVE, state.combatStates[0].phase)

    val tick = state.advance(stepSec)
    state = tick.state

    assertTrue(tick.combatEvents.any { it is CombatEvent.AttackInterrupted && it.slotIndex == 0 })
    assertTrue(tick.combatEvents.any { it is CombatEvent.CharacterDefeated && it.slotIndex == 0 })
    assertTrue(tick.combatEvents.any { it is CombatEvent.SquadFailure })
    assertEquals(StageLifecycleState.FAILED, state.stage.stageLifecycle)

    // Pre-claim a permanent reward and verify checkpoint recovery preserves it.
    val (ledgerWithReward, _) = state.rewardLedger.claimOnce(
      GameplayRewardEvent("perm_reward_1", "test", "src_1", ringsAwarded = 10, experienceAwarded = 50),
      xpRecipients = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD,
    )
    state = state.copy(rewardLedger = ledgerWithReward)

    val recovered = state.recoverAtCheckpoint()
    assertEquals(StageLifecycleState.RUNNING, recovered.stage.stageLifecycle)
    assertEquals(450f, recovered.stage.terrainSim.foundation.progression.positionX, 0.001f)
    assertFalse(recovered.survival.isSquadFailed)
    assertEquals(3, recovered.survival.aliveCount)
    assertTrue("perm_reward_1" in recovered.rewardLedger.claimedRewardKeys)
    assertEquals(50, recovered.rewardLedger.xpByCharacterId[SquadCharacterIds.SONIC])
  }

  @Test
  fun rewardLedger_enforcesExactlyOnceRewardsAcrossDuplicateClaimsAndTransitions() {
    val ledger0 = GameplayRewardLedger()
    val ev = GameplayRewardEvent(
      rewardKey = "enemy_defeat:e1",
      sourceKind = "enemy_defeat",
      sourceId = "e1",
      ringsAwarded = 5,
      experienceAwarded = 30,
      bonusItems = mapOf("emerald_shard" to 1),
    )
    val (ledger1, first) = ledger0.claimOnce(ev, xpRecipients = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD)
    assertNotNull(first.first)
    assertEquals(3, first.second.size)
    assertEquals(5, ledger1.totalRingsEarned)
    assertEquals(30, ledger1.totalExperienceEarned)
    assertEquals(1, ledger1.bonusItemTotals["emerald_shard"])

    // Duplicate claim with same rewardKey must be a strict no-op.
    val (ledger2, duplicate) = ledger1.claimOnce(ev, xpRecipients = SquadCharacterIds.DEFAULT_DEPLOYED_SQUAD)
    assertNull(duplicate.first)
    assertTrue(duplicate.second.isEmpty())
    assertEquals(ledger1, ledger2)
  }

  @Test
  fun collectibleRings_syncStrictlyOnceIntoSurvivalAndCombatSimulationIsDeterministic() {
    fun runScenario(): StageCombatState {
      val tempStage = buildFlatStage(scrollSpeed = 300f)
      val leadX = tempStage.terrainSim.worldPositionOf(0).x
      val groundY = tempStage.terrainSim.squad.initialGroundY
      val base = buildFlatStage(
        scrollSpeed = 300f,
        objectCatalog = WorldInteractiveObjectCatalog(
          collectibles = listOf(
            CollectibleDefinition(
              id = "ring_line_1",
              itemKind = "ring",
              value = 10,
              x = leadX + 100f,
              y = groundY + 24f,
            ),
          ),
        ),
      )
      var sim = StageCombatState.forStage(
        stage = base,
        pendingSpawns = listOf(
          EnemySpawnDefinition("e_det", "badnik_ground_patrol", spawnX = leadX + 420f, spawnY = groundY + 24f),
        ),
      ).start().first
      repeat(45) {
        sim = sim.advance(stepSec).state
      }
      return sim
    }

    val runA = runScenario()
    val runB = runScenario()
    assertEquals(runA.survival.ringsHeld, runB.survival.ringsHeld)
    assertEquals(runA.activeEnemies, runB.activeEnemies)
    assertEquals(runA.combatStates, runB.combatStates)
    assertEquals(runA.rewardLedger, runB.rewardLedger)
    assertTrue("Collectible ring must be synced into survival pool.", runA.survival.ringsHeld >= 10)
    assertEquals(1, runA.rewardLedger.claimedRewardKeys.count { it == "collectible:ring_line_1" })
  }
}
