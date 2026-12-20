package com.example.ui.idle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.animation.IdleShowcaseAssetRegistry
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleAssignmentStatus
import com.example.domain.model.IdleComputedOutput
import com.example.domain.model.IdleOperationRegion
import com.example.domain.model.IdleProductionCategory
import com.example.domain.progression.IdleOperationsCatalog
import com.example.domain.progression.IdleOperationsEngine
import com.example.ui.components.ChaosShardIcon
import com.example.ui.components.GoldRingIcon
import com.example.ui.theme.MobiusLightPalette

/**
 * Top collection summary card showing aggregate pending Coins, Chaos Shards,
 * 7-color Essence totals, worker utilization, and single-tap CLAIM ALL.
 */
@Composable
fun IdleCollectionSummaryCard(
  outputs: List<IdleComputedOutput>,
  totalUnlockedCount: Int,
  lockedCount: Int,
  onClaimAll: () -> Unit,
  recentCollectionNotice: String? = null,
  modifier: Modifier = Modifier,
) {
  val assignedCount = outputs.count { it.region != null }
  val totalPendingCoins = outputs.sumOf { it.uncollectedRings }
  val totalPendingShards = outputs.sumOf { it.uncollectedShards }
  val essenceBreakdown = remember(outputs) {
    outputs
      .filter { it.uncollectedEssence > 0 }
      .groupBy { it.essenceColor }
      .mapValues { (_, list) -> list.sumOf { it.uncollectedEssence } }
  }
  val hasAnyRewards = totalPendingCoins > 0 || totalPendingShards > 0 || essenceBreakdown.isNotEmpty()

  Surface(
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 4.dp,
    border = BorderStroke(1.2.dp, MobiusLightPalette.ElectricBlue.copy(alpha = 0.28f)),
    color = MobiusLightPalette.PureWhite,
    modifier = modifier
      .fillMaxWidth()
      .testTag("idle_collection_summary_card"),
  ) {
    Column(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(
            listOf(
              MobiusLightPalette.PureWhite,
              Color(0xFFF1F7FF),
              Color(0xFFECFBF4),
            ),
          ),
        )
        .padding(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "IDLE OPERATIONS",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.ElectricBlue,
          )
          Text(
            text = "$assignedCount / $totalUnlockedCount Heroes Active",
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (lockedCount > 0) {
              "Offline cap 8h · $lockedCount locked slot(s) expandable"
            } else {
              "All unlocked heroes ready · Offline cap 8h"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = onClaimAll,
          enabled = hasAnyRewards,
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.VividGold,
            contentColor = MobiusLightPalette.InkPrimary,
          ),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("idle_claim_all_button"),
        ) {
          Text("CLAIM ALL", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SummaryYieldChip(
          label = "+$totalPendingCoins Coins",
          accent = MobiusLightPalette.WarmGold,
          icon = { GoldRingIcon(Modifier.size(14.dp)) },
        )
        SummaryYieldChip(
          label = "+$totalPendingShards Shards",
          accent = MobiusLightPalette.EmeraldGreen,
          icon = { ChaosShardIcon(Modifier.size(14.dp)) },
        )
        if (essenceBreakdown.isEmpty()) {
          SummaryYieldChip(
            label = "0 Essence Pending",
            accent = MobiusLightPalette.InkMuted,
          )
        } else {
          essenceBreakdown.forEach { (color, qty) ->
            SummaryYieldChip(
              label = "+$qty ${color.shortLabel} Essence",
              accent = Color(color.accentColorHex),
              icon = { ChaosEssenceGemIcon(color = color, modifier = Modifier.size(14.dp)) },
            )
          }
        }
      }

      if (!recentCollectionNotice.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MobiusLightPalette.EmeraldGreen.copy(alpha = 0.12f))
            .border(1.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("idle_collection_feedback_pill"),
        ) {
          Text(
            text = recentCollectionNotice,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MobiusLightPalette.InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun SummaryYieldChip(
  label: String,
  accent: Color,
  icon: (@Composable () -> Unit)? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(accent.copy(alpha = 0.12f))
      .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
      .padding(horizontal = 10.dp, vertical = 5.dp),
  ) {
    if (icon != null) {
      icon()
    } else {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(accent),
      )
    }
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = MobiusLightPalette.InkPrimary,
      maxLines = 1,
    )
  }
}

/**
 * Hybrid Idle Banner Character Showcase Card:
 * - Collapsed State: Prominent static character showcase art, subtle environmental particles,
 *   character name/identity, current operation sector, status badge, pending Coins/Shards/Essence,
 *   Essence color pill, quick Collect / Assign controls, and >= 48.dp Expand toggle.
 * - Expanded State: Large multi-layer animated character showcase with environmental art & lighting,
 *   smooth looping character pixel-art animation, structured Production Information
 *   (Character Identity, Production, Accumulated Rewards, Actions), and >= 48.dp Collapse toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdleCharacterBannerCard(
  character: HeroCharacter,
  output: IdleComputedOutput,
  assignment: IdleAssignmentState?,
  environment: EnvironmentBackdrop,
  equippedAura: EmeraldAuraSpec?,
  isExpanded: Boolean,
  isScreenVisible: Boolean = true,
  onToggleExpand: () -> Unit,
  onOpenAssignSheet: () -> Unit,
  onCollect: () -> Unit,
  onLevelUp: () -> Unit,
  onUnassign: () -> Unit = {},
  onOpenProgression: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val theme = remember(character.id, character.displayName, character.archetype) {
    CharacterIdleBannerThemes.resolve(character)
  }
  val showcaseSpec = remember(character.id) {
    IdleShowcaseAssetRegistry.resolve(character.id)
  }
  val essenceUiColor = Color(output.essenceColor.accentColorHex)
  val isAssigned = output.region != null
  val shape = RoundedCornerShape(theme.cornerCutDp.dp)
  val activeEnvId = output.region?.linkedEnvironmentId ?: assignment?.environmentId ?: environment.id

  Surface(
    shape = shape,
    shadowElevation = when {
      isExpanded && theme.isDarkSurface -> 10.dp
      isExpanded -> 7.dp
      theme.isDarkSurface -> 6.dp
      else -> 4.dp
    },
    border = BorderStroke(
      width = if (isExpanded || output.status == IdleAssignmentStatus.MAXED_CAP) 2.dp else 1.4.dp,
      color = when {
        output.status == IdleAssignmentStatus.MAXED_CAP -> theme.borderSecondary
        isExpanded -> theme.borderPrimary
        else -> theme.borderPrimary.copy(alpha = 0.65f)
      },
    ),
    color = theme.backgroundMid,
    modifier = modifier
      .fillMaxWidth()
      .animateContentSize(animationSpec = tween(durationMillis = 220))
      .testTag("idle_banner_${character.id}")
      .semantics {
        contentDescription = "${character.displayName} idle showcase banner, ${output.status.label}, ${if (isExpanded) "expanded" else "collapsed"}"
      },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(theme.backgroundStart, theme.backgroundMid, theme.backgroundEnd),
          ),
        ),
    ) {
      if (!isExpanded) {
        // ============================================================
        // COLLAPSED STATE — STATIC CHARACTER SHOWCASE
        // ============================================================
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Left: Prominent static character showcase stage
            IdleShowcaseArtworkView(
              character = character,
              theme = theme,
              essenceColor = output.essenceColor,
              environmentId = activeEnvId,
              equippedAura = equippedAura,
              isAssigned = isAssigned,
              isExpanded = false,
              isScreenVisible = isScreenVisible,
              stageHeight = 114.dp,
              spriteSize = 98.dp,
              modifier = Modifier
                .width(106.dp)
                .clickable(onClick = onToggleExpand),
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Right: Identity, sector, status, Essence color & pending rewards
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = theme.bannerTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = theme.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${theme.motifLabel} · LV.${character.level}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = theme.metricLabelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = onToggleExpand,
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("idle_expand_${character.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = "Expand ${character.displayName} showcase",
                    tint = theme.borderPrimary,
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                BannerStatusBadge(
                  status = output.status,
                  theme = theme,
                  modifier = Modifier.testTag("idle_status_${character.id}"),
                )
                BannerMicroTag(
                  text = output.region?.title ?: "Standby",
                  fill = theme.borderPrimary.copy(alpha = 0.12f),
                  border = theme.borderPrimary.copy(alpha = 0.42f),
                  textColor = theme.titleColor,
                )
                BannerMicroTag(
                  text = "${output.essenceColor.shortLabel} Essence",
                  fill = essenceUiColor.copy(alpha = 0.18f),
                  border = essenceUiColor.copy(alpha = 0.65f),
                  textColor = theme.titleColor,
                  leadingIcon = {
                    ChaosEssenceGemIcon(color = output.essenceColor, modifier = Modifier.size(11.dp))
                  },
                )
              }

              LinearProgressIndicator(
                progress = { output.progressFraction },
                color = if (output.status == IdleAssignmentStatus.MAXED_CAP) theme.borderSecondary else theme.borderPrimary,
                trackColor = theme.trackColor,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(3.dp)),
              )

              // Pending Coins, Shards, and Essence summary row
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                RewardValueChip(
                  valueText = "${output.uncollectedRings} Coins",
                  textColor = theme.titleColor,
                  icon = { GoldRingIcon(Modifier.size(14.dp)) },
                )
                RewardValueChip(
                  valueText = "${output.uncollectedShards} Shards",
                  textColor = theme.titleColor,
                  icon = { ChaosShardIcon(Modifier.size(14.dp)) },
                )
                RewardValueChip(
                  valueText = "${output.uncollectedEssence} ${output.essenceColor.shortLabel}",
                  textColor = theme.titleColor,
                  icon = { ChaosEssenceGemIcon(color = output.essenceColor, modifier = Modifier.size(14.dp)) },
                )
              }
            }
          }

          // Compact collapsed quick-action bar (>= 48.dp touch targets)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onOpenAssignSheet,
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (theme.isDarkSurface) Color(0xFF1F2432) else MobiusLightPalette.PureWhite,
                contentColor = theme.titleColor,
              ),
              border = BorderStroke(1.dp, theme.borderPrimary.copy(alpha = 0.7f)),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("idle_assign_${character.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Assign idle operation for ${character.displayName}",
                modifier = Modifier.size(16.dp),
                tint = theme.borderPrimary,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (isAssigned) "SECTOR" else "ASSIGN",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Button(
              onClick = onCollect,
              enabled = output.hasCollectableRewards,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = theme.actionPrimaryBg,
                contentColor = theme.actionPrimaryText,
              ),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("idle_claim_${character.id}"),
            ) {
              Text(
                text = if (output.status == IdleAssignmentStatus.MAXED_CAP) "COLLECT CAP" else "COLLECT",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      } else {
        // ============================================================
        // EXPANDED STATE — ANIMATED SHOWCASE + PRODUCTION MANAGEMENT
        // ============================================================
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // 1. Large Animated Hero Showcase Composition
          Box(modifier = Modifier.fillMaxWidth()) {
            IdleShowcaseArtworkView(
              character = character,
              theme = theme,
              essenceColor = output.essenceColor,
              environmentId = activeEnvId,
              equippedAura = equippedAura,
              isAssigned = isAssigned,
              isExpanded = true,
              isScreenVisible = isScreenVisible,
              stageHeight = 186.dp,
              spriteSize = 152.dp,
              modifier = Modifier.fillMaxWidth(),
            )

            // Top-left showcase motif & honest art readiness badge
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            ) {
              BannerMicroTag(
                text = theme.motifLabel,
                fill = if (theme.isDarkSurface) Color(0xCC11151E) else Color(0xE6FFFFFF),
                border = theme.borderPrimary.copy(alpha = 0.7f),
                textColor = theme.titleColor,
              )
              if (!showcaseSpec.isProductionArtwork) {
                BannerMicroTag(
                  text = "ARTWORK PENDING",
                  fill = Color(0xE6FFF3CD),
                  border = Color(0xFFD97706),
                  textColor = Color(0xFF78350F),
                )
              }
            }

            // Top-right >= 48.dp Collapse button
            IconButton(
              onClick = onToggleExpand,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(if (theme.isDarkSurface) Color(0xCC161B26) else Color(0xEBFFFFFF))
                .testTag("idle_collapse_${character.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.ExpandLess,
                contentDescription = "Collapse ${character.displayName} showcase",
                tint = theme.borderPrimary,
              )
            }

            // Bottom-left level & Essence color badge overlay
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
            ) {
              BannerMicroTag(
                text = "LV.${character.level}",
                fill = if (theme.isDarkSurface) Color(0xCC11151E) else Color(0xEBFFFFFF),
                border = theme.borderPrimary,
                textColor = theme.titleColor,
              )
              BannerMicroTag(
                text = "${output.essenceColor.shortLabel} Essence",
                fill = if (theme.isDarkSurface) Color(0xCC11151E) else Color(0xEBFFFFFF),
                border = essenceUiColor,
                textColor = theme.titleColor,
                leadingIcon = {
                  ChaosEssenceGemIcon(color = output.essenceColor, modifier = Modifier.size(12.dp))
                },
              )
            }
          }

          // 2. Character Identity Section
          ExpandedInfoSection(
            title = "CHARACTER IDENTITY",
            theme = theme,
            modifier = Modifier.testTag("idle_section_identity_${character.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = theme.bannerTitle,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = theme.titleColor,
                )
                val affinityLabel = if (!character.affinity.isPending && character.affinity.preferredEssenceColor != null) {
                  "Affinity: ${character.affinity.preferredEssenceColor.colorName} Emerald"
                } else {
                  "Affinity: Pending Finalization"
                }
                val assignmentLabel = output.region?.let { "Assigned: ${it.title}" } ?: "Current Assignment: Unassigned"
                Text(
                  text = "$affinityLabel · $assignmentLabel",
                  style = MaterialTheme.typography.bodySmall,
                  color = theme.subtitleColor,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              BannerStatusBadge(
                status = output.status,
                theme = theme,
                modifier = Modifier.testTag("idle_status_${character.id}"),
              )
            }
          }

          // 3. Production Section
          ExpandedInfoSection(
            title = "PRODUCTION",
            theme = theme,
            modifier = Modifier.testTag("idle_section_production_${character.id}"),
          ) {
            val profile = remember(character.id) { IdleOperationsCatalog.profileFor(character.id) }
            val sectorTypeLabel = when {
              output.region == null -> "Standby · Select an approved sector"
              output.region.isAbstractOperation -> "${output.region.title} · Abstract Survey"
              else -> "${output.region.title} · Playable World Sector"
            }
            Text(
              text = "${assignment?.category?.label ?: "Standby"} · $sectorTypeLabel",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = theme.titleColor,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              HourlyRateBadge(
                label = "+${output.ringsPerHour}/h Coins",
                theme = theme,
                icon = { GoldRingIcon(Modifier.size(14.dp)) },
              )
              HourlyRateBadge(
                label = "+${output.shardsPerHour}/h Shards",
                theme = theme,
                icon = { ChaosShardIcon(Modifier.size(14.dp)) },
              )
              HourlyRateBadge(
                label = "+${"%.2f".format(output.essencePerHour)}/h ${output.essenceColor.shortLabel}",
                theme = theme,
                icon = { ChaosEssenceGemIcon(color = output.essenceColor, modifier = Modifier.size(14.dp)) },
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val bonusLine = buildList {
              if (output.isAffinityBoostActive) add("Affinity +25% Essence")
              if (output.isSpecialtyBoostActive) add("Specialty Active")
            }.joinToString(" · ")
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = theme.borderSecondary,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (bonusLine.isNotEmpty()) "$bonusLine · ${profile.specialtyLabel}" else profile.modifierNote,
                style = MaterialTheme.typography.labelSmall,
                color = theme.subtitleColor,
              )
            }
          }

          // 4. Accumulated Rewards Section
          ExpandedInfoSection(
            title = "ACCUMULATED REWARDS",
            theme = theme,
            modifier = Modifier.testTag("idle_section_rewards_${character.id}"),
          ) {
            val elapsedHours = output.elapsedMillis / 3_600_000.0
            val maxHours = (IdleOperationsCatalog.balanceConfig.maxAccumulationWindowMillis / 3_600_000L).toInt()
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (output.status == IdleAssignmentStatus.MAXED_CAP) {
                  "Storage Full (${maxHours}h / ${maxHours}h Max Cap)"
                } else {
                  "Accrued ${"%.1f".format(elapsedHours)}h / ${maxHours}h Cap"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (output.status == IdleAssignmentStatus.MAXED_CAP) theme.borderSecondary else theme.metricLabelColor,
              )
              Text(
                text = "${(output.progressFraction * 100f).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = theme.titleColor,
              )
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
              progress = { output.progressFraction },
              color = if (output.status == IdleAssignmentStatus.MAXED_CAP) theme.borderSecondary else theme.borderPrimary,
              trackColor = theme.trackColor,
              modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              RewardValueChip(
                valueText = "${output.uncollectedRings} Coins",
                textColor = theme.titleColor,
                icon = { GoldRingIcon(Modifier.size(16.dp)) },
              )
              RewardValueChip(
                valueText = "${output.uncollectedShards} Shards",
                textColor = theme.titleColor,
                icon = { ChaosShardIcon(Modifier.size(16.dp)) },
              )
              RewardValueChip(
                valueText = "${output.uncollectedEssence} ${output.essenceColor.colorName} Essence",
                textColor = theme.titleColor,
                icon = { ChaosEssenceGemIcon(color = output.essenceColor, modifier = Modifier.size(16.dp)) },
              )
            }
          }

          // 5. Actions Section (>= 48.dp touch targets throughout)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("idle_section_actions_${character.id}"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = onCollect,
                enabled = output.hasCollectableRewards,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = theme.actionPrimaryBg,
                  contentColor = theme.actionPrimaryText,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("idle_claim_${character.id}"),
              ) {
                Text(
                  text = if (output.status == IdleAssignmentStatus.MAXED_CAP) "COLLECT CAP" else "COLLECT",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                )
              }

              OutlinedButton(
                onClick = onOpenAssignSheet,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = if (theme.isDarkSurface) Color(0xFF1F2432) else MobiusLightPalette.PureWhite,
                  contentColor = theme.titleColor,
                ),
                border = BorderStroke(1.2.dp, theme.borderPrimary.copy(alpha = 0.78f)),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("idle_assign_${character.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = "Assign or change sector for ${character.displayName}",
                  modifier = Modifier.size(16.dp),
                  tint = theme.borderPrimary,
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = if (isAssigned) "CHANGE SECTOR" else "ASSIGN",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = onLevelUp,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = if (theme.isDarkSurface) Color(0xFF1F2432) else MobiusLightPalette.PureWhite,
                  contentColor = theme.titleColor,
                ),
                border = BorderStroke(1.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.75f)),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("idle_level_up_${character.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.ArrowUpward,
                  contentDescription = "Level up ${character.displayName}",
                  modifier = Modifier.size(16.dp),
                  tint = MobiusLightPalette.EmeraldGreen,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "LEVEL UP",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                )
              }

              OutlinedButton(
                onClick = onUnassign,
                enabled = isAssigned,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = if (theme.isDarkSurface) Color(0xFF1F2432) else MobiusLightPalette.PureWhite,
                  contentColor = if (isAssigned) MobiusLightPalette.EnergeticRed else theme.subtitleColor,
                ),
                border = BorderStroke(
                  1.dp,
                  if (isAssigned) MobiusLightPalette.EnergeticRed.copy(alpha = 0.75f)
                  else theme.borderPrimary.copy(alpha = 0.25f),
                ),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("idle_banner_unassign_${character.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Unassign ${character.displayName}",
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "UNASSIGN",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                )
              }

              OutlinedButton(
                onClick = onOpenProgression,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = if (theme.isDarkSurface) Color(0xFF1F2432) else MobiusLightPalette.PureWhite,
                  contentColor = theme.titleColor,
                ),
                border = BorderStroke(1.dp, theme.borderPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("idle_hero_details_${character.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Info,
                  contentDescription = "Open ${character.displayName} progression details",
                  modifier = Modifier.size(18.dp),
                  tint = theme.borderPrimary,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ExpandedInfoSection(
  title: String,
  theme: CharacterIdleBannerTheme,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(if (theme.isDarkSurface) Color(0xAA131722) else Color(0xD9FFFFFF))
      .border(1.dp, theme.borderPrimary.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
      .padding(11.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = theme.metricLabelColor,
    )
    Spacer(modifier = Modifier.height(5.dp))
    content()
  }
}

@Composable
private fun HourlyRateBadge(
  label: String,
  theme: CharacterIdleBannerTheme,
  icon: @Composable () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .clip(RoundedCornerShape(9.dp))
      .background(theme.borderPrimary.copy(alpha = 0.10f))
      .border(1.dp, theme.borderPrimary.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    icon()
    Spacer(modifier = Modifier.width(5.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = theme.titleColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun RewardValueChip(
  valueText: String,
  textColor: Color,
  icon: @Composable () -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    icon()
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = valueText,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = textColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun BannerStatusBadge(
  status: IdleAssignmentStatus,
  theme: CharacterIdleBannerTheme,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) = when (status) {
    IdleAssignmentStatus.UNASSIGNED ->
      theme.subtitleColor.copy(alpha = 0.16f) to theme.titleColor
    IdleAssignmentStatus.PRODUCING ->
      MobiusLightPalette.ElectricBlue.copy(alpha = 0.18f) to theme.titleColor
    IdleAssignmentStatus.READY_TO_COLLECT ->
      theme.badgeFill to theme.badgeText
    IdleAssignmentStatus.MAXED_CAP ->
      theme.borderSecondary to Color(0xFF0E131D)
  }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .padding(horizontal = 7.dp, vertical = 3.dp),
  ) {
    Text(
      text = status.label.uppercase(),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = fg,
      maxLines = 1,
    )
  }
}

@Composable
private fun BannerMicroTag(
  text: String,
  fill: Color,
  border: Color,
  textColor: Color,
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .clip(RoundedCornerShape(7.dp))
      .background(fill)
      .border(1.dp, border, RoundedCornerShape(7.dp))
      .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    if (leadingIcon != null) {
      leadingIcon()
      Spacer(modifier = Modifier.width(4.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = textColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Interactive ModalBottomSheet enabling players to inspect approved operational sectors
 * (explicitly distinguishing playable World Map zones vs abstract surveys), select production
 * category & target Chaos Emerald Essence color, inspect live hourly output BEFORE confirmation,
 * and assign or unassign without losing accrued rewards.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdleAssignmentBottomSheet(
  character: HeroCharacter,
  currentAssignment: IdleAssignmentState?,
  regions: List<IdleOperationRegion>,
  equippedItem: HeldEquipmentItem? = null,
  onDismiss: () -> Unit,
  onConfirmAssign: (regionId: String, category: IdleProductionCategory, essenceColor: ChaosEmeraldColor) -> Unit,
  onUnassign: () -> Unit,
) {
  val approvedRegions = remember(regions) {
    regions.filter { IdleOperationsCatalog.isApprovedOperationRegion(it.id) }
  }
  val profile = remember(character.id) { IdleOperationsCatalog.profileFor(character.id) }
  var selectedRegionId by remember(character.id, currentAssignment?.regionId) {
    mutableStateOf(
      currentAssignment?.regionId?.takeIf { id -> approvedRegions.any { it.id == id } }
        ?: profile.defaultRegionId.takeIf { id -> approvedRegions.any { it.id == id } }
        ?: approvedRegions.first().id,
    )
  }
  val activeRegion = approvedRegions.firstOrNull { it.id == selectedRegionId } ?: approvedRegions.first()
  var selectedCategory by remember(character.id, currentAssignment?.category) {
    mutableStateOf(currentAssignment?.category ?: profile.specialtyCategory)
  }
  var selectedColor by remember(character.id, currentAssignment?.assignedEssenceColor, selectedRegionId) {
    val initial = currentAssignment?.assignedEssenceColor
    mutableStateOf(
      if (initial != null && activeRegion.supportsEssenceColor(initial)) initial
      else activeRegion.primaryEssenceColor,
    )
  }

  // Live pre-confirmation hourly yield calculation using the canonical IdleOperationsEngine
  val previewOutput = remember(
    character,
    activeRegion.id,
    selectedCategory,
    selectedColor,
    equippedItem?.id,
  ) {
    val previewAssignment = IdleAssignmentState(
      characterId = character.id,
      regionId = activeRegion.id,
      environmentId = activeRegion.linkedEnvironmentId,
      category = selectedCategory,
      assignedEssenceColor = selectedColor,
      startedAtMillis = 1_000_000L,
      lastCollectedAtMillis = 1_000_000L,
    )
    IdleOperationsEngine.evaluateProduction(
      assignment = previewAssignment,
      character = character,
      nowMillis = 1_000_000L + 3_600_000L,
      equippedItem = equippedItem,
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MobiusLightPalette.PearlSurface,
    contentColor = MobiusLightPalette.InkPrimary,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
      Text(
        text = "Assign Idle Operation",
        style = MaterialTheme.typography.headlineMedium,
        color = MobiusLightPalette.InkPrimary,
      )
      val affinityNote = if (!character.affinity.isPending && character.affinity.preferredEssenceColor != null) {
        "${character.affinity.preferredEssenceColor.colorName} Affinity (+25% Essence)"
      } else {
        "Affinity Pending"
      }
      Text(
        text = "${character.displayName.substringBefore("[").trim()} · ${profile.specialtyLabel} · $affinityNote",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )
      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text = "1. APPROVED OPERATION SECTOR",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MobiusLightPalette.ElectricBlue,
      )
      Spacer(modifier = Modifier.height(6.dp))

      approvedRegions.forEach { region ->
        val isSelected = region.id == activeRegion.id
        val primaryUiColor = Color(region.primaryEssenceColor.accentColorHex)
        Surface(
          onClick = {
            selectedRegionId = region.id
            if (!region.supportsEssenceColor(selectedColor)) {
              selectedColor = region.primaryEssenceColor
            }
          },
          shape = RoundedCornerShape(14.dp),
          color = if (isSelected) primaryUiColor.copy(alpha = 0.12f) else MobiusLightPalette.PureWhite,
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) primaryUiColor else MobiusLightPalette.SoftDivider,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("idle_sheet_region_${region.id}"),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = region.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = MobiusLightPalette.InkPrimary,
                  modifier = Modifier.weight(1f, fill = false),
                )
                BannerMicroTag(
                  text = if (region.isAbstractOperation) "ABSTRACT SURVEY" else "PLAYABLE ZONE",
                  fill = if (region.isAbstractOperation) Color(0xFFFFF4E5) else Color(0xFFE7FBF2),
                  border = if (region.isAbstractOperation) Color(0xFFD97706) else MobiusLightPalette.EmeraldGreen,
                  textColor = MobiusLightPalette.InkPrimary,
                )
              }
              Text(
                text = region.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MobiusLightPalette.InkSecondary,
              )
              Text(
                text = "Essence: ${region.supportedEssenceColors.joinToString(" / ") { it.colorName }} · ${region.defaultDurationHours}h cycle",
                style = MaterialTheme.typography.labelSmall,
                color = MobiusLightPalette.InkMuted,
              )
            }
            if (isSelected) {
              Spacer(modifier = Modifier.width(6.dp))
              Icon(Icons.Filled.Check, contentDescription = "Selected sector", tint = primaryUiColor)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "2. PRODUCTION FOCUS",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MobiusLightPalette.ElectricBlue,
      )
      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IdleProductionCategory.entries.forEach { cat ->
          val selected = selectedCategory == cat
          val isSpecialty = profile.specialtyCategory == cat
          Surface(
            onClick = { selectedCategory = cat },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) MobiusLightPalette.ElectricBlue else MobiusLightPalette.PureWhite,
            border = BorderStroke(
              width = 1.dp,
              color = if (selected) MobiusLightPalette.ElectricBlue else MobiusLightPalette.SoftDivider,
            ),
            modifier = Modifier
              .height(48.dp)
              .testTag("idle_sheet_category_${cat.name}"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 12.dp),
            ) {
              Text(
                text = if (isSpecialty) "${cat.label} ★" else cat.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MobiusLightPalette.PureWhite else MobiusLightPalette.InkPrimary,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "3. CHAOS EMERALD ESSENCE HARVEST",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MobiusLightPalette.ElectricBlue,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        activeRegion.supportedEssenceColors.forEach { color ->
          val selected = selectedColor == color
          val isAffinity = !character.affinity.isPending && character.affinity.preferredEssenceColor == color
          val uiColor = Color(color.accentColorHex)
          Surface(
            onClick = { selectedColor = color },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) uiColor.copy(alpha = 0.18f) else MobiusLightPalette.PureWhite,
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) uiColor else MobiusLightPalette.SoftDivider,
            ),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("idle_sheet_essence_${color.name.lowercase()}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 8.dp),
            ) {
              ChaosEssenceGemIcon(color = color, modifier = Modifier.size(13.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (isAffinity) "${color.colorName} (Affinity)" else color.colorName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MobiusLightPalette.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      // 4. Live Expected Production Preview (before confirming)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MobiusLightPalette.PureWhite,
        border = BorderStroke(1.2.dp, MobiusLightPalette.ElectricBlue.copy(alpha = 0.35f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("idle_assignment_preview_card"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "EXPECTED HOURLY PRODUCTION PREVIEW",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.ElectricBlue,
          )
          if (!character.isUnlocked) {
            Text(
              text = "Character is locked and cannot be assigned until unlocked.",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.EnergeticRed,
            )
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              RewardValueChip(
                valueText = "+${previewOutput.ringsPerHour}/h Coins",
                textColor = MobiusLightPalette.InkPrimary,
                icon = { GoldRingIcon(Modifier.size(15.dp)) },
              )
              RewardValueChip(
                valueText = "+${previewOutput.shardsPerHour}/h Shards",
                textColor = MobiusLightPalette.InkPrimary,
                icon = { ChaosShardIcon(Modifier.size(15.dp)) },
              )
              RewardValueChip(
                valueText = "+${"%.2f".format(previewOutput.essencePerHour)}/h ${selectedColor.shortLabel} Essence",
                textColor = MobiusLightPalette.InkPrimary,
                icon = { ChaosEssenceGemIcon(color = selectedColor, modifier = Modifier.size(15.dp)) },
              )
            }
            val modifiersText = buildList {
              if (previewOutput.isSpecialtyBoostActive) add("Specialty Active")
              if (previewOutput.isAffinityBoostActive) add("Affinity +25% Essence")
              if (isEmpty()) add("Standard Sector Rates")
            }.joinToString(" · ")
            Text(
              text = "$modifiersText · 8h max offline storage",
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (currentAssignment?.isAssigned == true) {
          OutlinedButton(
            onClick = {
              onUnassign()
              onDismiss()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MobiusLightPalette.EnergeticRed),
            modifier = Modifier
              .height(48.dp)
              .testTag("idle_unassign_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "Unassign character", tint = MobiusLightPalette.EnergeticRed)
            Spacer(modifier = Modifier.width(4.dp))
            Text("UNASSIGN", style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.EnergeticRed)
          }
        }
        Button(
          onClick = {
            onConfirmAssign(activeRegion.id, selectedCategory, selectedColor)
            onDismiss()
          },
          enabled = character.isUnlocked,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.ElectricBlue,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("idle_confirm_assign_button"),
        ) {
          Text("CONFIRM ASSIGNMENT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        }
      }
      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}
