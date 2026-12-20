package com.example

import com.example.domain.level.LevelDimensions
import com.example.domain.simulation.AutoScrollConfig
import com.example.domain.simulation.AutoScrollState
import com.example.domain.simulation.FixedTimestepClockState
import com.example.domain.simulation.FixedTimestepConfig
import com.example.domain.simulation.LifecycleTransitionResult
import com.example.domain.simulation.ScreenPoint
import com.example.domain.simulation.SimulationCamera
import com.example.domain.simulation.SimulationFoundationState
import com.example.domain.simulation.SimulationLifecycleEvent
import com.example.domain.simulation.SimulationLifecycleMachine
import com.example.domain.simulation.SimulationLifecycleState
import com.example.domain.simulation.VerticalCameraAnchor
import com.example.domain.simulation.ViewportDimensions
import com.example.domain.simulation.WorldBounds
import com.example.domain.simulation.WorldPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulationFoundationTest {

  // ---- COORDINATE SYSTEM ----

  @Test
  fun `worldToScreen maps positive X right and positive Y upward into viewport pixels`() {
    val camera = SimulationCamera(
      position = WorldPoint(x = 500f, y = 300f),
      viewport = ViewportDimensions(widthPx = 1000f, heightPx = 600f),
      pixelsPerWorldUnit = 2.0f,
      zoom = 1.0f,
    )

    // Camera center projects to exact viewport center
    val center = camera.worldToScreen(WorldPoint(500f, 300f))
    assertEquals(500f, center.xPx, 1e-4f)
    assertEquals(300f, center.yPx, 1e-4f)

    // Moving +50 world X moves +100 px right; moving +40 world Y moves -80 px up on screen
    val upperForward = camera.worldToScreen(WorldPoint(550f, 340f))
    assertEquals(600f, upperForward.xPx, 1e-4f)
    assertEquals(220f, upperForward.yPx, 1e-4f)
  }

  @Test
  fun `screenToWorld reverses viewport projection accurately`() {
    val camera = SimulationCamera(
      position = WorldPoint(x = 1200f, y = 400f),
      viewport = ViewportDimensions(widthPx = 1920f, heightPx = 1080f),
      pixelsPerWorldUnit = 1.5f,
      zoom = 1.2f,
    )

    val centerWorld = camera.screenToWorld(ScreenPoint(960f, 540f))
    assertEquals(1200f, centerWorld.x, 1e-3f)
    assertEquals(400f, centerWorld.y, 1e-3f)

    // Top-left screen corner (0, 0) corresponds to (minX, maxY) in world space
    val visible = camera.visibleWorldBounds()
    val topLeftWorld = camera.screenToWorld(ScreenPoint(0f, 0f))
    assertEquals(visible.minX, topLeftWorld.x, 1e-3f)
    assertEquals(visible.maxY, topLeftWorld.y, 1e-3f)

    // Bottom-right screen corner corresponds to (maxX, minY) in world space
    val bottomRightWorld = camera.screenToWorld(ScreenPoint(1920f, 1080f))
    assertEquals(visible.maxX, bottomRightWorld.x, 1e-3f)
    assertEquals(visible.minY, bottomRightWorld.y, 1e-3f)
  }

  @Test
  fun `world-screen-world and screen-world-screen round-trips hold across multiple viewport dimensions`() {
    val viewports = listOf(
      ViewportDimensions(1080f, 2400f), // phone portrait
      ViewportDimensions(2400f, 1080f), // phone landscape
      ViewportDimensions(1840f, 2208f), // foldable inner
      ViewportDimensions(2560f, 1600f), // tablet landscape
    )
    val sampleWorldPoints = listOf(
      WorldPoint(0f, 0f),
      WorldPoint(640f, 192f),
      WorldPoint(4825.5f, 912.25f),
      WorldPoint(9600f, 1200f),
    )

    for (vp in viewports) {
      val camera = SimulationCamera.createForVisibleHeight(
        position = WorldPoint(2400f, 500f),
        viewport = vp,
        visibleWorldHeightUnits = 900f,
        zoom = 1.25f,
      )
      for (wp in sampleWorldPoints) {
        val screen = camera.worldToScreen(wp)
        val roundTripWorld = camera.screenToWorld(screen)
        assertEquals("X round-trip mismatch for $vp", wp.x, roundTripWorld.x, 1e-2f)
        assertEquals("Y round-trip mismatch for $vp", wp.y, roundTripWorld.y, 1e-2f)

        val roundTripScreen = camera.worldToScreen(roundTripWorld)
        assertEquals("screenX round-trip mismatch for $vp", screen.xPx, roundTripScreen.xPx, 1e-2f)
        assertEquals("screenY round-trip mismatch for $vp", screen.yPx, roundTripScreen.yPx, 1e-2f)
      }
    }
  }

  @Test
  fun `invalid viewport dimensions are rejected cleanly`() {
    assertNull(ViewportDimensions.tryCreate(0f, 1080f))
    assertNull(ViewportDimensions.tryCreate(1920f, 0f))
    assertNull(ViewportDimensions.tryCreate(-100f, 600f))
    assertNull(ViewportDimensions.tryCreate(Float.NaN, 600f))
    assertNull(ViewportDimensions.tryCreate(1920f, Float.POSITIVE_INFINITY))
    assertNotNull(ViewportDimensions.tryCreate(1280f, 720f))

    assertThrows(IllegalArgumentException::class.java) { ViewportDimensions(0f, 720f) }
    assertThrows(IllegalArgumentException::class.java) { ViewportDimensions(1280f, -1f) }
    assertThrows(IllegalArgumentException::class.java) { ViewportDimensions(Float.NaN, 720f) }
  }

  // ---- CAMERA ----

  @Test
  fun `invalid camera configurations are rejected`() {
    val vp = ViewportDimensions(1280f, 720f)
    assertThrows(IllegalArgumentException::class.java) {
      SimulationCamera(WorldPoint(0f, 0f), vp, pixelsPerWorldUnit = 0f)
    }
    assertThrows(IllegalArgumentException::class.java) {
      SimulationCamera(WorldPoint(0f, 0f), vp, pixelsPerWorldUnit = -1f)
    }
    assertThrows(IllegalArgumentException::class.java) {
      SimulationCamera(WorldPoint(0f, 0f), vp, zoom = 0f)
    }
    assertThrows(IllegalArgumentException::class.java) {
      SimulationCamera(WorldPoint(0f, 0f), vp, zoom = SimulationCamera.MAX_ZOOM + 1f)
    }
    assertThrows(IllegalArgumentException::class.java) {
      WorldBounds(minX = 500f, maxX = 500f, minY = 0f, maxY = 100f)
    }
    assertThrows(IllegalArgumentException::class.java) {
      WorldPoint(Float.NaN, 0f)
    }
  }

  @Test
  fun `camera bounds clamping, zoom projection, and immutability operate independently of world data`() {
    val worldBounds = WorldBounds(minX = 0f, maxX = 5000f, minY = 0f, maxY = 1200f)
    val initial = SimulationCamera(
      position = WorldPoint(1000f, 600f),
      viewport = ViewportDimensions(1000f, 600f),
      pixelsPerWorldUnit = 1.0f,
      zoom = 1.0f,
      bounds = worldBounds,
    )

    // Attempt to move left past minX = 0 -> clamps centerX to halfVisibleWidth (500f)
    val clampedLeft = initial.movedTo(WorldPoint(50f, 50f))
    assertEquals(500f, clampedLeft.position.x, 1e-4f)
    assertEquals(300f, clampedLeft.position.y, 1e-4f)

    // Attempt to move right past maxX = 5000 -> clamps centerX to 4500f
    val clampedRight = initial.movedTo(WorldPoint(4950f, 1150f))
    assertEquals(4500f, clampedRight.position.x, 1e-4f)
    assertEquals(900f, clampedRight.position.y, 1e-4f)

    // Original camera and worldBounds remain completely unchanged
    assertEquals(WorldPoint(1000f, 600f), initial.position)
    assertEquals(5000f, worldBounds.maxX, 1e-4f)

    // Zooming in 2x halves visible world width & height
    val zoomed = initial.withZoom(2.0f)
    assertEquals(500f, zoomed.visibleWorldWidth, 1e-4f)
    assertEquals(300f, zoomed.visibleWorldHeight, 1e-4f)

    // Vertical tracking extension point (DeadZone) keeps Y steady inside dead-zone and tracks outside
    val withDeadZone = initial.copy(verticalAnchor = VerticalCameraAnchor.DeadZone(deadZoneHalfHeight = 100f))
    assertEquals(600f, withDeadZone.withVerticalReference(650f).position.y, 1e-4f)
    assertEquals(700f, withDeadZone.withVerticalReference(800f).position.y, 1e-4f)
  }

  // ---- FIXED TIMESTEP CLOCK ----

  @Test
  fun `fixed timestep clock executes exact single step, multiple steps, and preserves fractional remainder`() {
    val config = FixedTimestepConfig.fromSeconds(
      fixedStepSeconds = 0.02, // 50 Hz exact (20_000_000 ns)
      maxFrameDeltaSeconds = 0.25,
      maxCatchUpStepsPerAdvance = 5,
    )
    var clock = FixedTimestepClockState(config = config)

    // Exact single step
    val r1 = clock.advanceSeconds(0.02)
    assertEquals(1, r1.stepsToExecute)
    assertEquals(0, r1.droppedSteps)
    assertFalse(r1.wasDeltaClamped)
    assertEquals(0L, r1.nextState.accumulatorNanos)
    clock = r1.nextState

    // Sub-step fractional accumulation: 0.01s + 0.015s = 0.025s -> 1 step + 0.005s remainder
    val r2 = clock.advanceSeconds(0.01)
    assertEquals(0, r2.stepsToExecute)
    assertEquals(10_000_000L, r2.nextState.accumulatorNanos)
    val r3 = r2.nextState.advanceSeconds(0.015)
    assertEquals(1, r3.stepsToExecute)
    assertEquals(5_000_000L, r3.nextState.accumulatorNanos)
    clock = r3.nextState

    // Multiple accumulated steps in a single frame: 0.005s + 0.065s = 0.070s -> 3 steps + 0.010s remainder
    val r4 = clock.advanceSeconds(0.065)
    assertEquals(3, r4.stepsToExecute)
    assertEquals(10_000_000L, r4.nextState.accumulatorNanos)
    assertEquals(5L, r4.nextState.totalStepsExecuted)
  }

  @Test
  fun `fixed timestep clock caps catch-up steps and safely clamps huge elapsed times`() {
    val config = FixedTimestepConfig.fromSeconds(
      fixedStepSeconds = 0.02,
      maxFrameDeltaSeconds = 0.25,
      maxCatchUpStepsPerAdvance = 4,
    )
    val clock = FixedTimestepClockState(config = config)

    // 100 seconds simulated stall -> clamped to 0.25s (12 potential steps) -> capped at 4 steps, 8 dropped
    val huge = clock.advanceSeconds(100.0)
    assertTrue(huge.wasDeltaClamped)
    assertEquals(4, huge.stepsToExecute)
    assertEquals(8, huge.droppedSteps)
    assertTrue(
      "Remainder must stay strictly below one fixed step so subsequent frames recover immediately",
      huge.nextState.accumulatorNanos < config.fixedStepNanos,
    )

    // Extreme finite value does not overflow Long
    val extreme = clock.advanceSeconds(1e12)
    assertTrue(extreme.wasDeltaClamped)
    assertEquals(4, extreme.stepsToExecute)

    // Invalid negative or NaN elapsed times throw
    assertThrows(IllegalArgumentException::class.java) { clock.advanceSeconds(-0.01) }
    assertThrows(IllegalArgumentException::class.java) { clock.advanceSeconds(Double.NaN) }
    assertThrows(IllegalArgumentException::class.java) { clock.advanceSeconds(Double.POSITIVE_INFINITY) }
  }

  @Test
  fun `fixed timestep clock is deterministic for repeated inputs and independent of display frame rate`() {
    val config = FixedTimestepConfig.fromHz(60)
    val deltas = listOf(0.008, 0.016, 0.033, 0.004, 0.021, 0.018)

    fun runSequence(): FixedTimestepClockState {
      var c = FixedTimestepClockState(config = config)
      for (d in deltas) {
        c = c.advanceSeconds(d).nextState
      }
      return c
    }

    val runA = runSequence()
    val runB = runSequence()
    assertEquals(runA, runB)

    // 1.0 second of exact 50 Hz stepping produces identical step counts whether fed at 25 FPS, 50 FPS, or 100 FPS
    val exactConfig = FixedTimestepConfig.fromSeconds(0.02, maxFrameDeltaSeconds = 0.25, maxCatchUpStepsPerAdvance = 10)
    fun simulateOneSecondAtRate(framesPerSecond: Int): FixedTimestepClockState {
      var c = FixedTimestepClockState(config = exactConfig)
      val dt = 1.0 / framesPerSecond.toDouble()
      repeat(framesPerSecond) { c = c.advanceSeconds(dt).nextState }
      return c
    }
    val at25Fps = simulateOneSecondAtRate(25)
    val at50Fps = simulateOneSecondAtRate(50)
    val at100Fps = simulateOneSecondAtRate(100)
    assertEquals(50L, at25Fps.totalStepsExecuted)
    assertEquals(50L, at50Fps.totalStepsExecuted)
    assertEquals(50L, at100Fps.totalStepsExecuted)
  }

  // ---- AUTOMATIC PROGRESSION ----

  @Test
  fun `automatic progression moves strictly forward, respects speed and end bounds, and rejects backtracking`() {
    val slow = AutoScrollState(AutoScrollConfig(scrollSpeedUnitsPerSec = 200f, startX = 0f, maxPositionX = 1000f))
    val fast = AutoScrollState(AutoScrollConfig(scrollSpeedUnitsPerSec = 500f, startX = 0f, maxPositionX = 1000f))

    // Zero elapsed time -> zero movement
    val zeroStep = slow.advanceStep(0.0)
    assertEquals(0f, zeroStep.positionX, 1e-4f)
    assertEquals(0f, zeroStep.distanceTraveled, 1e-4f)

    // 1.0 second forward
    val slowAfter = slow.advanceStep(1.0)
    val fastAfter = fast.advanceStep(1.0)
    assertEquals(200f, slowAfter.positionX, 1e-4f)
    assertEquals(500f, fastAfter.positionX, 1e-4f)
    assertTrue(fastAfter.positionX > slowAfter.positionX)

    // Clamp cleanly at end boundary without overshooting or backtracking
    val clamped = fastAfter.advanceStep(5.0)
    assertEquals(1000f, clamped.positionX, 1e-4f)
    assertTrue(clamped.hasReachedEnd)
    val afterEnd = clamped.advanceStep(1.0)
    assertEquals(1000f, afterEnd.positionX, 1e-4f)

    // Negative step or negative scroll speed rejected (no backtracking possible)
    assertThrows(IllegalArgumentException::class.java) { slowAfter.advanceStep(-0.1) }
    assertThrows(IllegalArgumentException::class.java) { AutoScrollConfig(scrollSpeedUnitsPerSec = -300f) }
    assertThrows(IllegalArgumentException::class.java) { AutoScrollConfig(scrollSpeedUnitsPerSec = 0f) }
  }

  @Test
  fun `simulation foundation configures cleanly from arbitrary LevelDimensions and tracks forward progression`() {
    val industrialDimensions = LevelDimensions(
      lengthUnits = 6400f,
      worldHeightUnits = 1000f,
      baselineGroundY = 200f,
      defaultScrollSpeedUnitsPerSec = 350f,
    )
    val foundation = SimulationFoundationState.forLevelDimensions(
      dimensions = industrialDimensions,
      viewport = ViewportDimensions(1600f, 900f),
      clockConfig = FixedTimestepConfig.fromSeconds(0.02),
    )

    // Not started -> advance ignored
    val beforeStart = foundation.advance(0.1)
    assertTrue(beforeStart.ignoredBecauseNotRunning)
    assertEquals(0, beforeStart.stepsExecuted)
    assertEquals(0f, beforeStart.state.progression.positionX, 1e-4f)

    // Start and advance 0.5 seconds (25 steps @ 350 u/s = 175 units)
    var sim = foundation.start().state
    repeat(25) {
      sim = sim.advance(0.02).state
    }
    assertEquals(175f, sim.progression.positionX, 1e-3f)
    assertEquals(25L, sim.clock.totalStepsExecuted)
  }

  // ---- LIFECYCLE & PAUSE / RESUME / STOP / RESTART ----

  @Test
  fun `lifecycle machine allows all legal transitions and rejects all illegal transitions`() {
    // Legal transitions
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.NOT_STARTED, SimulationLifecycleEvent.START)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.NOT_STARTED, SimulationLifecycleEvent.STOP)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.RUNNING, SimulationLifecycleEvent.PAUSE)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.RUNNING, SimulationLifecycleEvent.STOP)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.RUNNING, SimulationLifecycleEvent.RESTART)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.PAUSED, SimulationLifecycleEvent.RESUME)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.PAUSED, SimulationLifecycleEvent.STOP)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.PAUSED, SimulationLifecycleEvent.RESTART)
        is LifecycleTransitionResult.Transitioned,
    )
    assertTrue(
      SimulationLifecycleMachine.transition(SimulationLifecycleState.STOPPED, SimulationLifecycleEvent.RESTART)
        is LifecycleTransitionResult.Transitioned,
    )

    // Illegal transitions
    val illegalPairs = listOf(
      SimulationLifecycleState.NOT_STARTED to SimulationLifecycleEvent.PAUSE,
      SimulationLifecycleState.NOT_STARTED to SimulationLifecycleEvent.RESUME,
      SimulationLifecycleState.NOT_STARTED to SimulationLifecycleEvent.RESTART,
      SimulationLifecycleState.RUNNING to SimulationLifecycleEvent.START,
      SimulationLifecycleState.RUNNING to SimulationLifecycleEvent.RESUME,
      SimulationLifecycleState.PAUSED to SimulationLifecycleEvent.START,
      SimulationLifecycleState.PAUSED to SimulationLifecycleEvent.PAUSE,
      SimulationLifecycleState.STOPPED to SimulationLifecycleEvent.START,
      SimulationLifecycleState.STOPPED to SimulationLifecycleEvent.PAUSE,
      SimulationLifecycleState.STOPPED to SimulationLifecycleEvent.RESUME,
      SimulationLifecycleState.STOPPED to SimulationLifecycleEvent.STOP,
    )
    for ((state, event) in illegalPairs) {
      val res = SimulationLifecycleMachine.transition(state, event)
      assertTrue("Expected $state + $event to be rejected, got $res", res is LifecycleTransitionResult.Rejected)
      assertEquals(state, res.currentState)
    }
  }

  @Test
  fun `pause freezes progression and resume continues cleanly with zero accumulated time jump`() {
    val dims = LevelDimensions(5000f, 1000f, 180f, 400f)
    var sim = SimulationFoundationState.forLevelDimensions(
      dimensions = dims,
      viewport = ViewportDimensions(1280f, 720f),
      clockConfig = FixedTimestepConfig.fromSeconds(0.02),
    ).start().state

    // Advance 0.03s -> 1 step (8 units) + 0.01s fractional remainder
    val t1 = sim.advance(0.03)
    assertEquals(1, t1.stepsExecuted)
    assertEquals(8f, t1.state.progression.positionX, 1e-3f)
    assertEquals(10_000_000L, t1.state.clock.accumulatorNanos)
    sim = t1.state

    // Pause -> even huge elapsed frames produce zero movement and zero accumulation
    val pausedCmd = sim.pause()
    assertTrue(pausedCmd.accepted)
    sim = pausedCmd.state
    val duringPause = sim.advance(5.0)
    assertTrue(duringPause.ignoredBecauseNotRunning)
    assertEquals(0, duringPause.stepsExecuted)
    assertEquals(8f, duringPause.state.progression.positionX, 1e-3f)

    // Resume clears stale remainder so the first 0.015s frame does NOT cause an immediate jump
    val resumedCmd = duringPause.state.resume()
    assertTrue(resumedCmd.accepted)
    assertEquals(0L, resumedCmd.state.clock.accumulatorNanos)
    val firstAfterResume = resumedCmd.state.advance(0.015)
    assertEquals(0, firstAfterResume.stepsExecuted)
    assertEquals(8f, firstAfterResume.state.progression.positionX, 1e-3f)

    // Next 0.005s completes exactly 1 clean step forward (total 16 units)
    val secondAfterResume = firstAfterResume.state.advance(0.005)
    assertEquals(1, secondAfterResume.stepsExecuted)
    assertEquals(16f, secondAfterResume.state.progression.positionX, 1e-3f)
  }

  @Test
  fun `stop blocks further updates until explicit restart resets state cleanly`() {
    val dims = LevelDimensions(5000f, 1000f, 180f, 300f)
    var sim = SimulationFoundationState.forLevelDimensions(
      dimensions = dims,
      viewport = ViewportDimensions(1280f, 720f),
      clockConfig = FixedTimestepConfig.fromSeconds(0.02),
    ).start().state

    sim = sim.advance(0.10).state // 5 steps -> 30 units
    assertEquals(30f, sim.progression.positionX, 1e-3f)

    // Stop
    val stoppedCmd = sim.stop()
    assertTrue(stoppedCmd.accepted)
    assertEquals(SimulationLifecycleState.STOPPED, stoppedCmd.state.lifecycle)

    // Advancing while stopped is ignored; START/RESUME are rejected
    val ignored = stoppedCmd.state.advance(0.10)
    assertTrue(ignored.ignoredBecauseNotRunning)
    assertEquals(30f, ignored.state.progression.positionX, 1e-3f)
    assertFalse(ignored.state.start().accepted)
    assertFalse(ignored.state.resume().accepted)

    // Explicit restart resets progression, clock, and camera cleanly and enters RUNNING
    val restartedCmd = ignored.state.restart()
    assertTrue(restartedCmd.accepted)
    val restarted = restartedCmd.state
    assertEquals(SimulationLifecycleState.RUNNING, restarted.lifecycle)
    assertEquals(0f, restarted.progression.positionX, 1e-4f)
    assertEquals(0f, restarted.progression.distanceTraveled, 1e-4f)
    assertEquals(0L, restarted.clock.totalStepsExecuted)
    assertEquals(0L, restarted.clock.accumulatorNanos)

    val postRestartTick = restarted.advance(0.02)
    assertEquals(1, postRestartTick.stepsExecuted)
    assertEquals(6f, postRestartTick.state.progression.positionX, 1e-3f)
  }
}
