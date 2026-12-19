package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.CharacterAttribute
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.HeroCharacter
import com.example.domain.model.MoveSlot
import com.example.domain.progression.CharacterProgressionEngine
import com.example.ui.components.ChibiRunnerCanvasSprite
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

/**
 * Character Progression & Move Customization screen in the approved
 * White Foundation / Living Color / DS Lite-inspired aesthetic.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterProgressionScreen(
  state: MobiusUiState,
  onSelectCharacter: (String) -> Unit,
  onLevelUpCharacter: (String) -> Unit,
  onUpgradeMove: (String, MoveSlot) -> Unit,
  onSelectPassive: (String, MoveSlot, String) -> Unit,
  onToggleBattleLock: (Boolean) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onClose() }

  val activeHero = state.selectedProgressionCharacterId?.let { state.characterById(it) }
    ?: state.unlockedCharacters.first()
  val config = state.progressionConfigFor(activeHero.id)
  val progState = state.progressionStateFor(activeHero.id)
  val heroAccent = readableAccentOnWhite(activeHero.visualStyle.accentColorHex)
  val materialsById = remember(state.upgradeMaterials) {
    state.upgradeMaterials.associateBy { it.id }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MobiusLightPalette.PureWhite,
            heroAccent.copy(alpha = 0.08f),
            MobiusLightPalette.PearlSurface,
          ),
        ),
      )
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    // Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("progression_back_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = heroAccent,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.progression_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = stringResource(R.string.progression_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      OutlinedButton(
        onClick = { onToggleBattleLock(!state.isInBattle) },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
          1.2.dp,
          if (state.isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
          containerColor = MobiusLightPalette.PureWhite,
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("progression_battle_lock_toggle"),
      ) {
        Icon(
          if (state.isInBattle) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
          contentDescription = "Toggle battle passive lock preview",
          tint = if (state.isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = if (state.isInBattle) "IN BATTLE" else "FREE EDIT",
          style = MaterialTheme.typography.labelSmall,
          color = if (state.isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
        )
      }
    }

    // Horizontal character selector strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      state.unlockedCharacters.forEach { hero ->
        val selected = hero.id == activeHero.id
        val chipAccent = readableAccentOnWhite(hero.visualStyle.accentColorHex)
        Surface(
          onClick = { onSelectCharacter(hero.id) },
          shape = RoundedCornerShape(14.dp),
          color = if (selected) chipAccent.copy(alpha = 0.14f) else MobiusLightPalette.PureWhite,
          shadowElevation = if (selected) 3.dp else 1.dp,
          border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) chipAccent else MobiusLightPalette.SoftDivider,
          ),
          modifier = Modifier
            .height(48.dp)
            .testTag("progression_hero_${hero.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ChibiRunnerCanvasSprite(
              character = hero,
              spriteSize = 28.dp,
              isRunning = false,
              useLightFoundation = true,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "${hero.codeLabel} · Lv.${hero.level}",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (selected) chipAccent else MobiusLightPalette.InkPrimary,
            )
          }
        }
      }
    }

    if (config != null && progState != null) {
      val attrs = remember(config, progState.level) {
        CharacterProgressionEngine.computeAttributes(config, progState.level)
      }
      val postBattleSecs = remember(config, attrs.fortitude) {
        CharacterProgressionEngine.computePostBattleReviveSeconds(config.revivalConfig, attrs.fortitude)
      }

      LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxSize()
          .testTag("progression_lazy_list"),
      ) {
        // 1. Character Level (1..100) + Individual Point Reserve card
        item {
          LevelAndPointsCard(
            hero = activeHero,
            config = config,
            progState = progState,
            accent = heroAccent,
            onLevelUp = { onLevelUpCharacter(activeHero.id) },
          )
        }

        // 2. Upgrade Material Inventory strip
        item {
          MaterialInventoryCard(
            state = state,
          )
        }

        // 3. Eight Attributes + Defining Attribute Relationships
        item {
          EightAttributesCard(
            attributes = attrs,
          )
        }

        // 4. Three Moves section header
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "THREE MOVES & FIVE PASSIVES EACH",
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkSecondary,
            )
            PlaceholderTag(
              text = "CONFIGURABLE",
              accent = MobiusLightPalette.WarmGold,
              useLightFoundation = true,
            )
          }
        }

        items(config.moves, key = { it.id }) { move ->
          val moveState = progState.moveStates[move.slot]!!
          CharacterMoveCard(
            move = move,
            moveState = moveState,
            attributes = attrs,
            materialInventory = state.materialInventory,
            availableGoldRings = state.wallet.goldRings,
            materialsById = materialsById,
            isInBattle = state.isInBattle,
            onUpgradeMove = { onUpgradeMove(activeHero.id, move.slot) },
            onSelectPassive = { passiveId -> onSelectPassive(activeHero.id, move.slot, passiveId) },
          )
        }

        // 5. Defeat & Revival Systems (strictly separated)
        item {
          RevivalSystemsCard(
            progState = progState,
            fortitude = attrs.fortitude,
            postBattleSeconds = postBattleSecs,
          )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
      }
    }
  }
}

@Composable
private fun LevelAndPointsCard(
  hero: HeroCharacter,
  config: CharacterProgressionConfig,
  progState: CharacterProgressionState,
  accent: Color,
  onLevelUp: () -> Unit,
) {
  val levelFraction = (progState.level - config.minLevel).toFloat() /
    (config.maxLevel - config.minLevel).coerceAtLeast(1)

  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 4.dp,
    border = BorderStroke(1.25.dp, accent.copy(alpha = 0.5f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("progression_level_card"),
  ) {
    Column(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(listOf(accent.copy(alpha = 0.08f), MobiusLightPalette.PureWhite)),
        )
        .padding(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        ChibiRunnerCanvasSprite(
          character = hero,
          spriteSize = 62.dp,
          isRunning = true,
          useLightFoundation = true,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = hero.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = "Level ${progState.level} / ${config.maxLevel} · ${hero.archetype.label}",
            style = MaterialTheme.typography.labelMedium,
            color = accent,
          )
          Spacer(modifier = Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { levelFraction.coerceIn(0f, 1f) },
            color = accent,
            trackColor = MobiusLightPalette.SoftFrost,
            modifier = Modifier
              .fillMaxWidth()
              .height(7.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Move upgrade levels stay independent of Lv.100",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkMuted,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = onLevelUp,
          enabled = progState.level < config.maxLevel,
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.EmeraldGreen,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("progression_level_up_button"),
        ) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("+1 LV", style = MaterialTheme.typography.labelSmall)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Individual Point Reserve (no shared team pool)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(MobiusLightPalette.RichPurple.copy(alpha = 0.08f))
          .border(1.dp, MobiusLightPalette.RichPurple.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "INDIVIDUAL POINT RESERVE",
            style = MaterialTheme.typography.labelSmall,
            color = MobiusLightPalette.RichPurple,
          )
          Text(
            text = "Carries over · Crits & conditions grant bonus points",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
        Text(
          text = "${progState.pointReserve.currentPoints}/${progState.pointReserve.maxCapacity}  (+${progState.pointReserve.recoveryPerRound}/rd)",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.RichPurple,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialInventoryCard(state: MobiusUiState) {
  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("progression_materials_card"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "UPGRADE MATERIALS (GAMEPLAY ONLY)",
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.InkSecondary,
        )
        PlaceholderTag(
          text = "NO MTX",
          accent = MobiusLightPalette.EmeraldGreen,
          useLightFoundation = true,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        state.upgradeMaterials.forEach { mat ->
          val qty = state.materialInventory[mat.id] ?: 0
          val matAccent = readableAccentOnWhite(mat.accentColorHex)
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(matAccent.copy(alpha = 0.10f))
              .border(1.dp, matAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("material_qty_${mat.id}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = mat.shortLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkPrimary,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "×$qty",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = matAccent,
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Sources: In-Game Shop · Mission Rewards · Idle Banners",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkMuted,
      )
    }
  }
}

@Composable
private fun EightAttributesCard(attributes: AttributeSnapshot) {
  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 3.dp,
    border = BorderStroke(1.dp, MobiusLightPalette.SkyBlue.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("progression_attributes_card"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "EIGHT CHARACTER ATTRIBUTES",
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.ElectricBlue,
        )
        Text(
          text = "Configurable Curves",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkMuted,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Three Defining Attributes & Relationships
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DefiningAttribute.entries.forEach { defAttr ->
          val color = readableAccentOnWhite(defAttr.colorHex)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(color.copy(alpha = 0.08f))
              .border(1.2.dp, color.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
              .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = defAttr.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color,
              )
              Text(
                text = "Influences: ${defAttr.influencesSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MobiusLightPalette.InkSecondary,
              )
            }
            Text(
              text = "${attributes[defAttr]}",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = color,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Five Derived Combat Attributes grid
      val derived = CharacterAttribute.entries.filter { !it.isDefining }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        derived.forEach { attr ->
          val accent = attr.influencedBy?.let { readableAccentOnWhite(it.colorHex) }
            ?: MobiusLightPalette.InkSecondary
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(MobiusLightPalette.PearlSurface)
              .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
              .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = attr.displayName,
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkSecondary,
              maxLines = 1,
            )
            Text(
              text = "${attributes[attr]}",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = attr.influencedBy?.displayName?.take(3)?.uppercase() ?: "",
              style = MaterialTheme.typography.labelSmall,
              color = accent,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RevivalSystemsCard(
  progState: CharacterProgressionState,
  fortitude: Int,
  postBattleSeconds: Int,
) {
  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("progression_revival_card"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "DEFEAT & REVIVAL SYSTEMS (SEPARATE)",
        style = MaterialTheme.typography.labelSmall,
        color = MobiusLightPalette.EmeraldGreen,
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(MobiusLightPalette.EmeraldGreen.copy(alpha = 0.08f))
          .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = MobiusLightPalette.EmeraldGreen, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "In-Battle Revival · Motivation Action",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = "Needs ${progState.inBattleRevival.motivationRequired} Motivation (Fortitude $fortitude) · Accumulates across allies & turns · Revives once per battle at 50% HP (${progState.inBattleRevival.maxHp / 2} HP approx).",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(MobiusLightPalette.SkyBlue.copy(alpha = 0.10f))
          .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MobiusLightPalette.ElectricBlue, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "Post-Battle Revival Timer",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = "Separate from Motivation · Base timer ${postBattleSeconds}s (Fortitude-scaled placeholder; unavailable until timer ends).",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
      }
    }
  }
}
