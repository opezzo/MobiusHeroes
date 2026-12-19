package com.example.ui.vfx

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.domain.animation.CharacterSpriteRegistry
import com.example.domain.animation.GlassVfxMotif
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.SonicPresentationRouter
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.HeroCharacter
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.ParallaxStageBackdrop
import com.example.ui.components.PlaceholderTag
import com.example.ui.theme.EnvironmentAtmosphere
import com.example.ui.theme.MobiusLightPalette
import kotlinx.coroutines.delay

/**
 * Interactive preview preset binding each Stage 4 [GlassVfxMotif] to its catalog clip metadata.
 */
data class GlassVfxPreviewPreset(
  val motif: GlassVfxMotif,
  val shortLabel: String,
  val clipId: String,
  val description: String,
  val durationMs: Int,
)

val SonicGlassVfxPresets: List<GlassVfxPreviewPreset> = listOf(
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.SLASH_CRESCENT,
    shortLabel = "Slash",
    clipId = SonicAnimationCatalog.CLIP_ATK_H01_M1,
    description = "Twin curved sapphire slash crescents + crisp tip glint",
    durationMs = 700,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.CHEVRON_SURGE,
    shortLabel = "Chevron",
    clipId = SonicAnimationCatalog.CLIP_ATK_H01_M2,
    description = "Forward-rushing beveled chevron tunnel + cyan streaks",
    durationMs = 760,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.ORBIT_SHATTER_VOLLEY,
    shortLabel = "Overdrive",
    clipId = SonicAnimationCatalog.CLIP_ATK_H01_ULT,
    description = "Orbiting sapphire crystal shell shattering with gold sparks",
    durationMs = 960,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.S_RANK_PRISM_GLINT,
    shortLabel = "S-Rank",
    clipId = SonicAnimationCatalog.CLIP_S_RANK_VICTORY,
    description = "Sweeping prism glint flare + translucent shard confetti",
    durationMs = 1100,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.HEX_GUARD_PANE,
    shortLabel = "Hex Guard",
    clipId = SonicAnimationCatalog.CLIP_GUARD,
    description = "Beveled hexagonal glass shield + hairline impact fracture",
    durationMs = 900,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.REFRACTION_GHOST,
    shortLabel = "Dodge Ghost",
    clipId = SonicAnimationCatalog.CLIP_DODGE,
    description = "Double-pane refraction afterimage trail behind evade",
    durationMs = 720,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.IMPACT_SHARD_LIGHT,
    shortLabel = "Light Hit",
    clipId = SonicAnimationCatalog.CLIP_HIT_LIGHT,
    description = "1-frame flash cut + crisp 4-spoke glass crack burst",
    durationMs = 600,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.IMPACT_SHARD_HEAVY,
    shortLabel = "Heavy Hit",
    clipId = SonicAnimationCatalog.CLIP_HIT_HEAVY,
    description = "2-frame hit-stop + 6-spoke fracture web & flying shards",
    durationMs = 720,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.IMPACT_SHARD_POWERFUL,
    shortLabel = "Power Hit",
    clipId = SonicAnimationCatalog.CLIP_HIT_POWERFUL,
    description = "4-frame hit-stop + 8-spoke shatter burst & gold sparks",
    durationMs = 860,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.STATUS_BURNED,
    shortLabel = "Burned",
    clipId = SonicAnimationCatalog.CLIP_BURNED,
    description = "Rising amber-gold beveled ember facets",
    durationMs = 1000,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.STATUS_POISONED,
    shortLabel = "Poisoned",
    clipId = SonicAnimationCatalog.CLIP_POISONED,
    description = "Floating violet-emerald toxic glass droplets",
    durationMs = 1050,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.STATUS_FROZEN,
    shortLabel = "Frozen",
    clipId = SonicAnimationCatalog.CLIP_FROZEN,
    description = "Faceted crystalline ice-glass prison shell",
    durationMs = 1150,
  ),
  GlassVfxPreviewPreset(
    motif = GlassVfxMotif.SUPPORT_HALO,
    shortLabel = "Support",
    clipId = SonicAnimationCatalog.CLIP_HEAL_ALLY,
    description = "Pulsing base prism ring + rising refraction pillars",
    durationMs = 980,
  ),
)

