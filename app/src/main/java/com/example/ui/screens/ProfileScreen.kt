package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CustomizationSlot
import com.example.domain.model.ProfileCustomizationOption
import com.example.domain.animation.SonicPresentationRouter
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

private enum class ProfileSection(val label: String) {
  ACHIEVEMENTS("Achievements"),
  CHALLENGES("Challenges"),
  CUSTOMIZE("Customize"),
  STATS("Stats"),
}

/**
 * Player Profile screen — White Foundation / Living Color / DS Lite-inspired design.
 * Preserves independent Favorite Character selector, customizable Profile Card preview,
 * all 7 Achievement categories, active Challenges, and progression Stats.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
  state: MobiusUiState,
  onClose: () -> Unit,
  onReturnToTitle: () -> Unit,
  onSetFavoriteCharacter: (String) -> Unit,
  onEquipCustomization: (ProfileCustomizationOption) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onClose() }

  var section by remember { mutableStateOf(ProfileSection.ACHIEVEMENTS) }
  var showFavoritePicker by remember { mutableStateOf(false) }

  val profile = state.profile
  val favHero = state.characterById(profile.favoriteCharacterId) ?: state.unlockedCharacters.first()
  val bgOption = state.customizationOptions.firstOrNull { it.id == profile.equippedBackgroundId }
  val frameOption = state.customizationOptions.firstOrNull { it.id == profile.equippedFrameId }
  val titleOption = state.customizationOptions.firstOrNull { it.id == profile.equippedTitleId }
  val effectOption = state.customizationOptions.firstOrNull { it.id == profile.equippedEffectId }
  val plateOption = state.customizationOptions.firstOrNull { it.id == profile.equippedNameplateId }
  val poseOption = state.customizationOptions.firstOrNull { it.id == profile.equippedPoseId }

  val frameColor = readableAccentOnWhite(frameOption?.accentColorHex ?: 0xFF0077FF)
  val bgColor = Color(bgOption?.accentColorHex ?: 0xFF29E3FF)

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MobiusLightPalette.PureWhite,
            bgColor.copy(alpha = 0.12f),
            MobiusLightPalette.PearlSurface,
          ),
        ),
      )
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    // Top Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("profile_close_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close profile", tint = frameColor)
      }
      Text(
        text = stringResource(R.string.profile_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MobiusLightPalette.InkPrimary,
        modifier = Modifier.weight(1f),
      )
      OutlinedButton(
        onClick = onReturnToTitle,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
          containerColor = MobiusLightPalette.PureWhite,
          contentColor = MobiusLightPalette.InkSecondary,
        ),
        border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier.height(48.dp),
      ) {
        Text("TITLE", style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.InkSecondary)
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      // Customizable DS Lite Pearlescent Profile Card Preview
      item {
        Surface(
          shape = RoundedCornerShape(22.dp),
          shadowElevation = 6.dp,
          border = BorderStroke(2.dp, frameColor.copy(alpha = 0.78f)),
          color = MobiusLightPalette.PureWhite,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_card_preview"),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(
                  listOf(
                    bgColor.copy(alpha = 0.24f),
                    MobiusLightPalette.PureWhite,
                    frameColor.copy(alpha = 0.12f),
                  ),
                ),
              )
              .padding(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .clip(RoundedCornerShape(18.dp))
                  .background(MobiusLightPalette.PureWhite.copy(alpha = 0.92f))
                  .border(1.25.dp, frameColor.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                  .padding(8.dp),
              ) {
                HeroAnimatedSprite(
                  character = favHero,
                  clipId = SonicPresentationRouter.profilePoseClip(poseOption?.id),
                  spriteSize = 74.dp,
                  isRunning = poseOption?.id == "pose_sprint",
                  useLightFoundation = true,
                  equippedAura = state.effectiveAuraFor(favHero.id),
                )
                Text(
                  text = favHero.codeLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = frameColor,
                )
              }

              Spacer(modifier = Modifier.width(14.dp))

              Column(modifier = Modifier.weight(1f)) {
                PlaceholderTag(
                  text = titleOption?.label?.uppercase() ?: "EXPLORER",
                  accent = readableAccentOnWhite(plateOption?.accentColorHex ?: 0xFF0077FF),
                  useLightFoundation = true,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = profile.playerName,
                  style = MaterialTheme.typography.headlineMedium,
                  color = MobiusLightPalette.InkPrimary,
                )
                val favHeld = state.equippedHeldItemFor(favHero.id)
                val heldSummary = favHeld?.name ?: "No Held Item"
                Text(
                  text = "Account Level ${profile.accountLevel} · ${effectOption?.label ?: "No FX"} · $heldSummary",
                  style = MaterialTheme.typography.bodySmall,
                  color = MobiusLightPalette.InkSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                  progress = { profile.accountXpFraction },
                  color = MobiusLightPalette.EmeraldGreen,
                  trackColor = MobiusLightPalette.SoftFrost,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                  onClick = { showFavoritePicker = true },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = frameColor,
                    contentColor = MobiusLightPalette.PureWhite,
                  ),
                  shape = RoundedCornerShape(12.dp),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("profile_change_favorite_button"),
                ) {
                  Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("CHANGE FAVORITE", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.profile_favorite_independent),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.EmeraldGreen,
        )
      }

      // Section Switcher Chips
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ProfileSection.entries.forEach { tab ->
            val selected = section == tab
            FilterChip(
              selected = selected,
              onClick = { section = tab },
              label = { Text(tab.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MobiusLightPalette.ElectricBlue.copy(alpha = 0.16f),
                selectedLabelColor = MobiusLightPalette.ElectricBlue,
                containerColor = MobiusLightPalette.PureWhite,
                labelColor = MobiusLightPalette.InkSecondary,
              ),
              modifier = Modifier
                .height(48.dp)
                .testTag("profile_tab_${tab.name.lowercase()}"),
            )
          }
        }
      }

      when (section) {
        ProfileSection.ACHIEVEMENTS -> {
          items(state.achievements, key = { it.id }) { ach ->
            val badgeAccent = if (ach.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue
            Surface(
              color = MobiusLightPalette.PureWhite,
              shape = RoundedCornerShape(16.dp),
              shadowElevation = 2.dp,
              border = BorderStroke(
                1.dp,
                if (ach.isCompleted) MobiusLightPalette.EmeraldGreen.copy(alpha = 0.5f) else MobiusLightPalette.SoftDivider,
              ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .background(
                    Brush.horizontalGradient(
                      listOf(badgeAccent.copy(alpha = 0.06f), MobiusLightPalette.PureWhite),
                    ),
                  )
                  .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  PlaceholderTag(
                    text = ach.category.label.uppercase(),
                    accent = badgeAccent,
                    useLightFoundation = true,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(ach.title, style = MaterialTheme.typography.titleSmall, color = MobiusLightPalette.InkPrimary)
                  Text(ach.description, style = MaterialTheme.typography.bodySmall, color = MobiusLightPalette.InkSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "${ach.progressCurrent}/${ach.progressTarget}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (ach.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.WarmGold,
                  )
                  Text(ach.rewardLabel, style = MaterialTheme.typography.bodySmall, color = MobiusLightPalette.InkMuted)
                }
              }
            }
          }
        }

        ProfileSection.CHALLENGES -> {
          items(state.challenges, key = { it.id }) { chl ->
            Surface(
              color = MobiusLightPalette.PureWhite,
              shape = RoundedCornerShape(16.dp),
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, MobiusLightPalette.WarmGold.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .background(
                    Brush.horizontalGradient(
                      listOf(MobiusLightPalette.VividGold.copy(alpha = 0.10f), MobiusLightPalette.PureWhite),
                    ),
                  )
                  .padding(14.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(chl.title, style = MaterialTheme.typography.titleSmall, color = MobiusLightPalette.InkPrimary)
                  Text(
                    text = "${chl.progressCurrent}/${chl.progressTarget}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MobiusLightPalette.WarmGold,
                  )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(chl.objective, style = MaterialTheme.typography.bodySmall, color = MobiusLightPalette.InkSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                  progress = { (chl.progressCurrent / chl.progressTarget.toFloat()).coerceIn(0f, 1f) },
                  color = MobiusLightPalette.WarmGold,
                  trackColor = MobiusLightPalette.SoftFrost,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("Reward: ${chl.rewardLabel}", style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.EmeraldGreen)
              }
            }
          }
        }

        ProfileSection.CUSTOMIZE -> {
          items(CustomizationSlot.entries, key = { it.name }) { slot ->
            val options = state.customizationOptions.filter { it.slot == slot }
            Surface(
              color = MobiusLightPalette.PureWhite,
              shape = RoundedCornerShape(16.dp),
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text(
                  text = "${slot.label.uppercase()} (EARNED IN-GAME)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MobiusLightPalette.ElectricBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  options.forEach { opt ->
                    val equippedId = when (slot) {
                      CustomizationSlot.BACKGROUND -> profile.equippedBackgroundId
                      CustomizationSlot.POSE -> profile.equippedPoseId
                      CustomizationSlot.FRAME -> profile.equippedFrameId
                      CustomizationSlot.EFFECT -> profile.equippedEffectId
                      CustomizationSlot.TITLE -> profile.equippedTitleId
                      CustomizationSlot.NAMEPLATE -> profile.equippedNameplateId
                    }
                    val selected = opt.id == equippedId
                    val optAccent = readableAccentOnWhite(opt.accentColorHex)
                    Surface(
                      onClick = { onEquipCustomization(opt) },
                      shape = RoundedCornerShape(12.dp),
                      color = if (selected) optAccent.copy(alpha = 0.14f) else MobiusLightPalette.PearlSurface,
                      border = BorderStroke(1.25.dp, if (selected) optAccent else MobiusLightPalette.SoftDivider),
                      modifier = Modifier.height(48.dp),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        if (selected) {
                          Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = optAccent)
                          Spacer(Modifier.width(4.dp))
                        }
                        Text(opt.label, style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.InkPrimary)
                      }
                    }
                  }
                }
              }
            }
          }
        }

        ProfileSection.STATS -> {
          item {
            Surface(
              color = MobiusLightPalette.PureWhite,
              shape = RoundedCornerShape(16.dp),
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatRow("Unlocked Characters", "${state.unlockedCharacters.size} / ${state.characters.size}")
                StatRow("Zones Discovered", "${profile.zonesDiscovered}")
                StatRow("Hidden Secrets Found", "${profile.secretsFound}")
                StatRow("Encounters Cleared (Placeholder)", "${profile.battlesClearedPlaceholder}")
                StatRow("Combat Deployment Size", "3 Permanent Slots")
                StatRow("Showcase Roster Mode", state.showcaseMode.name)
                StatRow("Favorite Character", favHero.codeLabel)
                StatRow("Microtransactions", "None (0)")
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(20.dp)) }
    }
  }

  // Independent Favorite Character Picker Sheet
  if (showFavoritePicker) {
    ModalBottomSheet(
      onDismissRequest = { showFavoritePicker = false },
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
          text = "Select Profile Favorite",
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "This character represents your profile card and Friend Assist share slot. Independent from Showcase and Combat Deployment.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.height(320.dp),
        ) {
          items(state.unlockedCharacters, key = { it.id }) { hero ->
            val isFav = hero.id == profile.favoriteCharacterId
            CharacterPickerRow(
              character = hero,
              badgeText = if (isFav) "FAVORITE" else "SELECT",
              isSelected = isFav,
              useLightFoundation = true,
              onClick = {
                onSetFavoriteCharacter(hero.id)
                showFavoritePicker = false
              },
            )
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun StatRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MobiusLightPalette.InkSecondary)
    Text(
      value,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = MobiusLightPalette.ElectricBlue,
    )
  }
}
