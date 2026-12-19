package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.HeroCharacter
import com.example.ui.components.ChibiRunnerCanvasSprite
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

/**
 * Dedicated Roster browsing screen in the Mobius Heroes White Foundation aesthetic.
 *
 * Displays strictly unlocked characters in a data-driven scrollable grid.
 * Tapping any character opens its existing CharacterProgressionScreen without
 * altering Combat Deployment, Running Showcase, or Profile Favorite selections.
 */
@Composable
fun RosterScreen(
  state: MobiusUiState,
  onSelectCharacter: (String) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onClose() }

  val unlocked = state.unlockedCharacters
  val lockedCount = state.characters.count { !it.isUnlocked }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MobiusLightPalette.PureWhite,
            MobiusLightPalette.SkyBlue.copy(alpha = 0.08f),
            MobiusLightPalette.EmeraldGreen.copy(alpha = 0.05f),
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
        modifier = Modifier.testTag("roster_back_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back to Team",
          tint = MobiusLightPalette.ElectricBlue,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.roster_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = stringResource(R.string.roster_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      PlaceholderTag(
        text = "${unlocked.size} UNLOCKED",
        accent = MobiusLightPalette.ElectricBlue,
        useLightFoundation = true,
      )
      Spacer(modifier = Modifier.width(8.dp))
    }

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 152.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxSize()
        .testTag("roster_grid"),
    ) {
      items(unlocked, key = { it.id }) { hero ->
        val isDeployed = hero.id in state.deployedCharacterIds
        val isFavorite = hero.id == state.profile.favoriteCharacterId
        RosterCharacterCard(
          character = hero,
          isDeployed = isDeployed,
          isFavorite = isFavorite,
          onClick = { onSelectCharacter(hero.id) },
          modifier = Modifier.testTag("roster_card_${hero.id}"),
        )
      }

      if (lockedCount > 0) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          Surface(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp)
              .testTag("roster_locked_notice"),
          ) {
            Text(
              text = "$lockedCount locked character${if (lockedCount == 1) "" else "s"} excluded until unlocked through gameplay.",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkMuted,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RosterCharacterCard(
  character: HeroCharacter,
  isDeployed: Boolean,
  isFavorite: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = readableAccentOnWhite(character.visualStyle.accentColorHex)

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = MobiusLightPalette.PureWhite,
    shadowElevation = 3.dp,
    border = BorderStroke(1.25.dp, accent.copy(alpha = 0.45f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            listOf(
              MobiusLightPalette.PureWhite,
              accent.copy(alpha = 0.08f),
            ),
          ),
        )
        .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PlaceholderTag(
          text = "LV.${character.level}",
          accent = accent,
          useLightFoundation = true,
        )
        when {
          isDeployed -> PlaceholderTag(
            text = "IN TEAM",
            accent = MobiusLightPalette.EmeraldGreen,
            useLightFoundation = true,
          )
          isFavorite -> PlaceholderTag(
            text = "FAV",
            accent = MobiusLightPalette.WarmGold,
            useLightFoundation = true,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      ChibiRunnerCanvasSprite(
        character = character,
        spriteSize = 72.dp,
        isRunning = false,
        showCodeLabel = false,
        useLightFoundation = true,
      )

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = character.displayName,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MobiusLightPalette.InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "${character.codeLabel} · ${character.archetype.label}",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}
