package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.MainTab
import com.example.ui.components.MobiusBottomNavBar
import com.example.ui.components.MobiusNavRail
import com.example.ui.components.PersistentTopHud
import com.example.ui.screens.CharacterProgressionScreen
import com.example.ui.screens.CombatPreviewScreen
import com.example.ui.screens.HeroesScreen
import com.example.ui.screens.IdleScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RosterScreen
import com.example.ui.screens.TeamScreen
import com.example.ui.screens.TitleScreen
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.resolveEnvironmentAtmosphere

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
      ),
      navigationBarStyle = SystemBarStyle.light(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
      ),
    )
    setContent {
      MobiusHeroesTheme {
        MobiusHeroesApp()
      }
    }
  }
}

@Composable
fun MobiusHeroesApp(
  viewModel: MobiusViewModel = viewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(
      message = msg,
      duration = SnackbarDuration.Short,
    )
    viewModel.clearStatusMessage()
  }

  val teamAtmosphere = remember(
    state.selectedTeamEnvironment.id,
    state.selectedTeamEnvironment.accentColorHex,
    state.selectedTeamEnvironment.groundTintHex,
  ) {
    resolveEnvironmentAtmosphere(state.selectedTeamEnvironment)
  }

  val activeChromeAccent = when (state.currentTab) {
    MainTab.TEAM -> teamAtmosphere.primaryAccent
    MainTab.HEROES -> {
      val zone = state.selectedZone
      if (zone != null) com.example.ui.theme.readableAccentOnWhite(zone.factionConcept.colorHex)
      else MobiusLightPalette.ElectricBlue
    }
    MainTab.IDLE -> MobiusLightPalette.EmeraldGreen
  }

  when {
    state.showTitleScreen -> {
      TitleScreen(onEnterGame = viewModel::enterGameFromTitle)
    }

    state.combatPreview != null -> {
      CombatPreviewScreen(
        state = state,
        preview = state.combatPreview!!,
        onToggleMode = viewModel::toggleCombatPreviewMode,
        onClose = viewModel::closeCombatPreview,
      )
    }

    state.isProfileOpen -> {
      ProfileScreen(
        state = state,
        onClose = viewModel::closeProfile,
        onReturnToTitle = viewModel::returnToTitle,
        onSetFavoriteCharacter = viewModel::setProfileFavoriteCharacter,
        onEquipCustomization = viewModel::equipProfileCustomization,
      )
    }

    state.isProgressionOpen -> {
      CharacterProgressionScreen(
        state = state,
        onSelectCharacter = viewModel::selectProgressionCharacter,
        onLevelUpCharacter = { id -> viewModel.levelUpCharacterProgression(id, 1) },
        onUpgradeMove = viewModel::upgradeCharacterMove,
        onSelectPassive = viewModel::selectMovePassive,
        onToggleBattleLock = viewModel::setBattleState,
        onClose = viewModel::closeCharacterProgression,
      )
    }

    state.isRosterOpen -> {
      RosterScreen(
        state = state,
        onSelectCharacter = viewModel::openProgressionFromRoster,
        onClose = viewModel::closeRoster,
      )
    }

    else -> {
      val favoriteHero = state.characterById(state.profile.favoriteCharacterId)
      val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
      val contentTopPadding = PaddingValues(top = statusTopPadding + 68.dp)

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
          containerColor = MobiusLightPalette.PearlSurface,
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
              Snackbar(
                snackbarData = data,
                containerColor = MobiusLightPalette.PureWhite,
                contentColor = MobiusLightPalette.InkPrimary,
                actionColor = activeChromeAccent,
              )
            }
          },
          bottomBar = {
            if (!isExpanded) {
              MobiusBottomNavBar(
                currentTab = state.currentTab,
                onSelectTab = viewModel::selectTab,
                useLightFoundation = true,
                environmentAccent = activeChromeAccent,
              )
            }
          },
        ) { scaffoldPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(bottom = scaffoldPadding.calculateBottomPadding()),
          ) {
            if (isExpanded) {
              MobiusNavRail(
                currentTab = state.currentTab,
                onSelectTab = viewModel::selectTab,
                useLightFoundation = true,
                environmentAccent = activeChromeAccent,
              )
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
              Crossfade(
                targetState = state.currentTab,
                label = "main_tab_crossfade",
              ) { tab ->
                when (tab) {
                  MainTab.TEAM -> TeamScreen(
                    state = state,
                    onSelectEnvironment = viewModel::selectTeamEnvironment,
                    onSetShowcaseMode = viewModel::setShowcaseMode,
                    onToggleShowcaseCharacter = viewModel::toggleShowcaseCharacter,
                    onAssignCombatSlot = viewModel::assignCombatSlot,
                    onOpenStagePreview = { viewModel.openCombatPreview() },
                    onOpenProgression = { viewModel.openCharacterProgression() },
                    onOpenRoster = viewModel::openRoster,
                    topPadding = contentTopPadding,
                  )

                  MainTab.HEROES -> HeroesScreen(
                    state = state,
                    onSelectZone = viewModel::selectZone,
                    onExitZoneGrid = viewModel::exitZoneGrid,
                    onSelectNode = viewModel::selectExplorationNode,
                    onDiscoverSecrets = viewModel::discoverSecretNodesInSelectedZone,
                    onOpenCombatPreview = { code, title, envId, isBoss ->
                      viewModel.openCombatPreview(code, title, envId, isBoss)
                    },
                    onSetFactionGuideOpen = viewModel::setFactionGuideOpen,
                    topPadding = contentTopPadding,
                  )

                  MainTab.IDLE -> IdleScreen(
                    state = state,
                    onSelectSubTab = viewModel::selectIdleSubTab,
                    onAssignBannerEnvironment = viewModel::assignBannerEnvironment,
                    onClaimBanner = viewModel::claimIdleBanner,
                    onClaimAllBanners = viewModel::claimAllIdleBanners,
                    onLevelUpCharacter = viewModel::levelUpCharacterFromBanner,
                    onOpenCharacterProgression = { charId -> viewModel.openCharacterProgression(charId) },
                    onToggleFriendAssist = viewModel::toggleFriendAssist,
                    onPurchaseShopItem = viewModel::purchaseShopItem,
                    onClaimMissionReward = viewModel::claimMissionReward,
                    topPadding = contentTopPadding,
                  )
                }
              }

              // Persistent Top HUD anchored consistently across Team, Heroes, and Idle
              PersistentTopHud(
                wallet = state.wallet,
                playerName = state.profile.playerName,
                accountLevel = state.profile.accountLevel,
                favoriteColorHex = favoriteHero?.visualStyle?.primaryColorHex ?: 0xFF0077FF,
                onProfileClick = viewModel::openProfile,
                useLightFoundation = true,
                environmentAccent = activeChromeAccent,
                modifier = Modifier.align(Alignment.TopCenter),
              )
            }
          }
        }
      }
    }
  }
}
