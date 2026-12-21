package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterAttribute
import com.example.domain.model.CharacterProgressionConfig
import com.example.domain.model.CharacterProgressionState
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.HeroCharacter
import com.example.domain.model.MoveSlot
import com.example.domain.model.UpgradeMaterial
import com.example.domain.animation.SonicPresentationRouter
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.PhysicalChaosEmeraldIcon
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.CharacterVisualTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.drawCharacterMotif
import com.example.ui.theme.readableAccentOnWhite

/**
 * Slide 0: Character identity, level curve, individual point reserve,
 * and gameplay-only material inventory.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgressionOverviewSlide(
  hero: HeroCharacter,
  config: CharacterProgressionConfig,
  progState: CharacterProgressionState,
  state: MobiusUiState,
  theme: CharacterVisualTheme,
  onLevelUp: () -> Unit,
  onSelectEssenceColor: (ChaosEmeraldColor) -> Unit = {},
  onEquipHeldItem: (String) -> Unit = {},
  onUnequipHeldItem: () -> Unit = {},
  onLevelUpChaosJewelry: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val selectedEssenceColor = state.selectedEssenceColorFor(hero.id)
  val equippedItem = state.equippedHeldItemFor(hero.id)
  val activeAura = state.effectiveAuraFor(hero.id)
  val levelFraction = (progState.level - config.minLevel).toFloat() /
    (config.maxLevel - config.minLevel).coerceAtLeast(1)
  val pointsFraction = progState.pointReserve.currentPoints.toFloat() /
    progState.pointReserve.maxCapacity.coerceAtLeast(1)

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 12.dp)
      .testTag("progression_slide_overview"),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // Borderless Character Hero Banner + Level Controls
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(
          Brush.verticalGradient(
            listOf(
              theme.softWash,
              theme.secondaryWash.copy(alpha = 0.65f),
              MobiusLightPalette.PureWhite.copy(alpha = 0.90f),
            ),
          ),
        )
        .drawBehind { drawCharacterMotif(theme) }
        .padding(horizontal = 18.dp, vertical = 18.dp)
        .testTag("progression_level_card"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(88.dp)
            .background(
              Brush.radialGradient(
                listOf(theme.primaryAccent.copy(alpha = 0.22f), Color.Transparent),
              ),
              shape = CircleShape,
            ),
        ) {
          HeroAnimatedSprite(
            character = hero,
            clipId = SonicPresentationRouter.progressionSlideClip(
              slide = ProgressionSlide.OVERVIEW,
              recentlyLeveledUp = progState.level > 1 && progState.level == config.maxLevel,
            ),
            spriteSize = 72.dp,
            isRunning = false,
            useLightFoundation = true,
            equippedAura = activeAura,
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = hero.codeLabel,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = theme.primaryAccent,
          )
          Text(
            text = hero.displayName,
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = "Level ${progState.level} / ${config.maxLevel} · ${hero.archetype.label}",
            style = MaterialTheme.typography.labelMedium,
            color = MobiusLightPalette.InkSecondary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            BorderlessTonalTag(text = hero.traversalTag.uppercase(), accent = theme.secondaryAccent)
            val affinityAccent = hero.affinity.preferredEssenceColor?.let {
              readableAccentOnWhite(it.accentColorHex)
            } ?: MobiusLightPalette.InkSecondary
            BorderlessTonalTag(
              text = hero.affinity.statusLabel.uppercase(),
              accent = affinityAccent,
            )
            if (equippedItem != null) {
              val equippedEmeraldColor = equippedItem.emeraldColor
              BorderlessTonalTag(
                text = equippedItem.name.uppercase(),
                accent = equippedEmeraldColor?.let { readableAccentOnWhite(it.accentColorHex) }
                  ?: theme.primaryAccent,
                icon = equippedEmeraldColor?.let { emeraldColor ->
                  {
                    PhysicalChaosEmeraldIcon(
                      color = emeraldColor,
                      showGlow = false,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                },
              )
            }
            if (hero.id in state.deployedCharacterIds) {
              BorderlessTonalTag(text = "IN TEAM", accent = MobiusLightPalette.EmeraldGreen)
            }
            if (hero.id == state.profile.favoriteCharacterId) {
              BorderlessTonalTag(text = "FAV", accent = MobiusLightPalette.WarmGold)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          LinearProgressIndicator(
            progress = { levelFraction.coerceIn(0f, 1f) },
            color = theme.primaryAccent,
            trackColor = theme.primaryAccent.copy(alpha = 0.14f),
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Move upgrade levels stay independent of Lv.100",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkMuted,
          )
        }
        Button(
          onClick = onLevelUp,
          enabled = progState.level < config.maxLevel,
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.EmeraldGreen,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("progression_level_up_button"),
        ) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("+1 LV", style = MaterialTheme.typography.labelSmall)
        }
      }
    }

    // Individual Point Reserve (borderless tinted band)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(MobiusLightPalette.RichPurple.copy(alpha = 0.075f))
        .padding(horizontal = 18.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "INDIVIDUAL POINT RESERVE",
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
          color = MobiusLightPalette.RichPurple,
        )
        Text(
          text = "${progState.pointReserve.currentPoints}/${progState.pointReserve.maxCapacity}  (+${progState.pointReserve.recoveryPerRound}/rd)",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.RichPurple,
        )
      }
      LinearProgressIndicator(
        progress = { pointsFraction.coerceIn(0f, 1f) },
        color = MobiusLightPalette.RichPurple,
        trackColor = MobiusLightPalette.RichPurple.copy(alpha = 0.16f),
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp)),
      )
      Text(
        text = "Strictly per-character · Carries over between turns · Crits & special conditions grant bonus points",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )
    }

    // Borderless Upgrade Materials Inventory
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp)
        .testTag("progression_materials_card"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "UPGRADE MATERIALS (GAMEPLAY ONLY)",
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
          color = MobiusLightPalette.InkSecondary,
        )
        BorderlessTonalTag(
          text = "NO MTX",
          accent = MobiusLightPalette.EmeraldGreen,
        )
      }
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
              .padding(horizontal = 12.dp, vertical = 8.dp)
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
      Text(
        text = "Sources: In-Game Shop · Mission Rewards · Idle Banners",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkMuted,
      )
    }

    // Chaos Emerald Essence Selector & Character Affinity Section
    ProgressionEssenceSection(
      hero = hero,
      state = state,
      selectedColor = selectedEssenceColor,
      onSelectEssenceColor = onSelectEssenceColor,
    )

    // One Held Equipment Slot, Chaos Jewelry Vault & Physical Chaos Emerald Vault
    ProgressionHeldEquipmentSection(
      hero = hero,
      state = state,
      theme = theme,
      onEquipItem = onEquipHeldItem,
      onUnequipItem = onUnequipHeldItem,
      onLevelUpChaosJewelry = onLevelUpChaosJewelry,
    )

    HorizontalDivider(color = theme.hairlineAccent, thickness = 1.dp)

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = theme.paletteSourceLabel,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkMuted,
      )
      Text(
        text = "${stringResource(R.string.progression_swipe_hint)} →",
        style = MaterialTheme.typography.labelSmall,
        color = theme.primaryAccent,
      )
    }
  }
}

/**
 * Slide 1: All eight character attributes and defining attribute relationships
 * presented cleanly without bordered boxes.
 */
