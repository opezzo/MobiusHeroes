package com.example.ui.idle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.HeroCharacter
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.ShopListing
import com.example.domain.model.ShopSectionCategory
import com.example.domain.progression.EquipmentEngine
import com.example.domain.shop.ShopTransactionEngine
import com.example.ui.components.ChaosShardIcon
import com.example.ui.components.GoldRingIcon
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.PhysicalChaosEmeraldIcon
import com.example.ui.components.PlaceholderTag
import com.example.ui.components.formatHudBalance
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite

private enum class ShopFilterTab(val label: String, val tagSuffix: String, val section: ShopSectionCategory?) {
  ALL("All", "all", null),
  SUPPLIES("Supplies", "supplies", ShopSectionCategory.SUPPLIES),
  ESSENCE("Essence", "essence", ShopSectionCategory.CHAOS_ESSENCE),
  HELD_EQUIPMENT("Equipment", "held_equipment", ShopSectionCategory.HELD_EQUIPMENT),
  PHYSICAL_EMERALDS("Emeralds", "physical_emeralds", ShopSectionCategory.PHYSICAL_EMERALDS),
  FUTURE("Future", "future", ShopSectionCategory.FUTURE_OFFERS),
}

private data class PendingShopConfirmation(
  val listing: ShopListing,
  val transactionToken: String,
)

