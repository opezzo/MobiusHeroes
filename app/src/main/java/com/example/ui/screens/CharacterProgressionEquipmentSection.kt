package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.PhysicalChaosEmeraldIcon
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.HeroCharacter
import com.example.domain.progression.EquipmentEngine
import com.example.domain.progression.EssenceProgressionEngine
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.CharacterVisualTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

/**
 * Interactive Chaos Emerald Essence selector & character affinity breakdown.
 * Keeps Coins/Rings & Chaos Shards completely separate from consumable Essence balances.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgressionEssenceSection(
  hero: HeroCharacter,
  state: MobiusUiState,
  selectedColor: ChaosEmeraldColor,
  onSelectEssenceColor: (ChaosEmeraldColor) -> Unit,
  modifier: Modifier = Modifier,
) {
  val quote = EssenceProgressionEngine.quoteLevelUpCost(hero.id, selectedColor, hero.affinity)
  val selectedOwned = state.essenceCount(selectedColor)
  val selectedAccent = readableAccentOnWhite(selectedColor.accentColorHex)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .background(selectedAccent.copy(alpha = 0.08f))
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("progression_essence_panel"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.progression_essence_title),
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
          color = selectedAccent,
        )
        Text(
          text = hero.affinity.statusLabel,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
          modifier = Modifier.testTag("progression_affinity_label"),
        )
      }
      BorderlessTonalTag(
        text = if (hero.affinity.isPending) "PENDING" else "ALIGNED",
        accent = if (hero.affinity.isPending) MobiusLightPalette.InkSecondary else selectedAccent,
      )
    }

    Text(
      text = "${quote.affinityBonusNote} · Owned ${selectedColor.colorName}: ×$selectedOwned (Need ${quote.essenceRequired})",
      style = MaterialTheme.typography.bodySmall,
      color = MobiusLightPalette.InkSecondary,
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ChaosEmeraldColor.entries.forEach { color ->
        val count = state.essenceCount(color)
        val isSelected = color == selectedColor
        val isPreferred = !hero.affinity.isPending && hero.affinity.preferredEssenceColor == color
        val chipAccent = readableAccentOnWhite(color.accentColorHex)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              if (isSelected) chipAccent.copy(alpha = 0.16f)
              else MobiusLightPalette.PureWhite.copy(alpha = 0.88f),
            )
            .border(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isSelected) chipAccent else MobiusLightPalette.SoftDivider,
              shape = RoundedCornerShape(14.dp),
            )
            .clickable { onSelectEssenceColor(color) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("essence_chip_${color.name.lowercase()}"),
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(Color(color.accentColorHex)),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = if (isPreferred) "${color.shortLabel} ★" else color.shortLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected || isPreferred) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (isSelected) chipAccent else MobiusLightPalette.InkPrimary,
            )
            Text(
              text = "×$count",
              style = MaterialTheme.typography.labelSmall,
              color = if (count > 0) chipAccent else MobiusLightPalette.EnergeticRed,
            )
          }
        }
      }
    }

    val selectedDef = state.essenceDefinitions.firstOrNull { it.color == selectedColor }
    Text(
      text = "Sources: ${selectedDef?.gameplaySources?.joinToString(" · ") ?: selectedColor.defaultSourceHint}",
      style = MaterialTheme.typography.bodySmall,
      color = MobiusLightPalette.InkMuted,
    )
  }
}

/**
 * Single Held Equipment Slot + Available Physical Chaos Emeralds & Gear inventory.
 * Renders empty slot state cleanly, allows equipping / replacing / unequipping without
 * losing items from inventory, and highlights character-specific Emerald interactions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgressionHeldEquipmentSection(
  hero: HeroCharacter,
  state: MobiusUiState,
  theme: CharacterVisualTheme,
  onEquipItem: (String) -> Unit,
  onUnequipItem: () -> Unit,
  onLevelUpChaosJewelry: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val equippedItem = state.equippedHeldItemFor(hero.id)
  val equippedJewelryBonuses = state.resolvedJewelryBonusesFor(hero.id)
  val activeInteraction = state.activeEmeraldInteractionFor(hero.id)
  val slotAccent = equippedItem?.emeraldColor?.let { readableAccentOnWhite(it.accentColorHex) }
    ?: theme.primaryAccent
  val powerBonus = state.heldPowerBonusFor(hero.id)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("progression_held_equipment_section"),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Active Single Held Slot Card
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(
          Brush.verticalGradient(
            listOf(
              slotAccent.copy(alpha = 0.11f),
              MobiusLightPalette.PureWhite.copy(alpha = 0.94f),
            ),
          ),
        )
        .border(1.dp, slotAccent.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag("held_equipment_slot_card"),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        equippedItem?.emeraldColor?.let { equippedColor ->
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(slotAccent.copy(alpha = 0.12f))
              .border(1.dp, slotAccent.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
          ) {
            PhysicalChaosEmeraldIcon(
              color = equippedColor,
              showGlow = true,
              showSheen = true,
              modifier = Modifier.size(44.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.equipment_slot_title),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
            color = slotAccent,
          )
          Text(
            text = equippedItem?.name ?: stringResource(R.string.equipment_slot_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.InkPrimary,
          )
        }
        if (equippedItem != null) {
          BorderlessTonalTag(
            text = "+$powerBonus PWR",
            accent = slotAccent,
          )
        } else {
          BorderlessTonalTag(
            text = "1 SLOT",
            accent = MobiusLightPalette.InkMuted,
          )
        }
      }

      if (equippedItem != null) {
        Text(
          text = equippedItem.description,
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          BorderlessTonalTag(
            text = equippedItem.category.label.uppercase(),
            accent = slotAccent,
          )
          equippedItem.emeraldColor?.let { color ->
            BorderlessTonalTag(
              text = "${color.colorName.uppercase()} AURA",
              accent = readableAccentOnWhite(color.accentColorHex),
            )
          }
          if (activeInteraction != null) {
            BorderlessTonalTag(
              text = activeInteraction.summaryTitle.uppercase(),
              accent = slotAccent,
              icon = {
                Icon(
                  Icons.Filled.AutoAwesome,
                  contentDescription = null,
                  tint = slotAccent,
                  modifier = Modifier.size(12.dp),
                )
              },
            )
          }
        }
        if (activeInteraction != null) {
          Text(
            text = activeInteraction.summaryDescription,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = slotAccent,
            modifier = Modifier.testTag("held_interaction_banner_${hero.id}"),
          )
        }
        if (equippedJewelryBonuses != null) {
          EquippedChaosJewelrySlotDetails(
            bonuses = equippedJewelryBonuses,
            heroName = hero.displayName,
            accent = slotAccent,
          )
        }
        OutlinedButton(
          onClick = onUnequipItem,
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("held_unequip_button"),
        ) {
          Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("UNEQUIP (KEEP IN INVENTORY)", style = MaterialTheme.typography.labelSmall)
        }
      } else {
        Text(
          text = stringResource(R.string.equipment_slot_empty_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkMuted,
        )
      }
    }

    // Owned Chaos Jewelry (shares the single held-equipment slot above)
    ChaosJewelryVaultSection(
      hero = hero,
      state = state,
      theme = theme,
      onEquipItem = onEquipItem,
      onLevelUpJewelry = onLevelUpChaosJewelry,
    )

    // Physical Chaos Emeralds & Held Equipment Vault
    Text(
      text = stringResource(R.string.equipment_vault_title),
      style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
      color = MobiusLightPalette.InkSecondary,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      state.heldEquipmentCatalog.forEach { item ->
        val ownedQty = state.heldItemInventory[item.id] ?: 0
        val availableCopies = EquipmentEngine.availableCopiesForCharacter(
          itemId = item.id,
          targetCharacterId = hero.id,
          heldItemInventory = state.heldItemInventory,
          equippedByCharacter = state.equippedItemByCharacter,
        )
        val isEquippedByCurrent = equippedItem?.id == item.id
        val holdersElsewhere = EquipmentEngine.charactersHoldingItem(
          itemId = item.id,
          equippedByCharacter = state.equippedItemByCharacter,
          excludeCharacterId = hero.id,
        )
        val holderLabels = holdersElsewhere.mapNotNull { state.characterById(it)?.codeLabel }
        val itemAccent = item.emeraldColor?.let { readableAccentOnWhite(it.accentColorHex) } ?: theme.primaryAccent
        val itemInteraction = item.interactionFor(hero.id)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
              if (isEquippedByCurrent) itemAccent.copy(alpha = 0.14f)
              else MobiusLightPalette.PureWhite.copy(alpha = 0.92f),
            )
            .border(
              width = 1.dp,
              color = if (isEquippedByCurrent) itemAccent else MobiusLightPalette.SoftDivider,
              shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("held_item_row_${item.id}"),
        ) {
          if (item.emeraldColor != null) {
            PhysicalChaosEmeraldIcon(
              color = item.emeraldColor,
              showGlow = ownedQty > 0,
              showSheen = isEquippedByCurrent,
              alpha = if (ownedQty > 0) 1f else 0.45f,
              modifier = Modifier.size(38.dp),
            )
          } else {
            Box(
              modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(theme.primaryAccent),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.name,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MobiusLightPalette.InkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val statusSub = when {
              isEquippedByCurrent -> "Equipped · +${item.powerBonus + (itemInteraction?.flatPowerBonus ?: 0)} PWR"
              ownedQty <= 0 -> "Not found yet · Source: ${item.acquisitionSource}"
              availableCopies <= 0 && holderLabels.isNotEmpty() ->
                "Held by ${holderLabels.joinToString()} (×$ownedQty owned)"
              itemInteraction != null ->
                "Owned ×$ownedQty · Synergy: ${itemInteraction.summaryTitle}"
              else ->
                if (item.emeraldColor != null) {
                  "Owned ×$ownedQty · +${item.powerBonus} PWR · ${item.emeraldColor.colorName} Aura"
                } else {
                  "Owned ×$ownedQty · +${item.powerBonus} PWR · ${item.category.label}"
                }
            }
            Text(
              text = statusSub,
              style = MaterialTheme.typography.bodySmall,
              color = if (itemInteraction != null || isEquippedByCurrent) itemAccent else MobiusLightPalette.InkSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = { onEquipItem(item.id) },
            enabled = ownedQty > 0 && availableCopies > 0 && !isEquippedByCurrent,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (isEquippedByCurrent) MobiusLightPalette.EmeraldGreen else itemAccent,
              contentColor = MobiusLightPalette.PureWhite,
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("equip_item_${item.id}"),
          ) {
            if (isEquippedByCurrent) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("EQUIPPED", style = MaterialTheme.typography.labelSmall)
            } else {
              Text(
                text = if (equippedItem != null && availableCopies > 0) "SWAP" else "EQUIP",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }
      }
    }
  }
}
