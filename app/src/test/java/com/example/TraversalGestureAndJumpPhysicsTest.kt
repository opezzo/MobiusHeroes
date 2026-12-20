package com.example

import com.example.domain.level.LevelDimensions
import com.example.domain.simulation.CharacterMovementState
import com.example.domain.simulation.CharacterTraversalSimulationState
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.GestureInputRejection
import com.example.domain.simulation.GestureRecognitionPhase
import com.example.domain.simulation.GroundContactInput
import com.example.domain.simulation.JumpKind
import com.example.domain.simulation.JumpPhysicsConfig
import com.example.domain.simulation.JumpProfile
import com.example.domain.simulation.MovementStateTransition
import com.example.domain.simulation.TouchEvent
import com.example.domain.simulation.TouchEventType
import com.example.domain.simulation.TraversalGestureCommand
import com.example.domain.simulation.TraversalGestureConfig
import com.example.domain.simulation.TraversalGestureState
import com.example.domain.simulation.VerticalPhysicsState
import com.example.domain.simulation.ViewportDimensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TraversalGestureAndJumpPhysicsTest {

  // ---- GESTURE RECOGNITION TESTS ----

  @Test
  fun `quick tap resolves as a single ShortJump after double-tap window expires`() {
    val config = TraversalGestureConfig(holdDurationMs = 220L, doubleTapWindowMs = 200L, maxTapDurationMs = 219L)
    var state = TraversalGestureState(config = config)

    val down = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 100L))
    assertTrue(down.commands.isEmpty())
    state = down.state

    val up = state.onTouchEvent(TouchEvent(TouchEventType.UP, 180L))
    assertTrue("First tap should wait for double-tap window", up.commands.isEmpty())
    assertTrue(up.state.phase is GestureRecognitionPhase.AwaitingDoubleTap)
    state = up.state

    // Exact boundary: 180 + 200 = 380 -> still inside window
    val atBoundary = state.advanceTime(380L)
    assertTrue(atBoundary.commands.isEmpty())
    state = atBoundary.state

    // 1 ms past boundary -> resolves exactly one ShortJump
    val pastBoundary = state.advanceTime(381L)
    assertEquals(1, pastBoundary.commands.size)
    assertTrue(pastBoundary.commands.single() is TraversalGestureCommand.ShortJump)
    assertEquals(GestureRecognitionPhase.Idle, pastBoundary.state.phase)

    // Further time advances emit no duplicate commands
    val later = pastBoundary.state.advanceTime(1000L)
    assertTrue(later.commands.isEmpty())
  }

  @Test
  fun `double tap emits exactly one RequestAerialAbility and zero ShortJumps`() {
    val config = TraversalGestureConfig(holdDurationMs = 220L, doubleTapWindowMs = 200L, maxTapDurationMs = 219L)
    var state = TraversalGestureState(config = config)
    val emitted = mutableListOf<TraversalGestureCommand>()

    fun feed(type: TouchEventType, t: Long) {
      val res = state.onTouchEvent(TouchEvent(type, t))
      assertFalse(res.wasRejected)
      emitted.addAll(res.commands)
      state = res.state
    }

    feed(TouchEventType.DOWN, 0L)
    feed(TouchEventType.UP, 70L)
    // Second tap at exact boundary: 70 + 200 = 270ms
    feed(TouchEventType.DOWN, 270L)
    feed(TouchEventType.UP, 330L)

    val settled = state.advanceTime(800L)
    emitted.addAll(settled.commands)

    assertEquals(1, emitted.size)
    assertTrue(
      "Double tap must emit RequestAerialAbility only, got $emitted",
      emitted.single() is TraversalGestureCommand.RequestAerialAbility,
    )
    assertFalse(emitted.any { it is TraversalGestureCommand.ShortJump })
  }

  @Test
  fun `press and hold emits LongJump once and release does not produce an extra tap`() {
    val config = TraversalGestureConfig(holdDurationMs = 220L, doubleTapWindowMs = 200L, maxTapDurationMs = 219L)
    var state = TraversalGestureState(config = config)

    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 100L)).state

    // 1 ms before hold threshold -> not yet triggered
    val beforeThreshold = state.advanceTime(319L)
    assertTrue(beforeThreshold.commands.isEmpty())
    state = beforeThreshold.state

    // Exact hold threshold (100 + 220 = 320ms) -> emits LongJump once
    val atThreshold = state.advanceTime(320L)
    assertEquals(1, atThreshold.commands.size)
    assertTrue(atThreshold.commands.single() is TraversalGestureCommand.LongJump)
    assertTrue(atThreshold.state.phase is GestureRecognitionPhase.HoldConsumed)
    state = atThreshold.state

    // Continued holding emits nothing further
    val stillHolding = state.advanceTime(900L)
    assertTrue(stillHolding.commands.isEmpty())
    state = stillHolding.state

    // Release after hold does NOT trigger a ShortJump or second LongJump
    val released = state.onTouchEvent(TouchEvent(TouchEventType.UP, 950L))
    assertTrue(released.commands.isEmpty())
    assertEquals(GestureRecognitionPhase.Idle, released.state.phase)

    val afterRelease = released.state.advanceTime(1500L)
    assertTrue(afterRelease.commands.isEmpty())
  }

  @Test
  fun `release at or past holdDuration without intermediate tick emits LongJump once`() {
    val config = TraversalGestureConfig(holdDurationMs = 220L, doubleTapWindowMs = 200L, maxTapDurationMs = 219L)
    var state = TraversalGestureState(config = config)

    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 50L)).state
    // Release at exact hold boundary (50 + 220 = 270)
    val upAtHold = state.onTouchEvent(TouchEvent(TouchEventType.UP, 270L))
    assertEquals(1, upAtHold.commands.size)
    assertTrue(upAtHold.commands.single() is TraversalGestureCommand.LongJump)
    assertEquals(GestureRecognitionPhase.Idle, upAtHold.state.phase)
  }

  @Test
  fun `cancellation clears active and pending gesture states without emitting commands`() {
    var state = TraversalGestureState()

    // Cancel during press
    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 10L)).state
    val cancelPress = state.onTouchEvent(TouchEvent(TouchEventType.CANCEL, 60L))
    assertTrue(cancelPress.commands.isEmpty())
    assertEquals(GestureRecognitionPhase.Idle, cancelPress.state.phase)

    // Cancel while awaiting double tap
    state = cancelPress.state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 100L)).state
    state = state.onTouchEvent(TouchEvent(TouchEventType.UP, 150L)).state
    val cancelPending = state.onTouchEvent(TouchEvent(TouchEventType.CANCEL, 200L))
    assertTrue(cancelPending.commands.isEmpty())
    assertEquals(GestureRecognitionPhase.Idle, cancelPending.state.phase)
    assertTrue(cancelPending.state.advanceTime(600L).commands.isEmpty())
  }

  @Test
  fun `out-of-order timestamps, unexpected events, and invalid configs are rejected explicitly`() {
    // Invalid gesture configurations
    assertThrows(IllegalArgumentException::class.java) { TraversalGestureConfig(holdDurationMs = 0L) }
    assertThrows(IllegalArgumentException::class.java) { TraversalGestureConfig(doubleTapWindowMs = -10L) }
    assertThrows(IllegalArgumentException::class.java) {
      TraversalGestureConfig(holdDurationMs = 200L, maxTapDurationMs = 200L)
    }
    assertThrows(IllegalArgumentException::class.java) { TouchEvent(TouchEventType.DOWN, -1L) }

    var state = TraversalGestureState()
    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 200L)).state

    // Out-of-order touch timestamp rejected
    val outOfOrder = state.onTouchEvent(TouchEvent(TouchEventType.UP, 150L))
    assertTrue(outOfOrder.wasRejected)
    assertTrue(outOfOrder.rejection is GestureInputRejection.OutOfOrderTimestamp)
    assertEquals(state, outOfOrder.state)

    // Out-of-order advanceTime rejected
    val outOfOrderClock = state.advanceTime(199L)
    assertTrue(outOfOrderClock.wasRejected)
    assertTrue(outOfOrderClock.rejection is GestureInputRejection.OutOfOrderTimestamp)

    // Duplicate DOWN while already pressing rejected
    val dupDown = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 200L))
    assertTrue(dupDown.wasRejected)
    assertTrue(dupDown.rejection is GestureInputRejection.UnexpectedEvent)

    // UP while Idle rejected
    val idleUp = TraversalGestureState().onTouchEvent(TouchEvent(TouchEventType.UP, 50L))
    assertTrue(idleUp.wasRejected)
    assertTrue(idleUp.rejection is GestureInputRejection.UnexpectedEvent)
  }

  @Test
  fun `multiple independent gesture sequences resolve cleanly in series`() {
    var state = TraversalGestureState()
    val emitted = mutableListOf<TraversalGestureCommand>()

    // 1. Quick tap
    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
    state = state.onTouchEvent(TouchEvent(TouchEventType.UP, 60L)).state
    val r1 = state.advanceTime(300L)
    emitted.addAll(r1.commands)
    state = r1.state

    // 2. Press and hold
    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 400L)).state
    val r2 = state.advanceTime(650L)
    emitted.addAll(r2.commands)
    state = r2.state.onTouchEvent(TouchEvent(TouchEventType.UP, 700L)).state

    // 3. Double tap
    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 800L)).state
    state = state.onTouchEvent(TouchEvent(TouchEventType.UP, 860L)).state
    state = state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 940L)).state
    val r3 = state.onTouchEvent(TouchEvent(TouchEventType.UP, 1000L))
    emitted.addAll(r3.commands)

    assertEquals(3, emitted.size)
    assertTrue(emitted[0] is TraversalGestureCommand.ShortJump)
    assertTrue(emitted[1] is TraversalGestureCommand.LongJump)
    assertTrue(emitted[2] is TraversalGestureCommand.RequestAerialAbility)
  }

  // ---- JUMP & GRAVITY PHYSICS TESTS ----

  @Test
  fun `short and long jump profiles produce distinct initial impulses, apex heights, and airtimes`() {
    val config = JumpPhysicsConfig()
    val dt = 1.0 / 60.0
    val groundY = 192f

    data class TrajectoryMetrics(val maxY: Float, val airSteps: Int)

    fun simulateJump(kind: JumpKind): TrajectoryMetrics {
      var physics = VerticalPhysicsState(config = config, positionY = groundY)
      val launch = physics.requestJump(kind)
      assertTrue(launch.accepted)
      assertEquals(config.profileFor(kind).initialImpulseUnitsPerSec, launch.state.velocityY, 1e-4f)
      assertEquals(MovementStateTransition(CharacterMovementState.GROUNDED, CharacterMovementState.JUMP_ASCENDING), launch.stateTransition)
      physics = launch.state

      var peakY = groundY
      var steps = 0
      while (physics.isAirborne && steps < 200) {
        val step = physics.advanceStep(dt, GroundContactInput.GroundedAt(groundY))
        physics = step.state
        if (physics.positionY > peakY) peakY = physics.positionY
        steps++
      }
      assertTrue("Jump must land within 200 steps", physics.isGrounded)
      return TrajectoryMetrics(maxY = peakY, airSteps = steps)
    }

    val shortMetrics = simulateJump(JumpKind.SHORT)
    val longMetrics = simulateJump(JumpKind.LONG)

    assertTrue("Short jump must lift above ground", shortMetrics.maxY > groundY + 80f)
    assertTrue("Long jump peak (${longMetrics.maxY}) must exceed short jump peak (${shortMetrics.maxY})", longMetrics.maxY > shortMetrics.maxY + 80f)
    assertTrue("Long jump airtime (${longMetrics.airSteps}) must exceed short jump airtime (${shortMetrics.airSteps})", longMetrics.airSteps > shortMetrics.airSteps)
  }

  @Test
  fun `gravity transitions cleanly from ascending through apex to descending and lands on explicit ground contact`() {
    val config = JumpPhysicsConfig(
      gravityUnitsPerSecSq = 2000f,
      shortJumpProfile = JumpProfile("short", 400f),
      longJumpProfile = JumpProfile("long", 800f),
    )
    var physics = VerticalPhysicsState(config = config, positionY = 100f)

    // Launch short jump (v0 = 400, g = 2000 -> apex at t = 0.20s, peak = 140f, land at t = 0.40s)
    physics = physics.requestJump(JumpKind.SHORT).state
    assertTrue(physics.isAirborne && physics.isAscending)

    // Reject mid-air second jump request
    assertFalse(physics.requestJump(JumpKind.LONG).accepted)

    var sawApex = false
    var sawDescendingTransition = false
    var sawLanding = false
    val dt = 0.02 // 50 Hz exact -> 10 steps to apex, 20 steps to land

    for (i in 1..25) {
      val res = physics.advanceStep(dt, GroundContactInput.GroundedAt(100f))
      physics = res.state
      if (res.reachedApex) sawApex = true
      if (res.stateTransition == MovementStateTransition(CharacterMovementState.JUMP_ASCENDING, CharacterMovementState.JUMP_DESCENDING)) {
        sawDescendingTransition = true
      }
      if (res.landed) {
        sawLanding = true
        assertEquals(100f, physics.positionY, 1e-3f)
        assertEquals(0f, physics.velocityY, 1e-4f)
        assertEquals(CharacterMovementState.GROUNDED, physics.movementState)
        assertEquals(20, i)
        break
      }
    }

    assertTrue("Expected apex detection", sawApex)
    assertTrue("Expected ASCENDING -> DESCENDING transition", sawDescendingTransition)
    assertTrue("Expected explicit ground-contact landing", sawLanding)

    // Stepping off ground (Airborne contact while grounded) enters JUMP_DESCENDING
    val dropOff = physics.advanceStep(dt, GroundContactInput.Airborne)
    assertEquals(CharacterMovementState.JUMP_DESCENDING, dropOff.state.movementState)
    assertTrue(dropOff.state.positionY < 100f)
    assertTrue(dropOff.state.velocityY < 0f)
  }

  @Test
  fun `invalid physics configurations and inputs are rejected cleanly`() {
    assertThrows(IllegalArgumentException::class.java) { JumpPhysicsConfig(gravityUnitsPerSecSq = 0f) }
    assertThrows(IllegalArgumentException::class.java) { JumpPhysicsConfig(gravityUnitsPerSecSq = -500f) }
    assertThrows(IllegalArgumentException::class.java) { JumpPhysicsConfig(maxFallSpeedUnitsPerSec = 0f) }
    assertThrows(IllegalArgumentException::class.java) {
      JumpPhysicsConfig(
        shortJumpProfile = JumpProfile("short", 700f),
        longJumpProfile = JumpProfile("long", 700f),
      )
    }
    assertThrows(IllegalArgumentException::class.java) { JumpProfile("", 500f) }
    assertThrows(IllegalArgumentException::class.java) { JumpProfile("bad", -10f) }
    assertThrows(IllegalArgumentException::class.java) { GroundContactInput.GroundedAt(Float.NaN) }
    assertThrows(IllegalArgumentException::class.java) { VerticalPhysicsState().advanceStep(-0.01) }
  }

  @Test
  fun `repeated deterministic physics steps produce identical trajectories and respect terminal fall speed`() {
    val config = JumpPhysicsConfig(maxFallSpeedUnitsPerSec = 500f)

    fun runDrop(): VerticalPhysicsState {
      var p = VerticalPhysicsState(config = config, positionY = 1000f)
      p = p.requestJump(JumpKind.SHORT).state
      repeat(90) {
        p = p.advanceStep(1.0 / 60.0, GroundContactInput.Airborne).state
      }
      return p
    }

    val runA = runDrop()
    val runB = runDrop()
    assertEquals(runA, runB)
    assertEquals(-500f, runA.velocityY, 1e-4f)
  }

  // ---- PHASE 3A INTEGRATION TESTS ----

  @Test
  fun `gesture commands drive short jump, long jump, and aerial request through Phase 3A fixed steps`() {
    val dims = LevelDimensions(9600f, 1200f, 192f, 420f)
    val viewport = ViewportDimensions(1280f, 720f)
    val clockCfg = FixedTimestepConfig.fromSeconds(0.02, maxFrameDeltaSeconds = 0.25, maxCatchUpStepsPerAdvance = 10)
    val ground = GroundContactInput.GroundedAt(192f)

    // 1. Quick tap -> ShortJump after double-tap window expires via Phase 3A fixed steps
    var shortSim = CharacterTraversalSimulationState.forLevelDimensions(dims, viewport, clockCfg).start().state
    shortSim = shortSim.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
    shortSim = shortSim.onTouchEvent(TouchEvent(TouchEventType.UP, 60L)).state
    val shortTick = shortSim.advance(0.24, ground) // 12 steps? capped at 10 -> 200ms -> clock at 260ms, still within 60+200=260ms
    val shortResolve = shortTick.state.advance(0.04, ground) // clock at 300ms > 260ms -> ShortJump!
    assertTrue(shortResolve.emittedCommands.any { it is TraversalGestureCommand.ShortJump })
    assertTrue(shortResolve.state.verticalPhysics.isAirborne)
    assertEquals(JumpKind.SHORT, shortResolve.state.verticalPhysics.activeJumpKind)

    // 2. While airborne, double tap records RequestAerialAbility cleanly without crashing or changing speed
    var airSim = shortResolve.state
    val baseT = airSim.gestureClockNanos / 1_000_000L
    airSim = airSim.onTouchEvent(TouchEvent(TouchEventType.DOWN, baseT + 10L)).state
    airSim = airSim.onTouchEvent(TouchEvent(TouchEventType.UP, baseT + 40L)).state
    airSim = airSim.onTouchEvent(TouchEvent(TouchEventType.DOWN, baseT + 90L)).state
    val doubleTapRes = airSim.onTouchEvent(TouchEvent(TouchEventType.UP, baseT + 120L))
    assertEquals(1, doubleTapRes.aerialAbilityRequests.size)
    assertTrue(doubleTapRes.aerialAbilityRequests.single().wasAirborne)

    // 3. Press-and-hold -> LongJump on fixed-step advancement
    var longSim = CharacterTraversalSimulationState.forLevelDimensions(dims, viewport, clockCfg).start().state
    longSim = longSim.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
    val holdRes = longSim.advance(0.24, ground) // 10 steps -> 200ms
    val holdTrigger = holdRes.state.advance(0.04, ground) // +40ms -> 240ms >= 220ms -> LongJump!
    assertTrue(holdTrigger.emittedCommands.any { it is TraversalGestureCommand.LongJump })
    assertEquals(JumpKind.LONG, holdTrigger.state.verticalPhysics.activeJumpKind)
  }

  @Test
  fun `physics is independent of display refresh rate and automatic horizontal scroll is independent of jumping`() {
    val dims = LevelDimensions(9600f, 1200f, 192f, 420f)
    val viewport = ViewportDimensions(1280f, 720f)
    val clockCfg = FixedTimestepConfig.fromSeconds(0.02, maxFrameDeltaSeconds = 0.25, maxCatchUpStepsPerAdvance = 10)
    val ground = GroundContactInput.GroundedAt(192f)

    fun runForOneSecond(displayFps: Int, launchLongJump: Boolean): CharacterTraversalSimulationState {
      var sim = CharacterTraversalSimulationState.forLevelDimensions(dims, viewport, clockCfg).start().state
      if (launchLongJump) {
        // Trigger LongJump directly at t=0 via a 220ms hold completion before advancing
        sim = sim.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
        sim = sim.onTouchEvent(TouchEvent(TouchEventType.UP, 220L)).state
        assertEquals(JumpKind.LONG, sim.verticalPhysics.activeJumpKind)
      }
      val dt = 1.0 / displayFps.toDouble()
      repeat(displayFps) {
        sim = sim.advance(dt, ground).state
      }
      return sim
    }

    val jumpAt25Fps = runForOneSecond(displayFps = 25, launchLongJump = true)
    val jumpAt50Fps = runForOneSecond(displayFps = 50, launchLongJump = true)
    val jumpAt100Fps = runForOneSecond(displayFps = 100, launchLongJump = true)
    val groundedAt50Fps = runForOneSecond(displayFps = 50, launchLongJump = false)

    // Display refresh-rate independence for both X and Y
    assertEquals(jumpAt25Fps.worldPosition.x, jumpAt50Fps.worldPosition.x, 1e-3f)
    assertEquals(jumpAt50Fps.worldPosition.x, jumpAt100Fps.worldPosition.x, 1e-3f)
    assertEquals(jumpAt25Fps.worldPosition.y, jumpAt50Fps.worldPosition.y, 1e-3f)
    assertEquals(jumpAt50Fps.worldPosition.y, jumpAt100Fps.worldPosition.y, 1e-3f)
    assertEquals(jumpAt50Fps.verticalPhysics.movementState, jumpAt100Fps.verticalPhysics.movementState)

    // Automatic horizontal progression is 100% independent of vertical jumping
    assertEquals(420f, groundedAt50Fps.worldPosition.x, 1e-3f)
    assertEquals(groundedAt50Fps.worldPosition.x, jumpAt50Fps.worldPosition.x, 1e-3f)
  }

  @Test
  fun `paused lifecycle freezes vertical physics and scrolling and restart resets cleanly`() {
    val dims = LevelDimensions(9600f, 1200f, 192f, 400f)
    val viewport = ViewportDimensions(1280f, 720f)
    val clockCfg = FixedTimestepConfig.fromSeconds(0.02)
    val ground = GroundContactInput.GroundedAt(192f)

    var sim = CharacterTraversalSimulationState.forLevelDimensions(dims, viewport, clockCfg).start().state
    sim = sim.onTouchEvent(TouchEvent(TouchEventType.DOWN, 0L)).state
    sim = sim.onTouchEvent(TouchEvent(TouchEventType.UP, 220L)).state // launches LongJump
    sim = sim.advance(0.10, ground).state // 5 fixed steps airborne

    val frozenPos = sim.worldPosition
    val frozenVelY = sim.verticalPhysics.velocityY
    assertTrue(sim.verticalPhysics.isAirborne)
    assertTrue(frozenPos.y > 192f)

    // Pause -> advancing time and touch events do nothing
    sim = sim.pause().state
    val pausedTick = sim.advance(1.0, ground)
    assertTrue(pausedTick.foundationTick.ignoredBecauseNotRunning)
    assertEquals(frozenPos, pausedTick.state.worldPosition)
    assertEquals(frozenVelY, pausedTick.state.verticalPhysics.velocityY, 1e-5f)
    val pausedTouch = pausedTick.state.onTouchEvent(TouchEvent(TouchEventType.DOWN, 500L))
    assertTrue(pausedTouch.ignoredBecauseNotRunning)

    // Resume continues from exact frozen state
    sim = pausedTick.state.resume().state
    val postResume = sim.advance(0.02, ground)
    assertEquals(1, postResume.foundationTick.stepsExecuted)
    assertTrue(postResume.state.worldPosition.x > frozenPos.x)

    // Stop + Restart resets to initial grounded baseline cleanly
    val restarted = postResume.state.stop().state.restart().state
    assertNotNull(restarted)
    assertEquals(0f, restarted.worldPosition.x, 1e-4f)
    assertEquals(192f, restarted.worldPosition.y, 1e-4f)
    assertEquals(CharacterMovementState.GROUNDED, restarted.verticalPhysics.movementState)
    assertEquals(0f, restarted.verticalPhysics.velocityY, 1e-4f)
  }
}