/**
 * Full-screen interactive Stage 4 & Stage 5 live Glass VFX sandbox.
 * Lets the developer preview every beveled-glass motif, hit-stop burst, contact shadow
 * elevation curve, biome dust, and dark-stage cool-violet rim lighting directly on device.
 */
@Composable
fun GlassVfxPreviewStage(
  hero: HeroCharacter,
  environment: EnvironmentBackdrop,
  atmosphere: EnvironmentAtmosphere,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onClose() }

  var selectedPreset by remember { mutableStateOf(SonicGlassVfxPresets.first()) }
  var darkCrystalMode by remember { mutableStateOf(true) }
  var aerialApexMode by remember { mutableStateOf(false) }
  var autoLoop by remember { mutableStateOf(true) }
  var fullscreenEffect by remember { mutableStateOf(FullscreenAttackEffectKind.ORBITAL_STARBURST_CAGE) }
  var rimPresetIndex by remember { mutableIntStateOf(0) }
  var burstNonce by remember { mutableIntStateOf(0) }

  val pngBank = rememberGlassPngAssetBank()
  val manifest = remember(hero.id) { CharacterSpriteRegistry.manifestFor(hero.id) }
  val clipSpec = remember(manifest, selectedPreset.clipId) { manifest?.resolveClip(selectedPreset.clipId) }
  val baseGlassPalette = remember(hero.id, manifest) { resolveGlassPalette(hero, manifest) }
  val rimPresets = remember(baseGlassPalette) {
    listOf(
      "Sonic Rim" to baseGlassPalette,
      "Gold Crit" to baseGlassPalette.copy(corePane = Color(0xFFE89B00), rimSpecular = Color(0xFFFFCA2C)),
      "Crimson" to baseGlassPalette.copy(corePane = Color(0xFFD61E34), rimSpecular = Color(0xFFFF6B7A)),
      "Emerald" to baseGlassPalette.copy(corePane = Color(0xFF00A86B), rimSpecular = Color(0xFF62F2A8)),
      "Violet" to baseGlassPalette.copy(corePane = Color(0xFF6A3BFF), rimSpecular = Color(0xFFC5A3FF)),
    )
  }
  val (activeRimLabel, glassPalette) = rimPresets[rimPresetIndex % rimPresets.size]
  val maxShards = clipSpec?.maxGlassShards?.takeIf { it > 0 } ?: 12
  val hitStopFrames = clipSpec?.hitStopFrames ?: 0

  val previewEnvironment = remember(environment, darkCrystalMode) {
    if (darkCrystalMode) {
      environment.copy(
        id = "env_crystal_night_preview",
        name = "Dark Crystal Stage",
        atmosphereLabel = "Dark Crystal Cavern",
      )
    } else {
      environment
    }
  }

  val progressAnim = remember { Animatable(0f) }

  LaunchedEffect(selectedPreset, autoLoop, burstNonce) {
    val hitStopMs = (hitStopFrames * 16L).coerceIn(0L, 120L)
    if (autoLoop) {
      while (true) {
        progressAnim.snapTo(0f)
        if (hitStopMs > 0L) {
          progressAnim.animateTo(0.14f, animationSpec = tween(durationMillis = 80, easing = LinearEasing))
          delay(hitStopMs)
        }
        progressAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = selectedPreset.durationMs, easing = LinearEasing),
        )
        delay(160L)
      }
    } else {
      progressAnim.snapTo(0f)
      if (hitStopMs > 0L) {
        progressAnim.animateTo(0.14f, animationSpec = tween(durationMillis = 80, easing = LinearEasing))
        delay(hitStopMs)
      }
      progressAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = selectedPreset.durationMs, easing = LinearEasing),
      )
    }
  }

  val elevationNormalized = if (aerialApexMode) 0.92f else 0f
  val spriteLiftDp = if (aerialApexMode) (-40).dp else 0.dp
  val darkStageText = if (darkCrystalMode) MobiusLightPalette.PureWhite else MobiusLightPalette.InkPrimary

  Box(modifier = modifier.fillMaxSize().testTag("glass_vfx_preview_stage")) {
    // 1. Live Stage Backdrop: Dark Crystal Cavern (high glass contrast) OR Sunlit Mobius Parallax
    if (darkCrystalMode) {
      DarkCrystalStageBackdrop(modifier = Modifier.fillMaxSize())
    } else {
      ParallaxStageBackdrop(
        environment = environment,
        scrollDurationMillis = 28000,
        groundHeightFraction = 0.24f,
        showFloatingRings = false,
        useWhiteAtmosphere = true,
        atmosphere = atmosphere,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // 1B. Full-Screen Cinematic Attack Layer compositing seamlessly with Glass VFX
    FullscreenAttackOverlay(
      effectKind = fullscreenEffect,
      palette = glassPalette,
      progress = progressAnim.value,
      focalYFraction = if (aerialApexMode) 0.34f else 0.40f,
      modifier = Modifier.fillMaxSize(),
    )

    // 2. Top Floating Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier
          .shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.2f))
          .clip(RoundedCornerShape(14.dp))
          .background(MobiusLightPalette.PureWhite.copy(alpha = 0.94f))
          .border(1.dp, atmosphere.chipBorderTint, RoundedCornerShape(14.dp))
          .testTag("vfx_preview_back_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Close Glass VFX Preview",
          tint = atmosphere.primaryAccent,
        )
      }
      Spacer(Modifier.width(10.dp))
      Column(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(12.dp))
          .background(
            if (darkCrystalMode) Color(0xFF0E1A3D).copy(alpha = 0.86f)
            else MobiusLightPalette.PureWhite.copy(alpha = 0.90f),
          )
          .border(
            1.dp,
            if (darkCrystalMode) Color(0xFF8FE8FF).copy(alpha = 0.32f) else atmosphere.chipBorderTint,
            RoundedCornerShape(12.dp),
          )
          .padding(horizontal = 12.dp, vertical = 6.dp),
      ) {
        Text(
          text = "GLASS VFX LAB · ${selectedPreset.shortLabel.uppercase()}",
          style = MaterialTheme.typography.labelLarge,
          color = darkStageText,
          maxLines = 1,
        )
        Text(
          text = selectedPreset.description,
          style = MaterialTheme.typography.bodySmall,
          color = if (darkCrystalMode) Color(0xFF8FE8FF) else atmosphere.primaryAccent,
          maxLines = 1,
        )
      }
      Spacer(Modifier.width(8.dp))
      PlaceholderTag(
        text = if (pngBank.isEmpty) "PNG 0/55" else "PNG ${pngBank.count} LIVE",
        accent = if (pngBank.isEmpty) MobiusLightPalette.ElectricBlue else MobiusLightPalette.EmeraldGreen,
        useLightFoundation = true,
      )
    }

    // 3. Large Center Hero VFX Showcase Stage
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .fillMaxSize()
        .padding(top = 80.dp, bottom = 264.dp),
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(216.dp),
        ) {
          EnvironmentFxSpriteUnderlay(
            environment = previewEnvironment,
            elevationNormalized = elevationNormalized,
            dustPhase = progressAnim.value,
            showDust = !aerialApexMode,
            modifier = Modifier.fillMaxSize(),
          ) {
            GlassVfxStageContainer(
              motif = selectedPreset.motif,
              palette = glassPalette,
              progress = progressAnim.value,
              maxShards = maxShards,
              pngAssetBank = pngBank,
              modifier = Modifier
                .fillMaxSize()
                .offset(y = spriteLiftDp),
            ) {
              HeroAnimatedSprite(
                character = hero,
                clipId = SonicPresentationRouter.vfxLabClip(selectedPreset.clipId),
                spriteSize = 112.dp,
                environment = null,
                isRunning = selectedPreset.motif == GlassVfxMotif.CHEVRON_SURGE,
                showCodeLabel = false,
                useLightFoundation = !darkCrystalMode,
                vfxOverride = GlassVfxMotif.NONE,
              )
            }
          }
        }

        Spacer(Modifier.height(6.dp))

        // Live telemetry strip confirming Stage 4 & Stage 5 parameters
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
              if (darkCrystalMode) Color(0xFF0E1A3D).copy(alpha = 0.85f)
              else MobiusLightPalette.PureWhite.copy(alpha = 0.90f),
            )
            .border(
              1.dp,
              if (darkCrystalMode) Color(0xFF8FE8FF).copy(alpha = 0.35f) else atmosphere.chipBorderTint,
              RoundedCornerShape(999.dp),
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
          Text(
            text = "HIT-STOP ${hitStopFrames}f",
            style = MaterialTheme.typography.labelSmall,
            color = if (darkCrystalMode) Color(0xFFFFCA2C) else MobiusLightPalette.WarmGold,
          )
          Text("·", style = MaterialTheme.typography.labelSmall, color = darkStageText.copy(alpha = 0.4f))
          Text(
            text = if (darkCrystalMode) "DARK RIM #8B6BFF ON" else "DAYLIGHT RIM OFF",
            style = MaterialTheme.typography.labelSmall,
            color = if (darkCrystalMode) Color(0xFFB7A3FF) else MobiusLightPalette.InkSecondary,
          )
          Text("·", style = MaterialTheme.typography.labelSmall, color = darkStageText.copy(alpha = 0.4f))
          Text(
            text = if (aerialApexMode) "SHADOW 55%" else "SHADOW 100%",
            style = MaterialTheme.typography.labelSmall,
            color = if (darkCrystalMode) Color(0xFF8FE8FF) else atmosphere.primaryAccent,
          )
        }
      }
    }

    // 4. Bottom DS-Lite Pearlescent Interactive Control Deck
    Surface(
      color = Color.Transparent,
      shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
      shadowElevation = 8.dp,
      border = BorderStroke(1.2.dp, atmosphere.chipBorderTint),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .widthIn(max = 620.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(atmosphere.deckSurfaceBrush)
          .navigationBarsPadding()
          .padding(top = 12.dp, bottom = 12.dp),
      ) {
        // Horizontal Motif Picker Chips (all 13 Stage 4 Glass VFX motifs)
        LazyRow(
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          items(SonicGlassVfxPresets, key = { it.motif.name }) { preset ->
            val isSelected = preset.motif == selectedPreset.motif
            val chipBg = if (isSelected) MobiusLightPalette.ElectricBlue else MobiusLightPalette.PureWhite
            val chipInk = if (isSelected) MobiusLightPalette.PureWhite else MobiusLightPalette.InkPrimary
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(chipBg)
                .border(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) Color(0xFF8FE8FF) else atmosphere.chipBorderTint,
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable(role = Role.Button) {
                  selectedPreset = preset
                  burstNonce++
                }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("vfx_motif_${preset.motif.name.lowercase()}"),
            ) {
              Text(
                text = preset.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                color = chipInk,
                maxLines = 1,
              )
            }
          }
        }

        Spacer(Modifier.height(8.dp))

        // Full-Screen Cinematic Attack Overlay Picker Chips (layered with Glass VFX)
        LazyRow(
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          items(FullscreenAttackEffectKind.entries, key = { it.name }) { kind ->
            val isSelected = kind == fullscreenEffect
            val chipBg = if (isSelected) MobiusLightPalette.WarmGold else MobiusLightPalette.PureWhite
            val chipInk = if (isSelected) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkSecondary
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(chipBg)
                .border(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) MobiusLightPalette.WarmGold else atmosphere.chipBorderTint,
                  shape = RoundedCornerShape(12.dp),
                )
                .clickable(role = Role.Button) {
                  fullscreenEffect = kind
                  burstNonce++
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("vfx_fullscreen_${kind.name.lowercase()}"),
            ) {
              Text(
                text = kind.label,
                style = MaterialTheme.typography.labelMedium,
                color = chipInk,
                maxLines = 1,
              )
            }
          }
        }

        Spacer(Modifier.height(8.dp))

        // Stage Lighting, Elevation, Full-Screen Cycle & Rim Tint Controls
        LazyRow(
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          item {
            VfxToggleChip(
              label = if (darkCrystalMode) "Dark Stage" else "Sunlit Stage",
              icon = if (darkCrystalMode) Icons.Outlined.DarkMode else Icons.Outlined.WbSunny,
              active = darkCrystalMode,
              accent = MobiusLightPalette.RichPurple,
              onClick = { darkCrystalMode = !darkCrystalMode },
              modifier = Modifier.testTag("vfx_preview_lighting_toggle"),
            )
          }
          item {
            VfxToggleChip(
              label = if (aerialApexMode) "Mid-Air" else "Grounded",
              icon = Icons.Outlined.FlightTakeoff,
              active = aerialApexMode,
              accent = MobiusLightPalette.ElectricBlue,
              onClick = { aerialApexMode = !aerialApexMode },
              modifier = Modifier.testTag("vfx_preview_aerial_toggle"),
            )
          }
          item {
            VfxToggleChip(
              label = fullscreenEffect.label,
              icon = Icons.Outlined.AutoAwesome,
              active = fullscreenEffect != FullscreenAttackEffectKind.NONE,
              accent = MobiusLightPalette.WarmGold,
              onClick = {
                fullscreenEffect = fullscreenEffect.next()
                burstNonce++
              },
              modifier = Modifier.testTag("vfx_preview_fullscreen_toggle"),
            )
          }
          item {
            VfxToggleChip(
              label = activeRimLabel,
              icon = Icons.Outlined.AutoAwesome,
              active = rimPresetIndex != 0,
              accent = glassPalette.corePane,
              onClick = { rimPresetIndex = (rimPresetIndex + 1) % rimPresets.size },
              modifier = Modifier.testTag("vfx_preview_rim_tint_toggle"),
            )
          }
        }

        Spacer(Modifier.height(8.dp))

        // Primary Burst Replay CTA
        Button(
          onClick = { burstNonce++ },
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.ElectricBlue,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(48.dp)
            .testTag("vfx_preview_trigger_button"),
        ) {
          Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            text = "TRIGGER ${selectedPreset.shortLabel.uppercase()} GLASS BURST",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun VfxToggleChip(
  label: String,
  icon: ImageVector,
  active: Boolean,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (active) accent.copy(alpha = 0.14f) else MobiusLightPalette.PureWhite)
      .border(
        width = if (active) 1.4.dp else 1.dp,
        color = if (active) accent else MobiusLightPalette.SoftDivider,
        shape = RoundedCornerShape(12.dp),
      )
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 8.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (active) accent else MobiusLightPalette.InkSecondary,
      modifier = Modifier.size(16.dp),
    )
    Spacer(Modifier.width(5.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (active) accent else MobiusLightPalette.InkPrimary,
      maxLines = 1,
    )
  }
}

@Composable
private fun DarkCrystalStageBackdrop(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    drawRect(
      brush = Brush.verticalGradient(
        0.0f to Color(0xFF060B1E),
        0.55f to Color(0xFF0F1B44),
        1.0f to Color(0xFF1A1446),
      ),
    )
    // Subtle dark-stage crystalline floor horizon and diagonal refraction lines
    val horizonY = size.height * 0.57f
    drawLine(
      color = Color(0xFF8FE8FF).copy(alpha = 0.24f),
      start = Offset(0f, horizonY),
      end = Offset(size.width, horizonY),
      strokeWidth = 2f,
    )
    val step = (size.width / 8f).coerceAtLeast(36f)
    var x = 0f
    while (x <= size.width) {
      drawLine(
        color = Color(0xFF8B6BFF).copy(alpha = 0.14f),
        start = Offset(x, horizonY),
        end = Offset(size.width * 0.5f + (x - size.width * 0.5f) * 2.2f, size.height),
        strokeWidth = 1.5f,
      )
      x += step
    }
  }
}