@Composable
internal fun ProgressionAttributesSlide(
  hero: HeroCharacter,
  attributes: AttributeSnapshot,
  theme: CharacterVisualTheme,
  modifier: Modifier = Modifier,
) {
  val derived = CharacterAttribute.entries.filter { !it.isDefining }
  val maxDefining = DefiningAttribute.entries.maxOf { attributes[it] }.coerceAtLeast(1)

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 12.dp)
      .testTag("progression_slide_attributes"),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("progression_attributes_card"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "EIGHT CHARACTER ATTRIBUTES",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = theme.primaryAccent,
          )
          Text(
            text = "${hero.codeLabel} · Lv.${hero.level} Stat Profile",
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.InkPrimary,
          )
        }
        BorderlessTonalTag(
          text = "CONFIGURABLE",
          accent = theme.secondaryAccent,
        )
      }

      Text(
        text = "Defining attributes govern derived combat stats and revival scaling. Speed is intentionally excluded from this system.",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )

      // Three Defining Attributes & Relationships (borderless gradient bands)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DefiningAttribute.entries.forEach { defAttr ->
          val color = readableAccentOnWhite(defAttr.colorHex)
          val value = attributes[defAttr]
          val ratio = value.toFloat() / maxDefining.toFloat()
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(
                Brush.horizontalGradient(
                  listOf(color.copy(alpha = 0.11f), color.copy(alpha = 0.03f)),
                ),
              )
              .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = defAttr.displayName.uppercase(),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                  ),
                  color = color,
                )
                Text(
                  text = "Influences: ${defAttr.influencesSummary}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MobiusLightPalette.InkSecondary,
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "$value",
                style = MaterialTheme.typography.displaySmall,
                color = color,
              )
            }
            LinearProgressIndicator(
              progress = { ratio.coerceIn(0.06f, 1f) },
              color = color,
              trackColor = color.copy(alpha = 0.15f),
              modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
      HorizontalDivider(color = theme.hairlineAccent, thickness = 1.dp)

      Text(
        text = "DERIVED COMBAT ATTRIBUTES",
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
        color = MobiusLightPalette.InkMuted,
      )

      // Clean borderless list of the 5 derived stats (never cramped on 412dp width)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        derived.forEachIndexed { idx, attr ->
          val accent = attr.influencedBy?.let { readableAccentOnWhite(it.colorHex) }
            ?: MobiusLightPalette.InkSecondary
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (idx % 2 == 0) theme.tintedSurface else Color.Transparent)
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(accent),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = attr.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = MobiusLightPalette.InkPrimary,
              )
              Text(
                text = "Influenced by ${attr.influencedBy?.displayName ?: "Configurable"}",
                style = MaterialTheme.typography.bodySmall,
                color = accent,
              )
            }
            Text(
              text = "${attributes[attr]}",
              style = MaterialTheme.typography.headlineMedium,
              color = MobiusLightPalette.InkPrimary,
            )
          }
        }
      }
    }
    Spacer(modifier = Modifier.height(12.dp))
  }
}

