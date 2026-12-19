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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import com.example.domain.model.EnvironmentBackdrop
import com.example.ui.theme.EnvironmentAtmosphere
import com.example.ui.theme.MobiusDeepVoid
import com.example.ui.theme.MobiusGoldRing
import com.example.ui.theme.MobiusLightPalette
import kotlin.math.roundToInt

/**
 * Side-scrolling parallax environment renderer combining generated HD pixel-art
 * backdrops with seamlessly scrolling checker-ground runway tiles and drifting rings.
 *
 * Reused across Team showcase, vertical Idle Banners, and Stage/Battlefield previews
 * so transitions preserve environment continuity.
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
  val bgScroll by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = scrollDurationMillis, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "bgScroll",
  )
  val fgScroll by infiniteTransition.animateFloat(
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

  BoxWithConstraints(
    modifier = modifier
      .background(if (useWhiteAtmosphere) MobiusLightPalette.PearlSurface else MobiusDeepVoid),
  ) {
    val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val tileWidthDp = maxWidth * 1.35f
    val tileWidthPx = containerWidthPx * 1.35f
    val scrollOffsetPx = -(bgScroll * tileWidthPx)

    // Seamlessly tiled background (tile 1 normal + tile 2 mirrored so edges never pop)
    Image(
      painter = painter,
      contentDescription = "${environment.name} side-scrolling backdrop",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxHeight()
        .requiredWidth(tileWidthDp)
        .offset { IntOffset(scrollOffsetPx.roundToInt(), 0) },
    )
    Image(
      painter = painter,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxHeight()
        .requiredWidth(tileWidthDp)
        .offset { IntOffset((scrollOffsetPx + tileWidthPx).roundToInt(), 0) }
        .graphicsLayer { scaleX = -1f },
    )
    Image(
      painter = painter,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxHeight()
        .requiredWidth(tileWidthDp)
        .offset { IntOffset((scrollOffsetPx + tileWidthPx * 2f).roundToInt(), 0) },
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
          .background(
            Brush.verticalGradient(
              0f to MobiusDeepVoid.copy(alpha = 0.45f),
              0.3f to Color.Transparent,
              0.68f to Color.Transparent,
              1f to MobiusDeepVoid.copy(alpha = 0.72f),
            ),
          ),
      )
    }

    // Foreground parallax checker ground + floating collectible rings
    Canvas(modifier = Modifier.fillMaxSize()) {
      val groundTop = size.height * (1f - groundHeightFraction)
      val groundH = size.height - groundTop
      val cell = (groundH * 0.36f).coerceIn(14f, 42f)
      val offsetPx = (fgScroll * cell * 2f)

      if (useWhiteAtmosphere && atmosphere != null) {
        // Sunlit layered turf band matching the environment's color identity
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(atmosphere.runwayTurfLight, atmosphere.runwayTurfDark),
            startY = groundTop,
            endY = groundTop + cell * 0.42f,
          ),
          topLeft = Offset(0f, groundTop),
          size = Size(size.width, cell * 0.42f),
        )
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
        drawRect(
          brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.65f to MobiusLightPalette.PureWhite.copy(alpha = 0.35f),
            1f to MobiusLightPalette.PureWhite.copy(alpha = 0.75f),
          ),
          topLeft = Offset(0f, groundTop + cell * 0.6f),
          size = Size(size.width, (size.height - (groundTop + cell * 0.6f)).coerceAtLeast(1f)),
        )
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
        for (i in 0..4) {
          val rx = ((i * spacing) - fgScroll * spacing * 2f + spacing * 3f) % (size.width + spacing) - spacing * 0.3f
          if (useWhiteAtmosphere) {
            drawCircle(
              color = Color(0xFFB36B00).copy(alpha = 0.55f),
              radius = ringRadius,
              center = Offset(rx, ringY + 2f),
              style = Stroke(width = ringRadius * 0.38f),
            )
          }
          drawCircle(
            color = MobiusGoldRing.copy(alpha = 0.95f),
            radius = ringRadius,
            center = Offset(rx, ringY),
            style = Stroke(width = ringRadius * 0.34f),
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
