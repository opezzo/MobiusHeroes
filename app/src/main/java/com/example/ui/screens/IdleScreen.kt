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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.animation.SonicPresentationRouter
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.FriendAssistEntry
import com.example.domain.model.HeroCharacter
import com.example.domain.model.IdleProductionCategory
import com.example.domain.model.IdleSubTab
import com.example.domain.progression.IdleOperationsEngine
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.PlaceholderTag
import com.example.ui.idle.IdleAssignmentBottomSheet
import com.example.ui.idle.IdleCharacterBannerCard
import com.example.ui.idle.IdleCollectionSummaryCard
import com.example.ui.idle.RedesignedShopSection
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette

/**
 * Idle Tab — White Foundation / Living Color / Character-Themed Idle Operations.
 * Preserves all 3 subcategories: Idle Banners (character-themed production cards),
 * Friends (separate 4th assist slot), and Shop (zero microtransactions).
 */
@Composable
fun IdleScreen(
  state: MobiusUiState,
  onSelectSubTab: (IdleSubTab) -> Unit,
  onAssignBannerEnvironment: (characterId: String, environmentId: String) -> Unit,
  onAssignIdleOperation: (
    characterId: String,
    regionId: String,
    category: IdleProductionCategory,
    essenceColor: ChaosEmeraldColor?,
  ) -> Unit = { charId, regionId, _, _ ->
    val linkedEnv = state.idleOperationRegions.firstOrNull { it.id == regionId }?.linkedEnvironmentId ?: "env_coast"
    onAssignBannerEnvironment(charId, linkedEnv)
  },
  onUnassignIdleOperation: (String) -> Unit = {},
  onRefreshIdle: () -> Unit = {},
  onClaimBanner: (String) -> Unit,
  onClaimAllBanners: () -> Unit,
  onLevelUpCharacter: (String) -> Unit,
  onOpenCharacterProgression: (String) -> Unit = {},
  onToggleFriendAssist: (String) -> Unit,
  onPurchaseShopItem: (String) -> Unit,
  onPurchaseShopItemWithToken: (String, String?) -> Unit = { id, _ -> onPurchaseShopItem(id) },
  onEquipHeldItem: (characterId: String, itemId: String) -> Unit = { _, _ -> },
  onClaimMissionReward: (String) -> Unit = {},
  topPadding: PaddingValues,
  isScreenVisible: Boolean = true,
  modifier: Modifier = Modifier,
) {
  var editingBannerCharacterId by remember { mutableStateOf<String?>(null) }
  var expandedCharacterId by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    onRefreshIdle()
  }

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
          expandedCharacterId = expandedCharacterId,
          isScreenVisible = isScreenVisible && state.idleSubTab == IdleSubTab.BANNERS && editingBannerCharacterId == null,
          onToggleExpand = { charId ->
            expandedCharacterId = if (expandedCharacterId == charId) null else charId
          },
          onOpenEnvPicker = { editingBannerCharacterId = it },
          onClaimBanner = onClaimBanner,
          onClaimAll = onClaimAllBanners,
          onLevelUp = onLevelUpCharacter,
          onUnassign = onUnassignIdleOperation,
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
        RedesignedShopSection(
          state = state,
          onPurchaseWithToken = onPurchaseShopItemWithToken,
          onEquipHeldItem = onEquipHeldItem,
          onClaimMissionReward = onClaimMissionReward,
        )
      }
    }
  }

  editingBannerCharacterId?.let { charId ->
    val hero = state.characterById(charId)
    if (hero != null) {
      IdleAssignmentBottomSheet(
        character = hero,
        currentAssignment = state.idleAssignments[charId],
        regions = state.idleOperationRegions,
        equippedItem = state.equippedHeldItemFor(charId),
        onDismiss = { editingBannerCharacterId = null },
        onConfirmAssign = { regionId, category, color ->
          onAssignIdleOperation(charId, regionId, category, color)
        },
        onUnassign = { onUnassignIdleOperation(charId) },
      )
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
  expandedCharacterId: String?,
  isScreenVisible: Boolean,
  onToggleExpand: (String) -> Unit,
  onOpenEnvPicker: (String) -> Unit,
  onClaimBanner: (String) -> Unit,
  onClaimAll: () -> Unit,
  onLevelUp: (String) -> Unit,
  onUnassign: (String) -> Unit,
  onOpenProgression: (String) -> Unit,
) {
  val unlockedHeroes = state.unlockedCharacters
  val lockedCount = state.characters.count { !it.isUnlocked }
  val evalTime = if (state.idleEvaluationEpochMillis > 0L) state.idleEvaluationEpochMillis else System.currentTimeMillis()
  val outputsByHeroId = remember(
    unlockedHeroes,
    state.idleAssignments,
    state.equippedItemByCharacter,
    evalTime,
  ) {
    unlockedHeroes.associate { hero ->
      hero.id to IdleOperationsEngine.evaluateProduction(
        assignment = state.idleAssignments[hero.id],
        character = hero,
        nowMillis = evalTime,
        equippedItem = state.equippedHeldItemFor(hero.id),
      )
    }
  }
  val collectionNotice = state.statusMessage?.takeIf {
    it.startsWith("Collected ") || it.startsWith("Idle payout already claimed")
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier
      .fillMaxSize()
      .testTag("idle_banners_list"),
  ) {
    item(key = "idle_summary_header") {
      IdleCollectionSummaryCard(
        outputs = outputsByHeroId.values.toList(),
        totalUnlockedCount = unlockedHeroes.size,
        lockedCount = lockedCount,
        onClaimAll = onClaimAll,
        recentCollectionNotice = collectionNotice,
      )
    }

    if (unlockedHeroes.isEmpty()) {
      item(key = "idle_empty_state") {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MobiusLightPalette.PureWhite,
          border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("idle_empty_roster_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = "No Unlocked Characters Ready",
              style = MaterialTheme.typography.titleMedium,
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = "Unlock heroes through campaign milestones or the Shop to deploy them to idle sectors.",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }
        }
      }
    } else {
      items(unlockedHeroes, key = { it.id }) { character ->
        val output = outputsByHeroId[character.id] ?: return@items
        val assignment = state.idleAssignments[character.id]
        val envId = output.region?.linkedEnvironmentId ?: assignment?.environmentId ?: "env_coast"
        val env = state.environmentById(envId) ?: state.unlockedEnvironments.first()
        IdleCharacterBannerCard(
          character = character,
          output = output,
          assignment = assignment,
          environment = env,
          equippedAura = state.effectiveAuraFor(character.id),
          isExpanded = expandedCharacterId == character.id,
          isScreenVisible = isScreenVisible,
          onToggleExpand = { onToggleExpand(character.id) },
          onOpenAssignSheet = { onOpenEnvPicker(character.id) },
          onCollect = { onClaimBanner(character.id) },
          onLevelUp = { onLevelUp(character.id) },
          onUnassign = { onUnassign(character.id) },
          onOpenProgression = { onOpenProgression(character.id) },
        )
      }
    }

    if (lockedCount > 0) {
      item(key = "idle_locked_expansion_hint") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MobiusLightPalette.PureWhite.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            PlaceholderTag(
              text = "EXPANDABLE ROSTER",
              accent = MobiusLightPalette.ElectricBlue,
              useLightFoundation = true,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "$lockedCount locked hero slot(s) will automatically gain a themed idle banner upon unlock.",
              style = MaterialTheme.typography.bodySmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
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