/**
 * Slide 2: All three individual moves, upgrade controls, material balances,
 * and five unique passives per move with vertical scrolling inside the slide.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgressionMovesSlide(
  hero: HeroCharacter,
  config: CharacterProgressionConfig,
  progState: CharacterProgressionState,
  attributes: AttributeSnapshot,
  state: MobiusUiState,
  materialsById: Map<String, UpgradeMaterial>,
  theme: CharacterVisualTheme,
  onUpgradeMove: (MoveSlot) -> Unit,
  onSelectPassive: (MoveSlot, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = modifier
      .fillMaxSize()
      .testTag("progression_slide_moves"),
  ) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "THREE MOVES & FIVE PASSIVES EACH",
              style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
              color = theme.primaryAccent,
            )
            Text(
              text = "${hero.codeLabel} · Coins ${com.example.ui.components.formatHudBalance(state.wallet.goldRings)}",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }
          BorderlessTonalTag(
            text = if (state.isInBattle) "BATTLE LOCKED" else "FREE SWITCH",
            accent = if (state.isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
          )
        }

        // Quick material balance ribbon (borderless)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          state.upgradeMaterials.forEach { mat ->
            val qty = state.materialInventory[mat.id] ?: 0
            val matAccent = readableAccentOnWhite(mat.accentColorHex)
            BorderlessTonalTag(
              text = "${mat.shortLabel} ×$qty",
              accent = matAccent,
            )
          }
        }
      }
    }

    val resolvedByMoveId = state.resolvedMovesFor(hero.id).associateBy { it.baseMove.id }
    items(config.moves, key = { it.id }) { move ->
      val moveState = progState.moveStates[move.slot] ?: return@items
      CharacterMoveCard(
        move = move,
        moveState = moveState,
        attributes = attributes,
        materialInventory = state.materialInventory,
        availableGoldRings = state.wallet.goldRings,
        materialsById = materialsById,
        isInBattle = state.isInBattle,
        onUpgradeMove = { onUpgradeMove(move.slot) },
        onSelectPassive = { passiveId -> onSelectPassive(move.slot, passiveId) },
        characterTheme = theme,
        resolvedMove = resolvedByMoveId[move.id],
      )
    }

    item(key = "equipment_chaos_move") {
      EquippedChaosMoveCard(
        hero = hero,
        state = state,
        theme = theme,
      )
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

/**
 * Slide 3: Strictly separated Defeat & Revival systems (In-Battle Motivation
 * vs. Post-Battle Revival Timer).
 */
