package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.example.domain.model.EnvironmentBackdrop
import com.example.ui.theme.EnvironmentAtmosphere
import com.example.ui.theme.MobiusDeepVoid
import com.example.ui.theme.MobiusGoldRing
import com.example.ui.theme.MobiusLightPalette
import kotlin.math.roundToInt

/**
 * Pixel-aligned horizontal translations for the three seamless background parallax tiles.
 */
internal data class ParallaxTileOffsets(
  val tileWidthPx: Float,
  val tile0X: Float,
  val tile1X: Float,
  val tile2X: Float,
)

/**
 * Computes the exact integer-pixel width of one seamlessly tiled parallax backdrop panel
 * (1.35× container width) so adjacent tiles align with zero sub-pixel seam drift.
 */
internal fun computeParallaxTileWidthPx(containerWidthPx: Float): Int =
  (containerWidthPx.coerceAtLeast(1f) * 1.35f).roundToInt().coerceAtLeast(1)

/**
 * Allocation-free draw-phase horizontal translation for tile [tileIndex] (0, 1, or 2)
 * using an exact integer-pixel tile step so adjacent tiles never develop 1-pixel rounding gaps.
 */
internal fun computeParallaxTileTranslationX(
  tileIndex: Int,
  bgScroll: Float,
  tileWidthPx: Int,
): Float {
  val safeTileWidth = tileWidthPx.coerceAtLeast(1)
  val baseInt = (-(bgScroll * safeTileWidth.toFloat())).roundToInt()
  return (baseInt + tileIndex * safeTileWidth).toFloat()
}

/**
 * Computes pixel-aligned X offsets for the three seamlessly tiled background layers
 * (normal, horizontally mirrored, normal) from normalized scroll progress [bgScroll] in 0f..1f.
 */
internal fun computeParallaxTileOffsets(
  bgScroll: Float,
  containerWidthPx: Float,
): ParallaxTileOffsets {
  val tileWidthPx = computeParallaxTileWidthPx(containerWidthPx)
  return ParallaxTileOffsets(
    tileWidthPx = tileWidthPx.toFloat(),
    tile0X = computeParallaxTileTranslationX(0, bgScroll, tileWidthPx),
    tile1X = computeParallaxTileTranslationX(1, bgScroll, tileWidthPx),
    tile2X = computeParallaxTileTranslationX(2, bgScroll, tileWidthPx),
  )
}

/**
 * Computes the horizontal checkerboard runway pixel shift from normalized foreground scroll [fgScroll].
 */
internal fun computeForegroundRunwayOffsetPx(
  fgScroll: Float,
  cellSizePx: Float,
): Float = fgScroll * cellSizePx * 2f

/**
 * Mutable draw-phase cache for runway gradients and ring strokes keyed on canvas height and palette,
 * avoiding per-frame Brush and Stroke allocations inside [ParallaxStageBackdrop]'s foreground Canvas.
 */
private class ParallaxRunwayDrawCache {
  var cachedHeight: Float = -1f
  var cachedGroundFraction: Float = -1f
  var cachedAtmosphere: EnvironmentAtmosphere? = null
  var turfBrush: Brush? = null
  var pearlWashBrush: Brush? = null
  var ringShadowStroke: Stroke? = null
  var ringGoldStroke: Stroke? = null

  fun ensureUpdated(
    canvasHeight: Float,
    groundHeightFraction: Float,
    atmosphere: EnvironmentAtmosphere?,
  ) {
    if (
      cachedHeight == canvasHeight &&
      cachedGroundFraction == groundHeightFraction &&
      cachedAtmosphere == atmosphere
    ) {
      return
    }
    cachedHeight = canvasHeight
    cachedGroundFraction = groundHeightFraction
    cachedAtmosphere = atmosphere

    val groundTop = canvasHeight * (1f - groundHeightFraction)
    val groundH = canvasHeight - groundTop
    val cell = (groundH * 0.36f).coerceIn(14f, 42f)

    if (atmosphere != null) {
      turfBrush = Brush.verticalGradient(
        colors = listOf(atmosphere.runwayTurfLight, atmosphere.runwayTurfDark),
        startY = groundTop,
        endY = groundTop + cell * 0.42f,
      )
      pearlWashBrush = Brush.verticalGradient(
        0f to Color.Transparent,
        0.65f to MobiusLightPalette.PureWhite.copy(alpha = 0.35f),
        1f to MobiusLightPalette.PureWhite.copy(alpha = 0.75f),
        startY = groundTop + cell * 0.6f,
        endY = canvasHeight.coerceAtLeast(groundTop + cell * 0.6f + 1f),
      )
    } else {
      turfBrush = null
      pearlWashBrush = null
    }

    val ringRadius = (canvasHeight * 0.025f).coerceIn(6f, 14f)
    ringShadowStroke = Stroke(width = ringRadius * 0.38f)
    ringGoldStroke = Stroke(width = ringRadius * 0.34f)
  }
}

