package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.SonicPresentationRouter
import com.example.domain.model.CombatPreviewConfig
import com.example.domain.model.EnemyPositionKind
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.ParallaxStageBackdrop
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.resolveEnvironmentAtmosphere
import com.example.ui.vfx.GlassVfxPreviewStage
import kotlin.math.roundToInt

/**
 * Battlefield architectural preview — White Foundation / Living Color aesthetic.
 * Reuses the EXACT same side-scrolling environment backdrop and white-to-environment
 * atmosphere for seamless transition continuity.
 */
@Composable
fun CombatPreviewScreen(
  state: MobiusUiState,
  preview: CombatPreviewConfig,
  onToggleMode: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onClose() }

  val environment = state.environmentById(preview.environmentId) ?: state.selectedTeamEnvironment
  val atmosphere = remember(environment.id, environment.accentColorHex, environment.groundTintHex) {
    resolveEnvironmentAtmosphere(environment)
  }
  val teamHeroes = state.deployedCharacterIds.take(3).mapNotNull { state.characterById(it) }
  val assistFriend = state.selectedFriendAssist
  val assistHero = assistFriend?.let { state.characterById(it.favoriteCharacterId) }
  var showGlassVfxLab by remember { mutableStateOf(false) }

  if (showGlassVfxLab) {
    val leadHero = state.characterById(SonicAnimationCatalog.CHARACTER_ID) ?: teamHeroes.firstOrNull()
    if (leadHero != null) {
      GlassVfxPreviewStage(
        hero = leadHero,
        environment = environment,
        atmosphere = atmosphere,
        onClose = { showGlassVfxLab = false },
        modifier = modifier,
      )
      return
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // EXACT same living environment atmosphere preserved seamlessly!
    ParallaxStageBackdrop(
      environment = environment,
      scrollDurationMillis = if (preview.isBossMode) 32000 else 26000,
      groundHeightFraction = 0.24f,
      showFloatingRings = !preview.isBossMode,
      useWhiteAtmosphere = true,
      atmosphere = atmosphere,
      modifier = Modifier.fillMaxSize(),
    )

    // Battlefield coordinate & targetability blueprint overlay
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(top = 84.dp, bottom = 128.dp),
    ) {
      val wPx = constraints.maxWidth.toFloat()
      val hPx = constraints.maxHeight.toFloat()

      Canvas(modifier = Modifier.fillMaxSize()) {
        drawLine(
          color = MobiusLightPalette.PureWhite.copy(alpha = 0.7f),
          start = Offset(size.width * 0.48f, size.height * 0.16f),
          end = Offset(size.width * 0.48f, size.height * 0.90f),
          strokeWidth = 2.5f,
        )
      }

      // Left Side: Player's 3 core deployed heroes (+ optional separate 4th Friend Assist)
      teamHeroes.forEachIndexed { idx, hero ->
        val xFrac = when (idx) {
          0 -> 0.28f
          1 -> 0.16f
          else -> 0.10f
        }
        val yFrac = when (idx) {
          0 -> 0.62f
          1 -> 0.46f
          else -> 0.72f
        }
        Box(
          modifier = Modifier.offset {
            IntOffset((xFrac * wPx).roundToInt() - 42, (yFrac * hPx).roundToInt() - 42)
          },
        ) {
          HeroAnimatedSprite(
            character = hero,
            clipId = SonicPresentationRouter.combatPreviewClip(isBossMode = preview.isBossMode),
            spriteSize = 72.dp,
            environment = environment,
            isRunning = false,
            showCodeLabel = true,
            useLightFoundation = true,
            vfxOverride = if (preview.isBossMode && idx == 0) GlassVfxMotif.HEX_GUARD_PANE else null,
          )
        }
      }

      if (assistHero != null && assistFriend != null) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.offset {
            IntOffset((0.30f * wPx).roundToInt() - 32, (0.30f * hPx).roundToInt() - 36)
          },
        ) {
          PlaceholderTag(
            text = "ASSIST",
            accent = MobiusLightPalette.EmeraldGreen,
            useLightFoundation = true,
          )
          HeroAnimatedSprite(
            character = assistHero,
            clipId = SonicPresentationRouter.friendAssistClip(isSelected = true),
            spriteSize = 54.dp,
            environment = environment,
            isRunning = false,
            useLightFoundation = true,
            vfxOverride = GlassVfxMotif.SUPPORT_HALO,
          )
        }
      }

      // Right Side: Scalable Enemy Formation (8+ slots or Multi-Part Boss targetables)
      preview.enemySlots.forEach { slot ->
        val slotColor = when (slot.positionKind) {
          EnemyPositionKind.BOSS_CORE -> MobiusLightPalette.EnergeticRed
          EnemyPositionKind.BOSS_PART -> MobiusLightPalette.WarmGold
          EnemyPositionKind.LARGE -> MobiusLightPalette.SunsetOrange
          EnemyPositionKind.FLYING -> MobiusLightPalette.ElectricBlue
          EnemyPositionKind.GROUND -> MobiusLightPalette.InkSecondary
        }
        val boxW = (54 * slot.visualScale).dp
        val boxH = (44 * slot.visualScale).dp
        Box(
          modifier = Modifier
            .offset {
              IntOffset(
                (slot.normalizedX * wPx).roundToInt() - (boxW.toPx() / 2f).roundToInt(),
                (slot.normalizedY * hPx).roundToInt() - (boxH.toPx() / 2f).roundToInt(),
              )
            }
            .size(width = boxW, height = boxH)
            .shadow(3.dp, RoundedCornerShape(10.dp), ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.2f))
            .clip(RoundedCornerShape(10.dp))
            .background(MobiusLightPalette.PureWhite.copy(alpha = 0.90f))
            .border(1.5.dp, slotColor, RoundedCornerShape(10.dp))
            .padding(4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = slot.label,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
              color = slotColor,
              maxLines = 1,
            )
            if (slot.isBossPart) {
              Text(
                text = "TARGETABLE",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                color = MobiusLightPalette.InkPrimary,
                maxLines = 1,
              )
            }
          }
        }
      }
    }

    // Top Floating White Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier
          .shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.16f))
          .clip(RoundedCornerShape(14.dp))
          .background(MobiusLightPalette.PureWhite.copy(alpha = 0.94f))
          .border(1.dp, atmosphere.chipBorderTint, RoundedCornerShape(14.dp))
          .testTag("combat_preview_back_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close preview", tint = atmosphere.primaryAccent)
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(12.dp))
          .background(MobiusLightPalette.PureWhite.copy(alpha = 0.88f))
          .padding(horizontal = 10.dp, vertical = 5.dp),
      ) {
        Text(
          text = "${preview.stageCode} · ${if (preview.isBossMode) "BOSS SCAFFOLD" else "8-ENEMY SCAFFOLD"}",
          style = MaterialTheme.typography.labelLarge,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "Seamless side-view backdrop preserved (layout preview)",
          style = MaterialTheme.typography.bodySmall,
          color = atmosphere.primaryAccent,
          maxLines = 1,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      PlaceholderTag(
        text = "${preview.enemySlots.size} SLOTS",
        accent = if (preview.isBossMode) MobiusLightPalette.EnergeticRed else MobiusLightPalette.WarmGold,
        useLightFoundation = true,
      )
    }

    // Bottom DS Lite Pearlescent Control Strip
    Surface(
      color = Color.Transparent,
      shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
      shadowElevation = 8.dp,
      border = BorderStroke(1.2.dp, atmosphere.chipBorderTint),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(atmosphere.deckSurfaceBrush)
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Text(
          text = if (preview.isBossMode) {
            "Multi-part boss camera ready: core node, individually targetable parts, and escort reinforcements."
          } else {
            "Standard encounter ready: 3 player slots vs 8 simultaneous ground, flying, and large enemy slots."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showGlassVfxLab = true },
          border = BorderStroke(1.4.dp, MobiusLightPalette.ElectricBlue),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MobiusLightPalette.PureWhite.copy(alpha = 0.92f),
            contentColor = MobiusLightPalette.ElectricBlue,
          ),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("combat_preview_vfx_lab_button"),
        ) {
          Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            text = "PREVIEW GLASS VFX IN ACTION (13 MOTIFS)",
            style = MaterialTheme.typography.labelLarge,
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
          onClick = onToggleMode,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (preview.isBossMode) MobiusLightPalette.ElectricBlue else MobiusLightPalette.EnergeticRed,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("combat_preview_toggle_button"),
        ) {
          Icon(Icons.Outlined.SwapHoriz, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (preview.isBossMode) "SWITCH TO 8-ENEMY FORMATION" else "SWITCH TO MULTI-PART BOSS",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}
