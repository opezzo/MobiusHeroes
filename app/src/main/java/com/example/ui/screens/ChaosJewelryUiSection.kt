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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.domain.jewelry.ChaosJewelryEngine
import com.example.domain.jewelry.ChaosJewelryItem
import com.example.domain.jewelry.ResolvedChaosJewelryAffix
import com.example.domain.jewelry.ResolvedChaosJewelryBonuses
import com.example.domain.model.HeroCharacter
import com.example.domain.progression.EquipmentEngine
import com.example.ui.components.PhysicalChaosEmeraldIcon
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.CharacterVisualTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

/**
 * Compact breakdown rendered inside the Active Single Held Slot Card when a Chaos Jewelry
 * piece is currently equipped. All calculated numbers are supplied by [ChaosJewelryEngine].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EquippedChaosJewelrySlotDetails(
  bonuses: ResolvedChaosJewelryBonuses,
  heroName: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val item = bonuses.item
  val rarityAccent = readableAccentOnWhite(item.rarity.accentColorHex)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(MobiusLightPalette.PureWhite.copy(alpha = 0.88f))
      .border(1.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("equipped_chaos_jewelry_details"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      BorderlessTonalTag(text = item.type.displayName.uppercase(), accent = accent)
      BorderlessTonalTag(text = item.rarity.displayName.uppercase(), accent = rarityAccent)
      BorderlessTonalTag(text = "LV.${item.level}/${item.maxLevel}", accent = MobiusLightPalette.InkPrimary)
    }

    // Active Chaos Move summary
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(accent.copy(alpha = 0.10f))
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.AutoAwesome,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "CHAOS MOVE ACTIVE · ${bonuses.grantedChaosMove.name}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = accent,
        )
        Text(
          text = "${bonuses.grantedChaosMove.category.displayName} · Cost ${bonuses.grantedChaosMove.pointCost} pts · 1 Turn",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
    }

    // Both affixes with locked/unlocked & calculated bonus for active hero
    bonuses.resolvedAffixes.forEach { affix ->
      ChaosJewelryAffixCompactLine(
        affix = affix,
        heroName = heroName,
        accent = accent,
      )
    }
  }
}

/**
 * Owned Chaos Jewelry Vault inside the Held Equipment section.
 * Uses the existing single held-equipment slot (zero extra slots), shows all five physical
 * jewelry types, supports inspecting affixes/Chaos Moves, and leveling Lv.1..20 with existing currencies.
 * Intentionally omits any affix reroll UI or currency.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChaosJewelryVaultSection(
  hero: HeroCharacter,
  state: MobiusUiState,
  theme: CharacterVisualTheme,
  onEquipItem: (String) -> Unit,
  onLevelUpJewelry: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val playerJewelry = state.chaosJewelryInventory.filterNot { it.isEnemyOnly }
  val equippedItemId = state.equippedItemByCharacter[hero.id]
  var expandedItemId by rememberSaveable(hero.id) {
    mutableStateOf(
      state.equippedJewelryFor(hero.id)?.id ?: playerJewelry.firstOrNull()?.id,
    )
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("chaos_jewelry_vault_section"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.equipment_chaos_jewelry_vault_title),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
        color = MobiusLightPalette.InkSecondary,
      )
      BorderlessTonalTag(
        text = "${playerJewelry.size} OWNED",
        accent = theme.primaryAccent,
      )
    }

    if (playerJewelry.isEmpty()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(MobiusLightPalette.PureWhite.copy(alpha = 0.88f))
          .border(1.dp, MobiusLightPalette.SoftDivider, RoundedCornerShape(16.dp))
          .padding(horizontal = 14.dp, vertical = 12.dp)
          .testTag("chaos_jewelry_empty_state"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.equipment_chaos_jewelry_empty_title),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = stringResource(R.string.equipment_chaos_jewelry_empty_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkMuted,
        )
      }
      return
    }

    val allCounts = state.allEquippableInventoryCounts()
    playerJewelry.forEach { item ->
      val isEquippedByCurrent = equippedItemId == item.id
      val availableCopies = EquipmentEngine.availableCopiesForCharacter(
        itemId = item.id,
        targetCharacterId = hero.id,
        heldItemInventory = allCounts,
        equippedByCharacter = state.equippedItemByCharacter,
      )
      val holdersElsewhere = EquipmentEngine.charactersHoldingItem(
        itemId = item.id,
        equippedByCharacter = state.equippedItemByCharacter,
        excludeCharacterId = hero.id,
      )
      val holderLabels = holdersElsewhere.mapNotNull { state.characterById(it)?.codeLabel }
      val alignmentAccent = readableAccentOnWhite(item.emeraldAlignment.accentColorHex)
      val rarityAccent = readableAccentOnWhite(item.rarity.accentColorHex)
      val resolved = state.evaluateJewelryForCharacter(item, hero.id)
      val isExpanded = expandedItemId == item.id

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(
            if (isEquippedByCurrent) alignmentAccent.copy(alpha = 0.12f)
            else MobiusLightPalette.PureWhite.copy(alpha = 0.94f),
          )
          .border(
            width = if (isEquippedByCurrent) 1.5.dp else 1.dp,
            color = if (isEquippedByCurrent) alignmentAccent else MobiusLightPalette.SoftDivider,
            shape = RoundedCornerShape(18.dp),
          )
          .padding(horizontal = 12.dp, vertical = 10.dp)
          .testTag("chaos_jewelry_row_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(alignmentAccent.copy(alpha = 0.12f))
              .border(1.dp, rarityAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
          ) {
            PhysicalChaosEmeraldIcon(
              color = item.emeraldAlignment,
              showGlow = isEquippedByCurrent,
              showSheen = item.rarity.allowsUniqueAncientPool,
              modifier = Modifier.size(30.dp),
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
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              BorderlessTonalTag(text = item.type.displayName.uppercase(), accent = alignmentAccent)
              BorderlessTonalTag(text = item.rarity.displayName.uppercase(), accent = rarityAccent)
              BorderlessTonalTag(text = "LV.${item.level}/${item.maxLevel}", accent = MobiusLightPalette.InkSecondary)
            }
            val subText = when {
              isEquippedByCurrent -> "Equipped on ${hero.codeLabel} · +${resolved?.powerRating ?: 0} PWR"
              availableCopies <= 0 && holderLabels.isNotEmpty() ->
                "Held by ${holderLabels.joinToString()} · ${item.emeraldAlignment.colorName} Energy"
              else ->
                "${item.emeraldAlignment.colorName} Energy · Move: ${resolved?.grantedChaosMove?.name ?: item.chaosMoveId}"
            }
            Text(
              text = subText,
              style = MaterialTheme.typography.bodySmall,
              color = if (isEquippedByCurrent) alignmentAccent else MobiusLightPalette.InkSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          Button(
            onClick = { onEquipItem(item.id) },
            enabled = availableCopies > 0 && !isEquippedByCurrent,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (isEquippedByCurrent) MobiusLightPalette.EmeraldGreen else alignmentAccent,
              contentColor = MobiusLightPalette.PureWhite,
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("equip_jewelry_${item.id}"),
          ) {
            if (isEquippedByCurrent) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("EQUIPPED", style = MaterialTheme.typography.labelSmall)
            } else {
              Text(
                text = if (equippedItemId != null && availableCopies > 0) "SWAP" else "EQUIP",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }

        // Inspect toggle row (48.dp touch target)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MobiusLightPalette.PearlSurface.copy(alpha = 0.72f))
            .clickable { expandedItemId = if (isExpanded) null else item.id }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("inspect_jewelry_${item.id}"),
        ) {
          Text(
            text = if (isExpanded) {
              stringResource(R.string.equipment_chaos_jewelry_hide_details)
            } else {
              stringResource(R.string.equipment_chaos_jewelry_inspect_details)
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = alignmentAccent,
          )
          Icon(
            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (isExpanded) "Collapse jewelry details" else "Inspect jewelry details",
            tint = alignmentAccent,
            modifier = Modifier.size(20.dp),
          )
        }

        if (isExpanded && resolved != null) {
          ChaosJewelryInspectorPanel(
            item = item,
            bonuses = resolved,
            hero = hero,
            isEquippedByHero = isEquippedByCurrent,
            walletGoldRings = state.wallet.goldRings,
            walletChaosShards = state.wallet.chaosShards,
            accent = alignmentAccent,
            onLevelUp = { onLevelUpJewelry(item.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun ChaosJewelryInspectorPanel(
  item: ChaosJewelryItem,
  bonuses: ResolvedChaosJewelryBonuses,
  hero: HeroCharacter,
  isEquippedByHero: Boolean,
  walletGoldRings: Int,
  walletChaosShards: Int,
  accent: Color,
  onLevelUp: () -> Unit,
) {
  val quote = ChaosJewelryEngine.quoteLevelUpCost(item)
  val canAffordUpgrade = quote != null &&
    walletGoldRings >= quote.goldRingsRequired &&
    walletChaosShards >= quote.chaosShardsRequired

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(MobiusLightPalette.PureWhite)
      .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
      .padding(12.dp)
      .testTag("chaos_jewelry_inspector_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Associated Chaos Move
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "CHAOS MOVE · ${bonuses.grantedChaosMove.name}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = accent,
        )
        BorderlessTonalTag(
          text = if (isEquippedByHero) "AVAILABLE" else "EQUIP TO USE",
          accent = if (isEquippedByHero) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.InkMuted,
        )
      }
      Text(
        text = bonuses.grantedChaosMove.description,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )
      Text(
        text = "${bonuses.grantedChaosMove.category.displayName} · Target: ${bonuses.grantedChaosMove.targetCategory.label} · Cost ${bonuses.grantedChaosMove.pointCost} pts · Consumes 1 Turn",
        style = MaterialTheme.typography.labelSmall,
        color = MobiusLightPalette.InkMuted,
      )
    }

    HorizontalDivider(color = MobiusLightPalette.SoftDivider, thickness = 1.dp)

    // Both Passive Affixes (permanent slots, zero reroll UI)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "PASSIVE AFFIXES (SCALED BY ${hero.codeLabel} BASE STATS)",
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
        color = MobiusLightPalette.InkSecondary,
      )
      bonuses.resolvedAffixes.forEach { resolvedAffix ->
        ChaosJewelryAffixDetailCard(
          itemId = item.id,
          affix = resolvedAffix,
          accent = accent,
        )
      }
    }

    HorizontalDivider(color = MobiusLightPalette.SoftDivider, thickness = 1.dp)

    // Independent Lv.1 -> Lv.20 Level-Up Control (uses existing Gold Rings + Chaos Shards)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (quote != null) {
            "Upgrade to Lv.${quote.nextLevel} / ${item.maxLevel}"
          } else {
            "Maximum Level Reached (Lv.${item.maxLevel}/${item.maxLevel})"
          },
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = if (quote != null) {
            val unlockNote = quote.unlocksAffixSlot?.let { " · Unlocks Affix $it!" } ?: ""
            "Cost: ${quote.goldRingsRequired} Coins · ${quote.chaosShardsRequired} Shards$unlockNote"
          } else {
            "Affixes locked permanently to this item · All scaling unlocked"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      if (quote != null) {
        Button(
          onClick = onLevelUp,
          enabled = canAffordUpgrade,
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.EmeraldGreen,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("level_up_jewelry_${item.id}"),
        ) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("LV.${quote.nextLevel}", style = MaterialTheme.typography.labelSmall)
        }
      } else {
        OutlinedButton(
          onClick = {},
          enabled = false,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("level_up_jewelry_${item.id}"),
        ) {
          Text("MAX LV.20", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}

@Composable
private fun ChaosJewelryAffixCompactLine(
  affix: ResolvedChaosJewelryAffix,
  heroName: String,
  accent: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      Icon(
        imageVector = if (affix.isUnlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
        contentDescription = if (affix.isUnlocked) "Affix unlocked" else "Affix locked",
        tint = if (affix.isUnlocked) accent else MobiusLightPalette.InkMuted,
        modifier = Modifier.size(14.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Slot ${affix.instance.slotIndex}: ${affix.definition.name} (${affix.definition.synergyAttribute.displayName})",
        style = MaterialTheme.typography.bodySmall,
        color = if (affix.isUnlocked) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = affix.formattedValue,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = if (affix.isUnlocked) accent else MobiusLightPalette.InkMuted,
    )
  }
}

@Composable
private fun ChaosJewelryAffixDetailCard(
  itemId: String,
  affix: ResolvedChaosJewelryAffix,
  accent: Color,
) {
  val synergyAccent = readableAccentOnWhite(affix.definition.synergyAttribute.colorHex)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(
        if (affix.isUnlocked) synergyAccent.copy(alpha = 0.08f)
        else MobiusLightPalette.PearlSurface.copy(alpha = 0.72f),
      )
      .padding(horizontal = 10.dp, vertical = 8.dp)
      .testTag("chaos_jewelry_affix_${itemId}_${affix.instance.slotIndex}"),
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = if (affix.isUnlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
          contentDescription = null,
          tint = if (affix.isUnlocked) synergyAccent else MobiusLightPalette.InkMuted,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Affix ${affix.instance.slotIndex} · ${affix.definition.name}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (affix.isUnlocked) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = affix.formattedValue,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (affix.isUnlocked) accent else MobiusLightPalette.InkMuted,
      )
    }
    Text(
      text = "${affix.definition.effectKind.label} · Synergy: ${affix.definition.synergyAttribute.displayName} (${affix.wearerSynergyStatValue} -> ×${"%.2f".format(affix.synergyMultiplier)}) · Unlocks Lv.${affix.instance.unlockLevel}",
      style = MaterialTheme.typography.bodySmall,
      color = MobiusLightPalette.InkSecondary,
    )
  }
}

/**
 * Equipment-Granted Chaos Move card displayed on the Moves slide below the character's
 * three native moves. Appears ONLY while Chaos Jewelry is equipped; otherwise shows an
 * honest notice that no equipment Chaos Move is active.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EquippedChaosMoveCard(
  hero: HeroCharacter,
  state: MobiusUiState,
  theme: CharacterVisualTheme,
  modifier: Modifier = Modifier,
) {
  val bonuses = state.resolvedJewelryBonusesFor(hero.id)
  if (bonuses == null) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(MobiusLightPalette.PureWhite.copy(alpha = 0.90f))
        .border(1.dp, MobiusLightPalette.SoftDivider, RoundedCornerShape(20.dp))
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag("equipment_chaos_move_empty"),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = stringResource(R.string.moves_chaos_move_section_title),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
        color = MobiusLightPalette.InkMuted,
      )
      Text(
        text = stringResource(R.string.moves_chaos_move_none_equipped),
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )
    }
    return
  }

  val move = bonuses.grantedChaosMove
  val item = bonuses.item
  val accent = readableAccentOnWhite(item.emeraldAlignment.accentColorHex)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .background(
        Brush.verticalGradient(
          listOf(
            accent.copy(alpha = 0.12f),
            MobiusLightPalette.PureWhite.copy(alpha = 0.96f),
          ),
        ),
      )
      .border(1.5.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("equipment_chaos_move_card"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.moves_chaos_move_section_title),
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
          color = accent,
        )
        Text(
          text = move.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
        )
      }
      BorderlessTonalTag(text = "1 TURN", accent = accent)
    }

    Text(
      text = move.description,
      style = MaterialTheme.typography.bodySmall,
      color = MobiusLightPalette.InkSecondary,
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      BorderlessTonalTag(text = move.category.displayName.uppercase(), accent = accent)
      BorderlessTonalTag(text = "COST ${move.pointCost} PTS", accent = MobiusLightPalette.RichPurple)
      BorderlessTonalTag(text = move.targetCategory.label.uppercase(), accent = theme.secondaryAccent)
      BorderlessTonalTag(text = item.type.displayName.uppercase(), accent = MobiusLightPalette.InkSecondary)
    }

    Text(
      text = "Granted by ${item.name} (Lv.${item.level}/${item.maxLevel}) · Consumes normal turn · Removed when unequipped",
      style = MaterialTheme.typography.labelSmall,
      color = MobiusLightPalette.InkMuted,
    )
  }
}
