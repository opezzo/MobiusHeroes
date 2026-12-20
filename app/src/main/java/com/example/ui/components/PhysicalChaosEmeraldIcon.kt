package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.domain.model.ChaosEmeraldColor
import com.example.ui.animation.rememberSpriteAtlas
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Packed HD optical cut-glass Chaos Emeralds atlas specification (`res/drawable-nodpi/`).
 * Contains 7 individually extracted, lossless RGBA 256x256 brilliant-cut glass Chaos Emeralds
 * aligned 1:1 with [ChaosEmeraldColor.entries] (`GREEN, RED, BLUE, YELLOW, PURPLE, CYAN, WHITE`).
 */
object ChaosEmeraldGlassAtlas {
  const val ATLAS_RESOURCE_NAME: String = "chaos_emeralds_hd_glass_atlas_v1"
  const val CELL_SIZE_PX: Int = 256
  const val CELL_COUNT: Int = 7
  const val ATLAS_WIDTH_PX: Int = CELL_SIZE_PX * CELL_COUNT // 1792
  const val ATLAS_HEIGHT_PX: Int = CELL_SIZE_PX // 256

  val cellSize: IntSize = IntSize(CELL_SIZE_PX, CELL_SIZE_PX)

  fun cellOffsetFor(color: ChaosEmeraldColor): IntOffset =
    IntOffset(x = color.ordinal * CELL_SIZE_PX, y = 0)

  fun isValidAtlasBitmap(bitmap: ImageBitmap?): Boolean =
    bitmap != null && bitmap.width >= ATLAS_WIDTH_PX && bitmap.height >= ATLAS_HEIGHT_PX
}

/**
 * Renders one of the 7 canonical Physical Chaos Emeralds using the packed HD sculpted
 * optical glass atlas (`chaos_emeralds_hd_glass_atlas_v1`) with high-quality filtering,
 * optional refractive color glow, optional animated crown sparkle sheen, and a crisp
 * faceted fallback while the atlas finishes asynchronous decode.
 */
@Composable
fun PhysicalChaosEmeraldIcon(
  color: ChaosEmeraldColor,
  modifier: Modifier = Modifier,
  showGlow: Boolean = true,
  showSheen: Boolean = false,
  alpha: Float = 1f,
) {
  val loadedAtlas = rememberSpriteAtlas(ChaosEmeraldGlassAtlas.ATLAS_RESOURCE_NAME)
  val atlasBitmap = loadedAtlas?.bitmap?.takeIf { ChaosEmeraldGlassAtlas.isValidAtlasBitmap(it) }

  val sheenProgress = if (showSheen) {
    val transition = rememberInfiniteTransition(label = "hd_emerald_sheen_${color.name}")
    val animated by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "hd_emerald_sheen_phase_${color.name}",
    )
    animated
  } else {
    -1f
  }

  Canvas(modifier = modifier) {
    drawHdGlassChaosEmerald(
      color = color,
      atlasBitmap = atlasBitmap,
      center = Offset(size.width * 0.5f, size.height * 0.5f),
      drawSize = size.minDimension,
      showGlow = showGlow,
      sheenProgress = sheenProgress,
      alpha = alpha,
    )
  }
}

/**
 * Shared DrawScope renderer for HD optical glass Chaos Emeralds, reusable across icons,
 * showcase cards, dialogs, and orbiting aura overlays.
 */
