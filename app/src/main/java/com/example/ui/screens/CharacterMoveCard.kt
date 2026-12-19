package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.CharacterMoveState
import com.example.domain.model.MoveDefinition
import com.example.domain.model.MoveSlot
import com.example.domain.model.UpgradeMaterial
import com.example.domain.progression.CharacterProgressionEngine
import com.example.ui.components.PlaceholderTag
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

/**
 * Displays a single character move (Standard 1, Standard 2, or Ultimate) with:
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
  modifier: Modifier = Modifier,
) {
  var showPassives by remember(move.id) { mutableStateOf(move.slot == MoveSlot.STANDARD_1) }

  val slotAccent = when (move.slot) {
    MoveSlot.STANDARD_1 -> MobiusLightPalette.ElectricBlue
    MoveSlot.STANDARD_2 -> MobiusLightPalette.EmeraldGreen
    MoveSlot.ULTIMATE -> MobiusLightPalette.WarmGold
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

  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 3.dp,
    border = BorderStroke(1.25.dp, slotAccent.copy(alpha = 0.45f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("move_card_${move.slot.name.lowercase()}"),
  ) {
    Column(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(
            listOf(slotAccent.copy(alpha = 0.06f), MobiusLightPalette.PureWhite),
          ),
        )
        .padding(14.dp),
    ) {
      // Header row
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
          PlaceholderTag(
            text = move.slot.shortLabel,
            accent = slotAccent,
            useLightFoundation = true,
          )
          PlaceholderTag(
            text = move.targetCategory.label.uppercase(),
            accent = MobiusLightPalette.InkSecondary,
            useLightFoundation = true,
          )
          PlaceholderTag(
            text = "${move.pointCost} PTS",
            accent = MobiusLightPalette.RichPurple,
            useLightFoundation = true,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        PlaceholderTag(
          text = "MOVE LV.${moveState.upgradeLevel}",
          accent = slotAccent,
          useLightFoundation = true,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = move.name,
        style = MaterialTheme.typography.titleMedium,
        color = MobiusLightPalette.InkPrimary,
      )
      Text(
        text = move.description,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )

      Spacer(modifier = Modifier.height(10.dp))

      // Multi-effect scaling breakdown (not limited to damage)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        move.effects.forEach { effect ->
          val attrColor = effect.scalingAttribute?.let { readableAccentOnWhite(it.colorHex) }
            ?: MobiusLightPalette.InkMuted
          val magnitude = CharacterProgressionEngine.computeEffectMagnitude(
            effect = effect,
            attributes = attributes,
            moveUpgradeLevel = moveState.upgradeLevel,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(attrColor.copy(alpha = 0.08f))
              .border(1.dp, attrColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
              .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${effect.label} · ${effect.effectType.label}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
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
            Text(
              text = String.format("%.1f", magnitude),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = attrColor,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Upgrade cost + independent upgrade action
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
          colors = ButtonDefaults.buttonColors(
            containerColor = if (canAfford) slotAccent else MobiusLightPalette.InkMuted,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("upgrade_move_${move.slot.name.lowercase()}"),
        ) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("UPGRADE", style = MaterialTheme.typography.labelSmall)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Active Passive summary + Expandable 5 Unique Passives selector
      OutlinedButton(
        onClick = { showPassives = !showPassives },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isInBattle) MobiusLightPalette.EnergeticRed.copy(alpha = 0.5f) else slotAccent.copy(alpha = 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(
          containerColor = MobiusLightPalette.PearlSurface,
          contentColor = MobiusLightPalette.InkPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("toggle_passives_${move.slot.name.lowercase()}"),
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
        Text(
          text = "PASSIVE (${move.passives.size} OPTIONS): ${selectedPassive.title}",
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.InkPrimary,
          maxLines = 1,
          modifier = Modifier.weight(1f),
        )
        Icon(
          if (showPassives) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = null,
          tint = slotAccent,
        )
      }

      AnimatedVisibility(visible = showPassives) {
        Column(
          modifier = Modifier.padding(top = 8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = if (isInBattle) {
              "Battle active — switching is locked until battle ends."
            } else {
              "Select 1 of 5 unique passives · Free switch · No materials · No cooldown"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
          )
          move.passives.forEachIndexed { idx, passive ->
            val isSelected = passive.id == moveState.selectedPassiveId
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                  if (isSelected) slotAccent.copy(alpha = 0.14f) else MobiusLightPalette.PureWhite,
                )
                .border(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) slotAccent else MobiusLightPalette.SoftDivider,
                  shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = { onSelectPassive(passive.id) })
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("passive_${move.slot.name.lowercase()}_$idx"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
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
            }
          }
        }
      }
    }
  }
}
