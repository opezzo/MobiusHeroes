package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.HeroCharacter
import com.example.ui.vfx.EnvironmentFxSpriteUnderlay
import com.example.ui.vfx.GlassVfxStageContainer
import com.example.ui.vfx.resolveGlassPalette
import kotlin.math.roundToInt

/**
 * Reusable Mobius Heroes character sprite renderer connecting:
 * - Stage 3 Moshi sprite manifests ([CharacterSpriteRegistry]) with crisp nearest-neighbor atlas slicing
 * - Stage 4 3-pass beveled-glass VFX ([GlassVfxStageContainer])
 * - Stage 5 contact shadows, biome dust, and dark-stage rim lighting ([EnvironmentFxSpriteUnderlay])
 *
 * Until final sliced PNG atlases are packed, gracefully renders [ChibiRunnerCanvasSprite]
 * so existing screens, accessibility semantics, and testTags remain completely intact.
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
) {
  val manifest = remember(character.id) { CharacterSpriteRegistry.manifestFor(character.id) }
  val clipSpec = remember(manifest, clipId) { manifest?.resolveClip(clipId) }
  val glassPalette = remember(character.id, manifest) { resolveGlassPalette(character, manifest) }

  val activeMotif = vfxOverride ?: clipSpec?.vfxMotif ?: GlassVfxMotif.NONE
  val maxShards = clipSpec?.maxGlassShards?.takeIf { it > 0 } ?: 10
  val shouldEmitDust = isRunning || (clipSpec?.dustEventFrames?.isNotEmpty() == true)
  val canDrawAtlas = atlasBitmap != null && clipSpec != null && clipSpec.isPackedAtlasReady

  val cycleDurationMs = remember(clipSpec) {
    if (clipSpec != null && clipSpec.fps > 0 && clipSpec.frameCount > 0) {
      ((clipSpec.frameCount * 1000L) / clipSpec.fps).toInt().coerceIn(320, 2400)
    } else {
      760
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "hero_fx_${character.id}_$clipId")
  val cycleProgress by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = cycleDurationMs, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "cycle_${character.id}",
  )

  val activeFrameIndex = if (clipSpec != null) {
    clipSpec.frameIndexAt((cycleProgress * cycleDurationMs).toLong())
  } else {
    0
  }
  val effectiveElevation = remember(elevationNormalized, clipSpec, activeFrameIndex) {
    val isAerialFrame = clipSpec?.aerialFrames?.contains(activeFrameIndex) == true
    if (isAerialFrame) maxOf(elevationNormalized, 0.72f) else elevationNormalized
  }

  EnvironmentFxSpriteUnderlay(
    environment = environment,
    elevationNormalized = effectiveElevation,
    dustPhase = cycleProgress + phaseOffset,
    showDust = shouldEmitDust,
    modifier = modifier,
  ) {
    GlassVfxStageContainer(
      motif = activeMotif,
      palette = glassPalette,
      progress = cycleProgress,
      maxShards = maxShards,
    ) {
      if (canDrawAtlas && atlasBitmap != null && clipSpec != null) {
        val frameRect = clipSpec.frames[activeFrameIndex.coerceIn(0, clipSpec.frames.lastIndex)]
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(spriteSize)
            .semantics {
              contentDescription = "${character.displayName} ${clipSpec.displayName} sprite"
            },
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            drawImage(
              image = atlasBitmap,
              srcOffset = IntOffset(frameRect.x, frameRect.y),
              srcSize = IntSize(frameRect.width, frameRect.height),
              dstOffset = IntOffset.Zero,
              dstSize = IntSize(
                size.width.roundToInt().coerceAtLeast(1),
                size.height.roundToInt().coerceAtLeast(1),
              ),
              filterQuality = FilterQuality.None,
            )
          }
        }
      } else {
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
