package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.HeroCharacter
import com.example.domain.model.ShowcaseMode
import com.example.domain.animation.SonicPresentationRouter
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.ParallaxStageBackdrop
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusDeepVoid
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.MobiusOutlineGlow
import com.example.ui.theme.MobiusSurfaceElevated
import com.example.ui.theme.MobiusTextMuted
import com.example.ui.theme.MobiusTextPrimary
import com.example.ui.theme.MobiusTextSecondary
import com.example.ui.theme.readableAccentOnWhite
import com.example.ui.theme.resolveEnvironmentAtmosphere

/**
 * Team Tab — White Foundation / Living Color / DS Lite-inspired Visual Experiment.
 *
 * Strictly preserves Milestone 1 layout, positions, navigation, showcase independence,
 * and 3-slot combat deployment behavior. Only visual presentation is refined.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamScreen(
  state: MobiusUiState,
  onSelectEnvironment: (String) -> Unit,
  onSetShowcaseMode: (ShowcaseMode) -> Unit,
  onToggleShowcaseCharacter: (String) -> Unit,
  onAssignCombatSlot: (slotIndex: Int, characterId: String) -> Unit,
  onOpenStagePreview: () -> Unit,
  onPlayStage: () -> Unit = {},
  onOpenProgression: () -> Unit = {},
  onOpenRoster: () -> Unit = {},
  topPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
  var showShowcaseSheet by remember { mutableStateOf(false) }
  var showEnvironmentSheet by remember { mutableStateOf(false) }

  val environment = state.selectedTeamEnvironment
  val atmosphere = remember(environment.id, environment.accentColorHex, environment.groundTintHex) {
    resolveEnvironmentAtmosphere(environment)
  }
  val showcaseRunners = state.activeShowcaseCharacters

  Box(modifier = modifier.fillMaxSize()) {
    // 1. Full-screen animated side-scrolling environmental showcase with living white gradients
    ParallaxStageBackdrop(
      environment = environment,
      scrollDurationMillis = 16000,
      groundHeightFraction = 0.27f,
      showFloatingRings = true,
      useWhiteAtmosphere = true,
      atmosphere = atmosphere,
      modifier = Modifier.fillMaxSize(),
    )

    // 2. Running character showcase positioned prominently along the runway (exact same position)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.BottomCenter)
        .padding(bottom = 176.dp, start = 12.dp, end = 12.dp)
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.Bottom,
    ) {
      showcaseRunners.forEachIndexed { idx, character ->
        HeroAnimatedSprite(
          character = character,
          clipId = SonicPresentationRouter.teamRunwayClip(isScrolling = true),
          spriteSize = if (showcaseRunners.size <= 3) 82.dp else 68.dp,
          environment = environment,
          isRunning = true,
          phaseOffset = idx * 0.9f,
          showCodeLabel = true,
          useLightFoundation = true,
          equippedAura = state.effectiveAuraFor(character.id),
        )
      }
    }

    // 3. Minimal floating top controls below persistent HUD (exact same structure & positions)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(topPadding)
        .padding(horizontal = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = MobiusLightPalette.PureWhite.copy(alpha = 0.93f),
          shape = RoundedCornerShape(12.dp),
          shadowElevation = 3.dp,
          border = BorderStroke(1.dp, atmosphere.chipBorderTint),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(listOf(atmosphere.primaryAccent, atmosphere.secondaryAccent)),
                ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = environment.code,
              style = MaterialTheme.typography.labelSmall,
              color = atmosphere.primaryAccent,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = environment.name.substringBefore("[").trim(),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MobiusLightPalette.InkPrimary,
              maxLines = 1,
            )
          }
        }

        PlaceholderTag(
          text = "SHOWCASE · ${showcaseRunners.size} RUNNING",
          accent = atmosphere.primaryAccent,
          useLightFoundation = true,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        QuickPearlChip(
          label = stringResource(R.string.team_environment_label),
          accent = atmosphere.primaryAccent,
          icon = {
            Icon(
              Icons.Outlined.Landscape,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = atmosphere.primaryAccent,
            )
          },
          onClick = { showEnvironmentSheet = true },
          modifier = Modifier.testTag("team_env_picker_button"),
        )
        QuickPearlChip(
          label = stringResource(R.string.team_showcase_label),
          accent = MobiusLightPalette.EmeraldGreen,
          icon = {
            Icon(
              Icons.Outlined.Tune,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MobiusLightPalette.EmeraldGreen,
            )
          },
          onClick = { showShowcaseSheet = true },
          modifier = Modifier.testTag("team_showcase_picker_button"),
        )
        QuickPearlChip(
          label = stringResource(R.string.team_play_stage),
          accent = MobiusLightPalette.ElectricBlue,
          icon = {
            Icon(
              Icons.Outlined.PlayCircleOutline,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MobiusLightPalette.ElectricBlue,
            )
          },
          onClick = onPlayStage,
          modifier = Modifier.testTag("team_play_stage_button"),
        )
        QuickPearlChip(
          label = stringResource(R.string.team_battle_preview),
          accent = MobiusLightPalette.WarmGold,
          icon = {
            Icon(
              Icons.Outlined.PlayCircleOutline,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MobiusLightPalette.WarmGold,
            )
          },
          onClick = onOpenStagePreview,
          modifier = Modifier.testTag("team_stage_preview_button"),
        )
        QuickPearlChip(
          label = stringResource(R.string.team_progression_label),
          accent = MobiusLightPalette.RichPurple,
          icon = {
            Icon(
              Icons.Outlined.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MobiusLightPalette.RichPurple,
            )
          },
          onClick = onOpenProgression,
          modifier = Modifier.testTag("team_progression_button"),
        )
      }
    }

    // 4. Floating 3-slot Combat Deployment dock (DS Lite pearlescent white card with living gradient)
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .widthIn(max = 620.dp)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 6.dp,
        border = BorderStroke(1.25.dp, atmosphere.chipBorderTint),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .background(atmosphere.deckSurfaceBrush)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.team_combat_deployment),
              style = MaterialTheme.typography.labelSmall,
              color = atmosphere.primaryAccent,
            )
            Text(
              text = "Tap slot to swap",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }

          Spacer(modifier = Modifier.height(7.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            state.deployedCharacterIds.take(3).forEachIndexed { slotIndex, charId ->
              val hero = state.characterById(charId)
              CombatDeploymentSlotCard(
                slotNumber = slotIndex + 1,
                character = hero,
                equippedAura = hero?.let { state.effectiveAuraFor(it.id) },
                onClick = { editingSlotIndex = slotIndex },
                modifier = Modifier
                  .weight(1f)
                  .testTag("combat_slot_$slotIndex"),
              )
            }
            RosterSquareButton(
              onClick = onOpenRoster,
              modifier = Modifier.testTag("team_roster_button"),
            )
          }
        }
      }
    }
  }

  // Modal Sheet: Assign 1 of the 3 Combat Deployment slots (matching White Foundation)
  editingSlotIndex?.let { slotIndex ->
    ModalBottomSheet(
      onDismissRequest = { editingSlotIndex = null },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MobiusLightPalette.PearlSurface,
      contentColor = MobiusLightPalette.InkPrimary,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      ) {
        Text(
          text = "Assign Combat Slot ${slotIndex + 1}",
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "Standard deployment stays exactly 3 characters. Changing this will NOT alter your running Showcase or Profile Favorite.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.height(340.dp),
        ) {
          items(state.unlockedCharacters, key = { it.id }) { hero ->
            val currentSlotIdx = state.deployedCharacterIds.indexOf(hero.id)
            val isThisSlot = currentSlotIdx == slotIndex
            CharacterPickerRow(
              character = hero,
              badgeText = when {
                isThisSlot -> "ACTIVE"
                currentSlotIdx >= 0 -> "SLOT ${currentSlotIdx + 1}"
                else -> "AVAILABLE"
              },
              isSelected = isThisSlot,
              useLightFoundation = true,
              onClick = {
                onAssignCombatSlot(slotIndex, hero.id)
                editingSlotIndex = null
              },
            )
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  // Modal Sheet: Configure Independent Running Showcase (matching White Foundation)
  if (showShowcaseSheet) {
    ModalBottomSheet(
      onDismissRequest = { showShowcaseSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MobiusLightPalette.PearlSurface,
      contentColor = MobiusLightPalette.InkPrimary,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      ) {
        Text(
          text = "Running Showcase Roster",
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "Display all unlocked units or curate a custom group. Independent from Combat Deployment & Profile Favorite.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = state.showcaseMode == ShowcaseMode.ALL_UNLOCKED,
            onClick = { onSetShowcaseMode(ShowcaseMode.ALL_UNLOCKED) },
            label = { Text("All Unlocked (${state.unlockedCharacters.size})") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MobiusLightPalette.EmeraldGreen.copy(alpha = 0.16f),
              selectedLabelColor = MobiusLightPalette.EmeraldGreen,
              labelColor = MobiusLightPalette.InkSecondary,
            ),
            modifier = Modifier.testTag("showcase_mode_all"),
          )
          FilterChip(
            selected = state.showcaseMode == ShowcaseMode.CUSTOM,
            onClick = { onSetShowcaseMode(ShowcaseMode.CUSTOM) },
            label = { Text("Custom Mix (${state.customShowcaseCharacterIds.size})") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = atmosphere.primaryAccent.copy(alpha = 0.16f),
              selectedLabelColor = atmosphere.primaryAccent,
              labelColor = MobiusLightPalette.InkSecondary,
            ),
            modifier = Modifier.testTag("showcase_mode_custom"),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.height(310.dp),
        ) {
          items(state.unlockedCharacters, key = { it.id }) { hero ->
            val selected = if (state.showcaseMode == ShowcaseMode.ALL_UNLOCKED) {
              true
            } else hero.id in state.customShowcaseCharacterIds
            CharacterPickerRow(
              character = hero,
              badgeText = if (selected) "SHOWN" else "HIDDEN",
              isSelected = selected,
              useLightFoundation = true,
              onClick = { onToggleShowcaseCharacter(hero.id) },
            )
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  // Modal Sheet: Environment Background Selector (living color swatches on White Foundation)
  if (showEnvironmentSheet) {
    ModalBottomSheet(
      onDismissRequest = { showEnvironmentSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MobiusLightPalette.PearlSurface,
      contentColor = MobiusLightPalette.InkPrimary,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      ) {
        Text(
          text = "Select Team Environment",
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "Zone completion unlocks additional parallax environments that dynamically tint the interface atmosphere.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        state.environments.forEach { env ->
          val isSelected = env.id == state.selectedTeamEnvironmentId
          val envAtmos = resolveEnvironmentAtmosphere(env)
          Surface(
            onClick = {
              if (env.isUnlocked) {
                onSelectEnvironment(env.id)
                showEnvironmentSheet = false
              }
            },
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) envAtmos.surfaceTint else MobiusLightPalette.PureWhite,
            shadowElevation = if (isSelected) 3.dp else 1.dp,
            border = BorderStroke(
              width = if (isSelected) 1.75.dp else 1.dp,
              color = if (isSelected) envAtmos.primaryAccent else MobiusLightPalette.SoftDivider,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp)
              .testTag("env_option_${env.id}"),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              // Subtle living gradient swatch showing white-to-environment transition
              Box(
                modifier = Modifier
                  .size(width = 30.dp, height = 38.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(
                    Brush.verticalGradient(
                      listOf(
                        MobiusLightPalette.PureWhite,
                        Color(env.accentColorHex).copy(alpha = 0.65f),
                        Color(env.groundTintHex),
                      ),
                    ),
                  )
                  .border(1.dp, envAtmos.chipBorderTint, RoundedCornerShape(8.dp)),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = env.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = if (env.isUnlocked) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkMuted,
                )
                Text(
                  text = "${env.code} · ${env.atmosphereLabel}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MobiusLightPalette.InkSecondary,
                )
              }
              if (isSelected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = envAtmos.primaryAccent)
              } else if (!env.isUnlocked) {
                PlaceholderTag(
                  text = "LOCKED",
                  accent = MobiusLightPalette.InkMuted,
                  useLightFoundation = true,
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }
}

@Composable
private fun QuickPearlChip(
  label: String,
  accent: Color,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = MobiusLightPalette.PureWhite.copy(alpha = 0.93f),
      contentColor = MobiusLightPalette.InkPrimary,
    ),
    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    modifier = modifier
      .height(48.dp)
      .shadow(
        elevation = 3.dp,
        shape = RoundedCornerShape(20.dp),
        ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.18f),
        spotColor = accent.copy(alpha = 0.22f),
      ),
  ) {
    icon()
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MobiusLightPalette.InkPrimary,
      maxLines = 1,
    )
  }
}

@Composable
private fun CombatDeploymentSlotCard(
  slotNumber: Int,
  character: HeroCharacter?,
  equippedAura: com.example.domain.model.EmeraldAuraSpec? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = character?.let { readableAccentOnWhite(it.visualStyle.accentColorHex) }
    ?: MobiusLightPalette.SoftDivider
  val shape = RoundedCornerShape(14.dp)

  Row(
    modifier = modifier
      .shadow(
        elevation = 2.dp,
        shape = shape,
        ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.16f),
        spotColor = accent.copy(alpha = 0.22f),
      )
      .clip(shape)
      .background(
        Brush.verticalGradient(
          listOf(MobiusLightPalette.PureWhite, accent.copy(alpha = 0.08f)),
        ),
      )
      .border(1.2.dp, accent.copy(alpha = 0.55f), shape)
      .clickable(onClick = onClick)
      .padding(horizontal = 4.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (character != null) {
      HeroAnimatedSprite(
        character = character,
        clipId = SonicPresentationRouter.teamSlotClip(isDeployed = true),
        spriteSize = 34.dp,
        isRunning = false,
        useLightFoundation = true,
        equippedAura = equippedAura,
      )
      Spacer(modifier = Modifier.width(3.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "S$slotNumber",
          style = MaterialTheme.typography.labelSmall,
          color = accent,
          maxLines = 1,
        )
        Text(
          text = character.codeLabel,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Lv.${character.level}",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
          maxLines = 1,
        )
      }
    } else {
      TextButton(onClick = onClick) {
        Text("Empty S$slotNumber", style = MaterialTheme.typography.labelSmall)
      }
    }
  }
}

@Composable
private fun RosterSquareButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(14.dp)
  val rosterCd = stringResource(R.string.team_roster_cd)

  Surface(
    onClick = onClick,
    shape = shape,
    color = Color.Transparent,
    shadowElevation = 3.dp,
    border = BorderStroke(1.5.dp, MobiusLightPalette.ElectricBlue.copy(alpha = 0.72f)),
    modifier = modifier
      .size(56.dp)
      .semantics { contentDescription = rosterCd },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(
              MobiusLightPalette.PureWhite,
              MobiusLightPalette.SkyBlue.copy(alpha = 0.16f),
            ),
          ),
        )
        .padding(4.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.GridView,
        contentDescription = null,
        tint = MobiusLightPalette.ElectricBlue,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.height(1.dp))
      Text(
        text = stringResource(R.string.team_roster_label),
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
        ),
        color = MobiusLightPalette.ElectricBlue,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun CharacterPickerRow(
  character: HeroCharacter,
  badgeText: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  useLightFoundation: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val accent = if (useLightFoundation) {
    readableAccentOnWhite(character.visualStyle.accentColorHex)
  } else {
    Color(character.visualStyle.accentColorHex)
  }
  val containerColor = if (useLightFoundation) {
    if (isSelected) accent.copy(alpha = 0.12f) else MobiusLightPalette.PureWhite
  } else {
    if (isSelected) MobiusSurfaceElevated else MobiusDeepVoid.copy(alpha = 0.65f)
  }
  val borderColor = if (isSelected) {
    accent
  } else if (useLightFoundation) {
    MobiusLightPalette.SoftDivider
  } else {
    MobiusOutlineGlow.copy(alpha = 0.45f)
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    shadowElevation = if (useLightFoundation && isSelected) 2.dp else 0.dp,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = borderColor,
    ),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      HeroAnimatedSprite(
        character = character,
        clipId = SonicPresentationRouter.teamSlotClip(isDeployed = isSelected),
        spriteSize = 48.dp,
        isRunning = isSelected,
        useLightFoundation = useLightFoundation,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = character.displayName,
          style = MaterialTheme.typography.titleSmall,
          color = if (useLightFoundation) MobiusLightPalette.InkPrimary else MobiusTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${character.codeLabel} · Lv.${character.level} · ${character.archetype.label}",
          style = MaterialTheme.typography.bodySmall,
          color = if (useLightFoundation) MobiusLightPalette.InkSecondary else MobiusTextSecondary,
          maxLines = 1,
        )
      }
      PlaceholderTag(
        text = badgeText,
        accent = if (isSelected) accent else if (useLightFoundation) MobiusLightPalette.InkMuted else MobiusTextMuted,
        useLightFoundation = useLightFoundation,
      )
    }
  }
}
