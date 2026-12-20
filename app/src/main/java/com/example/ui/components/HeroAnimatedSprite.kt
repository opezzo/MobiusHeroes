package com.example.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.animation.AnimationClipSpec
import com.example.domain.animation.AnimationLoopMode
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.KnucklesAnimationCatalog
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.TailsAnimationCatalog
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.HeroCharacter
import com.example.ui.animation.LoadedSpriteAtlas
import com.example.ui.animation.SpriteClipResolution
import com.example.ui.animation.SpriteRenderedFrameInfo
import com.example.ui.animation.computeNearestNeighborDrawSpec
import com.example.ui.animation.rememberSpriteAtlas
import com.example.ui.animation.validateAndResolveClip
import com.example.ui.vfx.EnvironmentFxSpriteUnderlay
import com.example.ui.vfx.GlassVfxStageContainer
import com.example.ui.vfx.resolveGlassPalette
import kotlinx.coroutines.isActive

/**
 * Non-snapshot monotonic clock accumulator remembered per sprite instance and clip.
 * Keeps time progression out of Compose snapshot state so display vsyncs between discrete
 * sprite frame boundaries do not trigger subtree recompositions.
 */
private class SpritePlaybackClockState {
  var accumulatedNanos: Long = 0L
}

/**
 * Returns true when a finite [AnimationClipSpec] ([AnimationLoopMode.ONCE] or [AnimationLoopMode.HOLD])
 * has reached its terminal frame and no longer needs frame-boundary updates.
 */
internal fun isClipAtTerminalFrame(clip: AnimationClipSpec, elapsedMs: Long): Boolean {
  if (clip.frameCount <= 1 || clip.fps <= 0) return true
  return when (clip.loopMode) {
    AnimationLoopMode.LOOP -> false
    AnimationLoopMode.ONCE -> clip.frameIndexAt(elapsedMs) >= clip.frameCount - 1
    AnimationLoopMode.HOLD -> {
      val targetHold = (clip.holdFrameIndex ?: (clip.frameCount - 1)).coerceIn(0, clip.frameCount - 1)
      clip.frameIndexAt(elapsedMs) >= targetHold
    }
  }
}

/**
 * Returns true when [activeFrameIndex] is already at or beyond the terminal frame of a finite clip.
 */
internal fun isFrameIndexAtTerminal(clip: AnimationClipSpec?, activeFrameIndex: Int): Boolean {
  if (clip == null || clip.frameCount <= 1) return false
  return when (clip.loopMode) {
    AnimationLoopMode.LOOP -> false
    AnimationLoopMode.ONCE -> activeFrameIndex >= clip.frameCount - 1
    AnimationLoopMode.HOLD -> {
      val targetHold = (clip.holdFrameIndex ?: (clip.frameCount - 1)).coerceIn(0, clip.frameCount - 1)
      activeFrameIndex >= targetHold
    }
  }
}

/**
 * Identifies continuous running-locomotion clips whose dust emission follows the [isRunning] flag.
 */
internal fun isRunningLocomotionClip(clipId: String): Boolean =
  clipId == SonicAnimationCatalog.CLIP_IDLE_RUN ||
    clipId == SonicAnimationCatalog.CLIP_MISSION_RUN ||
    clipId == TailsAnimationCatalog.CLIP_RUN ||
    clipId == KnucklesAnimationCatalog.CLIP_RUN

/**
 * Determines whether biome dust VFX should actively animate for the current sprite state.
 *
 * - Manifest clips without [AnimationClipSpec.dustEventFrames] (such as `sonic_idle` and
 *   `sonic_combat_ready`) never emit running dust even when [isRunning] defaults to `true`.
 * - Running locomotion clips (`sonic_idle_run`, `sonic_mission_run`) emit dust only when [isRunning] is `true`.
 * - Finite `ONCE`/`HOLD` clips with dust event frames emit dust while animating and stop once settled.
 * - Procedural fallback sprites without a manifest clip follow [isRunning] directly.
 */
internal fun resolveSpriteDustEnabled(
  clipSpec: AnimationClipSpec?,
  isRunning: Boolean,
  isAtTerminalFrame: Boolean,
): Boolean {
  if (clipSpec == null) {
    return isRunning
  }
  if (clipSpec.dustEventFrames.isEmpty()) {
    return false
  }
  if (isAtTerminalFrame) {
    return false
  }
  return if (isRunningLocomotionClip(clipSpec.clipId)) {
    isRunning
  } else {
    true
  }
}

/**
 * Reusable Mobius Heroes character sprite renderer connecting:
 * - Stage 3 Moshi sprite manifests ([CharacterSpriteRegistry]) with validated nearest-neighbor
 *   atlas slicing ([rememberSpriteAtlas] & [validateAndResolveClip])
 * - Stage 4 3-pass beveled-glass VFX ([GlassVfxStageContainer]) on an independent layer
 * - Stage 5 contact shadows, biome dust, and dark-stage rim lighting ([EnvironmentFxSpriteUnderlay])
 *
 * Whenever a production atlas or clip is unavailable or fails validation, gracefully renders
 * [ChibiRunnerCanvasSprite] so existing screens, accessibility semantics, and testTags remain intact.
 */