@Composable
internal fun ProgressionRevivalSlide(
  hero: HeroCharacter,
  progState: CharacterProgressionState,
  fortitude: Int,
  postBattleSeconds: Int,
  theme: CharacterVisualTheme,
  modifier: Modifier = Modifier,
) {
  val inBattle = progState.inBattleRevival
  val postBattle = progState.postBattleRevival

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 12.dp)
      .testTag("progression_slide_revival"),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("progression_revival_card"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column {
        Text(
          text = "DEFEAT & REVIVAL SYSTEMS (SEPARATE)",
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
          color = theme.primaryAccent,
        )
        Text(
          text = "${hero.codeLabel} · Fortitude $fortitude",
          style = MaterialTheme.typography.titleLarge,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "In-battle Motivation revival and post-battle recovery timers operate independently.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }

      // In-Battle Revival · Motivation Action (borderless layered wash)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(MobiusLightPalette.EmeraldGreen.copy(alpha = 0.085f))
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = MobiusLightPalette.EmeraldGreen,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "In-Battle Revival · Motivation Action",
              style = MaterialTheme.typography.titleMedium,
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = when {
                inBattle.hasRevivedInBattle -> "Used once this battle"
                inBattle.isFallen -> "Fallen · Awaiting ally Motivation"
                else -> "Ready · Once per battle"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (inBattle.isFallen) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
            )
          }
          Text(
            text = "${inBattle.motivationAccumulated}/${inBattle.motivationRequired}",
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.EmeraldGreen,
          )
        }

        val motProgress = if (inBattle.motivationRequired > 0) {
          inBattle.motivationAccumulated.toFloat() / inBattle.motivationRequired.toFloat()
        } else 0f
        LinearProgressIndicator(
          progress = { motProgress.coerceIn(0f, 1f) },
          color = MobiusLightPalette.EmeraldGreen,
          trackColor = MobiusLightPalette.EmeraldGreen.copy(alpha = 0.16f),
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        )

        Text(
          text = "Needs ${inBattle.motivationRequired} Motivation (Fortitude $fortitude) · Accumulates across allies & turns · Revives once per battle at 50% HP (${inBattle.maxHp / 2} HP approx).",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )

        if (inBattle.motivationContributions.isNotEmpty()) {
          HorizontalDivider(color = MobiusLightPalette.EmeraldGreen.copy(alpha = 0.2f), thickness = 1.dp)
          Text(
            text = "Contributions: " + inBattle.motivationContributions.entries.joinToString(" · ") { (allyId, amt) ->
              "$allyId +$amt"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
      }

      // Post-Battle Revival Timer (borderless layered wash)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(MobiusLightPalette.SkyBlue.copy(alpha = 0.10f))
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Outlined.Schedule,
            contentDescription = null,
            tint = MobiusLightPalette.ElectricBlue,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Post-Battle Revival Timer",
              style = MaterialTheme.typography.titleMedium,
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = if (postBattle.isAwaitingRevival) {
                "Recovering · ${postBattle.remainingSeconds}s remaining"
              } else {
                "Available for next battle"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (postBattle.isAwaitingRevival) MobiusLightPalette.WarmGold else MobiusLightPalette.ElectricBlue,
            )
          }
          Text(
            text = "${if (postBattle.isAwaitingRevival) postBattle.remainingSeconds else postBattleSeconds}s",
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.ElectricBlue,
          )
        }

        Text(
          text = "Separate from Motivation · Base timer ${postBattleSeconds}s (Fortitude-scaled placeholder; unavailable until timer ends).",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }

      HorizontalDivider(color = theme.hairlineAccent, thickness = 1.dp)

      Text(
        text = "Fortitude scales HP, lowers post-battle recovery duration, and shapes the in-battle Motivation threshold. Swipe left to return to Moves or tap any slide label above.",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkMuted,
        textAlign = TextAlign.Start,
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
  }
}
