package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.domain.model.ChaosEmeraldColor
import kotlin.math.min

/**
 * High-Definition (HD) glass Chaos Emerald icon modeled after classic brilliant-cut crystal gems
 * with multi-pass bevels, transparent internal refraction, and specular rim highlights
 * corresponding to the 7 canonical Chaos Emerald colors.
 */
@Composable
fun PhysicalChaosEmeraldIcon(
  color: ChaosEmeraldColor,
  modifier: Modifier = Modifier,
) {
  val accent = Color(color.accentColorHex)
  val secondary = Color(color.auraSecondaryHex)
  PhysicalChaosEmeraldCanvas(accent = accent, secondary = secondary, modifier = modifier)
}

@Composable
fun PhysicalChaosEmeraldCanvas(
  accent: Color,
  secondary: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val minDim = min(w, h)

    // Outer drop shadow / depth halo
    drawCircle(
      color = accent.copy(alpha = 0.24f),
      radius = minDim * 0.48f,
      center = Offset(w * 0.5f, h * 0.54f),
    )

    // Main Gem Pavilion & Crown Path (Brilliant Cut)
    val gemPath = Path().apply {
      // Top table (flat top edge)
      moveTo(w * 0.32f, h * 0.22f)
      lineTo(w * 0.68f, h * 0.22f)
      // Upper girdle right
      lineTo(w * 0.88f, h * 0.42f)
      // Lower pavilion point (bottom tip)
      lineTo(w * 0.50f, h * 0.94f)
      // Lower pavilion left
      lineTo(w * 0.12f, h * 0.42f)
      close()
    }

    // Pass 1: Transparent crystal glass body fill with radial gradient
    drawPath(
      path = gemPath,
      brush = Brush.radialGradient(
        0.0f to Color.White.copy(alpha = 0.88f),
        0.35f to secondary.copy(alpha = 0.68f),
        0.75f to accent.copy(alpha = 0.80f),
        1.0f to accent.copy(alpha = 0.94f),
        center = Offset(w * 0.45f, h * 0.38f),
        radius = minDim * 0.55f,
      ),
    )

    // Pass 2: Internal faceted refraction lines (brilliant-cut star & upper girdle facets)
    val facetPath1 = Path().apply {
      moveTo(w * 0.32f, h * 0.22f)
      lineTo(w * 0.50f, h * 0.50f)
      lineTo(w * 0.68f, h * 0.22f)
    }
    drawPath(facetPath1, color = Color.White.copy(alpha = 0.62f), style = Stroke(width = 1.8f, cap = StrokeCap.Round))

    val facetPath2 = Path().apply {
      moveTo(w * 0.32f, h * 0.22f)
      lineTo(w * 0.12f, h * 0.42f)
      lineTo(w * 0.50f, h * 0.50f)
    }
    drawPath(facetPath2, color = accent.copy(alpha = 0.50f), style = Stroke(width = 1.4f))

    val facetPath3 = Path().apply {
      moveTo(w * 0.68f, h * 0.22f)
      lineTo(w * 0.88f, h * 0.42f)
      lineTo(w * 0.50f, h * 0.50f)
    }
    drawPath(facetPath3, color = accent.copy(alpha = 0.50f), style = Stroke(width = 1.4f))

    val pavilionFacets = Path().apply {
      moveTo(w * 0.50f, h * 0.50f)
      lineTo(w * 0.50f, h * 0.94f)
      moveTo(w * 0.12f, h * 0.42f)
      lineTo(w * 0.50f, h * 0.94f)
      moveTo(w * 0.88f, h * 0.42f)
      lineTo(w * 0.50f, h * 0.94f)
    }
    drawPath(pavilionFacets, color = Color.Black.copy(alpha = 0.32f), style = Stroke(width = 1.5f))

    // Pass 3: Crisp top table specular highlight (glass sheen)
    val sheenPath = Path().apply {
      moveTo(w * 0.36f, h * 0.25f)
      lineTo(w * 0.64f, h * 0.25f)
      lineTo(w * 0.58f, h * 0.34f)
      lineTo(w * 0.42f, h * 0.34f)
      close()
    }
    drawPath(sheenPath, color = Color.White.copy(alpha = 0.90f))

    // Pass 4: Outer beveled gem border rim
    drawPath(
      path = gemPath,
      color = Color.White.copy(alpha = 0.88f),
      style = Stroke(width = 2.2f, cap = StrokeCap.Round),
    )
  }
}
