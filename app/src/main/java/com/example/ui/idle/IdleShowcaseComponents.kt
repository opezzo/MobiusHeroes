package com.example.ui.idle

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.animation.IdleShowcaseArtStatus
import com.example.domain.animation.IdleShowcaseAssetRegistry
import com.example.domain.animation.IdleShowcaseSpec
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.HeroCharacter
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.animation.computeNearestNeighborDrawSpec
import com.example.ui.animation.rememberSpriteAtlas
import com.example.ui.components.EmeraldAuraOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Faceted Chaos Emerald Essence gem icon matching [GoldRingIcon] and [ChaosShardIcon].
 */
@Composable
fun ChaosEssenceGemIcon(
  color: ChaosEmeraldColor,
  modifier: Modifier = Modifier,
) {
  val accent = Color(color.accentColorHex)
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
      moveTo(w * 0.5f, h * 0.04f)
      lineTo(w * 0.90f, h * 0.36f)
      lineTo(w * 0.72f, h * 0.96f)
      lineTo(w * 0.28f, h * 0.96f)
      lineTo(w * 0.10f, h * 0.36f)
      close()
    }
    drawPath(
      path = path,
      brush = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = 0.85f), accent, accent.copy(alpha = 0.72f)),
      ),
    )
    drawPath(
      path = path,
      color = Color(0xFF0E1726).copy(alpha = 0.45f),
      style = Stroke(width = (size.minDimension * 0.09f).coerceAtLeast(1.2f)),
    )
    // Inner top facet highlight
    val innerFacet = Path().apply {
      moveTo(w * 0.5f, h * 0.16f)
      lineTo(w * 0.72f, h * 0.38f)
      lineTo(w * 0.5f, h * 0.68f)
      lineTo(w * 0.28f, h * 0.38f)
      close()
    }
    drawPath(innerFacet, color = Color.White.copy(alpha = 0.32f))
  }
}

/**
 * Hybrid Idle Banner Character Showcase stage:
 * - Static collapsed artwork (frame locked at index 0, character loop disabled)
 * - Animated expanded showcase (loops dedicated HD pixel-art showcase atlas frames)
 * - Layered environmental art + character-specific lighting/particle effects
 * - Pauses environmental & character animations automatically when lifecycle/screen is paused
 * - Clearly labels placeholder characters with [IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK]
 */
