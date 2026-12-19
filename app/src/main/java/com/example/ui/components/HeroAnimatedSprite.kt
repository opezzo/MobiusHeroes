package com.example.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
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
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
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
  atlasBitmap: ImageBitmap? = null,
  modifier: Modifier = Modifier,
  manifestOverride: CharacterSpriteManifest? = null,
  onFrameRendered: ((SpriteRenderedFrameInfo) -> Unit)? = null,
) {
  val manifest = manifestOverride ?: remember(character.id) { CharacterSpriteRegistry.manifestFor(character.id) }
  val clipSpec = remember(manifest, clipId) { manifest?.resolveClip(clipId) }
  val canonicalClipId = clipSpec?.clipId ?: clipId
  val glassPalette = remember(character.id, manifest) { resolveGlassPalette(character, manifest) }

  // Resolve and cache the manifest's atlas bitmap without re-decoding across recompositions
  val loadedRepoAtlas = if (atlasBitmap == null) {
    rememberSpriteAtlas(atlasResourceName = manifest?.atlasResourceName)
  } else {
    null
  }
  val effectiveAtlas = remember(atlasBitmap, loadedRepoAtlas, manifest?.atlasResourceName) {
    if (atlasBitmap != null) {
      LoadedSpriteAtlas(
        resourceName = manifest?.atlasResourceName ?: "inline_atlas",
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

  val activeMotif = vfxOverride ?: clipSpec?.vfxMotif ?: GlassVfxMotif.NONE
  val maxShards = clipSpec?.maxGlassShards?.takeIf { it > 0 } ?: 10
  val shouldEmitDust = isRunning || (clipSpec?.dustEventFrames?.isNotEmpty() == true)

  // Monotonic frame-clock keyed ONLY on character + canonical clip so recompositions never restart playback
  var elapsedMs by remember(character.id, canonicalClipId) { mutableLongStateOf(0L) }
  LaunchedEffect(character.id, canonicalClipId) {
    var lastFrameNanos = withInfiniteAnimationFrameNanos { it }
    var accumulatedNanos = 0L
    while (isActive) {
      val nowNanos = withInfiniteAnimationFrameNanos { it }
      val rawDeltaNanos = (nowNanos - lastFrameNanos).coerceAtLeast(0L)
      lastFrameNanos = nowNanos
      accumulatedNanos += rawDeltaNanos.coerceAtMost(250_000_000L)
      elapsedMs = accumulatedNanos / 1_000_000L
    }
  }

  // Exact clip FPS drives frame index for LOOP, ONCE, and HOLD modes
  val activeFrameIndex = when (clipResolution) {
    is SpriteClipResolution.Ready -> clipResolution.frameIndexAt(elapsedMs)
    is SpriteClipResolution.Unavailable -> clipSpec?.frameIndexAt(elapsedMs) ?: 0
  }

  // Separate cyclical progress for independent Glass VFX and Environmental FX layers
  val vfxCycleDurationMs = remember(clipSpec) {
    if (clipSpec != null && clipSpec.fps > 0 && clipSpec.frameCount > 0) {
      ((clipSpec.frameCount * 1000L) / clipSpec.fps).coerceAtLeast(160L)
    } else {
      760L
    }
  }
  val vfxProgress = ((elapsedMs % vfxCycleDurationMs).toFloat() / vfxCycleDurationMs.toFloat())
    .coerceIn(0f, 1f)

  val effectiveElevation = remember(elevationNormalized, clipSpec, activeFrameIndex) {
    val isAerialFrame = clipSpec?.aerialFrames?.contains(activeFrameIndex) == true
    if (isAerialFrame) maxOf(elevationNormalized, 0.72f) else elevationNormalized
  }

  EnvironmentFxSpriteUnderlay(
    environment = environment,
    elevationNormalized = effectiveElevation,
    dustPhase = vfxProgress + phaseOffset,
    showDust = shouldEmitDust,
    modifier = modifier,
  ) {
    GlassVfxStageContainer(
      motif = activeMotif,
      palette = glassPalette,
      progress = vfxProgress,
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