fun DrawScope.drawHdGlassChaosEmerald(
  color: ChaosEmeraldColor,
  atlasBitmap: ImageBitmap?,
  center: Offset,
  drawSize: Float,
  showGlow: Boolean = true,
  sheenProgress: Float = -1f,
  alpha: Float = 1f,
) {
  if (drawSize <= 1f || alpha <= 0.01f) return
  val clampedAlpha = alpha.coerceIn(0f, 1f)
  val accent = Color(color.accentColorHex)
  val secondary = Color(color.auraSecondaryHex)

  // Subtle colored caustic aura behind the sculpted optical glass gem
  if (showGlow) {
    val glowRadius = drawSize * 0.52f
    drawCircle(
      brush = Brush.radialGradient(
        0.0f to secondary.copy(alpha = 0.34f * clampedAlpha),
        0.55f to accent.copy(alpha = 0.18f * clampedAlpha),
        1.0f to Color.Transparent,
        center = Offset(center.x, center.y + drawSize * 0.04f),
        radius = glowRadius,
      ),
      radius = glowRadius,
      center = Offset(center.x, center.y + drawSize * 0.04f),
    )
  }

  if (atlasBitmap != null && ChaosEmeraldGlassAtlas.isValidAtlasBitmap(atlasBitmap)) {
    val sidePx = drawSize.roundToInt().coerceAtLeast(1)
    val dstOffset = IntOffset(
      x = (center.x - sidePx * 0.5f).roundToInt(),
      y = (center.y - sidePx * 0.5f).roundToInt(),
    )
    drawImage(
      image = atlasBitmap,
      srcOffset = ChaosEmeraldGlassAtlas.cellOffsetFor(color),
      srcSize = ChaosEmeraldGlassAtlas.cellSize,
      dstOffset = dstOffset,
      dstSize = IntSize(sidePx, sidePx),
      alpha = clampedAlpha,
      filterQuality = FilterQuality.High,
    )

    // Optional restrained specular glint star on the upper crystal crown
    if (sheenProgress in 0f..1f) {
      val glintIntensity = when {
        sheenProgress < 0.22f -> sheenProgress / 0.22f
        sheenProgress < 0.44f -> 1f - ((sheenProgress - 0.22f) / 0.22f)
        else -> 0f
      } * clampedAlpha
      if (glintIntensity > 0.02f) {
        val gx = center.x - drawSize * 0.12f + drawSize * 0.24f * (sheenProgress / 0.44f).coerceIn(0f, 1f)
        val gy = center.y - drawSize * 0.22f
        val starR = drawSize * 0.16f * (0.65f + 0.35f * glintIntensity)
        drawCircle(
          brush = Brush.radialGradient(
            0.0f to Color.White.copy(alpha = 0.92f * glintIntensity),
            0.45f to secondary.copy(alpha = 0.42f * glintIntensity),
            1.0f to Color.Transparent,
            center = Offset(gx, gy),
            radius = starR,
          ),
          radius = starR,
          center = Offset(gx, gy),
          blendMode = BlendMode.Screen,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.85f * glintIntensity),
          start = Offset(gx - starR * 0.85f, gy),
          end = Offset(gx + starR * 0.85f, gy),
          strokeWidth = (drawSize * 0.032f).coerceAtLeast(1.1f),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.85f * glintIntensity),
          start = Offset(gx, gy - starR * 0.85f),
          end = Offset(gx, gy + starR * 0.85f),
          strokeWidth = (drawSize * 0.032f).coerceAtLeast(1.1f),
          cap = StrokeCap.Round,
        )
      }
    }
  } else {
    drawFallbackBrilliantEmerald(
      accent = accent,
      secondary = secondary,
      center = center,
      drawSize = drawSize,
      alpha = clampedAlpha,
    )
  }
}

/**
 * Crisp multi-faceted brilliant-cut glass vector fallback used only during async frame-0 decode
 * or headless preview environments without bundled drawable decoding.
 */
private fun DrawScope.drawFallbackBrilliantEmerald(
  accent: Color,
  secondary: Color,
  center: Offset,
  drawSize: Float,
  alpha: Float,
) {
  val left = center.x - drawSize * 0.5f
  val top = center.y - drawSize * 0.5f
  val w = drawSize
  val h = drawSize
  val minDim = min(w, h)

  val gemPath = Path().apply {
    moveTo(left + w * 0.28f, top + h * 0.18f)
    lineTo(left + w * 0.72f, top + h * 0.18f)
    lineTo(left + w * 0.92f, top + h * 0.39f)
    lineTo(left + w * 0.50f, top + h * 0.86f)
    lineTo(left + w * 0.08f, top + h * 0.39f)
    close()
  }

  drawPath(
    path = gemPath,
    brush = Brush.radialGradient(
      0.0f to Color.White.copy(alpha = 0.92f * alpha),
      0.32f to secondary.copy(alpha = 0.82f * alpha),
      0.72f to accent.copy(alpha = 0.92f * alpha),
      1.0f to accent.copy(alpha = 0.98f * alpha),
      center = Offset(left + w * 0.48f, top + h * 0.36f),
      radius = minDim * 0.52f,
    ),
  )

  val crownTable = Path().apply {
    moveTo(left + w * 0.34f, top + h * 0.21f)
    lineTo(left + w * 0.66f, top + h * 0.21f)
    lineTo(left + w * 0.60f, top + h * 0.35f)
    lineTo(left + w * 0.40f, top + h * 0.35f)
    close()
  }
  drawPath(crownTable, color = Color.White.copy(alpha = 0.62f * alpha))

  val facets = Path().apply {
    moveTo(left + w * 0.08f, top + h * 0.39f)
    lineTo(left + w * 0.92f, top + h * 0.39f)
    moveTo(left + w * 0.40f, top + h * 0.35f)
    lineTo(left + w * 0.50f, top + h * 0.86f)
    moveTo(left + w * 0.60f, top + h * 0.35f)
    lineTo(left + w * 0.50f, top + h * 0.86f)
  }
  drawPath(
    path = facets,
    color = Color.White.copy(alpha = 0.48f * alpha),
    style = Stroke(width = (minDim * 0.025f).coerceAtLeast(1f), cap = StrokeCap.Round),
  )
  drawPath(
    path = gemPath,
    color = Color.White.copy(alpha = 0.72f * alpha),
    style = Stroke(width = (minDim * 0.03f).coerceAtLeast(1.1f), cap = StrokeCap.Round),
  )
}
