package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.PlaceholderTag
import com.example.ui.theme.MobiusLightPalette
import kotlinx.coroutines.delay

/**
 * Full-bleed Title Screen & loading sequence styled with the
 * White Foundation / Living Color / DS Lite-inspired aesthetic.
 */
@Composable
fun TitleScreen(
  onEnterGame: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isBooting by remember { mutableStateOf(false) }
  var bootProgress by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isBooting) {
    if (isBooting) {
      val steps = 16
      for (i in 1..steps) {
        delay(55)
        bootProgress = i / steps.toFloat()
      }
      onEnterGame()
    }
  }

  val infinite = rememberInfiniteTransition(label = "title_pulse")
  val ringGlow by infinite.animateFloat(
    initialValue = 0.65f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(1600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "ringGlow",
  )

  Box(modifier = modifier.fillMaxSize()) {
    Image(
      painter = painterResource(id = R.drawable.img_title_hero),
      contentDescription = "Planet Mobius twilight horizon",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )

    // Luminous white-to-sky living gradient keeping the center horizon vivid & clear
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            0.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.88f),
            0.30f to Color(0xFFD8F0FF).copy(alpha = 0.56f),
            0.55f to Color.Transparent,
            0.78f to MobiusLightPalette.PureWhite.copy(alpha = 0.62f),
            1.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.94f),
          ),
        ),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top badge
      PlaceholderTag(
        text = "MILESTONE 1 · ARCHITECTURE FOUNDATION",
        accent = MobiusLightPalette.ElectricBlue,
        useLightFoundation = true,
      )

      // Center Title Emblem & Wordmark in crisp DS Lite white-aura presentation
      Surface(
        color = MobiusLightPalette.PureWhite.copy(alpha = 0.88f),
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 10.dp,
        border = BorderStroke(1.5.dp, MobiusLightPalette.SkyBlue.copy(alpha = 0.45f)),
        modifier = Modifier.widthIn(max = 460.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .background(
              Brush.verticalGradient(
                listOf(
                  MobiusLightPalette.PureWhite,
                  Color(0xFFEAF6FF),
                  Color(0xFFEBFBF3),
                ),
              ),
            )
            .padding(horizontal = 30.dp, vertical = 26.dp),
        ) {
          Canvas(modifier = Modifier.size(84.dp)) {
            val stroke = size.minDimension * 0.085f
            drawCircle(
              color = MobiusLightPalette.VividGold.copy(alpha = 0.45f * ringGlow),
              radius = size.minDimension * 0.48f,
              style = Stroke(width = stroke * 1.6f),
            )
            drawCircle(
              color = MobiusLightPalette.ElectricBlue.copy(alpha = ringGlow),
              radius = size.minDimension * 0.36f,
              style = Stroke(width = stroke),
            )
            drawCircle(
              color = MobiusLightPalette.EmeraldGreen.copy(alpha = ringGlow),
              radius = size.minDimension * 0.14f,
            )
            drawLine(
              color = MobiusLightPalette.WarmGold,
              start = Offset(size.width * 0.08f, size.height * 0.65f),
              end = Offset(size.width * 0.92f, size.height * 0.35f),
              strokeWidth = stroke * 0.7f,
              cap = StrokeCap.Round,
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "MOBIUS",
            style = MaterialTheme.typography.displayLarge.copy(
              fontSize = 46.sp,
              letterSpacing = 6.sp,
            ),
            color = MobiusLightPalette.InkPrimary,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "HEROES",
            style = MaterialTheme.typography.displaySmall.copy(
              fontSize = 26.sp,
              letterSpacing = 10.sp,
            ),
            color = MobiusLightPalette.ElectricBlue,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.title_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MobiusLightPalette.InkSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }

      // Bottom Enter Button / Boot Loading Sequence
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 420.dp),
      ) {
        if (isBooting) {
          Surface(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.95f),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 6.dp,
            border = BorderStroke(1.25.dp, MobiusLightPalette.SkyBlue.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = stringResource(R.string.title_loading_label),
                style = MaterialTheme.typography.labelMedium,
                color = MobiusLightPalette.ElectricBlue,
              )
              Spacer(modifier = Modifier.height(10.dp))
              LinearProgressIndicator(
                progress = { bootProgress },
                color = MobiusLightPalette.EmeraldGreen,
                trackColor = MobiusLightPalette.SoftFrost,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(4.dp)),
              )
            }
          }
        } else {
          Button(
            onClick = { isBooting = true },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MobiusLightPalette.ElectricBlue,
              contentColor = MobiusLightPalette.PureWhite,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = MobiusLightPalette.ElectricBlue.copy(alpha = 0.3f),
                spotColor = MobiusLightPalette.ElectricBlue.copy(alpha = 0.45f),
              )
              .testTag("title_enter_button"),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = stringResource(R.string.title_enter_action),
              style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = stringResource(R.string.title_no_mtx_note),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.EmeraldGreen,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