@Composable
fun HeroAnimatedSprite(
  character: HeroCharacter,
  clipId: String = SonicAnimationCatalog.CLIP_IDLE,
  spriteSize: Dp = 64.dp,
  environment: EnvironmentBackdrop? = null,
  isRunning: Boolean = true,
  phaseOffset: Float = 0f,
  showCodeLabel: Boolean = false,
  useLightFoundation: Boolean = false,
  elevationNormalized: Float = 0f,
  vfxOverride: GlassVfxMotif? = null,
  equippedAura: EmeraldAuraSpec? = null,
  atlasBitmap: ImageBitmap? = null,
  modifier: Modifier = Modifier,
  manifestOverride: CharacterSpriteManifest? = null,
  freezeAnimation: Boolean = false,
  onFrameRendered: ((SpriteRenderedFrameInfo) -> Unit)? = null,
  onVfxProgressUpdated: ((Float) -> Unit)? = null,
) {
  val manifest = manifestOverride ?: remember(character.id) { CharacterSpriteRegistry.manifestFor(character.id) }
  val clipSpec = remember(manifest, clipId) { manifest?.resolveClip(clipId) }
  val canonicalClipId = clipSpec?.clipId ?: clipId
  val glassPalette = remember(character.id, manifest) { resolveGlassPalette(character, manifest) }

  // Resolve and cache the target clip's atlas bitmap without re-decoding across recompositions
  val targetAtlasResourceName = remember(manifest, clipId) {
    manifest?.resolveAtlasResourceName(clipId)
  }
  val loadedRepoAtlas = if (atlasBitmap == null) {
    rememberSpriteAtlas(atlasResourceName = targetAtlasResourceName)
  } else {
    null
  }
  val effectiveAtlas = remember(atlasBitmap, loadedRepoAtlas, targetAtlasResourceName) {
    if (atlasBitmap != null) {
      LoadedSpriteAtlas(
        resourceName = targetAtlasResourceName ?: "inline_atlas",
        bitmap = atlasBitmap,
      )
    } else {
      loadedRepoAtlas
    }
  }
  val clipResolution = remember(manifest, clipId, effectiveAtlas) {
    validateAndResolveClip(
      manifest = manifest,
      clipOrAliasId = clipId,
      atlas = effectiveAtlas,
    )
  }

  // Non-snapshot clock accumulator + discrete frame-index state keyed ONLY on character + canonical clip
  val clockState = remember(character.id, canonicalClipId) { SpritePlaybackClockState() }
  var activeFrameIndex by remember(character.id, canonicalClipId) { mutableIntStateOf(0) }
  // Keep vfxProgressState as State (NOT delegated) so it is read ONLY in VFX Canvas draw blocks, never composition
  val vfxProgressState = remember(character.id, canonicalClipId) { mutableFloatStateOf(0f) }

  val activeMotif = vfxOverride ?: clipSpec?.vfxMotif ?: GlassVfxMotif.NONE
  val maxShards = clipSpec?.maxGlassShards?.takeIf { it > 0 } ?: 10
  val isAtTerminalFrame = remember(clipSpec, activeFrameIndex) {
    isFrameIndexAtTerminal(clipSpec, activeFrameIndex)
  }
  val shouldEmitDust = resolveSpriteDustEnabled(
    clipSpec = clipSpec,
    isRunning = isRunning,
    isAtTerminalFrame = isAtTerminalFrame,
  )
  val needsContinuousVfx = activeMotif != GlassVfxMotif.NONE || shouldEmitDust

  // Separate cyclical duration for independent Glass VFX and Environmental FX layers
  val vfxCycleDurationMs = remember(clipSpec) {
    if (clipSpec != null && clipSpec.fps > 0 && clipSpec.frameCount > 0) {
      ((clipSpec.frameCount * 1000L) / clipSpec.fps).coerceAtLeast(160L)
    } else {
      760L
    }
  }

  val hasMultiFrameClip = clipSpec != null && clipSpec.frameCount > 1 && clipSpec.fps > 0
  val shouldRunClock = !freezeAnimation && (needsContinuousVfx || (hasMultiFrameClip && !isAtTerminalFrame))

  val latestResolution by rememberUpdatedState(clipResolution)
  val latestClipSpec by rememberUpdatedState(clipSpec)
  val latestNeedsContinuousVfx by rememberUpdatedState(needsContinuousVfx)
  val latestVfxCycleDurationMs by rememberUpdatedState(vfxCycleDurationMs)
  val latestPhaseOffset = rememberUpdatedState(phaseOffset)
  val latestOnVfxProgressUpdated by rememberUpdatedState(onVfxProgressUpdated)

  LaunchedEffect(character.id, canonicalClipId, shouldRunClock, needsContinuousVfx) {
    if (!shouldRunClock) return@LaunchedEffect

    // Sync immediately from existing accumulated time without resetting on pause/resume or VFX toggle
    val initialElapsedMs = clockState.accumulatedNanos / 1_000_000L
    val initialFrame = when (val res = latestResolution) {
      is SpriteClipResolution.Ready -> res.frameIndexAt(initialElapsedMs)
      is SpriteClipResolution.Unavailable -> latestClipSpec?.frameIndexAt(initialElapsedMs) ?: 0
    }
    if (initialFrame != activeFrameIndex) {
      activeFrameIndex = initialFrame
    }
    if (!latestNeedsContinuousVfx && latestClipSpec?.let { isClipAtTerminalFrame(it, initialElapsedMs) } == true) {
      return@LaunchedEffect
    }

    var lastFrameNanos = withInfiniteAnimationFrameNanos { it }
    while (isActive) {
      val nowNanos = withInfiniteAnimationFrameNanos { it }
      val rawDeltaNanos = (nowNanos - lastFrameNanos).coerceAtLeast(0L)
      lastFrameNanos = nowNanos
      clockState.accumulatedNanos += rawDeltaNanos.coerceAtMost(250_000_000L)

      val elapsedMs = clockState.accumulatedNanos / 1_000_000L
      val nextFrame = when (val res = latestResolution) {
        is SpriteClipResolution.Ready -> res.frameIndexAt(elapsedMs)
        is SpriteClipResolution.Unavailable -> latestClipSpec?.frameIndexAt(elapsedMs) ?: 0
      }
      if (nextFrame != activeFrameIndex) {
        activeFrameIndex = nextFrame
      }

      if (latestNeedsContinuousVfx) {
        val cycleMs = latestVfxCycleDurationMs
        val nextProgress = ((elapsedMs % cycleMs).toFloat() / cycleMs.toFloat()).coerceIn(0f, 1f)
        if (nextProgress != vfxProgressState.floatValue) {
          vfxProgressState.floatValue = nextProgress
          latestOnVfxProgressUpdated?.invoke(nextProgress)
        }
      } else if (latestClipSpec?.let { isClipAtTerminalFrame(it, elapsedMs) } == true) {
        break
      }
    }
  }

  val effectiveElevation = remember(elevationNormalized, clipSpec, activeFrameIndex) {
    val isAerialFrame = clipSpec?.aerialFrames?.contains(activeFrameIndex) == true
    if (isAerialFrame) maxOf(elevationNormalized, 0.72f) else elevationNormalized
  }

  val dustPhaseProvider = remember(vfxProgressState, latestPhaseOffset) {
    { vfxProgressState.floatValue + latestPhaseOffset.value }
  }
  val glassProgressProvider = remember(vfxProgressState) {
    { vfxProgressState.floatValue }
  }

  EnvironmentFxSpriteUnderlay(
    environment = environment,
    elevationNormalized = effectiveElevation,
    dustPhaseProvider = dustPhaseProvider,
    showDust = shouldEmitDust,
    modifier = modifier,
  ) {
    Box(contentAlignment = Alignment.Center) {
      EmeraldAuraOverlay(
        aura = equippedAura,
        spriteSize = spriteSize,
        characterId = character.id,
      )
      GlassVfxStageContainer(
        motif = activeMotif,
        palette = glassPalette,
        progressProvider = glassProgressProvider,
        maxShards = maxShards,
      ) {
      if (clipResolution is SpriteClipResolution.Ready) {
        val readyClip = clipResolution.clip
        val frameRect = readyClip.frames[activeFrameIndex.coerceIn(0, readyClip.frames.lastIndex)]
        val atlas = clipResolution.atlas
        if (onFrameRendered != null) {
          SideEffect {
            onFrameRendered(
              SpriteRenderedFrameInfo(
                characterId = character.id,
                clipId = readyClip.clipId,
                frameIndex = activeFrameIndex,
                frameRect = frameRect,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
                atlasResourceName = atlas.resourceName,
              ),
            )
          }
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(spriteSize)
            .testTag("hero_atlas_sprite_${character.id}")
            .semantics {
              contentDescription = "${character.displayName} ${readyClip.displayName} sprite"
              stateDescription =
                "frame=$activeFrameIndex rect=${frameRect.x},${frameRect.y},${frameRect.width}x${frameRect.height} filter=nearest"
            },
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            val drawSpec = computeNearestNeighborDrawSpec(
              canvasWidthPx = size.width,
              canvasHeightPx = size.height,
              frameRect = frameRect,
              pivot = readyClip.pivot,
            )
            drawImage(
              image = atlas.bitmap,
              srcOffset = drawSpec.srcOffset,
              srcSize = drawSpec.srcSize,
              dstOffset = drawSpec.dstOffset,
              dstSize = drawSpec.dstSize,
              filterQuality = drawSpec.filterQuality,
            )
          }
        }
      } else {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.testTag("hero_fallback_sprite_${character.id}"),
        ) {
          ChibiRunnerCanvasSprite(
            character = character,
            spriteSize = spriteSize,
            isRunning = isRunning,
            phaseOffset = phaseOffset,
            showCodeLabel = showCodeLabel,
            useLightFoundation = useLightFoundation,
          )
        }
      }
      }
    }
  }
}