/**
 * Side-scrolling parallax environment renderer combining generated HD pixel-art
 * backdrops with seamlessly scrolling checker-ground runway tiles and drifting rings.
 *
 * Background tile translation and foreground runway/ring scrolling are deferred to Compose's
 * draw phase (`graphicsLayer` and `Canvas`) so continuous scrolling avoids per-frame subtree
 * recomposition and layout passes.
 */
@Composable
fun ParallaxStageBackdrop(
  environment: EnvironmentBackdrop,
  scrollDurationMillis: Int = 18000,
  groundHeightFraction: Float = 0.20f,
  showFloatingRings: Boolean = true,
  useWhiteAtmosphere: Boolean = false,
  atmosphere: EnvironmentAtmosphere? = null,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "parallax_${environment.id}")
  // Keep as State<Float> (not delegated) so scroll values are read ONLY in graphicsLayer/Canvas draw phase
  val bgScrollState = infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = scrollDurationMillis, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "bgScroll",
  )
  val fgScrollState = infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = (scrollDurationMillis / 4).coerceAtLeast(1800), easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "fgScroll",
  )

  val painter = painterResource(id = environment.backdropResId)
  val groundAccent = Color(environment.groundTintHex)
  val envAccent = Color(environment.accentColorHex)
  val darkVignetteBrush = remember {
    Brush.verticalGradient(
      0f to MobiusDeepVoid.copy(alpha = 0.45f),
      0.3f to Color.Transparent,
      0.68f to Color.Transparent,
      1f to MobiusDeepVoid.copy(alpha = 0.72f),
    )
  }
  val runwayDrawCache = remember { ParallaxRunwayDrawCache() }

  val density = LocalDensity.current

  BoxWithConstraints(
    modifier = modifier
      .clipToBounds()
      .background(if (useWhiteAtmosphere) MobiusLightPalette.PearlSurface else MobiusDeepVoid),
  ) {
    val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val tileWidthPx = computeParallaxTileWidthPx(containerWidthPx)
    val tileWidthDp = with(density) { tileWidthPx.toDp() }

    // Seamlessly tiled background (tile 1 normal + tile 2 mirrored + tile 3 normal) translated in draw phase
    Image(
      painter = painter,
      contentDescription = "${environment.name} side-scrolling backdrop",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxHeight()
        .requiredWidth(tileWidthDp)
        .graphicsLayer {
          translationX = computeParallaxTileTranslationX(0, bgScrollState.value, tileWidthPx)
        },
    )
    Image(
      painter = painter,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxHeight()
        .requiredWidth(tileWidthDp)
        .graphicsLayer {
          translationX = computeParallaxTileTranslationX(1, bgScrollState.value, tileWidthPx)
          scaleX = -1f
        },
    )
    Image(
      painter = painter,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxHeight()
        .requiredWidth(tileWidthDp)
        .graphicsLayer {
          translationX = computeParallaxTileTranslationX(2, bgScrollState.value, tileWidthPx)
        },
    )

    // Living atmospheric blend:
    // - White foundation mode leaves the central artwork vibrant & unobstructed while
    //   blending white smoothly into the environment hue at the top and bottom edges.
    // - Default dark mode preserves Milestone 1 vignettes for unmodified screens.
    if (useWhiteAtmosphere && atmosphere != null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(atmosphere.topAtmosphereBrush),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(atmosphere.bottomAtmosphereBrush),
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(darkVignetteBrush),
      )
    }

    // Foreground parallax checker ground + floating collectible rings (draw-phase state read)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val fgScroll = fgScrollState.value
      val groundTop = size.height * (1f - groundHeightFraction)
      val groundH = size.height - groundTop
      val cell = (groundH * 0.36f).coerceIn(14f, 42f)
      val offsetPx = computeForegroundRunwayOffsetPx(fgScroll = fgScroll, cellSizePx = cell)

      runwayDrawCache.ensureUpdated(
        canvasHeight = size.height,
        groundHeightFraction = groundHeightFraction,
        atmosphere = if (useWhiteAtmosphere) atmosphere else null,
      )

      if (useWhiteAtmosphere && atmosphere != null) {
        // Sunlit layered turf band matching the environment's color identity
        val turfBrush = runwayDrawCache.turfBrush
        if (turfBrush != null) {
          drawRect(
            brush = turfBrush,
            topLeft = Offset(0f, groundTop),
            size = Size(size.width, cell * 0.42f),
          )
        }
        // Crisp glossy white rim highlight reminiscent of DS Lite polish
        drawRect(
          color = Color.White.copy(alpha = 0.78f),
          topLeft = Offset(0f, groundTop),
          size = Size(size.width, 3.5f),
        )

        // Bright, refined checkerboard runway tinted by the active environment
        val startX = -offsetPx - cell * 2f
        var col = 0
        var x = startX
        while (x < size.width + cell * 2f) {
          for (row in 0..3) {
            val y = groundTop + cell * 0.4f + row * cell
            if (y < size.height) {
              val light = (col + row) % 2 == 0
              drawRect(
                color = if (light) {
                  atmosphere.runwayCheckerLight.copy(alpha = 0.94f)
                } else {
                  atmosphere.runwayCheckerDark.copy(alpha = 0.92f)
                },
                topLeft = Offset(x, y),
                size = Size(cell + 1f, cell + 1f),
              )
            }
          }
          x += cell
          col++
        }

        // Subtle pearl wash blending bottom edge of runway right into the white nav dock
        val pearlBrush = runwayDrawCache.pearlWashBrush
        if (pearlBrush != null) {
          drawRect(
            brush = pearlBrush,
            topLeft = Offset(0f, groundTop + cell * 0.6f),
            size = Size(size.width, (size.height - (groundTop + cell * 0.6f)).coerceAtLeast(1f)),
          )
        }
      } else {
        // Original Milestone 1 turf strip & checker ground
        drawRect(
          color = groundAccent.copy(alpha = 0.85f),
          topLeft = Offset(0f, groundTop),
          size = Size(size.width, cell * 0.32f),
        )
        drawRect(
          color = Color.White.copy(alpha = 0.35f),
          topLeft = Offset(0f, groundTop),
          size = Size(size.width, 3f),
        )

        val startX = -offsetPx - cell * 2f
        var col = 0
        var x = startX
        while (x < size.width + cell * 2f) {
          for (row in 0..3) {
            val y = groundTop + cell * 0.3f + row * cell
            if (y < size.height) {
              val dark = (col + row) % 2 == 0
              drawRect(
                color = if (dark) {
                  Color(0xFF1B1928).copy(alpha = 0.90f)
                } else {
                  Color(0xFF2D2B42).copy(alpha = 0.88f)
                },
                topLeft = Offset(x, y),
                size = Size(cell + 1f, cell + 1f),
              )
            }
          }
          x += cell
          col++
        }

        drawLine(
          color = envAccent.copy(alpha = 0.6f),
          start = Offset(0f, groundTop),
          end = Offset(size.width, groundTop),
          strokeWidth = 2.5f,
        )
      }

      // Floating gold rings scrolling faster than backdrop
      if (showFloatingRings) {
        val ringRadius = (size.height * 0.025f).coerceIn(6f, 14f)
        val spacing = size.width * 0.38f
        val ringY = groundTop - ringRadius * 3.1f
        val shadowStroke = runwayDrawCache.ringShadowStroke ?: Stroke(width = ringRadius * 0.38f)
        val goldStroke = runwayDrawCache.ringGoldStroke ?: Stroke(width = ringRadius * 0.34f)
        for (i in 0..4) {
          val rx = ((i * spacing) - fgScroll * spacing * 2f + spacing * 3f) % (size.width + spacing) - spacing * 0.3f
          if (useWhiteAtmosphere) {
            drawCircle(
              color = Color(0xFFB36B00).copy(alpha = 0.55f),
              radius = ringRadius,
              center = Offset(rx, ringY + 2f),
              style = shadowStroke,
            )
          }
          drawCircle(
            color = MobiusGoldRing.copy(alpha = 0.95f),
            radius = ringRadius,
            center = Offset(rx, ringY),
            style = goldStroke,
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.8f),
            radius = ringRadius * 0.16f,
            center = Offset(rx - ringRadius * 0.45f, ringY - ringRadius * 0.45f),
          )
        }
      }
    }
  }
}