/**
 * Phase 6D Redesigned Gameplay-Funded Shop:
 * Supports Coins, Shards, and Chaos Emerald Essence across Supplies, Essence,
 * Held Equipment, Physical Chaos Emeralds, and read-only Future Offers with zero MTX.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RedesignedShopSection(
  state: MobiusUiState,
  onPurchaseWithToken: (listingId: String, transactionToken: String?) -> Unit,
  onEquipHeldItem: (characterId: String, itemId: String) -> Unit,
  onClaimMissionReward: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedFilter by remember { mutableStateOf(ShopFilterTab.ALL) }
  var pendingConfirmation by remember { mutableStateOf<PendingShopConfirmation?>(null) }
  var confirmNonce by remember { mutableIntStateOf(0) }
  var equipTargetItem by remember { mutableStateOf<HeldEquipmentItem?>(null) }

  val filteredSections = remember(state.shopListings, selectedFilter) {
    val sectionsToShow = selectedFilter.section?.let { listOf(it) } ?: ShopSectionCategory.entries
    sectionsToShow.mapNotNull { sec ->
      val items = state.shopListings.filter { it.section == sec }
      if (items.isEmpty()) null else sec to items
    }
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = modifier
      .fillMaxSize()
      .testTag("shop_list_container"),
  ) {
    item(key = "shop_zero_mtx_header") {
      ShopHeaderAndEssenceCard(state = state)
    }

    item(key = "shop_category_filter_bar") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ShopFilterTab.entries.forEach { tab ->
          val selected = selectedFilter == tab
          FilterChip(
            selected = selected,
            onClick = { selectedFilter = tab },
            label = {
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MobiusLightPalette.ElectricBlue.copy(alpha = 0.14f),
              selectedLabelColor = MobiusLightPalette.ElectricBlue,
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("shop_category_${tab.tagSuffix}"),
          )
        }
      }
    }

    filteredSections.forEach { (section, listings) ->
      item(key = "section_header_${section.name}") {
        ShopSectionBanner(section = section, count = listings.size)
      }
      items(listings, key = { it.id }) { listing ->
        val balance = ShopTransactionEngine.availableBalanceFor(listing, state.wallet, state.essenceInventory)
        val heldItem = listing.rewardHeldItemId?.let { state.heldItemById(it) }
        val currentHolderNames = if (heldItem != null) {
          EquipmentEngine.charactersHoldingItem(heldItem.id, state.equippedItemByCharacter)
            .mapNotNull { state.characterById(it)?.codeLabel }
        } else {
          emptyList()
        }
        val unlockHero = listing.unlockCharacterId?.let { state.characterById(it) }

        RedesignedShopItemCard(
          listing = listing,
          availableBalance = balance,
          heldItem = heldItem,
          holderLabels = currentHolderNames,
          unlockHero = unlockHero,
          onBuyClick = {
            confirmNonce += 1
            pendingConfirmation = PendingShopConfirmation(
              listing = listing,
              transactionToken = "shop_tx_${listing.id}_${confirmNonce}",
            )
          },
          onQuickEquipClick = if (heldItem != null && listing.isPurchased) {
            { equipTargetItem = heldItem }
          } else {
            null
          },
        )
      }
    }

    if (state.upgradeMaterials.isNotEmpty()) {
      item(key = "shop_material_inventory") {
        Surface(
          color = MobiusLightPalette.PureWhite,
          shape = RoundedCornerShape(18.dp),
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, MobiusLightPalette.SkyBlue.copy(alpha = 0.45f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_material_inventory_card"),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "MOVE UPGRADE MATERIAL INVENTORY",
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.ElectricBlue,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              state.upgradeMaterials.forEach { mat ->
                val qty = state.materialInventory[mat.id] ?: 0
                val mColor = readableAccentOnWhite(mat.accentColorHex)
                Column(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(mColor.copy(alpha = 0.10f))
                    .border(1.dp, mColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Text(mat.shortLabel, style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.InkSecondary)
                  Text("×$qty", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = mColor)
                }
              }
            }
          }
        }
      }
    }

    if (state.missionRewardBundles.isNotEmpty()) {
      item(key = "shop_mission_rewards_title") {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "MISSION MATERIAL REWARDS (GAMEPLAY)",
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      items(state.missionRewardBundles, key = { it.id }) { bundle ->
        val claimed = bundle.id in state.claimedMissionRewardIds
        val matSummary = bundle.materialRewards.entries.joinToString(" · ") { (matId, qty) ->
          val label = state.materialById(matId)?.shortLabel ?: matId
          "+$qty $label"
        }
        Surface(
          color = MobiusLightPalette.PureWhite,
          shape = RoundedCornerShape(16.dp),
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, if (claimed) MobiusLightPalette.SoftDivider else MobiusLightPalette.EmeraldGreen.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              PlaceholderTag(
                text = "STAGE ${bundle.stageCode}",
                accent = MobiusLightPalette.EmeraldGreen,
                useLightFoundation = true,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(bundle.title, style = MaterialTheme.typography.titleSmall, color = MobiusLightPalette.InkPrimary)
              Text(
                text = "+${bundle.goldRings} Coins · +${bundle.chaosShards} Shards · $matSummary",
                style = MaterialTheme.typography.bodySmall,
                color = MobiusLightPalette.InkSecondary,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
              onClick = { onClaimMissionReward(bundle.id) },
              enabled = !claimed,
              colors = ButtonDefaults.buttonColors(
                containerColor = MobiusLightPalette.EmeraldGreen,
                contentColor = MobiusLightPalette.PureWhite,
              ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("mission_claim_${bundle.id}"),
            ) {
              Text(if (claimed) "CLAIMED" else "CLAIM", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }

    item(key = "shop_bottom_spacer") { Spacer(modifier = Modifier.height(14.dp)) }
  }

  // Purchase confirmation modal with balance preview & duplicate-confirm guard
  pendingConfirmation?.let { confirmation ->
    val liveListing = state.shopListings.firstOrNull { it.id == confirmation.listing.id } ?: confirmation.listing
    val balance = ShopTransactionEngine.availableBalanceFor(liveListing, state.wallet, state.essenceInventory)
    val confirmationHeldItem = liveListing.rewardHeldItemId?.let { state.heldItemById(it) }
    ShopPurchaseConfirmationDialog(
      listing = liveListing,
      heldItem = confirmationHeldItem,
      availableBalance = balance,
      onConfirm = {
        pendingConfirmation = null
        onPurchaseWithToken(liveListing.id, confirmation.transactionToken)
      },
      onDismiss = { pendingConfirmation = null },
    )
  }

  // Quick-equip dialog for owned Held Equipment / Physical Chaos Emeralds
  equipTargetItem?.let { item ->
    ShopQuickEquipDialog(
      item = item,
      state = state,
      onEquipToHero = { heroId ->
        onEquipHeldItem(heroId, item.id)
        equipTargetItem = null
      },
      onDismiss = { equipTargetItem = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopHeaderAndEssenceCard(state: MobiusUiState) {
  Surface(
    color = Color(0xFFECFBF4),
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.25.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.55f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("shop_header_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          Icons.Outlined.VerifiedUser,
          contentDescription = "Zero microtransactions gameplay shop",
          tint = MobiusLightPalette.EmeraldGreen,
          modifier = Modifier.size(26.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "GAMEPLAY-FUNDED SHOP · ZERO MTX",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.EmeraldGreen,
          )
          Text(
            text = "Funded only by earned Coins, Chaos Shards, and Chaos Emerald Essence.",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkPrimary,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("shop_essence_balance_strip"),
      ) {
        ChaosEmeraldColor.entries.forEach { color ->
          val qty = state.essenceCount(color)
          val accent = readableAccentOnWhite(color.accentColorHex)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(MobiusLightPalette.PureWhite.copy(alpha = 0.92f))
              .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
              .padding(horizontal = 7.dp, vertical = 4.dp)
              .testTag("shop_essence_balance_${color.name.lowercase()}"),
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color(color.accentColorHex)),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "${color.shortLabel} $qty",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MobiusLightPalette.InkPrimary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ShopSectionBanner(
  section: ShopSectionCategory,
  count: Int,
) {
  val (subtitle, accent) = when (section) {
    ShopSectionCategory.SUPPLIES -> "Materials, Squad Unlocks & Cosmetics" to MobiusLightPalette.WarmGold
    ShopSectionCategory.CHAOS_ESSENCE -> "7 Consumable Progression Colors · Never Equippable" to MobiusLightPalette.ElectricBlue
    ShopSectionCategory.HELD_EQUIPMENT -> "Non-Consumable Gear · 1 Held Slot per Hero" to MobiusLightPalette.EmeraldGreen
    ShopSectionCategory.PHYSICAL_EMERALDS -> "7 Unique Account Artifacts · Non-Consumable" to MobiusLightPalette.EmeraldGreen
    ShopSectionCategory.FUTURE_OFFERS -> "Planned Gameplay Rewards · Not Yet Available" to MobiusLightPalette.InkMuted
  }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 6.dp, start = 2.dp, end = 2.dp)
      .testTag("shop_section_header_${section.name.lowercase()}"),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = section.label.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
        color = accent,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Text(
      text = "$count",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = MobiusLightPalette.InkMuted,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RedesignedShopItemCard(
  listing: ShopListing,
  availableBalance: Int,
  heldItem: HeldEquipmentItem?,
  holderLabels: List<String>,
  unlockHero: HeroCharacter?,
  onBuyClick: () -> Unit,
  onQuickEquipClick: (() -> Unit)?,
) {
  val accent = remember(listing) {
    when {
      !listing.isPurchasable -> MobiusLightPalette.InkMuted
      listing.rewardEssenceColor != null -> readableAccentOnWhite(listing.rewardEssenceColor.accentColorHex)
      listing.rewardHeldItemId != null && heldItem?.emeraldColor != null ->
        readableAccentOnWhite(heldItem.emeraldColor.accentColorHex)
      listing.currency == ShopCurrency.CHAOS_SHARDS -> MobiusLightPalette.EmeraldGreen
      listing.currency == ShopCurrency.CHAOS_ESSENCE ->
        listing.priceEssenceColor?.let { readableAccentOnWhite(it.accentColorHex) } ?: MobiusLightPalette.ElectricBlue
      else -> MobiusLightPalette.WarmGold
    }
  }
  val affordable = availableBalance >= listing.cost
  val shortfall = (listing.cost - availableBalance).coerceAtLeast(0)
  val buttonBg = when {
    !listing.isPurchasable -> MobiusLightPalette.SoftDivider
    listing.isPurchased -> MobiusLightPalette.EmeraldGreen.copy(alpha = 0.16f)
    listing.currency == ShopCurrency.CHAOS_SHARDS -> MobiusLightPalette.EmeraldGreen
    listing.currency == ShopCurrency.CHAOS_ESSENCE -> accent
    else -> MobiusLightPalette.VividGold
  }
  val buttonTextColor = when {
    !listing.isPurchasable -> MobiusLightPalette.InkMuted
    listing.isPurchased -> MobiusLightPalette.EmeraldGreen
    listing.currency == ShopCurrency.GOLD_RINGS -> MobiusLightPalette.InkPrimary
    else -> MobiusLightPalette.PureWhite
  }

  Surface(
    color = if (!listing.isPurchasable) MobiusLightPalette.PearlSurface else MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = if (listing.isPurchasable) 2.dp else 0.dp,
    border = BorderStroke(
      width = if (listing.isPurchased && listing.isPurchasable) 1.25.dp else 1.dp,
      color = if (listing.isPurchased) MobiusLightPalette.EmeraldGreen.copy(alpha = 0.55f)
      else accent.copy(alpha = if (listing.isPurchasable) 0.35f else 0.25f),
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("shop_card_${listing.id}"),
  ) {
    Column(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(
            listOf(
              accent.copy(alpha = if (listing.isPurchasable) 0.06f else 0.03f),
              MobiusLightPalette.PureWhite,
            ),
          ),
        )
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        ShopOfferArtworkBadge(
          listing = listing,
          heldItem = heldItem,
          unlockHero = unlockHero,
          accent = accent,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            PlaceholderTag(
              text = listing.category.label.uppercase(),
              accent = accent,
              useLightFoundation = true,
            )
            if (listing.category == ShopItemCategory.CHAOS_ESSENCE) {
              PlaceholderTag(
                text = "CONSUMABLE",
                accent = MobiusLightPalette.ElectricBlue,
                useLightFoundation = true,
              )
            } else if (listing.category == ShopItemCategory.PHYSICAL_CHAOS_EMERALD) {
              PlaceholderTag(
                text = "UNIQUE 1/ACCT",
                accent = accent,
                useLightFoundation = true,
              )
            } else if (!listing.isPurchasable) {
              PlaceholderTag(
                text = "UNAVAILABLE",
                accent = MobiusLightPalette.InkMuted,
                useLightFoundation = true,
              )
            }
          }

          Text(
            text = listing.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = listing.description,
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )

          listing.resonanceHint?.let { hint ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
              )
            }
          }

          if (listing.isPurchased && holderLabels.isNotEmpty()) {
            Text(
              text = "Equipped by ${holderLabels.joinToString()}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MobiusLightPalette.EmeraldGreen,
            )
          } else if (listing.isPurchasable && !listing.isPurchased && !affordable) {
            val cLabel = listing.currency.displayLabel(listing.priceEssenceColor)
            Text(
              text = "Need $shortfall more $cLabel",
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.EnergeticRed,
            )
          } else if (!listing.isPurchasable) {
            Text(
              text = listing.availabilityLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkMuted,
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        val ctaDescription = when {
          !listing.isPurchasable -> "${listing.title} unavailable"
          listing.isPurchased -> "${listing.title} owned"
          else -> "Buy ${listing.title} for ${listing.cost} ${listing.currency.displayLabel(listing.priceEssenceColor)}"
        }

        Button(
          onClick = onBuyClick,
          enabled = listing.isPurchasable && !listing.isPurchased,
          colors = ButtonDefaults.buttonColors(
            containerColor = buttonBg,
            contentColor = buttonTextColor,
            disabledContainerColor = if (listing.isPurchased) MobiusLightPalette.EmeraldGreen.copy(alpha = 0.14f) else MobiusLightPalette.SoftDivider,
            disabledContentColor = if (listing.isPurchased) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.InkMuted,
          ),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = ctaDescription }
            .testTag("shop_buy_${listing.id}"),
        ) {
          when {
            !listing.isPurchasable -> {
              Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(4.dp))
              Text("SOON", style = MaterialTheme.typography.labelSmall)
            }
            listing.isPurchased -> {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(4.dp))
              Text("OWNED", style = MaterialTheme.typography.labelSmall)
            }
            else -> {
              ShopCurrencyIcon(
                currency = listing.currency,
                essenceColor = listing.priceEssenceColor,
                modifier = Modifier.size(15.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = formatHudBalance(listing.cost),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              )
            }
          }
        }
      }

      if (onQuickEquipClick != null && listing.isPurchased) {
        OutlinedButton(
          onClick = onQuickEquipClick,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("shop_equip_${listing.id}"),
        ) {
          Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (holderLabels.isEmpty()) "EQUIP TO HERO SLOT" else "REASSIGN HELD HERO",
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }
    }
  }
}

@Composable
private fun ShopOfferArtworkBadge(
  listing: ShopListing,
  heldItem: HeldEquipmentItem?,
  unlockHero: HeroCharacter?,
  accent: Color,
) {
  if (unlockHero != null) {
    HeroAnimatedSprite(
      character = unlockHero,
      spriteSize = 48.dp,
      isRunning = unlockHero.isUnlocked,
      useLightFoundation = true,
    )
    return
  }

  Box(
    modifier = Modifier
      .size(48.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(accent.copy(alpha = 0.12f))
      .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
    contentAlignment = Alignment.Center,
  ) {
    when (listing.category) {
      ShopItemCategory.PHYSICAL_CHAOS_EMERALD -> {
        val emeraldColor = heldItem?.emeraldColor ?: ChaosEmeraldColor.GREEN
        PhysicalChaosEmeraldIcon(
          color = emeraldColor,
          showGlow = true,
          showSheen = true,
          modifier = Modifier.size(40.dp),
        )
      }
      ShopItemCategory.CHAOS_ESSENCE -> {
        val essenceColor = Color((listing.rewardEssenceColor ?: ChaosEmeraldColor.GREEN).accentColorHex)
        EssenceOrbIcon(color = essenceColor, modifier = Modifier.size(28.dp))
      }
      ShopItemCategory.HELD_EQUIPMENT -> {
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
      }
      ShopItemCategory.FUTURE_OFFER -> {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MobiusLightPalette.InkMuted, modifier = Modifier.size(24.dp))
      }
      else -> {
        ShopCurrencyIcon(
          currency = listing.currency,
          essenceColor = listing.priceEssenceColor,
          modifier = Modifier.size(24.dp),
        )
      }
    }
  }
}

@Composable
private fun EssenceOrbIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val r = size.minDimension * 0.36f
    val center = Offset(size.width * 0.5f, size.height * 0.54f)
    drawCircle(color = color.copy(alpha = 0.22f), radius = r * 1.25f, center = center)
    drawCircle(color = color, radius = r, center = center)
    drawCircle(color = Color.White.copy(alpha = 0.55f), radius = r * 0.32f, center = Offset(center.x - r * 0.28f, center.y - r * 0.28f))
    drawCircle(color = Color(0xFF142238).copy(alpha = 0.35f), radius = r, center = center, style = Stroke(width = 1.4f))
  }
}

@Composable
private fun ShopCurrencyIcon(
  currency: ShopCurrency,
  essenceColor: ChaosEmeraldColor?,
  modifier: Modifier = Modifier,
) {
  when (currency) {
    ShopCurrency.GOLD_RINGS -> GoldRingIcon(modifier = modifier)
    ShopCurrency.CHAOS_SHARDS -> ChaosShardIcon(modifier = modifier)
    ShopCurrency.CHAOS_ESSENCE -> {
      val col = Color((essenceColor ?: ChaosEmeraldColor.GREEN).accentColorHex)
      EssenceOrbIcon(color = col, modifier = modifier)
    }
  }
}

@Composable
private fun ShopPurchaseConfirmationDialog(
  listing: ShopListing,
  heldItem: HeldEquipmentItem?,
  availableBalance: Int,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val currencyLabel = listing.currency.displayLabel(listing.priceEssenceColor)
  val affordable = availableBalance >= listing.cost
  val remaining = availableBalance - listing.cost

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MobiusLightPalette.PureWhite,
    title = {
      Text(
        text = "Confirm Shop Purchase",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MobiusLightPalette.InkPrimary,
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("shop_confirmation_dialog"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          heldItem?.emeraldColor?.let { emeraldColor ->
            PhysicalChaosEmeraldIcon(
              color = emeraldColor,
              showGlow = true,
              showSheen = true,
              modifier = Modifier.size(44.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = listing.title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = listing.description,
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MobiusLightPalette.PearlSurface)
            .padding(10.dp),
        ) {
          ShopCurrencyIcon(
            currency = listing.currency,
            essenceColor = listing.priceEssenceColor,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Column {
            Text(
              text = "Cost: ${formatHudBalance(listing.cost)} $currencyLabel",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = if (affordable) {
                "Balance: ${formatHudBalance(availableBalance)} -> ${formatHudBalance(remaining)} $currencyLabel"
              } else {
                "Insufficient $currencyLabel: have ${formatHudBalance(availableBalance)}, need ${formatHudBalance(listing.cost)}"
              },
              style = MaterialTheme.typography.bodySmall,
              color = if (affordable) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.EnergeticRed,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = affordable && listing.isPurchasable && !listing.isPurchased,
        colors = ButtonDefaults.buttonColors(
          containerColor = MobiusLightPalette.EmeraldGreen,
          contentColor = MobiusLightPalette.PureWhite,
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("shop_confirm_purchase_button"),
      ) {
        Text("CONFIRM")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("shop_cancel_purchase_button"),
      ) {
        Text("CANCEL")
      }
    },
  )
}

@Composable
private fun ShopQuickEquipDialog(
  item: HeldEquipmentItem,
  state: MobiusUiState,
  onEquipToHero: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MobiusLightPalette.PureWhite,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item.emeraldColor?.let { emeraldColor ->
          PhysicalChaosEmeraldIcon(
            color = emeraldColor,
            showGlow = true,
            showSheen = true,
            modifier = Modifier.size(36.dp),
          )
        }
        Text(
          text = "Equip ${item.name}",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MobiusLightPalette.InkPrimary,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Select an unlocked hero's Held Equipment slot (1 item per hero; previous item returns safely to inventory).",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        state.unlockedCharacters.forEach { hero ->
          val current = state.equippedHeldItemFor(hero.id)
          val isHoldingThis = current?.id == item.id
          OutlinedButton(
            onClick = { onEquipToHero(hero.id) },
            enabled = !isHoldingThis,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("shop_equip_hero_${hero.id}"),
          ) {
            Text(
              text = when {
                isHoldingThis -> "${hero.displayName} (Equipped)"
                current != null -> "${hero.displayName} · Swap from ${current.name}"
                else -> "${hero.displayName} · Empty Held Slot"
              },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("CLOSE")
      }
    },
  )
}
