package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.FriendAssistEntry
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleBannerState
import com.example.domain.model.IdleSubTab
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopListing
import com.example.ui.components.ChaosShardIcon
import com.example.domain.animation.SonicPresentationRouter
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.GoldRingIcon
import com.example.ui.components.ParallaxStageBackdrop
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite
import com.example.ui.theme.resolveEnvironmentAtmosphere

/**
 * Idle Tab — White Foundation / Living Color / DS Lite-inspired design.
 * Preserves all 3 subcategories: Idle Banners (fixed large vertical cards),
 * Friends (separate 4th assist slot), and Shop (zero microtransactions).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdleScreen(
  state: MobiusUiState,
  onSelectSubTab: (IdleSubTab) -> Unit,
  onAssignBannerEnvironment: (characterId: String, environmentId: String) -> Unit,
  onClaimBanner: (String) -> Unit,
  onClaimAllBanners: () -> Unit,
  onLevelUpCharacter: (String) -> Unit,
  onOpenCharacterProgression: (String) -> Unit = {},
  onToggleFriendAssist: (String) -> Unit,
  onPurchaseShopItem: (String) -> Unit,
  onClaimMissionReward: (String) -> Unit = {},
  topPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  var editingBannerCharacterId by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MobiusLightPalette.PureWhite,
            Color(0xFFEDF8F4),
            Color(0xFFEFF5FE),
            MobiusLightPalette.PearlSurface,
          ),
        ),
      )
      .padding(topPadding),
  ) {
    // Subcategory Segmented Selector (DS Lite pearl pill dock)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .shadow(3.dp, RoundedCornerShape(16.dp), ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.14f))
        .clip(RoundedCornerShape(16.dp))
        .background(MobiusLightPalette.PureWhite)
        .border(1.dp, MobiusLightPalette.SoftDivider, RoundedCornerShape(16.dp))
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IdleSubTabButton(
        label = stringResource(R.string.idle_tab_banners),
        selected = state.idleSubTab == IdleSubTab.BANNERS,
        accent = MobiusLightPalette.ElectricBlue,
        onClick = { onSelectSubTab(IdleSubTab.BANNERS) },
        modifier = Modifier.weight(1f).testTag("idle_subtab_banners"),
      )
      IdleSubTabButton(
        label = stringResource(R.string.idle_tab_friends),
        selected = state.idleSubTab == IdleSubTab.FRIENDS,
        accent = MobiusLightPalette.EmeraldGreen,
        onClick = { onSelectSubTab(IdleSubTab.FRIENDS) },
        modifier = Modifier.weight(1f).testTag("idle_subtab_friends"),
      )
      IdleSubTabButton(
        label = stringResource(R.string.idle_tab_shop),
        selected = state.idleSubTab == IdleSubTab.SHOP,
        accent = MobiusLightPalette.WarmGold,
        onClick = { onSelectSubTab(IdleSubTab.SHOP) },
        modifier = Modifier.weight(1f).testTag("idle_subtab_shop"),
      )
    }

    when (state.idleSubTab) {
      IdleSubTab.BANNERS -> {
        IdleBannersList(
          state = state,
          onOpenEnvPicker = { editingBannerCharacterId = it },
          onClaimBanner = onClaimBanner,
          onClaimAll = onClaimAllBanners,
          onLevelUp = onLevelUpCharacter,
          onOpenProgression = onOpenCharacterProgression,
        )
      }
      IdleSubTab.FRIENDS -> {
        FriendsAssistList(
          state = state,
          onToggleFriend = onToggleFriendAssist,
        )
      }
      IdleSubTab.SHOP -> {
        DeterministicShopList(
          state = state,
          onPurchase = onPurchaseShopItem,
          onClaimMissionReward = onClaimMissionReward,
        )
      }
    }
  }

  editingBannerCharacterId?.let { charId ->
    val hero = state.characterById(charId)
    val banner = state.idleBanners.firstOrNull { it.characterId == charId }
    ModalBottomSheet(
      onDismissRequest = { editingBannerCharacterId = null },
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
          text = "Assign Banner Environment",
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "${hero?.displayName ?: charId} — different environments can bias idle reward categories.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        state.unlockedEnvironments.forEach { env ->
          val selected = banner?.assignedEnvironmentId == env.id
          val atmos = resolveEnvironmentAtmosphere(env)
          Surface(
            onClick = {
              onAssignBannerEnvironment(charId, env.id)
              editingBannerCharacterId = null
            },
            shape = RoundedCornerShape(16.dp),
            color = if (selected) atmos.surfaceTint else MobiusLightPalette.PureWhite,
            shadowElevation = if (selected) 3.dp else 1.dp,
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) atmos.primaryAccent else MobiusLightPalette.SoftDivider,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(width = 28.dp, height = 36.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(
                    Brush.verticalGradient(
                      listOf(MobiusLightPalette.PureWhite, Color(env.accentColorHex).copy(alpha = 0.65f), Color(env.groundTintHex)),
                    ),
                  )
                  .border(1.dp, atmos.chipBorderTint, RoundedCornerShape(8.dp)),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(env.name, style = MaterialTheme.typography.titleSmall, color = MobiusLightPalette.InkPrimary)
                Text("${env.code} · ${env.rewardBiasLabel}", style = MaterialTheme.typography.bodySmall, color = MobiusLightPalette.InkSecondary)
              }
              if (selected) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = atmos.primaryAccent)
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }
}

@Composable
private fun IdleSubTabButton(
  label: String,
  selected: Boolean,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
      .then(
        if (selected) Modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
        else Modifier,
      )
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label.uppercase(),
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = if (selected) accent else MobiusLightPalette.InkMuted,
      maxLines = 1,
    )
  }
}

@Composable
private fun IdleBannersList(
  state: MobiusUiState,
  onOpenEnvPicker: (String) -> Unit,
  onClaimBanner: (String) -> Unit,
  onClaimAll: () -> Unit,
  onLevelUp: (String) -> Unit,
  onOpenProgression: (String) -> Unit,
) {
  val totalPendingRings = state.idleBanners.sumOf { it.pendingRings }
  val totalPendingShards = state.idleBanners.sumOf { it.pendingShards }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${state.idleBanners.size} Active Idle Banners",
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = "Fixed full-size cards · Unlocking heroes adds banners without shrinking.",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = onClaimAll,
          enabled = totalPendingRings > 0 || totalPendingShards > 0,
          colors = ButtonDefaults.buttonColors(
            containerColor = MobiusLightPalette.VividGold,
            contentColor = MobiusLightPalette.InkPrimary,
          ),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("idle_claim_all_button"),
        ) {
          Text("CLAIM ALL", style = MaterialTheme.typography.labelSmall)
        }
      }
    }

    items(state.idleBanners, key = { it.characterId }) { banner ->
      val character = state.characterById(banner.characterId)
      val env = state.environmentById(banner.assignedEnvironmentId) ?: state.unlockedEnvironments.first()
      if (character != null) {
        IdleBannerCard(
          banner = banner,
          character = character,
          env = env,
          onOpenEnvPicker = { onOpenEnvPicker(character.id) },
          onClaim = { onClaimBanner(character.id) },
          onLevelUp = { onLevelUp(character.id) },
          onOpenProgression = { onOpenProgression(character.id) },
        )
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun IdleBannerCard(
  banner: IdleBannerState,
  character: HeroCharacter,
  env: EnvironmentBackdrop,
  onOpenEnvPicker: () -> Unit,
  onClaim: () -> Unit,
  onLevelUp: () -> Unit,
  onOpenProgression: () -> Unit,
) {
  val accent = readableAccentOnWhite(character.visualStyle.accentColorHex)
  val atmosphere = remember(env.id, env.accentColorHex, env.groundTintHex) {
    resolveEnvironmentAtmosphere(env)
  }

  // Large rectangular banner — fixed height so roster growth never shrinks cards
  Surface(
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 5.dp,
    border = BorderStroke(1.3.dp, atmosphere.chipBorderTint),
    color = MobiusLightPalette.PureWhite,
    modifier = Modifier
      .fillMaxWidth()
      .height(178.dp)
      .testTag("idle_banner_${character.id}"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Dedicated per-banner scrolling environment backdrop using the living white atmosphere!
      ParallaxStageBackdrop(
        environment = env,
        scrollDurationMillis = 19000,
        groundHeightFraction = 0.25f,
        showFloatingRings = true,
        useWhiteAtmosphere = true,
        atmosphere = atmosphere,
        modifier = Modifier.fillMaxSize(),
      )

      // Smooth white-to-transparent living fade on right side for crisp readable controls
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              0.0f to Color.Transparent,
              0.30f to MobiusLightPalette.PureWhite.copy(alpha = 0.22f),
              0.50f to MobiusLightPalette.PureWhite.copy(alpha = 0.80f),
              1.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.94f),
            ),
          ),
      )

      // Left: Running single character showcase inside the banner (tap to inspect moves & stats)
      val bannerClipId = SonicPresentationRouter.idleBannerClip(
        recentlyClaimed = banner.pendingRings == 0 && banner.pendingShards == 0 && banner.progressFraction < 0.05f,
        isGathering = true,
      )
      HeroAnimatedSprite(
        character = character,
        clipId = bannerClipId,
        spriteSize = 86.dp,
        environment = env,
        isRunning = true,
        showCodeLabel = false,
        useLightFoundation = true,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 16.dp, bottom = 22.dp)
          .clickable(onClick = onOpenProgression),
      )

      // Top-left banner level & environment tags
      Row(
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(10.dp)
          .clickable(onClick = onOpenProgression),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PlaceholderTag(text = "LV.${character.level}", accent = accent, useLightFoundation = true)
        PlaceholderTag(text = env.code, accent = atmosphere.primaryAccent, useLightFoundation = true)
      }

      // Right: Banner info, production readout & controls
      Column(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .fillMaxWidth(0.62f)
          .padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = character.displayName.substringBefore("[").trim(),
            style = MaterialTheme.typography.titleMedium,
            color = MobiusLightPalette.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "+${banner.ringsPerHourPlaceholder} Rings/hr · +${banner.shardsPerHourPlaceholder} Shards/hr",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.WarmGold,
            maxLines = 1,
          )
          Spacer(modifier = Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { banner.progressFraction },
            color = MobiusLightPalette.EmeraldGreen,
            trackColor = atmosphere.surfaceTint.copy(alpha = 0.95f),
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
          )
          Spacer(modifier = Modifier.height(4.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            GoldRingIcon(Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("${banner.pendingRings}", style = MaterialTheme.typography.labelMedium, color = MobiusLightPalette.InkPrimary)
            Spacer(Modifier.width(10.dp))
            ChaosShardIcon(Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("${banner.pendingShards}", style = MaterialTheme.typography.labelMedium, color = MobiusLightPalette.InkPrimary)
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedButton(
            onClick = onOpenEnvPicker,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = MobiusLightPalette.PureWhite,
            ),
            border = BorderStroke(1.dp, atmosphere.primaryAccent.copy(alpha = 0.55f)),
            modifier = Modifier.height(48.dp),
          ) {
            Icon(Icons.Outlined.Landscape, contentDescription = "Change environment", modifier = Modifier.size(16.dp), tint = atmosphere.primaryAccent)
          }
          OutlinedButton(
            onClick = onLevelUp,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = MobiusLightPalette.PureWhite,
            ),
            border = BorderStroke(1.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.65f)),
            modifier = Modifier.height(48.dp),
          ) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = "Level up character", modifier = Modifier.size(16.dp), tint = MobiusLightPalette.EmeraldGreen)
          }
          Button(
            onClick = onClaim,
            enabled = banner.pendingRings > 0 || banner.pendingShards > 0,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MobiusLightPalette.VividGold,
              contentColor = MobiusLightPalette.InkPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
          ) {
            Text("CLAIM", style = MaterialTheme.typography.labelSmall, maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
private fun FriendsAssistList(
  state: MobiusUiState,
  onToggleFriend: (String) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Surface(
        color = MobiusLightPalette.PureWhite,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .background(
              Brush.horizontalGradient(
                listOf(MobiusLightPalette.EmeraldGreen.copy(alpha = 0.08f), MobiusLightPalette.PureWhite),
              ),
            )
            .padding(14.dp),
        ) {
          PlaceholderTag(
            text = "4TH REPLAY ASSIST · SEPARATE FROM CORE 3",
            accent = MobiusLightPalette.EmeraldGreen,
            useLightFoundation = true,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Borrow a Friend's favorite character temporarily for eligible replay missions. They are never added permanently to your roster.",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
      }
    }

    items(state.friendAssists, key = { it.friendId }) { friend ->
      FriendAssistCard(
        friend = friend,
        favoriteHero = state.characterById(friend.favoriteCharacterId),
        isSelected = state.selectedFriendAssistId == friend.friendId,
        onToggle = { onToggleFriend(friend.friendId) },
      )
    }
  }
}

@Composable
private fun FriendAssistCard(
  friend: FriendAssistEntry,
  favoriteHero: HeroCharacter?,
  isSelected: Boolean,
  onToggle: () -> Unit,
) {
  Surface(
    color = if (isSelected) Color(0xFFEAFBF3) else MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = if (isSelected) 4.dp else 2.dp,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.SoftDivider,
    ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (favoriteHero != null) {
        HeroAnimatedSprite(
          character = favoriteHero,
          clipId = SonicPresentationRouter.friendAssistClip(isSelected = isSelected),
          spriteSize = 54.dp,
          isRunning = isSelected,
          useLightFoundation = true,
        )
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = friend.playerHandle,
          style = MaterialTheme.typography.titleSmall,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "Acct Lv.${friend.accountLevel} · Fav: ${favoriteHero?.codeLabel ?: "TBD"}",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Text(
          text = "Power (placeholder): ${friend.powerRatingPlaceholder}",
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.ElectricBlue,
        )
      }
      Button(
        onClick = onToggle,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isSelected) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue,
          contentColor = MobiusLightPalette.PureWhite,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("friend_assist_${friend.friendId}"),
      ) {
        Text(if (isSelected) "SLOTTED" else "SELECT", style = MaterialTheme.typography.labelSmall)
      }
    }
  }
}

@Composable
private fun DeterministicShopList(
  state: MobiusUiState,
  onPurchase: (String) -> Unit,
  onClaimMissionReward: (String) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Surface(
        color = Color(0xFFECFBF4),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.25.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Outlined.VerifiedUser,
            contentDescription = "Zero microtransactions",
            tint = MobiusLightPalette.EmeraldGreen,
            modifier = Modifier.size(28.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = "ZERO MICROTRANSACTIONS",
              style = MaterialTheme.typography.labelLarge,
              color = MobiusLightPalette.EmeraldGreen,
            )
            Text(
              text = "No real-money currency, no loot boxes, no paywalls. Gold Rings & Chaos Shards are earned strictly through play.",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkPrimary,
            )
          }
        }
      }
    }

    items(state.shopListings, key = { it.id }) { listing ->
      ShopItemCard(
        listing = listing,
        onPurchase = { onPurchase(listing.id) },
      )
    }

    // Live Move Upgrade Material Inventory connected to Shop, Missions, and Idle
    if (state.upgradeMaterials.isNotEmpty()) {
      item {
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

    // Mission Reward Sources (gameplay-only move upgrade material bundles)
    if (state.missionRewardBundles.isNotEmpty()) {
      item {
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
                text = "+${bundle.goldRings} Rings · +${bundle.chaosShards} Shards · $matSummary",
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
                .height(48.dp)
                .testTag("mission_claim_${bundle.id}"),
            ) {
              Text(if (claimed) "CLAIMED" else "CLAIM", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun ShopItemCard(
  listing: ShopListing,
  onPurchase: () -> Unit,
) {
  val accent = if (listing.currency == ShopCurrency.CHAOS_SHARDS) {
    MobiusLightPalette.EmeraldGreen
  } else {
    MobiusLightPalette.WarmGold
  }
  val buttonBg = if (listing.currency == ShopCurrency.CHAOS_SHARDS) {
    MobiusLightPalette.EmeraldGreen
  } else {
    MobiusLightPalette.VividGold
  }
  val buttonText = if (listing.currency == ShopCurrency.CHAOS_SHARDS) {
    MobiusLightPalette.PureWhite
  } else {
    MobiusLightPalette.InkPrimary
  }

  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(listOf(accent.copy(alpha = 0.06f), MobiusLightPalette.PureWhite)),
        )
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        PlaceholderTag(
          text = listing.category.label.uppercase(),
          accent = accent,
          useLightFoundation = true,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = listing.title,
          style = MaterialTheme.typography.titleSmall,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = listing.description,
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      Spacer(modifier = Modifier.width(10.dp))
      Button(
        onClick = onPurchase,
        enabled = !listing.isPurchased,
        colors = ButtonDefaults.buttonColors(
          containerColor = buttonBg,
          contentColor = buttonText,
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("shop_buy_${listing.id}"),
      ) {
        if (listing.isPurchased) {
          Text("OWNED", style = MaterialTheme.typography.labelSmall)
        } else {
          if (listing.currency == ShopCurrency.CHAOS_SHARDS) {
            ChaosShardIcon(Modifier.size(14.dp))
          } else {
            GoldRingIcon(Modifier.size(14.dp))
          }
          Spacer(Modifier.width(4.dp))
          Text("${listing.cost}", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}
