package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.CharacterMoveState
import com.example.domain.model.MoveDefinition
import com.example.domain.model.MoveSlot
import com.example.domain.model.ResolvedMoveView
import com.example.domain.model.UpgradeMaterial
import com.example.domain.progression.CharacterProgressionEngine
import com.example.ui.theme.CharacterVisualTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite
import java.util.Locale

/**
 * Borderless presentation of a single character move (Standard 1, Standard 2,
 * or Ultimate) using character-tinted layered washes, hairline dividers, and
 * typography hierarchy instead of boxed outlines.
 *
 * Preserves:
 *  - Target category, individual point cost, and multi-attribute scaling effects
 *  - Independent upgrade level and material/ring upgrade button
 *  - Exactly 5 unique passive options (1 active, free switching outside battle, locked in battle)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterMoveCard(
  move: MoveDefinition,
  moveState: CharacterMoveState,
  attributes: AttributeSnapshot,
  materialInventory: Map<String, Int>,
  availableGoldRings: Int,
  materialsById: Map<String, UpgradeMaterial>,
  isInBattle: Boolean,
  onUpgradeMove: () -> Unit,
  onSelectPassive: (String) -> Unit,
  characterTheme: CharacterVisualTheme? = null,
  resolvedMove: ResolvedMoveView? = null,
  modifier: Modifier = Modifier,
) {
  var showPassives by remember(move.id) { mutableStateOf(move.slot == MoveSlot.STANDARD_1) }

  val baseSlotAccent = when (move.slot) {
    MoveSlot.STANDARD_1 -> MobiusLightPalette.ElectricBlue
    MoveSlot.STANDARD_2 -> MobiusLightPalette.EmeraldGreen
    MoveSlot.ULTIMATE -> MobiusLightPalette.WarmGold
  }
  val slotAccent = if (characterTheme != null) {
    when (move.slot) {
      MoveSlot.STANDARD_1 -> characterTheme.primaryAccent
      MoveSlot.STANDARD_2 -> lerp(characterTheme.secondaryAccent, MobiusLightPalette.EmeraldGreen, 0.35f)
      MoveSlot.ULTIMATE -> lerp(characterTheme.highlightAccent, MobiusLightPalette.WarmGold, 0.42f)
    }
  } else {
    baseSlotAccent
  }

  val matCosts = remember(move, moveState.upgradeLevel) {
    CharacterProgressionEngine.computeUpgradeMaterialCost(move, moveState.upgradeLevel)
  }
  val ringCost = remember(move, moveState.upgradeLevel) {
    CharacterProgressionEngine.computeUpgradeRingCost(move, moveState.upgradeLevel)
  }
  val atCap = move.upgradeConfig.maxUpgradeLevel?.let { moveState.upgradeLevel >= it } ?: false
  val canAfford = !atCap &&
    availableGoldRings >= ringCost &&
    matCosts.all { (matId, req) -> (materialInventory[matId] ?: 0) >= req }

  val selectedPassive = move.passives.firstOrNull { it.id == moveState.selectedPassiveId }
    ?: move.passives.first()

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(
        Brush.verticalGradient(
          listOf(
            slotAccent.copy(alpha = 0.085f),
            MobiusLightPalette.PureWhite.copy(alpha = 0.92f),
          ),
        ),
      )
      .padding(horizontal = 16.dp, vertical = 16.dp)
      .testTag("move_card_${move.slot.name.lowercase()}"),
  ) {
    // Header meta row (borderless tonal tags)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.weight(1f),
      ) {
        BorderlessTonalTag(
          text = move.slot.shortLabel,
          accent = slotAccent,
        )
        BorderlessTonalTag(
          text = move.targetCategory.label.uppercase(),
          accent = MobiusLightPalette.InkSecondary,
        )
        BorderlessTonalTag(
          text = "${move.pointCost} PTS",
          accent = MobiusLightPalette.RichPurple,
        )
        if (resolvedMove?.isEnhanced == true) {
          BorderlessTonalTag(
            text = resolvedMove.enhancedPresentationTag ?: "EMERALD AWAKENED",
            accent = MobiusLightPalette.EnergeticRed,
            modifier = Modifier.testTag("move_enhanced_badge_${move.id}"),
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "MOVE LV.${moveState.upgradeLevel}",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = slotAccent,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
      text = resolvedMove?.displayName ?: move.name,
      style = MaterialTheme.typography.titleLarge,
      color = if (resolvedMove?.isEnhanced == true) MobiusLightPalette.EnergeticRed else MobiusLightPalette.InkPrimary,
      modifier = Modifier.testTag("move_title_${move.id}"),
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = resolvedMove?.displayDescription ?: move.description,
      style = MaterialTheme.typography.bodyMedium,
      color = MobiusLightPalette.InkSecondary,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Multi-effect scaling breakdown (borderless subtle accent indicator + hairline separation)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      move.effects.forEachIndexed { idx, effect ->
        val attrColor = effect.scalingAttribute?.let { readableAccentOnWhite(it.colorHex) }
          ?: MobiusLightPalette.InkMuted
        val baseMagnitude = CharacterProgressionEngine.computeEffectMagnitude(
          effect = effect,
          attributes = attributes,
          moveUpgradeLevel = moveState.upgradeLevel,
        )
        val bonusPct = resolvedMove?.powerBonusPercent ?: 0
        val magnitude = baseMagnitude * (1f + bonusPct / 100f)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(attrColor.copy(alpha = 0.065f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .width(3.dp)
              .height(28.dp)
              .clip(CircleShape)
              .background(attrColor.copy(alpha = 0.72f)),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${effect.label} · ${effect.effectType.label}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = if (effect.scalingAttribute != null) {
                "Scales with ${effect.scalingAttribute.displayName} (configurable)"
              } else {
                "Fixed effect scaling (configurable)"
              },
              style = MaterialTheme.typography.bodySmall,
              color = attrColor,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = String.format(Locale.US, "%.1f", magnitude),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = attrColor,
          )
        }
        if (idx < move.effects.lastIndex) {
          Spacer(modifier = Modifier.height(1.dp))
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    HorizontalDivider(color = slotAccent.copy(alpha = 0.16f), thickness = 1.dp)
    Spacer(modifier = Modifier.height(12.dp))

    // Upgrade cost + independent upgrade action (borderless tonal button)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        val costSummary = buildList {
          matCosts.forEach { (matId, req) ->
            val label = materialsById[matId]?.shortLabel ?: matId
            val owned = materialInventory[matId] ?: 0
            add("$label $owned/$req")
          }
          if (ringCost > 0) add("$ringCost Rings")
        }.joinToString(" · ")
        Text(
          text = if (atCap) {
            "Configured cap reached"
          } else {
            "Upgrade cost (TBD): $costSummary"
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (canAfford || atCap) MobiusLightPalette.InkSecondary else MobiusLightPalette.EnergeticRed,
        )
        Text(
          text = "Independent of character level",
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.InkMuted,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Button(
        onClick = onUpgradeMove,
        enabled = !atCap,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (canAfford) slotAccent else MobiusLightPalette.InkMuted.copy(alpha = 0.65f),
          contentColor = MobiusLightPalette.PureWhite,
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("upgrade_move_${move.slot.name.lowercase()}"),
      ) {
        Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("UPGRADE", style = MaterialTheme.typography.labelSmall)
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Borderless passive expander row (48.dp minimum interactive target)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(
          if (isInBattle) MobiusLightPalette.EnergeticRed.copy(alpha = 0.08f)
          else slotAccent.copy(alpha = 0.08f),
        )
        .clickable { showPassives = !showPassives }
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("toggle_passives_${move.slot.name.lowercase()}"),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isInBattle) {
        Icon(
          Icons.Filled.Lock,
          contentDescription = "Locked in battle",
          tint = MobiusLightPalette.EnergeticRed,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "PASSIVE (${move.passives.size} OPTIONS)",
          style = MaterialTheme.typography.labelSmall,
          color = if (isInBattle) MobiusLightPalette.EnergeticRed else slotAccent,
        )
        Text(
          text = selectedPassive.title,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        if (showPassives) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
        contentDescription = if (showPassives) "Collapse passives" else "Expand passives",
        tint = if (isInBattle) MobiusLightPalette.EnergeticRed else slotAccent,
      )
    }

    AnimatedVisibility(visible = showPassives) {
      Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = if (isInBattle) {
            "Battle active — switching is locked until battle ends."
          } else {
            "Select 1 of 5 unique passives · Free switch · No materials · No cooldown"
          },
          style = MaterialTheme.typography.bodySmall,
          color = if (isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )

        move.passives.forEachIndexed { idx, passive ->
          val isSelected = passive.id == moveState.selectedPassiveId
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .background(
                if (isSelected) slotAccent.copy(alpha = 0.13f)
                else Color.Transparent,
              )
              .clickable(onClick = { onSelectPassive(passive.id) })
              .padding(horizontal = 10.dp, vertical = 10.dp)
              .testTag("passive_${move.slot.name.lowercase()}_$idx"),
          ) {
            // Left vertical accent dot/bar indicates active selection without a box border
            Box(
              modifier = Modifier
                .width(3.5.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(
                  if (isSelected) slotAccent
                  else MobiusLightPalette.SoftDivider,
                ),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = passive.title,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = if (isSelected) slotAccent else MobiusLightPalette.InkPrimary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = passive.compatibilityTag,
                  style = MaterialTheme.typography.labelSmall,
                  color = MobiusLightPalette.InkMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = passive.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MobiusLightPalette.InkSecondary,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isSelected) {
              Icon(
                Icons.Filled.Check,
                contentDescription = "Selected passive",
                tint = slotAccent,
                modifier = Modifier.size(18.dp),
              )
            } else if (isInBattle) {
              Icon(
                Icons.Filled.Lock,
                contentDescription = "Locked",
                tint = MobiusLightPalette.InkMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          if (!isSelected && idx < move.passives.lastIndex) {
            HorizontalDivider(
              color = MobiusLightPalette.SoftDivider.copy(alpha = 0.45f),
              thickness = 0.75.dp,
              modifier = Modifier.padding(start = 24.dp, end = 8.dp),
            )
          }
        }
      }
    }
  }
}
