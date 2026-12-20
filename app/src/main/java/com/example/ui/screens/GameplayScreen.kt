package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.level.AssetLevelRepository
import com.example.data.level.LevelRepositoryStageLoader
import com.example.domain.model.EconomyWallet
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.HeroCharacter
import com.example.domain.simulation.ActCompletionResult
import com.example.domain.simulation.StageLevelLoader
import com.example.ui.gameplay.GameplayHudOverlay
import com.example.ui.gameplay.GameplayRuntimeController
import com.example.ui.gameplay.GameplayScreenPhase
import com.example.ui.gameplay.GameplayWorldRenderer
import com.example.ui.theme.resolveEnvironmentAtmosphere
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Playable side-scrolling gameplay screen connected directly to the authoritative
 * [com.example.domain.simulation.PlayableStageRuntime] via [GameplayRuntimeController].
 *
 * - Owns zero competing physics state or secondary scroll clocks.
 * - Auto-pauses cleanly on Android `ON_PAUSE` so backgrounding never causes phantom time jumps.
 * - Routes touch DOWN/UP + monotonic timestamps cleanly through `awaitEachGesture`
 *   with single-pointer tracking to prevent duplicate jump/ability inputs.
 * - Preserves existing Team, Heroes, Idle, Roster, and Progression screens untouched.
 */
@Composable
fun GameplayScreen(
  levelId: String,
  heroCatalog: List<HeroCharacter>,
  environment: EnvironmentBackdrop,
  onExit: () -> Unit,
  modifier: Modifier = Modifier,
  controllerOverride: GameplayRuntimeController? = null,
  onActCompleted: ((ActCompletionResult) -> Unit)? = null,
  levelLoaderOverride: StageLevelLoader? = null,
  equippedAurasByCharacterId: Map<String, EmeraldAuraSpec> = emptyMap(),
  wallet: EconomyWallet = EconomyWallet(goldRings = 0, chaosShards = 0),
  playerName: String = "Alex",
  accountLevel: Int = 1,
  favoriteColorHex: Long = 0xFF0077FF,
  onOpenProfile: (() -> Unit)? = null,
  isCoveredByOverlay: Boolean = false,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()
  val controller = controllerOverride ?: remember(levelId) { GameplayRuntimeController() }
  val snapshot by controller.uiState.collectAsStateWithLifecycle()

  val heroCatalogById = remember(heroCatalog) { heroCatalog.associateBy { it.id } }
  val atmosphere = remember(environment.id, environment.accentColorHex, environment.groundTintHex) {
    resolveEnvironmentAtmosphere(environment)
  }
  val effectiveLoader = remember(context, levelLoaderOverride) {
    levelLoaderOverride ?: LevelRepositoryStageLoader(AssetLevelRepository(assetManager = context.assets))
  }

  // Load level definition from Phase 2 AssetLevelRepository only when not pre-injected
  LaunchedEffect(levelId, controllerOverride) {
    if (controllerOverride == null) {
      controller.loadLevel(levelId = levelId, levelLoader = effectiveLoader)
    }
  }

  // Report each act completion exactly once to the host campaign progression state
  val lastCompletion = snapshot.lastActCompletion
  LaunchedEffect(
    lastCompletion?.levelId,
    lastCompletion?.goalId,
    lastCompletion?.totalSimulatedSeconds,
  ) {
    val completion = lastCompletion ?: return@LaunchedEffect
    onActCompleted?.invoke(completion)
  }

  // Frame-synchronized loop advancing the single authoritative PlayableStageRuntime clock
  val isSimulationActive = snapshot.phase == GameplayScreenPhase.RUNNING ||
    snapshot.phase == GameplayScreenPhase.BOSS_ENCOUNTER
  val currentIsActive by rememberUpdatedState(isSimulationActive)

  // Auto-pause whenever the host Activity/Lifecycle pauses (background, screen off, switcher)
  DisposableEffect(lifecycleOwner, controller) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE && currentIsActive) {
        controller.pause()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(controller, isSimulationActive) {
    if (!isSimulationActive) return@LaunchedEffect
    var lastFrameNanos = withFrameNanos { it }
    while (isActive) {
      val nowNanos = withFrameNanos { it }
      val deltaNanos = (nowNanos - lastFrameNanos).coerceAtLeast(0L)
      lastFrameNanos = nowNanos
      controller.advanceByFrameNanos(deltaNanos)
    }
  }

  BackHandler(enabled = !isCoveredByOverlay) {
    if (isSimulationActive) {
      controller.pause()
    } else {
      onExit()
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    val runtime = snapshot.runtime
    if (runtime != null && snapshot.hud != null) {
      GameplayWorldRenderer(
        runtime = runtime,
        characters = snapshot.hud!!.characters,
        heroCatalogById = heroCatalogById,
        environment = environment,
        atmosphere = atmosphere,
        vfxBursts = snapshot.vfxBursts,
        onViewportChanged = controller::updateViewport,
        recentDeviceActivationSeconds = snapshot.recentDeviceActivationSeconds,
        recentEnemyHitSeconds = snapshot.recentEnemyHitSeconds,
        recentBossHitSeconds = snapshot.recentBossHitSeconds,
        equippedAurasByCharacterId = equippedAurasByCharacterId,
      )

      // Dedicated single-pointer gesture layer behind HUD chrome:
      // quick tap = short jump, double tap = aerial ability, press-and-hold = long jump.
      if (isSimulationActive) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .testTag("gameplay_touch_zone")
            .pointerInput(controller) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerId = down.id
                val downTimeNanos = down.uptimeMillis * 1_000_000L
                controller.onPointerDown(downTimeNanos)

                var lastUpTimeNanos = downTimeNanos
                while (true) {
                  val event = awaitPointerEvent()
                  val tracked = event.changes.firstOrNull { it.id == pointerId } ?: break
                  lastUpTimeNanos = (tracked.uptimeMillis * 1_000_000L).coerceAtLeast(lastUpTimeNanos)
                  if (!tracked.pressed) {
                    break
                  }
                }
                controller.onPointerUp(lastUpTimeNanos)
              }
            },
        )
      }
    }

    GameplayHudOverlay(
      snapshot = snapshot,
      onStart = controller::start,
      onPause = controller::pause,
      onResume = controller::resume,
      onRestart = controller::restart,
      onRecoverAtCheckpoint = controller::recoverAtCheckpoint,
      onAttack = { controller.requestAttack(slotIndex = null) },
      onExit = onExit,
      onNextAct = { nextId ->
        coroutineScope.launch {
          controller.transitionToNextAct(nextLevelId = nextId, levelLoader = effectiveLoader)
        }
      },
      wallet = wallet,
      playerName = playerName,
      accountLevel = accountLevel,
      favoriteColorHex = favoriteColorHex,
      environmentAccent = atmosphere.primaryAccent,
      onOpenProfile = onOpenProfile?.let { openProfile ->
        {
          if (isSimulationActive) {
            controller.pause()
          }
          openProfile()
        }
      },
    )
  }
}