@Composable
fun IdleShowcaseArtworkView(
  character: HeroCharacter,
  theme: CharacterIdleBannerTheme,
  essenceColor: ChaosEmeraldColor,
  environmentId: String?,
  equippedAura: EmeraldAuraSpec?,
  isAssigned: Boolean,
  isExpanded: Boolean,
  isScreenVisible: Boolean,
  stageHeight: Dp,
  spriteSize: Dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isLifecycleActive by remember(lifecycleOwner) {
    mutableStateOfCompat(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isLifecycleActive = true
        Lifecycle.Event.ON_PAUSE,
        Lifecycle.Event.ON_STOP,
        -> isLifecycleActive = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val spec = remember(character.id) { IdleShowcaseAssetRegistry.resolve(character.id) }
  val backdrop = remember(character.id, environmentId) {
    IdleShowcaseAssetRegistry.resolveBackdrop(character.id, environmentId)
  }

  // Environmental lighting & subtle particles animate smoothly while active/visible,
  // and freeze cleanly when screen/lifecycle is paused.
  val isEnvironmentMotionActive = isScreenVisible && isLifecycleActive
  // Character sprite loop runs ONLY when expanded AND screen/lifecycle is active.
  val isCharacterAnimationActive = isExpanded && isScreenVisible && isLifecycleActive

  val envPhaseState = remember(character.id) { mutableFloatStateOf(0.18f) }
  LaunchedEffect(character.id, isEnvironmentMotionActive, isExpanded) {
    if (!isEnvironmentMotionActive) return@LaunchedEffect
    var lastNanos = withInfiniteAnimationFrameNanos { it }
    val cycleSeconds = if (isExpanded) 5.5f else 9.0f
    while (true) {
      val nowNanos = withInfiniteAnimationFrameNanos { it }
      val dtSec = ((nowNanos - lastNanos).coerceAtLeast(0L).coerceAtMost(100_000_000L)) / 1_000_000_000f
      lastNanos = nowNanos
      envPhaseState.floatValue = (envPhaseState.floatValue + dtSec / cycleSeconds) % 1f
    }
  }

  var activeFrameIndex by remember(character.id) { mutableIntStateOf(0) }
  LaunchedEffect(character.id, spec.atlasResourceName, isCharacterAnimationActive) {
    if (!isCharacterAnimationActive || !spec.isProductionArtwork || spec.loopFrames.size <= 1) {
      if (!isExpanded) activeFrameIndex = 0
      return@LaunchedEffect
    }
    var accumulatedNanos = 0L
    var lastNanos = withInfiniteAnimationFrameNanos { it }
    while (true) {
      val nowNanos = withInfiniteAnimationFrameNanos { it }
      val dtNanos = (nowNanos - lastNanos).coerceAtLeast(0L).coerceAtMost(150_000_000L)
      lastNanos = nowNanos
      accumulatedNanos += dtNanos
      val elapsedMs = accumulatedNanos / 1_000_000L
      val frameIdx = ((elapsedMs * spec.loopFps.toLong()) / 1000L).toInt() % spec.loopFrames.size
      if (frameIdx != activeFrameIndex) {
        activeFrameIndex = frameIdx
      }
    }
  }

  val loadedAtlas = if (spec.isProductionArtwork) {
    rememberSpriteAtlas(atlasResourceName = spec.atlasResourceName)
  } else null

  val primaryBgResId = remember(backdrop.primaryDrawableName) {
    AndroidDrawableAtlasSource.resolveDrawableResId(context, backdrop.primaryDrawableName)
  }
  val skyBgResId = remember(backdrop.distantSkyDrawableName) {
    AndroidDrawableAtlasSource.resolveDrawableResId(context, backdrop.distantSkyDrawableName)
  }
  val fgBgResId = remember(backdrop.foregroundAccentDrawableName) {
    AndroidDrawableAtlasSource.resolveDrawableResId(context, backdrop.foregroundAccentDrawableName)
  }

  val essenceUiColor = Color(essenceColor.accentColorHex)
  val stageShape = RoundedCornerShape(16.dp)

  Box(
    modifier = modifier
      .height(stageHeight)
      .clip(stageShape)
      .background(
        Brush.verticalGradient(
          colors = listOf(theme.backgroundStart, theme.backgroundMid, theme.backgroundEnd),
        ),
      )
      .border(
        width = 1.2.dp,
        color = theme.borderPrimary.copy(alpha = if (isExpanded) 0.65f else 0.42f),
        shape = stageShape,
      ),
    contentAlignment = Alignment.Center,
  ) {
    // Layer 1: Distant sky band (when present for hero environment)
    if (skyBgResId != 0) {
      Image(
        painter = painterResource(id = skyBgResId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .alpha(if (theme.isDarkSurface) 0.36f else 0.45f),
      )
    }

    // Layer 2: Primary layered environmental artwork vista
    if (primaryBgResId != 0) {
      val driftPx = if (isExpanded && isEnvironmentMotionActive) {
        (sin(envPhaseState.floatValue * 2f * PI) * 5.0).roundToInt()
      } else {
        0
      }
      Image(
        painter = painterResource(id = primaryBgResId),
        contentDescription = "${character.displayName} showcase environment backdrop",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .offset { IntOffset(driftPx, 0) }
          .alpha(
            when {
              theme.isDarkSurface -> if (isExpanded) 0.88f else 0.72f
              isExpanded -> 0.56f
              else -> 0.42f
            },
          ),
      )
    }

    // Layer 3: Contrast scrim & ground anchor gradient for crisp character readability
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = if (theme.isDarkSurface) {
              listOf(
                Color(0x660B0E17),
                Color(0x33140E18),
                Color(0xCC11151E),
              )
            } else {
              listOf(
                theme.backgroundStart.copy(alpha = 0.28f),
                theme.backgroundMid.copy(alpha = 0.16f),
                theme.backgroundEnd.copy(alpha = if (isExpanded) 0.48f else 0.56f),
              )
            },
          ),
        ),
    )

    // Layer 4: Foreground palms / environmental framing silhouette on coastal showcases
    if (fgBgResId != 0 && isExpanded) {
      Image(
        painter = painterResource(id = fgBgResId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .alpha(0.32f),
      )
    }

    // Layer 5: Character-specific lighting, energy ribbons & environmental particles
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .testTag("idle_bg_fx_${character.id}")
        .semantics {
          stateDescription = if (isEnvironmentMotionActive) "envMotion=active" else "envMotion=paused"
        },
    ) {
      drawIdleShowcaseEnvironmentFx(
        theme = theme,
        essenceColor = essenceUiColor,
        phase = envPhaseState.floatValue,
        isExpanded = isExpanded,
        isAssigned = isAssigned,
      )
    }

    // Layer 6: Equipped Chaos Emerald aura (pauses cleanly when collapsed or lifecycle paused)
    EmeraldAuraOverlay(
      aura = equippedAura,
      spriteSize = spriteSize,
      characterId = character.id,
      animate = isCharacterAnimationActive,
    )

    // Layer 7: Showcase Character Artwork (Production Pixel Art vs Honest Pending Placeholder)
    if (spec.isProductionArtwork) {
      val frameRect = if (isCharacterAnimationActive && spec.loopFrames.isNotEmpty()) {
        spec.loopFrames[activeFrameIndex.coerceIn(0, spec.loopFrames.lastIndex)]
      } else {
        spec.staticFrameRect ?: spec.loopFrames.first()
      }
      val showcaseTag = if (isCharacterAnimationActive) {
        "idle_showcase_animated_${character.id}"
      } else {
        "idle_showcase_static_${character.id}"
      }
      val modeLabel = if (isCharacterAnimationActive) "animated" else "static"

      Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
          .size(spriteSize)
          .testTag(showcaseTag)
          .semantics {
            contentDescription = "${character.displayName} $modeLabel showcase illustration"
            stateDescription = "mode=$modeLabel frame=$activeFrameIndex art=${spec.artStatus.name}"
          },
      ) {
        if (loadedAtlas != null) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val drawSpec = computeNearestNeighborDrawSpec(
              canvasWidthPx = size.width,
              canvasHeightPx = size.height,
              frameRect = frameRect,
              pivot = spec.pivot,
            )
            drawImage(
              image = loadedAtlas.bitmap,
              srcOffset = drawSpec.srcOffset,
              srcSize = drawSpec.srcSize,
              dstOffset = drawSpec.dstOffset,
              dstSize = drawSpec.dstSize,
              filterQuality = FilterQuality.None,
            )
          }
        } else {
          // Transient initial decode state (never emits fake ChibiRunnerCanvasSprite)
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
              color = theme.spotlightColor.copy(alpha = 0.25f),
              radius = size.minDimension * 0.28f,
              center = Offset(size.width * 0.5f, size.height * 0.62f),
            )
          }
        }
      }
    } else {
      PlaceholderShowcaseEmblem(
        character = character,
        spec = spec,
        theme = theme,
        isExpanded = isExpanded,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@Composable
private fun PlaceholderShowcaseEmblem(
  character: HeroCharacter,
  spec: IdleShowcaseSpec,
  theme: CharacterIdleBannerTheme,
  isExpanded: Boolean,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .testTag("idle_art_pending_${character.id}")
      .semantics {
        contentDescription = "${character.displayName} showcase artwork pending"
        stateDescription = "art=${IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK.name}"
      },
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 6.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(if (isExpanded) 74.dp else 48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(theme.borderPrimary.copy(alpha = 0.14f))
          .border(1.5.dp, theme.borderPrimary.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
      ) {
        Text(
          text = character.codeLabel.take(6),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = theme.titleColor,
          maxLines = 1,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "ARTWORK PENDING",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = theme.metricLabelColor,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
      if (isExpanded && spec.placeholderNotice != null) {
        Text(
          text = "Placeholder emblem · Production showcase queued",
          style = MaterialTheme.typography.labelSmall,
          color = theme.subtitleColor,
          textAlign = TextAlign.Center,
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * Draws layered lighting halos, character-specific motif accents, and restrained
 * drifting particles over the environmental backdrop.
 */
internal fun DrawScope.drawIdleShowcaseEnvironmentFx(
  theme: CharacterIdleBannerTheme,
  essenceColor: Color,
  phase: Float,
  isExpanded: Boolean,
  isAssigned: Boolean,
) {
  val w = size.width
  val h = size.height
  val twoPi = (2.0 * PI).toFloat()

  // Ambient character + essence lighting halo around center showcase
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        theme.spotlightColor.copy(alpha = if (isAssigned) 0.34f else 0.16f),
        essenceColor.copy(alpha = if (isAssigned) 0.16f else 0.05f),
        Color.Transparent,
      ),
      center = Offset(w * 0.50f, h * 0.62f),
      radius = h * (if (isExpanded) 0.68f else 0.78f),
    ),
    center = Offset(w * 0.50f, h * 0.62f),
    radius = h * 0.75f,
  )

  // Ground reflection horizon band
  drawOval(
    color = if (theme.isDarkSurface) {
      theme.borderPrimary.copy(alpha = 0.28f)
    } else {
      Color(0xFF0E1726).copy(alpha = 0.16f)
    },
    topLeft = Offset(w * 0.22f, h * 0.84f),
    size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.10f),
  )

  // Character-specific environmental energy overlays
  when (theme.frameStyle) {
    BannerFrameStyle.SPEED_STREAK_CHEVRON -> {
      val lineCount = if (isExpanded) 5 else 3
      for (i in 0 until lineCount) {
        val progress = (phase + i / lineCount.toFloat()) % 1f
        val y = h * (0.20f + i * 0.16f)
        val xStart = -w * 0.15f + progress * (w * 1.15f)
        drawLine(
          color = theme.borderSecondary.copy(alpha = if (isAssigned) 0.36f else 0.18f),
          start = Offset(xStart, y),
          end = Offset(xStart + w * 0.22f, y - h * 0.06f),
          strokeWidth = if (isExpanded) 3.0f else 2.0f,
          cap = StrokeCap.Round,
        )
      }
    }
    BannerFrameStyle.AVIATION_BLUEPRINT -> {
      val reticleCenter = Offset(w * 0.50f, h * 0.50f)
      val r = h * (0.34f + 0.02f * sin(phase * twoPi))
      drawCircle(
        color = theme.borderSecondary.copy(alpha = 0.24f),
        radius = r,
        center = reticleCenter,
        style = Stroke(width = 1.6f),
      )
      val particleCount = if (isExpanded) 5 else 3
      for (i in 0 until particleCount) {
        val a = phase * twoPi + i * (twoPi / particleCount)
        val px = reticleCenter.x + cos(a) * r
        val py = reticleCenter.y + sin(a) * r * 0.55f
        drawCircle(
          color = theme.borderPrimary.copy(alpha = 0.55f),
          radius = if (isExpanded) 3.2f else 2.2f,
          center = Offset(px, py),
        )
      }
    }
    BannerFrameStyle.GUARDIAN_BASTION -> {
      val moteCount = if (isExpanded) 6 else 3
      for (i in 0 until moteCount) {
        val t = (phase + i / moteCount.toFloat()) % 1f
        val px = w * (0.14f + 0.72f * ((i * 0.37f) % 1f))
        val py = h * (0.88f - t * 0.72f)
        val diamond = Path().apply {
          moveTo(px, py - 4f)
          lineTo(px + 3f, py)
          lineTo(px, py + 4f)
          lineTo(px - 3f, py)
          close()
        }
        drawPath(diamond, color = theme.borderSecondary.copy(alpha = (1f - t) * 0.65f))
      }
    }
    BannerFrameStyle.CHAOS_CREST_DARK -> {
      val emberCount = if (isExpanded) 7 else 4
      for (i in 0 until emberCount) {
        val t = (phase + i / emberCount.toFloat()) % 1f
        val px = w * (0.12f + 0.76f * ((i * 0.29f + 0.1f) % 1f)) + sin(t * twoPi + i) * 6f
        val py = h * (0.90f - t * 0.76f)
        drawCircle(
          color = if (i % 2 == 0) theme.borderPrimary.copy(alpha = 0.72f * (1f - t))
          else theme.borderSecondary.copy(alpha = 0.62f * (1f - t)),
          radius = if (isExpanded) 3.4f else 2.4f,
          center = Offset(px, py),
        )
      }
    }
    else -> {
      val moteCount = if (isExpanded) 4 else 2
      for (i in 0 until moteCount) {
        val t = (phase + i / moteCount.toFloat()) % 1f
        val px = w * (0.20f + i * 0.18f)
        val py = h * (0.82f - t * 0.58f)
        drawCircle(
          color = essenceColor.copy(alpha = 0.45f * (1f - t)),
          radius = 2.6f,
          center = Offset(px, py),
        )
      }
    }
  }
}

private fun mutableStateOfCompat(initial: Boolean) = androidx.compose.runtime.mutableStateOf(initial)
